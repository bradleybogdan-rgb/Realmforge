package com.bannerclaim;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Event-based NPC territorial etiquette. The rules penalize unauthorized
 * alterations but never block normal gameplay or load extra chunks.
 * Allied players have permission to build; settlement storage remains private.
 */
public final class TerritoryConduct {
    static void crime(ServerPlayer player,ServerLevel level,BlockPos pos,String realm,String criterion,String reason,int count,int localPenalty,long kingdomTenths){
        crime(player,level,pos,realm,criterion,reason,count,localPenalty,kingdomTenths,count);
    }
    /** Penalize the responsible owner diplomatically but credit personal deeds
     * only for directly performed actions, not deaths caused by their followers. */
    static void crime(ServerPlayer player,ServerLevel level,BlockPos pos,String realm,String criterion,String reason,
                      int count,int localPenalty,long kingdomTenths,int personalCount){
        WorldChronicle.LocalEffect local=WorldChronicle.localOffense(player,level,pos,localPenalty,reason);
        int delta=DiplomacyManager.recordCrime(player.server,player.getUUID(),realm,kingdomTenths);
        int notorietyBefore=DeedTitleManager.totalNotoriety(player);
        if(personalCount>0)DeedTitleManager.recordAt(player,criterion,reason,personalCount,realm,true,level,pos);
        int notorietyAfter=DeedTitleManager.totalNotoriety(player);
        boolean foreignRealm=!realm.isBlank()&&!DiplomacyManager.socialIdentity(player.server,player.getUUID()).equals(realm);
        String detail=(local.village().isBlank()?"":"Village standing "+local.delta()+" ("+local.score()+"); ")+
            (foreignRealm?"Kingdom relations "+delta+(kingdomTenths>0&&delta==0?(DiplomacyManager.score(player.server,DiplomacyManager.socialIdentity(player.server,player.getUUID()),realm)<=-100?" (minimum reached)":" (fractional grievance recorded)"):""):"Local consequences only")+
            (notorietyAfter>notorietyBefore?"; Notoriety +"+(notorietyAfter-notorietyBefore)+" ("+notorietyAfter+"/100)":"");
        ConductFeedback.show(player,reason,detail,localPenalty>=10);
    }
    private record Variant(net.minecraft.world.item.Item item,net.minecraft.core.component.DataComponentPatch components) {}
    private static final Map<UUID,Map<Variant,Integer>> CLICK_BEFORE=new HashMap<>();
    private record Trespass(String room,long next) {}
    private static final Map<UUID,Trespass> TRESPASS=new HashMap<>();
    private record RoomProbe(String dimension,BlockPos pos,long expires,String room,String realm) {}
    private static final Map<UUID,RoomProbe> ROOM_PROBES=new HashMap<>();
    private static RoomProbe probeRoom(ServerPlayer player,ServerLevel level){
        String dimension=level.dimension().location().toString();BlockPos pos=player.blockPosition();long now=level.getGameTime();
        RoomProbe cached=ROOM_PROBES.get(player.getUUID());
        if(cached!=null&&cached.dimension.equals(dimension)&&cached.pos.equals(pos)&&now<cached.expires)return cached;
        Place place=location(player,level,pos);
        String own=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        String claimed=ClaimEvents.claimKingdomNear(level,pos,0);
        String room="",realm="";
        if(!own.equals(claimed)&&(place==null||!own.equals(place.kingdom))){
            boolean village=place!=null&&place.zone!=Zone.REALM||level.isVillage(pos)
                ||!level.getEntitiesOfClass(Villager.class,player.getBoundingBox().inflate(48),Villager::isAlive).isEmpty();
            if(village){room=privateRoom(player,level);realm=place==null?ClaimEvents.villageAllegianceNear(level,pos):place.kingdom;}
        }
        RoomProbe result=new RoomProbe(dimension,pos.immutable(),now+20,room,realm);
        ROOM_PROBES.put(player.getUUID(),result);return result;
    }
    private static String privateRoom(ServerPlayer player,ServerLevel level){
        BlockPos feet=player.blockPosition();
        final BlockPos origin=level.getBlockState(feet.below()).is(net.minecraft.tags.BlockTags.BEDS)?feet.below():feet;
        java.util.Set<BlockPos> encountered=new java.util.HashSet<>();
        boolean room=PrivateRoomRules.enclosed((x,z)->{
            BlockPos pos=origin.offset(x,0,z);if(!level.hasChunkAt(pos))return PrivateRoomRules.Cell.EXTERIOR;
            var block=level.getBlockState(pos);
            if(block.is(net.minecraft.tags.BlockTags.BEDS)){
                BlockPos head=block.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    &&block.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT
                    ?pos.relative(block.getValue(net.minecraft.world.level.block.BedBlock.FACING)):pos;
                encountered.add(head);
                return PrivateRoomRules.Cell.BED;
            }
            var shape=block.getCollisionShape(level,pos);
            if(block.is(net.minecraft.tags.BlockTags.DOORS)||(!shape.isEmpty()&&!PrivateRoomRules.lowObstacle(shape.max(net.minecraft.core.Direction.Axis.Y)))
                ||!level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty())return PrivateRoomRules.Cell.WALL;
            if(level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty())return PrivateRoomRules.Cell.EXTERIOR;
            boolean roof=false;for(int y=2;y<=5;y++)if(!level.getBlockState(pos.above(y)).getCollisionShape(level,pos.above(y)).isEmpty()){roof=true;break;}
            return roof?PrivateRoomRules.Cell.OPEN:PrivateRoomRules.Cell.EXTERIOR;
        });
        return room&&!encountered.isEmpty()?level.dimension().location()+"@"+encountered.stream().min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElseThrow().asLong():"";
    }
    public static void beforeStorageClick(ServerPlayer player,AbstractContainerMenu menu){
        Opened opened=OPENED.get(player.getUUID());
        if(opened!=null&&opened.menu==menu)CLICK_BEFORE.put(player.getUUID(),contents(menu,player));
    }
    public static void afterStorageClick(ServerPlayer player,AbstractContainerMenu menu){
        Map<Variant,Integer> before=CLICK_BEFORE.remove(player.getUUID());Opened opened=OPENED.get(player.getUUID());
        if(before==null||opened==null||opened.menu!=menu)return;
        int count=ConductRules.removed(before,contents(menu,player));
        if(count>0&&player.level() instanceof ServerLevel level){
            crime(player,level,opened.pos,opened.kingdom,"theft","Theft: "+count+" items",count,count,count);
            VillageMomentTracker.observed(player,level,opened.pos,"theft","chest");
        }
    }
    static void clearSession() {
        CACHE.clear();PENDING.clear();OPENED.clear();CLICK_BEFORE.clear();TRESPASS.clear();ROOM_PROBES.clear();PENALTY_COUNTERS.clear();INFLUENCE_WARNINGS.clear();LAST_TERRITORY.clear();
        countersDay=Long.MIN_VALUE;
    }
    TerritoryConduct() {}
    private enum Zone { REALM, VILLAGE, HOLD }
    private record Place(String kingdom,Zone zone) {}
    private record Cache(String dimension,int chunkX,int chunkZ,long expires,Place place) {}
    private record Pending(String kingdom,Zone zone,long tick,Container source,BlockPos pos) {}
    private record Opened(String kingdom,AbstractContainerMenu menu,BlockPos pos) {}
    private static final Map<UUID,Cache> CACHE=new HashMap<>();
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private static final Map<UUID,Opened> OPENED=new HashMap<>();
    private static final Map<String,Integer> PENALTY_COUNTERS=new LinkedHashMap<>();
    private static final Map<String,Long> INFLUENCE_WARNINGS=new LinkedHashMap<>();
    private static long countersDay=Long.MIN_VALUE;

    private static String virtualHoldingAt(ServerLevel level,BlockPos pos) {
        String dimension=level.dimension().location().toString();
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(level.getServer()).kingdoms.values())
            for(NpcKingdomManager.Territory t:k.territories){
                if(!dimension.equals(t.dimension))continue;
                int radius=Math.max(3,t.sizeChunks)*8;
                if(Math.abs(pos.getX()-t.x)<=radius&&Math.abs(pos.getZ()-t.z)<=radius)
                    return "npc:"+k.name.toLowerCase(java.util.Locale.ROOT);
            }
        return "";
    }
    static boolean inNpcHolding(ServerLevel level,BlockPos pos){return ClaimEvents.claimKingdomNear(level,pos,0).startsWith("npc:")||!virtualHoldingAt(level,pos).isBlank();}
    static boolean military(Entity entity){return !entity.getPersistentData().getString("BannerClaimNpcPatrol").isBlank()||!entity.getPersistentData().getString("BannerClaimNpcGarrison").isBlank();}
    private static Place location(ServerPlayer player,ServerLevel level,BlockPos pos) {
        long now=level.getGameTime();
        String dimension=level.dimension().location().toString();
        int cx=pos.getX()>>4,cz=pos.getZ()>>4;
        Cache cache=CACHE.get(player.getUUID());
        if(cache!=null&&cache.expires>now&&cache.chunkX==cx&&cache.chunkZ==cz
            &&cache.dimension.equals(dimension))return cache.place;
        String owner=ClaimEvents.claimKingdomNear(level,pos,0);
        Place result;
        if(owner.startsWith("npc:"))result=new Place(owner,Zone.HOLD);
        else if(!owner.isBlank())result=null; // another kingdom's actual holding
        else {
            String virtualHold=virtualHoldingAt(level,pos);
            if(!virtualHold.isBlank())result=new Place(virtualHold,Zone.HOLD);
            else {
                String village=WorldChronicle.knownVillageNear(level,pos);
                if(village.startsWith("npc:"))result=new Place(village,Zone.VILLAGE);
                else if(!village.isBlank())result=null;
                else {
                    String kingdom=ClaimEvents.villageAllegianceNear(level,pos);
                    if(!kingdom.startsWith("npc:"))result=null;
                    else {
                        // Only once per cached player/chunk/10s: an actual
                        // nearby villager makes this a settlement, even before
                        // its bell has been registered with the Chronicle.
                        boolean settlement=!level.getEntitiesOfClass(Villager.class,
                            new AABB(pos).inflate(48.0),Villager::isAlive).isEmpty();
                        result=new Place(kingdom,settlement?Zone.VILLAGE:Zone.REALM);
                    }
                }
            }
        }
        // Recheck at most every 10 seconds per player/chunk; not on every block.
        CACHE.put(player.getUUID(),new Cache(dimension,cx,cz,now+200L,result));
        return result;
    }
    private static boolean permitted(ServerPlayer player,String kingdom) {
        MinecraftServer server=player.server;
        String own=DiplomacyManager.socialIdentity(server,player.getUUID());
        return own.equals(kingdom) || (!DiplomacyManager.isAtWar(server,own,kingdom)
            &&DiplomacyManager.score(server,own,kingdom)>=26);
    }
    private static void penalty(ServerPlayer player,BlockPos pos,Place place,boolean breaking) {
        if(place==null||permitted(player,place.kingdom))return;
        // An actual non-NPC claim overrides surrounding NPC influence for land use.
        String actualOwner=ClaimEvents.claimKingdomNear(player.serverLevel(),pos,0);
        if(!actualOwner.isBlank()&&!actualOwner.startsWith("npc:"))return;
        long today=player.server.overworld().getGameTime()/24000L;
        if(countersDay!=today){PENALTY_COUNTERS.clear();countersDay=today;}
        int threshold=switch(place.zone){
            case REALM -> breaking?16:32;
            case VILLAGE -> breaking?4:8;
            case HOLD -> breaking?2:4;
        };
        int maxPoints=switch(place.zone){case REALM -> 8;case VILLAGE -> 16;case HOLD -> 30;};
        String key=player.getUUID()+"|"+place.kingdom+"|"+place.zone+"|"+breaking;
        int before=PENALTY_COUNTERS.getOrDefault(key,0);
        if(PENALTY_COUNTERS.size()>1024)PENALTY_COUNTERS.clear();
        int next=Math.min(threshold*maxPoints,before+1);PENALTY_COUNTERS.put(key,next);
        long grievance=before<threshold*maxPoints&&next%threshold==0?10:0;
        if(place.zone==Zone.REALM){
            // The server still accounts for every qualifying act. Only important
            // feedback is shown in wilderness influence, avoiding per-block spam.
            if(grievance>0)crime(player,player.serverLevel(),player.blockPosition(),place.kingdom,
                breaking?"vandalism":"encroachment",breaking?"Unauthorized block broken":"Unauthorized block placed",
                threshold,breaking?2:1,grievance);
            else {
                String warningKey=player.getUUID()+"|"+place.kingdom;
                long now=player.serverLevel().getGameTime();
                Long previous=INFLUENCE_WARNINGS.get(warningKey);
                if(previous==null||now-previous>=24000L){
                    if(INFLUENCE_WARNINGS.size()>1024)INFLUENCE_WARNINGS.clear();LAST_TERRITORY.clear();
                    INFLUENCE_WARNINGS.put(warningKey,now);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Within "+place.kingdom.replace("npc:","")+" influence: altering wilderness may lower relations."),true);
                }
            }
        }else crime(player,player.serverLevel(),player.blockPosition(),place.kingdom,breaking?"vandalism":"encroachment",
            breaking?"Unauthorized block broken":"Unauthorized block placed",1,breaking?2:1,grievance);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if(event.isCanceled()||!(event.getLevel() instanceof ServerLevel level)
            ||!(event.getEntity() instanceof ServerPlayer player))return;
        if(level.getBlockEntity(event.getPos()) instanceof net.minecraft.world.level.block.entity.BlockEntity entity
            &&entity instanceof Container){entity.getPersistentData().putUUID("bannerclaim_storage_owner",player.getUUID());entity.setChanged();}
        var placed=level.getBlockState(event.getPos());
        if(!(placed.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock)&&!placed.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))penalty(player,event.getPos(),location(player,level,event.getPos()),false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onBreak(BlockEvent.BreakEvent event) {
        if(event.isCanceled()||!(event.getLevel() instanceof ServerLevel level)
            ||!(event.getPlayer() instanceof ServerPlayer player))return;
        penalty(player,event.getPos(),location(player,level,event.getPos()),true);
    }
    // Send only a player's own public land status, and only when it changes.
    private static final Map<UUID,TerritoryStatusPayload> LAST_TERRITORY=new HashMap<>();
    @SubscribeEvent public void onTerritoryStatus(ServerTickEvent.Post event){
        MinecraftServer server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server==null||server.getTickCount()%40!=0)return;
        for(ServerPlayer player:server.getPlayerList().getPlayers()){
            ServerLevel level=player.serverLevel();BlockPos pos=player.blockPosition();
            String owner=ClaimEvents.claimKingdomNear(level,pos,0);
            Place place=location(player,level,pos);
            boolean ownClaim=!owner.isBlank()&&!owner.startsWith("npc:");
            String area=place==null?"Wilderness":switch(place.zone){case HOLD->"Claimed holding";case VILLAGE->"Village";case REALM->"Influence zone";};
            String influence=place==null?"":place.kingdom;
            boolean allowed=ownClaim||place==null||permitted(player,place.kingdom);
            // The same local goodwill and familiarity shown on the public board.
            // This read-only lookup creates no village state and runs only every 40 ticks.
            WorldChronicle.VillageCard village=WorldChronicle.villageCardAt(player,level,pos,
                place!=null&&place.zone==Zone.VILLAGE);
            TerritoryStatusPayload state=village==null
                ?new TerritoryStatusPayload(owner,influence,area,allowed,"","",0,0)
                :new TerritoryStatusPayload(owner,village.allegiance(),
                    area.equals("Wilderness")?"Village":area,allowed,village.name(),
                    village.sentiment(),village.goodwillHundredths(),village.familiarity());
            if(!state.equals(LAST_TERRITORY.get(player.getUUID()))){
                LAST_TERRITORY.put(player.getUUID(),state);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,state);
            }
        }
        LAST_TERRITORY.keySet().retainAll(server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).toList());
    }
    @SubscribeEvent public void onContainerClick(PlayerInteractEvent.RightClickBlock event) {
        if(!(event.getLevel() instanceof ServerLevel level)
            ||!(event.getEntity() instanceof ServerPlayer player))return;
        if(event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||event.isCanceled())return;
        PENDING.remove(player.getUUID());
        if(!(level.getBlockEntity(event.getPos()) instanceof Container))return;
        var entity=level.getBlockEntity(event.getPos());
        boolean personal=entity.getPersistentData().hasUUID("bannerclaim_storage_owner")
            &&entity.getPersistentData().getUUID("bannerclaim_storage_owner").equals(player.getUUID());
        var state=level.getBlockState(event.getPos());
        if(personal&&state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
            &&state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE){
            var other=level.getBlockEntity(event.getPos().relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state)));
            personal=other!=null&&other.getPersistentData().hasUUID("bannerclaim_storage_owner")
                &&other.getPersistentData().getUUID("bannerclaim_storage_owner").equals(player.getUUID());
        }
        if(personal)return;
        // Opening a chest is not theft. Nearby witnesses can nevertheless
        // comment on the action without changing diplomacy or renown.
        if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)
            VillageMomentTracker.observed(player,level,event.getPos(),"open","chest");
        Place place=location(player,level,event.getPos());
        if(place==null||place.zone==Zone.REALM||DiplomacyManager.socialIdentity(player.server,player.getUUID()).equals(place.kingdom))return;
        // Match this source to its menu; charge withdrawals during each player click.
        PENDING.put(player.getUUID(),new Pending(place.kingdom,place.zone,level.getGameTime(),(Container)entity,event.getPos().immutable()));
    }
    private static Map<Variant,Integer> contents(AbstractContainerMenu menu,ServerPlayer player) {
        Map<Variant,Integer> result=new HashMap<>();
        for(Slot slot:menu.slots){
            if(slot.container==player.getInventory())continue;
            ItemStack stack=slot.getItem();
            if(!stack.isEmpty())result.merge(new Variant(stack.getItem(),stack.getComponentsPatch()),
                stack.getCount(),Integer::sum);
        }
        return result;
    }
    @SubscribeEvent public void onContainerOpen(PlayerContainerEvent.Open event) {
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        Pending p=PENDING.remove(player.getUUID());
        if(p==null||player.level().getGameTime()-p.tick>10)return;
        if(event.getContainer().slots.stream().noneMatch(slot->slot.container==p.source
            ||slot.container instanceof net.minecraft.world.CompoundContainer combined&&combined.contains(p.source)))return;
        OPENED.put(player.getUUID(),new Opened(p.kingdom,event.getContainer(),p.pos));
        ConductFeedback.show(player,"Private settlement storage","Taking items affects village standing and kingdom relations",false);
    }
    @SubscribeEvent public void onContainerClose(PlayerContainerEvent.Close event) {
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        OPENED.remove(player.getUUID());CLICK_BEFORE.remove(player.getUUID());
    }
    @SubscribeEvent public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id=event.getEntity().getUUID();CACHE.remove(id);PENDING.remove(id);OPENED.remove(id);CLICK_BEFORE.remove(id);
        TRESPASS.remove(id);
        ROOM_PROBES.remove(id);
    }
    @SubscribeEvent public void onTrespass(ServerTickEvent.Post event){
        for(ServerPlayer player:event.getServer().getPlayerList().getPlayers()){
            if(player.isCreative()||player.isSpectator()){TRESPASS.remove(player.getUUID());ROOM_PROBES.remove(player.getUUID());continue;}
            ServerLevel level=player.serverLevel();RoomProbe probe=probeRoom(player,level);
            String room=probe.room;Trespass previous=TRESPASS.get(player.getUUID());long now=level.getGameTime();
            if(room.isBlank()){TRESPASS.remove(player.getUUID());continue;}
            if(previous==null||!previous.room.equals(room)||now>=previous.next){
                crime(player,level,player.blockPosition(),probe.realm,"trespass","Trespassing in a private home",1,1,1);
                TRESPASS.put(player.getUUID(),new Trespass(room,now+20));
            }
        }
    }
    /** Hostile village defenders react only near an actual NPC village, never
     * globally. One nearby-golem check every five seconds per online player. */
    @SubscribeEvent public void onDefenders(ServerTickEvent.Post event) {
        MinecraftServer server=event.getServer();
        if(server.getTickCount()%100!=0)return;
        for(ServerPlayer player:server.getPlayerList().getPlayers()){
            if(player.isCreative()||player.isSpectator())continue;
            if(!(player.level() instanceof ServerLevel level))continue;
            clearPardonedDefenders(player);
            String village=WorldChronicle.knownVillageNear(level,player.blockPosition());
            String mine=DiplomacyManager.socialIdentity(server,player.getUUID());
            // Unregistered villages can still defend themselves. Only when
            // already in a hostile NPC realm do we look for a nearby villager.
            boolean registered=village.startsWith("npc:");
            if(!registered)village=ClaimEvents.villageAllegianceNear(level,player.blockPosition());
            if(!village.startsWith("npc:")||(!DiplomacyManager.isAtWar(server,mine,village)
                &&WorldChronicle.localStandingAt(player,level,player.blockPosition())>-50))continue;
            for(IronGolem golem:level.getEntitiesOfClass(IronGolem.class,
                    player.getBoundingBox().inflate(24.0),g->g.isAlive()&&!g.isPlayerCreated())){
                if(pardonedAt(player,golem))continue;
                if(!registered && level.getEntitiesOfClass(Villager.class,
                    golem.getBoundingBox().inflate(32.0),Villager::isAlive).isEmpty())continue;
                if(golem.getTarget()==null||golem.getTarget() instanceof ServerPlayer)
                    golem.setTarget(player);
            }
        }
    }
    private static boolean pardonedAt(ServerPlayer player,IronGolem golem){
        if(!DeedTitleManager.hasLocalPardons(player)||!(golem.level() instanceof ServerLevel level))return false;
        String realm=ClaimEvents.villageAllegianceNear(level,golem.blockPosition());String own=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        return !DiplomacyManager.isAtWar(player.server,own,realm)&&DeedTitleManager.locallyPardoned(player,realm,WorldChronicle.standingVillageKey(level,golem.blockPosition()));
    }
    static void clearPardonedDefenders(ServerPlayer player){
        if(!DeedTitleManager.hasLocalPardons(player))return;
        for(IronGolem golem:player.serverLevel().getEntitiesOfClass(IronGolem.class,player.getBoundingBox().inflate(32),g->g.isAlive()&&!g.isPlayerCreated()))
            if((golem.getTarget()==player||player.getUUID().equals(golem.getPersistentAngerTarget()))&&pardonedAt(player,golem))golem.stopBeingAngry();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void onPardonedTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.getEntity() instanceof IronGolem golem&&!golem.isPlayerCreated()&&event.getNewAboutToBeSetTarget() instanceof ServerPlayer player&&pardonedAt(player,golem)){
            if(golem.getTarget()==player||player.getUUID().equals(golem.getPersistentAngerTarget()))golem.stopBeingAngry();event.setCanceled(true);
        }
    }
    /** Killing kingdom soldiers starts hostilities. Civilian deaths use local crime rules. */
    static void subjectKilled(ServerLevel level,UUID killer,String victimKingdom){
        if(killer==null||victimKingdom==null||victimKingdom.isBlank())return;
        String own=DiplomacyManager.socialIdentity(level.getServer(),killer);
        if(own.isBlank()||own.equals(victimKingdom))return;
        DiplomacyManager.recordHostileAction(level.getServer(),killer,victimKingdom,-12);
        DiplomacyManager.declareWar(level.getServer(),own,victimKingdom,true);
        ServerPlayer actor=level.getServer().getPlayerList().getPlayer(killer);
        if(actor!=null)ConductFeedback.show(actor,"Killed kingdom forces","Relations worsened; kingdoms are now at war",true);
    }
    static UUID playerKiller(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event,
                             ServerLevel level) {
        UUID id=EnvironmentalResponsibility.responsible(event.getEntity(),event.getSource());
        return id!=null&&level.getServer().getPlayerList().getPlayer(id)!=null?id:null;
    }
}

