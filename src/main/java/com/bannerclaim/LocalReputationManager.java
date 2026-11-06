package com.bannerclaim;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** All proximity, service, inventory and price checks are server-side. */
final class LocalReputationManager {
    static String offerKey(String realm,String village){return UUID.nameUUIDFromBytes((realm+'\0'+village).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    static void action(ServerPlayer player,LocalReputationActionPayload request){
        String action=request.action();
        if(!Set.of("open","service","bribe").contains(action))return;
        ServerLevel level=player.serverLevel();
        var official=level.getEntitiesOfClass(Villager.class,player.getBoundingBox().inflate(16),v->v.isAlive()&&!v.isBaby()&&v.distanceToSqr(player)<=256&&player.hasLineOfSight(v)).stream().min(Comparator.comparingDouble(v->v.distanceToSqr(player))).orElse(null);
        if(official==null){send(player,new LocalReputationPayload("","Local reputation","Stand within 16 blocks and in sight of an adult village representative.",0,10000,0,0,0,false,List.of()));return;}
        WorldChronicle.registerCrimeScene(level,official.blockPosition());String village=WorldChronicle.villageIdForVillager(level,official);
        String realm=ClaimEvents.villageAllegianceNear(level,official.blockPosition());String status="Service and bribes clear your name here; historical deeds and world notoriety remain.";
        int required=DeedTitleManager.serviceRequired(player,realm,village);int cost=required/10*128;
        if(!action.equals("open")&&(!request.village().equals(offerKey(realm,village))||action.equals("bribe")&&request.expectedCost()!=cost))status="Village or price changed. Review the current offer before paying.";
        else if(!action.equals("open")&&player.isSpectator())status="Spectators cannot deliver supplies or bribe an official.";
        else if(action.equals("bribe")){
            if(required==0)status="No active criminal titles require a pardon here.";
            else if(ClaimEvents.countEmeralds(player)<cost)status="The official requires "+cost+" emeralds to clear your name.";
            else{ClaimEvents.consumeEmeralds(player,cost);DeedTitleManager.clearLocalName(player,realm,village);status="The official has cleared your local record. Reoffending or new recognized infamy can revoke the pardon.";}
        }else if(action.equals("service")){
            if(!DeedTitleManager.serviceAvailable(player,realm,village))status="No more village service can be credited here today. Return on another day.";
            else{
                int wheat=0;for(int i=0;i<player.getInventory().getContainerSize();i++){var stack=player.getInventory().getItem(i);if(stack.is(Items.WHEAT))wheat+=stack.getCount();}
                if(wheat<64)status="Deliver 64 wheat for one village-service credit.";
                else{int left=64;for(int i=0;i<player.getInventory().getContainerSize()&&left>0;i++){var stack=player.getInventory().getItem(i);if(stack.is(Items.WHEAT)){int taken=Math.min(left,stack.getCount());stack.shrink(taken);left-=taken;}}player.getInventory().setChanged();DeedTitleManager.villageService(player,realm,village);WorldChronicle.awardLocalGoodwill(player,realm,village,1,"Delivered village supplies");status="Supplies delivered. Service progress counts even when titles block goodwill gains.";}
            }
        }
        required=DeedTitleManager.serviceRequired(player,realm,village);cost=required/10*128;
        List<String> titles=DeedTitleManager.titlesHere(player,realm,village).stream().map(t->t.name()+" — rank "+t.rank()+", "+(t.criminal()?"-":"+")+(t.rank()*10)+"% goodwill gains").toList();
        send(player,new LocalReputationPayload(offerKey(realm,village),SpyRules.limited(WorldChronicle.localVillageName(player,village),140),SpyRules.limited(status,300),WorldChronicle.localGoodwill(player,village),DeedTitleManager.goodwillRate(player,realm,village),required==0?0:DeedTitleManager.serviceDone(player,realm,village),required,cost,DeedTitleManager.serviceAvailable(player,realm,village),titles));
    }
    private static void send(ServerPlayer player,LocalReputationPayload payload){PacketDistributor.sendToPlayer(player,payload);}
    private LocalReputationManager() {}
}


