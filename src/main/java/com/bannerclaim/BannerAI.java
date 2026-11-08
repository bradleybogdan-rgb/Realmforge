package com.bannerclaim;

import dev.bannerpath.core.Grid;
import dev.bannerpath.core.Grid.Pos;
import dev.bannerpath.core.RouteService;
import dev.bannerpath.neoforge.SnapshotBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * BannerAI: the sole authoritative physical regiment controller for player-kingdom,
 * NPC-kingdom, garrison and Regiment Lab soldiers. It owns the tactical frame,
 * group navigation, terrain recovery and formation slots. All species retain
 * native attacks and suitable locomotion adapters. One bounded route search is
 * active per regiment, never one pathfinder per individual infantry soldier.
 * All world/entity updates execute on the Minecraft server thread.
 */
final class BannerAI {
    private static final RouteService ROUTES=new RouteService(2,96);
    private static final Map<String,Company> COMPANIES=new HashMap<>();
    /** O(1) membership lookup for independent goals: a soldier has one movement owner. */
    private static final Map<UUID,String> REGIMENT_OF=new HashMap<>();
    // The HYW model-facing convention is a property of the registered entity
    // type, not of each soldier. Cache type identity, never actual mob instances.
    private static final Map<net.minecraft.world.entity.EntityType<?>,Boolean> HYW_FACING_TYPES=
        new IdentityHashMap<>();
    private static boolean CACHE_MODEL_FACING_TYPES=true;
    private static long facingTypeCacheHits, facingTypeCacheMisses;
    private static long flyingFormationTicks,largeFormationTicks,labAuthorityFrames,commanderOrders;
    private static long compressedTravelTicks,corridorTravelTicks,assistedClimbTicks;
    private static final Map<UUID,Double> ORIGINAL_STEP_HEIGHT=new HashMap<>();
    private static long routedTicks,routeTransitions,rallies;
    private static long labControllerNanos;
    static long labControllerNanos(){return labControllerNanos;}
    /** Operator diagnostics: counts are pulled from the actual running AI registry.
     * There is no player/NPC/Lab movement branch to reconcile. */
    static String status(){
        int player=0,npc=0,garrison=0,lab=0,members=0,searching=0;
        long centerReanchors=0,blockedSegments=0;
        for(var entry:COMPANIES.entrySet()){
            String key=entry.getKey();Company c=entry.getValue();
            if(key.startsWith("player:"))player++;
            else if(key.startsWith("npc-garrison:"))garrison++;
            else if(key.startsWith("npc:"))npc++;
            else if(key.startsWith("lab:"))lab++;
            members+=c.slotById.size();
            centerReanchors+=c.centerReanchors;blockedSegments+=c.blockedCenterSegments;
            if(c.pending||c.terrainSearch!=null)searching++;
        }
        long sleeping=COMPANIES.values().stream().filter(c->c.sleeping).count();
        return "BannerAI regiments: War Council="+player+", NPC="+npc+
            ", NPC garrisons="+garrison+", Regiment Lab="+lab+
            "; registered soldier slots="+members+", route searches="+searching+
            "; center tree recoveries="+centerReanchors+", blocked center segments="+blockedSegments+
            "; settled/sleeping regiments="+sleeping+
            "; all use the same movement/tactical controller.";
    }
    /** Snapshot soldier IDs near a player without walking the loaded entity registry.
     * This metadata is only for optional client LOD rendering. */
    static java.util.List<UUID> renderSoldierIds(ServerLevel level,Vec3 position,double distance,int limit){
        java.util.ArrayList<UUID> ids=new java.util.ArrayList<>();
        double radiusSquared=distance*distance;
        for(Company c:COMPANIES.values()){
            if(c.level!=level || c.center==null)continue;
            if(c.center.distanceToSqr(position)>radiusSquared)continue;
            for(UUID id:c.slotById.keySet()){
                Entity entity=level.getEntity(id);
                if(entity!=null && !entity.isRemoved() && entity.distanceToSqr(position)<=radiusSquared){
                    ids.add(id);
                    if(ids.size()>=limit)return ids;
                }
            }
        }
        return ids;
    }
    static boolean manages(String key){return COMPANIES.containsKey(key);}
    static boolean manages(Mob mob){return REGIMENT_OF.containsKey(mob.getUUID());}
    static boolean formationManages(Mob mob){return manages(mob) && !isInNativeCombat(mob);}
    static boolean isNativeCombatant(Mob mob){return isInNativeCombat(mob);}
    static long totalControllerNanos(){return profileNanos;}
    static long totalControllerTicks(){return profileTicks;}
    static double integrity(String key){Company c=COMPANIES.get(key);return c==null?100:c.integrity;}
    static boolean routed(String key){Company c=COMPANIES.get(key);return c!=null&&c.broken;}
    static int columns(String key){Company c=COMPANIES.get(key);return c==null?0:c.columns;}
    static int rows(String key){Company c=COMPANIES.get(key);return c==null?0:c.rows;}
    static String formation(String key){Company c=COMPANIES.get(key);return c==null?"square":c.formation;}


    /** The vanilla entity-push hook calls this only for regiment mobs. Normal
     * terrain collision is untouched. Contact disables phasing immediately.
     * Both regiments must be allied; lab's explicit opponent rosters override it. */
    static boolean allowFriendlyPassThrough(Mob a,Mob b){
        if(a.level().isClientSide() || a.level()!=b.level())return false;
        String ka=REGIMENT_OF.get(a.getUUID()),kb=REGIMENT_OF.get(b.getUUID());
        if(ka==null||kb==null)return false;
        Company ca=COMPANIES.get(ka),cb=COMPANIES.get(kb);
        if(ca==null||cb==null||ca.broken||cb.broken)return false;
        // Contact with an enemy must not turn allied bodies into obstacles.
        // A global engaged/nativeCombatant flag was permanently disabling friendly
        // pass-through in ordinary Regiment Lab battles.
        if(ka.equals(kb))return true;
        if(ca.authorizedEnemies.contains(b.getUUID())||cb.authorizedEnemies.contains(a.getUUID()))return false;
        // Lab regiments carry opponent rosters even when their own side is friendly.
        // A populated enemy roster must NOT disable passing through fellow allies.
        // Only explicitly opposed units are blocked, independently of side counts.
        if(ca.laboratory || cb.laboratory)return ca.laboratory && cb.laboratory;
        // HYW stores its actual commander ownership on BaseCombatEntity rather
        // than BannerClaimOwner NBT. Read it through the existing optional adapter.
        UUID ownerA=MobUnitBridge.owner(a),ownerB=MobUnitBridge.owner(b);
        if(ownerA==null)ownerA=HywMobOrders.owner(a);
        if(ownerB==null)ownerB=HywMobOrders.owner(b);
        if(ownerA!=null && ownerB!=null && (ownerA.equals(ownerB)
            || DiplomacyManager.alliedOwners(a.getServer(),ownerA,ownerB)))return true;
        return MobUnitBridge.allies(a.getServer(),a,b) || a.isAlliedTo(b);
    }

    private static boolean isInNativeCombat(Mob mob){
        String key=REGIMENT_OF.get(mob.getUUID());
        Company c=key==null?null:COMPANIES.get(key);
        return c!=null && c.nativeCombatants.contains(mob.getUUID());
    }

    /** Damage is adjusted at the real Minecraft damage event, with the same
     * formation multipliers used by player, NPC and Regiment Lab regiments. */
    @SubscribeEvent public static void onFormationDamage(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        if(event.getEntity().level().isClientSide())return;
        var source=event.getSource();
        boolean projectile=source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE);
        boolean explosion=source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION);
        double multiplier=1;
        if(event.getEntity() instanceof Mob defender){
            String key=REGIMENT_OF.get(defender.getUUID());
            Company c=key==null?null:COMPANIES.get(key);
            if(c!=null&&!c.broken){
                if(c.sleeping)idleWakeDamageEvents++;
                c.wake();
                Entity attacker=source.getEntity();
                double dot=attacker==null||c.center==null?0:
                    (attacker.getX()-c.center.x)*Math.sin(c.heading)
                    +(attacker.getZ()-c.center.z)*Math.cos(c.heading);
                boolean eligible=formationEligible(c,c.formation);
                multiplier*=RegimentFormationRules.incoming(c.formation,projectile,explosion,
                    dot>1,dot< -1,eligible);
            }
        }
        Entity attacker=source.getEntity();
        if(attacker!=null){
            String key=REGIMENT_OF.get(attacker.getUUID());
            Company c=key==null?null:COMPANIES.get(key);
            if(c!=null&&!c.broken && formationEligible(c,c.formation)){
                boolean charge=c.level.getGameTime()<=c.chargeExpires;
                multiplier*=RegimentFormationRules.outgoing(c.formation,projectile,explosion,charge);
            }
        }
        if(multiplier!=1)event.setAmount((float)(event.getAmount()*multiplier));
    }
    private static boolean formationEligible(Company c,String kind){
        int minimum=switch(kind){case "shield_wall","pike_hedge","volley_line" -> 60;
            case "schiltron" -> 50;default -> 0;};
        if(minimum==0)return true;
        long now=c.level.getGameTime();
        // Equipment validity is stable over ordinary ticks. Limit the full
        // 50-entity equipment scan to once per second per regiment, including
        // large projectile bursts that span consecutive ticks. Refit/death and
        // formation changes invalidate the cache explicitly or within 1 s.
        if(c.eligibilityCheckedAt!=Long.MIN_VALUE
            && now>=c.eligibilityCheckedAt && now-c.eligibilityCheckedAt<20
            && kind.equals(c.eligibilityKind))return c.eligibilityPercent>=minimum;
        // Damage and movement events may occur many times per tick; sample once.
        int eligible=0,total=0;
        for(UUID id:c.slotById.keySet()){
            Entity entity=c.level.getEntity(id);
            if(!(entity instanceof Mob mob)||!mob.isAlive())continue;
            total++;
            var main=mob.getMainHandItem();var off=mob.getOffhandItem();
            boolean shield=main.getItem() instanceof net.minecraft.world.item.ShieldItem
                ||off.getItem() instanceof net.minecraft.world.item.ShieldItem;
            boolean pole=weaponIsPolearm(main)||weaponIsPolearm(off);
            boolean ranged=main.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                ||off.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                ||mob instanceof net.minecraft.world.entity.monster.RangedAttackMob;
            boolean qualifies=switch(kind){
                case "shield_wall" -> shield;
                case "pike_hedge","schiltron" -> pole;
                case "volley_line" -> ranged;
                default -> true;
            };
            if(qualifies)eligible++;
        }
        c.eligibilityKind=kind;c.eligibilityCheckedAt=now;
        c.eligibilityPercent=total==0?0:(100*eligible/total);
        return c.eligibilityPercent>=minimum;
    }
    private static boolean weaponIsPolearm(net.minecraft.world.item.ItemStack item){
        if(item.isEmpty())return false;
        String path=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        return path.contains("spear")||path.contains("pike")||path.contains("halberd")
            ||path.contains("glaive")||path.contains("polearm");
    }
    static boolean canSelectFormation(String key,String kind){
        Company c=COMPANIES.get(key);
        return c!=null&&formationEligible(c,kind);
    }
    private static final int WINDOW=49, HALF=24;
    private static final double SPEED=0.29;
    // Loaded physical company movement uses BannerFlow's brisk leader pace.
    // Keep virtual/campaign synchronization under separate validation.
    private static final double CAMPAIGN_MARCH_SPEED=0.24;
    // Performance pass knobs: revert individually without changing combat rules.
    private static boolean IDLE_SLEEP_ENABLED=true;
    private static final int IDLE_POLL_TICKS=10; // 2 Hz formation maintenance once settled
    private static final int IDLE_SETTLE_FRAMES=3;
    private static final double IDLE_SLOT_TOLERANCE=0.45;
    private static boolean CACHE_COMPLEX_SLOTS=true;
    private static boolean SKIP_SETTLED_TERRAIN_PROBES=true;
    private static boolean STOP_IDLE_NAV_REPEATS=true;

    /** Runtime switches for the regression controls registered by RegimentLab.
     * No config or save data is changed; all settings reset at server startup. */
    static String performanceStatus(){
        return "BannerAI performance: idle="+onOff(IDLE_SLEEP_ENABLED)
            +", goals="+onOff(RegimentNativeGoalControl.ENABLED)
            +", terrain="+onOff(SKIP_SETTLED_TERRAIN_PROBES)
            +", slots="+onOff(CACHE_COMPLEX_SLOTS)
            +", nav="+onOff(STOP_IDLE_NAV_REPEATS)
            +", sync="+onOff(PatrolManager.SKIP_UNCHANGED_SNAPSHOTS)
            +", sweep="+onOff(PatrolManager.RARE_DUPLICATE_SWEEPS)
            +", facing="+onOff(CACHE_MODEL_FACING_TYPES)
            +", markers="+onOff(PatrolManager.FAST_VISIBILITY_MARKERS)
            +", virtualize="+onOff(PatrolManager.TARGETED_VIRTUALIZATION);
    }
    private static String onOff(boolean enabled){return enabled?"on":"off";}
    static void performanceToggle(String feature,boolean enabled){
        switch(feature){
            case "idle" -> setIdleSleep(enabled);
            case "goals" -> RegimentNativeGoalControl.setEnabled(enabled);
            case "terrain" -> SKIP_SETTLED_TERRAIN_PROBES=enabled;
            case "slots" -> setSlotCache(enabled);
            case "nav" -> STOP_IDLE_NAV_REPEATS=enabled;
            case "sync" -> PatrolManager.setSkipUnchangedSnapshots(enabled);
            case "sweep" -> PatrolManager.RARE_DUPLICATE_SWEEPS=enabled;
            case "facing" -> {CACHE_MODEL_FACING_TYPES=enabled;HYW_FACING_TYPES.clear();}
            case "markers" -> PatrolManager.FAST_VISIBILITY_MARKERS=enabled;
            case "virtualize" -> PatrolManager.TARGETED_VIRTUALIZATION=enabled;
            case "all" -> {
                setIdleSleep(enabled);
                RegimentNativeGoalControl.setEnabled(enabled);
                SKIP_SETTLED_TERRAIN_PROBES=enabled;
                setSlotCache(enabled);
                STOP_IDLE_NAV_REPEATS=enabled;
                PatrolManager.setSkipUnchangedSnapshots(enabled);
                PatrolManager.RARE_DUPLICATE_SWEEPS=enabled;
                CACHE_MODEL_FACING_TYPES=enabled;HYW_FACING_TYPES.clear();
                PatrolManager.FAST_VISIBILITY_MARKERS=enabled;
                PatrolManager.TARGETED_VIRTUALIZATION=enabled;
            }
            default -> throw new IllegalArgumentException("Unknown performance feature: "+feature);
        }
    }
    private static void setIdleSleep(boolean enabled){
        IDLE_SLEEP_ENABLED=enabled;
        if(!enabled)for(Company regiment:COMPANIES.values())regiment.wake();
    }
    private static void setSlotCache(boolean enabled){
        CACHE_COMPLEX_SLOTS=enabled;
        for(Company regiment:COMPANIES.values())regiment.rebuildSlotOffsets();
    }

    // Every physical route is owned by the regiment center. Edge soldiers only
    // inform formation progress and slot recovery; never steer the center through a trunk.
    private static final int STALL_CHECK_TICKS=12;
    private static final double STALL_DISTANCE=0.24;
    private static final double LOOK_AHEAD=4.0;
    private static final int PROBE_COUNT=5;
    private static MinecraftServer serverSession;
    private static long profileTicks,profileNanos,profileCombatTicks,profileMembers,profileLastReport;
    private static long tacticalFrames,tacticalDecisions,tacticalContacts,tacticalPursuits,tacticalRefreshes;
    private static long tacticalFrontContacts,tacticalFlankContacts,tacticalRearContacts;
    private static long threatFrontFrames,threatFlankFrames,threatRearFrames;
    private static long productionControlledSoldierTicks,productionNativeSoldierTicks;
    private static long rankReinforcements;
    private static long idleSleepingRegimentTicks,idleSkippedSoldierTicks,idleWakeDamageEvents;
    private static long settledTerrainProbesSkipped,nativeNavigationStopsAvoided;
    private static long idleSettles,idleWakes;
    /** Only actively position-controlled troops receive movement-hazard protection.
     * Damage from an enemy or while acting under native combat remains intact. */
    private static final Set<UUID> FORMATION_CONTROLLED=new HashSet<>();
    /** Last production-controller window, collected in the actual deployed march tick. */
    static String productionCombatProfile(){
        long n=profileTicks,physicalReplans=0;
        for(Company c:COMPANIES.values())physicalReplans+=c.physicalRouteFailures;
        return "production_controller_ticks="+n+",mean_ms="+(n==0?0:(profileNanos/1_000_000.0/n))
            +",engaged_company_ticks="+profileCombatTicks+",soldier_samples="+profileMembers
            +",frontline_native_contacts="+tacticalFrontContacts+",flank_native_contacts="+tacticalFlankContacts+",rear_native_contacts="+tacticalRearContacts
            +",shared_tactical_frames="+tacticalFrames+",shared_decisions="+tacticalDecisions
            +",contact_decisions="+tacticalContacts+",native_pursuit_decisions="+tacticalPursuits
            +",shared_nav_refresh_opportunities="+tacticalRefreshes
            +",threat_front_frames="+threatFrontFrames+",threat_flank_frames="+threatFlankFrames
            +",threat_rear_frames="+threatRearFrames
            +",formation_soldier_ticks="+productionControlledSoldierTicks
            +",native_combat_soldier_ticks="+productionNativeSoldierTicks
            +",reinforced_slot_ticks="+rankReinforcements
            +",formation_flight_ticks="+flyingFormationTicks
            +",formation_large_ticks="+largeFormationTicks
            +",lab_authority_frames="+labAuthorityFrames
            +",commander_orders="+commanderOrders
            +",corridor_ticks="+corridorTravelTicks+",temporary_compression_ticks="+compressedTravelTicks
            +",assisted_climb_ticks="+assistedClimbTicks
            +",physical_lag_reroutes="+physicalReplans
            +",corner_follow_recoveries="+COMPANIES.values().stream().mapToLong(c->c.cornerSoldierRecoveries).sum()
            +",routed_regiment_ticks="+routedTicks
            +",route_transitions="+routeTransitions
            +",rallies="+rallies
            +",idle_regiment_ticks_skipped="+idleSleepingRegimentTicks
            +",idle_soldier_samples_avoided="+idleSkippedSoldierTicks
            +",idle_settles="+idleSettles+",idle_wakes="+idleWakes
            +",idle_damage_wakes="+idleWakeDamageEvents
            +",settled_terrain_probes_skipped="+settledTerrainProbesSkipped
            +",navigation_stops_avoided="+nativeNavigationStopsAvoided
            +",facing_type_cache_hits="+facingTypeCacheHits
            +",facing_type_cache_misses="+facingTypeCacheMisses
            +",hyW_goals_suspended="+RegimentNativeGoalControl.suspendedCount()
            +",hyW_goals_restored="+RegimentNativeGoalControl.restoredCount()
            +RegimentBattlefieldGeneral.pathBudgetStatus()
            +PatrolManager.extraPerformanceStatus()
            +",lab_controller_ms="+(labControllerNanos/1_000_000.0);
    }
    /** On-demand only, so physical GameTest failures report genuine A*
     * waypoints and virtual center state without enabling hot-loop logging. */
    static String navigationDebug(String key){
        Company c=COMPANIES.get(key);
        if(c==null)return "regiment not registered: "+key;
        if(BannerFlowClean.enabled())return BannerFlowClean.debug(c);
        String route=c.route.isEmpty()?"none":("next="+
            c.route.get(Math.min(c.waypointIndex,c.route.size()-1))+
            ",last="+c.route.get(c.route.size()-1)+",length="+c.route.size());
        return "center="+c.center+",target="+c.targetX+","+c.targetZ+
            ",route="+route+",routeIndex="+c.waypointIndex+
            ",search="+(c.terrainSearch==null?"none":
                "expanded="+c.terrainSearch.expanded+",radius="+c.terrainSearch.radius+
                ",budget="+c.terrainSearch.budget+",goal="+
                c.terrainSearch.goalX+","+c.terrainSearch.goalZ)+
            ",retry="+c.retryAt+",probeFailures="+c.probeFailures+
            ",physicalDelay="+c.physicallyDelayedTicks+
            ",cornerRecoveries="+c.cornerSoldierRecoveries+
            ",stalledTroops="+c.motion.values().stream()
                .filter(m->m.noGainWindows>0).count()+
            ",centerNoProgressWindows="+c.centerNoProgressWindows+
            ",sharedRescueSearch="+(c.rejoinSearch==null?"none":
                c.rejoinSearch.expanded+"/"+c.rejoinSearch.budget)+
            ",sharedRescueWaypoints="+c.rejoinRoute.size()+
            ",arrivedAt="+c.arrivedAt+
            ",compression="+c.compressionBlend+",travelBlend="+c.travelBlend;
    }
    private BannerAI(){}

    private record OrderWaypoint(Vec3 position,Double heading){}
    static final class Company {
        final ServerLevel level;
        final NavigableMap<Integer,UUID> slots=new TreeMap<>();
        UUID[] orderedSlots=new UUID[0];
        int[] vacantRanks=new int[0];
        final Map<UUID,Integer> slotById=new HashMap<>();
        Vec3 center;
        String formation="square",eligibilityKind="";
        long eligibilityCheckedAt=Long.MIN_VALUE,chargeExpires;
        int eligibilityPercent;
        boolean marching=true;
        boolean engaged;
        boolean sleeping;
        int idleStableFrames;
        final int idlePhase;
        double maxSlotError;
        double[] cachedSlotSide=new double[0],cachedSlotBack=new double[0];
        boolean frontageOrdered;
        final Set<UUID> nativeCombatants=new HashSet<>();
        /** Death notifications are authoritative; unloaded members never compact ranks. */
        final Set<UUID> confirmedCasualties=new HashSet<>();
        /** Live only for operator-controlled lab tests, never overrides deployed diplomacy. */
        final Set<UUID> authorizedEnemies=new HashSet<>();
        // The battlefield general selects a whole enemy force; soldiers are
        // never allowed to expand this authorization with their own scans.
        final Set<UUID> generalEnemyRoster=new LinkedHashSet<>();
        boolean generalActive, generalAdvancing;
        long generalExpires;
        // One battlefield commander owns the path-search budget for all
        // participating NPC and player regiments, not per-regiment workers.
        long battlefieldRouteExpires;
        final ArrayDeque<OrderWaypoint> queuedOrders=new ArrayDeque<>();
        Double finalHeading;
        boolean manualOverride,attackMove;
        final boolean laboratory;
        boolean campaignRegiment;
        boolean broken;
        double integrity=100;
        int formationGraceTicks=180;
        int inRanksThisTick,threatSide;
        Vec3 lastThreat;
        int strategicX,strategicZ;
        boolean strategicMarching=true;

        final List<Mob> soldierScratch=new ArrayList<>();
        long combatIndividualTicks,formationIndividualTicks;
        int targetX,targetZ,waypointIndex,routeSerial;
        List<Pos> route=List.of();
        RegimentSharedTerrainPlanner.Search terrainSearch;
        boolean pending;
        long retryAt,lastProgressTick,lastAnchorSwitch;
        double progressX,progressZ,heading=Math.PI/2,angularStep;
        double anchorOffsetX,anchorOffsetZ;
        // The same traveled centerline used by the historical Lab is now owned
        // exclusively by BannerAI for every deployment type.
        final RegimentTravelCorridor corridor=new RegimentTravelCorridor();
        final Map<Integer,RegimentTravelCorridor.Pose> corridorPoses=new HashMap<>();
        boolean corridorActive;
        double travelBlend,compressionBlend,compressionTarget;
        // Distance, not time: rear ranks must clear a constriction before expanding.
        double compressionPassageRemaining;
        long lastCompressionSample,arrivedAt;
        // A single budgeted rescue route for physically separated troops.
        // Ordinary formations never request it; no independent A* per soldier.
        RegimentSharedTerrainPlanner.Search rejoinSearch;
        List<Pos> rejoinRoute=List.of();
        long rejoinRetryAt,rejoinRouteExpiresAt;
        double rejoinStartY,rejoinGoalX,rejoinGoalZ;
        int originalCount,columns,rows;
        RegimentFormationKernel.Bounds bounds;
        boolean initialized;
        int nextProbe,probeFailures,curvedTicks,smallSteers;
        int stalled,centerNoProgressWindows,replans,anchorSwitches,turnTicks;
        int physicallyDelayedTicks,physicalRouteFailures;
        long centerReanchors,blockedCenterSegments,cornerSoldierRecoveries;
        final Map<UUID,MotionSample> motion=new HashMap<>();
        final Map<UUID,RegimentLocalAvoidance.State> avoidance=new HashMap<>();
        int nudgeStarts,nudgeTicks;
        Company(ServerLevel level,Collection<UUID> members,int x,int z,boolean laboratory){
            this.laboratory=laboratory;
            this.level=level;targetX=x;targetZ=z;strategicX=x;strategicZ=z;
            this.idlePhase=Math.floorMod(members.hashCode(),IDLE_POLL_TICKS);
            assignMembers(members);
        }
        /** Roster updates happen every 40 ticks, not every formation tick. */
        void assignMembers(Collection<UUID> members){
            slots.clear();slotById.clear();
            int fallback=0;
            for(UUID id:members){
                Entity entity=level.getEntity(id);
                int slot=fallback;
                if(entity!=null){
                    var tag=entity.getPersistentData();
                    if(tag.contains("BannerClaimPatrolSlot"))slot=tag.getInt("BannerClaimPatrolSlot");
                    else if(tag.contains("BannerClaimNpcSlot"))slot=tag.getInt("BannerClaimNpcSlot");
                    else if(tag.contains("BannerClaimGarrisonSlot"))slot=tag.getInt("BannerClaimGarrisonSlot");
                }
                while(slots.containsKey(slot))slot++;
                slots.put(slot,id);slotById.put(id,slot);fallback++;
            }
            eligibilityCheckedAt=Long.MIN_VALUE;
            originalCount=Math.max(originalCount,slots.isEmpty()?0:slots.lastKey()+1);
            originalCount=Math.max(1,originalCount);
            // Preserve an expressly dragged frontage across the regular roster
            // reconciliation. Otherwise every replacement troop resets the shape.
            columns=frontageOrdered
                ?RegimentDeploymentMath.boundColumns(originalCount,columns)
                :RegimentFormationKernel.columns(originalCount);
            rows=RegimentFormationKernel.rows(originalCount,columns);
            bounds=RegimentFormationKernel.bounds(formation,columns,rows,originalCount);
            orderedSlots=new UUID[originalCount];
            vacantRanks=new int[columns];
            for(var slot:slots.entrySet())
                if(slot.getKey()>=0 && slot.getKey()<orderedSlots.length)
                    orderedSlots[slot.getKey()]=slot.getValue();
            rebuildSlotOffsets();wake();
        }
        void wake(){
            if(sleeping){idleWakes++;sleeping=false;}
            idleStableFrames=0;
        }
        void rebuildSlotOffsets(){
            if(!CACHE_COMPLEX_SLOTS || originalCount<=0){cachedSlotSide=new double[0];cachedSlotBack=new double[0];return;}
            if(formation.equals("line")||formation.equals("square")
                ||formation.equals("shield_wall")||formation.equals("pike_hedge")
                ||formation.equals("volley_line")||formation.equals("loose_order")){
                cachedSlotSide=new double[0];cachedSlotBack=new double[0];return;
            }
            cachedSlotSide=new double[originalCount];cachedSlotBack=new double[originalCount];
            for(int i=0;i<originalCount;i++){
                double[] coordinate=RegimentFormationKernel.slotOffset(formation,i,i/columns,
                    columns,rows,originalCount);
                cachedSlotSide[i]=coordinate[0];cachedSlotBack[i]=coordinate[1];
            }
        }
        void reset(){wake();route=List.of();waypointIndex=0;pending=false;routeSerial++;terrainSearch=null;retryAt=0;nextProbe=0;probeFailures=0;anchorOffsetX=0;anchorOffsetZ=0;angularStep=0;arrivedAt=0;centerNoProgressWindows=0;rejoinSearch=null;rejoinRoute=List.of();rejoinRetryAt=0;}
        void abandonRoute(){wake();route=List.of();waypointIndex=0;pending=false;routeSerial++;terrainSearch=null;retryAt=0;angularStep=0;}
    }
    private static final class MotionSample {
        double x,z,cornerX,cornerZ,progressX,progressZ,progressError;
        int stalled,noGainWindows;
        long cornerUntil,cornerNextSample,cornerProbeAt,progressWindowAt,
             recoveryPauseUntil,nextAvoidanceFlip;
        MotionSample(double x,double z){
            this.x=x;this.z=z;this.progressX=x;this.progressZ=z;
        }
    }
    static void clearSession(){profileTicks=profileNanos=profileCombatTicks=profileMembers=profileLastReport=0;
        tacticalFrames=tacticalDecisions=tacticalContacts=tacticalPursuits=tacticalRefreshes=0;
        tacticalFrontContacts=tacticalFlankContacts=tacticalRearContacts=0;
        threatFrontFrames=threatFlankFrames=threatRearFrames=0;
        productionControlledSoldierTicks=productionNativeSoldierTicks=rankReinforcements=0;
        routedTicks=routeTransitions=rallies=labControllerNanos=0;
        compressedTravelTicks=corridorTravelTicks=assistedClimbTicks=0;
        flyingFormationTicks=largeFormationTicks=labAuthorityFrames=commanderOrders=0;
        idleSleepingRegimentTicks=idleSkippedSoldierTicks=idleWakeDamageEvents=0;
        settledTerrainProbesSkipped=nativeNavigationStopsAvoided=idleSettles=idleWakes=0;
        facingTypeCacheHits=facingTypeCacheMisses=0;HYW_FACING_TYPES.clear();
        RegimentNativeGoalControl.clearAll();
        for(Company c:COMPANIES.values())for(UUID id:c.slotById.keySet())restoreStepHeight(c.level,id);
        ORIGINAL_STEP_HEIGHT.clear();
        FORMATION_CONTROLLED.clear();REGIMENT_OF.clear();for(Company c:COMPANIES.values())c.routeSerial++;COMPANIES.clear();ROUTES.invalidate();serverSession=null;}
    private static void ensureServer(MinecraftServer server){if(serverSession!=server){clearSession();serverSession=server;}}
    static void register(String key,ServerLevel level,Collection<UUID> soldiers,int x,int z){
        register(key,level,soldiers,x,z,null,null);
    }
    /** Optional physical spawn origin and facing use the same slot frame as the
     * controller. Ordinary NPC and Lab registrations still infer their origin. */
    static void register(String key,ServerLevel level,Collection<UUID> soldiers,int x,int z,
                         Vec3 spawnCenter,Double spawnHeading){
        if(soldiers.isEmpty())return;
        ensureServer(level.getServer());
        unregister(key);
        Company c=new Company(level,soldiers,x,z,key.startsWith("lab:"));
        c.campaignRegiment=key.startsWith("player:")||key.startsWith("npc:");
        if(spawnCenter!=null && spawnHeading!=null){
            int ground=RegimentGroundHeight.near(level,Mth.floor(spawnCenter.x),
                Mth.floor(spawnCenter.z),spawnCenter.y);
            c.center=new Vec3(spawnCenter.x,ground==Integer.MIN_VALUE?spawnCenter.y:ground,spawnCenter.z);
            c.heading=spawnHeading;
            c.corridor.reset(c.center.x,c.center.z,Math.sin(c.heading),Math.cos(c.heading));
            c.initialized=true;
        }
        COMPANIES.put(key,c);
        for(UUID id:c.slotById.keySet()){
            REGIMENT_OF.put(id,key);
            Entity e=level.getEntity(id);
            if(e instanceof Mob mob){
                RegimentCommandBridge.restoreLegacyControl(mob);
                applyRegimentStepHeight(mob);
            }
        }
    }
    static void unregister(String key){
        Company c=COMPANIES.remove(key);
        if(c!=null){
            BannerFlowClean.forget(c);
            c.routeSerial++;
            for(UUID id:c.slotById.keySet()){
                REGIMENT_OF.remove(id,key);
                restoreStepHeight(c.level,id);
                RegimentNativeGoalControl.release(c.level,id);
            }
        }
    }
    private static void applyRegimentStepHeight(Mob mob){
        if(MobUnitBridge.hasFlightController(mob))return;
        var attr=mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
        if(attr==null)return;
        ORIGINAL_STEP_HEIGHT.putIfAbsent(mob.getUUID(),attr.getBaseValue());
        if(attr.getBaseValue()<3.0)attr.setBaseValue(3.0);
    }
    private static void restoreStepHeight(ServerLevel level,UUID id){
        Double old=ORIGINAL_STEP_HEIGHT.remove(id);
        if(old==null)return;
        Entity e=level.getEntity(id);
        if(e instanceof Mob mob){
            var attr=mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
            if(attr!=null)attr.setBaseValue(old);
        }
    }
    private static void faceMovementOrder(Company company,int x,int z){
        double fx=x+.5-(company.center==null?company.targetX:company.center.x);
        double fz=z+.5-(company.center==null?company.targetZ:company.center.z);
        if(Math.hypot(fx,fz)<.15)return;
        for(UUID id:company.slotById.keySet()){
            Entity e=company.level.getEntity(id);
            if(e instanceof Mob mob && mob.isAlive() && !company.nativeCombatants.contains(id)){
                faceSoldier(mob,fx,fz);
            }
        }
    }
    /** The standard Minecraft yaw and HYW's reversed soldier model differ by
     * half a turn. Use the same rule for commander orders and actual marching. */
    static void faceFlowSoldier(Mob mob,double dx,double dz){faceSoldier(mob,dx,dz);}
    static void markFlowControlled(UUID id){FORMATION_CONTROLLED.add(id);}
    private static void faceSoldier(Mob mob,double dx,double dz){
        if(Math.hypot(dx,dz)<.025)return;
        float yaw=(float)-Math.toDegrees(Math.atan2(dx,dz));
        // No direct HYW class references: this remains safe without HYW installed.
        boolean reversed;
        if(CACHE_MODEL_FACING_TYPES){
            Boolean cached=HYW_FACING_TYPES.get(mob.getType());
            if(cached!=null){facingTypeCacheHits++;reversed=cached;}
            else {
                facingTypeCacheMisses++;
                reversed="hundred_years_war".equals(
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace());
                HYW_FACING_TYPES.put(mob.getType(),reversed);
            }
        }else reversed="hundred_years_war".equals(
            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace());
        if(reversed)yaw+=180f;
        yaw=Mth.wrapDegrees(yaw);
        // Avoid repeated tracked rotation changes for a soldier already facing
        // its travel vector. Native HYW combat still owns facing during contact.
        if(Math.abs(Mth.wrapDegrees(mob.getYRot()-yaw))<1.5f
            && Math.abs(Mth.wrapDegrees(mob.getYHeadRot()-yaw))<1.5f
            && Math.abs(Mth.wrapDegrees(mob.yBodyRot-yaw))<1.5f)return;
        mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);
    }
    static Vec3 center(String key){Company c=COMPANIES.get(key);return c==null||!c.initialized?null:c.center;}
    static double heading(String key){Company c=COMPANIES.get(key);return c==null?0:c.heading;}
    /** A drawn battle line may change frontage without changing soldier identities.
     * Slot indexes stay stable; only their row/column projection changes. */
    private static void setFrontage(Company c,int columns){
        if(columns<1 || columns>c.originalCount)return;
        columns=RegimentDeploymentMath.boundColumns(c.originalCount,columns);
        c.frontageOrdered=true;
        if(columns!=c.columns){
            c.columns=columns;
            c.rows=RegimentFormationKernel.rows(c.originalCount,columns);
            c.vacantRanks=new int[columns];
        }
        // A drag reshapes the SELECTED formation; it never changes its type.
        c.bounds=RegimentFormationKernel.bounds(c.formation,c.columns,c.rows,c.originalCount);
        c.rebuildSlotOffsets();c.wake();
        c.angularStep=0;
        c.formationGraceTicks=80;
    }
    static void restoreFrontage(String key,int columns){
        Company c=COMPANIES.get(key);
        if(c!=null)setFrontage(c,columns);
    }
    static void labFormation(String key,String formation){
        Company c=COMPANIES.get(key);
        if(c==null || !Set.of("line","column","square","wedge","split","box","circle","shield_wall","pike_hedge","loose_order","schiltron","volley_line","battery").contains(formation))return;
        if(!formationEligible(c,formation))return;
        c.formation=formation;
        c.eligibilityCheckedAt=Long.MIN_VALUE;
        // Keep the currently dragged width when changing types.

        c.bounds=RegimentFormationKernel.bounds(formation,c.columns,c.rows,c.originalCount);
        c.rebuildSlotOffsets();c.wake();
        c.angularStep=0;
        c.formationGraceTicks=80;
    }
    static void labOrder(String key,Vec3 destination,boolean marching){
        Company c=COMPANIES.get(key);if(c==null)return;
        setOrder(c,Mth.floor(destination.x),Mth.floor(destination.z),marching,false);
        if(marching)faceMovementOrder(c,Mth.floor(destination.x),Mth.floor(destination.z));
    }
    /** The same command interface is used by Lab and live commander regiments. */
    static void order(String key,BlockPos destination,String action){
        Company c=COMPANIES.get(key);if(c==null)return;
        if(c.broken)return; // A routed regiment must rally before taking new orders.
        if(Set.of("line","column","square","wedge","split","box","circle",
            "shield_wall","pike_hedge","loose_order","schiltron","volley_line","battery").contains(action)){
            labFormation(key,action);return;
        }
        if(action.equals("hold")||action.equals("reform")||action.equals("regroup")){
            c.queuedOrders.clear();c.finalHeading=null;c.broken=false;
            c.integrity=Math.max(c.integrity,60.0);
            setOrder(c,Mth.floor(c.center==null?c.targetX:c.center.x),
                Mth.floor(c.center==null?c.targetZ:c.center.z),false,true);
        }else if(action.equals("attack")){c.attackMove=true;}
        else if(action.equals("peace")){c.attackMove=false;}
        else if(action.equals("move")||action.startsWith("move@")
                ||action.equals("queue")||action.startsWith("queue@")){
            Double heading=null;
            int separator=action.indexOf('@');
            if(separator>=0)try{
                String encoded=action.substring(separator+1);
                int frontageSep=encoded.indexOf('#');
                double value=Double.parseDouble(frontageSep<0?encoded:encoded.substring(0,frontageSep));
                if(Double.isFinite(value))heading=value;
                if(frontageSep>=0){
                    int width=Integer.parseInt(encoded.substring(frontageSep+1));
                    // Server-side bound: no fake 10,000-column orders from clients.
                    if(width>=1 && width<=c.originalCount)setFrontage(c,width);
                }
            }catch(NumberFormatException ignored){}
            OrderWaypoint point=new OrderWaypoint(Vec3.atBottomCenterOf(destination),heading);
            if(action.startsWith("queue") && (c.marching || !c.queuedOrders.isEmpty())){
                if(c.queuedOrders.size()<32)c.queuedOrders.addLast(point);
            }else{
                c.queuedOrders.clear();c.finalHeading=heading;
                faceMovementOrder(c,destination.getX(),destination.getZ());
                setOrder(c,destination.getX(),destination.getZ(),true,true);
            }
        }else return;
        c.wake(); // Even a queued order or attack/peace toggle wakes immediately.
        commanderOrders++;
    }
    /**
     * Regiment-level command issued by the owning AI general after collecting
     * battlefield sight reports. No per-soldier strategic choices live here.
     * An NPC unit with a siege-banner mission retains that movement objective.
     * The order expires when the physical battlefield disappears or its
     * commander stops reporting; player/Lab orders are never overwritten.
     */
    static void generalAssignment(String key,Collection<UUID> targetForce,
                                  Vec3 enemyCenter,boolean mayAdvance){
        Company c=COMPANIES.get(key);
        if(c==null||c.laboratory||!key.startsWith("npc:"))return;
        boolean hadCommand=c.generalActive;
        boolean changed=!hadCommand || !c.generalEnemyRoster.equals(new HashSet<>(targetForce));
        c.generalActive=true;
        c.generalExpires=c.level.getGameTime()+100;
        if(changed){
            c.generalEnemyRoster.clear();
            c.generalEnemyRoster.addAll(targetForce);
        }
        if(enemyCenter!=null && mayAdvance && !c.broken && !targetForce.isEmpty()){
            int tx=Mth.floor(enemyCenter.x),tz=Mth.floor(enemyCenter.z);
            if(!c.generalAdvancing || c.targetX!=tx || c.targetZ!=tz || !c.marching){
                setOrder(c,tx,tz,true,true);
                c.queuedOrders.clear();c.finalHeading=null;
                changed=true;
            }
            c.generalAdvancing=true;
        }else if(hadCommand && c.generalAdvancing){
            // No spotted enemy remains: drop the old pursuit and wait for
            // strategic orders, rather than pursuing ghosts after contact loss.
            c.manualOverride=false;
            c.marching=false;
            c.abandonRoute();
            c.generalAdvancing=false;
            changed=true;
        }
        if(changed)c.wake();
    }

    /** Target-change authorization while the battlefield general is in command.
     * Native HYW combat can execute its orders but may not pick another force. */
    static boolean generalAllowsTarget(Mob soldier,net.minecraft.world.entity.LivingEntity target){
        String regiment=REGIMENT_OF.get(soldier.getUUID());
        Company c=regiment==null?null:COMPANIES.get(regiment);
        if(c==null||!c.generalActive||c.level.getGameTime()>c.generalExpires)return true;
        return c.generalEnemyRoster.contains(target.getUUID());
    }

    /**
     * The battlefield commander grants route-search scheduling authority to
     * every physical participant. This does not override a player-issued
     * destination or alter native entity collision/movement mechanics.
     */
    static void markBattlefieldPath(String key){
        Company c=COMPANIES.get(key);
        if(c!=null)c.battlefieldRouteExpires=c.level.getGameTime()+100;
    }

    /** Scenario target authorization is the only difference in Lab: same tactical decisions thereafter. */
    static void setLabOpponents(String key,Collection<UUID> opponents){
        Company c=COMPANIES.get(key);
        if(c==null)return;
        c.authorizedEnemies.clear();c.authorizedEnemies.addAll(opponents);c.wake();
    }
    private static void setOrder(Company c,int x,int z,boolean marching,boolean manual){
        boolean changed=c.marching!=marching || c.targetX!=x || c.targetZ!=z;
        if(changed || manual!=c.manualOverride)c.wake();
        c.manualOverride=manual;c.targetX=x;c.targetZ=z;c.marching=marching;
        if(changed){
            // Explicit command changes must drop an obsolete route immediately.
            c.reset();c.retryAt=0;
        }
    }
    static void ensure(String key,ServerLevel level,Collection<UUID> soldiers,int x,int z){
        ensureServer(level.getServer());
        Company c=COMPANIES.get(key);
        if(c==null||c.level!=level){register(key,level,soldiers,x,z);return;}
        if(c.slotById.size()!=soldiers.size() || !c.slotById.keySet().containsAll(soldiers)){
            for(UUID id:c.slotById.keySet()){
                REGIMENT_OF.remove(id,key);
                restoreStepHeight(c.level,id);
                RegimentNativeGoalControl.release(c.level,id);
            }
            c.assignMembers(soldiers);
            for(UUID id:c.slotById.keySet()){
                REGIMENT_OF.put(id,key);
                Entity e=level.getEntity(id);
                if(e instanceof Mob mob)applyRegimentStepHeight(mob);
            }
            c.motion.keySet().retainAll(c.slotById.keySet());
            c.avoidance.keySet().retainAll(c.slotById.keySet());
            if(c.marching)faceMovementOrder(c,c.targetX,c.targetZ);
        }
        refresh(key,x,z,true);
    }
    static void refresh(String key,int x,int z,boolean marching){
        Company c=COMPANIES.get(key);if(c==null)return;
        // Do not let the 40-tick strategic reconciliation erase a live commander order.
        // A new strategic destination explicitly releases that override.
        if(c.strategicX!=x || c.strategicZ!=z){
            c.strategicX=x;c.strategicZ=z;c.manualOverride=false;c.queuedOrders.clear();
        }
        c.strategicMarching=marching;
        if(c.manualOverride)return;
        if(c.marching!=marching){
            c.marching=marching;c.reset();
            if(marching)faceMovementOrder(c,x,z);
        }
        if(c.targetX!=x||c.targetZ!=z){
            if(marching)faceMovementOrder(c,x,z);
            c.targetX=x;c.targetZ=z;c.reset();
        }
    }
    @SubscribeEvent public static void onServerTick(ServerTickEvent.Post event){
        long benchmarkStart=RegimentBenchmarkServer.beginTask();
        try {tick(event.getServer());
        } finally {RegimentBenchmarkServer.finishTask("ai",benchmarkStart);}
    }
    private static void tick(MinecraftServer server){
        ensureServer(server);ROUTES.drain(32);
        FORMATION_CONTROLLED.clear();
        // BannerFlowClean exclusively owns navigation. ONE incremental
        // centerline search per company joins the existing global scheduler;
        // none of the retired BannerAI/rejoin searches is ever ticked.
        java.util.List<RegimentSharedTerrainPlanner.Search> fieldSearches=new java.util.ArrayList<>();
        for(Company company:COMPANIES.values()){
            RegimentSharedTerrainPlanner.Search search=BannerFlowClean.pending(company);
            if(search!=null)fieldSearches.add(search);
        }
        RegimentBattlefieldGeneral.advancePaths(fieldSearches);
        for(Iterator<Map.Entry<String,Company>> it=COMPANIES.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            Company c=entry.getValue();
            if(!tickCompany(c)){
                c.routeSerial++;
                for(UUID id:c.slotById.keySet()){
                    REGIMENT_OF.remove(id,entry.getKey());
                    RegimentNativeGoalControl.release(c.level,id);
                }
                BannerFlowClean.forget(c);
                it.remove();
            }
        }
    }
    @SubscribeEvent public static void onSoldierDeath(
            net.neoforged.neoforge.event.entity.living.LivingDeathEvent event){
        String regiment=REGIMENT_OF.get(event.getEntity().getUUID());
        Company c=regiment==null?null:COMPANIES.get(regiment);
        if(c!=null){
            c.confirmedCasualties.add(event.getEntity().getUUID());
            c.eligibilityCheckedAt=Long.MIN_VALUE;c.wake();
        }
        RegimentNativeGoalControl.forget(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void onRegimentMovementDamage(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof Mob mob))return;
        boolean activelyMoving=FORMATION_CONTROLLED.contains(mob.getUUID());
        String regiment=REGIMENT_OF.get(mob.getUUID());
        Company controller=regiment==null?null:COMPANIES.get(regiment);
        // A sleeping regiment is still controlled. Preserve its existing
        // environmental-movement protection during the skipped 9/10 ticks.
        if(!activelyMoving && (controller==null || !controller.sleeping
            || controller.engaged || controller.nativeCombatants.contains(mob.getUUID())))return;
        var source=event.getSource();
        if(source.getEntity()!=null || source.getDirectEntity()!=null)return;
        if(source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
            || source.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL)
            || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
            || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING))event.setCanceled(true);
    }
    private static boolean tickCompany(Company c){
        long profileStart=System.nanoTime();
        try {return tickCompanyInner(c);} finally {
            long elapsed=System.nanoTime()-profileStart;
            profileNanos+=elapsed;profileTicks++;
            if(c.laboratory)labControllerNanos+=elapsed;
        }
    }
    private static boolean tickCompanyInner(Company c){
        // Resting regiments require no route, geometry, collision, or individual
        // tactical work every tick. Native Minecraft/HYW combat remains fully
        // active, and damage/orders/roster changes synchronously wake this brain.
        if(IDLE_SLEEP_ENABLED && c.sleeping && c.initialized && !c.engaged
            && !c.broken && !c.attackMove && !c.pending && c.terrainSearch==null
            && c.route.isEmpty() && c.queuedOrders.isEmpty() && c.finalHeading==null
            && !c.corridorActive){
            double goalX=c.manualOverride?c.targetX+.5:c.targetX;
            double goalZ=c.manualOverride?c.targetZ+.5:c.targetZ;
            if((!c.marching || Math.hypot(goalX-c.center.x,goalZ-c.center.z)
                    <(c.manualOverride?.48:1.7))
                && !RegimentIdleBudget.shouldPoll(c.level.getGameTime(),IDLE_POLL_TICKS,c.idlePhase)){
                idleSleepingRegimentTicks++;
                idleSkippedSoldierTicks+=c.slotById.size();
                return true;
            }
            c.sleeping=false; // Poll current targets/positions on this frame.
        }
        List<Mob> soldiers=c.soldierScratch;
        soldiers.clear();c.nativeCombatants.clear();
        boolean contact=false;
        double meanX=0,meanY=0,meanZ=0;
        double lowestMemberY=Double.POSITIVE_INFINITY;
        // Identical contact / posture decisions to the Lab, using native HYW
        // targets instead of scenario-assigned enemies. No new targeting authority.
        if(c.generalActive && c.level.getGameTime()>c.generalExpires){
            c.generalActive=false;c.generalEnemyRoster.clear();
            if(c.generalAdvancing){
                c.generalAdvancing=false;c.manualOverride=false;
                c.marching=false;c.abandonRoute();
            }
        }
        // The battlefield general owns enemy sight and target allocation.
        // BannerAI only follows the received formation/attack orders; it
        // never runs its own enemy search while the general is active.
        if(!c.generalActive && c.attackMove && !c.broken && c.authorizedEnemies.isEmpty()
            && c.level.getGameTime()%12==0){
            // One shared acquisition for the whole regiment, never per-soldier world scans.
            // HYW units continue using their own diplomatic/native target authority.
            Mob enlisted=null;
            for(UUID id:c.slotById.keySet()){
                Entity entity=c.level.getEntity(id);
                if(entity instanceof Mob mob && MobUnitBridge.owner(mob)!=null){
                    enlisted=mob;break;
                }
            }
            if(enlisted!=null){
                net.minecraft.world.entity.LivingEntity enemy=RegimentEnemyAuthority.nearest(
                    c.level,enlisted,c.slotById.keySet());
                if(enemy!=null && !c.slotById.containsKey(enemy.getUUID())){
                    for(UUID id:c.slotById.keySet()){
                        Entity entity=c.level.getEntity(id);
                        if(entity instanceof Mob mob && mob.isAlive()
                            && MobUnitBridge.owner(mob)!=null
                            && !MobUnitBridge.allies(c.level.getServer(),mob,enemy)){
                            mob.setTarget(enemy);
                            if(mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==null)
                                MobUnitBridge.setRegimentFallbackAttack(mob,enemy);
                        }
                    }
                }
            }
        }
        RegimentTacticalController.Frame battle;
        if(!c.laboratory){
            battle=RegimentTacticalController.Frame.deployed((int)c.level.getGameTime());
        }else{
            List<Mob> opponents=new ArrayList<>(c.authorizedEnemies.size());
            for(UUID id:c.authorizedEnemies){
                Entity opponent=c.level.getEntity(id);
                if(opponent instanceof Mob mob && mob.isAlive())opponents.add(mob);
            }
            battle=RegimentTacticalController.Frame.lab(opponents,(int)c.level.getGameTime());
            labAuthorityFrames++;
        }
        for(var slotEntry:c.slots.entrySet()){
            Entity entity=c.level.getEntity(slotEntry.getValue());
            if(entity instanceof Mob mob&&mob.isAlive()){
                int slot=slotEntry.getKey();
                RegimentNativeGoalControl.control(mob);
                soldiers.add(mob);
                meanX+=mob.getX();meanY+=mob.getY();meanZ+=mob.getZ();
                lowestMemberY=Math.min(lowestMemberY,mob.getY());
                RegimentTacticalController.Decision decision=battle.decide(mob,
                    mob.getTarget() instanceof Mob old?old:null,slot);
                // Lab authorizes opponent roster here, not in a competing lab combat loop.
                if(c.laboratory && mob.getTarget()!=decision.target())
                    mob.setTarget(decision.target());
                if(c.broken){
                    if(mob.getTarget()!=null)mob.setTarget(null);
                }else if(decision.posture()==RegimentTacticalController.Posture.CONTACT){
                    c.nativeCombatants.add(mob.getUUID());contact=true;
                }else if(decision.posture()==RegimentTacticalController.Posture.NATIVE_PURSUIT){
                    // Melee soldiers behind the first two ranks stay in formation.
                    // Ranged troops retain native projectile AI and targeting.
                    boolean ranged=mob.getMainHandItem().getItem() instanceof
                        net.minecraft.world.item.ProjectileWeaponItem
                        || mob instanceof net.minecraft.world.entity.monster.RangedAttackMob
                        || MobUnitBridge.hasFlightController(mob);
                    boolean frontline=slot/c.columns<2;
                    if(ranged || (frontline && decision.target()!=null
                        && mob.distanceToSqr(decision.target())<12.0*12.0))
                        c.nativeCombatants.add(mob.getUUID());
                }
            }
        }
        tacticalFrames++;
        tacticalDecisions+=battle.decisions;
        tacticalContacts+=battle.contacts;
        tacticalPursuits+=battle.pursuits;
        tacticalRefreshes+=battle.refreshes;
        tacticalFrontContacts+=battle.frontContacts;
        tacticalFlankContacts+=battle.flankContacts;
        tacticalRearContacts+=battle.rearContacts;
        if(soldiers.isEmpty())return false;
        profileMembers+=soldiers.size();
        if(!c.initialized){
            // A regiment has a virtual center; late/stalled soldiers never drag it backward.
            Mob front=soldiers.get(0);
            double avgX=meanX/soldiers.size(),avgZ=meanZ/soldiers.size();
            double avgY=meanY/soldiers.size();
            int ground=RegimentGroundHeight.near(c.level,Mth.floor(avgX),Mth.floor(avgZ),avgY);
            // Selection center uses the living footprint only once; later
            // lagging soldiers must not pull the regiment backwards.
            c.center=new Vec3(avgX,ground==Integer.MIN_VALUE?avgY:ground,avgZ);
            double tx=c.targetX-avgX,tz=c.targetZ-avgZ;
            c.heading=c.marching && Math.hypot(tx,tz)>2.0
                ?Math.atan2(tx,tz):-Math.toRadians(front.getYRot());
            c.initialized=true;
            c.corridor.reset(c.center.x,c.center.z,Math.sin(c.heading),Math.cos(c.heading));
            if(c.marching)faceMovementOrder(c,c.targetX,c.targetZ);
        }
        c.threatSide=contact?battle.threatPressure(Math.sin(c.heading),Math.cos(c.heading),
            c.center.x,c.center.z):0;
        if(contact){
            int pressure=c.threatSide;
            if(pressure==2)threatRearFrames++;
            else if(pressure==1)threatFlankFrames++;
            else threatFrontFrames++;
        }
        if(contact&&!c.engaged&&c.marching)c.chargeExpires=c.level.getGameTime()+100;
        if(!contact)c.chargeExpires=0;
        c.engaged=contact;
        // HYW owns shield use in actual combat. Formation only controls positioning
        // and defensive combat rules; never force useItem() during the march.
        if(!c.nativeCombatants.isEmpty())profileCombatTicks++;
        // Clean-slate movement handoff: no BannerAI legacy rigid-wheel,
        // compression, slot-chasing, recovery or route-search logic executes.
        // BannerAI is now exclusively the strategic/tactical order authority.
        if(BannerFlowClean.enabled()){
            long now=c.level.getGameTime();
            BannerFlowClean.Result result=BannerFlowClean.tick(c,soldiers,contact,now);
            if(result.arrived && !contact && !c.queuedOrders.isEmpty()
                && BannerFlowClean.readyForQueuedOrder(c,soldiers,now)){
                OrderWaypoint next=c.queuedOrders.removeFirst();
                c.finalHeading=next.heading();
                setOrder(c,Mth.floor(next.position().x),
                    Mth.floor(next.position().z),true,true);
            }
            updateFlowMorale(c,soldiers,contact,now);
            productionControlledSoldierTicks+=c.formationIndividualTicks;
            productionNativeSoldierTicks+=c.combatIndividualTicks;
            c.formationIndividualTicks=0;c.combatIndividualTicks=0;
            return true;
        }
        double cx=c.center.x,cz=c.center.z;
        // The battle line stays planted when it makes physical contact. Rear ranks
        // continue correcting their slots instead of dropping into expensive
        // vanilla wandering AI along with the entire company.
        boolean advancing=c.marching && (!contact || c.broken);
        // A three-block 'arrival' was leaving a visible gap between the blue
        // deployment outline and the soldiers. Drawn orders use block-centers;
        // require close center settlement before stopping their route.
        double goalX=c.manualOverride?c.targetX+.5:c.targetX;
        double goalZ=c.manualOverride?c.targetZ+.5:c.targetZ;
        double remaining=Math.hypot(goalX-cx,goalZ-cz);
        boolean atDestination=remaining<(c.manualOverride?.48:1.7);
        if(atDestination && !c.queuedOrders.isEmpty()){
            // The virtual center can reach the marker while half the ranks
            // are still rounding the wall or climbing back down. Waiting for
            // a physical quorum prevents the next waypoint from yanking
            // their formation slots to the far side of another obstacle.
            // A finite timeout prevents the order queue from freezing if a
            // minority remains separated; they retain shared recovery.
            int physicallyHere=0;
            for(Mob member:soldiers)if(member.isAlive()
                && Math.hypot(goalX-member.getX(),goalZ-member.getZ())<6.0)
                physicallyHere++;
            long waiting=c.arrivedAt==0?0:c.level.getGameTime()-c.arrivedAt;
            if(RegimentDetourRecoveryPolicy.queuedWaypointReady(
                soldiers.size(),physicallyHere,waiting)){
                OrderWaypoint next=c.queuedOrders.removeFirst();
                c.finalHeading=next.heading();
                faceMovementOrder(c,Mth.floor(next.position().x),Mth.floor(next.position().z));
                setOrder(c,Mth.floor(next.position().x),Mth.floor(next.position().z),true,true);
                atDestination=false;advancing=true;
            }
        }
        if(!advancing || atDestination){
            if(c.finalHeading==null)c.angularStep=0;
            if(!c.route.isEmpty() || c.pending || c.terrainSearch!=null)c.abandonRoute();
        }
        long now=c.level.getGameTime();
        // The virtual center may finish long before troops finish negotiating
        // the structure. Track that separately from the company's move order.
        if(atDestination && advancing){
            if(c.arrivedAt==0)c.arrivedAt=now;
        }else c.arrivedAt=0;
        if(c.lastProgressTick==0){c.lastProgressTick=now;c.progressX=cx;c.progressZ=cz;}
        tickRejoinSearch(c,soldiers,now,contact);
        if(advancing && !atDestination && now-c.lastProgressTick>=STALL_CHECK_TICKS){
            double travel=Math.hypot(cx-c.progressX,cz-c.progressZ);
            // Separate actual lack of center travel from the number of A*
            // replans. A clear route and a stuck formation are different.
            c.centerNoProgressWindows=travel<STALL_DISTANCE
                ?Math.min(12,c.centerNoProgressWindows+1):0;
            if(!c.pending&&!c.route.isEmpty()&&travel<STALL_DISTANCE){
                c.stalled++;
                // Rank congestion does not invalidate the A* centerline. Only
                // replan when the next center waypoint is actually obstructed,
                // allowing the physical soldier catch-up path to work.
                Pos waypoint=c.route.get(Math.min(c.waypointIndex,c.route.size()-1));
                boolean open=RegimentSharedTerrainPlanner.clearCenterSegment(
                    c.level,cx,cz,c.center.y,waypoint.x()+.5,waypoint.z()+.5);
                if(!open){
                    c.replans++;c.probeFailures++;c.nextProbe=(c.nextProbe+1)%PROBE_COUNT;
                    c.abandonRoute();c.retryAt=now+1;
                }else{
                    c.compressionPassageRemaining=Math.max(c.compressionPassageRemaining,
                        Math.max(12.0,c.rows*1.4+8));
                }
            }else if(travel>=STALL_DISTANCE)c.stalled=0;
            c.progressX=cx;c.progressZ=cz;c.lastProgressTick=now;
        }
        if(advancing && !atDestination && c.terrainSearch!=null){
            // For physical battlezones the commander already advanced this
            // search within its shared global budget earlier in this tick.
            if(now>c.battlefieldRouteExpires)c.terrainSearch.tick();
            if(c.terrainSearch.complete){
                var search=c.terrainSearch;
                c.terrainSearch=null;c.pending=false;
                if(!search.route.isEmpty()){
                    Pos end=search.route.get(search.route.size()-1);
                    double before=Math.hypot(c.targetX-cx,c.targetZ-cz);
                    double after=Math.hypot(c.targetX-end.x()-.5,c.targetZ-end.z()-.5);
                    if(!search.goalReached && after>before-1.5){
                        // A budget-limited "closest" node beside a long wall is
                        // not an actual detour. Expand the next shared search.
                        probeFailed(c,now);
                    }else{
                        c.route=search.route;c.waypointIndex=0;c.probeFailures=0;
                        c.retryAt=now+10;
                    }
                }else probeFailed(c,now);
            }
        }
        if(advancing && !atDestination && c.waypointIndex>=c.route.size()&&!c.pending&&now>=c.retryAt)
            requestRoute(c,soldiers,cx,cz,now);
        // Follow the route in CENTER coordinates. Rounding a corner is allowed
        // only if the entire proposed center segment has physical foot/head
        // clearance; otherwise steer toward the last safe waypoint instead of
        // cutting straight through the tree at the center of the regiment.
        double desiredX=cx,desiredZ=cz;
        if(advancing && !atDestination && !c.route.isEmpty()){
            while(c.waypointIndex<c.route.size()-1){
                Pos point=c.route.get(c.waypointIndex);
                if(Math.hypot(point.x()+.5-cx,point.z()+.5-cz)>.78)break;
                // Proximity is NOT permission to discard a required corner!
                // Even a 0.5-block waypoint can be the last clear position
                // before a 90-degree turn around the end of an intact wall.
                // Without this check the regiment repeatedly cuts the corner,
                // rejects that blocked segment and forgets the entire path.
                Pos after=c.route.get(c.waypointIndex+1);
                if(!RegimentSharedTerrainPlanner.clearCenterSegment(
                    c.level,cx,cz,c.center.y,after.x()+.5,after.z()+.5))break;
                c.waypointIndex++;
            }
            int chosen=-1;
            for(int i=c.waypointIndex;i<c.route.size();i++){
                Pos point=c.route.get(i);
                double px=point.x()+.5,pz=point.z()+.5;
                if(i>c.waypointIndex && Math.hypot(px-cx,pz-cz)>LOOK_AHEAD)break;
                if(!RegimentSharedTerrainPlanner.clearCenterSegment(
                    c.level,cx,cz,c.center.y,px,pz))break;
                chosen=i;
            }
            if(chosen>=0){
                Pos point=c.route.get(chosen);
                desiredX=point.x()+.5;desiredZ=point.z()+.5;
            }else{
                // The grid route is stale or a corner is physically blocked.
                // Never use a straight-line fallback through the obstruction.
                c.blockedCenterSegments++;c.probeFailures++;
                c.abandonRoute();c.retryAt=now+1;
            }
        }
        // Once the last routed waypoint is reached, converge precisely on the
        // server-validated destination instead of freezing three blocks short.
        if(advancing && !atDestination && remaining<4.0
            && !c.pending && c.waypointIndex>=c.route.size()-1
            && RegimentSharedTerrainPlanner.clearCenterSegment(
                c.level,cx,cz,c.center.y,goalX,goalZ)){
            desiredX=goalX;desiredZ=goalZ;
        }
        // A physical wheel: calculate how far the outer corners can move at
        // ordinary soldier running speed, while the center keeps marching.
        // No fixed angular speed and no stop-to-turn phase.
        int width=c.columns;
        int rows=c.rows;
        var bounds=c.bounds;
        double maxAcross=Math.max(Math.abs(bounds.minAcross()),Math.abs(bounds.maxAcross()));
        double maxDepth=Math.max(Math.abs(bounds.minDepth()),Math.abs(bounds.maxDepth()));
        double soldierStepBudget=Double.POSITIVE_INFINITY;
        // Four representative members only when actually marching or wheeling.
        // A planted regiment should never sample four speed attributes 20 Hz.
        if((advancing && !atDestination) || c.finalHeading!=null)
        for(int corner=0;corner<4;corner++){
            int index=switch(corner){
                case 0 -> 0;
                case 1 -> Math.min(width-1,soldiers.size()-1);
                case 2 -> Math.min((rows-1)*width,soldiers.size()-1);
                default -> soldiers.size()-1;
            };
            Mob member=soldiers.get(index);
            double speed=Math.max(.27,member.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)*1.05);
            if(speed>0.001)soldierStepBudget=Math.min(soldierStepBudget,speed);
        }
        if(!Double.isFinite(soldierStepBudget))soldierStepBudget=.30;
        // Movement speed is an actual entity attribute, not a size-based turn penalty.
        double fx=Math.sin(c.heading),fz=Math.cos(c.heading);
        double toX=desiredX-cx,toZ=desiredZ-cz;
        double wantedLength=Math.hypot(toX,toZ);
        boolean arrivalTurn=c.finalHeading!=null && atDestination && c.queuedOrders.isEmpty();
        if((advancing && !atDestination && wantedLength>.001) || arrivalTurn){
            double desiredFx=arrivalTurn?Math.sin(c.finalHeading):toX/wantedLength;
            double desiredFz=arrivalTurn?Math.cos(c.finalHeading):toZ/wantedLength;
            double formationSpeed=(c.campaignRegiment?CAMPAIGN_MARCH_SPEED:SPEED)
                *RegimentFormationRules.speed(c.formation);
            double translationX=arrivalTurn?0:toX/wantedLength*formationSpeed;
            double translationZ=arrivalTurn?0:toZ/wantedLength*formationSpeed;
            // About-face: a regiment marching substantially backwards must not
            // wheel its entire footprint through a giant arc. Individuals keep
            // their stable slots, turn locally, and walk through their own ranks.
            // The ordinary size-limited wheel remains in force for small turns.
            double turnDifference=Math.atan2(fx*desiredFz-fz*desiredFx,fx*desiredFx+fz*desiredFz);
            if(!arrivalTurn && Math.abs(turnDifference)>Math.toRadians(105)){
                c.heading=Math.atan2(desiredFx,desiredFz);
                c.angularStep=0;
                c.turnTicks++;
            }else{
            double physicalAngle=RegimentTurnPhysics.limitedAngle(fx,fz,
                desiredFx,desiredFz,translationX,translationZ,
                soldierStepBudget,-maxAcross,maxAcross,-maxDepth,maxDepth);
            double angle=RegimentTurnSmoothing.easeAngle(fx,fz,
                desiredFx,desiredFz,physicalAngle,c.angularStep,
                soldierStepBudget,-maxAcross,maxAcross,-maxDepth,maxDepth);
            c.angularStep=angle;
            c.heading-=angle; // atan2(sin(heading),cos(heading)) uses the opposite rotation sign.
            if(arrivalTurn && Math.abs(net.minecraft.util.Mth.wrapDegrees(
                Math.toDegrees(c.finalHeading-c.heading)))<2.0)c.finalHeading=null;
            if(Math.abs(angle)>.0005)c.turnTicks++;
            if(Math.abs(angle)>=Math.toRadians(2))c.curvedTicks++;
            else if(Math.abs(angle)>.0005)c.smallSteers++;
            }
        }else c.angularStep=0;
        // Fixed slots maintain regiment cohesion without per-soldier A* searches.
        double forwardX=Math.sin(c.heading),forwardZ=Math.cos(c.heading);
        double lateralX=Math.cos(c.heading),lateralZ=-Math.sin(c.heading);
        double moveStep=advancing && !atDestination && wantedLength>.001
            && (!c.route.isEmpty() || (!c.pending && remaining<4.0
                && RegimentSharedTerrainPlanner.clearCenterSegment(
                    c.level,cx,cz,c.center.y,goalX,goalZ)))
            ?Math.min(c.campaignRegiment?CAMPAIGN_MARCH_SPEED:SPEED,remaining):0;
        // Follow the collision-tested route itself, not the smoothed facing.
        // This prevents a large regiment from cutting corners through walls.
        double directionX=wantedLength>.001?toX/wantedLength:forwardX;
        double directionZ=wantedLength>.001?toZ/wantedLength:forwardZ;
        if(remaining<4.0 && !c.pending && c.waypointIndex>=c.route.size()-1
            && RegimentSharedTerrainPlanner.clearCenterSegment(
                c.level,cx,cz,c.center.y,goalX,goalZ)){
            directionX=(goalX-cx)/Math.max(.0001,remaining);
            directionZ=(goalZ-cz)/Math.max(.0001,remaining);
        }
        // The center is virtual, but it must not outrun the bodies it commands.
        // Check actual forward lag (not lateral formation-width errors), which
        // also permits front ranks to lead the climb while the rear catches up.
        if(moveStep>0){
            double allowance=physicalAdvanceFraction(c,soldiers,directionX,directionZ);
            if(allowance<=.15)c.physicallyDelayedTicks++;
            else c.physicallyDelayedTicks=0;
            moveStep*=allowance;
            if(c.physicallyDelayedTicks>=STALL_CHECK_TICKS && !c.pending){
                c.physicalRouteFailures++;
                // A good centerline MUST survive ordinary formation lag at a
                // wall. Destroying it every 12 ticks leaves soldiers no shared
                // path around the corner and causes endless wall-side replans.
                // Instead narrow ranks and let delayed soldiers target the
                // validated planned route. Stale center steps still trigger
                // the actual collision-safe reroute below.
                if(!c.route.isEmpty() && c.waypointIndex<c.route.size()){
                    c.compressionPassageRemaining=Math.max(
                        c.compressionPassageRemaining,Math.max(16.0,c.rows*1.4+12));
                }else{
                    c.probeFailures++;
                    c.nextProbe=(c.nextProbe+1)%PROBE_COUNT;
                    c.abandonRoute();c.retryAt=now+1;
                }
                c.physicallyDelayedTicks=0;
            }
        }
        double destinationX=cx+directionX*moveStep,destinationZ=cz+directionZ*moveStep;
        if(moveStep>0){
            if(!RegimentSharedTerrainPlanner.clearCenterSegment(
                c.level,cx,cz,c.center.y,destinationX,destinationZ)){
                moveStep=0;destinationX=cx;destinationZ=cz;
                c.blockedCenterSegments++;c.probeFailures++;
                c.abandonRoute();c.retryAt=now+1;
            }
        }
        if(moveStep>0){
            int bx=Mth.floor(destinationX),bz=Mth.floor(destinationZ);
            int y=RegimentGroundHeight.near(c.level,bx,bz,c.center.y);
            // The virtual center may step up one block normally. For a taller
            // ledge it may follow an edge-guided route only when actual troops
            // are already standing on the upper shelf (Lab's safety principle).
            boolean normalStep=y!=Integer.MIN_VALUE && y-c.center.y<=1.25
                && c.center.y-y<=3.0;
            boolean supportedSlope=y!=Integer.MIN_VALUE && y>c.center.y+1.25
                && y<=c.center.y+3.05
                && RegimentSharedTerrainPlanner.assistedSlope(c.level,
                    Mth.floor(cx),Mth.floor(cz),bx,bz,(int)Math.floor(c.center.y),y);
            boolean edgeSupported=y!=Integer.MIN_VALUE && y>c.center.y+1.25
                && y<=c.center.y+3.05
                && supportedUpperShelf(c,soldiers,directionX,directionZ,y);
            if(normalStep || supportedSlope || edgeSupported){
                if(supportedSlope||edgeSupported)assistedClimbTicks++;
                c.center=new Vec3(destinationX,y,destinationZ);
            }else{
                // No phantom progression through an untraversable center column.
                moveStep=0;destinationX=cx;destinationZ=cz;
                c.probeFailures++;c.abandonRoute();c.retryAt=now+1;
            }
        }
        // The corridor is an actual history of BannerAI's virtual center;
        // nobody else computes follower routes. Compression is temporary:
        // ordered columns, rows, and dragged frontage never change.
        if(advancing && moveStep>0){
            if(!c.corridorActive){
                c.corridor.reset(cx,cz,forwardX,forwardZ);
                c.corridorActive=true;
            }
            c.corridor.record(c.center.x,c.center.z);
        }
        double compressionGoal=0;
        // A virtual center may reach its objective while the tail is still
        // filing through the doorway. Keep the narrow slots until ALL living
        // members have caught up, rather than restoring a wide box mid-wall.
        boolean tailStillCrossing=atDestination && c.compressionPassageRemaining>0
            && c.inRanksThisTick<soldiers.size();
        if(((advancing && !atDestination) || tailStillCrossing)
            && !contact && c.corridorActive && c.columns>3){
            if(advancing && !atDestination && now-c.lastCompressionSample>=12){
                c.lastCompressionSample=now;
                c.compressionTarget=travelCompression(c,forwardX,forwardZ);
                if(c.compressionTarget>=.4){
                    // Detect the gate BEFORE the front rank hits it. The narrowed
                    // formation is longer than the normal rectangle: preserve its
                    // lanes until that full tail has traveled through the gate.
                    int lanes=Math.max(2,Math.min(c.columns,
                        (int)Math.ceil(Math.sqrt(c.originalCount)*.32)));
                    int narrowRows=(c.originalCount+lanes-1)/lanes;
                    c.compressionPassageRemaining=Math.max(c.compressionPassageRemaining,
                        narrowRows*1.4+12.0);
                }
            }
            if(c.compressionPassageRemaining>0){
                // A moving company keeps the narrowed lanes for their actual
                // corridor length. At a completed order the center has no
                // more distance to consume, so taper the squeeze while
                // stragglers recover instead of locking it forever.
                compressionGoal=atDestination
                    ?RegimentDetourRecoveryPolicy.arrivalCompression(
                        Math.max(0,now-c.arrivedAt),true)
                    :RegimentDetourRecoveryPolicy.obstructedCompression(
                        c.centerNoProgressWindows);
                if(atDestination && compressionGoal<=0){
                    c.compressionPassageRemaining=0;c.compressionTarget=0;
                }else if(!atDestination)
                    c.compressionPassageRemaining=Math.max(0,
                        c.compressionPassageRemaining-moveStep);
            }else compressionGoal=c.compressionTarget;
        }else if(!advancing || contact || atDestination){
            c.compressionTarget=0;
            c.compressionPassageRemaining=0;
        }
        c.compressionBlend=approachBlend(c.compressionBlend,compressionGoal,.055);
        // When the path bends, rear ranks follow the actual traveled lane instead
        // of cutting diagonally through whatever obstacle caused the turn.
        double travelGoal=0;
        if(advancing && !atDestination && c.corridorActive){
            RegimentTravelCorridor.Pose trailing=c.corridor.behind(4.0);
            double dot=forwardX*trailing.forwardX()+forwardZ*trailing.forwardZ();
            if(dot<.90)travelGoal=1.0; // sharp corners: trailing ranks must follow the traveled lane
            else if(dot<.985)travelGoal=Math.min(.85,(1-dot)*2.5+.15);
        }
        travelGoal=Math.max(travelGoal,c.compressionBlend);
        c.travelBlend=approachBlend(c.travelBlend,travelGoal,.07);
        if(c.compressionBlend>.1)compressedTravelTicks++;
        if(c.travelBlend>.1)corridorTravelTicks++;
        // Once the center arrives, maintain the traveled lane until the
        // lagging *physical* ranks also arrive. Otherwise they lose their only
        // safe shared corner route exactly when they need it most.
        if(atDestination && c.travelBlend<.001 && c.inRanksThisTick>=soldiers.size())
            c.corridorActive=false;
        c.corridorPoses.clear();
        int[] vacantAhead=c.vacantRanks;
        Arrays.fill(vacantAhead,0);
        c.inRanksThisTick=0;
        boolean aligned=true;
        double maxError=0;
        for(int original=0;original<c.originalCount;original++){
            UUID id=c.orderedSlots[original];
            if(id==null || c.confirmedCasualties.contains(id)){
                vacantAhead[original%width]++;continue;
            }
            Entity active=c.level.getEntity(id);
            // Unloaded or temporarily missing is not a death: never compact its rank.
            if(!(active instanceof Mob m) || !m.isAlive())continue;
            int effectiveRow=original/width-vacantAhead[original%width];
            if(vacantAhead[original%width]>0)rankReinforcements++;
            double side,back;
            if(c.formation.equals("line")||c.formation.equals("square")
                ||c.formation.equals("shield_wall")||c.formation.equals("pike_hedge")
                ||c.formation.equals("volley_line")){
                // Allocation-free hot path for default and common rank formations.
                side=((original%width)-(width-1)*.5)*1.4;
                double spacing=(c.formation.equals("shield_wall")||c.formation.equals("pike_hedge")
                    ||c.formation.equals("volley_line"))?1.2:1.4;
                back=(effectiveRow-(rows-1)*.5)*spacing;
            }else if(c.formation.equals("loose_order")){
                side=((original%width)-(width-1)*.5)*2.8;
                back=(effectiveRow-(rows-1)*.5)*2.8;
            }else if(CACHE_COMPLEX_SLOTS && c.cachedSlotSide.length>original){
                side=c.cachedSlotSide[original];back=c.cachedSlotBack[original];
            }else{
                double[] offset=RegimentFormationKernel.slotOffset(c.formation,original,effectiveRow,
                    width,rows,c.originalCount);
                side=offset[0];back=offset[1];
            }
            // A stationary protective box watches all four directions rather
            // than inheriting one regiment-wide forward heading.
            if("box".equals(c.formation) && !advancing && !contact && now%10==0){
                double outX=side*lateralX-back*forwardX;
                double outZ=side*lateralZ-back*forwardZ;
                if(Math.hypot(outX,outZ)>.1)faceSoldier(m,outX,outZ);
            }
            double x=destinationX+side*lateralX-back*forwardX;
            double z=destinationZ+side*lateralZ-back*forwardZ;
            if(c.travelBlend>.001 && c.corridorActive){
                // Compress onto two to four lanes only while crossing constrained
                // ground; original dragged formation remains fully malleable.
                int lanes=Math.max(2,Math.min(c.columns,(int)Math.ceil(Math.sqrt(c.originalCount)*.32)));
                // Narrow temporarily, but retain separate lanes. Forcing
                // all soldiers into one corridor point caused pile-ups on
                // ledge tops when half of the troops were already climbing.
                double narrowedSide=((original%lanes)-(lanes-1)*.5)*1.4;
                int narrowRows=(c.originalCount+lanes-1)/lanes;
                double narrowedBack=((original/lanes)-(narrowRows-1)*.5)*1.4;
                double trailSide=side+(narrowedSide-side)*c.compressionBlend;
                double trailBack=back+(narrowedBack-back)*c.compressionBlend;
                int distanceKey=(int)Math.round(Math.max(0,trailBack)*10.0);
                RegimentTravelCorridor.Pose pose=c.corridorPoses.computeIfAbsent(distanceKey,
                    key->c.corridor.behind(key/10.0));
                double tx=pose.x()+trailSide*pose.forwardZ();
                double tz=pose.z()-trailSide*pose.forwardX();
                if(trailBack<0){tx-=trailBack*pose.forwardX();tz-=trailBack*pose.forwardZ();}
                x+=(tx-x)*c.travelBlend;
                z+=(tz-z)*c.travelBlend;
            }
            double slotErrorSquared=m.distanceToSqr(x,m.getY(),z);
            if(slotErrorSquared<=9.0)c.inRanksThisTick++;
            maxError=Math.max(maxError,slotErrorSquared);
            if(slotErrorSquared>IDLE_SLOT_TOLERANCE*IDLE_SLOT_TOLERANCE
                || m.getTarget()!=null || m.horizontalCollision
                || (!m.isPassenger() && (!m.onGround() || m.isInWaterOrBubble()))
                || !m.getNavigation().isDone() || c.avoidance.containsKey(id))aligned=false;
            if(m.isPassenger()){
                // HYW siege engineers ride their own weapon seat; never move
                // the engineer independently of its cannon/springald.
                c.formationIndividualTicks++;continue;
            }
            if(c.nativeCombatants.contains(id)){
                c.combatIndividualTicks++;
                c.motion.remove(id);c.avoidance.remove(id);
                continue; // Every species retains native melee, projectile and special attacks.
            }
            c.formationIndividualTicks++;
            // Every Mob follows the same regiment target slots and tactical decisions.
            // Non-ground and oversized bodies use their appropriate locomotion adapter.
            boolean flyer=MobUnitBridge.hasFlightController(m);
            boolean oversized=m.getBbWidth()>1.6 || m.getBbHeight()>3.2;
            if(flyer){
                RegimentMobMovement.followFlying(c.level,m,x,z);
                flyingFormationTicks++;
                continue;
            }
            if(oversized){
                RegimentMobMovement.followLarge(c.level,m,x,z,(now+original)%20==0);
                largeFormationTicks++;
                continue;
            }
            FORMATION_CONTROLLED.add(id);
            // BannerFlow: the regiment owns ONE shared A* centerline. Ground
            // infantry no longer run the legacy fixed-slot chase/recovery loop.
            // Native combatants, mounted engineers, flyers and oversized mobs
            // took their dedicated branches above, unchanged.
            if(BannerFlowController.follow(c,m,x,z,original,side,now)){
                m.fallDistance=0;
                continue;
            }
            // A planted soldier already at its slot needs no ground sampler,
            // local motion tracker, block probes, or repeated navigation stop.
            double restingErrorSq=m.distanceToSqr(x,m.getY(),z);
            if(SKIP_SETTLED_TERRAIN_PROBES && !advancing && !contact
                && restingErrorSq<=.30*.30 && m.onGround()
                && !m.horizontalCollision && !m.isInWaterOrBubble()
                && m.getNavigation().isDone() && !c.avoidance.containsKey(id)){
                settledTerrainProbesSkipped++;
                m.fallDistance=0;
                continue;
            }
            int bx=Mth.floor(x),bz=Mth.floor(z);
            if(!c.level.hasChunk(bx>>4,bz>>4))continue;
            // Snow-covered canopies, roofs and bridges must not be mistaken
            // for the ground beneath a marching soldier.
            int y=RegimentGroundHeight.near(c.level,bx,bz,m.getY());
            boolean slotHeightBlocked=y==Integer.MIN_VALUE || Math.abs(y-m.getY())>2.6;
            if(slotHeightBlocked && lowestMemberY<m.getY()-3.0){
                // An actual member of this company has reached lower ground.
                // Allow native locomotion to follow a walkable landing there,
                // rather than rejecting the slot forever at the upper cliff lip.
                int lower=RegimentDescentRecovery.lowerLanding(c.level,bx,bz,
                    m.getY(),lowestMemberY);
                if(lower!=Integer.MIN_VALUE){y=lower;slotHeightBlocked=false;}
            }
            // One small motion sample per soldier. Only units making no progress
            // activate collision-checked local steering; no individual A* routes.
            UUID uid=m.getUUID();
            MotionSample sample=c.motion.computeIfAbsent(uid,unusedUid->new MotionSample(m.getX(),m.getZ()));
            double moved=Math.hypot(m.getX()-sample.x,m.getZ()-sample.z);
            sample.x=m.getX();sample.z=m.getZ();
            double error=Math.hypot(x-m.getX(),z-m.getZ());
            // A distant hilltop slot is not evidence of a stalled soldier.
            // Only actual lack of physical progress (or block contact) starts
            // obstacle recovery; moving soldiers may be climbing toward it.
            if(error>1.7 && (moved<.035 || m.horizontalCollision))
                sample.stalled=Math.min(100,sample.stalled+1);
            else sample.stalled=0;
            // A soldier can shuffle along a wall forever without making
            // progress toward a reachable waypoint. Sample its net travel and
            // target error in coarse 28-tick windows (not per-tick distance).
            // Legitimate long shared-route detours may initially move AWAY from
            // the final formation slot, so measure their actual travel too.
            double progressError=sample.cornerUntil>now
                ?Math.hypot(sample.cornerX-m.getX(),sample.cornerZ-m.getZ())
                :error;
            if(sample.progressWindowAt==0){
                sample.progressWindowAt=now;
                sample.progressError=progressError;
                sample.progressX=m.getX();sample.progressZ=m.getZ();
            }else if(now-sample.progressWindowAt>=28){
                double netTravel=Math.hypot(m.getX()-sample.progressX,
                    m.getZ()-sample.progressZ);
                boolean gaining=RegimentDetourRecoveryPolicy.progressing(
                    sample.progressError,progressError,netTravel,
                    sample.cornerUntil>now);
                sample.noGainWindows=error>2.0 && !gaining
                    ?Math.min(8,sample.noGainWindows+1):0;
                sample.progressWindowAt=now;sample.progressError=progressError;
                sample.progressX=m.getX();sample.progressZ=m.getZ();
                if(sample.noGainWindows>=2 && sample.cornerUntil>now){
                    // A route target that fails for two full samples is not
                    // actually rescuing this soldier. Release it and let
                    // local edge-following try a different side for a while.
                    sample.cornerUntil=now;
                    sample.recoveryPauseUntil=now+56;
                }
            }
            if(sample.noGainWindows>0 && error>2.0)
                sample.stalled=Math.max(sample.stalled,7);
            // Act before a soldier physically stalls: stepped walls can let
            // the front rank drift onto a battlement while rear slots remain
            // trapped below. Sample only stragglers near a *known* constriction,
            // at most once per eight ticks per soldier. The test checks actual
            // feet/head clearance to their desired slot, not entity proximity.
            if(c.marching && !contact && c.corridorActive
                && now>=sample.recoveryPauseUntil
                && error>1.7 && now>=sample.cornerProbeAt){
                sample.cornerProbeAt=now+8+(original%3);
                if(!RegimentSharedTerrainPlanner.clearCenterSegment(
                    c.level,m.getX(),m.getZ(),m.getY(),x,z)){
                    sample.cornerUntil=Math.max(sample.cornerUntil,now+30);
                    sample.cornerNextSample=now; // immediately try shared waypoints
                }
            }
            // A trailing soldier may face a wall even after its regiment center
            // has arrived. Recover along the SHARED traveled path,
            // not an independent per-soldier pathfinder or a random wall side.
            // One bounded projection at most every six ticks per affected unit.
            if(c.marching && !contact && c.corridorActive && sample.stalled>=5
                && now>=sample.recoveryPauseUntil)
                sample.cornerUntil=Math.max(sample.cornerUntil,now+32);
            if(c.marching && !contact && c.corridorActive && sample.cornerUntil>now
                && error>1.35){
                if(now>=sample.cornerNextSample || Math.hypot(
                    sample.cornerX-m.getX(),sample.cornerZ-m.getZ())<.55){
                    RegimentCornerFollower.ClearSegment clear=
                        (ax,az,bx2,bz2)->RegimentSharedTerrainPlanner.clearCenterSegment(
                            c.level,ax,az,m.getY(),bx2,bz2);
                    // The planned path leads the company around an obstacle
                    // *before* its virtual center gets there; the recorded path
                    // then handles soldiers left behind after the corner.
                    var recovery=RegimentCornerFollower.planned(
                        c.route,c.waypointIndex,m.getX(),m.getZ(),x,z,clear);
                    if(recovery==null)recovery=RegimentCornerFollower.next(c.corridor,
                        // Long wall detours may leave a soldier hundreds of
                        // blocks behind. The corridor itself is capped at 520
                        // blocks; only stalled troops perform this projection.
                        m.getX(),m.getZ(),x,z,520.0,clear);
                    sample.cornerNextSample=now+6;
                    if(recovery!=null){
                        sample.cornerX=recovery.x();sample.cornerZ=recovery.z();
                        c.cornerSoldierRecoveries++;
                    }else sample.cornerUntil=now;
                }
                if(sample.cornerUntil>now){
                    x=sample.cornerX;z=sample.cornerZ;
                    error=Math.hypot(x-m.getX(),z-m.getZ());
                    c.avoidance.remove(uid); // corridor takes priority over wall-side nudges
                }
            }
            // For a separated cluster whose direct access to the recorded
            // centerline is blocked, use ONE shared budgeted rescue path. A
            // soldier still only follows short collision-checked waypoints.
            if(c.marching && !contact && !c.rejoinRoute.isEmpty()
                && Math.abs(m.getY()-c.rejoinStartY)<1.8
                && error>1.35 && (sample.noGainWindows>0
                    || sample.cornerUntil>now)){
                RegimentCornerFollower.ClearSegment clear=
                    (ax,az,bx2,bz2)->RegimentSharedTerrainPlanner.clearCenterSegment(
                        c.level,ax,az,m.getY(),bx2,bz2);
                var regroup=RegimentCornerFollower.rejoin(c.rejoinRoute,
                    m.getX(),m.getZ(),x,z,clear);
                if(regroup!=null){
                    x=regroup.x();z=regroup.z();
                    error=Math.hypot(x-m.getX(),z-m.getZ());
                    sample.cornerX=x;sample.cornerZ=z;
                    sample.cornerUntil=now+36;
                    sample.cornerNextSample=now+6;
                    c.avoidance.remove(uid);
                    c.cornerSoldierRecoveries++;
                }
            }
            // A validated shared-route catch-up waypoint has priority over
            // independent wall-edge nudging. Don't undo the path correction
            // by starting avoidance again on the very same tick.
            boolean sharedCatchup=sample.cornerUntil>now
                && c.corridorActive && c.marching && !contact && error>1.35;
            RegimentLocalAvoidance.State steer=c.avoidance.get(uid);
            if(steer!=null && sample.noGainWindows>=2 && now>=sample.nextAvoidanceFlip){
                // Rotating or shuffling against the same wall is not progress.
                // Periodically try the opposite edge without performing A*.
                steer.side=-steer.side;steer.cachedTicks=0;
                steer.failedSteps=0;sample.nextAvoidanceFlip=now+60;
            }
            if(steer==null && !sharedCatchup && sample.stalled>=7 && (now+original)%12==0){
                steer=RegimentLocalAvoidance.start(m);
                c.avoidance.put(uid,steer);c.nudgeStarts++;
            }
            if(steer!=null){
                // Project the chosen local direction far enough for vanilla
                // MoveControl to follow it, but never invoke its pathfinder.
                Vec3 nudge=RegimentLocalAvoidance.step(c.level,m,x,z,.50,steer);
                if(steer.finished){c.avoidance.remove(uid);sample.stalled=0;}
                else if(nudge!=null){
                    double length=Math.hypot(nudge.x,nudge.z);
                    if(length>.001){
                        stopNativeNavigation(m);
                        double stride=RegimentFormationKernel.runningStep(error,0,c.angularStep!=0,.58);
                        double vx=nudge.x/length*stride,vz=nudge.z/length*stride;
                        int nx=Mth.floor(m.getX()+vx),nz=Mth.floor(m.getZ()+vz);
                        int localY=RegimentGroundHeight.near(c.level,nx,nz,m.getY());
                        if(localY!=Integer.MIN_VALUE && climbable(c.level,m,nx,nz,localY)
                            && m.getY()-localY<=6.0
                            && RegimentFormationKernel.moveWithTerrainStep(c.level,m,vx,vz,localY)){
                            if(advancing)faceSoldier(m,vx,vz);
                            RegimentLocalAvoidance.recordStep(steer,moved);
                        }
                        c.nudgeTicks++;m.fallDistance=0;
                        continue;
                    }
                }
            }
            // IMPORTANT: A slot on a hilltop can be 10+ blocks away and two
            // blocks higher. Never reject the whole march based on that final
            // slot's height. Validate the *next stride* against the soldier's
            // current feet height so it can reach each intermediate step.
            stopNativeNavigation(m);
            if(error>.02){
                double stride=RegimentFormationKernel.runningStep(error,0,c.angularStep!=0,.58);
                double vx=(x-m.getX())/error*stride,vz=(z-m.getZ())/error*stride;
                int nx=Mth.floor(m.getX()+vx),nz=Mth.floor(m.getZ()+vz);
                int nextY=RegimentGroundHeight.near(c.level,nx,nz,m.getY());
                if(nextY==Integer.MIN_VALUE && !slotHeightBlocked
                    && Math.abs(y-m.getY())<=1.5)nextY=y;
                if(nextY==Integer.MIN_VALUE || m.getY()-nextY>4.0){
                    int lower=RegimentDescentRecovery.lowerLanding(c.level,nx,nz,m.getY(),c.center.y);
                    if(lower!=Integer.MIN_VALUE)nextY=lower;
                }
                if(nextY!=Integer.MIN_VALUE && climbable(c.level,m,nx,nz,nextY)
                    && (m.getY()-nextY<=3.0 ||
                        RegimentDescentRecovery.allowed(m.getY(),nextY,c.center.y))){
                    if(RegimentFormationKernel.moveWithTerrainStep(c.level,m,vx,vz,nextY)
                        && advancing && error>.8)faceSoldier(m,vx,vz);
                }else{
                    // No movement into an unknown wall/drop. Reuse the bounded
                    // avoidance probe on the next stalled movement sample.
                    sample.stalled=Math.min(100,sample.stalled+2);
                }
            }else if(!slotHeightBlocked && m.getY()-y>1.0){
                RegimentFormationKernel.moveWithTerrainStep(c.level,m,0,0,y);
            }
            m.fallDistance=0;
        }
        // One cohesion sample per regiment, not one AI morale goal per soldier.
        if(now%10==0){
            int loaded=soldiers.size();
            int missing=Math.max(0,c.originalCount-c.slots.size());
            // The lab retains original UUID slots after deaths; production rosters
            // may remove them. Count either source once, never treat unload as dead.
            int confirmedLost=Math.max(missing,c.confirmedCasualties.size());
            int effectiveAlive=Math.max(0,c.originalCount-confirmedLost);
            double closeFactor=loaded==0?0:c.inRanksThisTick/(double)loaded;
            int projectedClose=(int)Math.round(closeFactor*effectiveAlive);
            double desired=RegimentCohesion.target(projectedClose,effectiveAlive,c.originalCount,
                contact?c.threatSide:0,c.formationGraceTicks>0);
            c.integrity=RegimentCohesion.approach(c.integrity,desired,c.broken);
            if(c.formationGraceTicks>0)c.formationGraceTicks=Math.max(0,c.formationGraceTicks-10);
            if(!c.broken && RegimentCohesion.shouldRoute(c.integrity,contact,c.formationGraceTicks>0)){
                c.broken=true;routeTransitions++;
                // Retreat is still a regiment-wide BannerPath order. Soldiers don't
                // get per-entity flee pathfinders or synthetic damage rolls.
                for(Mob m:soldiers)if(m.getTarget()!=null)m.setTarget(null);
                c.nativeCombatants.clear();c.finalHeading=null;
                double tx=0,tz=0;int threats=0;
                for(Mob m:soldiers){
                    var attacker=m.getLastHurtByMob();
                    if(attacker!=null && attacker.isAlive()){
                        tx+=attacker.getX();tz+=attacker.getZ();threats++;
                    }
                }
                double awayX=threats>0?c.center.x-tx/threats:-Math.sin(c.heading);
                double awayZ=threats>0?c.center.z-tz/threats:-Math.cos(c.heading);
                double norm=Math.max(.001,Math.hypot(awayX,awayZ));
                setOrder(c,Mth.floor(c.center.x+awayX/norm*22),
                    Mth.floor(c.center.z+awayZ/norm*22),true,true);
            }
            if(c.broken){
                routedTicks+=10;
                c.integrity=Math.min(100,c.integrity+Math.max(1.2,closeFactor*2.3));
                if(RegimentCohesion.hasRallied(c.integrity)){
                    c.broken=false;rallies++;
                    c.manualOverride=false;c.marching=false;c.queuedOrders.clear();
                    c.abandonRoute();
                }
            }
        }
        boolean atRest=IDLE_SLEEP_ENABLED && aligned && !contact && !c.engaged
            && !c.attackMove && !c.broken && c.formationGraceTicks<=0
            && c.queuedOrders.isEmpty() && c.finalHeading==null
            && c.route.isEmpty() && !c.pending && c.terrainSearch==null
            && !c.corridorActive && c.travelBlend<=.001 && c.compressionBlend<=.001
            && c.angularStep==0 && (!c.marching || atDestination)
            && maxError<=IDLE_SLOT_TOLERANCE*IDLE_SLOT_TOLERANCE
            && soldiers.size()==c.slots.size();
        if(atRest){
            c.idleStableFrames++;
            if(RegimentIdleBudget.settled(aligned,maxError,IDLE_SLOT_TOLERANCE,
                    c.idleStableFrames,IDLE_SETTLE_FRAMES)){
                if(c.idleStableFrames==IDLE_SETTLE_FRAMES)idleSettles++;
                c.sleeping=true;
            }
        }else c.idleStableFrames=0;
        productionControlledSoldierTicks+=c.formationIndividualTicks;
        productionNativeSoldierTicks+=c.combatIndividualTicks;
        c.formationIndividualTicks=0;c.combatIndividualTicks=0;
        return true;
    }
    /** Tactical/morale policy retained by BannerAI; no movement geometry,
     * path decisions or soldier targets are calculated here. */
    private static void updateFlowMorale(Company c,List<Mob> soldiers,boolean contact,long now){
        if(now%10!=0)return;
        int missing=Math.max(0,c.originalCount-c.slots.size());
        int losses=Math.max(missing,c.confirmedCasualties.size());
        int alive=Math.max(0,c.originalCount-losses);
        double share=soldiers.isEmpty()?0:c.inRanksThisTick/(double)soldiers.size();
        int projected=(int)Math.round(share*alive);
        double desired=RegimentCohesion.target(projected,alive,c.originalCount,
            contact?c.threatSide:0,c.formationGraceTicks>0);
        c.integrity=RegimentCohesion.approach(c.integrity,desired,c.broken);
        if(c.formationGraceTicks>0)c.formationGraceTicks=Math.max(0,c.formationGraceTicks-10);
        if(!c.broken && RegimentCohesion.shouldRoute(c.integrity,contact,c.formationGraceTicks>0)){
            c.broken=true;routeTransitions++;
            for(Mob mob:soldiers)if(mob.getTarget()!=null)mob.setTarget(null);
            c.nativeCombatants.clear();
            c.finalHeading=null;
            double tx=0,tz=0;int threats=0;
            for(Mob mob:soldiers){
                var attacker=mob.getLastHurtByMob();
                if(attacker!=null && attacker.isAlive()){
                    tx+=attacker.getX();tz+=attacker.getZ();threats++;
                }
            }
            double awayX=threats>0?c.center.x-tx/threats:-Math.sin(c.heading);
            double awayZ=threats>0?c.center.z-tz/threats:-Math.cos(c.heading);
            double norm=Math.max(.001,Math.hypot(awayX,awayZ));
            setOrder(c,Mth.floor(c.center.x+awayX/norm*22),
                Mth.floor(c.center.z+awayZ/norm*22),true,true);
        }
        if(c.broken){
            routedTicks+=10;
            c.integrity=Math.min(100,c.integrity+Math.max(1.2,share*2.3));
            if(RegimentCohesion.hasRallied(c.integrity)){
                c.broken=false;rallies++;
                c.manualOverride=false;c.marching=false;c.queuedOrders.clear();
                c.abandonRoute();
            }
        }
    }
    private static void stopNativeNavigation(Mob mob){
        if(!STOP_IDLE_NAV_REPEATS || !mob.getNavigation().isDone())mob.getNavigation().stop();
        else nativeNavigationStopsAvoided++;
    }
    private static double approachBlend(double current,double target,double step){
        return current<target?Math.min(target,current+step):Math.max(target,current-step);
    }
    private static boolean climbable(ServerLevel level,Mob mob,int x,int z,int nextY){
        double rise=nextY-mob.getY();
        if(rise<=1.35)return true;
        if(rise>3.05)return false;
        return RegimentSharedTerrainPlanner.assistedSlope(level,
            Mth.floor(mob.getX()),Mth.floor(mob.getZ()),x,z,
            (int)Math.floor(mob.getY()),nextY);
    }
    /**
     * Look ahead for an entire-formation obstruction, not just a blocked center.
     * The old 3/7-block probes often first saw a one-block-thick wall AFTER
     * the outer rank had reached it; the regiment compressed too late, then
     * expanded again with its rear ranks still outside the doorway.
     * Six bounded cross-sections every 12 ticks, never individual A* searches.
     */
    private static double travelCompression(Company c,double fx,double fz){
        int half=Math.min(7,(int)Math.ceil((c.columns-1)*.7));
        double lx=fz,lz=-fx;
        int obstructed=0,tested=0;
        for(double ahead:new double[]{2.0,4.0,6.0,9.0,12.0,16.0}){
            double x=c.center.x+fx*ahead,z=c.center.z+fz*ahead;
            int mid=RegimentGroundHeight.near(c.level,Mth.floor(x),Mth.floor(z),c.center.y);
            if(mid==Integer.MIN_VALUE)continue; // Center path must reroute, not phase.
            int sliceBlocked=0,sliceTested=0;
            for(int side:new int[]{-1,1})for(int i=2;i<=half;i+=2){
                int ax=Mth.floor(x+lx*side*i),az=Mth.floor(z+lz*side*i);
                int h=RegimentGroundHeight.near(c.level,ax,az,mid);
                sliceTested++;
                if(h==Integer.MIN_VALUE || (Math.abs(h-mid)>1
                    && !RegimentSharedTerrainPlanner.assistedSlope(c.level,
                        Mth.floor(x),Mth.floor(z),ax,az,mid,h)))sliceBlocked++;
            }
            obstructed+=sliceBlocked;
            tested+=sliceTested;
            // One thin wall is enough to block a rank. Never average its
            // obstruction away across many perfectly clear approach samples.
            if(sliceBlocked>=2 && sliceTested>=2)return 1.0;
        }
        if(tested==0)return 0;
        double ratio=obstructed/(double)tested;
        return ratio>.20?.7:ratio>.05?.4:0;
    }
    /** One bounded formation-wide lag estimate; no additional pathfinders or
     * block queries. A few stragglers must not freeze an entire 50-soldier unit. */
    private static double physicalAdvanceFraction(Company c,List<Mob> soldiers,double dx,double dz){
        if(soldiers.isEmpty())return 0;
        double fx=Math.sin(c.heading),fz=Math.cos(c.heading);
        double lx=Math.cos(c.heading),lz=-Math.sin(c.heading);
        int checked=0,farBehind=0,stuckBehind=0;
        for(Mob mob:soldiers){
            UUID id=mob.getUUID();
            if(c.nativeCombatants.contains(id)||MobUnitBridge.hasFlightController(mob))continue;
            Integer slotRef=c.slotById.get(id);
            if(slotRef==null||slotRef<0||slotRef>=c.originalCount)continue;
            int slot=slotRef;
            double side=((slot%c.columns)-(c.columns-1)*.5)*1.4;
            double back=((slot/c.columns)-(c.rows-1)*.5)*1.4;
            if(c.compressionBlend>.01 && c.corridorActive){
                // Apply exactly the same narrowing geometry to lag accounting
                // as to the soldier slots. Lateral slot error during a wheel
                // must not look like an immobile regiment.
                int lanes=Math.max(2,Math.min(c.columns,
                    (int)Math.ceil(Math.sqrt(c.originalCount)*.32)));
                int narrowRows=(c.originalCount+lanes-1)/lanes;
                double narrowBack=((slot/lanes)-(narrowRows-1)*.5)*1.4;
                double narrowSide=((slot%lanes)-(lanes-1)*.5)*1.4;
                back+=(narrowBack-back)*c.compressionBlend;
                side+=(narrowSide-side)*c.compressionBlend;
            }
            double sx=c.center.x+side*lx-back*fx;
            double sz=c.center.z+side*lz-back*fz;
            double lag=(sx-mob.getX())*dx+(sz-mob.getZ())*dz;
            checked++;
            if(lag>2.7){
                farBehind++;
                MotionSample sample=c.motion.get(id);
                if(sample!=null && sample.stalled>=6)stuckBehind++;
            }
        }
        // Only actual centerline block collision may stop a regiment.
        // Being out of formation is not the same thing as being unable to
        // navigate: let the leader keep moving, with a bounded slow-down,
        // so obstructed troops can join the cleared terrain ahead.
        return RegimentCohesionAdvance.fraction(checked,farBehind,stuckBehind);
    }

    /**
     * One extra incremental A* ONLY when a company has visibly stranded
     * troops on a different accessible part/elevation of a fortification.
     * One shared rescue path per company, included in the global four-search
     * round-robin scheduler, and no new chunk loads. Normally the recorded company
     * corridor handles catch-up without any new search at all.
     */
    private static void tickRejoinSearch(Company c,List<Mob> soldiers,long now,boolean contact){
        if(!c.marching || contact || !c.corridorActive){
            c.rejoinSearch=null;c.rejoinRoute=List.of();return;
        }
        if(!c.rejoinRoute.isEmpty() && (now>c.rejoinRouteExpiresAt
            || Math.hypot(c.center.x-c.rejoinGoalX,c.center.z-c.rejoinGoalZ)>12.0)){
            c.rejoinRoute=List.of();
        }
        if(c.rejoinSearch!=null){
            // Advanced by RegimentBattlefieldGeneral.advancePaths() in the
            // one global four-search budget. Never tick independently here.
            if(c.rejoinSearch.complete){
                var search=c.rejoinSearch;
                c.rejoinSearch=null;
                // A partial route ending on the same wall is not a rescue.
                if(search.goalReached && !search.route.isEmpty()){
                    c.rejoinRoute=search.route;
                    c.rejoinRouteExpiresAt=now+1200;
                }else c.rejoinRetryAt=now+100;
            }
        }
        if(c.rejoinSearch!=null || !c.rejoinRoute.isEmpty()
            || now<c.rejoinRetryAt || Math.floorMod(now+c.idlePhase,12)!=0)
            return;
        for(Mob mob:soldiers){
            if(!mob.isAlive() || mob.isPassenger() || c.nativeCombatants.contains(mob.getUUID())
                || MobUnitBridge.hasFlightController(mob))continue;
            MotionSample sample=c.motion.get(mob.getUUID());
            if(sample==null || sample.noGainWindows<2)continue;
            if(Math.hypot(mob.getX()-c.center.x,mob.getZ()-c.center.z)<4.0)
                continue;
            var route=RegimentSharedTerrainPlanner.begin(c.level,
                mob.getX(),mob.getZ(),mob.getY(),
                c.center.x,c.center.z,true);
            c.rejoinRetryAt=now+120;
            if(route!=null){
                c.rejoinSearch=route;
                c.rejoinStartY=mob.getY();
                c.rejoinGoalX=c.center.x;c.rejoinGoalZ=c.center.z;
            }
            return; // one bounded rescue attempt, not one for each lagging mob
        }
    }

    /** Upper-shelf support must be physical and near the marching edge. */
    private static boolean supportedUpperShelf(Company c,List<Mob> soldiers,
                                                double dx,double dz,int upperY){
        int supporters=0;
        double radius=Math.max(10,Math.hypot(c.columns*1.4,c.rows*1.4)*.8+4);
        for(Mob mob:soldiers){
            if(mob.getY()<upperY-.8 || mob.getY()>upperY+1.5)continue;
            double ox=mob.getX()-c.center.x,oz=mob.getZ()-c.center.z;
            if(ox*dx+oz*dz<1.0 || ox*ox+oz*oz>radius*radius)continue;
            int ground=RegimentGroundHeight.near(c.level,Mth.floor(mob.getX()),
                Mth.floor(mob.getZ()),mob.getY());
            if(ground!=Integer.MIN_VALUE && Math.abs(ground-mob.getY())<.8
                && ++supporters>=2)return true;
        }
        return false;
    }

    /**
     * Plan in formation-center coordinates. An edge soldier can be on a clear
     * lane while the regiment's center is directly inside a tree trunk; the
     * former anchor-offset projection reproduced that exact blocked route.
     * Choosing a center route also guarantees all accepted waypoint Y values
     * are measured at the same coordinates as the virtual formation center.
     */
    private static void requestRoute(Company c,List<Mob> soldiers,double cx,double cz,long now){
        // Legacy saved routes/edge-anchor offsets must never leak into a new
        // center-owned route after an update or world reload.
        c.anchorOffsetX=0;c.anchorOffsetZ=0;
        int baseX=Mth.floor(cx),baseZ=Mth.floor(cz);
        int floor=RegimentGroundHeight.near(c.level,baseX,baseZ,c.center.y);
        if(floor==Integer.MIN_VALUE || Math.abs(floor-c.center.y)>1.25){
            // The wall-top can be standable THREE BLOCKS above an army's feet.
            // This does not make the center *inside the wall* a valid starting
            // cell. Reject incompatible elevations and recover the virtual
            // center to ground reachable from its last known traveled lane.
            // Soldiers never teleport or phase through any wall.
            var previous=c.corridor.behind(2.0);
            boolean havePrevious=c.corridorActive
                && Math.hypot(previous.x()-cx,previous.z()-cz)<8.0;
            double best=Double.POSITIVE_INFINITY;
            int foundX=0,foundZ=0,foundY=0;
            for(int pass=0;pass<(havePrevious?2:1);pass++){
                for(int radius=1;radius<=3;radius++)for(int ox=-radius;ox<=radius;ox++)
                    for(int oz=-radius;oz<=radius;oz++){
                        if(Math.max(Math.abs(ox),Math.abs(oz))!=radius)continue;
                        int x=baseX+ox,z=baseZ+oz;
                        int y=RegimentGroundHeight.near(c.level,x,z,c.center.y);
                        if(y==Integer.MIN_VALUE||Math.abs(y-c.center.y)>1.25)continue;
                        if(havePrevious && pass==0
                            && !RegimentSharedTerrainPlanner.clearCenterSegment(
                                c.level,previous.x(),previous.z(),c.center.y,x+.5,z+.5))
                            continue;
                        double towardPrevious=havePrevious
                            ?Math.hypot(x+.5-previous.x(),z+.5-previous.z()):0.0;
                        double score=ox*ox+oz*oz+0.10*Math.hypot(c.targetX-x,c.targetZ-z)
                            +towardPrevious*.35;
                        if(score<best){best=score;foundX=x;foundZ=z;foundY=y;}
                    }
                if(Double.isFinite(best))break;
            }
            if(!Double.isFinite(best)){probeFailed(c,now);return;}
            c.center=new Vec3(foundX+.5,foundY,foundZ+.5);
            c.corridor.reset(c.center.x,c.center.z,Math.sin(c.heading),Math.cos(c.heading));
            c.centerReanchors++;
            cx=c.center.x;cz=c.center.z;
        }
        RegimentSharedTerrainPlanner.Search search=RegimentSharedTerrainPlanner.begin(
            c.level,cx,cz,c.center.y,c.targetX,c.targetZ,c.probeFailures>0);
        if(search==null){probeFailed(c,now);return;}
        c.terrainSearch=search;c.pending=true;c.route=List.of();c.waypointIndex=0;
        c.retryAt=now+10;
    }
    private static void probeFailed(Company c,long now){
        c.pending=false;c.route=List.of();c.waypointIndex=0;
        c.nextProbe=(c.nextProbe+1)%PROBE_COUNT;c.probeFailures++;
        // Rate-limit snapshots if all five focus points are genuinely blocked.
        c.retryAt=now+(c.probeFailures%PROBE_COUNT==0?12:2);
    }
    private static Pos nearest(Grid grid,BlockPos pos,int radius){
        Pos best=null;double bestD=Double.MAX_VALUE;
        for(int y=-2;y<=2;y++)for(int z=-radius;z<=radius;z++)for(int x=-radius;x<=radius;x++){
            Pos p=new Pos(pos.getX()+x,pos.getY()+y,pos.getZ()+z);
            double d=x*x+y*y*2+z*z;if(d<bestD&&grid.open(p)){bestD=d;best=p;}
        }
        return best;
    }
}
