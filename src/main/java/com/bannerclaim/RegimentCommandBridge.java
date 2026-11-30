package com.bannerclaim;

import java.util.*;
import com.bannerclaim.ascendancy.dragonborn.Dragonborn;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Commander-order adapter only, NOT a regiment AI. All movement, navigation,
 * formations and tactical decisions run exclusively in BannerAI. */
public final class RegimentCommandBridge {
    private RegimentCommandBridge(){}
    private static final String OLD_NO_AI="BannerClaimExperimentalRegimentNoAI";
    static double heading(UUID id){return BannerAI.heading("player:"+id);}
    static boolean isShared(UUID id){return BannerAI.manages("player:"+id);}
    static void clearSession(){}
    static void detach(UUID id,ServerLevel level){BannerAI.unregister("player:"+id);}
    static void command(ServerPlayer player,RegimentCommandPayload order){
        if(RegimentLab.tryCommand(player,order))return;
        if(Dragonborn.commandRegiment(player,order.company(),order.action(),order.destination()))return;
        String action=order.action();
        boolean movement=action.equals("move")||action.startsWith("move@")
            ||action.equals("queue")||action.startsWith("queue@")
            ||action.equals("attack_move")||action.startsWith("attack_move@")
            ||action.equals("patrol_close");
        if(!movement && !Set.of("hold","line","column","square",
            "wedge","split","box","circle","shield_wall","pike_hedge","loose_order","schiltron","volley_line","reserve","frontline","attack","peace","reform","regroup",
            "behavior_hold","behavior_defensive","behavior_offensive","follow_owner").contains(action))return;
        if(!PatrolManager.regimentOwnedBy(player,order.company()))return;
        List<Mob> members=PatrolManager.regimentMembers(player.server,order.company());
        if(members.isEmpty())return;
        for(Mob mob:members){
            if(mob.level()!=player.level() || mob.distanceToSqr(player)>256*256){
                player.sendSystemMessage(Component.literal("Regiment is outside your command area."));return;
            }
        }
        String key="player:"+order.company();
        if(!BannerAI.manages(key)){
            Vec3 center=members.get(0).position();
            BannerAI.register(key,player.serverLevel(),
                members.stream().map(Mob::getUUID).toList(),(int)center.x,(int)center.z);
        }
        BlockPos target=order.destination();
        if(movement && (!player.serverLevel().hasChunkAt(target)
                || !player.serverLevel().getWorldBorder().isWithinBounds(target)
                || target.distSqr(player.blockPosition())>256.0*256.0)){
            player.sendSystemMessage(Component.literal("Destination must be loaded and within 256 blocks."));return;
        }
        if(BannerAI.routed(key)){
            player.displayClientMessage(Component.literal("Regiment routed — awaiting rally"),true);
            return;
        }
        if(action.equals("follow_owner")){
            if(PatrolManager.commanderFollowOwner(player,order.company()))
                player.displayClientMessage(Component.literal(
                    "Regiment following you — pauses if you leave its dimension or move too far away"),true);
            return;
        }
        if(Set.of("shield_wall","pike_hedge","schiltron","volley_line").contains(action)
            && !BannerAI.canSelectFormation(key,action)){
            player.displayClientMessage(Component.literal("Regiment lacks the equipment for "+action+" (60% required; Schiltron 50%)."),true);
            return;
        }
        if(action.equals("reserve")||action.equals("frontline")){
            PatrolManager.setReserveDesignation(player.server,order.company(),action.equals("reserve"));
            player.displayClientMessage(Component.literal(action.equals("reserve")
                ?"Regiment designated as rear-center reserve":"Regiment restored to its equipment-based deployment role"),true);
            return;
        }
        if(action.startsWith("behavior_")){
            RegimentBehavior behavior=RegimentBehavior.read(
                action.substring("behavior_".length()));
            if(PatrolManager.commanderBehavior(player,order.company(),behavior))
                player.displayClientMessage(Component.literal(
                    "Regiment behavior: "+behavior.name()),true);
            return;
        }
        if(!movement){
            if(Set.of("hold","reform","regroup").contains(action))
                PatrolManager.cancelCommanderRoute(player,order.company());
            else if(action.equals("attack")||action.equals("peace"))
                PatrolManager.commanderAttackMode(player,order.company(),action.equals("attack"));
        }
        if(movement){
            if(!PatrolManager.commanderRoute(player,order.company(),action,target)){
                player.displayClientMessage(Component.literal(
                    "Cannot queue waypoint or close patrol loop at this position"),true);
                return;
            }
            PatrolManager.saveRegimentGeometry(player.server,order.company(),null,BannerAI.columns(key));
        }else{
            BannerAI.order(key,target,action);
            if(Set.of("line","column","square","wedge","split","box","circle","shield_wall",
                "pike_hedge","loose_order","schiltron","volley_line").contains(action))
                PatrolManager.saveRegimentGeometry(player.server,order.company(),BannerAI.formation(key),0);
        }
        V24Quiet.suppressOrderToast(player, Component.literal("Regiment "+action+" — "+members.size()+" soldiers"),true);
    }
    static List<RegimentSyncPayload.Entry> roster(ServerPlayer player){
        List<RegimentSyncPayload.Entry> entries=new ArrayList<>(PatrolManager.regimentEntries(player));
        var dragon=Dragonborn.loadedCompanion(player);
        if(dragon!=null && dragon.distanceToSqr(player)<=256*256){
            if(entries.size()==128)entries.removeLast();
            String name=Dragonborn.regimentName(dragon);
            entries.addFirst(new RegimentSyncPayload.Entry(dragon.getUUID(),name,dragon.getX(),dragon.getY(),dragon.getZ(),1,
                false,Math.toRadians(dragon.getYRot()),1,1,"SPECIAL",dragon.followingOwner()?"dragon_follow":"dragon",
                DiplomacyManager.identity(player.server,player.getUUID(),"heraldry")));
        }
        RegimentLab.addLabEntries(player,entries);
        return entries;
    }
    static void restoreLegacyControl(Mob mob){
        if(mob.getPersistentData().getBoolean(OLD_NO_AI)){
            mob.setNoAi(false);mob.getPersistentData().remove(OLD_NO_AI);
        }
    }
    /** Save migration for soldiers controlled by the removed experimental NoAI loop. */
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event){
        if(event.getEntity() instanceof Mob mob)restoreLegacyControl(mob);
    }
    static boolean COALESCE_SAME_ROSTER=true;
    private static final Map<UUID,List<RegimentSyncPayload.Entry>> LAST_SENT_ROSTERS=new HashMap<>();
    private static final Map<UUID,Long> LAST_ROSTER_SEND=new HashMap<>();
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        long benchmarkStart=RegimentBenchmarkServer.beginTask();
        try {
        // HUD selection updates at 5 Hz; movement/controller simulation still runs at 20 Hz.
        if(event.getServer().overworld().getGameTime()%4!=0)return;
        if(event.getServer().overworld().getGameTime()%100==0){
            Set<UUID> connected=new HashSet<>();
            for(ServerPlayer p:event.getServer().getPlayerList().getPlayers())connected.add(p.getUUID());
            LAST_SENT_ROSTERS.keySet().retainAll(connected);
            LAST_ROSTER_SEND.keySet().retainAll(connected);
        }
        for(ServerPlayer player:event.getServer().getPlayerList().getPlayers()){
            List<RegimentSyncPayload.Entry> entries=roster(player);
            UUID id=player.getUUID();
            long now=player.serverLevel().getGameTime();
            if(!COALESCE_SAME_ROSTER || !entries.equals(LAST_SENT_ROSTERS.get(id))
                || now-LAST_ROSTER_SEND.getOrDefault(id,Long.MIN_VALUE)<0
                || now-LAST_ROSTER_SEND.getOrDefault(id,0L)>=100){
                PacketDistributor.sendToPlayer(player,new RegimentSyncPayload(entries));
                LAST_SENT_ROSTERS.put(id,List.copyOf(entries));
                LAST_ROSTER_SEND.put(id,now);
            }
        }
    
        } finally {RegimentBenchmarkServer.finishTask("roster",benchmarkStart);}
    }
}
