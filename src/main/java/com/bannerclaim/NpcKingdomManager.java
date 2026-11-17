package com.bannerclaim;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import java.util.*;

public final class NpcKingdomManager {
    /** Physical NPC military regiments share the same temporary OP chunk test.
     * No extra NPC battle simulation is created by keeping them loaded. */
    static void appendVirtualLOD(MinecraftServer server,ServerPlayer viewer,List<RegimentVirtualLODTransfer.Company> out,int radius){
        String dimension=viewer.level().dimension().location().toString();
        for(Kingdom k:state(server).kingdoms.values())for(NpcPatrol p:k.patrols){
            if(p.strength<=0||p.dimension==null||!dimension.equals(p.dimension))continue;
            if((double)(p.x-viewer.getX())*(p.x-viewer.getX())+(double)(p.z-viewer.getZ())*(p.z-viewer.getZ())>(double)radius*radius)continue;
            // A deployed NPC regiment with no living physical entities still
            // needs an LOD: do not create an invisible gap while it is waiting
            // for virtualization/redeployment in unloaded terrain. If actual
            // soldiers exist, the physical snapshot channel draws them instead.
            if(p.deployed){
                boolean physical=false;
                for(UUID soldier:p.deployedUnits.values()){
                    Entity entity=viewer.serverLevel().getEntity(soldier);
                    if(entity!=null&&!entity.isRemoved()&&entity.isAlive()){physical=true;break;}
                }
                if(physical)continue;
            }
            if(out.size()>=RegimentVirtualLODTransfer.MAX)return;
            // Never query an unloaded chunk for height: doing so would generate or load terrain.
            int y=viewer.serverLevel().hasChunkAt(new net.minecraft.core.BlockPos(p.x,64,p.z))
                ?viewer.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.x,p.z)
                :64;
            float yaw=(float)Math.toDegrees(Math.atan2(p.targetX-p.x,p.targetZ-p.z));
            String kind=p.composition==null?"":p.composition.toLowerCase(java.util.Locale.ROOT);
            int variant=kind.contains("caval")||kind.contains("mounted")?2:
                kind.contains("artill")||kind.contains("cannon")||kind.contains("siege")?3:
                kind.contains("arch")||kind.contains("rifle")||kind.contains("matchlock")||kind.contains("ranged")?1:0;
            out.add(new RegimentVirtualLODTransfer.Company("npc:"+p.id,p.x,y,p.z,yaw,Math.min(256,p.strength),variant,
                RegimentVirtualLODTransfer.roster(p.roster)));
        }
    }

    /** UUID -> actual saved HYW recruitment item for physical NPC soldiers. */
    static void appendLODAliases(MinecraftServer server,java.util.Map<UUID,String> aliases){
        for(Kingdom k:state(server).kingdoms.values())for(NpcPatrol patrol:k.patrols)if(patrol.deployed){
            for(var e:patrol.deployedUnits.entrySet()){
                int slot=e.getKey();
                if(slot>=0&&slot<patrol.roster.size()&&!patrol.roster.get(slot).isBlank())
                    aliases.put(e.getValue(),patrol.roster.get(slot));
            }
        }
    }

    static List<RegimentChunkloadTest.Candidate> chunkloadTestCandidates(MinecraftServer server){
        List<RegimentChunkloadTest.Candidate> list=new ArrayList<>();
        for(Kingdom k:state(server).kingdoms.values())for(NpcPatrol p:k.patrols)
            if(p.deployed && !p.deployedUnits.isEmpty() &&p.dimension!=null &&!p.dimension.isBlank())
                list.add(new RegimentChunkloadTest.Candidate("npc:"+p.id,p.dimension,p.x,p.z,
                    List.copyOf(p.deployedUnits.values())));
        return list;
    }

    static void clearSession() {
        KingdomSimulationDebugger.reset();
        invalidateGeopoliticalGeometry();
        fastForward=null;
        enabled=true;adminViewers.clear();adminSnapshotHashes.clear();
        ConstructionCrew.clearSession();
        COMBAT_ROUNDS.clear();ORDERS_RECHECK.clear();ACTIVE_ENTITIES.clear();
        ACTIVE_GARRISON_UNITS.clear();GARRISON_ENTITIES.clear();
        ticketLastAttempt.clear();ticketServer=null;ticketsRecovered=false;ticketsUntilTick=0;
    }

    public NpcKingdomManager() {}
    // Runs only the virtual NPC systems; physical Minecraft time continues normally.
    // Target: 1 real second per virtual strategy cycle; bounded by a server-tick work budget.
    private static final int REAL_TICKS_PER_CYCLE=20;
    private static FastForward fastForward;
    private static final class FastForward {
        final long startedAtRealTick, initialVirtualTick, endingVirtualTick;
        final int cycles;
        long virtualTick, completedMovementSteps;
        FastForward(long realTick,long worldTick,int cycles){
            this.startedAtRealTick=realTick;
            // Round forward to a 200-tick movement step rather than losing up
            // to 199 virtual ticks at the beginning of a simulation run.
            this.initialVirtualTick=EconomicCycleClock.ceilMovementTick(worldTick);
            this.virtualTick=this.initialVirtualTick;
            this.endingVirtualTick=cycles==0?Long.MAX_VALUE-36000L:
                this.initialVirtualTick+36000L*cycles;
            this.cycles=cycles;
        }
    }
    static long simulationNow(MinecraftServer server){
        return fastForward==null?server.overworld().getGameTime()+state(server).virtualTimeOffset:fastForward.virtualTick;
    }
    /** All economic entry points use the same persistent virtual-time schedule.
     *  Old worlds are initialized at their next natural 30-minute boundary. */
    private static long nextEconomicCycleAt(MinecraftServer server,State s){
        if(s.nextEconomicCycleAt==Long.MIN_VALUE){
            s.nextEconomicCycleAt=EconomicCycleClock.firstDue(simulationNow(server));
            s.setDirty();
        }
        return s.nextEconomicCycleAt;
    }
    /** Refresh both overlays: construction markers are patrol snapshots, while
     *  finished protected claims are separate claim-map snapshots. */
    /** The admin ledger's countdown must match the actual economic scheduler,
     *  including an administrator's last manual time jump. */
    private static long untilEconomicCycle(MinecraftServer server,State s){
        return Math.max(0L,nextEconomicCycleAt(server,s)-simulationNow(server));
    }
    private static void refreshHoldingMaps(MinecraftServer server){
        for(ServerPlayer player:server.getPlayerList().getPlayers()){
            PatrolManager.snapshot(player);
            ClaimEvents.sendMapSnapshot(player);
        }
    }
    /** An admin economic-cycle step advances virtual time, not merely economic
     *  decisions. Construction, diplomacy deadlines and map percentages therefore
     *  advance together without touching the physical Minecraft day/night clock. */
    private static String advanceAdminEconomicCycle(MinecraftServer server){
        if(fastForward!=null)return "Cancel the running fast-forward before advancing a manual cycle.";
        State s=state(server);
        long oldTime=simulationNow(server);
        nextEconomicCycleAt(server,s); // initialize legacy schedules before moving time
        long newTime=EconomicCycleClock.advance(oldTime);
        s.virtualTimeOffset+=newTime-oldTime;
        runEconomicCycle(server); // resolves completed sites BEFORE AI may begin new ones
        s.nextEconomicCycleAt=EconomicCycleClock.afterCycle(newTime);
        s.setDirty();
        refreshHoldingMaps(server);
        return "Advanced all NPC kingdoms by one 30-minute virtual economic cycle. " +
            "Construction progress and holding maps have been updated.";
    }
    private static String startFastForward(MinecraftServer server,int cycles){
        if(fastForward!=null)return "Simulation already running. Cancel it first.";
        if(!enabled)return "Enable NPC simulation before fast-forwarding.";
        if(cycles<0||cycles>1_000_000)return "Enter 0 for unlimited or 1 to 1,000,000 cycles.";
        State s=state(server);
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:k.patrols)
            if(p.deployed||!p.deployedUnits.isEmpty())
                return "Cannot fast-forward while regiment "+p.id+" is physically deployed. Move out of battle/render range first.";
        if(KingdomSimulationDebugger.active())KingdomSimulationDebugger.stop(server,s);
        String recorderStart=KingdomSimulationDebugger.start(server,s);
        if(!KingdomSimulationDebugger.active())return recorderStart;
        nextEconomicCycleAt(server,s); // use the same schedule as normal and manual cycles
        fastForward=new FastForward(server.getTickCount(),simulationNow(server),cycles);
        // Explicit accelerated runs simulate exactly N complete economic cycles,
        // regardless of how close normal play was to its next cycle boundary.
        // Construction timestamps are NOT rebased: they remain absolute virtual
        // time, so the site still takes 108000 ticks from its actual start.
        s.nextEconomicCycleAt=EconomicCycleClock.afterCycle(fastForward.initialVirtualTick);
        s.setDirty();
        KingdomSimulationDebugger.beginRun(server,cycles);
        KingdomSimulationDebugger.note(server,"FAST_FORWARD_START","cycles="+cycles+" paceRealTicksPerCycle="+REAL_TICKS_PER_CYCLE);
        return "Fast-forward started: "+(cycles==0?"unlimited (Cancel to stop)":cycles+" cycles")+
            ". CPU-bounded virtual movement every 10s, warfare every 60s, strategy every 30m.";
    }
    private static String stopFastForward(MinecraftServer server,boolean completed){
        if(fastForward==null)return "No fast-forward running.";
        FastForward job=fastForward;
        KingdomSimulationDebugger.note(server,completed?"FAST_FORWARD_COMPLETE":"FAST_FORWARD_CANCEL",
            "cyclesRequested="+job.cycles+" virtualTicksProcessed="+(job.virtualTick-job.initialVirtualTick));
        State state=state(server);
        state.virtualTimeOffset=job.virtualTick-server.overworld().getGameTime();
        state.setDirty();
        fastForward=null;
        KingdomSimulationDebugger.endRun(server,state,completed?"COMPLETED":"CANCELED",
            (job.virtualTick-job.initialVirtualTick)/36000L,job.completedMovementSteps);
        refreshHoldingMaps(server); // no stale 0% sites or unclaimed map markers after completion
        return (completed?"Fast-forward completed: ":"Fast-forward canceled: ")+
            ((job.virtualTick-job.initialVirtualTick)/36000)+" full strategic cycles processed.";
    }
    private static void advanceFastForward(MinecraftServer server,State s){
        FastForward job=fastForward;
        if(job==null)return;
        long elapsedReal=Math.max(0,server.getTickCount()-job.startedAtRealTick);
        long target=job.initialVirtualTick+Math.min(job.endingVirtualTick-job.initialVirtualTick,
            elapsedReal*36000L/REAL_TICKS_PER_CYCLE);
        // 180 movement steps per cycle / 20 real ticks = 9 steps per tick.
        // Stop if this tick has already spent 5 ms in acceleration work.
        long started=System.nanoTime();
        long deadline=started+5_000_000L;
        // If the server lags, the simulation slows down rather than freezing the game.
        int budget=10;
        while(budget-->0&&job.virtualTick+200<=target&&System.nanoTime()<deadline){
            job.virtualTick+=200;
            // Follow the same ordering as the existing periodic NPC scheduler.
            if(job.virtualTick%1200==0){
                long phaseStart=System.nanoTime();
                strategicOrders(server,s);resolveWarfare(server,s);
                PatrolManager.assessBattlefieldMorale(server);
                KingdomSimulationDebugger.measure("MILITARY_AND_WARFARE",System.nanoTime()-phaseStart);
                KingdomSimulationDebugger.observe(server,s,"FAST_FORWARD_MILITARY");
            }
            long movementStart=System.nanoTime();
            movePatrols(server,s);
            PatrolManager.refreshBattlefieldsForSimulation(server);
            reorganizeRegiments(server,s);
            if(job.virtualTick%1200==0){consolidateHoldings(server,s);reinforceNearbyRegiments(server,s);}
            KingdomSimulationDebugger.measure("VIRTUAL_MOVEMENT",System.nanoTime()-movementStart);
            KingdomSimulationDebugger.observe(server,s,"FAST_FORWARD_MOVEMENT");
            long due=nextEconomicCycleAt(server,s);
            if(EconomicCycleClock.isDue(job.virtualTick,due)){
                long phaseStart=System.nanoTime();
                runEconomicCycle(server);
                s.nextEconomicCycleAt=EconomicCycleClock.afterCycle(due);
                s.setDirty();
                KingdomSimulationDebugger.measure("ECONOMIC_CYCLE",System.nanoTime()-phaseStart);
            }
            job.completedMovementSteps++;
        }
        KingdomSimulationDebugger.measure("FAST_FORWARD_TICK",System.nanoTime()-started);
        if(job.virtualTick>=job.endingVirtualTick){
            String message=stopFastForward(server,true);
            for(ServerPlayer player:server.getPlayerList().getPlayers())if(player.hasPermissions(2))
                player.sendSystemMessage(Component.literal(message));
        }
    }
    private static boolean enabled = true;
    private static final Map<UUID,Integer> adminViewers=new HashMap<>();
    private static final Map<UUID,Integer> adminSnapshotHashes=new HashMap<>();
    static boolean simulationEnabled(){return enabled;}
    /** Exactly one culture per kingdom. A culture is never reassigned while its kingdom exists. */
    static final String[] CULTURES={"desert_sultanate","woodland_ranger","rohan","orcish","dwarven","elvish","undead","demon"};
    static boolean validCulture(String culture){
        for(String available:CULTURES)if(available.equals(culture))return true;
        return false;
    }
    private static String availableCulture(State s){
        Set<String> used=new HashSet<>();
        for(Kingdom k:s.kingdoms.values())if(validCulture(k.culture))used.add(k.culture);
        List<String> available=new ArrayList<>();
        for(String culture:CULTURES)if(!used.contains(culture))available.add(culture);
        return available.isEmpty()?"":available.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(available.size()));
    }
    /** Existing saves gain distinct cultures in their saved creation order. */
    private static boolean assignLegacyCultures(State s){
        boolean changed=false;
        for(Kingdom k:s.kingdoms.values())if(!validCulture(k.culture)){
            String chosen=availableCulture(s);
            if(chosen.isEmpty()){
                BannerClaim.LOGGER.warn("No unused NPC culture for existing kingdom {} (eight-culture limit)",k.name);
                continue;
            }
            k.culture=chosen;changed=true;
        }
        return changed;
    }

    static class Territory {
        String name, dimension; int x,y,z,reserve=0,active=0,capacity=100,garrisonLevel=1,garrisonSoldiers=10; int sizeChunks=3; boolean claimed=false, pending=false; int garrisonPolicyTarget=-1;
        long lastGarrisonDownsizeTick=Long.MIN_VALUE/2,lastInfrastructureDemolitionTick=Long.MIN_VALUE/2;
        String lastInfrastructureDemolishedCategory="";
        // Saved separately from the virtual claim: actual tower blocks exist only in loaded terrain.
        boolean towerPlaced=false; int towerBaseY=0, towerBuildRevision=0; String towerTemplate="";
        // Immutable original founder, independent of present owner and renamed banners.
        // Legacy captures reconstructed from saved history are explicitly marked inferred.
        String founderId="",founderName=""; boolean founderInferred=false;
        // One persistent progress counter shared by virtual dice combat and physical red flags.
        String npcSiegeAttacker=""; int npcSiegeProgress=0;
        CompoundTag towerSnapshot=new CompoundTag(); ListTag towerSupports=new ListTag();
        final List<MilitaryGarrisonRoster.Soldier> garrisonRoster=new ArrayList<>();
        final HoldingInfrastructure.Site infrastructure=new HoldingInfrastructure.Site();
        long recentlyCapturedAt=-1, recentlyFoundedAt=-1;
        // Saved per-hold raiding memory. Prevent the same kingdom from farming a
        // garrison-less holding repeatedly; other combatants are not protected.
        long lastSackedAt=-1;
        String lastSacker="";
        void reconcileGarrisonRoster(){MilitaryGarrisonRoster.reconcile(garrisonRoster,garrisonSoldiers);}
        Territory(String n,String d,int a,int b){name=n;dimension=d;x=a;z=b;}
        CompoundTag save(){reconcileGarrisonRoster();CompoundTag t=new CompoundTag();t.putString("name",name);t.putString("dimension",dimension);t.putInt("x",x);t.putInt("y",y);t.putInt("z",z);t.putInt("sizeChunks",sizeChunks);t.putString("npcSiegeAttacker",npcSiegeAttacker);t.putInt("npcSiegeProgress",npcSiegeProgress);t.putBoolean("claimed",claimed);t.putBoolean("pending",pending);t.putInt("reserve",reserve);t.putInt("active",active);t.putInt("capacity",capacity);t.putInt("garrisonLevel",garrisonLevel);t.putInt("garrisonSoldiers",garrisonSoldiers);t.putInt("garrisonPolicyTarget",garrisonPolicyTarget);
            t.putLong("lastGarrisonDownsizeTick",lastGarrisonDownsizeTick);
            t.putLong("lastInfrastructureDemolitionTick",lastInfrastructureDemolitionTick);
            t.putString("lastInfrastructureDemolishedCategory",lastInfrastructureDemolishedCategory);
            t.put("garrisonRoster",MilitaryGarrisonRoster.saveBare(garrisonRoster));
            t.putLong("recentlyCapturedAt",recentlyCapturedAt);t.putLong("recentlyFoundedAt",recentlyFoundedAt);
            t.putLong("lastSackedAt",lastSackedAt);t.putString("lastSacker",lastSacker);
            t.putString("infrastructure164",infrastructure.serialize());t.putString("founderId",founderId);t.putString("founderName",founderName);t.putBoolean("founderInferred",founderInferred);
            t.putBoolean("towerPlaced",towerPlaced);t.putInt("towerBaseY",towerBaseY);t.putInt("towerBuildRevision",towerBuildRevision);t.putString("towerTemplate",towerTemplate);
            if(towerPlaced){t.put("towerSnapshot",towerSnapshot);t.put("towerSupports",towerSupports);}
            return t;}
        static Territory load(CompoundTag t){Territory v=new Territory(t.getString("name"),t.getString("dimension"),t.getInt("x"),t.getInt("z"));v.y=t.getInt("y");v.npcSiegeAttacker=t.getString("npcSiegeAttacker");v.npcSiegeProgress=Math.max(0,t.getInt("npcSiegeProgress"));v.sizeChunks=t.contains("sizeChunks")?Math.max(3,Math.min(12,t.getInt("sizeChunks"))):3;v.claimed=t.getBoolean("claimed");v.pending=t.getBoolean("pending");v.reserve=t.getInt("reserve");v.active=t.getInt("active");v.capacity=t.getInt("capacity");v.garrisonLevel=t.contains("garrisonLevel")?t.getInt("garrisonLevel"):1;v.garrisonSoldiers=t.contains("garrisonSoldiers")?t.getInt("garrisonSoldiers"):10;v.garrisonPolicyTarget=t.contains("garrisonPolicyTarget")?Math.max(-1,t.getInt("garrisonPolicyTarget")):-1;
            v.lastGarrisonDownsizeTick=t.contains("lastGarrisonDownsizeTick")?t.getLong("lastGarrisonDownsizeTick"):Long.MIN_VALUE/2;
            v.lastInfrastructureDemolitionTick=t.contains("lastInfrastructureDemolitionTick")?t.getLong("lastInfrastructureDemolitionTick"):Long.MIN_VALUE/2;
            v.lastInfrastructureDemolishedCategory=t.getString("lastInfrastructureDemolishedCategory");
            v.recentlyCapturedAt=t.contains("recentlyCapturedAt")?t.getLong("recentlyCapturedAt"):-1;
            v.recentlyFoundedAt=t.contains("recentlyFoundedAt")?t.getLong("recentlyFoundedAt"):-1;
            v.lastSackedAt=t.contains("lastSackedAt")?t.getLong("lastSackedAt"):-1;
            v.lastSacker=t.getString("lastSacker");
            if(t.contains("garrisonRoster",Tag.TAG_LIST))v.garrisonRoster.addAll(
                MilitaryGarrisonRoster.loadBare(t.getList("garrisonRoster",Tag.TAG_COMPOUND)));
            v.reconcileGarrisonRoster();
            v.infrastructure.deserialize(t.getString("infrastructure164"),v.sizeChunks);
            v.founderId=t.getString("founderId");v.founderName=t.getString("founderName");v.founderInferred=t.getBoolean("founderInferred");
            v.towerPlaced=t.getBoolean("towerPlaced");v.towerBaseY=t.getInt("towerBaseY");v.towerBuildRevision=t.getInt("towerBuildRevision");v.towerTemplate=t.getString("towerTemplate");
            if(t.contains("towerSnapshot",Tag.TAG_COMPOUND))v.towerSnapshot=t.getCompound("towerSnapshot");
            if(t.contains("towerSupports",Tag.TAG_LIST))v.towerSupports=t.getList("towerSupports",Tag.TAG_COMPOUND);
            return v;}
    }
    /** A foundation project is NOT a territory or land claim. It can be interrupted
     * by one hostile regiment, has no garrison and cannot produce income or troops.
     * It is promoted only after its full three-cycle construction duration. */
    static final class ConstructionSite {
        final String name,dimension;final int x,z;
        long readyAt,startedAt;
        String status="Surveyed", assignedGuard="",template="";
        int garrisonSoldiers=0; // legacy unfinished sites default to 0; new sites include ten funded guards
        int danger=0,baseY=0,appliedStage=0;
        final java.util.List<Integer> writtenIndices=new java.util.ArrayList<>();
        final java.util.List<Integer> originalIds=new java.util.ArrayList<>();
        final java.util.Set<Integer> writtenLookup=new java.util.HashSet<>();
        ListTag originalPalette=new ListTag();
        // The scanning cursor is deliberately transient: a restart rescans and
        // skips recorded cells, preserving already placed blocks.
        transient int scanCursor=0,scanStage=-1;
        transient boolean cleanupDirty=false;
        ConstructionSite(String name,String dimension,int x,int z,long readyAt){
            this.name=name;this.dimension=dimension;this.x=x;this.z=z;this.readyAt=readyAt;
            this.startedAt=readyAt-HoldingConstructionMath.CYCLE_TICKS;
        }
        int completionPercent(long now){return (int)Math.floor(100.0*
            HoldingConstructionMath.progress(now,startedAt,readyAt));}
        CompoundTag save(){CompoundTag tag=new CompoundTag();
            tag.putString("name",name);tag.putString("dimension",dimension);
            tag.putInt("x",x);tag.putInt("z",z);tag.putLong("readyAt",readyAt);
            tag.putLong("startedAt",startedAt);tag.putString("template",template);
            tag.putInt("baseY",baseY);tag.putInt("appliedStage",appliedStage);
            tag.putString("status",status);tag.putString("assignedGuard",assignedGuard);
            tag.putInt("danger",danger);tag.putInt("garrisonSoldiers",garrisonSoldiers);
            tag.putIntArray("writtenIndices",writtenIndices.stream().mapToInt(Integer::intValue).toArray());
            tag.putIntArray("originalIds",originalIds.stream().mapToInt(Integer::intValue).toArray());
            tag.put("originalPalette",originalPalette);
            return tag;
        }
        static ConstructionSite load(CompoundTag tag){
            ConstructionSite site=new ConstructionSite(tag.getString("name"),tag.getString("dimension"),
                tag.getInt("x"),tag.getInt("z"),tag.getLong("readyAt"));
            // Old Phase 10 saves retain their one-cycle finish time.
            if(tag.contains("startedAt"))site.startedAt=tag.getLong("startedAt");
            site.template=tag.getString("template");site.baseY=tag.getInt("baseY");
            site.appliedStage=tag.getInt("appliedStage");
            site.status=tag.getString("status");site.assignedGuard=tag.getString("assignedGuard");
            site.danger=tag.getInt("danger");site.garrisonSoldiers=Math.max(0,Math.min(10,tag.getInt("garrisonSoldiers")));
            site.originalPalette=tag.getList("originalPalette",Tag.TAG_COMPOUND);
            int[] indices=tag.getIntArray("writtenIndices"),states=tag.getIntArray("originalIds");
            for(int i=0;i<Math.min(indices.length,states.length);i++){
                site.writtenIndices.add(indices[i]);site.originalIds.add(states[i]);
                site.writtenLookup.add(indices[i]);
            }
            return site;
        }
    }
    /** A persistent virtual unit, independent of chunk/entity loading. */
    private static final int NPC_COMPANY_SOLDIERS=10;
    static class NpcPatrol {
        String id, dimension, composition, order="TERRITORY", objectiveKey="";
        String formation="square";
        int home, x, z, targetX, targetZ, strength=NPC_COMPANY_SOLDIERS;
        RegimentVeterancy veterans=new RegimentVeterancy();
        boolean reliefSortie=false;
        // A field intervention is a temporary detour, never a replacement for a campaign mission.
        String savedOrder="", assistAllyId="";
        int savedTargetX=0,savedTargetZ=0;
        long assistCooldownUntil=0L,assistDeadline=0L,retreatUntil=0L;
        int disorganizedStacks;
        // Persist prolonged Pestilent Crucible exposure per NPC regiment.
        // Older saves have no tag and correctly default to zero exposure.
        int miasmaExposureCycles;
        double disorganizationWork;
        long recoveryLastTick;
        boolean battlefieldRetreating;
        final List<String> roster=new ArrayList<>();
        final List<UUID> soldierIds=new ArrayList<>();
        final List<Integer> soldierVeteranLevels=new ArrayList<>(),soldierVeteranExperience=new ArrayList<>();
        void reconcileSoldierIds(){
            while(soldierIds.size()>roster.size())soldierIds.remove(soldierIds.size()-1);
            while(soldierIds.size()<roster.size())soldierIds.add(UUID.randomUUID());
            while(soldierVeteranLevels.size()>roster.size())soldierVeteranLevels.remove(soldierVeteranLevels.size()-1);
            while(soldierVeteranExperience.size()>roster.size())soldierVeteranExperience.remove(soldierVeteranExperience.size()-1);
            while(soldierVeteranLevels.size()<roster.size())soldierVeteranLevels.add(veterans.level);
            while(soldierVeteranExperience.size()<roster.size())soldierVeteranExperience.add(veterans.experience);
        }
        final List<FactionBlueprints.UnitSpec> unitSpecs=new ArrayList<>();
        String designName="";
        // Transient physical representation, never saved as additional troops.
        final Map<Integer,UUID> deployedUnits=new HashMap<>();
        boolean deployed=false;
        NpcPatrol(String id, Territory t, int home, String composition) {
            this.id=id;this.dimension=t.dimension;this.home=home;this.x=t.x;this.z=t.z;
            this.targetX=t.x;this.targetZ=t.z;this.composition=composition;
            this.strength=RegimentTypes.plannedCount(composition);
        }
        CompoundTag save(){reconcileSoldierIds();CompoundTag n=new CompoundTag();n.putString("id",id);n.putString("dimension",dimension);n.putString("composition",composition);n.putString("formation",formation);n.putString("order",order);n.putInt("home",home);n.putInt("x",x);n.putInt("z",z);n.putInt("targetX",targetX);n.putInt("targetZ",targetZ);n.putInt("strength",strength);n.putBoolean("reliefSortie",reliefSortie);
            n.putString("objectiveKey",objectiveKey);n.putString("savedOrder",savedOrder);n.putString("assistAllyId",assistAllyId);
            n.putInt("savedTargetX",savedTargetX);n.putInt("savedTargetZ",savedTargetZ);
            n.putLong("assistCooldownUntil",assistCooldownUntil);n.putLong("assistDeadline",assistDeadline);n.putLong("retreatUntil",retreatUntil);
            n.putInt("disorganizedStacks",disorganizedStacks);n.putInt("miasmaExposureCycles",miasmaExposureCycles);n.putDouble("disorganizationWork",disorganizationWork);
            n.putLong("recoveryLastTick",recoveryLastTick);n.putBoolean("battlefieldRetreating",battlefieldRetreating);
            n.put("veterancy",veterans.save());
            ListTag units=new ListTag();for(int i=0;i<roster.size();i++){
                CompoundTag e=new CompoundTag();e.putString("item",roster.get(i));
                e.putUUID("soldierId",soldierIds.get(i));
                e.putInt("veteranLevel",soldierVeteranLevels.get(i));
                e.putInt("veteranExperience",soldierVeteranExperience.get(i));units.add(e);
            }n.put("roster",units);n.putString("editorUnitSpecs",FactionBlueprints.GSON.toJson(unitSpecs));n.putString("editorDesignName",designName);return n;}
        static NpcPatrol load(CompoundTag n){NpcPatrol p=new NpcPatrol(n.getString("id"),new Territory("",n.getString("dimension"),n.getInt("x"),n.getInt("z")),n.getInt("home"),n.getString("composition"));p.order=n.getString("order");p.formation=n.contains("formation")?n.getString("formation"):"square";p.targetX=n.getInt("targetX");p.targetZ=n.getInt("targetZ");p.strength=n.getInt("strength");p.reliefSortie=n.getBoolean("reliefSortie");
            p.objectiveKey=n.getString("objectiveKey");p.savedOrder=n.getString("savedOrder");p.assistAllyId=n.getString("assistAllyId");
            p.savedTargetX=n.getInt("savedTargetX");p.savedTargetZ=n.getInt("savedTargetZ");
            p.assistCooldownUntil=n.getLong("assistCooldownUntil");p.assistDeadline=n.getLong("assistDeadline");p.retreatUntil=n.getLong("retreatUntil");
            p.disorganizedStacks=Math.max(0,n.getInt("disorganizedStacks"));p.miasmaExposureCycles=Math.max(0,n.getInt("miasmaExposureCycles"));
            p.disorganizationWork=Math.max(0,n.getDouble("disorganizationWork"));
            p.recoveryLastTick=n.getLong("recoveryLastTick");p.battlefieldRetreating=n.getBoolean("battlefieldRetreating");
            if(n.contains("veterancy",Tag.TAG_COMPOUND))p.veterans=RegimentVeterancy.load(n.getCompound("veterancy"));
            for(Tag e:n.getList("roster",Tag.TAG_COMPOUND)){
                CompoundTag unit=(CompoundTag)e;p.roster.add(unit.getString("item"));
                p.soldierIds.add(unit.hasUUID("soldierId")?unit.getUUID("soldierId"):UUID.randomUUID());
                p.soldierVeteranLevels.add(unit.contains("veteranLevel")?unit.getInt("veteranLevel"):p.veterans.level);
                p.soldierVeteranExperience.add(unit.contains("veteranExperience")?unit.getInt("veteranExperience"):p.veterans.experience);
            }migrateArtilleryCrew(p);p.reconcileSoldierIds();p.unitSpecs.addAll(FactionBlueprints.readUnits(n.getString("editorUnitSpecs")));p.designName=n.getString("editorDesignName");return p;}
    }
    // Same combat classification table as the player and Regiment Lab. Legacy
    // MILITIA/HEAVY/MIXED/ELITE names remain accepted for existing saves.
    private static final String[] COMPOSITIONS={"INFANTRY","SHIELD","PIKE","ARCHERS","MATCHLOCK","RIFLE","CAVALRY","ARTILLERY","SPECIAL", "MILITIA","HEAVY","MIXED","ELITE"};
    private static String composition(Kingdom k){
        int tier=Math.min(5,1+k.territories.size()/5);
        String[] choices=tier>=4?new String[]{"INFANTRY","SHIELD","PIKE","ARCHERS","MATCHLOCK","RIFLE","CAVALRY","SPECIAL"}:
            tier>=3?new String[]{"INFANTRY","SHIELD","PIKE","ARCHERS","MATCHLOCK","CAVALRY"}:
            new String[]{"INFANTRY","SHIELD","PIKE","ARCHERS","CAVALRY"};
        return choices[Math.floorMod(k.expansionCount+k.patrolSerial,choices.length)];
    }
    /** Siege weapons are genuine HYW recruitment items. Artillery composition
     * changes with kingdom development without adding any simulation actors. */
    private static String artilleryType(Kingdom k,NpcPatrol p){
        int tier=k.territories.size();
        String[] choices=tier<5?new String[]{"springald","mangonels"}:
            tier<12?new String[]{"springald","mangonels","trebuchets","cannon","culverin"}:
            new String[]{"springald","mangonels","trebuchets","cannon","culverin",
                "bombard","great_bombard","ribauldequin","nest_of_bees"};
        return choices[Math.floorMod(p.id.hashCode()+k.culture.hashCode(),choices.length)];
    }
    /** Use actual HYW recruitment item IDs; quality tiers belong to scrolls, not entity IDs. */
    private static void generateRoster(Kingdom k,NpcPatrol p){
        if(!p.roster.isEmpty())return;
        // Named company blueprints are pre-spawn designs; recruit through the existing
        // economy and caps. Each composition cycles through its saved designs.
        List<FactionBlueprints.CompanySpec> matching=k.editorCompanyDesigns.stream()
            .filter(c->p.composition.equals(c.composition)&&c.units!=null&&(c.units.size()==10||c.units.size()==50||c.units.size()==NPC_COMPANY_SOLDIERS||c.units.size()==RegimentTypes.plannedCount(p.composition))).toList();
        if(!matching.isEmpty()){
            int n=k.editorDesignCycles.getOrDefault(p.composition,0);
            FactionBlueprints.CompanySpec picked=matching.get(Math.floorMod(n,matching.size()));
            k.editorDesignCycles.put(p.composition,n==Integer.MAX_VALUE?0:n+1);
            p.designName=picked.name;
            for(int i=0;i<RegimentTypes.plannedCount(p.composition);i++){
                FactionBlueprints.UnitSpec unit=picked.units.get(i%picked.units.size());
                p.roster.add(unit.item);
                p.unitSpecs.add(unit.copy());
            }
            p.strength=p.roster.size();return;
        }
        // Legacy composition templates remain supported for older editor worlds.
        List<String> custom=k.companyTemplates.get(p.composition);
        if(custom!=null&&(custom.size()==10||custom.size()==50||custom.size()==NPC_COMPANY_SOLDIERS||custom.size()==RegimentTypes.plannedCount(p.composition))){
            for(int i=0;i<RegimentTypes.plannedCount(p.composition);i++)p.roster.add(custom.get(i%custom.size()));
            p.strength=p.roster.size();return;
        }
        int tier=Math.min(3,Math.max(0,k.territories.size()/5));
        String category=RegimentTypes.canonical(p.composition);
        for(String base:RegimentTypes.defaultItems(category,artilleryType(k,p))){
            String id=base;
            int quality=category.equals("SPECIAL")?Math.max(2,tier):tier;
            if(!siegeWeapon(id)&&quality>0){
                String upgraded=id+"_"+quality;
                var key=ResourceLocation.tryParse(upgraded);
                if(key!=null&&BuiltInRegistries.ITEM.containsKey(key))id=upgraded;
            }
            p.roster.add(id);
        }
        p.strength=p.roster.size();
    }
    /** Exact tier-zero generator defaults exposed to the blueprint editor. */
    static List<String> editorDefaultRoster(String category){
        if(!Arrays.asList(COMPOSITIONS).contains(category))return List.of();
        Kingdom fake=new Kingdom("EditorPreview");
        fake.culture="PLAINS";
        Territory dummy=new Territory("Preview","minecraft:overworld",0,0);
        NpcPatrol p=new NpcPatrol("preview",dummy,0,category);
        generateRoster(fake,p);
        return List.copyOf(p.roster);
    }
    private static boolean siegeWeapon(String item){return NpcStrategicMath.siegeWeapon(item);}
    private static boolean siegeEngineer(String item){return NpcStrategicMath.siegeEngineer(item);}
    private static int operationalArtillery(NpcPatrol p){return NpcStrategicMath.operationalArtillery(p.roster);}
    /** Older artillery rosters had two uncrewed cannons. Exchange two existing
     * infantry slots for engineers; never create extra soldiers or weapons. */
    private static void migrateArtilleryCrew(NpcPatrol p){
        if(!"ARTILLERY".equals(p.composition))return;
        int missing=0;
        for(String item:p.roster){
            if(siegeWeapon(item))missing++;
            else if(siegeEngineer(item))missing--;
        }
        for(int i=p.roster.size()-1;i>=0&&missing>0;i--){
            String item=p.roster.get(i);
            if(item.startsWith("hundred_years_war:scroll_")&&!siegeEngineer(item)){
                p.roster.set(i,"hundred_years_war:scroll_siege_engineer");
                missing--;
            }
        }
    }
    /** Suppression is shared by nearby, committed companies in this battlegroup.
     * Distant units and companies assaulting other targets cannot contribute. */
    private static int siegeSuppression(Kingdom attacker,Territory target,NpcPatrol initiator){
        int suppression=0;
        for(NpcPatrol p:attacker.patrols){
            if(p.strength<=0||!target.dimension.equals(p.dimension)
                ||distSq(p.x,p.z,target.x,target.z)>128L*128L)continue;
            if(p!=initiator&&!("OFFENSIVE".equals(p.order)||"OPPORTUNITY".equals(p.order)))continue;
            if(p!=initiator&&distSq(p.targetX,p.targetZ,target.x,target.z)>128L*128L)continue;
            suppression+=operationalArtillery(p)+(operationalArtillery(p)>0&&p.veterans.has("Siegebreaker")?2:0);
        }
        if(edict(attacker,NpcEdicts.Policy.ARTILLERY_COMMISSION))suppression+=suppression/2;
        return Math.min(18,suppression); // no fortification can exceed +18
    }
    static int fortificationBonus(Territory t){return NpcStrategicMath.fortificationBonus(t.sizeChunks)+t.infrastructure.effect("fortification");}
    private static int localDeploymentCap(Territory t){return NpcStrategicMath.localDeploymentCap(t.sizeChunks)+t.infrastructure.effect("deployment");}
    private static int garrisonCapacity(Territory t){return t.garrisonLevel*10+t.infrastructure.effect("garrisonCapacity");}
    private static int infrastructureEffect(Kingdom k,String key){
        int value=0;for(Territory t:k.territories)if(t.claimed)value+=t.infrastructure.effect(key);return value;
    }
    private static int infrastructureBest(Kingdom k,String key){
        int value=0;for(Territory t:k.territories)if(t.claimed)value=Math.max(value,t.infrastructure.effect(key));return value;
    }
    private static int artilleryRecruitSurcharge(String type){return "ARTILLERY".equals(type)?60:0;}

    private static String ordinal(int n) {
        int mod100=n%100;
        String suffix=(mod100>=11&&mod100<=13)?"th":switch(n%10){case 1->"st";case 2->"nd";case 3->"rd";default->"th";};
        return n+suffix;
    }
    // Stable, location-aware fantasy holding names. No chunk loads or new world generation.
    private static final String[] WOOD={"Timber","Oak","Pine","Birch","Cedar","Willow","Elm","Moss","Thorn","Briar","Fern","Grove","Ash","Yew","Hazel","Bramble","Green","Wild","Leaf","Root","Wolf","Stag","Raven","Fox","Slate","Granite","Flint","Shale","Stone","Rock","Boulder","Quarry","Outcrop","Ravine","Timberline","Oldgrowth","Ironbark","Blackroot","Deepwood","Stagstone","Stonepine","Crow","Boar","Antler","Runestone","Relic","Ancient","Lost","Fallen","Hidden"};
    private static final String[] WET={"Swamp","Marsh","Mire","Reed","Fen","Bog","Mist","Sedge","Mud","Dusk","Brine","Rush","Tarn","Murk","Water","Silt","Frog","Heron","Black","Moss","Stone","Shale","Slate","Gravel","Peat","Blackwater","Stillwater","Fog","Sunken","Lost","Old","Weeping","Wraith","Grave","Revenant","Drift","Rot","Brackish","Deep","Watchfire","Halfmoon","Runestone"};
    private static final String[] COLD={"Frost","Snow","Ice","Winter","Rime","White","North","Glacier","Hail","Cold","Pale","Hoar","Wolf","Silver","Storm","Frozen","Stone","Slate","Granite","Crag","Icefall","Frostbite","Blizzard","Whitecap","Scree","Shard","Shardstone","Northwind","Grim","Winterhold","Old","Ancient","Runic","Grave","Iron","Deepfrost","Icebound"};
    private static final String[] DRY={"Dune","Sand","Sun","Dust","Amber","Ochre","Scorch","Dry","Cinder","Sirocco","Gold","Red","Flint","Sage","Heat","Ash","Stone","Rock","Crag","Butte","Mesa","Plateau","Shale","Quarry","Salt","Sunstone","Basalt","Canyon","Gorge","Arid","Burnt","Redstone","Sunscar","Broken","Lost","Old","Scarab","Vulture","Scorpion","Obsidian","Ancient"};
    private static final String[] HEIGHT={"High","Peak","Crag","Cliff","Stone","Ridge","Sky","Cloud","Eagle","Hawk","Summit","Crown","Rock","Spire","Wind","Thunder","Granite","Iron","Basalt","Slate","Shale","Flint","Limestone","Marble","Bedrock","Boulder","Outcrop","Scree","Quarry","Escarpment","Bluff","Chasm","Gorge","Cleft","Ravine","Pass","Notch","Talon","Runestone","Old","Ancient","Broken","Grim","Blackrock","Redrock"};
    private static final String[] PLAINS={"Wind","Grass","Field","Meadow","Brook","Vale","River","Sun","Golden","Wheat","Green","Stone","Hearth","Silver","Dawn","Fox","Hare","Crown","Shield","Banner","King","Red","Granite","Slate","Shale","Flint","Boulder","Quarry","Outcrop","Lowland","Upland","Bluff","Knoll","Ravine","Gully","Ford","Crossroad","Waystone","Milestone","Barrow","Tumulus","Ruin","Old","Ancient","Fallen","Broken","Grim","Lost","Blackrock","Redrock","Ironstone"};
    private static final String[] FUNCTION={"Guard","Shield","Iron","Crown","Sentinel","Watch","War","Beacon","Spear","Lance","Hammer","Sword","Arrow","Ember","Flame","Valor","Lion","Dragon","Falcon","Warden","Vigil","Bastion","March","Royal","Bright","Black","Blood","Steel","Copper","Bronze","Fort","Torch","Garrison","Oath","Relic","Rune","Runic","Grave","Barrow","Ancestor","Oldguard","Ironbound","Stonebound","Gatekeeper","Stormward","Highwarden","Grimward","Borderlord","Blackguard","Wayfarer","Exile","Outrider","Reaver","Conqueror","Marshal","Legion","Standard","Throneguard","Ironhand","Blackstone","Stonefist","Warhorn","Drake","Wyvern"};
    private static final String[] ENDINGS={"horn","lodge","haven","ford","crest","fall","wick","mere","thorn","spire","watch","brook","wood","wall","stone","gate","rest","field","reach","vale","glen","ridge","water","well","brook","keep","mark","stead","moor","croft","hollow","briar","hearth","peak","rock","fall","guard","hold","shield","reach","point","cliff","marsh","light","shade","song","haven","brook","bend","pass","ward","dell","den","hame","burn","fen","shore","bank","barrow","cross","spring","bridge","mill","harrow","moor","cairn","forge","vale","ford","mere","crest","gate","wall","watch","bloom","helm","mount","reach","spine","rest","dawn","dusk","run","spear","thorn","spire","mark","strand","fell","harbour","harbor","stone","well","hollow","cliff","bough","leaf","crown","ward","point","grove","lodge","ridge","glen","brink","stead","hearth","river","rill","haven","field","wind","gate","vale","wick","fall","brook","wood","hill","dale","march","helm","shield","hold","rock","tower","beacon","rest","cross","pass","forge","cairn","barrow","sward","weald","wynd","drift","mire","fen","strand","bay","shore","gorge","cleft","firth","wold","holt","mead","knoll","hame","tarn","ledge","crag","peak","gale","flame","ember","spark","ash","sedge","reed","branch","root","bloom","shade","star","moon","sun","mist","rime","frost","snow","rain","storm","thunder","cloud","sky","hawk","wolf","stag","raven","fox","bear","boar","eagle","lion","hart","dragon","serpent","wyvern","griffin","falcon","swan","heron","otter","badger","hound","crow","rook","owl","lynx","ram","bull","buck","hart","wren","finch","lark","kite","thorn","briar","bramble","hazel","willow","birch","oak","pine","cedar","yew","elm","ash","maple","rowan","alder","spruce","fir","juniper","hemlock","larch","sequoia","ivy","moss","fern","thistle","heather","clover","reed","rush","sedge","nettles","bracken","heath","wheat","barley","rye","oat","grain","mill","smith","forge","anvil","hammer","sword","lance","arrow","spear","bow","banner","crown","throne","sentry","guard","vigil","warden","sentinel","watcher","keeper","herald","march","border","frontier","palisade","rampart","bastion","bulwark","redoubt","fortress","citadel","sanctum","refuge","asylum","harbour","shelter","roost","nest","perch","eyrie","den","burrow","lair","hide","haven","slab","slate","shale","granite","flint","basalt","marble","limestone","quarry","outcrop","boulder","bedrock","stonefield","stonefall","rockfall","rockslide","scree","escarpment","bluff","plateau","mesa","butte","canyon","ravine","chasm","notch","rift","scar","riftwall","stonewall","stonegate","stoneward","stonehelm","stonecross","stonewatch","rockwatch","rockspire","ironspire","ironwall","ironpass","waystone","milestone","standingstone","monolith","obelisk","ruin","crypt","tomb","sepulcher","mausoleum","tumulus","grave","graveyard","shrine","altar","temple","sanctuary","catacomb","ossuary","vault","archive","scriptorium","watchfire","signal","pyre","torchlight","blackwater","deepwater","underpass","underhill","undercroft","undergate","understone","blackrock","redrock","greyrock","whitecliff","highcliff","lowcliff","ironcliff","stormcliff","stonebridge","drawbridge","causeway","roadstead","crossroads","trail","way","road","marchland","borderland","threshold","verge","gatehouse","portcullis","moat","ditch","earthwork","trench","barricade","battlement","parapet","curtain","keepwall","watchpost","guardpost","signalpost","encampment","camp","forgefire","smelter","kiln","foundry","mine","shaft","delve","pit","excavation","cutting","hewn","hammerfall","anvilfall","oldroad","oldstone","oldwatch","oldgate","oldkeep","fallenking","fallenstar","deadking","deadwood","ghostlight","wraith","phantom","shadow","echo","whisper","legend","legacy","oath","vow","pledge","standard","remnant","heirloom","ancestor","kingstone","thronestone","crownstone","dragonstone","wyrmstone","runestone","spellstone","wardstone","bloodstone","moonstone","sunstone","starstone","stormstone","thunderstone","froststone","emberstone"};
    private static final String[] TYPES={"Hold","Keep","Bulwark","Bastion","Watch","Overlook","Outpost","Fort","Redoubt","Stronghold","Tower","Guard","Garrison","Citadel","Rampart","Ward","Beacon","Palisade","Refuge","Lookout","Fortress","Stead","Encampment","Stockade","Blockhouse","Gatehouse","Watchpost","Guardpost","Signal Tower","Border Fort","Stone Fort","Fortlet","Fortified Camp","March Keep","Stonehold","Rockhold","Highwatch","Watchfort","Outwork","Earthwork","Bridgehead","Passguard","Cliffwatch","Stonewatch","War Camp","Fortified Hold","Waystation","Marchpost","Guardtower","Stone Bastion","Frontier Hold","Border Keep"};
    private static String uniqueHoldingName(MinecraftServer server,Kingdom k,String dimension,int x,int z) {
        Set<String> used=new HashSet<>();
        for(Kingdom other:state(server).kingdoms.values())for(Territory t:other.territories)used.add(t.name.toLowerCase(Locale.ROOT));
        String biome=""; int elevation=64;
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        ServerLevel level=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level!=null && level.hasChunk(x>>4,z>>4)) {
            BlockPos pos=new BlockPos(x,level.getSeaLevel(),z);
            biome=level.getBiome(pos).unwrapKey().map(key->key.location().getPath()).orElse("");
            elevation=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        }
        String[] geographic=PLAINS;
        if(biome.contains("swamp")||biome.contains("mangrove")||biome.contains("marsh"))geographic=WET;
        else if(biome.contains("snow")||biome.contains("frozen")||biome.contains("ice")||biome.contains("grove")||biome.contains("taiga"))geographic=COLD;
        else if(biome.contains("desert")||biome.contains("badlands")||biome.contains("savanna"))geographic=DRY;
        else if(biome.contains("forest")||biome.contains("jungle")||biome.contains("wood")||biome.contains("cherry"))geographic=WOOD;
        else if(biome.contains("peak")||biome.contains("mountain")||biome.contains("slope")||biome.contains("hill")||elevation>=120)geographic=HEIGHT;
        long seed=((long)x*341873128712L)^((long)z*132897987541L)^k.kingdomId.hashCode();
        Random random=new Random(seed);
        for(int i=0;i<2048;i++) {
            String[] prefixes=random.nextInt(4)==0?FUNCTION:geographic;
            String prefix=prefixes[random.nextInt(prefixes.length)];
            String ending=ENDINGS[random.nextInt(ENDINGS.length)];
            String type=TYPES[random.nextInt(TYPES.length)];
            String candidate=prefix+ending+" "+type;
            if(!used.contains(candidate.toLowerCase(Locale.ROOT)))return candidate;
        }
        return "Frontier"+Math.abs(seed%1000000)+" Hold";
    }
    private static NpcPatrol createPatrol(Kingdom k,int home){return createPatrol(k,home,composition(k));}
    /** Deployment slots and kingdom capacity both derive from the current hold size. */
    private static NpcPatrol createPatrol(Kingdom k,int home,String type){
        Territory t=k.territories.get(home);
        int establishment=RegimentTypes.plannedCount(type);
        if(t.active>=localDeploymentCap(t)||t.reserve<establishment||k.patrols.size()>=companyCap(k))return null;
        t.reserve-=establishment;t.active++;
        NpcPatrol p=new NpcPatrol(k.name+" "+ordinal(++k.patrolSerial),t,home,type);
        generateRoster(k,p);p.strength=p.roster.size();
        p.formation=RegimentTypes.recommendedFormation(p.composition);
        k.patrols.add(p);chooseTarget(k,p);return p;
    }
    private static void chooseTarget(Kingdom k,NpcPatrol p){if(p.home<0||p.home>=k.territories.size())return;Territory home=k.territories.get(p.home);int phase=Math.floorMod(p.id.hashCode()+p.targetX+p.targetZ,4);int[] dx={96,0,-96,0},dz={0,96,0,-96};p.targetX=home.x+dx[phase];p.targetZ=home.z+dz[phase];}
    /** Move 1.5 chunks per ten seconds at baseline; no world lookups or chunk tickets. */
    // Temporary strategic warfare: one defender pool per holding, never one per attacker.
    private static final int SOLDIER_COST=5;
    private static final Map<String,Long> COMBAT_ROUNDS=new HashMap<>();
    private static final Map<String,Long> ORDERS_RECHECK=new HashMap<>();
    private static void foundBy(Territory holding,Kingdom founder){
        holding.founderId=founder.kingdomId.toString();
        holding.founderName=founder.name;holding.founderInferred=false;
    }
    private static boolean ancestral(Kingdom kingdom,Territory holding){
        return !holding.founderId.isBlank()&&holding.founderId.equals(kingdom.kingdomId.toString());
    }
    private static int ancestralHoldingsIn(Kingdom founder,Kingdom occupier){
        int count=0;
        if(founder==occupier)return 0;
        for(Territory holding:occupier.territories)if(ancestral(founder,holding))count++;
        return count;
    }
    /** Legacy saves never stored a founding kingdom. Recover a chain of captured
     * holdings from actual saved conquest records when available. A missing link
     * is a best-effort estimate, clearly labeled in the intelligence panel. */
    private static Kingdom legacyPreviousOwner(State s,Kingdom current,Territory holding){
        String prefix="CONQUEST Captured "+holding.name+" from ";
        for(String line:current.militaryHistory){
            int index=line.indexOf(prefix);
            if(index<0)continue;
            String remainder=line.substring(index+prefix.length());
            int end=remainder.indexOf(';');
            if(end>=0)remainder=remainder.substring(0,end);
            Kingdom previous=s.kingdoms.get(remainder.trim().toLowerCase(Locale.ROOT));
            if(previous!=null&&previous!=current)return previous;
        }
        for(String line:current.decisionHistory){
            int index=line.indexOf(prefix);
            if(index<0)continue;
            String remainder=line.substring(index+prefix.length());
            int end=remainder.indexOf(';');
            if(end>=0)remainder=remainder.substring(0,end);
            Kingdom previous=s.kingdoms.get(remainder.trim().toLowerCase(Locale.ROOT));
            if(previous!=null&&previous!=current)return previous;
        }
        String lostPrefix="MILITARY Lost "+holding.name+" to "+current.name;
        for(Kingdom candidate:s.kingdoms.values())if(candidate!=current){
            for(String line:candidate.militaryHistory)if(line.contains(lostPrefix))return candidate;
            for(String line:candidate.decisionHistory)if(line.contains(lostPrefix))return candidate;
        }
        return null;
    }
    private static boolean migrateLegacyFounders(State s){
        boolean changed=false;
        for(Kingdom owner:s.kingdoms.values())for(Territory holding:owner.territories){
            if(!holding.founderId.isBlank())continue;
            Kingdom origin=owner;
            Set<UUID> visited=new HashSet<>();
            while(visited.add(origin.kingdomId)){
                Kingdom predecessor=legacyPreviousOwner(s,origin,holding);
                if(predecessor==null||visited.contains(predecessor.kingdomId))break;
                origin=predecessor;
            }
            foundBy(holding,origin);
            holding.founderInferred=true; // Legacy provenance is never represented as certain.
            changed=true;
        }
        return changed;
    }
    private static String holdingKey(Territory t){return t.dimension+":"+t.x+":"+t.z;}
    // Every company-vs-hold fight is an ordinary independent engagement.
    // The shared map grouping/report system merges nearby engagements by position.
    private static String holdEngagementKey(Territory t,NpcPatrol p){
        return "hold:"+holdingKey(t)+":"+p.id;
    }
    /** One-hop feudal graph; names are display-only and may change. */
    private static Kingdom liege(State s,Kingdom subject){
        if(subject==null||subject.overlordId.isBlank())return null;
        for(Kingdom candidate:s.kingdoms.values())
            if(candidate.kingdomId.toString().equals(subject.overlordId))return candidate;
        return null;
    }
    /** Effective alliance within a single one-hop feudal realm. This does not
     * alter opinion, create a paid treaty, or outlive a lawful independence.
     * Direct subject/liege pairs and fellow subjects share the same protection. */
    private static boolean feudalAligned(Kingdom a,Kingdom b){
        if(a==null||b==null||a==b)return false;
        return a.overlordId.equals(b.kingdomId.toString())
            ||b.overlordId.equals(a.kingdomId.toString())
            ||(!a.overlordId.isBlank()&&a.overlordId.equals(b.overlordId));
    }
    static boolean feudalLinked(MinecraftServer server,String first,String second){
        if(first==null||second==null)return false;
        State s=state(server);
        String a=first.startsWith("npc:")?first.substring(4):first;
        String b=second.startsWith("npc:")?second.substring(4):second;
        return feudalAligned(s.kingdoms.get(a.toLowerCase(Locale.ROOT)),
            s.kingdoms.get(b.toLowerCase(Locale.ROOT)));
    }
    private static boolean finalCapitalCandidate(Kingdom attacker,Kingdom defender,
                                                  Territory holding){
        return attacker!=null&&defender!=null
            &&defender.territories.size()==1
            &&defender.territories.get(0)==holding
            &&VassalagePolicy.mayImpose(attacker==defender,
                !attacker.overlordId.isBlank(),!defender.overlordId.isBlank(),true);
    }
    private static int firstTargetIndex(Kingdom attacker,Kingdom defender){
        return !defender.territories.isEmpty()
            &&finalCapitalCandidate(attacker,defender,defender.territories.get(0))?0:1;
    }
    private static boolean siegeTarget(Kingdom attacker,Kingdom defender,Territory holding){
        int index=defender.territories.indexOf(holding);
        return index>0||(index==0&&finalCapitalCandidate(attacker,defender,holding));
    }
    private static boolean enemies(MinecraftServer server,Kingdom a,Kingdom b){
        if(a==null||b==null||a==b)return false;
        if(feudalAligned(a,b))return false;
        return DiplomacyManager.isAtWar(server,
            "npc:"+a.name.toLowerCase(Locale.ROOT),"npc:"+b.name.toLowerCase(Locale.ROOT));
    }
    private static long distSq(int ax,int az,int bx,int bz){
        long x=(long)ax-bx,z=(long)az-bz;return x*x+z*z;
    }
    private static boolean sameWorld(NpcPatrol p,Territory t){return p.dimension.equals(t.dimension);}
    // Review-scoped spatial lookup. Rebuilt at review boundaries so company movement
    // never leaves stale coordinates; source-order sorting preserves nearest ties.
    private static final int MILITARY_CELL=256;
    private static MilitaryIndex militaryIndex;
    private static final class MilitaryIndex {
        final Map<Kingdom,Map<String,Map<Long,List<NpcPatrol>>>> cells=new IdentityHashMap<>();
        final Map<NpcPatrol,Integer> order=new IdentityHashMap<>();
        final Map<Kingdom,Integer> counts=new IdentityHashMap<>();
        MilitaryIndex(State state){
            for(Kingdom k:state.kingdoms.values()){
                counts.put(k,k.patrols.size());
                Map<String,Map<Long,List<NpcPatrol>>> worlds=new HashMap<>();cells.put(k,worlds);
                for(int i=0;i<k.patrols.size();i++){
                    NpcPatrol p=k.patrols.get(i);order.put(p,i);
                    worlds.computeIfAbsent(p.dimension,d->new HashMap<>())
                        .computeIfAbsent(cellKey(Math.floorDiv(p.x,MILITARY_CELL),Math.floorDiv(p.z,MILITARY_CELL)),d->new ArrayList<>()).add(p);
                }
            }
        }
        List<NpcPatrol> near(Kingdom k,String dimension,int x,int z,int radius){
            Map<String,Map<Long,List<NpcPatrol>>> worlds=cells.get(k);
            if(worlds==null)return List.of();
            Map<Long,List<NpcPatrol>> buckets=worlds.get(dimension);
            if(buckets==null)return List.of();
            List<NpcPatrol> found=new ArrayList<>();
            for(int cx=Math.floorDiv(x-radius,MILITARY_CELL);cx<=Math.floorDiv(x+radius,MILITARY_CELL);cx++)
                for(int cz=Math.floorDiv(z-radius,MILITARY_CELL);cz<=Math.floorDiv(z+radius,MILITARY_CELL);cz++){
                    List<NpcPatrol> bucket=buckets.get(cellKey(cx,cz));
                    if(bucket!=null)found.addAll(bucket);
                }
            found.sort(Comparator.comparingInt(p->order.getOrDefault(p,Integer.MAX_VALUE)));
            return found;
        }
    }
    private static long cellKey(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static Iterable<NpcPatrol> nearbyPatrols(Kingdom k,String dimension,int x,int z,int radius){
        return militaryIndex==null||!Objects.equals(militaryIndex.counts.get(k),k.patrols.size())
            ?k.patrols:militaryIndex.near(k,dimension,x,z,radius);
    }
    private static boolean engaged(MinecraftServer server,State s,NpcPatrol patrol){
        // An organized NPC holds the field until its whole-side withdrawal
        // directive is issued; the 60-second planner may not march through it.
        if(PatrolManager.inBattlefield(server,patrol))return true;
        if(PatrolManager.npcEngaged(server,patrol))return true;
        long now=simulationNow(server);
        for(Kingdom other:s.kingdoms.values())if(enemies(server,owner(s,patrol),other)){
            for(NpcPatrol enemy:nearbyPatrols(other,patrol.dimension,patrol.x,patrol.z,128))if(enemy!=patrol&&enemy.strength>0
                && patrol.dimension.equals(enemy.dimension)
                && distSq(patrol.x,patrol.z,enemy.x,enemy.z)<=128L*128L){
                String key="patrol:"+(patrol.id.compareTo(enemy.id)<0?
                    patrol.id+":"+enemy.id:enemy.id+":"+patrol.id);
                if(COMBAT_ROUNDS.containsKey(key)&&now-COMBAT_ROUNDS.get(key)<=1200)return true;
            }
            for(Territory t:other.territories)if(sameWorld(patrol,t)
                && distSq(patrol.x,patrol.z,t.x,t.z)<=128L*128L){
                String key=holdEngagementKey(t,patrol);
                if(COMBAT_ROUNDS.containsKey(key)&&now-COMBAT_ROUNDS.get(key)<=1200)return true;
            }
        }
        return false;
    }
    private static Kingdom owner(State s,NpcPatrol p){
        for(Kingdom k:s.kingdoms.values())if(k.patrols.contains(p))return k;
        return null;
    }
    // Virtual-only military intelligence. A 60-second pass over at most eight kingdoms,
    // their holdings and companies; never scans entities, chunks, or terrain.
    private static final long ALARM_RADIUS_SQ=640L*640L;
    private static final long REINFORCEMENT_RADIUS_SQ=1600L*1600L;
    private static final long LOCAL_DANGER_SQ=640L*640L;
    private static final long APPROACH_RADIUS_SQ=1200L*1200L;

    /** Identity-independent baseline. Primary and secondary types change real
     * economic/combat mechanics; personality adjusts strategic decision weights.
     * Visual culture never affects the numbers. */
    private record StrategicDoctrine(double attackMargin,double withdrawalOdds,
        long postureCommitTicks,long campaignCommitTicks,long maneuverTicks,
        double opportunityAdvantage,double upkeepComfortFraction,int disbandRefundPercent){}
    private static final StrategicDoctrine NEUTRAL_DOCTRINE=new StrategicDoctrine(
        1.15,1.6,6000L,12000L,4800L,1.65,0.72,45);
    private static int mod(Kingdom k,String key){return KingdomIdentity.modifier(k.primaryType,k.secondaryType,key);}
    private static int pref(Kingdom k,String key){
        return KingdomPersonality163.amplify(k.personality,key,
            KingdomIdentity.personality(k.personality,key));
    }
    private static int percent(int base,int value){return KingdomIdentity.applyPercent(base,value);}
    private static int cost(int base,Kingdom k,String key){return KingdomIdentity.applyPercentCeil(base,mod(k,key));}
    // A destroyed company is weighted by its share of the field army; a captured
    // holding is weighted by its share of the kingdom's territory. These budgets
    // preserve the previous +5 at five companies and +15 at three holdings.
    private static final double COMPANY_LOSS_WEARINESS_BUDGET=25.0;
    private static final double HOLDING_LOSS_WEARINESS_BUDGET=45.0;
    private static double companyLossWeariness(int companiesBeforeLoss){
        return COMPANY_LOSS_WEARINESS_BUDGET/Math.max(1,companiesBeforeLoss);
    }
    private static double holdingLossWeariness(int holdingsBeforeLoss){
        return HOLDING_LOSS_WEARINESS_BUDGET/Math.max(1,holdingsBeforeLoss);
    }
    private static double scaledLoss(Kingdom k,double base){
        return base*Math.max(0,100.0+mod(k,"fatigue"))/100.0*(edict(k,NpcEdicts.Policy.MARTIAL_LAW)?.75:1);
    }
    private static String nextWearinessLoss(Kingdom k,double base){
        double expected=scaledLoss(k,base);
        int applied=Math.min(100-k.warWeariness,(int)Math.floor(expected+k.fatigueRemainder+1e-9));
        return "+"+String.format(Locale.ROOT,"%.2f",expected)+
            " expected ("+signed(applied)+" immediate; fractions carry)";
    }
    private static String duration(long ticks){
        long minutes=Math.max(0,(ticks+1199)/1200);
        long hours=minutes/60;
        return hours>0?hours+"h "+(minutes%60)+"m":minutes+"m";
    }
    private static int activeCompanyCount(Kingdom k){
        int count=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0)count++;
        return count;
    }
    /** Retain fractional fatigue across losses, including identity modifiers. */
    private static int fatigue(Kingdom k,double amount){
        double scaled=scaledLoss(k,amount)+k.fatigueRemainder;
        int applied=(int)Math.floor(scaled+1e-9);
        k.fatigueRemainder=Math.max(0,scaled-applied);
        return applied;
    }
    /** Run independently of investment solvency so a bankrupt peaceful kingdom
     * still recovers from actual wartime losses at the normal accounting rate. */
    private static void recoverPeacetimeWeariness(MinecraftServer server,State s,Kingdom k){
        if(k.warWeariness<=0||DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name))return;
        for(Kingdom rival:s.kingdoms.values())if(rival!=k&&enemies(server,k,rival))return;
        int previous=k.warWeariness;
        k.warWeariness=Math.max(0,previous-5);
        if(k.warWeariness==0)k.fatigueRemainder=0;
        k.lastWearinessChange=k.warWeariness-previous;
        k.lastWearinessEvent="Peacetime recovery (5 per economic cycle)";
        KingdomSimulationDebugger.decision(server,"WEARINESS_RECOVERY",k,
            "previous",previous,"current",k.warWeariness,
            "recovered",previous-k.warWeariness,"reason","PEACE_RECOVERY");
        s.setDirty();
    }

    private static int companyRoll(Kingdom k,boolean attacking){return mod(k,"company")+mod(k,attacking?"attack":"defense");}
    static int npcCompanyBonus(Kingdom k,NpcPatrol p){return p.veterans.commandLevel()+companyRoll(k,"OFFENSIVE".equals(p.order)||"OPPORTUNITY".equals(p.order));}
    static int npcGarrisonBonus(Kingdom k){return mod(k,"garrison");}
    private static StrategicDoctrine doctrine(Kingdom kingdom){
        int risk=pref(kingdom,"risk"),retreat=pref(kingdom,"retreat"),opp=pref(kingdom,"opportunity"),commit=pref(kingdom,"commit");
        return new StrategicDoctrine(
            NEUTRAL_DOCTRINE.attackMargin*(100.0+risk)/100.0,
            NEUTRAL_DOCTRINE.withdrawalOdds*(100.0+retreat)/100.0,
            NEUTRAL_DOCTRINE.postureCommitTicks,
            Math.max(1200L,NEUTRAL_DOCTRINE.campaignCommitTicks*(100L+commit)/100L),
            NEUTRAL_DOCTRINE.maneuverTicks,
            NEUTRAL_DOCTRINE.opportunityAdvantage*(100.0+opp)/100.0,
            NEUTRAL_DOCTRINE.upkeepComfortFraction,
            NEUTRAL_DOCTRINE.disbandRefundPercent);
    }

    private static int hostileStrengthNear(MinecraftServer server,State s,Kingdom defender,
                                           String dim,int x,int z,long radiusSq){
        int strength=0;
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,defender,foe))
            for(NpcPatrol p:foe.patrols)if(p.strength>0&&dim.equals(p.dimension)
                &&distSq(p.x,p.z,x,z)<=radiusSq)strength+=p.strength;
        return strength;
    }
    /** A holding cannot purchase or deploy NEW troops while hostile companies
     * are in its local 12-chunk security area. This includes virtual NPC and
     * player companies, even when no chunk or physical soldier is loaded.
     * Existing garrisons and companies remain active and can defend normally. */
    private static final long RECRUITMENT_BLOCKADE_RADIUS_SQ=192L*192L;
    private static int recruitmentBlockadeStrength(MinecraftServer server,State s,
                                                   Kingdom defender,Territory t){
        return hostileStrengthNear(server,s,defender,t.dimension,t.x,t.z,
                RECRUITMENT_BLOCKADE_RADIUS_SQ)
            +PatrolManager.hostilePlayerStrengthNear(server,ClaimEvents.npcOwnerId(defender.name),
                t.dimension,t.x,t.z,RECRUITMENT_BLOCKADE_RADIUS_SQ);
    }
    /** Include NPC armies, including virtual ones, when a player holding tests its
     * administrative blockade. No chunks are loaded and no AI orders are changed. */
    static int hostileNpcStrengthNear(MinecraftServer server,UUID owner,String dim,int x,int z,long radiusSq){
        int total=0;
        for(Kingdom kingdom:state(server).kingdoms.values()){
            if(!DiplomacyManager.hostileOwners(server,owner,ClaimEvents.npcOwnerId(kingdom.name)))continue;
            for(NpcPatrol p:kingdom.patrols)if(p.strength>0&&dim.equals(p.dimension)
                &&distSq(x,z,p.x,p.z)<=radiusSq)total+=p.strength;
        }
        return total;
    }
    private static boolean canRecruitAt(MinecraftServer server,State s,Kingdom k,Territory t){
        return t.claimed&&recruitmentBlockadeStrength(server,s,k,t)==0;
    }
    private static int incomingStrength(MinecraftServer server,State s,Kingdom defender,Territory t){
        int strength=hostileStrengthNear(server,s,defender,t.dimension,t.x,t.z,ALARM_RADIUS_SQ);
        // Include companies marching toward this holding but still outside battle range.
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,defender,foe))
            for(NpcPatrol p:foe.patrols)if(p.strength>0&&t.dimension.equals(p.dimension)
                &&distSq(p.x,p.z,t.x,t.z)>ALARM_RADIUS_SQ
                &&distSq(p.x,p.z,t.x,t.z)<=APPROACH_RADIUS_SQ
                &&("OFFENSIVE".equals(p.order)||"OPPORTUNITY".equals(p.order))
                &&distSq(p.targetX,p.targetZ,t.x,t.z)<=128L*128L)
                    strength+=p.strength;
        return strength;
    }
    /** Nearby enemy positions are known, but proximity alone is not an imminent siege.
     * Count forces close enough to fight now or explicitly marching on this holding. */
    private static int committedEnemyStrength(MinecraftServer server,State s,Kingdom defender,Territory t){
        int committed=0;
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,defender,foe))
            for(NpcPatrol p:nearbyPatrols(foe,t.dimension,t.x,t.z,960))if(p.strength>0&&t.dimension.equals(p.dimension)){
                long distance=distSq(p.x,p.z,t.x,t.z);
                boolean attacking="OFFENSIVE".equals(p.order)
                    &&distSq(p.targetX,p.targetZ,t.x,t.z)<=128L*128L;
                if(distance<=192L*192L||(attacking&&distance<=960L*960L))
                    committed+=p.strength;
            }
        return committed;
    }
    private static double arrivalMinutes(int x,int z,int tx,int tz){
        return Math.sqrt(distSq(x,z,tx,tz))/144.0;
    }
    private static int mobileStrength(Kingdom k){
        int total=0;for(NpcPatrol p:k.patrols)if(p.strength>0)total+=p.strength;
        return total;
    }
    /** A fort's garrison never marches. Enemy threat comes from companies only;
     * defenders include the local garrison plus friendly companies that can fight now. */
    private record HoldingThreat(int attackers,int defenders,int immediate,int inbound,
                                 boolean atRisk,boolean imminent){}
    private static HoldingThreat holdingThreat(MinecraftServer server,State s,Kingdom k,Territory t){
        int close=0,committed=0,approaching=0;
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,k,foe))
            for(NpcPatrol p:nearbyPatrols(foe,t.dimension,t.x,t.z,960))if(p.strength>0&&t.dimension.equals(p.dimension)){
                long d=distSq(p.x,p.z,t.x,t.z);
                boolean targeting=("OFFENSIVE".equals(p.order)||"OPPORTUNITY".equals(p.order))
                    &&distSq(p.targetX,p.targetZ,t.x,t.z)<=128L*128L;
                if(d<=192L*192L)close+=p.strength;
                else if(targeting&&d<=960L*960L)approaching+=p.strength;
                if(targeting&&d<=192L*192L)committed+=p.strength;
            }
        int defenders=friendlyStrengthNear(k,t,192L*192L);
        int attackers=close+approaching;
        // Passing companies create pressure, but not a crisis unless they can
        // overcome the holding or have explicitly committed to attack it.
        boolean atRisk=attackers>defenders+3;
        boolean imminent=atRisk&&(close>0||committed>0);
        return new HoldingThreat(attackers,defenders,close,approaching,atRisk,imminent);
    }
    private static boolean warActive(MinecraftServer server,State s,Kingdom k){
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))return true;
        return false;
    }
    private static int activeCompanies(Kingdom k){
        int count=0;for(NpcPatrol p:k.patrols)if(p.strength>0&&!p.reliefSortie)count++;
        return count;
    }
    private static int hostileMobileStrength(MinecraftServer server,State s,Kingdom k){
        int total=0;for(Kingdom other:s.kingdoms.values())if(enemies(server,k,other))
            total+=mobileStrength(other);
        return total;
    }
    /** Separate from loss-based war weariness. A kingdom can be financially
     * cornered without suffering a fabricated fatigue penalty. All monetary
     * inputs are the same income, trade and foreign commitments used by the
     * existing economy. One inexpensive calculation per strategic decision. */
    private record WarSustainability(int income,int expenses,int net,int treasury,
                                     int ownSoldiers,int hostileSoldiers,int runwayCycles,
                                     boolean strained,boolean critical){}
    private static WarSustainability warSustainability(MinecraftServer server,State s,Kingdom k){
        int income=holdingIncome(k)+activeTradeIncome(s,k);
        int expenses=netEconomicUpkeep(k)+foreignUpkeep(s,k)+edictUpkeep(k);
        int net=income-expenses,treasury=k.treasury;
        int runway=net>=0?999:(treasury/Math.max(1,-net));
        int own=mobileStrength(k),hostile=hostileMobileStrength(server,s,k);
        boolean strained=net<0&&runway<=4||treasury<Math.max(120,expenses)&&own*2<hostile;
        boolean critical=(net<0&&runway<=2||treasury<100)&&own*3<hostile*2;
        return new WarSustainability(income,expenses,net,treasury,own,hostile,runway,
            strained,critical);
    }
    /** Real upkeep economics control the affordable scale of the plan. This
     * never magically removes soldiers or lowers the real company cap. */
    private static int affordableWarCompanyTarget(MinecraftServer server,State s,Kingdom k,int requested){
        WarSustainability health=warSustainability(server,s,k);
        int actual=activeCompanies(k);
        if(!health.strained()||health.net()>=0)return requested;
        int marginal=Math.max(5,militaryUpkeep(k)/Math.max(1,actual));
        int cuts=(int)Math.ceil(-health.net()/(double)marginal);
        // Retain a minimum field force, and do not demobilize a winning army
        // just because it has decided to make a short-term investment.
        int minimum=Math.max(1,(Math.min(health.hostileSoldiers(),
            Math.max(10,health.ownSoldiers()))+19)/20);
        return Math.max(minimum,Math.min(requested,Math.max(1,actual-cuts)));
    }
    /** Economic target is not capacity. Idle peacetime armies should be small;
     * wartime armies scale to enemy MOBILE strength and actual campaign needs. */
    private static int desiredCompanies(MinecraftServer server,State s,Kingdom k,boolean war){
        int cap=companyCap(k),holdings=k.territories.size();
        if(cap<=0)return 0;
        int peaceful=Math.max(1,(holdings+1)/2);
        if(!war){
            // An emerging opportunity merits a modest ready reserve, not a full army.
            int peacetimeTarget=peaceful+(!k.opportunityTarget.isBlank()?1:0);
            if("MILITARY_PREPARATION".equals(k.strategicFocus))peacetimeTarget=Math.max(peacetimeTarget,peaceful+3);
            if("FRONTIER_SECURITY".equals(k.strategicFocus))peacetimeTarget=Math.max(peacetimeTarget,peaceful+2);
            return StrategicCoherenceMath.stableFieldTarget(
                Math.min(cap,Math.max(1,percent(peacetimeTarget,pref(k,"army")))),
                k,simulationNow(server),false,k.treasury,cap);
        }
        int hostile=hostileMobileStrength(server,s,k);
        int own=mobileStrength(k);
        // An official war is NOT by itself an order to match the entire enemy
        // army. Only genuine threatened holdings, committed campaigns, and
        // currently viable planned offensives create recruitment demand.
        int defensiveShortfall=0;
        for(Territory home:k.territories)if(home.claimed){
            HoldingThreat threat=holdingThreat(server,s,k,home);
            defensiveShortfall=Math.max(defensiveShortfall,
                Math.max(0,threat.attackers()-threat.defenders()+5));
        }
        int defenseTarget=peaceful+(defensiveShortfall+9)/10;
        int committed=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&!p.objectiveKey.isBlank())
            committed++;
        int operational=wartimeOperationalCompanyDemand(server,s,k);
        int strategicTarget=Math.min(cap,Math.max(defenseTarget,
            Math.max(committed,operational)));
        // A real incoming offensive merits a modest reserve. An empty war
        // declaration does not justify spending the entire growth budget.
        if(defensiveShortfall>0)strategicTarget=Math.min(cap,strategicTarget+1);
        KingdomSimulationDebugger.decision(server,"PURPOSE_DRIVEN_ARMY_TARGET",k,
            "enemyMobileStrength",hostile,"ownMobileStrength",own,
            "peacefulTarget",peaceful,"defensiveShortfallSoldiers",defensiveShortfall,
            "committedCompanies",committed,"operationalDemand",operational,
            "desiredCompanies",strategicTarget);
        return StrategicCoherenceMath.stableFieldTarget(
            affordableWarCompanyTarget(server,s,k,strategicTarget),
            k,simulationNow(server),true,k.treasury,cap);
    }

    /** Recruitment reflects a portfolio of viable objectives, rather than
     * always budgeting exactly one extra offensive. This is a REQUEST, not a
     * recruitment permission: money, future upkeep, safe holding slots, and
     * caps are all enforced by mobilizeToStrategy. */
    private static int wartimeOperationalCompanyDemand(MinecraftServer server,State s,Kingdom k){
        int committed=0,free=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&!p.reliefSortie){
            if(!p.objectiveKey.isBlank())committed+=p.strength;
            else if(availableForObjective(server,s,p))free+=p.strength;
        }
        List<CampaignChoice> options=new ArrayList<>();
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,k,foe))
            for(int i=firstTargetIndex(k,foe);i<foe.territories.size();i++){
                Territory t=foe.territories.get(i);
                if(!t.claimed||!permittedObjective(k,foe,t))continue;
                CampaignChoice c=assessCampaignTarget(server,s,k,foe,t);
                if(c==null||k.campaignObjectives.containsKey(campaignKey(c))||
                    operationalValue(k,c)<22)continue;
                options.add(c);
            }
        options.sort((a,b)->Double.compare(operationalValue(k,b),operationalValue(k,a)));
        WarSustainability financial=warSustainability(server,s,k);
        int cap=companyCap(k),current=activeCompanies(k);
        // A strong, secure home front needs no imaginary 10-soldier reserve;
        // observed threats determine what must be protected first.
        int threatened=0;
        for(Territory home:k.territories)if(home.claimed){
            HoldingThreat risk=holdingThreat(server,s,k,home);
            threatened=Math.max(threatened,Math.max(0,risk.attackers()-home.garrisonSoldiers));
        }
        int essentialShortfall=Math.max(0,threatened-free);
        int usableFree=Math.max(0,free-threatened);
        // Companies have recurring upkeep; demand scales to what can be
        // supported rather than filling 100% of available company slots.
        int marginal=Math.max(6,militaryUpkeep(k)/Math.max(1,current));
        int liquid=Math.max(0,k.treasury-Math.max(180,financial.expenses()*2));
        int affordableExtra=financial.net()<0?
            Math.max(0,(liquid+financial.net()*3)/(70+marginal*3)):
            liquid/Math.max(70,70+marginal*2);
        int budget=Math.min(Math.max(0,cap-current),affordableExtra);
        int plannedExtra=Math.min(budget,(essentialShortfall+9)/10);
        for(CampaignChoice opportunity:options){
            int requirement=campaignRequired(k,opportunity);
            int shortage=Math.max(0,requirement-usableFree);
            if(shortage==0){
                usableFree-=requirement;
                continue;
            }
            int companies=(shortage+NPC_COMPANY_SOLDIERS-1)/NPC_COMPANY_SOLDIERS;
            if(companies>budget-plannedExtra)continue;
            plannedExtra+=companies;
            usableFree+=companies*NPC_COMPANY_SOLDIERS-requirement;
        }
        int target=current+plannedExtra;
        KingdomSimulationDebugger.decision(server,"WAR_OPERATIONAL_RECRUITMENT_PLAN",k,
            "currentCompanies",current,"committedSoldiers",committed,
            "freeSoldiers",free,"threatenedDefenseNeed",threatened,
            "viableUncommittedTargets",options.size(),"plannedExtraCompanies",plannedExtra,
            "affordableExtraCompanies",budget,"wantedCompanies",target,
            "financialRunway",financial.runwayCycles(),"incomeAfterCosts",financial.net());
        return Math.min(cap,target);
    }

    private static Territory safeRetreatHolding(MinecraftServer server,State s,Kingdom k,NpcPatrol p){
        Territory best=null;double score=Double.POSITIVE_INFINITY;
        for(Territory t:k.territories)if(t.claimed&&t.dimension.equals(p.dimension)){
            int threat=committedEnemyStrength(server,s,k,t);
            int defense=friendlyStrengthNear(k,t,192L*192L);
            double value=arrivalMinutes(p.x,p.z,t.x,t.z)+Math.max(0,threat-defense)*5.0
                +(threat>0?20:0);
            if(value<score){score=value;best=t;}
        }
        return best;
    }
    /** Preventive campaign withdrawals remain separate from the NEW
     * Battlefield-level morale and whole-force retreat directive. */
    private static void tacticalWithdrawals(MinecraftServer server,State s,Kingdom k){
        long now=simulationNow(server);
        for(NpcPatrol p:k.patrols){
            if(p.strength<=0||p.deployed||p.reliefSortie||engaged(server,s,p)
                ||"ASSIST".equals(p.order)||"RELIEF".equals(p.order))continue;
            // A battlefield retreat owns movement until its reorganization is
            // actually completed. The shorter tactical timer must not release it.
            if(!NpcKingdomStability.canResumeTerritory(p.disorganizedStacks,p.battlefieldRetreating))continue;
            if("WITHDRAW".equals(p.order)){
                if(now>=p.retreatUntil&&hostileStrengthNear(server,s,k,p.dimension,
                    p.x,p.z,400L*400L)<p.strength/2){
                    resumeTerritory(s,k,p);
                    record(k,"MILITARY WITHDRAWAL COMPLETE: "+p.id+" regrouped; patrol resumed");
                }
                continue;
            }
            if(now<p.retreatUntil||"HOLD".equals(p.order))continue;
            // Never abandon an actively defended friendly holding just to save
            // this company: hold defense outranks discretionary withdrawal.
            boolean guardingCrisis=false;
            for(Territory home:k.territories)if(home.claimed
                &&home.dimension.equals(p.dimension)
                &&distSq(p.x,p.z,home.x,home.z)<=192L*192L
                &&committedEnemyStrength(server,s,k,home)>0){
                guardingCrisis=true;break;
            }
            if(guardingCrisis)continue;
            int enemy=hostileStrengthNear(server,s,k,p.dimension,p.x,p.z,320L*320L);
            if(enemy<=p.strength*2)continue;
            int allies=p.strength;
            for(NpcPatrol friend:k.patrols)if(friend!=p&&friend.strength>0
                &&friend.dimension.equals(p.dimension)
                &&distSq(friend.x,friend.z,p.x,p.z)<=192L*192L)allies+=friend.strength;
            if(enemy<=allies*doctrine(k).withdrawalOdds)continue;
            Territory safety=safeRetreatHolding(server,s,k,p);
            if(safety==null||distSq(safety.x,safety.z,p.x,p.z)<64L*64L)continue;
            p.retreatUntil=now+6000L;
            setMilitaryOrder(s,p,"WITHDRAW",safety.x,safety.z);
            record(k,"MILITARY WITHDRAW: "+p.id+" avoiding "+enemy+
                " enemy with "+allies+" local allies; regroup at "+safety.name);
        }
    }
    /** Called once per strategic combat round when this kingdom's ENTIRE
     * Battlefield contribution has suffered significant losses and is outmatched.
     * Uses the ordinary saved movement order. No troops teleport or freeze. */
    static void withdrawBattlefieldForce(MinecraftServer server,Kingdom kingdom,
            List<NpcPatrol> forces,int battlefieldX,int battlefieldZ){
        State state=state(server);long now=simulationNow(server);
        for(NpcPatrol p:forces){
            if(p.strength<=0||p.battlefieldRetreating)continue;
            Territory safety=safeRetreatHolding(server,state,kingdom,p);
            int destX,destZ;
            if(safety!=null&&p.dimension.equals(safety.dimension)){
                destX=safety.x;destZ=safety.z;
                // The holding may be inside the current battlefield: withdraw
                // beyond the moving 12-chunk exit boundary first.
                if(distSq(destX,destZ,battlefieldX,battlefieldZ)<256L*256L){
                    double dx=destX-battlefieldX,dz=destZ-battlefieldZ;
                    double d=Math.max(1,Math.hypot(dx,dz));
                    destX=battlefieldX+(int)Math.round(dx/d*288);
                    destZ=battlefieldZ+(int)Math.round(dz/d*288);
                }
            }else{
                double dx=p.x-battlefieldX,dz=p.z-battlefieldZ;
                double d=Math.max(1,Math.hypot(dx,dz));
                destX=battlefieldX+(int)Math.round(dx/d*288);
                destZ=battlefieldZ+(int)Math.round(dz/d*288);
            }
            p.battlefieldRetreating=true;p.retreatUntil=now+6000L;
            setMilitaryOrder(state,p,"WITHDRAW",destX,destZ);
            record(kingdom,"BATTLEFIELD WITHDRAWAL: "+p.id+
                " withdrawing from losing engagement; destination "+destX+", "+destZ);
        }
        state.setDirty();
    }

    /** Disorganized regiments rally to the existing main army when possible,
     * otherwise use the kingdom's normal safe-retreat holding selection.
     * Orders remain latched until recovery; the grand strategy is not rewritten. */
    private static void assignReorganization(MinecraftServer server,State s,Kingdom k,NpcPatrol p){
        if(p.disorganizedStacks<=0||p.battlefieldRetreating||p.strength<=0)return;
        if(!"WITHDRAW".equals(p.order)&&!"REORGANIZE".equals(p.order)){
            NpcPatrol rally=null;double bestScore=0;
            for(NpcPatrol candidate:k.patrols){
                if(candidate==p||candidate.strength<=0||candidate.disorganizedStacks>0
                    ||!candidate.dimension.equals(p.dimension)||"WITHDRAW".equals(candidate.order)
                    ||PatrolManager.inBattlefield(server,candidate))continue;
                double d=Math.hypot(candidate.x-p.x,candidate.z-p.z);
                if(d>640)continue;
                double support=0;
                for(NpcPatrol friend:k.patrols)
                    if(friend.strength>0&&friend.disorganizedStacks==0
                        &&friend.dimension.equals(candidate.dimension)
                        &&distSq(friend.x,friend.z,candidate.x,candidate.z)<=64L*64L)
                        support+=friend.strength*(1+.05*Math.min(10,friend.veterans.level));
                double score=support/(1+d/160.0);
                if(score>=20&&score>bestScore){bestScore=score;rally=candidate;}
            }
            if(rally!=null){setMilitaryOrder(s,p,"REORGANIZE",rally.x,rally.z);return;}
            Territory safe=safeRetreatHolding(server,s,k,p);
            if(safe!=null)setMilitaryOrder(s,p,"WITHDRAW",safe.x,safe.z);
        }
        // A moving muster can drift; update the target sparingly instead of
        // constantly flip-flopping between a friendly army and home.
        if("REORGANIZE".equals(p.order)&&distSq(p.x,p.z,p.targetX,p.targetZ)>64L*64L){
            int support=0;
            for(NpcPatrol friend:k.patrols)if(friend!=p&&friend.strength>0
                &&friend.disorganizedStacks==0&&friend.dimension.equals(p.dimension)
                &&distSq(friend.x,friend.z,p.targetX,p.targetZ)<=64L*64L)
                support+=friend.strength;
            if(support==0){Territory safe=safeRetreatHolding(server,s,k,p);
                if(safe!=null)setMilitaryOrder(s,p,"WITHDRAW",safe.x,safe.z);}
        }
    }
    private static void reorganizeRegiments(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:k.patrols){
            // If the enemy was defeated while we were still moving out, the
            // retreat is no longer necessary and must not become a stale order.
            if(p.battlefieldRetreating&&p.disorganizedStacks==0
                &&!PatrolManager.inBattlefield(server,p)){
                p.battlefieldRetreating=false;p.retreatUntil=0;
                resumeTerritory(s,k,p);
            }
            if(p.disorganizedStacks<=0)continue;
            assignReorganization(server,s,k,p);
            long delta=p.recoveryLastTick<=0?0:Math.max(0,Math.min(200,now-p.recoveryLastTick));
            p.recoveryLastTick=now;
            if(p.battlefieldRetreating
                ||distSq(p.x,p.z,p.targetX,p.targetZ)>16L*16L
                ||PatrolManager.inBattlefield(server,p))continue;
            boolean home=false;
            for(Territory t:k.territories)if(t.claimed&&t.dimension.equals(p.dimension)){
                long footprint=Math.max(3,t.sizeChunks)*8L;
                if(Math.abs((long)p.x-t.x)<=footprint
                    &&Math.abs((long)p.z-t.z)<=footprint){home=true;break;}
            }
            double support=0;int recovering=1;
            for(NpcPatrol friend:k.patrols)if(friend!=p&&friend.strength>0
                &&friend.dimension.equals(p.dimension)
                &&distSq(friend.x,friend.z,p.x,p.z)<=64L*64L){
                if(friend.disorganizedStacks==0)support+=friend.strength*(1+.05*Math.min(10,friend.veterans.level));
                else recovering++;
            }
            // Organized allies can support the same rally without handing
            // the kingdom any soldiers or granting unearned battle victories.
            for(Kingdom ally:s.kingdoms.values())if(ally!=k &&
                DiplomacyManager.alliedOwners(server,ClaimEvents.npcOwnerId(k.name),ClaimEvents.npcOwnerId(ally.name)))
                for(NpcPatrol friend:ally.patrols)if(friend.strength>0&&friend.disorganizedStacks==0
                    &&friend.dimension.equals(p.dimension)
                    &&distSq(friend.x,friend.z,p.x,p.z)<=64L*64L)
                    support+=friend.strength*(1+.05*Math.min(10,friend.veterans.level));
            double rate=BattlefieldMath.recoveryRate(home,support/recovering);
            if(delta<=0||rate<=0)continue;
            p.disorganizationWork=Math.max(0,p.disorganizationWork-delta*rate);
            if(p.disorganizationWork<.01){
                p.disorganizationWork=0;p.disorganizedStacks=0;p.battlefieldRetreating=false;
                p.retreatUntil=0;
                resumeTerritory(s,k,p);
                record(k,"MILITARY REORGANIZED: "+p.id+" ready for field and siege duty");
            }
            s.setDirty();
        }
    }
    private static int friendlyStrengthNear(Kingdom k,Territory t,long radiusSq){
        int strength=Math.max(0,t.garrisonSoldiers);
        for(NpcPatrol p:k.patrols)if(p.strength>0&&t.dimension.equals(p.dimension)
            &&distSq(p.x,p.z,t.x,t.z)<=radiusSq)strength+=p.strength;
        return strength;
    }
    private static void setMilitaryOrder(State s,NpcPatrol p,String order,int x,int z){
        if((p.battlefieldRetreating||p.disorganizedStacks>0)
            &&!"WITHDRAW".equals(order)&&!"REORGANIZE".equals(order))return;
        if(!order.equals(p.order)||p.targetX!=x||p.targetZ!=z){
            p.order=order;p.targetX=x;p.targetZ=z;s.setDirty();
        }
    }
    private static void resumeTerritory(State s,Kingdom k,NpcPatrol p){
        if(!NpcKingdomStability.canResumeTerritory(p.disorganizedStacks,p.battlefieldRetreating))return;
        if(!"TERRITORY".equals(p.order)){
            p.order="TERRITORY";chooseTarget(k,p);s.setDirty();
        }
    }
    /** Peacetime competition uses saved economic, military and political data. Visual
     * culture does not occur in this function, so no race is assigned a temperament. */
    private static ForeignPolicyMath.Assessment peacetimeAssessment(MinecraftServer server,State s,Kingdom k){
        int neighbours=0,friendly=0,hostile=0,exposed=0,tradeCandidates=0;
        for(Kingdom rival:s.kingdoms.values())if(rival!=k&&rival.ai&&!rival.territories.isEmpty()){
            int rel=DiplomacyManager.score(server,"npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+rival.name.toLowerCase(Locale.ROOT));
            long distanceSq=geopoliticalPairDistanceSq(s,k,rival);
            boolean near=relativeNeighbor(s,k,rival,distanceSq);
            boolean tradeReach=distanceSq!=Long.MAX_VALUE;
            if(near){neighbours++;if(rel<=-10)exposed++;}
            if(rel>=25)friendly++;
            if(rel<=-20)hostile++;
            if(tradeReach&&rel>=-10&&holdingIncome(rival)>0&&!embargoed(s,k,rival))tradeCandidates++;
        }
        int net=holdingIncome(k)+activeTradeIncome(s,k)-netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k);
        ForeignPolicyMath.Focus current=strategicFocus(k);
        int goal=Math.min(companyCap(k),Math.max(1,desiredPeacetimeCompanies(k)+
            (exposed>0?1:0)));
        return ForeignPolicyMath.assess(new ForeignPolicyMath.Situation(k.treasury,net,
                activeCompanies(k),goal,exposed,neighbours,friendly,hostile,tradeCandidates,
                k.blockedExpansionCycles,k.expansionPressure),k.personality,k.primaryType,
                k.secondaryType,current);
    }
    private static ForeignPolicyMath.Focus strategicFocus(Kingdom k){
        try{return ForeignPolicyMath.Focus.valueOf(k.strategicFocus);}
        catch(IllegalArgumentException ignored){return null;}
    }
    private static String nationalAmbition(ForeignPolicyMath.Focus focus){
        return switch(focus){
            case ECONOMIC_DEVELOPMENT -> "Economic Prosperity";
            case FRONTIER_SECURITY -> "Regional Security";
            case MILITARY_PREPARATION -> "Military Predominance";
            case DIPLOMATIC_OUTREACH -> "Political Influence";
            case FOREIGN_INTRIGUE -> "Covert Influence";
            case TERRITORIAL_EXPANSION -> "Territorial Dominion";
        };
    }
    /** Only genuine economic reviews choose a NATIONAL strategy. The per-minute
     * operational review may pause an invasion to defend a capital without
     * discarding the plan, national goals, or military mobilization. */
    private static void reviewNationalStrategy(MinecraftServer server,State s,Kingdom k,long now){
        if(now<k.nextNationalReview)return;
        k.nextNationalReview=now+GrandStrategyPlanning.REVIEW_TICKS;
        ForeignPolicyMath.Focus incumbent=strategicFocus(k);
        ForeignPolicyMath.Assessment assessed=peacetimeAssessment(server,s,k);
        k.focusCompetition=assessed.scores().toString();
        k.focusScores.clear();
        assessed.scores().forEach((focus,score)->k.focusScores.put(focus.name(),score));
        int income=holdingIncome(k)+activeTradeIncome(s,k);
        int net=income-netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k);
        boolean crisis=net<0&&k.treasury<Math.max(300,-net*3);
        ForeignPolicyMath.Focus challenger=null;
        try{if(!k.nationalChallenger.isBlank())challenger=ForeignPolicyMath.Focus.valueOf(k.nationalChallenger);}
        catch(IllegalArgumentException ignored){}
        long tenure=incumbent==null?0:Math.max(0,now-k.nationalStrategySince);
        GrandStrategyPlanning.Decision decision=GrandStrategyPlanning.choose(incumbent,challenger,
            k.nationalChallengerEvidence,assessed.scores(),tenure,crisis,pref(k,"commit"));
        k.nationalChallenger=decision.challenger()==null?"":decision.challenger().name();
        k.nationalChallengerEvidence=decision.evidence();
        k.nationalStrategyReason=decision.reason();
        if(decision.changed()){
            String prior=incumbent==null?"unselected":nationalAmbition(incumbent);
            k.strategicFocus=decision.selected().name();
            k.longAmbition=nationalAmbition(decision.selected());
            k.nationalStrategySince=now;
            k.nationalObjectiveGeneration++;
            k.nationalObjectives.clear();
            record(k,"STRATEGY NATIONAL TRANSITION: "+prior+" -> "+k.longAmbition+
                "; "+decision.reason()+"; income "+income+", net "+net+
                ", treasury "+k.treasury);
        }
        updateNationalObjectives(server,s,k);
        KingdomSimulationDebugger.decision(server,"NATIONAL_STRATEGY_REVIEW",k,
            "nationalStrategy",k.longAmbition,"focus",k.strategicFocus,
            "changed",decision.changed(),"reason",decision.reason(),
            "incumbentScore",decision.incumbentScore(),"challengerScore",decision.challengerScore(),
            "challenger",k.nationalChallenger,"consecutiveEvidence",k.nationalChallengerEvidence,
            "tenureCycles",Math.max(0,(now-k.nationalStrategySince)/GrandStrategyPlanning.REVIEW_TICKS),
            "financialCrisis",crisis,"objectives",nationalObjectiveDescriptions(k),
            "focusScores",new LinkedHashMap<>(k.focusScores));
        s.setDirty();
    }
    private record NationalObjective(String key,int start,int target,int progress,boolean completed){
        CompoundTag save(){
            CompoundTag t=new CompoundTag();t.putString("key",key);t.putInt("start",start);
            t.putInt("target",target);t.putInt("progress",progress);t.putBoolean("completed",completed);
            return t;
        }
        static NationalObjective load(CompoundTag t){return new NationalObjective(t.getString("key"),
            t.getInt("start"),t.getInt("target"),t.getInt("progress"),t.getBoolean("completed"));}
    }
    private static int nationalMetric(MinecraftServer server,State s,Kingdom k,String goal){
        return switch(goal){
            case "HOLDINGS" -> (int)k.territories.stream().filter(t->t.claimed).count();
            case "NET_INCOME" -> holdingIncome(k)+activeTradeIncome(s,k)-netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k);
            case "TREASURY" -> k.treasury;
            case "READY_COMPANIES" -> activeCompanies(k);
            case "TRADE_INCOME" -> activeTradeIncome(s,k);
            case "FOREIGN_COMMITMENTS" -> (int)s.foreignPolicies.values().stream().filter(c->c.owner.equalsIgnoreCase(k.name)).count();
            case "SECURE_HOLDINGS" -> (int)k.territories.stream().filter(t->t.claimed&&
                !holdingThreat(server,s,k,t).imminent()).count();
            default -> 0;
        };
    }
    private static String nationalObjectiveLabel(String key){
        return switch(key){
            case "HOLDINGS" -> "Increase controlled holdings";
            case "NET_INCOME" -> "Increase sustainable economic surplus";
            case "TREASURY" -> "Build treasury reserves";
            case "READY_COMPANIES" -> "Develop a ready field force";
            case "TRADE_INCOME" -> "Develop profitable trade";
            case "FOREIGN_COMMITMENTS" -> "Establish foreign influence commitments";
            case "SECURE_HOLDINGS" -> "Secure existing holdings";
            default -> key;
        };
    }
    private static void ensureNationalObjective(MinecraftServer server,State s,Kingdom k,
                                                String key,int delta){
        if(k.nationalObjectives.containsKey(key))return;
        int initial=nationalMetric(server,s,k,key);
        int target=key.equals("READY_COMPANIES")?Math.min(companyCap(k),initial+delta):
            initial+delta;
        if(target<=initial)return;
        k.nationalObjectives.put(key,new NationalObjective(key,initial,target,initial,false));
        record(k,"STRATEGY NATIONAL OBJECTIVE: "+nationalObjectiveLabel(key)+
            " from "+initial+" to "+target+" under "+k.longAmbition);
    }
    private static void updateNationalObjectives(MinecraftServer server,State s,Kingdom k){
        ForeignPolicyMath.Focus focus=strategicFocus(k);
        if(focus==null)return;
        // Track real saved-world metrics only; these are goals, not automatic rewards.
        // Completed milestones remain visible until the next strategic goal refresh.
        for(var entry:new ArrayList<>(k.nationalObjectives.entrySet())){
            NationalObjective o=entry.getValue();
            int progress=nationalMetric(server,s,k,o.key());
            boolean complete=o.completed()||progress>=o.target();
            if(complete&&!o.completed())record(k,"STRATEGY NATIONAL OBJECTIVE COMPLETE: "+
                nationalObjectiveLabel(o.key())+" ("+progress+" / "+o.target()+")");
            if(progress!=o.progress()||complete!=o.completed())
                k.nationalObjectives.put(entry.getKey(),new NationalObjective(o.key(),o.start(),o.target(),progress,complete));
        }
        if(!k.nationalObjectives.isEmpty()&&k.nationalObjectives.values().stream().allMatch(NationalObjective::completed)){
            k.nationalObjectives.clear();
            k.nationalObjectiveGeneration++;
            record(k,"STRATEGY National objectives completed; next milestones under "+k.longAmbition);
        }
        switch(focus){
            case ECONOMIC_DEVELOPMENT -> {
                ensureNationalObjective(server,s,k,"NET_INCOME",Math.max(20,holdingIncome(k)/5));
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(500,holdingIncome(k)*3));
            }
            case TERRITORIAL_EXPANSION -> {
                ensureNationalObjective(server,s,k,"HOLDINGS",Math.max(1,k.territories.size()/6));
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(300,holdingIncome(k)));
            }
            case MILITARY_PREPARATION -> {
                ensureNationalObjective(server,s,k,"READY_COMPANIES",3);
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(350,holdingIncome(k)));
            }
            case FRONTIER_SECURITY -> {
                ensureNationalObjective(server,s,k,"READY_COMPANIES",2);
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(300,holdingIncome(k)));
            }
            case DIPLOMATIC_OUTREACH -> {
                ensureNationalObjective(server,s,k,"TRADE_INCOME",Math.max(10,activeTradeIncome(s,k)/2));
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(350,holdingIncome(k)));
            }
            case FOREIGN_INTRIGUE -> {
                ensureNationalObjective(server,s,k,"FOREIGN_COMMITMENTS",1);
                ensureNationalObjective(server,s,k,"TREASURY",Math.max(500,holdingIncome(k)*2));
            }
        }
    }
    private static List<String> nationalObjectiveDescriptions(Kingdom k){
        List<String> result=new ArrayList<>();
        for(NationalObjective o:k.nationalObjectives.values())result.add(
            nationalObjectiveLabel(o.key())+": "+o.progress()+"/"+o.target()+
            (o.completed()?" (completed)":" (active)"));
        return result;
    }

    /** Per-minute OPERATIONAL posture responds to war, invasion and immediate
     * defence. It NEVER overwrites the separately saved NATIONAL ambition. */
    private static void assessGrandStrategy(MinecraftServer server,State s,Kingdom k){
        long now=simulationNow(server);
        reviewNationalStrategy(server,s,k,now);
        boolean war=DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name);
        int strongestThreat=0,threatened=0,atRisk=0,capitalThreat=0;
        int soldiers=0;for(NpcPatrol p:k.patrols)soldiers+=Math.max(0,p.strength);
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))war=true;
        if(war)k.lastWarObservedTick=now;
        for(int i=0;i<k.territories.size();i++){
            Territory t=k.territories.get(i);
            if(!t.claimed)continue;
            HoldingThreat assessment=holdingThreat(server,s,k,t);
            if(assessment.attackers()>0){
                threatened++;strongestThreat=Math.max(strongestThreat,assessment.attackers());
                if(assessment.imminent())atRisk++;
            }
            if(i==0&&assessment.imminent())capitalThreat=assessment.attackers();
        }
        String posture,reason;
        if(!k.territories.isEmpty()&&capitalThreat>friendlyStrengthNear(k,k.territories.get(0),192L*192L)){
            posture="DESPERATE DEFENSE";reason="Capital threatened; temporarily suspend discretionary offensives";
        }else if(atRisk>0){
            posture="DEFENSIVE WAR";reason=atRisk+" holdings outnumbered; temporarily secure home front";
        }else if(war&&k.treasury<90){
            posture="STRATEGIC RECOVERY";reason="Treasury "+k.treasury+" requires rebuilding during war";
        }else if(war&&soldiers<Math.max(20,strongestThreat+10)){
            posture="MILITARY BUILDUP";reason="Rebuild field army before continuing operations";
        }else if(war){
            posture="OFFENSIVE WAR";reason=(threatened>0?"Local threats contained; ":"Home front secure; ")+
                "pursue viable campaigns without changing national strategy";
        }else{
            ForeignPolicyMath.Focus focus=strategicFocus(k);
            posture=focus==null?"ECONOMIC DEVELOPMENT":switch(focus){
                case ECONOMIC_DEVELOPMENT -> "ECONOMIC DEVELOPMENT";
                case FRONTIER_SECURITY -> "FRONTIER SECURITY";
                case MILITARY_PREPARATION -> "MILITARY PREPARATION";
                case DIPLOMATIC_OUTREACH -> "DIPLOMATIC OUTREACH";
                case FOREIGN_INTRIGUE -> "FOREIGN INTRIGUE";
                case TERRITORIAL_EXPANSION -> "TERRITORIAL EXPANSION";
            };
            reason="Peacetime operations support national ambition: "+k.longAmbition;
        }
        boolean accepted=GrandStrategyPlanning.operationalPostureAccepted(
            k.grandPosture,posture,now,k.postureLockUntil);
        KingdomSimulationDebugger.decision(server,"OPERATIONAL_POSTURE_REVIEW",k,
            "nationalStrategy",k.longAmbition,"nationalFocus",k.strategicFocus,
            "operationalPosture",posture,"posture",posture,"reason",reason,
            "war",war,"soldiers",soldiers,"treasury",k.treasury,
            "threatenedHolds",threatened,"atRiskHolds",atRisk,"capitalThreat",capitalThreat,
            "incumbentPosture",k.grandPosture,"lockedUntil",k.postureLockUntil,
            "decisionAccepted",accepted,"nationalObjectives",nationalObjectiveDescriptions(k));
        if(!accepted)return;
        if(!posture.equals(k.grandPosture)){
            k.grandPosture=posture;k.grandReason=reason;
            k.postureLockUntil=now+GrandStrategyPlanning.operationalPostureCommitTicks(
                posture,doctrine(k).postureCommitTicks);
            record(k,"MILITARY OPERATIONAL POSTURE -> "+posture+": "+reason+
                "; national strategy remains "+k.longAmbition);
            s.setDirty();
        }else if(!reason.equals(k.grandReason)){
            k.grandReason=reason;s.setDirty();
        }
    }
    private static void clearAssist(NpcPatrol p){
        p.savedOrder="";p.assistAllyId="";p.assistDeadline=0L;
    }
    private static void finishAssist(MinecraftServer server,State s,Kingdom k,NpcPatrol p,String reason){
        String old=p.savedOrder;int x=p.savedTargetX,z=p.savedTargetZ;
        clearAssist(p);
        if(old.isBlank()||old.equals("ASSIST")||old.equals("TERRITORY"))resumeTerritory(s,k,p);
        else setMilitaryOrder(s,p,old,x,z);
        record(k,"MILITARY "+p.id+" completed battlefield detour ("+reason+"); resumed "+p.order);
        s.setDirty();
    }
    private static void refreshAssistance(MinecraftServer server,State s,Kingdom k){
        long now=simulationNow(server);
        for(NpcPatrol p:k.patrols)if("ASSIST".equals(p.order)&&!engaged(server,s,p)){
            NpcPatrol ally=null;
            for(NpcPatrol a:k.patrols)if(a.id.equals(p.assistAllyId)){ally=a;break;}
            if(ally==null||ally.strength<=0||!engaged(server,s,ally))
                finishAssist(server,s,k,p,"allied battle ended");
            else if(now>=p.assistDeadline)
                finishAssist(server,s,k,p,"detour time limit reached");
        }
    }
    /** Opportunistic intervention, not squirrel-chasing: only an active battle with a
     * viable result, short ETA, mission slack, and an order-change cooldown qualifies.
     * The original mission is saved and resumed after the battle. */
    private static void considerBattleInterventions(MinecraftServer server,State s,Kingdom k,
                                                     Territory homeCrisis,int crisisEnemy){
        long now=simulationNow(server);
        int interventions=0;
        String assessment="No contested friendly field battle detected";
        boolean contested=false;
        for(NpcPatrol ally:k.patrols){
            if(interventions>=2)break;
            if(ally.strength<=0||!engaged(server,s,ally))continue;
            int enemy=hostileStrengthNear(server,s,k,ally.dimension,ally.x,ally.z,240L*240L);
            if(enemy<=0)continue;
            int friendly=0;
            for(NpcPatrol friend:k.patrols)if(friend.strength>0&&friend.dimension.equals(ally.dimension)
                &&distSq(friend.x,friend.z,ally.x,ally.z)<=192L*192L)friendly+=friend.strength;
            if(enemy<friendly-2)continue; // Already winning: do not divert another company.
            contested=true;
            assessment="Battle at ("+ally.x+", "+ally.z+"): "+friendly+
                " friendly vs "+enemy+" hostile; assessing nearby reserves";
            NpcPatrol best=null;double bestScore=Double.NEGATIVE_INFINITY;
            for(NpcPatrol p:k.patrols){
                if(p==ally||p.strength<=0||p.deployed||p.reliefSortie
                    ||"HOLD".equals(p.order)||"ASSIST".equals(p.order)
                    ||!p.dimension.equals(ally.dimension)||engaged(server,s,p)
                    ||now<p.assistCooldownUntil)continue;
                long d=distSq(p.x,p.z,ally.x,ally.z);
                if(d>640L*640L||d<192L*192L)continue;
                // A hopeless intervention wastes the second army too.
                if(friendly+p.strength<Math.ceil(enemy*0.85))continue;
                double eta=Math.sqrt(d)/144.0; // 24 blocks per 10 seconds.
                double battleWindow=Math.max(3.0,Math.min(10.0,2.0+friendly/3.0));
                if(eta+1.0>battleWindow)continue;
                double detour=eta*2.0+1.0;
                if("RELIEF".equals(p.order)){
                    Territory target=null;
                    for(Territory t:k.territories)if(t.x==p.targetX&&t.z==p.targetZ
                        &&t.dimension.equals(p.dimension)){target=t;break;}
                    if(target!=null){
                        int hostile=incomingStrength(server,s,k,target);
                        int local=friendlyStrengthNear(k,target,192L*192L);
                        double missionEta=Math.sqrt(distSq(p.x,p.z,target.x,target.z))/96.0;
                        // Do not divert if the holding is outnumbered and needs this column.
                        if(hostile>=local||missionEta+detour>Math.max(3.0,local/2.0))continue;
                    }
                    if(homeCrisis!=null&&crisisEnemy>friendlyStrengthNear(k,homeCrisis,192L*192L))continue;
                    if(detour>3.0)continue;
                }else if("OFFENSIVE".equals(p.order)){
                    // An offensive is a committed campaign; only very short, decisive aid.
                    if(detour>5.0)continue;
                }else if(detour>8.0)continue;
                Territory home=p.home>=0&&p.home<k.territories.size()?k.territories.get(p.home):null;
                if(home!=null&&incomingStrength(server,s,k,home)>home.garrisonSoldiers+3)continue;
                double score=(friendly+p.strength-enemy)*1.5-detour*3.0
                    -("OFFENSIVE".equals(p.order)?8:0)-(homeCrisis!=null?12:0);
                if(score>bestScore){bestScore=score;best=p;}
            }
            if(best==null){
                boolean inbound=false;
                for(NpcPatrol p:k.patrols)if("ASSIST".equals(p.order)
                    &&p.assistAllyId.equals(ally.id)){inbound=true;break;}
                assessment=inbound?"REINFORCEMENTS ALREADY EN ROUTE to "+ally.id+
                    "; original objectives preserved":"DECLINED aid to "+ally.id+
                    ": no free regiment can arrive in time, change the odds, and preserve its primary mission";
                continue;
            }
            String previous=best.order;
            best.savedOrder=previous;best.savedTargetX=best.targetX;best.savedTargetZ=best.targetZ;
            best.assistAllyId=ally.id;best.assistDeadline=now+9600L;
            best.assistCooldownUntil=now+12000L;
            setMilitaryOrder(s,best,"ASSIST",ally.x,ally.z);
            record(k,"MILITARY DETOUR: "+best.id+" from "+previous+" to aid "+ally.id+
                " at ("+ally.x+", "+ally.z+"); friendlies "+friendly+", hostiles "+enemy+
                "; expected arrival "+Math.max(1,(int)Math.ceil(Math.sqrt(
                    distSq(best.x,best.z,ally.x,ally.z))/96.0))+" min; mission saved");
            assessment="INTERVENING: "+best.id+" supporting "+ally.id+
                "; original "+previous+" mission resumes afterward";
            s.setDirty();interventions++;
        }
        if(!assessment.equals(k.battleAssessment)){
            k.battleAssessment=assessment;
            if(contested)record(k,"MILITARY FIELD ASSESSMENT: "+assessment);
            s.setDirty();
        }
    }
    /** Persistent campaign operations. Companies store their independent primary assignment. */
    private static final class CampaignObjective {
        final String key;
        long committedAt;
        int required;
        double lastScore;
        long lastProgressAt, bestDistanceSq=Long.MAX_VALUE;
        boolean launched=false;
        CampaignObjective(String key,long at,int required,double score){
            this.key=key;this.committedAt=at;this.required=required;this.lastScore=score;
            this.lastProgressAt=at;
        }
        CompoundTag save(){CompoundTag t=new CompoundTag();t.putString("key",key);
            t.putLong("committedAt",committedAt);t.putInt("required",required);
            t.putDouble("lastScore",lastScore);t.putLong("lastProgressAt",lastProgressAt);
            t.putLong("bestDistanceSq",bestDistanceSq);t.putBoolean("launched",launched);
            return t;}
        static CampaignObjective load(CompoundTag t){
            CampaignObjective objective=new CampaignObjective(t.getString("key"),
                t.getLong("committedAt"),t.getInt("required"),t.getDouble("lastScore"));
            objective.lastProgressAt=t.contains("lastProgressAt")?t.getLong("lastProgressAt"):objective.committedAt;
            objective.bestDistanceSq=t.contains("bestDistanceSq")?t.getLong("bestDistanceSq"):Long.MAX_VALUE;
            objective.launched=t.getBoolean("launched");return objective;
        }
    }

    private record CampaignChoice(Kingdom foe,Territory holding,double score,
                                  int localDefense,int nearbyReserves,int exposedTargets,
                                  int responseMinutes,int counterRisk){}

    /** Bounded positional evaluation. An enemy reserve committed to one objective
     * cannot simultaneously defend distant holdings. Score immediate resistance,
     * response time, counterattack exposure and opportunities created elsewhere. */
    private static CampaignChoice assessCampaignTarget(MinecraftServer server,State s,
                                                       Kingdom k,Kingdom foe,Territory target){
        if(ConquestOutcomePolicy.sackCooldownActive(simulationNow(server),target.lastSackedAt))
            return null; // Entire holding is recovering from a recent sack; no rotating attackers.
        int local=Math.max(0,target.garrisonSoldiers);
        int reserves=0,slowReserves=0;
        for(NpcPatrol p:foe.patrols)if(p.strength>0&&target.dimension.equals(p.dimension)){
            double eta=arrivalMinutes(p.x,p.z,target.x,target.z);
            boolean busyElsewhere=!p.objectiveKey.isBlank()&&
                ("OFFENSIVE".equals(p.order)||"MUSTER".equals(p.order))&&
                distSq(p.targetX,p.targetZ,target.x,target.z)>512L*512L;
            if(eta<=2.0)local+=p.strength;
            else if(eta<=6.0)reserves+=busyElsewhere?
                Math.max(1,(int)Math.ceil(p.strength*.60)):p.strength;
            else if(eta<=10.0)slowReserves+=busyElsewhere?
                Math.max(1,(int)Math.ceil(p.strength*.35)):p.strength;
        }
        int exposed=0;
        for(Territory other:foe.territories)if(other!=target&&other.claimed
            &&other.dimension.equals(target.dimension)
            &&distSq(other.x,other.z,target.x,target.z)<=1800L*1800L){
            int cover=other.garrisonSoldiers;
            for(NpcPatrol p:foe.patrols)if(p.strength>0&&p.dimension.equals(other.dimension)
                &&distSq(p.x,p.z,other.x,other.z)<=192L*192L)cover+=p.strength;
            if(cover<=12)exposed++;
            else if(local<mobileStrength(k)){
                // If the opponent reinforces the target from this holding,
                // the departing company may expose a second objective.
                for(NpcPatrol reserve:foe.patrols)if(reserve.strength>0
                    &&reserve.dimension.equals(other.dimension)
                    &&distSq(reserve.x,reserve.z,other.x,other.z)<=192L*192L
                    &&arrivalMinutes(reserve.x,reserve.z,target.x,target.z)<=6.0
                    &&cover-reserve.strength<=12){exposed++;break;}
            }
        }
        long nearest=Long.MAX_VALUE;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&target.dimension.equals(p.dimension))
            nearest=Math.min(nearest,distSq(p.x,p.z,target.x,target.z));
        if(nearest==Long.MAX_VALUE)return null;
        int counterRisk=0;
        for(Territory home:k.territories)if(home.claimed&&home.dimension.equals(target.dimension)){
            int enemy=hostileStrengthNear(server,s,k,home.dimension,home.x,home.z,512L*512L);
            int committed=committedEnemyStrength(server,s,k,home);
            int leftBehind=home.garrisonSoldiers;
            for(NpcPatrol guard:k.patrols)if(guard.strength>0
                &&guard.dimension.equals(home.dimension)
                &&distSq(guard.x,guard.z,home.x,home.z)<=192L*192L
                &&("HOLD".equals(guard.order)||guard.deployed))leftBehind+=guard.strength;
            if(enemy>leftBehind)counterRisk+=home==k.territories.get(0)?35:8;
            if(committed>leftBehind)counterRisk+=home==k.territories.get(0)?35:12;
        }
        // Reserve troops can reinforce this position, but cannot simultaneously
        // defend the other weak holdings: creating this dilemma has value.
        double score=110.0/(1.0+Math.sqrt(nearest)/300.0)
            -local*1.9-reserves*0.9-slowReserves*0.2
            +exposed*7.0+(local<=10?16:0)
            +(target.garrisonLevel>=3?10:0)-fortificationBonus(target)*1.2-counterRisk
            +Math.min(70,Math.max(0,target.infrastructure.effect("income"))/2.0
                +Math.max(0,target.infrastructure.effect("tradePercent"))/4.0
                +target.infrastructure.buildings().size()*3.0)
            +(ancestral(k,target)?Math.max(0,(int)Math.round(20.0*
                (100+mod(k,"reclaim")+pref(k,"reclaim"))/100.0)):0);
        int response=(int)Math.ceil(Math.sqrt(nearest)/96.0);
        return new CampaignChoice(foe,target,score,local,reserves,exposed,response,counterRisk);
    }
    private static String campaignKey(CampaignChoice choice){
        if(choice==null)return "";
        Territory t=choice.holding;
        return choice.foe.name+":"+t.dimension+":"+t.x+":"+t.z;
    }
    private static int[] stagingPosition(Kingdom k,Territory objective){
        Territory closest=null;long best=Long.MAX_VALUE;
        for(Territory home:k.territories)if(home.claimed&&home.dimension.equals(objective.dimension)){
            long d=distSq(home.x,home.z,objective.x,objective.z);
            if(d<best){best=d;closest=home;}
        }
        if(closest==null)return new int[]{objective.x+352,objective.z};
        double dx=closest.x-objective.x,dz=closest.z-objective.z;
        double length=Math.max(1.0,Math.hypot(dx,dz));
        return new int[]{objective.x+(int)Math.round(dx/length*352.0),
            objective.z+(int)Math.round(dz/length*352.0)};
    }
    /** Protect holdings before pursuing conquests; reassess once a minute. */
    private static void strategicOrders(MinecraftServer server,State s){
        long started=System.nanoTime();
        MilitaryIndex previous=militaryIndex;
        long indexStart=System.nanoTime();
        militaryIndex=new MilitaryIndex(s);
        KingdomSimulationDebugger.measure("MILITARY_SPATIAL_INDEX_BUILD",System.nanoTime()-indexStart);
        try{strategicOrdersBody(server,s);coordinateConstructionOperations(server,s);}finally{
            militaryIndex=previous;
            if(KingdomSimulationDebugger.active())for(Kingdom kingdom:s.kingdoms.values())if(kingdom.ai){
                int assigned=0,offensive=0;
                for(NpcPatrol company:kingdom.patrols){
                    if(!company.objectiveKey.isBlank())assigned++;
                    if("OFFENSIVE".equals(company.order))offensive++;
                }
                KingdomSimulationDebugger.decision(server,"MILITARY_INTENT_STATUS",kingdom,
                    "nationalStrategy",kingdom.longAmbition,"nationalFocus",kingdom.strategicFocus,
                    "posture",kingdom.grandPosture,"postureReason",kingdom.grandReason,
                    "selectedCampaigns",new ArrayList<>(kingdom.campaignObjectives.keySet()),
                    "assignedCompanies",assigned,"offensiveOrders",offensive,
                    "totalCompanies",activeCompanies(kingdom));
            }
            KingdomSimulationDebugger.measure("MILITARY_STRATEGIC_ORDERS",System.nanoTime()-started);
        }
    }
    private static void strategicOrdersBody(MinecraftServer server,State s){
        for(Kingdom k:s.kingdoms.values()){
            if(!k.ai)continue;
            long strategyPhase=System.nanoTime();
            assessGrandStrategy(server,s,k);
            KingdomSimulationDebugger.measure("MILITARY_NATIONAL_AND_OPERATIONAL_REVIEW",System.nanoTime()-strategyPhase);
            strategyPhase=System.nanoTime();
            refreshAssistance(server,s,k);
            tacticalWithdrawals(server,s,k);
            KingdomSimulationDebugger.measure("MILITARY_ASSIST_WITHDRAW",System.nanoTime()-strategyPhase);
            Territory crisis=null;int crisisEnemy=0;double urgency=Double.NEGATIVE_INFINITY;
            for(int i=0;i<k.territories.size();i++){
                Territory t=k.territories.get(i);
                if(!t.claimed)continue;
                HoldingThreat assessment=holdingThreat(server,s,k,t);
                int incoming=assessment.attackers(),friendly=assessment.defenders();
                // Only a credible mobile attack interrupts a committed campaign.
                // Enemy garrisons are immobile and never appear in this assessment.
                if(!assessment.imminent())continue;
                double score=(incoming-friendly)*3.0+incoming*0.4
                    +(i==0?75:0)+(t.garrisonSoldiers<=3?15:0);
                if(score>urgency){urgency=score;crisis=t;crisisEnemy=incoming;}
            }
            if(crisis!=null){
                k.localOpportunityAssessment="BLOCKED: defending "+crisis.name+
                    " against "+crisisEnemy+" approaching enemy soldiers";
                int local=friendlyStrengthNear(k,crisis,192L*192L);
                int alreadyInbound=0;
                for(NpcPatrol p:k.patrols)if(p.strength>0&&"RELIEF".equals(p.order)
                    &&p.dimension.equals(crisis.dimension)
                    &&p.targetX==crisis.x&&p.targetZ==crisis.z
                    &&distSq(p.x,p.z,crisis.x,crisis.z)>192L*192L)
                    alreadyInbound+=p.strength;
                int needed=Math.max(0,crisisEnemy+5-local-alreadyInbound);
                // Retain the old relief objective while the threat persists, so a
                // moving army is not redirected toward a different hold every minute.
                String plan=(needed>0?"RELIEVE: ":"CONTAIN: ")+crisis.name+
                    "; hostile "+crisisEnemy+", local "+local+", inbound "+alreadyInbound+
                    ", additional troops requested "+needed;
                if(!plan.equals(k.militaryPlan)){
                    k.militaryPlan=plan;record(k,"MILITARY "+plan);s.setDirty();
                }
                List<NpcPatrol> candidates=new ArrayList<>();
                for(NpcPatrol p:k.patrols)if(p.strength>0&&!p.deployed
                    &&crisis.dimension.equals(p.dimension)&&!engaged(server,s,p)
                    &&(!"ASSIST".equals(p.order)||local+alreadyInbound<crisisEnemy+5)
                    &&distSq(p.x,p.z,crisis.x,crisis.z)<=REINFORCEMENT_RADIUS_SQ)
                    candidates.add(p);
                // Snapshot the chosen crisis coordinates: the variable `crisis` is
                // assigned during target selection and cannot be captured by a lambda.
                final int crisisX=crisis.x;
                final int crisisZ=crisis.z;
                candidates.sort((a,b)->Long.compare(
                    distSq(a.x,a.z,crisisX,crisisZ),distSq(b.x,b.z,crisisX,crisisZ)));
                int committed=0;
                for(NpcPatrol p:candidates){
                    if(needed<=0)continue;
                    if("RELIEF".equals(p.order)&&p.targetX==crisis.x
                        &&p.targetZ==crisis.z)continue;
                    // Companies already at the siege are counted as local defenders.
                    if(distSq(p.x,p.z,crisis.x,crisis.z)<=192L*192L)continue;
                    // A threatened home cannot be stripped of its last company.
                    Territory home=p.home>=0&&p.home<k.territories.size()?
                        k.territories.get(p.home):null;
                    if(home!=null&&home!=crisis){
                        int homeThreat=hostileStrengthNear(server,s,k,home.dimension,
                            home.x,home.z,192L*192L);
                        int remaining=Math.max(0,home.garrisonSoldiers);
                        for(NpcPatrol ally:k.patrols)if(ally!=p&&ally.strength>0
                            &&ally.dimension.equals(home.dimension)
                            &&distSq(ally.x,ally.z,home.x,home.z)<=192L*192L)
                            remaining+=ally.strength;
                        if(homeThreat>0&&remaining<homeThreat+3)continue;
                    }
                    if("ASSIST".equals(p.order)){
                        clearAssist(p);
                        record(k,"MILITARY EMERGENCY OVERRIDE: "+p.id+
                            " abandoned field detour to protect "+crisis.name);
                    }
                    if(!p.objectiveKey.isBlank()){
                        record(k,"MILITARY CRISIS TRADEOFF: "+p.id+" redirected from "+
                            p.objectiveKey+" to defend "+crisis.name);
                        p.objectiveKey="";s.setDirty();
                    }
                    setMilitaryOrder(s,p,"RELIEF",crisis.x,crisis.z);
                    committed+=p.strength;needed-=p.strength;
                }
                // Safe garrisons can detach a temporary sortie. The soldiers are
                // TRANSFERRED from the holding (never cloned or recruited for free).
                // No physical entities are spawned in unloaded chunks.
                if(needed>0){
                    List<Integer> donors=new ArrayList<>();
                    for(int i=0;i<k.territories.size();i++){
                        Territory home=k.territories.get(i);
                        if(home==crisis||!home.claimed||!home.dimension.equals(crisis.dimension)
                            ||home.active>=localDeploymentCap(home)||home.garrisonSoldiers<=5
                            ||distSq(home.x,home.z,crisis.x,crisis.z)>REINFORCEMENT_RADIUS_SQ
                            ||hostileStrengthNear(server,s,k,home.dimension,
                                home.x,home.z,192L*192L)>0)continue;
                        ResourceLocation dim=ResourceLocation.tryParse(home.dimension);
                        ServerLevel level=dim==null?null:server.getLevel(
                            ResourceKey.create(Registries.DIMENSION,dim));
                        // Do not visibly despawn a garrison while players observe it.
                        if(level!=null&&playerNearHolding(level,home))continue;
                        donors.add(i);
                    }
                    donors.sort((a,b)->Long.compare(
                        distSq(k.territories.get(a).x,k.territories.get(a).z,crisisX,crisisZ),
                        distSq(k.territories.get(b).x,k.territories.get(b).z,crisisX,crisisZ)));
                    for(int index:donors){
                        if(needed<=0)break;
                        Territory home=k.territories.get(index);
                        int moved=Math.min(10,Math.min(needed,home.garrisonSoldiers-5));
                        if(moved<=0)continue;
                        home.reconcileGarrisonRoster();
                        home.active++;
                        NpcPatrol sortie=new NpcPatrol(k.name+" "+ordinal(++k.patrolSerial),
                            home,index,composition(k));
                        // Relief sorties borrow real defenders; never replace customized
                        // veterans with newly generated generic militia.
                        for(int slot=0;slot<moved;slot++){
                            MilitaryGarrisonRoster.Soldier soldier=home.garrisonRoster.remove(home.garrisonRoster.size()-1);
                            sortie.roster.add(soldier.item());
                            sortie.unitSpecs.add(soldier.spec.copy());
                            sortie.soldierIds.add(soldier.id);
                            sortie.soldierVeteranLevels.add(soldier.veteranLevel);
                            sortie.soldierVeteranExperience.add(soldier.veteranExperience);
                        }
                        home.garrisonSoldiers=home.garrisonRoster.size();
                        sortie.strength=sortie.roster.size();
                        sortie.reliefSortie=true;
                        sortie.order="RELIEF";sortie.targetX=crisis.x;sortie.targetZ=crisis.z;
                        k.patrols.add(sortie);
                        committed+=moved;needed-=moved;s.setDirty();
                        record(k,"MILITARY "+home.name+" sent "+moved+
                            " garrison troops to relieve "+crisis.name);
                    }
                }
                if(committed>0){
                    record(k,"MILITARY Relief column to "+crisis.name+": "+committed+
                        " troops dispatched from nearby holdings");s.setDirty();
                }
                // Relief already selected the nearest suitable companies and
                // checked threatened homes. Never cancel every offensive just
                // because a separate front needs help. Re-evaluate the war
                // portfolio with the remaining manpower instead.
                if(KingdomSimulationDebugger.active()){
                    CampaignChoice counterTarget=null;
                    for(Kingdom foe:s.kingdoms.values())if(enemies(server,k,foe))
                        for(int ci=firstTargetIndex(k,foe);ci<foe.territories.size();ci++){
                            Territory target=foe.territories.get(ci);
                            if(!target.claimed||!target.dimension.equals(crisis.dimension))continue;
                            CampaignChoice attempt=assessCampaignTarget(server,s,k,foe,target);
                            if(attempt==null||attempt.score<25)continue;
                            if(counterTarget==null||attempt.score>counterTarget.score)counterTarget=attempt;
                        }
                    KingdomSimulationDebugger.decision(server,"OPERATION_RELIEF_TRADEOFF",k,
                        "holding",crisis.name,"enemyStrength",crisisEnemy,
                        "localDefense",local,"alreadyInbound",alreadyInbound,
                        "newReliefSoldiers",committed,"remainingNeed",Math.max(0,needed),
                        "activeCampaigns",k.campaignObjectives.size(),
                        "bestCounterpressureTarget",counterTarget==null?"":campaignKey(counterTarget),
                        "counterpressureScore",counterTarget==null?null:counterTarget.score,
                        "decision","TARGETED_RELIEF_RETAIN_OTHER_FRONTS");
                }
                long campaignPhase=System.nanoTime();
                manageCampaignObjectives(server,s,k);
                KingdomSimulationDebugger.measure("MILITARY_CAMPAIGN_PORTFOLIO",System.nanoTime()-campaignPhase);
                considerBattleInterventions(server,s,k,crisis,crisisEnemy);
                continue;
            }
            // Threat cleared: detachments return to their original garrisons;
            // ordinary companies resume their previous territorial duties.
            for(NpcPatrol p:k.patrols)if("RELIEF".equals(p.order)&&!engaged(server,s,p)){
                if(p.reliefSortie&&p.home>=0&&p.home<k.territories.size()){
                    Territory home=k.territories.get(p.home);
                    setMilitaryOrder(s,p,"RETURN",home.x,home.z);
                }else resumeTerritory(s,k,p);
            }
            long campaignPhase=System.nanoTime();
            manageCampaignObjectives(server,s,k);
            KingdomSimulationDebugger.measure("MILITARY_CAMPAIGN_PORTFOLIO",System.nanoTime()-campaignPhase);
            considerBattleInterventions(server,s,k,null,0);
        }
    }
    private static int allocatableStrength(MinecraftServer server,State s,Kingdom k,Territory target){
        int free=0;
        for(NpcPatrol p:k.patrols)if(availableForCampaign(server,s,k,p,target))
            free+=p.strength;
        return free;
    }
    /** Compare progress and resource cost instead of assuming that a company
     * in MUSTER or RELIEF is wasted. These are planning scores, not dice buffs. */
    private static double operationalValue(Kingdom k,CampaignChoice c){
        int requirement=campaignRequired(k,c);
        double travel=Double.POSITIVE_INFINITY;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&c.holding.dimension.equals(p.dimension)
            &&(!p.objectiveKey.isBlank()&&p.objectiveKey.equals(campaignKey(c))
                ||p.objectiveKey.isBlank()))
            travel=Math.min(travel,arrivalMinutes(p.x,p.z,c.holding.x,c.holding.z));
        if(!Double.isFinite(travel))travel=120;
        // Full capture requires siege rounds even when the garrison is empty.
        double siege=Math.ceil(c.holding.sizeChunks*100.0/30.0)+c.localDefense*.65;
        return c.score - requirement*.35-Math.max(0,travel-4)*.5
            -Math.max(0,siege-12)*.4;
    }
    /** Keep war-peace feasibility aligned with the *actual* campaign launch gate.
     * War declaration may use a separate political criterion by design. */
    private static boolean campaignLaunchPermitted(boolean troopOk,boolean treasuryOk,
            boolean upkeepOk,boolean postureOk,boolean valuable,boolean sustainable){
        return troopOk&&treasuryOk&&upkeepOk&&postureOk&&valuable&&sustainable;
    }
    /** Once per military assessment: evaluate the entire war portfolio. The
     * number of objectives is determined by available soldiers and economics,
     * not a fixed number of permitted fronts. */
    private static void manageCampaignObjectives(MinecraftServer server,State s,Kingdom k){
        long now=simulationNow(server);
        k.actionableCampaignByOpponent.clear();
        k.lastOperationalReviewAt=now;
        Map<String,CampaignChoice> candidates=new LinkedHashMap<>();
        for(Kingdom foe:s.kingdoms.values())if(enemies(server,k,foe))
            for(int ti=firstTargetIndex(k,foe);ti<foe.territories.size();ti++){
                Territory t=foe.territories.get(ti);
                if(!t.claimed||!permittedObjective(k,foe,t))continue;
                CampaignChoice choice=assessCampaignTarget(server,s,k,foe,t);
                if(choice!=null)candidates.put(campaignKey(choice),choice);
            }
        // Diagnostic-only global target audit. Do not alter candidate selection or orders.
        if(KingdomSimulationDebugger.fullTargetAuditDue(server,k.kingdomId)){
            for(Kingdom foe:s.kingdoms.values())if(foe!=k&&enemies(server,k,foe)){
                for(int ti=0;ti<foe.territories.size();ti++){
                    Territory t=foe.territories.get(ti);
                    if(!t.claimed)continue;
                    boolean permitted=permittedObjective(k,foe,t);
                    CampaignChoice c=permitted?assessCampaignTarget(server,s,k,foe,t):null;
                    int free=0,committed=0,all=0,excluded=0;
                    Map<String,Integer> reasons=new LinkedHashMap<>();
                    List<Map<String,Object>> companies=new ArrayList<>();
                    for(NpcPatrol patrol:k.patrols)if(patrol.strength>0&&t.dimension.equals(patrol.dimension)){
                        all+=patrol.strength;
                        boolean engagedNow=engaged(server,s,patrol);
                        String reason=patrol.deployed?"DEPLOYED":patrol.reliefSortie?"RELIEF_SORTIE":
                            engagedNow?"ENGAGED":!patrol.objectiveKey.isBlank()?"OTHER_OBJECTIVE":
                            !availableForObjective(server,s,patrol)?"ORDER_"+patrol.order:"AVAILABLE";
                        if("AVAILABLE".equals(reason))free+=patrol.strength;
                        else{excluded+=patrol.strength;reasons.merge(reason,patrol.strength,Integer::sum);}
                        if(!patrol.objectiveKey.isBlank())committed+=patrol.strength;
                        companies.add(Map.of("id",patrol.id,"strength",patrol.strength,
                            "order",patrol.order,"eligibility",reason,"objective",patrol.objectiveKey,
                            "distanceBlocks",Math.round(Math.sqrt(distSq(patrol.x,patrol.z,t.x,t.z))),
                            "home",patrol.home));
                    }
                    int required=c==null?-1:campaignRequired(k,c);
                    boolean treasuryOk=k.treasury>=200;
                    boolean upkeepOk=upkeep(k)+foreignUpkeep(s,k)<=
                        (holdingIncome(k)+activeTradeIncome(s,k))*1.25;
                    boolean postureOk=!k.grandPosture.equals("STRATEGIC RECOVERY")&&
                        !k.grandPosture.equals("MILITARY BUILDUP")&&
                        !k.grandPosture.equals("DESPERATE DEFENSE");
                    String rejection=!permitted?"TARGET_NOT_PERMITTED":c==null?"NO_SAME_DIMENSION_COMPANY":
                        k.campaignObjectives.containsKey(campaignKey(c))?"ALREADY_ACTIVE":
                        free<required?"INSUFFICIENT_ELIGIBLE_TROOPS":!treasuryOk?"TREASURY_FLOOR":
                        !upkeepOk?"UPKEEP_LIMIT":!postureOk?"STRATEGIC_POSTURE":"ELIGIBLE";
                    KingdomSimulationDebugger.decision(server,"WARTIME_TARGET_AUDIT",k,
                        "enemy",foe.name,"hold",t.name,"holdIndex",ti,"dimension",t.dimension,
                        "x",t.x,"z",t.z,"garrison",t.garrisonSoldiers,
                        "permitted",permitted,"candidate",c!=null,"score",c==null?null:c.score,
                        "localDefense",c==null?null:c.localDefense,
                        "nearbyReserves",c==null?null:c.nearbyReserves,
                        "responseMinutes",c==null?null:c.responseMinutes,
                        "counterRisk",c==null?null:c.counterRisk,
                        "requiredTroops",required,"totalTroopsSameDimension",all,
                        "freeTroops",free,"excludedTroops",excluded,"committedTroops",committed,
                        "exclusionReasons",reasons,"companies",companies,
                        "treasury",k.treasury,"treasuryEligible",treasuryOk,
                        "upkeepEligible",upkeepOk,"postureEligible",postureOk,
                        "rejection",rejection);
                }
            }
        }
        KingdomSimulationDebugger.decision(server,"CAMPAIGN_CANDIDATES",k,
            "opponentsAtWar",s.kingdoms.values().stream().filter(foe->foe!=k&&enemies(server,k,foe)).map(foe->foe.name).toList(),
            "candidateCount",candidates.size(),"candidates",candidates.values().stream().map(c->
                java.util.Map.of("key",campaignKey(c),"score",c.score,"required",campaignRequired(k,c),
                    "target",c.holding.name,"opponent",c.foe.name)).toList(),
            "currentObjectives",new ArrayList<>(k.campaignObjectives.keySet()),"treasury",k.treasury,
            "upkeep",netEconomicUpkeep(k),"income",holdingIncome(k));
        // Invalid or conquered targets are retired; an ordinary change in score
        // is not a reason to abandon a marching army.
        for(String key:new ArrayList<>(k.campaignObjectives.keySet()))if(!candidates.containsKey(key)){
            CampaignObjective finished=k.campaignObjectives.remove(key);
            boolean captured=false;
            for(Territory t:k.territories)if(key.endsWith(":"+t.dimension+":"+t.x+":"+t.z)){
                captured=true;break;
            }
            KingdomSimulationDebugger.decision(server,"OPERATION_FINISHED",k,
                "objective",key,"result",captured?"CAPTURED":"TARGET_UNAVAILABLE",
                "ageMinutes",finished==null?0:(now-finished.committedAt)/1200L);
            for(NpcPatrol p:k.patrols)if(key.equals(p.objectiveKey)){
                p.objectiveKey="";
                if(!engaged(server,s,p)&&!p.deployed&&
                    ("OFFENSIVE".equals(p.order)||"MUSTER".equals(p.order)))resumeTerritory(s,k,p);
            }
            record(k,"MILITARY Objective completed or unavailable: "+key);s.setDirty();
        }
        // A legacy world with a single target migrates without instantly redirecting
        // its existing companies.
        if(k.campaignObjectives.isEmpty()&&candidates.containsKey(k.campaignTarget)){
            CampaignChoice c=candidates.get(k.campaignTarget);
            int required=campaignRequired(k,c);
            k.campaignObjectives.put(k.campaignTarget,new CampaignObjective(k.campaignTarget,now,required,c.score));
            for(NpcPatrol p:k.patrols)if(p.strength>0&&p.objectiveKey.isBlank()&&
                ("MUSTER".equals(p.order)||"OFFENSIVE".equals(p.order)))p.objectiveKey=k.campaignTarget;
            s.setDirty();
        }
        for(NpcPatrol p:k.patrols){
            if(!p.objectiveKey.isBlank()&&!k.campaignObjectives.containsKey(p.objectiveKey)){
                p.objectiveKey="";s.setDirty();
            }
            if("OPPORTUNITY".equals(p.order)&&!engaged(server,s,p)&&!p.deployed){
                p.objectiveKey="";resumeTerritory(s,k,p);
            }
        }
        // Provision existing operations before opening a new front.
        List<CampaignChoice> ranked=new ArrayList<>(candidates.values());
        EdictCommitment funded=k.edicts.get(NpcEdicts.Policy.DECISIVE_CAMPAIGN);
        ranked.sort((a,b)->Double.compare(b.score+
            (funded!=null&&funded.benefit&&campaignKey(b).equals(funded.target)?25:0),
            a.score+(funded!=null&&funded.benefit&&campaignKey(a).equals(funded.target)?25:0)));
        // Compete on expected operational value, not raw number of fronts.
        // Existing campaigns receive continuity unless they are stalled or a
        // realistically achievable alternative is substantially better.
        WarSustainability health=warSustainability(server,s,k);
        ranked.sort((a,b)->Double.compare(operationalValue(k,b)+
            (funded!=null&&funded.benefit&&campaignKey(b).equals(funded.target)?15:0),
            operationalValue(k,a)+
            (funded!=null&&funded.benefit&&campaignKey(a).equals(funded.target)?15:0)));
        CampaignChoice bestNew=null;
        for(CampaignChoice c:ranked)if(!k.campaignObjectives.containsKey(campaignKey(c))){
            bestNew=c;break;
        }
        // Under severe financial pressure, release only non-fighting, genuinely
        // underperforming operations; maintaining an achievable decisive attack
        // may be more valuable than preserving every secondary campaign.
        int changed=0;
        for(CampaignChoice c:ranked){
            String key=campaignKey(c);
            CampaignObjective old=k.campaignObjectives.get(key);
            if(old==null||now-old.committedAt<36000L)continue;
            int assigned=0;
            boolean fighting=false,atSiege=false;
            for(NpcPatrol p:k.patrols)if(key.equals(p.objectiveKey)&&p.strength>0){
                assigned+=p.strength;
                fighting|=p.deployed||engaged(server,s,p);
                atSiege|=distSq(p.x,p.z,c.holding.x,c.holding.z)<=192L*192L;
            }
            if(fighting||atSiege)continue;
            boolean stalled=now-old.lastProgressAt>=18000L &&
                (old.launched || assigned<old.required &&
                    allocatableStrength(server,s,k,c.holding)==0);
            double currentValue=operationalValue(k,c);
            double alternate=bestNew==null?Double.NEGATIVE_INFINITY:
                operationalValue(k,bestNew)+routeOpportunityValue(k,bestNew,c);
            boolean better=bestNew!=null&&alternate>currentValue+30
                &&assigned+allocatableStrength(server,s,k,bestNew.holding)
                    >=campaignRequired(k,bestNew);
            boolean financiallyUnviable=health.critical()&&
                (currentValue<22||assigned<old.required)&&
                now-old.committedAt>=36000L;
            // A dramatically superior achievable target can justify switching
            // even if the existing army is still marching. Smaller advantages
            // wait for an actual stall; neither can interrupt a live siege.
            boolean decisiveAlternative=better&&alternate>currentValue+55;
            if(!(stalled&&better||decisiveAlternative||currentValue<0||financiallyUnviable))continue;
            k.campaignObjectives.remove(key);
            int released=0;
            for(NpcPatrol p:k.patrols)if(key.equals(p.objectiveKey)){
                p.objectiveKey="";released+=p.strength;
                if("OFFENSIVE".equals(p.order)||"MUSTER".equals(p.order))resumeTerritory(s,k,p);
            }
            KingdomSimulationDebugger.decision(server,"WAR_CAMPAIGN_REPRIORITIZED",k,
                "dropped",key,"oldScore",c.score,"oldOperationalValue",currentValue,
                "bestNewValue",alternate,"releasedSoldiers",released,
                "reason",financiallyUnviable?"UNSUSTAINABLE":currentValue<0?
                    "LOW_EXPECTED_VALUE":"SUPERIOR_ACHIEVABLE_ALTERNATIVE");
            record(k,"MILITARY Reallocated "+released+" soldiers from "+key+
                " after evaluating mission progress, alternatives and resources");
            s.setDirty();changed++;
            break; // stability: at most one strategic reassignment per review
        }
        for(CampaignChoice c:ranked){
            String key=campaignKey(c);
            CampaignObjective operation=k.campaignObjectives.get(key);
            if(operation==null)continue;
            operation.lastScore=c.score;
            operation.required=campaignRequired(k,c);
            releaseSurplusCompanies(server,s,k,c,operation);
            assignCompanies(server,s,k,c,operation);
        }
        // No artificial front count or fixed reserve-company quota. Real
        // manpower, threats, economic sustainability and mission payoff decide.
        for(CampaignChoice c:ranked){
            String key=campaignKey(c);
            if(k.campaignObjectives.containsKey(key))continue;
            double value=operationalValue(k,c);
            int required=campaignRequired(k,c);
            int free=allocatableStrength(server,s,k,c.holding);
            boolean troopOk=free>=required;
            boolean treasuryOk=k.treasury>=200;
            boolean upkeepOk=upkeep(k)+foreignUpkeep(s,k)<=
                Math.max(1,holdingIncome(k)+activeTradeIncome(s,k))*1.25;
            boolean postureOk=!k.grandPosture.equals("STRATEGIC RECOVERY")&&
                !k.grandPosture.equals("MILITARY BUILDUP")&&
                !k.grandPosture.equals("DESPERATE DEFENSE");
            boolean valuable=value>=8 && c.score>=8;
            // Financial contraction and pressing relief missions take priority,
            // but the remaining army can still conduct an economical offensive
            // when conditions are genuinely favorable.
            boolean sustainable=!health.critical() ||
                (value>=45&&health.treasury()>=300);
            KingdomSimulationDebugger.decision(server,"CAMPAIGN_ELIGIBILITY",k,
                "target",key,"score",c.score,"operationalValue",value,
                "freeTroops",free,"requiredTroops",required,"troopsEligible",troopOk,
                "treasuryEligible",treasuryOk,"upkeepEligible",upkeepOk,
                "postureEligible",postureOk,"valuable",valuable,
                "warSustainable",sustainable,"warRunwayCycles",health.runwayCycles(),
                "activeCampaigns",k.campaignObjectives.size(),
                "wouldOpen",campaignLaunchPermitted(troopOk,treasuryOk,upkeepOk,postureOk,valuable,sustainable));
            if(!campaignLaunchPermitted(troopOk,treasuryOk,upkeepOk,postureOk,valuable,sustainable))continue;
            k.actionableCampaignByOpponent.put(c.foe.name.toLowerCase(Locale.ROOT),true);
            CampaignObjective operation=new CampaignObjective(key,now,required,c.score);
            k.campaignObjectives.put(key,operation);
            assignCompanies(server,s,k,c,operation);
            record(k,"MILITARY New campaign objective: "+key+
                " (required "+required+" soldiers, assessed value "+
                String.format(Locale.ROOT,"%.1f",value)+")");
            s.setDirty();
        }
        int fronts=k.campaignObjectives.size(),committed=0,attacking=0;
        for(CampaignObjective operation:k.campaignObjectives.values()){
            CampaignChoice c=candidates.get(operation.key);
            if(c==null)continue;
            int[] stage=stagingPosition(k,c.holding);
            int assigned=0,assembled=0;
            boolean alreadyAdvancing=false;
            for(NpcPatrol p:k.patrols)if(operation.key.equals(p.objectiveKey)&&p.strength>0){
                assigned+=p.strength;
                if("OFFENSIVE".equals(p.order))alreadyAdvancing=true;
                if(c.holding.dimension.equals(p.dimension)&&
                    (distSq(p.x,p.z,stage[0],stage[1])<=256L*256L||
                     distSq(p.x,p.z,c.holding.x,c.holding.z)<=256L*256L))assembled+=p.strength;
            }
            committed+=assigned;
            long closest=Long.MAX_VALUE;
            for(NpcPatrol p:k.patrols)if(operation.key.equals(p.objectiveKey)&&p.strength>0)
                closest=Math.min(closest,distSq(p.x,p.z,
                    "OFFENSIVE".equals(p.order)?c.holding.x:stage[0],
                    "OFFENSIVE".equals(p.order)?c.holding.z:stage[1]));
            if(closest!=Long.MAX_VALUE &&
                (operation.bestDistanceSq==Long.MAX_VALUE||
                    Math.sqrt(closest)+32<Math.sqrt(operation.bestDistanceSq))){
                operation.bestDistanceSq=closest;operation.lastProgressAt=now;
                s.setDirty();
            }
            // An advancing army has left its muster point by definition.
            // Do not turn it around merely because its soldiers are between
            // the staging location and the target. Real casualties can still
            // force a regroup when assigned strength drops below requirement.
            boolean launch=assigned>=operation.required&&
                (assembled>=operation.required||alreadyAdvancing)&&
                now>=operation.committedAt+doctrine(k).maneuverTicks;
            if(launch){
                attacking++;
                if(!operation.launched){
                    // The distance metric switches from muster location to
                    // enemy holding; do not misdiagnose that as a stalled march.
                    operation.bestDistanceSq=Long.MAX_VALUE;
                    operation.lastProgressAt=now;
                    operation.launched=true;s.setDirty();
                }
            }
            String phase=launch?"ADVANCING":assigned<operation.required?
                "AWAITING_REINFORCEMENTS":"MUSTERING";
            if(KingdomSimulationDebugger.active()){
                double routeOption=0;String alternate="";
                for(CampaignChoice other:ranked)if(other!=c &&
                    !k.campaignObjectives.containsKey(campaignKey(other))){
                    double detour=routeOpportunityValue(k,other,c);
                    if(detour>routeOption){routeOption=detour;alternate=campaignKey(other);}
                }
                KingdomSimulationDebugger.decision(server,"OPERATION_REVIEW",k,
                    "objective",operation.key,"operationPhase",phase,"required",operation.required,
                    "assigned",assigned,"assembled",assembled,"ageMinutes",(now-operation.committedAt)/1200L,
                    "minutesSinceProgress",(now-operation.lastProgressAt)/1200L,
                    "distanceToAssemblyOrTarget",closest==Long.MAX_VALUE?-1:Math.round(Math.sqrt(closest)),
                    "expectedMinimumSiegeMinutes",Math.ceil(c.holding.sizeChunks*100.0/30.0),
                    "alternativeAlongRoute",alternate,"routeOpportunityBonus",routeOption,
                    "warNetIncome",health.net(),"warRunwayCycles",health.runwayCycles());
            }
            for(NpcPatrol p:k.patrols)if(operation.key.equals(p.objectiveKey)&&
                availableForObjective(server,s,p)){
                setMilitaryOrder(s,p,launch?"OFFENSIVE":"MUSTER",
                    launch?c.holding.x:stage[0],launch?c.holding.z:stage[1]);
            }
        }
        // Compatibility for existing admin, edict and strategic inspector consumers.
        String primary=k.campaignObjectives.isEmpty()?"":k.campaignObjectives.keySet().iterator().next();
        if(!primary.equals(k.campaignTarget)){k.campaignTarget=primary;s.setDirty();}
        String plan="CAMPAIGNS: "+fronts+" objectives, "+attacking+" advancing, "+committed+
            " assigned troops; net "+health.net()+" emeralds/cycle"+
            (health.strained()?"; war finances strained":"");
        if(!plan.equals(k.militaryPlan)){k.militaryPlan=plan;record(k,"MILITARY "+plan);s.setDirty();}
        k.campaignAnalysis=plan;
        k.localOpportunityAssessment="Operational portfolio: "+fronts+
            " selected objectives, scored against defenders, siege time, travel and available forces";
    }
    private static int campaignRequired(Kingdom k,CampaignChoice c){
        return Math.max(10,(int)Math.ceil((c.localDefense+c.nearbyReserves*.65)*doctrine(k).attackMargin));
    }
    private static boolean availableForObjective(MinecraftServer server,State s,NpcPatrol p){
        return p.strength>0&&p.disorganizedStacks==0&&!p.battlefieldRetreating
            &&!p.deployed&&!p.reliefSortie&&!engaged(server,s,p)&&
            !"HOLD".equals(p.order)&&!"ASSIST".equals(p.order)&&
            !"RELIEF".equals(p.order)&&!"RETURN".equals(p.order)&&
            !"WITHDRAW".equals(p.order)&&!"OPPORTUNITY".equals(p.order)&&
            !"SECURE".equals(p.order);
    }
    /** A company can be unassigned and still indispensable to its home. Only
     * require actual local cover for observed or explicitly inbound threats. */
    private static boolean availableForCampaign(MinecraftServer server,State s,Kingdom k,
                                                NpcPatrol p,Territory target){
        if(!p.objectiveKey.isBlank()||!target.dimension.equals(p.dimension)
            ||!availableForObjective(server,s,p))return false;
        Territory home=p.home>=0&&p.home<k.territories.size()?k.territories.get(p.home):null;
        if(home!=null&&home.claimed&&home.dimension.equals(p.dimension)){
            HoldingThreat threat=holdingThreat(server,s,k,home);
            if(threat.attackers()>0 && threat.defenders()-p.strength<threat.attackers()+3)return false;
        }
        return true;
    }
    /** Approximate travel plus the MINIMUM virtual siege duration. A holding
     * cannot be captured instantly: siege progress advances in 60-second rounds.
     * Real resistance may make it substantially slower. */
    private static double minimumCaptureMinutes(NpcPatrol p,Territory target){
        return arrivalMinutes(p.x,p.z,target.x,target.z)
            +Math.ceil(target.sizeChunks*100.0/30.0);
    }
    private static double distanceFromRoute(int x,int z,int ax,int az,int bx,int bz){
        double dx=bx-ax,dz=bz-az;
        double denom=dx*dx+dz*dz;
        double along=denom<=1?0:Math.max(0,Math.min(1,
            ((x-ax)*dx+(z-az)*dz)/denom));
        return Math.hypot(x-(ax+along*dx),z-(az+along*dz));
    }
    /** Route opportunities compete with the EXISTING mission, including
     * actual delay. They are not free bonuses and never imply instant capture. */
    private static double routeOpportunityValue(Kingdom k,CampaignChoice candidate,
                                                CampaignChoice current){
        if(current==null||candidate==current)return 0;
        double best=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&
            campaignKey(current).equals(p.objectiveKey)&&
            !p.deployed&&p.dimension.equals(candidate.holding.dimension)&&
            ("OFFENSIVE".equals(p.order)||"MUSTER".equals(p.order))){
            double corridor=distanceFromRoute(candidate.holding.x,candidate.holding.z,
                p.x,p.z,current.holding.x,current.holding.z);
            if(corridor>448)continue;
            double diversion=arrivalMinutes(p.x,p.z,candidate.holding.x,candidate.holding.z)
                +arrivalMinutes(candidate.holding.x,candidate.holding.z,
                    current.holding.x,current.holding.z)
                -arrivalMinutes(p.x,p.z,current.holding.x,current.holding.z);
            // Must be favorable even after the required siege time and detour.
            double delay=diversion+minimumCaptureMinutes(p,candidate.holding)
                -arrivalMinutes(p.x,p.z,candidate.holding.x,candidate.holding.z);
            if(candidate.localDefense<=p.strength&&candidate.nearbyReserves<p.strength
                &&delay<18)best=Math.max(best,18-delay);
        }
        return best;
    }
    /** A target whose resistance has fallen must not continue monopolizing a
     * whole host. Release only whole companies, and never those deployed,
     * fighting or already at the target siege. */
    private static void releaseSurplusCompanies(MinecraftServer server,State s,Kingdom k,
                                                CampaignChoice c,CampaignObjective objective){
        List<NpcPatrol> assigned=new ArrayList<>();int total=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&objective.key.equals(p.objectiveKey)){
            assigned.add(p);total+=p.strength;
        }
        if(total<=objective.required+9)return;
        for(NpcPatrol p:assigned)if(p.deployed||engaged(server,s,p)||
            distSq(p.x,p.z,c.holding.x,c.holding.z)<=192L*192L)return;
        assigned.sort((a,b)->Long.compare(
            distSq(b.x,b.z,c.holding.x,c.holding.z),
            distSq(a.x,a.z,c.holding.x,c.holding.z)));
        int released=0;
        for(NpcPatrol p:assigned){
            if(total-p.strength<objective.required)continue;
            total-=p.strength;released+=p.strength;
            p.objectiveKey="";
            if("MUSTER".equals(p.order)||"OFFENSIVE".equals(p.order))resumeTerritory(s,k,p);
            s.setDirty();
        }
        if(released>0){
            KingdomSimulationDebugger.decision(server,"OPERATION_SURPLUS_RELEASED",k,
                "objective",objective.key,"required",objective.required,
                "remainingAssigned",total,"releasedSoldiers",released,
                "reason","DEFENSE_REQUIREMENT_DECREASED_NO_ACTIVE_SIEGE");
            record(k,"MILITARY Released "+released+" soldiers from "+objective.key+
                "; remaining "+total+" meets required "+objective.required);
        }
    }
    private static void assignCompanies(MinecraftServer server,State s,Kingdom k,
                                        CampaignChoice c,CampaignObjective objective){
        int assigned=0;
        for(NpcPatrol p:k.patrols)if(objective.key.equals(p.objectiveKey)&&p.strength>0)assigned+=p.strength;
        if(assigned>=objective.required)return;
        List<NpcPatrol> free=new ArrayList<>();
        for(NpcPatrol p:k.patrols)if(availableForCampaign(server,s,k,p,c.holding))
            free.add(p);
        free.sort(Comparator.comparingLong(p->distSq(p.x,p.z,c.holding.x,c.holding.z)));
        for(NpcPatrol p:free){
            if(assigned>=objective.required)break;
            p.objectiveKey=objective.key;assigned+=p.strength;s.setDirty();
        }
    }

    /** Only complete company destruction causes weariness. Count the destroyed
     * company as well as the survivors: virtual casualties may already have
     * removed it from the roster, whereas physical casualties remove it later.
     * Each loss becomes more significant as the field army shrinks. */
    private static void companyDestroyed(MinecraftServer server,Kingdom kingdom,NpcPatrol patrol){
        if(kingdom==null)return;
        EdictCommitment campaign=kingdom.edicts.get(NpcEdicts.Policy.DECISIVE_CAMPAIGN);
        // A funded campaign survives individual company losses and can be
        // reinforced. Losing a unit no longer invalidates a persistent edict.
        int companiesBeforeLoss=1; // The destroyed company, even if already removed.
        for(NpcPatrol other:kingdom.patrols)
            if(other!=patrol&&other.strength>0)companiesBeforeLoss++;
        int previous=kingdom.warWeariness;
        kingdom.warWeariness=Math.min(100,previous+
            fatigue(kingdom,companyLossWeariness(companiesBeforeLoss)));
        kingdom.lastWearinessChange=kingdom.warWeariness-previous;
        kingdom.lastWearinessEvent="Regiment "+patrol.id+" destroyed";
        KingdomDistinctions.record(server,"npc:"+kingdom.name.toLowerCase(Locale.ROOT),"ARMY_LOSS");
        WorldChronicle.publish(server,"Military",kingdom.name,"",patrol.dimension,
            patrol.x,patrol.z,kingdom.name+" loses a regiment",
            "A regiment serving "+kingdom.name+" was destroyed in battle.",
            kingdom.name+" lost regiment "+patrol.id+" near "+patrol.x+", "+patrol.z+
                "; one of "+companiesBeforeLoss+" regiments before the loss.",2);
        record(kingdom,"MILITARY Regiment "+patrol.id+" destroyed (1 of "+
            companiesBeforeLoss+" regiments); war weariness +"+
            (kingdom.warWeariness-previous)+" ("+kingdom.warWeariness+
            "/100; fractional losses carried forward)");
    }
    /** Real virtual battle losses. Admin test casualties bypass this helper. */
    static void casualty(MinecraftServer server,Kingdom kingdom,NpcPatrol p){
        if(p.veterans.preventVirtualCasualty(p.veterans.encounter,p.strength)){
            state(server).setDirty(); // Persist the already-spent one-casualty protection.
            return;
        }
        if(npcCasualty(server,p)&&kingdom!=null){
            if(p.strength==0)companyDestroyed(server,kingdom,p);
            else if(p.strength==5||p.strength==2)
                record(kingdom,"MILITARY "+p.id+" reduced to "+p.strength+" soldiers in battle");
            state(server).setDirty();
        }
    }
    static void rewardVictory(MinecraftServer server,Kingdom kingdom,NpcPatrol winner){
        List<NpcPatrol> participants=new ArrayList<>();
        for(NpcPatrol ally:kingdom.patrols)if(ally.strength>0&&!ally.reliefSortie
            &&ally.dimension.equals(winner.dimension)&&distSq(ally.x,ally.z,winner.x,winner.z)<=128L*128L)
            participants.add(ally);
        if(participants.isEmpty())return;
        KingdomDistinctions.record(server,"npc:"+kingdom.name.toLowerCase(Locale.ROOT),"BATTLE_WIN");
        int share=RegimentVeterancy.POINTS_PER_LEVEL/participants.size();
        for(NpcPatrol ally:participants){
            if(ally.veterans.has("Field Surgeon")&&!ally.veterans.fallenItem.isEmpty()&&ally.strength<Math.max(ally.roster.size(),RegimentTypes.plannedCount(ally.composition))){
                int empty=ally.roster.indexOf("");
                if(empty>=0)ally.roster.set(empty,ally.veterans.fallenItem);else ally.roster.add(ally.veterans.fallenItem);
                ally.strength=(int)ally.roster.stream().filter(item->!item.isEmpty()).count();
            }
            ally.veterans.fallenItem="";
            int slot=-1;for(int i=0;i<ally.roster.size();i++)if(!ally.roster.get(i).isEmpty()){slot=i;break;}
            int academy=ally.home>=0&&ally.home<kingdom.territories.size()
                ?kingdom.territories.get(ally.home).infrastructure.effect("heroExperience"):0;
            boolean emerged=ally.veterans.awardShared(
                RegimentVeterancy.POINTS_PER_LEVEL*(100+Math.max(0,academy))/100,
                participants.size(),server.overworld().random,slot,kingdom.primaryType);
            if(ally.veterans.has("Pursuer"))ally.veterans.pursuitUntil=simulationNow(server)+6000;
            record(kingdom,"MILITARY "+ally.id+" earned "+share/100.0+" experience; rank "+ally.veterans.level);
            if(emerged)WorldChronicle.publish(server,"Military",kingdom.name,"",ally.dimension,ally.x,ally.z,
                "A hero emerges in "+kingdom.name,ally.veterans.heroName+" has distinguished themselves in "+ally.id+".",
                ally.veterans.heroName+" earned the distinction "+ally.veterans.heroTrait+" during a victorious battle.",2);
            else if(ally.veterans.heroAlive())WorldChronicle.publish(server,"Military",kingdom.name,"",ally.dimension,ally.x,ally.z,
                ally.veterans.heroName+" wins a battle",ally.veterans.heroName+" has led "+ally.id+" to victory.",
                "The regiment won an engagement in battle.",1);
            ResourceLocation dim=ResourceLocation.tryParse(ally.dimension);
            ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null)for(var entry:ally.deployedUnits.entrySet()){
                Entity unit=level.getEntity(entry.getValue());if(unit!=null)ally.veterans.apply(unit,entry.getKey());
            }
        }
        state(server).setDirty();
    }
    private static int traitRoll(Kingdom own,NpcPatrol p,Kingdom enemy,NpcPatrol opponent,String key){
        int friends=0,foes=0;
        for(NpcPatrol ally:own.patrols)if(ally.strength>0&&p.dimension.equals(ally.dimension)&&distSq(p.x,p.z,ally.x,ally.z)<=128L*128L)friends++;
        for(NpcPatrol foe:enemy.patrols)if(foe.strength>0&&p.dimension.equals(foe.dimension)&&distSq(p.x,p.z,foe.x,foe.z)<=128L*128L)foes++;
        boolean holding=false;
        for(Territory home:own.territories)if(home.claimed&&p.dimension.equals(home.dimension)&&distSq(p.x,p.z,home.x,home.z)<=192L*192L)holding=true;
        int result=p.veterans.rollBonus(key,foes,friends,holding);
        for(NpcPatrol ally:own.patrols)if(ally!=p&&ally.strength>0&&p.dimension.equals(ally.dimension)
            &&distSq(p.x,p.z,ally.x,ally.z)<=128L*128L){int rally=ally.veterans.rally(key);if(rally>0){result+=rally;break;}}
        return result;
    }
    static int playerEncounterBonus(MinecraftServer server,Kingdom own,NpcPatrol p,String key){
        int friends=0;
        for(NpcPatrol ally:own.patrols)if(ally.strength>0&&p.dimension.equals(ally.dimension)&&distSq(p.x,p.z,ally.x,ally.z)<=128L*128L)friends++;
        int foes=PatrolManager.hostileCompanyCount(server,ClaimEvents.npcOwnerId(own.name),p.dimension,p.x,p.z);
        boolean home=false;
        for(Territory t:own.territories)if(t.claimed&&p.dimension.equals(t.dimension)&&distSq(p.x,p.z,t.x,t.z)<=192L*192L)home=true;
        int result=p.veterans.rollBonus(key,foes,friends,home);
        for(NpcPatrol ally:own.patrols)if(ally!=p&&ally.strength>0&&p.dimension.equals(ally.dimension)&&distSq(p.x,p.z,ally.x,ally.z)<=128L*128L){
            int rally=ally.veterans.rally(key);if(rally>0){result+=rally;break;}
        }
        return result;
    }
    /** The final capital is NOT transferred. The conquered polity retains its
     * actual territory, culture, regiments, equipment and money. A stable UUID
     * feudal link changes political authority only; no phantom loot/guards. */
    private static boolean vassalizeLastCapital(MinecraftServer server,State s,
            Kingdom conqueror,Kingdom subject,Territory capital,NpcPatrol victor) {
        if(!finalCapitalCandidate(conqueror,subject,capital)
            ||!capital.claimed||!enemies(server,conqueror,subject)
            ||victor==null||victor.strength<=0)return false;
        ResourceLocation dim=ResourceLocation.tryParse(capital.dimension);
        if(dim==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null||!ClaimEvents.npcHoldingExists(level,
            new BlockPos(capital.x,capital.y,capital.z),subject.name))return false;
        String oldId=subject.kingdomId.toString();
        String newId=conqueror.kingdomId.toString();
        long now=simulationNow(server);
        subject.overlordId=newId;
        subject.vassalizedAt=now;
        subject.lastTributeCycleAt=now;
        subject.lastMilitaryObligationAt=-1;
        subject.vassalTributePercent=VassalagePolicy.BASE_TRIBUTE_PERCENT;
        subject.missedTributeCycles=0;
        subject.feudalLoyalty=60;subject.independencePressure=0;
        subject.lastTributePaid=0;subject.lastAutonomyCycleAt=now;
        subject.lastFeudalPetitionAt=-1;subject.counterOfferedAt=-1;
        subject.pendingIndependenceCounter=0;subject.feudalPetitionRefusals=0;
        subject.counterOfferLiegeId="";
        // If the defeated one-hold kingdom once had subjects of its own, the
        // liege inherits those one-hop obligations. Never create nested chains.
        int inherited=0;
        for(Kingdom other:s.kingdoms.values())if(other!=subject&&other!=conqueror
            &&oldId.equals(other.overlordId)){
            other.overlordId=newId;
            other.vassalizedAt=now;
            other.lastTributeCycleAt=now;
            other.lastMilitaryObligationAt=-1;
            // The graph changed without a separate capital siege. Emit this
            // actual successor transaction so the chronological integrity
            // audit does not misinterpret later legitimate tribute as theft.
            KingdomSimulationDebugger.decision(server,"VASSAL_OVERLORD_SUCCESSION",other,
                "formerOverlord",subject.name,"newOverlord",conqueror.name,
                "oldLiegeId",oldId,"newLiegeId",newId,
                "actualTroopsMinted",0,"emeraldsTransferred",0,
                "capitalTransferred",false);
            record(other,"FEUDAL Overlord succession: "+subject.name+
                " was defeated; now a subject of "+conqueror.name);
            inherited++;
        }
        capital.garrisonSoldiers=0;
        capital.garrisonRoster.clear();
        capital.npcSiegeAttacker="";
        capital.npcSiegeProgress=0;
        clearGarrisonEntities(level,garrisonKey(subject,capital));
        // End all defeated subject's current independent wars so it can
        // recover and comply rather than repeatedly attacking its new liege.
        String subjectKey="npc:"+subject.name.toLowerCase(Locale.ROOT);
        for(Kingdom third:s.kingdoms.values())if(third!=subject){
            String otherKey="npc:"+third.name.toLowerCase(Locale.ROOT);
            if(DiplomacyManager.isAtWar(server,subjectKey,otherKey))
                DiplomacyManager.makePeace(server,subjectKey,otherKey,
                    2L*VassalagePolicy.TRIBUTE_CYCLE_TICKS);
        }
        // Relations/targeting may change for every inherited sibling and the
        // defeated realm. Apply native HYW relation changes immediately.
        DiplomacyManager.refreshFeudalRelations(server);
        subject.campaignObjectives.clear();
        subject.nationalObjectives.clear();
        subject.campaignTarget="";
        subject.opportunityTarget="";
        subject.grandPosture="STRATEGIC RECOVERY";
        for(NpcPatrol p:subject.patrols)if(p.strength>0&&!p.deployed
            &&!engaged(server,s,p)){
            p.objectiveKey="";
            setMilitaryOrder(s,p,"RETURN",capital.x,capital.z);
        }
        KingdomSimulationDebugger.decision(server,"VASSALIZATION_APPLIED",conqueror,
            "subject",subject.name,"capital",capital.name,
            "cycle",now/VassalagePolicy.TRIBUTE_CYCLE_TICKS,
            "subjectHoldings",subject.territories.size(),
            "subjectTreasury",subject.treasury,
            "subjectFieldSoldiers",mobileStrength(subject),
            "newDirectSubjects",inherited,"tributeRate",
            subject.vassalTributePercent,"capitalTransferred",false);
        WorldChronicle.publish(server,"Conquest",conqueror.name,subject.name,
            capital.dimension,capital.x,capital.z,
            subject.name+" submits to "+conqueror.name,
            "The final capital has fallen, but the conquered kingdom survives as a subject.",
            "The capital remains "+subject.name+"'s own holding. The new overlord "+
                conqueror.name+" gains tribute obligations but no free soldiers or wealth.",3);
        record(conqueror,"FEUDAL VASSALIZATION: "+subject.name+" retains its capital, "+
            "forces and treasury; "+inherited+" subordinate realm(s) succeeded");
        record(subject,"FEUDAL SUBMISSION: last capital "+capital.name+
            " defeated by "+conqueror.name+"; independent kingdom identity preserved");
        s.setDirty();
        return true;
    }

    /** Settle tribute from the actual subject kingdom economy once each 30-minute
     * strategic cycle. Both treasuries change by exactly opposite real amounts.
     * Unpaid claims are diagnostic only; never fabricate or carry phantom debt. */
    private static void vassalTributeCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom subject:s.kingdoms.values()){
            if(subject.overlordId.isBlank()||subject.lastTributeCycleAt>=now)continue;
            Kingdom master=liege(s,subject);
            if(master==null||master==subject){
                subject.overlordId="";
                subject.lastTributeCycleAt=now;
                record(subject,"FEUDAL AUTONOMY: overlord no longer exists");
                s.setDirty();
                continue;
            }
            int net=holdingIncome(subject)+activeTradeIncome(s,subject)
                -netEconomicUpkeep(subject)-foreignUpkeep(s,subject)-edictUpkeep(subject);
            int reserve=Math.max(VassalagePolicy.MIN_TREASURY_RESERVE,
                Math.min(2000,netEconomicUpkeep(subject)*2));
            var due=VassalagePolicy.tribute(net,subject.treasury,
                master.treasury,reserve,subject.vassalTributePercent);
            int beforeSubject=subject.treasury,beforeMaster=master.treasury;
            if(due.transferred()>0){
                subject.treasury=KingdomSimulationDebugger.emeraldChange(subject,
                    beforeSubject-due.transferred(),"VASSAL_TRIBUTE_DEBIT");
                master.treasury=KingdomSimulationDebugger.emeraldChange(master,
                    beforeMaster+due.transferred(),"VASSAL_TRIBUTE_CREDIT");
                subject.totalTributePaid+=due.transferred();
            }
            subject.lastTributePaid=due.transferred();
            subject.missedTributeCycles=due.unpaid()>0?
                Math.min(10000,subject.missedTributeCycles+1):0;
            subject.lastTributeCycleAt=now;
            KingdomSimulationDebugger.decision(server,"VASSAL_TRIBUTE_SETTLEMENT",subject,
                "overlord",master.name,"netSurplus",net,"due",due.calculated(),
                "paid",due.transferred(),"unpaid",due.unpaid(),
                "subjectTreasuryBefore",beforeSubject,
                "subjectTreasuryAfter",subject.treasury,
                "overlordTreasuryBefore",beforeMaster,
                "overlordTreasuryAfter",master.treasury,
                "protectedReserve",reserve,"reason",due.reason());
            if(due.transferred()>0) {
                record(subject,"FEUDAL TRIBUTE: -"+due.transferred()+
                    " actual emeralds to overlord "+master.name+
                    " (net "+net+", due "+due.calculated()+")");
                record(master,"FEUDAL TRIBUTE: +"+due.transferred()+
                    " emeralds paid from "+subject.name+" kingdom treasury");
            }
            s.setDirty();
        }
    }

    /**
     * Feudal autonomy uses saved grievances, real relationships, soldiers and
     * budgets. An independent outcome preserves all original claims, rosters,
     * kingdom IDs and treasury totals; only feudal authority changes.
     */
    private static void vassalAutonomyCycle(MinecraftServer server,State state) {
        long now=simulationNow(server);
        for(Kingdom subject:state.kingdoms.values()) {
            if(!subject.ai||subject.overlordId.isBlank()||subject.lastAutonomyCycleAt>=now)
                continue;
            Kingdom master=liege(state,subject);
            if(master==null||master==subject)continue;
            String sk="npc:"+subject.name.toLowerCase(Locale.ROOT);
            String mk="npc:"+master.name.toLowerCase(Locale.ROOT);
            boolean threatened=false,protectedByMaster=false;
            for(Kingdom enemy:state.kingdoms.values())if(enemy!=subject&&enemy!=master) {
                String ek="npc:"+enemy.name.toLowerCase(Locale.ROOT);
                if(DiplomacyManager.isAtWar(server,sk,ek)){
                    threatened=true;
                    if(DiplomacyManager.isAtWar(server,mk,ek))
                        protectedByMaster=true;
                }
            }
            int net=holdingIncome(subject)+activeTradeIncome(state,subject)
                -netEconomicUpkeep(subject)-foreignUpkeep(state,subject)-edictUpkeep(subject);
            int oldLoyalty=subject.feudalLoyalty;
            int age=subject.vassalizedAt<0?12:
                (int)Math.max(0,Math.min(100000,(now-subject.vassalizedAt)/
                    VassalagePolicy.TRIBUTE_CYCLE_TICKS));
            var facts=new VassalagePolicy.AutonomyFacts(
                subject.feudalLoyalty,subject.independencePressure,
                DiplomacyManager.score(server,sk,mk),mobileStrength(subject),
                mobileStrength(master),subject.treasury,master.treasury,net,
                subject.lastTributePaid,threatened&&protectedByMaster,
                threatened&&!protectedByMaster,age);
            var review=VassalagePolicy.reviewAutonomy(facts);
            subject.feudalLoyalty=review.loyalty();
            subject.independencePressure=review.pressure();
            subject.lastAutonomyCycleAt=now;
            KingdomSimulationDebugger.decision(server,"VASSAL_LOYALTY_REVIEW",subject,
                "overlord",master.name,"cycle",now/VassalagePolicy.TRIBUTE_CYCLE_TICKS,
                "loyaltyBefore",oldLoyalty,"loyaltyAfter",review.loyalty(),
                "loyaltyChange",review.loyaltyChange(),
                "independencePressure",review.pressure(),
                "ageCycles",age,"subjectsSoldiers",facts.subjectSoldiers(),
                "liegeSoldiers",facts.liegeSoldiers(),
                "relation",facts.relations(),"subjectTreasury",subject.treasury,
                "liegeTreasury",master.treasury,"protection",protectedByMaster,
                "threatened",threatened,"netSurplus",net,
                "eligiblePetition",review.mayNegotiate(),
                "eligibleRebellion",review.mayRebel(),"cause",review.cause());
            int liegeOtherWars=0,nearbyLiegeSoldiers=0;
            for(Kingdom rival:state.kingdoms.values())if(rival!=master&&rival!=subject){
                if(DiplomacyManager.isAtWar(server,mk,
                    "npc:"+rival.name.toLowerCase(Locale.ROOT)))liegeOtherWars++;
            }
            // Existing virtual company locations: no chunk loads, no troops
            // materialized. Evenly matched armies are less safe to rebel if
            // the overlord already has a field army beside the subject's seat.
            if(!subject.territories.isEmpty()){
                Territory seat=subject.territories.get(0);
                for(NpcPatrol company:master.patrols)
                    if(company.strength>0&&company.dimension.equals(seat.dimension)&&
                        distSq(company.x,company.z,seat.x,seat.z)<=2048L*2048L)
                        nearbyLiegeSoldiers+=company.strength;
            }
            var political=new FeudalDiplomacyPolicy.Situation(
                subject.treasury,master.treasury,facts.subjectSoldiers(),
                facts.liegeSoldiers(),nearbyLiegeSoldiers,
                (int)subject.territories.stream().filter(t->t.claimed).count(),
                net,subject.lastTributePaid,review.loyalty(),review.pressure(),
                liegeOtherWars,threatened,subject.personality,subject.strategicFocus);
            long petitionCooldown=(long)FeudalDiplomacyPolicy.PETITION_COOLDOWN_CYCLES*
                VassalagePolicy.TRIBUTE_CYCLE_TICKS;
            boolean petitionCooling=subject.lastFeudalPetitionAt>=0&&
                now-subject.lastFeudalPetitionAt<petitionCooldown;
            boolean counterActive=subject.pendingIndependenceCounter>0&&
                subject.counterOfferLiegeId.equals(master.kingdomId.toString())&&
                subject.counterOfferedAt>=0&&now-subject.counterOfferedAt<=
                    (long)FeudalDiplomacyPolicy.COUNTER_VALID_CYCLES*
                    VassalagePolicy.TRIBUTE_CYCLE_TICKS;
            if(!counterActive&&subject.pendingIndependenceCounter>0){
                subject.pendingIndependenceCounter=0;
                subject.counterOfferLiegeId="";
                subject.counterOfferedAt=-1;
            }
            var strategy=FeudalDiplomacyPolicy.strategy(political,review,
                petitionCooling,counterActive);
            KingdomSimulationDebugger.decision(server,"VASSAL_POLITICAL_STRATEGY",subject,
                "overlord",master.name,"action",strategy.action().name(),
                "opportunityScore",strategy.rebellionOpportunity(),
                "opportunityThreshold",strategy.rebellionThreshold(),
                "overlordOtherWars",liegeOtherWars,
                "overlordNearbySoldiers",nearbyLiegeSoldiers,
                "petitionCooldown",petitionCooling,
                "counterPending",counterActive,
                "nationalFocus",subject.strategicFocus,"reason",strategy.reason());
            int negotiatedPrice=-1;
            if(strategy.action()==FeudalDiplomacyPolicy.Action.PETITION){
                if(counterActive){
                    // A counteroffer is an actual saved, delayed transaction;
                    // accepting it requires an affordable price next cycle.
                    if(now>subject.counterOfferedAt){
                        int counter=subject.pendingIndependenceCounter;
                        subject.pendingIndependenceCounter=0;
                        subject.counterOfferedAt=-1;
                        subject.counterOfferLiegeId="";
                        if(FeudalDiplomacyPolicy.acceptCounter(political,counter)&&
                            master.treasury<=1_000_000-counter){
                            negotiatedPrice=counter;
                            KingdomSimulationDebugger.decision(server,
                                "VASSAL_COUNTEROFFER_ACCEPTED",subject,
                                "overlord",master.name,"acceptedPrice",counter);
                        }else{
                            subject.independencePressure=Math.min(100,
                                subject.independencePressure+2);
                            KingdomSimulationDebugger.decision(server,
                                "VASSAL_COUNTEROFFER_DECLINED",subject,
                                "overlord",master.name,"askedPrice",counter,
                                "subjectAffordableLimit",FeudalDiplomacyPolicy.affordable(political));
                        }
                    }
                }else if(review.mayNegotiate()&&!petitionCooling){
                    int offer=review.proposedBuyout();
                    var answer=FeudalDiplomacyPolicy.assessOffer(political,offer);
                    subject.lastFeudalPetitionAt=now;
                    KingdomSimulationDebugger.decision(server,"VASSAL_INDEPENDENCE_PETITION",
                        subject,"overlord",master.name,"offer",offer,
                        "answer",answer.answer().name(),"counter",answer.counterPrice(),
                        "affordableLimit",answer.subjectAffordableLimit(),
                        "reason",answer.reason());
                    if(answer.answer()==FeudalDiplomacyPolicy.Answer.ACCEPT){
                        negotiatedPrice=answer.requestedPrice();
                    }else if(answer.answer()==FeudalDiplomacyPolicy.Answer.COUNTER){
                        subject.pendingIndependenceCounter=answer.counterPrice();
                        subject.counterOfferedAt=now;
                        subject.counterOfferLiegeId=master.kingdomId.toString();
                        KingdomSimulationDebugger.decision(server,
                            "VASSAL_INDEPENDENCE_COUNTEROFFER",master,
                            "subject",subject.name,"requestedPrice",offer,
                            "counterPrice",answer.counterPrice(),
                            "emeraldsTransferred",0);
                        record(subject,"FEUDAL NEGOTIATION: "+master.name+
                            " counters "+offer+" emeralds with "+answer.counterPrice()+
                            "; no payment before acceptance");
                    }else{
                        subject.feudalPetitionRefusals=Math.min(10000,
                            subject.feudalPetitionRefusals+1);
                        subject.independencePressure=Math.min(100,
                            subject.independencePressure+3);
                        subject.feudalLoyalty=Math.max(0,subject.feudalLoyalty-1);
                        KingdomSimulationDebugger.decision(server,
                            "VASSAL_INDEPENDENCE_REFUSED",master,
                            "subject",subject.name,"offer",offer,
                            "refusals",subject.feudalPetitionRefusals,
                            "emeraldsTransferred",0);
                        record(subject,"FEUDAL PETITION REFUSED: "+master.name+
                            " declined "+offer+" emeralds; no money changed hands");
                    }
                }
            }
            if(negotiatedPrice>=0){
                int price=negotiatedPrice;
                // Re-check the saved money at settlement, not at proposal.
                if(price>0){
                    if(subject.treasury<FeudalDiplomacyPolicy.SETTLEMENT_RESERVE+price
                        ||master.treasury>1_000_000-price)continue;
                    subject.treasury=KingdomSimulationDebugger.emeraldChange(subject,
                        subject.treasury-price,"VASSAL_RELEASE_BUYOUT_DEBIT");
                    master.treasury=KingdomSimulationDebugger.emeraldChange(master,
                        master.treasury+price,"VASSAL_RELEASE_BUYOUT_CREDIT");
                }
                subject.pendingIndependenceCounter=0;
                subject.counterOfferedAt=-1;
                subject.counterOfferLiegeId="";
                subject.overlordId="";
                // A real diplomatic release cannot be reversed by an instant
                // border-war declaration after the subject pays its buyout.
                // The former liege formally recognizes this independence for
                // a bounded, symmetric recovery period. Claims, old opinions
                // and the right to wage a later lawful war all survive.
                long recognitionTruce=(long)VassalagePolicy.RECOGNIZED_INDEPENDENCE_TRUCE_CYCLES*
                    VassalagePolicy.TRIBUTE_CYCLE_TICKS;
                DiplomacyManager.makePeace(server,sk,mk,recognitionTruce);
                subject.peaceUntil.put(lower(master),now+recognitionTruce);
                master.peaceUntil.put(lower(subject),now+recognitionTruce);
                DiplomacyManager.refreshFeudalRelations(server);
                subject.vassalTributePercent=0;
                subject.independencePressure=0;
                KingdomSimulationDebugger.decision(server,
                    "VASSAL_INDEPENDENCE_NEGOTIATED",subject,"formerOverlord",master.name,
                    "cycle",now/VassalagePolicy.TRIBUTE_CYCLE_TICKS,
                    "buyoutDebited",price,"buyoutCredited",price,
                    "recognitionTruceCycles",VassalagePolicy.RECOGNIZED_INDEPENDENCE_TRUCE_CYCLES,
                    "capitalTransferred",false,"reason",review.cause());
                WorldChronicle.publish(server,"Diplomacy",subject.name,master.name,
                    subject.territories.isEmpty()?"minecraft:overworld":
                        subject.territories.get(0).dimension,
                    subject.territories.isEmpty()?0:subject.territories.get(0).x,
                    subject.territories.isEmpty()?0:subject.territories.get(0).z,
                    subject.name+" regains independence",
                    "A feudal dependency has ended through negotiated release.",
                    "The kingdom preserves its holdings and forces; "+price+
                        " real emeralds were paid as compensation.",3);
                record(subject,"FEUDAL INDEPENDENCE: negotiated release from "+
                    master.name+" for "+price+" existing emeralds; bilateral recognition truce "+
                    VassalagePolicy.RECOGNIZED_INDEPENDENCE_TRUCE_CYCLES+" cycles");
                record(master,"FEUDAL RELEASE: "+subject.name+
                    " recognized independent; received "+price+
                    " emeralds; no reconquest war for "+
                    VassalagePolicy.RECOGNIZED_INDEPENDENCE_TRUCE_CYCLES+" cycles");
                state.setDirty();
            }else if(strategy.action()==FeudalDiplomacyPolicy.Action.REBEL&&review.mayRebel()){
                subject.pendingIndependenceCounter=0;
                subject.counterOfferedAt=-1;
                subject.counterOfferLiegeId="";
                // This is an explicit revolutionary declaration, not an
                // ordinary subject war. Do not leave a broken relationship if
                // the diplomacy transaction fails for any reason.
                String former=subject.overlordId;
                subject.overlordId="";
                boolean declared=DiplomacyManager.declareWar(server,sk,mk,true);
                if(!declared){
                    subject.overlordId=former;
                    state.setDirty();
                    continue;
                }
                subject.vassalTributePercent=0;
                subject.independencePressure=0;
                DiplomacyManager.refreshFeudalRelations(server);
                KingdomSimulationDebugger.decision(server,"VASSAL_REBELLION_DECLARED",
                    subject,"formerOverlord",master.name,
                    "cycle",now/VassalagePolicy.TRIBUTE_CYCLE_TICKS,
                    "subjectSoldiers",facts.subjectSoldiers(),
                    "overlordSoldiers",facts.liegeSoldiers(),
                    "actualTroopsMinted",0,"capitalTransferred",false,
                    "reason",review.cause());
                record(subject,"FEUDAL REBELLION: independence war against "+master.name);
                record(master,"FEUDAL REBELLION: "+subject.name+
                    " declared independence and war");
                state.setDirty();
            }else state.setDirty();
        }
    }

    /** Feudal obligations are reciprocal *defense*, not a blank cheque for
     * offensive wars. The saved initial war aggressor determines who was
     * attacked; neither direction bypasses actual treaties, truce gates or
     * mint-safe troop/treasury systems. A subject is never ordered into an
     * offensive war its liege initiated. */
    private static void vassalProtectionCycle(MinecraftServer server,State s) {
        long now=simulationNow(server);
        for(Kingdom subject:s.kingdoms.values()) {
            Kingdom master=liege(s,subject);
            if(master==null||master==subject)continue;
            if(subject.lastMilitaryObligationAt>=0&&now-subject.lastMilitaryObligationAt<
                4L*VassalagePolicy.TRIBUTE_CYCLE_TICKS)continue;
            String sk="npc:"+subject.name.toLowerCase(Locale.ROOT);
            String mk="npc:"+master.name.toLowerCase(Locale.ROOT);
            boolean attempted=false;
            // Original obligation: the overlord protects a subject actually
            // attacked by a foreign kingdom (not a war the subject started).
            for(Kingdom threat:s.kingdoms.values())if(threat!=subject&&threat!=master) {
                String tk="npc:"+threat.name.toLowerCase(Locale.ROOT);
                // A liege cannot lawfully declare war against its own direct
                // subject to protect another subject. Do not consume a retry
                // cooldown on an impossible internal feudal intervention.
                if(threat.overlordId.equals(master.kingdomId.toString()))continue;
                if(!DiplomacyManager.isAtWar(server,sk,tk)
                    ||!DiplomacyManager.initiatedWar(server,tk,sk)
                    ||DiplomacyManager.isAtWar(server,mk,tk))continue;
                boolean joined=DiplomacyManager.declareWar(server,mk,tk,false);
                subject.lastMilitaryObligationAt=now;
                KingdomSimulationDebugger.decision(server,"VASSAL_PROTECTION_CALL",master,
                    "subject",subject.name,"threat",threat.name,
                    "joinedWar",joined,"actualTroopsMinted",0);
                if(joined){
                    record(master,"FEUDAL PROTECTION: joined war against "+
                        threat.name+" to defend subject "+subject.name);
                    record(subject,"FEUDAL PROTECTION: overlord "+master.name+
                        " entered defensive war against "+threat.name);
                }
                attempted=true;
                s.setDirty();
                break;
            }
            if(attempted)continue;
            // Reciprocal obligation: a subject may defend its overlord only
            // when a third party started the war against that overlord.
            // Both diplomacy's lawful treaty gate and the four-cycle cooldown
            // apply; we never transfer or manufacture soldiers or emeralds.
            for(Kingdom threat:s.kingdoms.values())if(threat!=subject&&threat!=master) {
                String tk="npc:"+threat.name.toLowerCase(Locale.ROOT);
                // Avoid dragging sibling subjects into each other's wars
                // under a shared overlord; this is not a foreign invasion.
                if(threat.overlordId.equals(master.kingdomId.toString()))continue;
                if(!DiplomacyManager.isAtWar(server,mk,tk)
                    ||!DiplomacyManager.initiatedWar(server,tk,mk)
                    ||DiplomacyManager.isAtWar(server,sk,tk))continue;
                boolean joined=DiplomacyManager.declareWar(server,sk,tk,false);
                subject.lastMilitaryObligationAt=now;
                KingdomSimulationDebugger.decision(server,"VASSAL_SUBJECT_DEFENSE_CALL",subject,
                    "overlord",master.name,"threat",threat.name,
                    "joinedWar",joined,"actualTroopsMinted",0);
                if(joined){
                    record(subject,"FEUDAL OBLIGATION: joined war against "+
                        threat.name+" to defend overlord "+master.name);
                    record(master,"FEUDAL OBLIGATION: subject "+subject.name+
                        " joined defensive war against "+threat.name);
                }
                s.setDirty();
                break;
            }
        }
    }

    /**
     * An invading army may annex, extract real wealth, destroy a hostile outpost,
     * in return for a temporary reward or strategic denial. Rank by actual
     * wartime mobility and economic state, not outcome quotas. Capitals remain
     * reserved for the later vassal phase.
     */
    private static ConquestOutcomePolicy.Outcome resolveConquest(MinecraftServer server,
            State s,Kingdom attacker,Kingdom defender,Territory holding,NpcPatrol victor) {
        if(feudalAligned(attacker,defender)||!holding.claimed)return null; // No intra-feudal conquest or stale-site rewards.
        int currentIncome=holdingIncome(attacker),currentAdmin=administrativeUpkeep(attacker);
        int raw=rawHoldingIncome(attacker)+holding.infrastructure.effect("income");
        int newIncome=percent(raw,mod(attacker,"income"))*
            (edict(attacker,NpcEdicts.Policy.MARTIAL_LAW)?85:100)/100+6;
        int held=0,developed=0;
        for(Territory own:attacker.territories)if(own.claimed){
            held++;developed+=Math.max(0,own.sizeChunks-3);
        }
        int admin=HoldingInfrastructure.administration(
            NpcKingdomStability.administration(held+1,
                developed+Math.max(0,holding.sizeChunks-3),newIncome),
            infrastructureEffect(attacker,"adminPercent")
                +holding.infrastructure.effect("adminPercent"));
        // Estimate uses the current real budget formulas, not an extra income
        // bonus. Occupation roster soldiers are physically transferred, not minted.
        int annexNet=newIncome-currentIncome-(admin-currentAdmin)
            -holding.infrastructure.maintenance()-Math.max(1,percent(4,mod(attacker,"upkeep")));
        int currentNet=holdingIncome(attacker)+activeTradeIncome(s,attacker)
            -netEconomicUpkeep(attacker)-foreignUpkeep(s,attacker)-edictUpkeep(attacker);
        long nearest=Long.MAX_VALUE;
        for(Territory own:attacker.territories)if(own.claimed
            &&own.dimension.equals(holding.dimension))
            nearest=Math.min(nearest,distSq(own.x,own.z,holding.x,holding.z));
        int blocks=nearest==Long.MAX_VALUE?100000:(int)Math.min(100000,Math.sqrt(nearest));
        int investment=0;
        for(HoldingInfrastructure.Building building:holding.infrastructure.buildings())
            investment+=building.tier()==1?200:building.tier()==2?880:2730;
        int attackerForce=mobileStrength(attacker),defenderForce=mobileStrength(defender);
        int nearbyEnemy=hostileStrengthNear(server,s,attacker,
            holding.dimension,holding.x,holding.z,512L*512L);
        int nearbyVictors=0;
        for(NpcPatrol p:attacker.patrols)if(p.strength>0
            &&p.dimension.equals(holding.dimension)
            &&distSq(p.x,p.z,holding.x,holding.z)<=192L*192L)
            nearbyVictors+=p.strength;
        // Local productive infrastructure influences how much of the shared
        // national treasury is exposed to an enemy raid. Economic assets, not
        // a fabricated local treasury, determine the upper bound.
        int localIncome=holding.infrastructure.effect("income");
        int premium=0;
        for(HoldingInfrastructure.Building building:holding.infrastructure.buildings()){
            if(building.category()==HoldingInfrastructure.Category.ADMIN
                &&building.tier()>=2&&"treasury".equals(building.charter()))
                premium+=building.tier()==3?75:45;
            if(building.category()==HoldingInfrastructure.Category.MARKET
                &&building.tier()>=2)
                premium+=building.tier()==3?40:25;
            if(building.category()==HoldingInfrastructure.Category.FARMS
                &&building.tier()>=2&&"tenants".equals(building.charter()))
                premium+=building.tier()==3?25:15;
        }
        int loot=ConquestOutcomePolicy.sackLoot(defender.treasury,localIncome,
            rawHoldingIncome(defender),holding.infrastructure.buildings().size(),
            premium,mod(attacker,"loot"));

        // A first conquest is naturally far from the capital. Determine if
        // actual reinforcements can arrive before an enemy counterattack,
        // rather than penalizing remote territory by distance alone.
        int supportMinutes=999,enemyResponseMinutes=999;
        int withdrawingNearby=0;
        for(NpcPatrol p:attacker.patrols)if(p.strength>0
            &&holding.dimension.equals(p.dimension)){
            long d=distSq(p.x,p.z,holding.x,holding.z);
            boolean returning="WITHDRAW".equals(p.order)||"RETURN".equals(p.order)
                ||"REORGANIZE".equals(p.order)||p.battlefieldRetreating;
            if(d<=512L*512L&&returning)withdrawingNearby+=p.strength;
            if(p!=victor&&!returning&&p.disorganizedStacks==0
                &&d>192L*192L)
                supportMinutes=Math.min(supportMinutes,(int)Math.ceil(
                    arrivalMinutes(p.x,p.z,holding.x,holding.z)));
        }
        for(NpcPatrol p:defender.patrols)if(p.strength>0
            &&holding.dimension.equals(p.dimension))
            enemyResponseMinutes=Math.min(enemyResponseMinutes,(int)Math.ceil(
                arrivalMinutes(p.x,p.z,holding.x,holding.z)));

        boolean recoveryPosture=!"OFFENSIVE WAR".equals(attacker.grandPosture);
        // Mirror the already implemented diplomacy peace preconditions: when
        // roughly matched armies are both exhausted, a peace is plausible
        // even if an old operational posture still says OFFENSIVE WAR.
        boolean stalemate=attackerForce*3>=defenderForce*2
            &&defenderForce*3>=attackerForce*2;
        boolean fatigueSettlement=(attacker.warWeariness>=55+pref(attacker,"peace")
                &&defender.warWeariness>=40+pref(defender,"peace"))
            ||(defender.warWeariness>=55+pref(defender,"peace")
                &&attacker.warWeariness>=40+pref(attacker,"peace"));
        boolean peaceLikely=stalemate&&fatigueSettlement;
        boolean projectedWithdrawal=recoveryPosture||attacker.warWeariness>=68
            ||peaceLikely||withdrawingNearby>=Math.max(6,nearbyVictors/2);
        // Count real future noncapital targets that this holding opens. An
        // inaccessible capital is never counted as a follow-on offensive.
        int improvedFrontierTargets=0;
        for(Kingdom enemy:s.kingdoms.values())if(enemy!=attacker&&enemies(server,attacker,enemy))
            for(int i=1;i<enemy.territories.size();i++){
                Territory target=enemy.territories.get(i);
                if(target==holding||!target.claimed
                    ||!target.dimension.equals(holding.dimension))continue;
                long newDistance=distSq(holding.x,holding.z,target.x,target.z);
                if(newDistance>2048L*2048L)continue;
                long oldDistance=Long.MAX_VALUE;
                for(Territory home:attacker.territories)if(home.claimed
                    &&home.dimension.equals(target.dimension))
                    oldDistance=Math.min(oldDistance,distSq(home.x,home.z,target.x,target.z));
                if(oldDistance!=Long.MAX_VALUE&&Math.sqrt(oldDistance)
                    -Math.sqrt(newDistance)>=512.0)improvedFrontierTargets++;
            }
        boolean continuingOffensive=!projectedWithdrawal
            &&improvedFrontierTargets>0
            &&nearbyVictors>=Math.max(5,nearbyEnemy);
        boolean sackRecovery=ConquestOutcomePolicy.sackCooldownActive(
            simulationNow(server),holding.lastSackedAt);
        var facts=new ConquestOutcomePolicy.Facts(annexNet,currentNet,attacker.treasury,
            localIncome,investment,blocks,nearbyEnemy,nearbyVictors,attackerForce,
            defenderForce,loot,ancestral(attacker,holding),pref(attacker,"risk"),
            pref(attacker,"opportunity"),pref(attacker,"reclaim"),true,
            improvedFrontierTargets,supportMinutes,enemyResponseMinutes,
            projectedWithdrawal,continuingOffensive,localDeploymentCap(holding),
            holding.infrastructure.effect("growthMilli"));
        var choices=ConquestOutcomePolicy.rank(facts,!sackRecovery);
        KingdomSimulationDebugger.decision(server,"CONQUEST_OUTCOME_EVALUATION",attacker,
            "hold",holding.name,"dimension",holding.dimension,"x",holding.x,"z",holding.z,
            "cycle",simulationNow(server)/36000L,
            "defender",defender.name,"distanceToOtherHold",blocks,
            "annexEstimatedNetPerCycle",annexNet,"currentNetPerCycle",currentNet,
            "defenderTreasury",defender.treasury,"availableSackLoot",loot,
            "infrastructureInvestment",investment,"nearbyHostileSoldiers",nearbyEnemy,
            "improvedFrontierTargets",improvedFrontierTargets,"sackRecoveryActive",sackRecovery,
            "nearestFriendlySupportMinutes",supportMinutes,
            "nearestEnemyResponseMinutes",enemyResponseMinutes,
            "warWeariness",attacker.warWeariness,"defenderWeariness",defender.warWeariness,
            "peaceLikely",peaceLikely,"grandPosture",attacker.grandPosture,
            "retreatingSoldiersNearby",withdrawingNearby,
            "projectedWithdrawal",projectedWithdrawal,"continuingOffensive",continuingOffensive,
            "lootPremiumPercent",premium,"deniedCompanySlots",localDeploymentCap(holding),
            "choices",choices.stream().map(c->java.util.Map.of(
                "choice",c.outcome().name(),"score",c.value(),"reason",c.why())).toList());
        // Claim changes are transactional. If a raze cannot safely delete the
        // saved claim, the next ranked outcome is tried instead.
        for(var ranked:choices){
            int attackerTreasuryBefore=attacker.treasury;
            int defenderTreasuryBefore=defender.treasury;
            int defenderHoldingsBefore=defender.territories.size();
            boolean success=switch(ranked.outcome()){
                case ANNEX -> capture(server,s,attacker,defender,holding,victor);
                case SACK -> sackHolding(server,s,attacker,defender,holding,victor,loot);
                case RAZE -> razeHolding(server,s,attacker,defender,holding,victor);
            };
            if(!success)continue;
            KingdomSimulationDebugger.decision(server,"CONQUEST_OUTCOME_APPLIED",attacker,
                "hold",holding.name,"dimension",holding.dimension,"x",holding.x,"z",holding.z,
                "cycle",simulationNow(server)/36000L,"defender",defender.name,
                "outcome",ranked.outcome().name(),"utility",ranked.value(),
                "attackerTreasuryDelta",attacker.treasury-attackerTreasuryBefore,
                "defenderTreasuryDelta",defender.treasury-defenderTreasuryBefore,
                "defenderHoldingDelta",defender.territories.size()-defenderHoldingsBefore,
                "recipient",ranked.outcome()==ConquestOutcomePolicy.Outcome.ANNEX
                    ?attacker.name:ranked.outcome()==ConquestOutcomePolicy.Outcome.SACK
                        ?defender.name:"NONE",
                "reason",ranked.why());
            return ranked.outcome();
        }
        KingdomSimulationDebugger.decision(server,"CONQUEST_OUTCOME_FAILED",attacker,
            "hold",holding.name,"reason","No claim-safe victory action could be committed");
        return null;
    }

    /** Assign hostile field companies' old home indices after the actual
     * ownership transaction is accepted by the saved claim system. */
    private static void removeLostHolding(Kingdom defeated,Territory holding,int oldIndex){
        defeated.territories.remove(oldIndex);
        for(NpcPatrol p:new ArrayList<>(defeated.patrols)){
            if(p.home==oldIndex){
                if(!defeated.territories.isEmpty()){p.home=0;chooseTarget(defeated,p);}
                else defeated.patrols.remove(p);
            }else if(p.home>oldIndex)p.home--;
        }
    }

    private static void clearOldHoldingGuards(MinecraftServer server,Kingdom old,Territory t){
        ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
        if(dim==null)return;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level!=null)clearGarrisonEntities(level,garrisonKey(old,t));
    }

    private static void outcomeWeariness(MinecraftServer server,Kingdom defender,
            String name,int holdingsBefore,boolean destroyed){
        defender.warWeariness=Math.min(100,defender.warWeariness+
            fatigue(defender,holdingLossWeariness(holdingsBefore)*(destroyed?1.0:0.25)));
        defender.lastWearinessEvent=(destroyed?"Holding razed: ":"Holding sacked: ")+name;
        record(defender,"MILITARY "+defender.lastWearinessEvent+
            "; war weariness now "+defender.warWeariness);
    }

    /** Loot is strictly a treasury DEBIT/CREDIT; there is no loot minting.
     * One real infrastructure investment suffers direct repair/rebuild cost. */
    private static boolean sackHolding(MinecraftServer server,State s,Kingdom attacker,
            Kingdom defender,Territory hold,NpcPatrol victor,int plannedLoot){
        if(!hold.claimed || ConquestOutcomePolicy.sackCooldownActive(
            simulationNow(server),hold.lastSackedAt))return false;
        ResourceLocation ownerDim=ResourceLocation.tryParse(hold.dimension);
        if(ownerDim==null)return false;
        ServerLevel ownerLevel=server.getLevel(ResourceKey.create(Registries.DIMENSION,ownerDim));
        if(ownerLevel==null || !ClaimEvents.npcHoldingExists(ownerLevel,
            new BlockPos(hold.x,hold.y,hold.z),defender.name))return false;
        int available=Math.min(plannedLoot,Math.min(defender.treasury,
            Math.max(0,1000000-attacker.treasury)));
        HoldingInfrastructure.Building mostValuable=null;
        int biggest=Integer.MIN_VALUE;
        for(HoldingInfrastructure.Building b:hold.infrastructure.buildings()){
            if(b.category()==HoldingInfrastructure.Category.FORT
                &&!ConquestOutcomePolicy.fortDamageKeepsClaimValid(hold.sizeChunks,b.tier()))
                continue; // Physical claim size cannot exceed its remaining fort tier.
            int v=HoldingInfrastructure.effect(b,"income")*8+
                b.tier()*30+HoldingInfrastructure.effect(b,"fortification")*2;
            if(v>biggest){biggest=v;mostValuable=b;}
        }
        if(available<=0&&mostValuable==null)return false;
        if(available>0){
            defender.treasury=KingdomSimulationDebugger.emeraldChange(defender,
                defender.treasury-available,"CONQUEST_SACK_DEBIT");
            attacker.treasury=KingdomSimulationDebugger.emeraldChange(attacker,
                attacker.treasury+available,"CONQUEST_SACK_CREDIT");
        }
        String damage="none";
        if(mostValuable!=null){
            damage=mostValuable.title();
            if(mostValuable.tier()>1)
                hold.infrastructure.restore(mostValuable.category(),mostValuable.tier()-1,
                    mostValuable.tier()==2?"":mostValuable.charter());
            else hold.infrastructure.demolition(mostValuable.category());
            hold.lastInfrastructureDemolitionTick=simulationNow(server);
            hold.lastInfrastructureDemolishedCategory=mostValuable.category().name();
        }
        hold.garrisonSoldiers=0;hold.garrisonRoster.clear();
        hold.npcSiegeAttacker="";hold.npcSiegeProgress=0;
        hold.lastSackedAt=simulationNow(server);hold.lastSacker=attacker.name;
        // A raid has no occupation force, and the original political owner
        // survives. Release only the completed mission, not other campaigns.
        for(NpcPatrol p:attacker.patrols)if(p.strength>0&&p.dimension.equals(hold.dimension)
            &&distSq(p.x,p.z,hold.x,hold.z)<=192L*192L
            &&!p.deployed&&!engaged(server,s,p)){
            p.objectiveKey="";resumeTerritory(s,attacker,p);
        }
        outcomeWeariness(server,defender,hold.name,defender.territories.size(),false);
        KingdomDistinctions.record(server,"npc:"+attacker.name.toLowerCase(Locale.ROOT),"BATTLE_WIN");
        WorldChronicle.publish(server,"Conquest",attacker.name,defender.name,
            hold.dimension,hold.x,hold.z,attacker.name+" sacks "+hold.name,
            "The victors have plundered the holding and withdrawn.",
            available+" existing treasury emeralds transferred; damaged "+damage+
                "; ownership unchanged.",3);
        record(attacker,"CONQUEST SACK "+hold.name+": transferred "+available+
            " existing emeralds from "+defender.name+"; damaged "+damage+
            "; no ownership or garrison acquired");
        s.setDirty();return true;
    }

    /** Razing removes a verified NPC claim, not the physical terrain: any
     * player-built structures remain as unclaimed ruins, no chunks are loaded. */
    private static boolean razeHolding(MinecraftServer server,State s,Kingdom attacker,
            Kingdom defender,Territory hold,NpcPatrol victor){
        int index=defender.territories.indexOf(hold);
        if(index<=0||!ClaimEvents.relinquishNpcHoldingForRecovery(server,
            hold.dimension,hold.x,hold.z,defender.name,hold.name,hold.sizeChunks))
            return false;
        int before=defender.territories.size();
        clearOldHoldingGuards(server,defender,hold);
        removeLostHolding(defender,hold,index);
        outcomeWeariness(server,defender,hold.name,before,true);
        KingdomDistinctions.record(server,"npc:"+defender.name.toLowerCase(Locale.ROOT),"HOLD_LOSS");
        WorldChronicle.publish(server,"Conquest",attacker.name,defender.name,
            hold.dimension,hold.x,hold.z,attacker.name+" razes "+hold.name,
            "The holding has been extinguished and its claim abandoned.",
            "No minted loot, no automatic land ownership and no terrain edits; historical structures remain as ruins.",3);
        record(attacker,"CONQUEST RAZE "+hold.name+": destroyed enemy claim and all its invested infrastructure without annexation or free loot");
        record(defender,"MILITARY Lost "+hold.name+" to a destructive siege by "+attacker.name);
        invalidateGeopoliticalGeometry();s.setDirty();return true;
    }

    /** Result of one server-validated player siege choice. Never a UI-only reward. */
    record PlayerConquestResult(boolean applied,String message) {}
    private static PlayerConquestResult playerConquestRejected(String reason){
        return new PlayerConquestResult(false,reason);
    }
    private static String playerConquestTargetKey(Territory holding){
        return holding.dimension+":"+holding.x+":"+holding.y+":"+holding.z;
    }
    private static int playerConquestLoot(Kingdom defender,Territory holding) {
        int premium=0;
        for(HoldingInfrastructure.Building building:holding.infrastructure.buildings()) {
            if(building.category()==HoldingInfrastructure.Category.ADMIN
                &&building.tier()>=2&&"treasury".equals(building.charter()))
                premium+=building.tier()==3?75:45;
            if(building.category()==HoldingInfrastructure.Category.MARKET
                &&building.tier()>=2)
                premium+=building.tier()==3?40:25;
            if(building.category()==HoldingInfrastructure.Category.FARMS
                &&building.tier()>=2&&"tenants".equals(building.charter()))
                premium+=building.tier()==3?25:15;
        }
        return ConquestOutcomePolicy.sackLoot(defender.treasury,
            holding.infrastructure.effect("income"),rawHoldingIncome(defender),
            holding.infrastructure.buildings().size(),premium,0);
    }
    /** The same strict physical NPC claim and noncapital eligibility apply
     * before a player may stage a conquest decision after securing its core. */
    static boolean playerConquestEligible(MinecraftServer server,UUID attacker,
                                           String dimension,int x,int y,int z) {
        if(!DiplomacyManager.hasKingdom(server,attacker))return false;
        for(Kingdom defender:state(server).kingdoms.values())
            for(int i=1;i<defender.territories.size();i++){
                Territory hold=defender.territories.get(i);
                if(!hold.claimed||!hold.dimension.equals(dimension)
                    ||hold.x!=x||hold.y!=y||hold.z!=z)continue;
                ResourceLocation id=ResourceLocation.tryParse(dimension);
                if(id==null)return false;
                ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
                return level!=null&&ClaimEvents.npcHoldingExists(level,
                    new BlockPos(x,y,z),defender.name);
            }
        return false;
    }
    /** A compact, read-only preview. Real loot is recalculated at commit. */
    static java.util.Map<String,Object> playerConquestPreview(ServerPlayer player,
                                            String dimension,int x,int y,int z){
        for(Kingdom defender:state(player.server).kingdoms.values())
            for(int i=1;i<defender.territories.size();i++){
                Territory hold=defender.territories.get(i);
                if(!hold.claimed||!hold.dimension.equals(dimension)
                    ||hold.x!=x||hold.y!=y||hold.z!=z)continue;
                return java.util.Map.of(
                    "defender",defender.name,"hold",hold.name,
                    "estimatedSackLoot",ConquestOutcomePolicy.sackCooldownActive(
                        simulationNow(player.server),hold.lastSackedAt)
                        ?0:playerConquestLoot(defender,hold),
                    "infrastructureBuildings",hold.infrastructure.buildings().size(),
                    "capital",false);
            }
        return java.util.Map.of();
    }
    /**
     * Apply the winner's explicit decision to the same saved NPC claim,
     * national treasury and army home-index structures that NPC conquests use.
     * A player has no NPC-style national treasury; actual loot goes to one of
     * their kingdom's *existing* saved holding balances, never inventory or
     * a synthetic NPC kingdom. No outcome gives free garrison soldiers.
     */
    static PlayerConquestResult resolvePlayerConquest(ServerPlayer player,
            String dimension,int x,int y,int z,String requested) {
        MinecraftServer server=player.server;
        if(!DiplomacyManager.hasKingdom(server,player.getUUID()))
            return playerConquestRejected("Join a real player kingdom before taking a conquest decision.");
        ConquestOutcomePolicy.Outcome choice;
        try{choice=ConquestOutcomePolicy.Outcome.valueOf(requested);}
        catch(IllegalArgumentException error){
            return playerConquestRejected("Choose ANNEX, SACK, or RAZE.");
        }
        State state=state(server);
        Kingdom defender=null;Territory hold=null;int index=-1;
        for(Kingdom candidate:state.kingdoms.values()){
            for(int i=1;i<candidate.territories.size();i++){
                Territory c=candidate.territories.get(i);
                if(c.claimed&&c.dimension.equals(dimension)
                    &&c.x==x&&c.y==y&&c.z==z){
                    defender=candidate;hold=c;index=i;break;
                }
            }
            if(defender!=null)break;
        }
        if(defender==null||hold==null||index<=0)
            return playerConquestRejected("The enemy noncapital holding no longer exists.");
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return playerConquestRejected("The target dimension is invalid.");
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null||!ClaimEvents.npcHoldingExists(level,new BlockPos(x,y,z),defender.name))
            return playerConquestRejected("The real saved NPC claim no longer matches.");
        String playerRealm=DiplomacyManager.kingdomForOwner(server,player.getUUID());
        String site=hold.name;
        if(choice==ConquestOutcomePolicy.Outcome.ANNEX){
            if(!ClaimEvents.transferNpcHoldingToPlayer(server,dimension,x,y,z,
                    defender.name,player.getUUID(),hold.infrastructure.serialize()))
                return playerConquestRejected("Could not safely transfer the exact NPC claim to your kingdom.");
            int before=defender.territories.size();
            clearOldHoldingGuards(server,defender,hold);
            removeLostHolding(defender,hold,index);
            defender.warWeariness=Math.min(100,defender.warWeariness+
                fatigue(defender,holdingLossWeariness(before)));
            KingdomDistinctions.record(server,"npc:"+defender.name.toLowerCase(Locale.ROOT),"HOLD_LOSS");
            KingdomDistinctions.record(server,playerRealm,"HOLD_GAIN");
            record(defender,"CONQUEST Lost "+site+" to player kingdom "+playerRealm+
                "; real claim transferred, no troops or emeralds minted");
            WorldChronicle.publish(server,"Conquest",playerRealm,defender.name,dimension,x,z,
                playerRealm+" annexes "+site,
                "A player kingdom has taken control of the real saved enemy claim.",
                "Original NPC kingdom lost a holding; defending units were not transferred.",3);
            invalidateGeopoliticalGeometry();state.setDirty();
            return new PlayerConquestResult(true,"Annexed "+site+
                " as an actual player-owned holding; no troops or treasury emeralds were minted.");
        }
        if(choice==ConquestOutcomePolicy.Outcome.RAZE){
            if(!ClaimEvents.relinquishNpcHoldingForRecovery(server,dimension,x,z,
                    defender.name,hold.name,hold.sizeChunks))
                return playerConquestRejected("Razing refused: claim deletion is no longer safe.");
            int before=defender.territories.size();
            clearOldHoldingGuards(server,defender,hold);
            removeLostHolding(defender,hold,index);
            outcomeWeariness(server,defender,site,before,true);
            KingdomDistinctions.record(server,"npc:"+defender.name.toLowerCase(Locale.ROOT),"HOLD_LOSS");
            record(defender,"CONQUEST "+site+" razed by player kingdom "+playerRealm);
            WorldChronicle.publish(server,"Conquest",playerRealm,defender.name,dimension,x,z,
                playerRealm+" razes "+site,
                "The NPC claim and its investment have been destroyed.",
                "No land or money was given to the victors. Physical ruins remain.",3);
            invalidateGeopoliticalGeometry();state.setDirty();
            return new PlayerConquestResult(true,"Razed "+site+
                ". The enemy claim and its military deployment site are gone; no free resources were created.");
        }
        if(ConquestOutcomePolicy.sackCooldownActive(simulationNow(server),hold.lastSackedAt))
            return playerConquestRejected("This holding is still recovering from an earlier sack.");
        int loot=playerConquestLoot(defender,hold);
        if(loot>0&&!ClaimEvents.canCreditPlayerKingdomHolding(server,player.getUUID(),loot))
            return playerConquestRejected("Your kingdom needs an existing holding treasury with room to receive the actual loot.");
        HoldingInfrastructure.Building target=null;
        int biggest=Integer.MIN_VALUE;
        for(HoldingInfrastructure.Building b:hold.infrastructure.buildings()){
            if(b.category()==HoldingInfrastructure.Category.FORT
                &&!ConquestOutcomePolicy.fortDamageKeepsClaimValid(hold.sizeChunks,b.tier()))
                continue;
            int value=HoldingInfrastructure.effect(b,"income")*8+
                b.tier()*30+HoldingInfrastructure.effect(b,"fortification")*2;
            if(value>biggest){biggest=value;target=b;}
        }
        if(loot<=0&&target==null)
            return playerConquestRejected("No real treasury funds or infrastructure remain worth sacking.");
        if(loot>0) {
            if(!ClaimEvents.creditPlayerKingdomHolding(server,player.getUUID(),loot))
                return playerConquestRejected("The receiving player holding treasury changed before settlement.");
            defender.treasury=KingdomSimulationDebugger.emeraldChange(defender,
                defender.treasury-loot,"PLAYER_CONQUEST_SACK_DEBIT");
        }
        String damage="none";
        if(target!=null){
            damage=target.title();
            if(target.tier()>1)
                hold.infrastructure.restore(target.category(),target.tier()-1,
                    target.tier()==2?"":target.charter());
            else hold.infrastructure.demolition(target.category());
            hold.lastInfrastructureDemolitionTick=simulationNow(server);
            hold.lastInfrastructureDemolishedCategory=target.category().name();
        }
        hold.garrisonSoldiers=0;hold.garrisonRoster.clear();
        hold.npcSiegeAttacker="";hold.npcSiegeProgress=0;
        hold.lastSackedAt=simulationNow(server);hold.lastSacker=playerRealm;
        outcomeWeariness(server,defender,site,defender.territories.size(),false);
        record(defender,"CONQUEST "+site+" sacked by player kingdom "+playerRealm+
            "; treasury debited "+loot+" actual emeralds; damaged "+damage);
        WorldChronicle.publish(server,"Conquest",playerRealm,defender.name,dimension,x,z,
            playerRealm+" sacks "+site,
            "A player kingdom plundered the holding without changing ownership.",
            "Transferred "+loot+" existing NPC treasury emeralds into an actual player "+
                "holding balance and damaged "+damage+".",3);
        state.setDirty();
        return new PlayerConquestResult(true,"Sacked "+site+": transferred "+loot+
            " real emeralds to your kingdom's holding treasury, damaged "+damage+
            "; the NPC retains ownership.");
    }

    /** A newly captured hold is not invulnerable. An attacking company must
     * defeat an organized defending field force that actually holds the
     * approaches before reopening a siege. Defenders never join as garrison. */
    private static boolean recentOccupationControl(MinecraftServer server,Kingdom defender,
                                                     Territory hold,int attackingStrength){
        long now=simulationNow(server);
        if(hold.recentlyCapturedAt<0||now<hold.recentlyCapturedAt||
            now-hold.recentlyCapturedAt>=NpcKingdomStability.ECONOMIC_CYCLE)return false;
        int organized=0;
        for(NpcPatrol p:defender.patrols)if(p.strength>0&&p.disorganizedStacks<=0
            &&!p.battlefieldRetreating&&p.dimension.equals(hold.dimension)
            &&distSq(p.x,p.z,hold.x,hold.z)<=128L*128L)
            organized+=p.strength;
        return NpcKingdomStability.occupationBlocksSiege(now,hold.recentlyCapturedAt,
            organized,attackingStrength);
    }
    private static boolean capture(MinecraftServer server,State s,Kingdom attacker,Kingdom defender,Territory holding,NpcPatrol victor){
        int oldIndex=defender.territories.indexOf(holding);
        if(oldIndex<=0)return false; // Capitals are unconquerable; stale targets are invalid.
        String original=holdingKey(holding);
        String name=holding.name;
        // Size 3x3 is the initial holding tier; each expansion adds one level.
        int conquestXp=RegimentVeterancy.POINTS_PER_LEVEL*(Math.max(1,holding.sizeChunks-2)+Math.max(0,holding.garrisonLevel));
        if(holding.claimed&&!ClaimEvents.transferNpcHolding(server,holding.dimension,
                holding.x,holding.y,holding.z,defender.name,attacker.name,name)){
            KingdomSimulationDebugger.decision(server,"SIEGE_CAPTURE_TRANSFER_FAILED",attacker,
                "defender",defender.name,"hold",name,"dimension",holding.dimension,
                "x",holding.x,"z",holding.z,"reason","Claim transfer rejected; no rewards paid");
            return false;
        }
        int holdingsBeforeLoss=defender.territories.size();
        defender.territories.remove(oldIndex);
        // Maintain stable home indices and never turn enemy soldiers into friendly soldiers.
        for(NpcPatrol p:new ArrayList<>(defender.patrols)){
            if(p.home==oldIndex){
                if(!defender.territories.isEmpty()){
                    p.home=0;chooseTarget(defender,p);
                }else{
                    defender.patrols.remove(p);
                }
            }else if(p.home>oldIndex)p.home--;
        }
        ResourceLocation capturedDim=ResourceLocation.tryParse(holding.dimension);
        if(capturedDim!=null){
            ServerLevel capturedLevel=server.getLevel(ResourceKey.create(Registries.DIMENSION,capturedDim));
            if(capturedLevel!=null){
                clearGarrisonEntities(capturedLevel,garrisonKey(defender,holding));
                NpcHoldTower.refreshBanners(capturedLevel,holding,attacker.name);
            }
        }
        // Reward the victorious battlefield's surviving companies once, after transfer succeeds.
        List<NpcPatrol> victors=new ArrayList<>();
        for(NpcPatrol ally:attacker.patrols)if(ally.strength>0&&!ally.reliefSortie
            &&ally.dimension.equals(victor.dimension)
            &&distSq(ally.x,ally.z,victor.x,victor.z)<=128L*128L)victors.add(ally);
        for(NpcPatrol ally:victors){
            int slot=-1;
            for(int i=0;i<ally.roster.size();i++)if(!ally.roster.get(i).isEmpty()){slot=i;break;}
            ally.veterans.awardShared(conquestXp,victors.size(),server.overworld().random,slot,attacker.primaryType);
            record(attacker,"CONQUEST "+ally.id+" awarded "+conquestXp+" shared XP pool for "+name);
        }
        holding.reserve=0;holding.active=0;holding.npcSiegeAttacker="";holding.npcSiegeProgress=0;
        attacker.territories.add(holding);
        KingdomDistinctions.record(server,"npc:"+attacker.name.toLowerCase(Locale.ROOT),"HOLD_GAIN");
        KingdomDistinctions.record(server,"npc:"+defender.name.toLowerCase(Locale.ROOT),"HOLD_LOSS");
        holding.garrisonSoldiers=0;holding.garrisonRoster.clear();holding.garrisonPolicyTarget=-1;
        holding.recentlyCapturedAt=simulationNow(server);
        holding.lastSacker="";holding.lastSackedAt=-1;
        // Occupation security is a genuine transfer of surviving combatants.
        // No free garrison and no emerald reward are generated on conquest.
        int detached=occupationDetachment(server,s,attacker,holding,victors);
        KingdomSimulationDebugger.decision(server,"OCCUPATION_DETACHMENT",attacker,
            "hold",name,"survivors",victors.stream().mapToInt(p->p.strength).sum()+detached,
            "transferred",detached,"capacity",garrisonCapacity(holding),
            "reason",detached>0?"SURVIVORS_STATIONED":"NO_SAFE_AVAILABLE_SOLDIERS");
        // An occupying army must physically secure its conquest. Reserve just one
        // healthy organized company; the rest keep their existing campaign orders.
        // With the garrison empty, this company is the temporary local defense.
        NpcPatrol escort=null;
        for(NpcPatrol candidate:victors){
            if(candidate.strength<=3||candidate.reliefSortie||candidate.disorganizedStacks>0
                ||candidate.battlefieldRetreating||engaged(server,s,candidate))continue;
            if(escort==null||distSq(candidate.x,candidate.z,holding.x,holding.z)
                    <distSq(escort.x,escort.z,holding.x,holding.z))escort=candidate;
        }
        if(escort!=null){
            escort.objectiveKey="";
            setMilitaryOrder(s,escort,"SECURE",holding.x,holding.z);
            record(attacker,"MILITARY OCCUPATION: "+escort.id+" assigned to secure "+name+
                " while the established garrison is assessed");
        }
        // Conquest leaves a lasting diplomatic grievance even after peace.
        DiplomacyManager.changeScore(server,"npc:"+attacker.name.toLowerCase(Locale.ROOT),
            "npc:"+defender.name.toLowerCase(Locale.ROOT),-10);
        WorldChronicle.publish(server,"Conquest",attacker.name,defender.name,
            holding.dimension,holding.x,holding.z,
            attacker.name+" captures "+name,
            attacker.name+" has captured a holding from "+defender.name+".",
            attacker.name+" captured "+name+" from "+defender.name+
                (!holding.founderName.isBlank()&&!holding.founderInferred
                    ? "; originally founded by "+holding.founderName : "")+".",3);
        record(attacker,"CONQUEST Captured "+name+" from "+defender.name+
            "; no minted conquest emeralds; "+detached+" surviving soldiers stationed"+
            (ancestral(attacker,holding)?"; restored an original founding holding":""));
        attacker.peaceProgress.remove(defender.name.toLowerCase(Locale.ROOT));
        defender.peaceProgress.remove(attacker.name.toLowerCase(Locale.ROOT));
        int previousWeariness=defender.warWeariness;
        defender.warWeariness=Math.min(100,defender.warWeariness+
            fatigue(defender,holdingLossWeariness(holdingsBeforeLoss)));
        defender.lastWearinessChange=defender.warWeariness-previousWeariness;
        defender.lastWearinessEvent="Holding "+name+" captured";
        record(defender,"MILITARY Lost "+name+" to "+attacker.name+
            " (1 of "+holdingsBeforeLoss+" holdings); war weariness +"+
            (defender.warWeariness-previousWeariness)+" ("+defender.warWeariness+
            "/100; fractional losses carried forward)");
        // Keep recent per-company engagement timestamps until they naturally age out;
        // battle reports remain readable after the Hold is captured.
        s.setDirty();
        // Existing claims are reassigned in place; virtual claims require no chunk load.
        invalidateGeopoliticalGeometry();
        return true;
    }
    /** Up to ten real roster soldiers become defenders after a successful siege.
     * Preserve soldier UUID, full unit spec and veterancy. Keep a functional
     * field-company remnant and never pull an entity that is still deployed. */
    private static int occupationDetachment(MinecraftServer server,State state,Kingdom owner,
                                             Territory hold,List<NpcPatrol> victors){
        int limit=Math.max(0,Math.min(10,hold.garrisonLevel*10));
        int moved=0;
        for(NpcPatrol p:victors){
            if(moved>=limit)break;
            if(p.deployed||p.reliefSortie||p.disorganizedStacks>0||p.strength<=3)continue;
            p.reconcileSoldierIds();
            int allowance=Math.min(limit-moved,Math.max(0,p.strength-3));
            for(int count=0;count<allowance;count++){
                int slot=-1;
                for(int i=p.roster.size()-1;i>=0;i--)
                    if(i!=p.veterans.heroSlot&&!p.roster.get(i).isBlank()){slot=i;break;}
                if(slot<0)break;
                FactionBlueprints.UnitSpec spec=slot<p.unitSpecs.size()?p.unitSpecs.remove(slot)
                    :new FactionBlueprints.UnitSpec(p.roster.get(slot));
                hold.garrisonRoster.add(new MilitaryGarrisonRoster.Soldier(
                    p.soldierIds.remove(slot),spec,null,
                    p.soldierVeteranLevels.remove(slot),p.soldierVeteranExperience.remove(slot)));
                p.roster.remove(slot);
                if(p.veterans.heroSlot>slot)p.veterans.heroSlot--;
                moved++;
            }
            p.strength=p.roster.size();
        }
        hold.garrisonSoldiers=hold.garrisonRoster.size();
        hold.garrisonPolicyTarget=Math.max(hold.garrisonSoldiers,Math.min(10,hold.garrisonLevel*10));
        if(moved>0){
            record(owner,"MILITARY OCCUPATION DETACHMENT: "+moved+
                " roster-preserved survivors stationed at "+hold.name);
            state.setDirty();
        }
        return moved;
    }

    static void addWarfareMarkers(MinecraftServer server,ServerPlayer viewer,
            java.util.List<PatrolSnapshot.Marker> markers,boolean reveal){
        State s=state(server);
        String viewerDimension=viewer.level().dimension().location().toString();
        long now=simulationNow(server);
        Set<String> published=new HashSet<>();
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:k.patrols){
            if(p.strength<=0||!viewerDimension.equals(p.dimension))continue;
            if(!reveal&&distSq(viewer.getBlockX(),viewer.getBlockZ(),p.x,p.z)>128L*128L)continue;
            for(Kingdom foe:s.kingdoms.values())if(enemies(server,k,foe)){
                // Field engagements are rendered by PatrolManager's single
                // moving Battlefield marker, including player/NPC skirmishes.
                for(Territory t:foe.territories){
                    if((t.garrisonSoldiers<=0&&t.npcSiegeAttacker.isEmpty())
                        ||!t.dimension.equals(p.dimension)||distSq(p.x,p.z,t.x,t.z)>128L*128L)continue;
                    String key=holdEngagementKey(t,p);
                    Long round=COMBAT_ROUNDS.get(key);
                    boolean activeSiege=t.npcSiegeAttacker.equals(k.name);
                    if(((round==null||now-round>1200)&&!activeSiege)||!published.add(key))continue;
                    String label=activeSiege?"SIEGE: "+battleDisplayName(p.id)+" vs "+t.name+
                        " (Stage "+(Math.min(t.sizeChunks-1,t.npcSiegeProgress/100)+1)+"/"+t.sizeChunks+")"
                        :"BATTLE: "+battleDisplayName(p.id)+" vs "+t.name;
                    PatrolManager.registerBattleMarker(label,key);
                    markers.add(new PatrolSnapshot.Marker(label,p.dimension,(p.x+t.x)/2,
                        (p.z+t.z)/2,0xFFFFBB33,ClaimXaeroOverlay.engagementDetails(p.x,p.z,t.x,t.z)));
                }
            }
        }
    }
    static String battleDisplayName(String id) {
        if(id==null)return "Unknown regiment";
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("^(.*?)[-_](\\d+)$").matcher(id);
        if(!m.matches())return id;
        int number;
        try{number=Integer.parseInt(m.group(2));}catch(NumberFormatException ex){return id;}
        int mod100=number%100;
        String suffix=(mod100>=11&&mod100<=13)?"th":switch(number%10){case 1->"st";case 2->"nd";case 3->"rd";default->"th";};
        return m.group(1).replace('_',' ')+" "+number+suffix;
    }
    private static void resolveWarfare(MinecraftServer server,State s){
        long started=System.nanoTime();
        MilitaryIndex previous=militaryIndex;
        long indexStart=System.nanoTime();
        militaryIndex=new MilitaryIndex(s);
        KingdomSimulationDebugger.measure("MILITARY_SPATIAL_INDEX_BUILD",System.nanoTime()-indexStart);
        try{resolveWarfareBody(server,s);}finally{
            militaryIndex=previous;
            KingdomSimulationDebugger.measure("MILITARY_COMBAT_RESOLUTION",System.nanoTime()-started);
        }
    }
    private static void resolveWarfareBody(MinecraftServer server,State s){
        long now=simulationNow(server);
        // Resolve each independent engagement once per round. A Hold's garrison is
        // one shared troop pool, not duplicated for each attacking company.
        Set<String> busy=new HashSet<>();
        for(Kingdom attacker:new ArrayList<>(s.kingdoms.values()))
            for(NpcPatrol p:new ArrayList<>(attacker.patrols)){
                if(p.strength<=0||p.deployed)continue;
                Kingdom foe=null;NpcPatrol opposing=null;
                long nearest=Long.MAX_VALUE;
                for(Kingdom enemy:s.kingdoms.values())if(enemies(server,attacker,enemy))
                    for(NpcPatrol q:nearbyPatrols(enemy,p.dimension,p.x,p.z,128))if(q.strength>0&&!q.deployed
                        &&p.dimension.equals(q.dimension)){
                        long d=distSq(p.x,p.z,q.x,q.z);
                        if(d<=128L*128L && PatrolManager.sameBattlefield(server,p,q)
                        &&d<nearest){nearest=d;foe=enemy;opposing=q;}
                    }
                if(opposing!=null){
                    String key="patrol:"+((p.id.compareTo(opposing.id)<0)?p.id+":"+opposing.id:opposing.id+":"+p.id);
                    if(!busy.add(key))continue;
                    long previous=COMBAT_ROUNDS.getOrDefault(key,now-1200);
                    if(now-previous<1200)continue;
                    COMBAT_ROUNDS.put(key,now);
                    PatrolManager.registerBattleFaction(key,battleDisplayName(p.id),attacker.name);
                    PatrolManager.registerBattleFaction(key,battleDisplayName(opposing.id),foe.name);
                    int traitA=traitRoll(attacker,p,foe,opposing,key),traitB=traitRoll(foe,opposing,attacker,p,key);
                    int a=1+server.overworld().random.nextInt(20)+Math.min(10,p.strength)+npcCompanyBonus(attacker,p)+traitA
                        -BattlefieldMath.PENALTY_PER_WITHDRAWAL*p.disorganizedStacks;
                    int b=1+server.overworld().random.nextInt(20)+Math.min(10,opposing.strength)+npcCompanyBonus(foe,opposing)+traitB
                        -BattlefieldMath.PENALTY_PER_WITHDRAWAL*opposing.disorganizedStacks;
                    PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+battleDisplayName(opposing.id),
                        battleDisplayName(p.id)+" | Roll "+a+" (1d20 +"+Math.min(10,p.strength)+" strength, "+companyRoll(attacker,"OFFENSIVE".equals(p.order))+" identity, +"+p.veterans.level+" veteran, +"+traitA+" hero, "+(-2*p.disorganizedStacks)+" Disorganized)");
                    PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+battleDisplayName(opposing.id),
                        battleDisplayName(opposing.id)+" | Roll "+b+" (1d20 +"+Math.min(10,opposing.strength)+" strength, "+companyRoll(foe,"OFFENSIVE".equals(opposing.order))+" identity, +"+opposing.veterans.level+" veteran, +"+traitB+" hero, "+(-2*opposing.disorganizedStacks)+" Disorganized)");
                    if(a>b){
                        casualty(server,foe,opposing);
                        if(opposing.strength<=0)rewardVictory(server,attacker,p);
                        if(opposing.strength<=0){attacker.treasury=KingdomSimulationDebugger.emeraldChange(attacker,(Math.min(1000000,attacker.treasury+percent(20,mod(attacker,"loot")))),"NpcKingdomManager.java:2726");record(attacker,"COMBAT Defeated "+opposing.id+"; +"+percent(20,mod(attacker,"loot"))+" emeralds");s.setDirty();}
                    }else if(b>a){
                        casualty(server,attacker,p);
                        if(p.strength>0&&opposing.veterans.counterLoss(key)>0)casualty(server,attacker,p);
                        if(p.strength<=0)rewardVictory(server,foe,opposing);
                        if(p.strength<=0){foe.treasury=KingdomSimulationDebugger.emeraldChange(foe,(Math.min(1000000,foe.treasury+percent(20,mod(foe,"loot")))),"NpcKingdomManager.java:2731");record(foe,"COMBAT Defeated "+p.id+"; +"+percent(20,mod(foe,"loot"))+" emeralds");s.setDirty();}
                    }
                    PatrolManager.logBattlefieldNpcRound(server,p,opposing,a,b);
                    KingdomSimulationDebugger.combat(server,"COMPANY_ROUND",key,
                        "attackerKingdom",attacker.name,"defenderKingdom",foe.name,
                        "attackerCompany",p.id,"defenderCompany",opposing.id,
                        "attackerRoll",a,"defenderRoll",b,
                        "attackerStrengthAfter",p.strength,"defenderStrengthAfter",opposing.strength,
                        "attackerTraitBonus",traitA,"defenderTraitBonus",traitB,
                        "attackerCompanyBonus",npcCompanyBonus(attacker,p),
                        "defenderCompanyBonus",npcCompanyBonus(foe,opposing),
                        "result",a>b?"ATTACKER_WIN":b>a?"DEFENDER_WIN":"TIE",
                        "distanceSquared",nearest);
                    PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+battleDisplayName(opposing.id),
                        "Remaining: "+battleDisplayName(p.id)+" "+p.strength+"; "+battleDisplayName(opposing.id)+" "+opposing.strength);
                    continue;
                }
                // Disorganized regiments remain field-capable, but no holding
                // assault may be initiated or advanced by them in either layer.
                if(p.disorganizedStacks>0||p.battlefieldRetreating)continue;
                Kingdom defender=null;Territory target=null;nearest=Long.MAX_VALUE;
                for(Kingdom enemy:s.kingdoms.values())if(enemies(server,attacker,enemy))
                    for(Territory t:enemy.territories)if(sameWorld(p,t)){
                        long d=distSq(p.x,p.z,t.x,t.z);
                        if(siegeTarget(attacker,enemy,t)&&d<=128L*128L&&d<nearest){
                            nearest=d;defender=enemy;target=t;
                        }
                    }
                if(target==null)continue;
                if(ConquestOutcomePolicy.sackCooldownActive(now,target.lastSackedAt))
                    continue; // Do not begin a second siege of this depleted hold during recovery.
                if(recentOccupationControl(server,defender,target,p.strength)){
                    KingdomSimulationDebugger.decision(server,"OCCUPATION_CONTEST",attacker,
                        "holding",target.name,"reason","organized defenders control recent capture",
                        "attackerStrength",p.strength,"conquestAt",target.recentlyCapturedAt);
                    continue;
                }
                if(npcSiegePhysical(server,target))continue;
                String holdingId=holdingKey(target),key=holdEngagementKey(target,p);
                if(!busy.add(key))continue;
                long previous=COMBAT_ROUNDS.getOrDefault(key,now-1200);
                if(now-previous<1200)continue;
                COMBAT_ROUNDS.put(key,now);
                PatrolManager.registerBattleFaction(key,battleDisplayName(p.id),attacker.name);
                PatrolManager.registerBattleFaction(key,target.name,defender.name);
                int garrison=target.garrisonSoldiers;
                // A new attacker cannot inherit another kingdom's unfinished siege.
                if(!target.npcSiegeAttacker.equals(attacker.name)){
                    if(target.npcSiegeAttacker.isEmpty() || target.npcSiegeProgress==0){
                        target.npcSiegeAttacker=attacker.name;target.npcSiegeProgress=0;s.setDirty();
                    }else continue;
                }
                int heroBonus=traitRoll(attacker,p,defender,null,key);
                int a=1+server.overworld().random.nextInt(20)+Math.min(10,p.strength)+npcCompanyBonus(attacker,p)+heroBonus;
                int fort=fortificationBonus(target);
                int artillery=Math.min(fort,siegeSuppression(attacker,target,p));
                int remainingFort=fort-artillery;
                int b=1+server.overworld().random.nextInt(20)+Math.min(10,garrison)
                    +mod(defender,"garrison")+remainingFort;
                PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+target.name,
                    battleDisplayName(p.id)+" | Roll "+a+" (1d20 +"+Math.min(10,p.strength)+" strength, "+companyRoll(attacker,true)+" identity, +"+p.veterans.level+" veteran, +"+heroBonus+" hero)");
                PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+target.name,
                    target.name+" garrison | Roll "+b+" (1d20 +"+Math.min(10,garrison)
                        +" garrison strength, "+mod(defender,"garrison")+" identity, +"
                        +fort+" fortification -"+artillery+" crewed artillery = +"+remainingFort+")");
                if(a>b || garrison==0){
                    garrison=Math.max(0,garrison-1);
                    // Winning a virtual combat round advances a siege, not a separate
                    // instant-capture mechanic. Each stage represents one breached chunk.
                    target.npcSiegeProgress=Math.min(target.sizeChunks*100-(garrison>0?1:0),
                        target.npcSiegeProgress+(garrison==0?30:15));
                    // Individual garrison losses do not cause war weariness.
                    // Capturing the holding applies the single territory-scaled loss event.
                    s.setDirty();
                    if(garrison<=0 && target.npcSiegeProgress>=target.sizeChunks*100){
                        boolean capital=finalCapitalCandidate(attacker,defender,target);
                        ConquestOutcomePolicy.Outcome resolved=capital?null:
                            resolveConquest(server,s,attacker,defender,target,p);
                        boolean succeeded=capital
                            ?vassalizeLastCapital(server,s,attacker,defender,target,p)
                            :resolved!=null;
                        if(succeeded){
                            String resolution=capital?"VASSALIZE":resolved.name();
                            PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+target.name,
                                "Siege victory: "+resolution+" by "+attacker.name);
                            record(attacker,"COMBAT Won holding battle at "+target.name+
                                "; resolution "+resolution+"; no minted conquest emeralds");
                            s.setDirty();
                        }else{
                            // Preserve the breached state, but never pay loot or claim victory
                            // until a real saved-claim outcome transaction succeeds.
                            target.garrisonSoldiers=garrison;
                            s.setDirty();
                        }
                    }else {target.garrisonSoldiers=garrison;s.setDirty();}
                }else if(b>a){
                    target.npcSiegeProgress=Math.max(0,target.npcSiegeProgress-10);
                    casualty(server,attacker,p);
                    if(p.strength<=0){
                        PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+target.name,
                            "Attack defeated. Garrison casualties persist.");
                    }
                }
                KingdomSimulationDebugger.combat(server,"SIEGE_ROUND",key,
                    "attackerKingdom",attacker.name,"defenderKingdom",defender.name,
                    "attackerCompany",p.id,"holding",target.name,
                    "holdingX",target.x,"holdingZ",target.z,
                    "attackerRoll",a,"defenderRoll",b,"attackerHeroBonus",heroBonus,
                    "fortificationBonus",fort,"artillerySuppression",artillery,
                    "remainingFortification",remainingFort,
                    "attackerStrengthAfter",p.strength,"garrisonBefore",garrison,
                    "garrisonAfter",target.garrisonSoldiers,
                    "siegeProgressAfter",target.npcSiegeProgress,
                    "siegeGoal",target.sizeChunks*100,
                    "captured",!defender.territories.contains(target),
                    "result",a>b||garrison==0?"ATTACKER_WIN":b>a?"DEFENDER_WIN":"TIE");
                PatrolManager.logNpcWarfare(key,battleDisplayName(p.id)+" vs "+target.name,
                    "Remaining: "+battleDisplayName(p.id)+" "+p.strength+"; "+target.name+" garrison "+Math.max(0,target.garrisonSoldiers));
            }
        // A siege is abandoned if its attacking kingdom has no living company
        // at the holding, or if the war has ended. Avoid permanent orphan sieges.
        for(Kingdom defender:s.kingdoms.values())for(Territory hold:defender.territories){
            if(hold.npcSiegeAttacker.isEmpty())continue;
            Kingdom invading=null;
            for(Kingdom k:s.kingdoms.values())if(k.name.equals(hold.npcSiegeAttacker)){invading=k;break;}
            boolean stillBesieged=false;
            if(invading!=null && enemies(server,invading,defender))
                for(NpcPatrol company:invading.patrols)if(company.strength>0
                    &&company.dimension.equals(hold.dimension)
                    &&distSq(company.x,company.z,hold.x,hold.z)<=128L*128L){
                    stillBesieged=true;break;
                }
            if(!stillBesieged){
                hold.npcSiegeAttacker="";hold.npcSiegeProgress=0;s.setDirty();
            }
        }
    }
    /** The physical siege uses the same saved progress value as virtual rolls. */
    static boolean npcSiegePhysical(MinecraftServer server,Territory territory){
        State state=state(server);
        for(Kingdom k:state.kingdoms.values())for(NpcPatrol p:k.patrols)
            if(p.deployed && p.strength>0 && p.disorganizedStacks==0
                && p.dimension.equals(territory.dimension)
                && distSq(p.x,p.z,territory.x,territory.z)<=128L*128L
                && k.name.equals(territory.npcSiegeAttacker)){
                Kingdom owner=null;
                for(Kingdom defender:state.kingdoms.values())if(defender.territories.contains(territory)){
                    owner=defender;break;
                }
                if(owner==null||!recentOccupationControl(server,owner,territory,p.strength))return true;
            }
        return false;
    }
    static void npcSiegeStage(MinecraftServer server,Territory territory,String attackerName,int progress){
        if(!territory.npcSiegeAttacker.equals(attackerName))return;
        int updated=Math.max(0,Math.min(territory.sizeChunks*100,progress));
        if(updated!=territory.npcSiegeProgress){territory.npcSiegeProgress=updated;state(server).setDirty();}
    }
    static boolean finishPhysicalNpcSiege(MinecraftServer server,String dimension,int x,int z,String attackerName){
        State s=state(server);
        Kingdom attacker=s.kingdoms.get(attackerName.toLowerCase(Locale.ROOT));
        if(attacker==null)for(Kingdom k:s.kingdoms.values())if(k.name.equals(attackerName)){attacker=k;break;}
        if(attacker==null)return false;
        for(Kingdom defender:s.kingdoms.values())if(defender!=attacker)
            for(Territory holding:new ArrayList<>(defender.territories))
                if(holding.dimension.equals(dimension)&&holding.x==x&&holding.z==z
                    &&holding.npcSiegeAttacker.equals(attackerName)){
                    NpcPatrol victor=null;
                    for(NpcPatrol p:attacker.patrols)if(p.strength>0&&p.disorganizedStacks==0
                        &&p.dimension.equals(dimension)&&distSq(p.x,p.z,x,z)<=128L*128L){victor=p;break;}
                    if(victor==null||victor.disorganizedStacks>0
                        ||!siegeTarget(attacker,defender,holding))return false;
                    if(recentOccupationControl(server,defender,holding,victor.strength))return false;
                    if(finalCapitalCandidate(attacker,defender,holding))
                        return vassalizeLastCapital(server,s,attacker,defender,holding,victor);
                    return resolveConquest(server,s,attacker,defender,holding,victor)!=null;
                }
        return false;
    }
    private static void reconcilePhysicalNpcSieges(MinecraftServer server,State s){
        for(Kingdom defender:s.kingdoms.values())for(Territory holding:defender.territories){
            if(!holding.claimed||holding.pending)continue;
            boolean active=!holding.npcSiegeAttacker.isEmpty() && npcSiegePhysical(server,holding);
            ClaimEvents.reconcileNpcSiege(server,holding,active);
            if(active){
                for(Kingdom attacker:s.kingdoms.values())if(attacker.name.equals(holding.npcSiegeAttacker))
                    for(NpcPatrol p:attacker.patrols)if(p.deployed&&p.strength>0
                        &&p.dimension.equals(holding.dimension)
                        &&distSq(p.x,p.z,holding.x,holding.z)<=128L*128L){
                        ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
                        ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                        int[] flag=ClaimEvents.npcSiegeFlagForCompany(server,attacker.name,p.dimension,p.x,p.z);
                        if(level!=null&&flag!=null)
                            BannerAI.ensure("npc:"+p.id,level,p.deployedUnits.values(),flag[0],flag[1]);
                    }
            }
        }
    }
    /** Secure acquired holdings with REAL soldiers from nearby virtual regiments.
     * This is a small local operation, not a second strategy planner. Never strip an
     * army to zero or transfer under blockade, during battle, or while moving. */
    private static void consolidateHoldings(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom k:s.kingdoms.values())for(Territory home:k.territories){
            if(!home.claimed||home.npcSiegeProgress>0
                ||!canRecruitAt(server,s,k,home))continue;
            int capacity=Math.max(0,garrisonCapacity(home));
            if(home.garrisonSoldiers>=capacity)continue;
            int threat=incomingStrength(server,s,k,home);
            int need=Math.min(capacity,Math.max(0,(int)Math.ceil(threat*.65)+
                (home.recentlyCapturedAt>=0&&now-home.recentlyCapturedAt<216000L?5:0)));
            if(need<=home.garrisonSoldiers)continue;
            home.reconcileGarrisonRoster();
            int deficit=need-home.garrisonSoldiers;
            for(NpcPatrol p:k.patrols){
                if(deficit<=0)break;
                if(p.reliefSortie||p.strength<=3||p.disorganizedStacks>0
                    ||!("SECURE".equals(p.order)||"TERRITORY".equals(p.order)||"HOLD".equals(p.order))
                    ||!p.objectiveKey.isBlank()
                    ||p.battlefieldRetreating||!p.dimension.equals(home.dimension)
                    ||distSq(p.x,p.z,home.x,home.z)>32L*32L
                    ||distSq(p.x,p.z,p.targetX,p.targetZ)>16L*16L
                    ||engaged(server,s,p))continue;
                // Physical and virtual companies share this saved roster. First
                // fold any physically loaded unit state back into the registry,
                // then allocate real soldiers and let normal deployment resume.
                if(p.deployed){
                    ResourceLocation key=ResourceLocation.tryParse(p.dimension);
                    ServerLevel level=key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
                    if(level==null)continue;
                    virtualizePhysical(level,p);
                }
                p.reconcileSoldierIds();
                int n=Math.min(deficit,Math.max(0,p.strength-3));
                int transferred=0;
                for(int i=0;i<n;i++){
                    int slot=-1;
                    for(int j=p.roster.size()-1;j>=0;j--)if(j!=p.veterans.heroSlot
                        &&!p.roster.get(j).isBlank()){slot=j;break;}
                    if(slot<0)break;
                    FactionBlueprints.UnitSpec spec=slot<p.unitSpecs.size()?p.unitSpecs.remove(slot)
                        :new FactionBlueprints.UnitSpec(p.roster.get(slot));
                    home.garrisonRoster.add(new MilitaryGarrisonRoster.Soldier(
                        p.soldierIds.remove(slot),spec,ItemStack.EMPTY,
                        Math.max(p.veterans.level,p.soldierVeteranLevels.remove(slot)),
                        Math.max(p.veterans.experience,p.soldierVeteranExperience.remove(slot))));
                    p.roster.remove(slot);
                    if(p.veterans.heroSlot>slot)p.veterans.heroSlot--;
                    transferred++;
                }
                p.strength=p.roster.size();
                home.garrisonSoldiers=home.garrisonRoster.size();deficit-=transferred;
                if("SECURE".equals(p.order)&&home.garrisonSoldiers>=5)resumeTerritory(s,k,p);
                record(k,"MILITARY CONSOLIDATION: transferred "+transferred+" existing soldiers from "+p.id+
                    " to "+home.name+" garrison ("+home.garrisonSoldiers+"/"+capacity+")");
                s.setDirty();
            }
        }
    }
    /** Idle, co-located NPC regiments can consolidate genuine survivors before
     * buying replacements. Same soldier IDs, customized specs and veterancy;
     * no remote teleport, new troops, active battle edits or endangered donors. */
    private static void reinforceNearbyRegiments(MinecraftServer server,State s){
        for(Kingdom k:s.kingdoms.values()){
            int moved=0;
            for(NpcPatrol need:k.patrols){
                int target=RegimentTypes.plannedCount(need.composition);
                if(need.strength<1||need.strength>=Math.max(2,target/2)||!idleForRosterTransfer(server,s,need))continue;
                for(NpcPatrol donor:k.patrols){
                    if(donor==need||!idleForRosterTransfer(server,s,donor)
                        ||!donor.dimension.equals(need.dimension)
                        ||distSq(donor.x,donor.z,need.x,need.z)>32L*32L)continue;
                    int amount=Math.min(Math.min(target-need.strength,3),
                        Math.max(0,donor.strength-Math.max(6,RegimentTypes.plannedCount(donor.composition)/2)));
                    if(amount<=0)continue;
                    donor.reconcileSoldierIds();need.reconcileSoldierIds();
                    int transferred=0;
                    for(int n=0;n<amount;n++){
                        int from=-1;
                        for(int i=donor.roster.size()-1;i>=0;i--)if(i!=donor.veterans.heroSlot){from=i;break;}
                        if(from<0)break;
                        // Older NPC rosters may predate individual edit specs.
                        while(need.unitSpecs.size()<need.roster.size())
                            need.unitSpecs.add(new FactionBlueprints.UnitSpec(
                                need.roster.get(need.unitSpecs.size())));
                        String unit=donor.roster.remove(from);
                        FactionBlueprints.UnitSpec spec=from<donor.unitSpecs.size()
                            ?donor.unitSpecs.remove(from):new FactionBlueprints.UnitSpec(unit);
                        need.roster.add(unit);need.unitSpecs.add(spec);
                        need.soldierIds.add(donor.soldierIds.remove(from));
                        need.soldierVeteranLevels.add(donor.soldierVeteranLevels.remove(from));
                        need.soldierVeteranExperience.add(donor.soldierVeteranExperience.remove(from));
                        if(donor.veterans.heroSlot>from)donor.veterans.heroSlot--;
                        transferred++;
                    }
                    donor.strength=donor.roster.size();need.strength=need.roster.size();
                    if(transferred>0){
                        moved+=transferred;s.setDirty();
                        record(k,"MILITARY REGIMENT REBALANCE: "+transferred+" surviving soldiers "+
                            donor.id+" -> "+need.id+"; individual roster preserved");
                    }
                    if(moved>=6||need.strength>=target/2)break;
                }
                if(moved>=6)break;
            }
        }
    }
    private static boolean idleForRosterTransfer(MinecraftServer server,State s,NpcPatrol p){
        return !p.deployed&&!p.reliefSortie&&!p.battlefieldRetreating&&p.disorganizedStacks==0
            &&p.objectiveKey.isBlank()&&p.strength>0
            &&("TERRITORY".equals(p.order)||"HOLD".equals(p.order))
            &&distSq(p.x,p.z,p.targetX,p.targetZ)<=16L*16L
            &&!engaged(server,s,p);
    }

    /** Virtual movement plus safe return of borrowed garrison soldiers. */
    private static void movePatrols(MinecraftServer server,State s){
        boolean changed=false;
        for(Kingdom k:s.kingdoms.values()){
            for(Iterator<NpcPatrol> it=k.patrols.iterator();it.hasNext();){
                NpcPatrol p=it.next();
                if(p.strength<=0||p.deployed||"HOLD".equals(p.order)
                    ||engaged(server,s,p)&&!p.battlefieldRetreating)continue;
                double dx=p.targetX-p.x,dz=p.targetZ-p.z,dist=Math.hypot(dx,dz);
                if(dist<16){
                    if("SECURE".equals(p.order)){
                        Territory secured=null;
                        for(Territory h:k.territories)if(h.claimed&&!h.pending
                            &&h.dimension.equals(p.dimension)&&distSq(h.x,h.z,p.targetX,p.targetZ)<=16L*16L){secured=h;break;}
                        if(secured==null||secured.garrisonSoldiers>=5||
                            (simulationNow(server)-secured.recentlyCapturedAt>=72000L
                                &&incomingStrength(server,s,k,secured)==0)){
                            resumeTerritory(s,k,p);changed=true;
                        }else if(p.x!=p.targetX||p.z!=p.targetZ){
                            p.x=p.targetX;p.z=p.targetZ;changed=true;
                        }
                    }else if("RETURN".equals(p.order)&&p.reliefSortie&&p.home>=0
                        &&p.home<k.territories.size()){
                        Territory home=k.territories.get(p.home);
                        int capacity=Math.max(0,garrisonCapacity(home)-home.garrisonSoldiers);
                        int returned=Math.min(capacity,p.strength);
                        home.reconcileGarrisonRoster();p.reconcileSoldierIds();
                        for(int i=0;i<returned&&!p.roster.isEmpty();i++){
                            int last=p.roster.size()-1;
                            FactionBlueprints.UnitSpec spec=last<p.unitSpecs.size()?p.unitSpecs.remove(last)
                                :new FactionBlueprints.UnitSpec(p.roster.get(last));
                            home.garrisonRoster.add(new MilitaryGarrisonRoster.Soldier(
                                p.soldierIds.remove(last),spec,ItemStack.EMPTY,
                        Math.max(p.veterans.level,p.soldierVeteranLevels.remove(last)),
                        Math.max(p.veterans.experience,p.soldierVeteranExperience.remove(last))));
                            p.roster.remove(last);
                        }
                        home.garrisonSoldiers=home.garrisonRoster.size();
                        p.strength=p.roster.size();
                        if(p.strength==0){
                            home.active=Math.max(0,home.active-1);
                            it.remove();
                        }else{
                            p.reliefSortie=false;p.order="TERRITORY";chooseTarget(k,p);
                        }
                        changed=true;
                    }else if("SITE_GUARD".equals(p.order)||"SITE_RAID".equals(p.order)){
                        if(p.x!=p.targetX||p.z!=p.targetZ){
                            p.x=p.targetX;p.z=p.targetZ;changed=true;
                        }
                    }else if("OFFENSIVE".equals(p.order)||"OPPORTUNITY".equals(p.order)||"RELIEF".equals(p.order)
                        ||"RETURN".equals(p.order)||"ASSIST".equals(p.order)
                        ||"MUSTER".equals(p.order)||"WITHDRAW".equals(p.order)
                        ||"REORGANIZE".equals(p.order)){
                        p.x=p.targetX;p.z=p.targetZ;changed=true;
                    }else{
                        chooseTarget(k,p);changed=true;
                    }
                    continue;
                }
                int movementBonus=0;
                if(p.home>=0&&p.home<k.territories.size()){Territory origin=k.territories.get(p.home);
                    if(origin.dimension.equals(p.dimension)&&distSq(p.x,p.z,origin.x,origin.z)<=1024L*1024L)
                        movementBonus=origin.infrastructure.effect("movementPercent");
                }
                int step=(int)Math.min(Math.max(1,percent(24,mod(k,"speed"))
                    *(100.0+movementBonus)/100.0*p.veterans.movement(simulationNow(server))),dist);
                p.x+=(int)Math.round(dx/dist*step);
                p.z+=(int)Math.round(dz/dist*step);changed=true;
            }
        }
        resolveConstructionRaids(server,s);
        if(changed)s.setDirty();
    }
    static void addDetectedPatrolMarkers(net.minecraft.server.level.ServerPlayer viewer,
            java.util.List<PatrolSnapshot.Marker> markers, java.util.List<int[]> observers, boolean revealAll) {
        State state=state(viewer.server);
        String dimension=viewer.level().dimension().location().toString();
        HoldingDiscoveryData knownHoldings=HoldingDiscoveryData.get(viewer.server);
        for(Kingdom owner:state.kingdoms.values())for(ConstructionSite site:owner.constructionSites){
            if(!site.dimension.equals(dimension))continue;
            boolean detected=HoldingMapVisibility.detectsCurrentDimension(observers,site.x,site.z);
            if((revealAll || knownHoldings.knowsOrDetects(viewer.getUUID(),site.dimension,site.x,site.z,detected)))
                markers.add(new PatrolSnapshot.Marker("CONSTRUCTION: "+site.name,
                site.dimension,site.x,site.z,NpcKingdomColors.color(owner.name),
                "Unclaimed building site — "+owner.name+"\nProgress: "+site.completionPercent(simulationNow(viewer.server))+"%"+
                "\n"+site.status+"\nFounding guards: "+site.garrisonSoldiers+"/10; no land protection\n"+
                "Duration: "+HoldingConstructionMath.BUILD_CYCLES+" economic cycles (new sites)"));
        }
        for(Kingdom kingdom:state.kingdoms.values())for(NpcPatrol patrol:kingdom.patrols) {
            if(patrol.strength<=0||!dimension.equals(patrol.dimension))continue;
            boolean seen=false;
            for(int[] observer:observers) {
                if(observer.length<3)continue;
                long dx=(long)observer[0]-patrol.x,dz=(long)observer[1]-patrol.z;
                long range=patrol.veterans.has("Pathfinder")?observer[2]*4L/5:observer[2];
                if(dx*dx+dz*dz<=range*range){seen=true;break;}
            }
            // Battle participants are always visible when their battle marker is visible.
            // Do not let gold-marker grouping remove or obscure individual companies.
            if (!seen) for (PatrolSnapshot.Marker battle : markers) {
                if (!battle.name().startsWith("BATTLE:")
                    && !battle.name().startsWith("BATTLEFIELD:")) continue;
                if (!dimension.equals(battle.dimension())) continue;
                long bx=(long)patrol.x-battle.x(), bz=(long)patrol.z-battle.z();
                if (bx*bx+bz*bz<=128L*128L) {seen=true;break;}
            }
            if(seen || revealAll)markers.add(new PatrolSnapshot.Marker(patrol.id+
                    " ["+patrol.composition+" | "+patrol.strength+" troops]",patrol.dimension,patrol.x,patrol.z,NpcKingdomColors.color(kingdom.name),patrol.veterans.details()+"\nKingdom: "+kingdom.name+"\nCompany: "+patrol.id+"\nTroops: "+patrol.strength+"\nComposition: "+patrol.composition+"\nCrewed artillery: "+operationalArtillery(patrol)+"\nOrders: "+patrol.order+"\nTarget: "+patrol.targetX+", "+patrol.targetZ
                    +"\nDisorganized: "+patrol.disorganizedStacks+" ("+(-2*patrol.disorganizedStacks)+" combat rolls)"
                    +"\nSiege eligible: "+(patrol.disorganizedStacks==0)));
        }
    }
    // Physical NPC units are a temporary view of the saved virtual roster.
    private static final String PHYSICAL_TAG="BannerClaimNpcPatrol";
    private static final String SLOT_TAG="BannerClaimNpcSlot";
    private static final int SPAWN_RADIUS=112;
    private static final Map<UUID,String> ACTIVE_ENTITIES=new HashMap<>();

    private static final String GARRISON_TAG="BannerClaimNpcGarrison";
    private static final Map<UUID,String> ACTIVE_GARRISON_UNITS=new HashMap<>();
    private static final Map<String,Map<Integer,UUID>> GARRISON_ENTITIES=new HashMap<>();
    private static String garrisonKey(Kingdom k,Territory t){return k.kingdomId+":"+t.dimension+":"+t.x+":"+t.z;}
    private static boolean playerNearHolding(ServerLevel level,Territory t){
        for(ServerPlayer player:level.players()){
            long dx=(long)player.getBlockX()-t.x,dz=(long)player.getBlockZ()-t.z;
            if(dx*dx+dz*dz<=(long)SPAWN_RADIUS*SPAWN_RADIUS)return true;
        }
        return false;
    }
    private static void clearGarrisonEntities(ServerLevel level,String key){
        BannerAI.unregister("npc-garrison:"+key);
        Map<Integer,UUID> slots=GARRISON_ENTITIES.remove(key);
        if(slots==null)return;
        for(UUID id:slots.values()){
            ACTIVE_GARRISON_UNITS.remove(id);
            Entity e=level.getEntity(id);
            if(e!=null)e.discard();
        }
    }
    /** HYW scrolls normally equip soldiers when used by a player. Directly creating
     *  the entity bypasses that scroll-use path, so reproduce its equipment setup
     *  BEFORE addFreshEntity (and therefore before the soldier can tick). */
    private static void equipNpcSoldier(Entity entity,ItemStack scroll){
        if(entity==null || scroll.isEmpty())return;
        try{
            Object tier=scroll.getItem().getClass().getMethod("getEquipmentLevel").invoke(scroll.getItem());
            if(tier instanceof Number number)
                entity.getClass().getMethod("setEquipment",int.class).invoke(entity,number.intValue());
        }catch(ReflectiveOperationException | IllegalArgumentException ex){
            BannerClaim.LOGGER.debug("HYW equipment setup unavailable for {}",entity.getType(),ex);
        }
        if(!(entity instanceof LivingEntity living))return;
        ResourceLocation entityId=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if(entityId==null || !"hundred_years_war".equals(entityId.getNamespace()))return;
        boolean archer=entityId.getPath().contains("archer")
            || entity.getClass().getSimpleName().contains("Archer");
        // Minecraft's arrow constructor requires a projectile weapon, even when
        // HYW is only calculating a possible trajectory rather than firing.
        if(archer && !(living.getMainHandItem().getItem() instanceof ProjectileWeaponItem)){
            living.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
        }else if(!archer && living.getMainHandItem().isEmpty()){
            living.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
        }
    }
    private static void repairNpcArcher(Entity entity){
        if(!(entity instanceof LivingEntity living))return;
        ResourceLocation entityId=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if(entityId!=null && "hundred_years_war".equals(entityId.getNamespace())
            && (entityId.getPath().contains("archer") || entity.getClass().getSimpleName().contains("Archer"))
            && !(living.getMainHandItem().getItem() instanceof ProjectileWeaponItem))
            living.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
    }
    private static void updateGarrisons(MinecraftServer server,State s){
        for(Kingdom k:s.kingdoms.values())for(Territory t:k.territories){
            if(!t.claimed||t.pending)continue;
            ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null)continue;
            String key=garrisonKey(k,t);
            boolean near=t.garrisonSoldiers>0&&level.hasChunk(t.x>>4,t.z>>4)&&playerNearHolding(level,t);
            Map<Integer,UUID> slots=GARRISON_ENTITIES.get(key);
            if(!near){if(slots!=null)clearGarrisonEntities(level,key);continue;}
            if(slots==null){slots=new HashMap<>();GARRISON_ENTITIES.put(key,slots);}
            // Garrison soldiers retain their complete editable loadouts after transfer.
            t.reconcileGarrisonRoster();
            int[] siegeFlag=npcSiegePhysical(server,t)?ClaimEvents.npcSiegeFlagForHolding(server,t):null;
            for(int slot=0;slot<t.garrisonSoldiers;slot++){
                if(slots.containsKey(slot)){
                    Entity existing=level.getEntity(slots.get(slot));
                    if(existing!=null)repairNpcArcher(existing);
                    // Preserve the slot for unloaded entities; do not duplicate troops.
                    continue;
                }
                try{
                    MilitaryGarrisonRoster.Soldier soldier=t.garrisonRoster.get(slot);
                    String scrollId=soldier.item();
                    ResourceLocation itemKey=ResourceLocation.tryParse(scrollId);
                    if(itemKey==null||!BuiltInRegistries.ITEM.containsKey(itemKey))continue;
                    ItemStack scroll=new ItemStack(BuiltInRegistries.ITEM.get(itemKey));
                    Object raw=scroll.getItem().getClass().getMethod("getEntityType").invoke(scroll.getItem());
                    if(!(raw instanceof EntityType<?> type))continue;
                    BlockPos spawn=t.towerPlaced?NpcHoldTower.garrisonSpawn(level,t,slot)
                        :new BlockPos(t.x+(slot%5-2)*2,
                            level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,t.x+(slot%5-2)*2,t.z+3+(slot/5)*2),
                            t.z+3+(slot/5)*2);
                    if(spawn==null||!level.hasChunk(spawn.getX()>>4,spawn.getZ()>>4))continue;
                    if(!level.getBlockState(spawn).isAir()||!level.getBlockState(spawn.above()).isAir())continue;
                    Entity entity=type.create(level);
                    if(entity==null)continue;
                    entity.moveTo(spawn.getX()+0.5,spawn.getY(),spawn.getZ()+0.5,0,0);
                    equipNpcSoldier(entity,scroll);
                    FactionBlueprints.apply(entity,soldier.spec);
                    if(soldier.veteranLevel>0){
                        RegimentVeterancy veteran=new RegimentVeterancy();veteran.level=soldier.veteranLevel;
                        veteran.apply(entity,-1);
                    }
                    repairNpcArcher(entity);
                    try{entity.getClass().getMethod("setOwnerUUID",UUID.class).invoke(entity,ClaimEvents.npcOwnerId(k.name));}
                    catch(ReflectiveOperationException ignored){}
                    // Generic kingdom-ID membership survives a realm rename
                    // and works for future non-HYW custom soldiers too.
                    KingdomMobAllegiance.mark(entity,k.kingdomId);
                    entity.getPersistentData().putString(GARRISON_TAG,key);
                    entity.getPersistentData().putInt(SLOT_TAG,slot);
                    ACTIVE_GARRISON_UNITS.put(entity.getUUID(),key);
                    if(level.addFreshEntity(entity))slots.put(slot,entity.getUUID());
                    else ACTIVE_GARRISON_UNITS.remove(entity.getUUID());
                }catch(ReflectiveOperationException|IllegalArgumentException ignored){}
            }
            // Defending HYW garrison troops advance toward the active capture
            // point; otherwise they would remain outside its control radius.
            if(siegeFlag!=null && !slots.isEmpty())
                BannerAI.ensure("npc-garrison:"+key,level,slots.values(),siegeFlag[0],siegeFlag[1]);
            else BannerAI.unregister("npc-garrison:"+key);
        }
    }
    private static NpcPatrol findPatrol(State s,String id){
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:k.patrols)if(p.id.equals(id))return p;
        return null;
    }
    private static boolean nearbyPlayer(ServerLevel level,NpcPatrol p,boolean alreadyDeployed,boolean inBattle){
        // For independent NPC companies, materialize within eight chunks and
        // retain their physical entities until the player is twelve chunks
        // away. Linked battle companies are handled by the engagement graph.
        int radius=alreadyDeployed?192:128;
        for(ServerPlayer player:level.players()){
            long dx=(long)player.getBlockX()-p.x,dz=(long)player.getBlockZ()-p.z;
            if(dx*dx+dz*dz<=(long)radius*radius)return true;
        }
        return false;
    }
    private static boolean spawnPhysical(ServerLevel level,Kingdom kingdom,NpcPatrol p){
        return spawnPhysical(level,kingdom,p,p.x,p.z);
    }
    private static boolean spawnPhysical(ServerLevel level,Kingdom kingdom,NpcPatrol p,int baseX,int baseZ){
        if(p.deployed||p.roster.isEmpty()||!level.hasChunk(baseX>>4,baseZ>>4))return false;
        // Every slot must be valid and in a loaded, non-ocean chunk BEFORE
        // spawning even one HYW unit. This includes cannons and their engineers.
        if(!canDeployBattleCompany(level.getServer(),p,baseX,baseZ))return false;
        int spawned=0;
        for(int slot=0;slot<p.roster.size();slot++){
            String id=p.roster.get(slot);
            if(id.isEmpty())continue;
            try{
                ResourceLocation itemKey=ResourceLocation.tryParse(id);
                if(itemKey==null||!BuiltInRegistries.ITEM.containsKey(itemKey))continue;
                ItemStack scroll=new ItemStack(BuiltInRegistries.ITEM.get(itemKey));
                Object raw=scroll.getItem().getClass().getMethod("getEntityType").invoke(scroll.getItem());
                if(!(raw instanceof EntityType<?> type))continue;
                int columns=RegimentFormationKernel.columns(Math.max(1,p.roster.size()));
            int rows=RegimentFormationKernel.rows(Math.max(1,p.roster.size()),columns);
            double[] offset=RegimentFormationGeometry.slotOffset(p.formation,slot,slot/columns,columns,rows,p.roster.size());
            int x=(int)Math.floor(baseX+.5+offset[0]),z=(int)Math.floor(baseZ+.5+offset[1]);
                if(!level.hasChunk(x>>4,z>>4))continue;
                Entity entity=type.create(level);
                if(entity==null)continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                entity.moveTo(x+0.5,y,z+0.5,0,0);
                UUID owner=ClaimEvents.npcOwnerId(kingdom.name);
                try{entity.getClass().getMethod("setOwnerUUID",UUID.class).invoke(entity,owner);}catch(ReflectiveOperationException ignored){}
                if(!siegeWeapon(id))equipNpcSoldier(entity,scroll);
                KingdomMobAllegiance.mark(entity,kingdom.kingdomId);
                entity.getPersistentData().putString(PHYSICAL_TAG,p.id);
                entity.getPersistentData().putInt(SLOT_TAG,slot);
                if(slot<p.unitSpecs.size()){
                    FactionBlueprints.apply(entity,p.unitSpecs.get(slot));
                    repairNpcArcher(entity); // Preserve HYW ranged AI's required projectile weapon.
                }
                p.veterans.apply(entity,slot);
                ACTIVE_ENTITIES.put(entity.getUUID(),p.id);
                if(level.addFreshEntity(entity)){
                    p.deployedUnits.put(slot,entity.getUUID());
                    spawned++;
                }else ACTIVE_ENTITIES.remove(entity.getUUID());
            }catch(ReflectiveOperationException|IllegalArgumentException ignored){}
        }
        if(spawned!=p.strength){
            // Failed HYW spawns must not leave half a company in the world.
            for(UUID id:p.deployedUnits.values()){
                ACTIVE_ENTITIES.remove(id);
                Entity entity=level.getEntity(id);
                if(entity!=null)entity.discard();
            }
            p.deployedUnits.clear();p.deployed=false;
            return false;
        }
        p.deployed=true;
        if(p.deployed){
            if("battery".equals(p.formation))RegimentArtilleryCrew.assign(level,p.deployedUnits);
            BannerAI.register("npc:"+p.id,level,p.deployedUnits.values(),p.targetX,p.targetZ);
            BannerAI.labFormation("npc:"+p.id,p.formation);
            BannerAI.refresh("npc:"+p.id,p.targetX,p.targetZ,
                !"HOLD".equals(p.order) && distSq(p.x,p.z,p.targetX,p.targetZ)>16L*16L);
        }
        return p.deployed;
    }
    /** A battlefield must be able to materialize every surviving roster slot, or none.
     * Do not generate chunks, accept ocean positions, or silently omit siege units. */
    static boolean canDeployBattleCompany(MinecraftServer server,NpcPatrol p,int baseX,int baseZ){
        ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
        if(dim==null||p.strength<=0||p.roster.isEmpty())return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null||RegimentBiomeRules.isOceanBiome(level,p.x,p.z)
            ||RegimentBiomeRules.isOceanBiome(level,baseX,baseZ))return false;
        int expected=0;
        for(int slot=0;slot<p.roster.size();slot++){
            String id=p.roster.get(slot);
            if(id.isEmpty())continue; // A casualty is no longer a soldier.
            // A unit without a physical HYW spawn type makes the whole zone virtual.
            int columns=RegimentFormationKernel.columns(Math.max(1,p.roster.size()));
            int rows=RegimentFormationKernel.rows(Math.max(1,p.roster.size()),columns);
            double[] offset=RegimentFormationGeometry.slotOffset(p.formation,slot,slot/columns,columns,rows,p.roster.size());
            int x=(int)Math.floor(baseX+.5+offset[0]),z=(int)Math.floor(baseZ+.5+offset[1]);
            if(!level.hasChunk(x>>4,z>>4)||RegimentBiomeRules.isOceanBiome(level,x,z))return false;
            try{
                ResourceLocation key=ResourceLocation.tryParse(id);
                if(key==null||!BuiltInRegistries.ITEM.containsKey(key))return false;
                ItemStack scroll=new ItemStack(BuiltInRegistries.ITEM.get(key));
                Object raw=scroll.getItem().getClass().getMethod("getEntityType").invoke(scroll.getItem());
                if(!(raw instanceof EntityType<?>))return false;
            }catch(ReflectiveOperationException|IllegalArgumentException e){return false;}
            expected++;
        }
        return expected>0 && expected==p.strength;
    }
    /** Called by the single-per-player battlezone scheduler, not by ordinary proximity spawning. */
    static boolean deployBattleCompany(MinecraftServer server,Kingdom kingdom,NpcPatrol p,int baseX,int baseZ){
        ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
        if(dim==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null||!canDeployBattleCompany(server,p,baseX,baseZ))return false;
        boolean complete=spawnPhysical(level,kingdom,p,baseX,baseZ)
            && p.deployedUnits.size()==p.strength;
        // NPC siege attackers receive HYW attack-move to the active red flag.
        // Ordinary battle companies keep their independent local battle AI.
        int[] objective=ClaimEvents.npcSiegeFlagForCompany(server,kingdom.name,p.dimension,p.x,p.z);
        if(complete&&objective!=null){
            if("battery".equals(p.formation))RegimentArtilleryCrew.assign(level,p.deployedUnits);
            BannerAI.register("npc:"+p.id,level,p.deployedUnits.values(),objective[0],objective[1]);
            BannerAI.labFormation("npc:"+p.id,p.formation);}
        else BannerAI.unregister("npc:"+p.id);
        return complete;
    }
    /** Retain the true last position reached by this company's live troops. */
    static void virtualizeBattleCompany(MinecraftServer server,NpcPatrol p){
        ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
        if(dim==null)return;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)return;
        if(p.deployed)virtualizePhysical(level,p);
        state(server).setDirty();
    }
    private static void virtualizePhysical(ServerLevel level,NpcPatrol p){
        BannerAI.unregister("npc:"+p.id);
        // Anchor the virtual route to the soldiers' actual location, never teleport it forward.
        double sx=0,sz=0;int n=0;
        for(UUID id:p.deployedUnits.values()){
            Entity soldier=level.getEntity(id);
            if(soldier!=null&&soldier.isAlive()){sx+=soldier.getX();sz+=soldier.getZ();n++;}
        }
        if(n>0){
            p.x=(int)Math.round(sx/n);p.z=(int)Math.round(sz/n);
            state(level.getServer()).setDirty();
        }
        // Missing UUIDs may be in unloaded chunks; they are NOT considered deaths.
        for(UUID id:p.deployedUnits.values()){
            ACTIVE_ENTITIES.remove(id);
            Entity entity=level.getEntity(id);
            if(entity!=null)entity.discard();
        }
        p.deployedUnits.clear();p.deployed=false;
        // Dead physical roster slots are compacted only after virtualization,
        // so paid replenishment works without changing live entity slot IDs.
        if(p.veterans.heroAlive()){
            int shift=0;for(int i=0;i<Math.min(p.veterans.heroSlot,p.roster.size());i++)if(p.roster.get(i).isEmpty())shift++;
            p.veterans.heroSlot-=shift;
        }
        for(int i=p.roster.size()-1;i>=0;i--)if(p.roster.get(i).isEmpty()){
            p.roster.remove(i);if(i<p.soldierIds.size())p.soldierIds.remove(i);
            if(i<p.soldierVeteranLevels.size())p.soldierVeteranLevels.remove(i);
            if(i<p.soldierVeteranExperience.size())p.soldierVeteranExperience.remove(i);
            if(i<p.unitSpecs.size())p.unitSpecs.remove(i);
        }
        p.strength=p.roster.size();
    }
    private static void updatePhysical(MinecraftServer server,State s){
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:new ArrayList<>(k.patrols)){
            ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null)continue;
            boolean inBattle=engaged(server,s,p);
            if(!inBattle&&!p.veterans.encounter.isEmpty())p.veterans.encounter("");
            // The central battlezone scheduler deploys/virtualizes the whole field
            // as a single transaction; individual NPC proximity logic must not interfere.
            if(PatrolManager.isNpcBattlezoneParticipant(p.id)){
                if(p.deployed){
                    double sx=0,sz=0;int n=0;
                    for(UUID id:p.deployedUnits.values()){
                        Entity soldier=level.getEntity(id);
                        if(soldier!=null&&soldier.isAlive()){sx+=soldier.getX();sz+=soldier.getZ();n++;}
                    }
                    if(n>0){int xx=(int)Math.round(sx/n),zz=(int)Math.round(sz/n);
                        if(p.x!=xx||p.z!=zz){p.x=xx;p.z=zz;s.setDirty();}}
                    BannerAI.ensure("npc:"+p.id,level,p.deployedUnits.values(),p.targetX,p.targetZ);
                    // Keep the kingdom's own movement order authoritative in
                    // a Battlefield. No forced halt or synthetic deployment line:
                    // advancing, reinforcing and withdrawing all use BannerAI.
                    boolean moving=!"HOLD".equals(p.order)
                        && distSq(p.x,p.z,p.targetX,p.targetZ)>16L*16L;
                    BannerAI.refresh("npc:"+p.id,p.targetX,p.targetZ,moving);
                }else BannerAI.unregister("npc:"+p.id);
                continue;
            }
            if(p.deployed){
                // The map and proximity checks track the *physical* soldiers as they march.
                // Never advance them virtually while players are watching.
                if(!inBattle){
                    double xx=0,zz=0;int n=0;
                    for(UUID id:p.deployedUnits.values()){
                        Entity soldier=level.getEntity(id);
                        if(soldier!=null&&soldier.isAlive()){
                            xx+=soldier.getX();zz+=soldier.getZ();n++;
                        }
                    }
                    if(n>0){
                        int nx=(int)Math.round(xx/n),nz=(int)Math.round(zz/n);
                        if(p.x!=nx||p.z!=nz){p.x=nx;p.z=nz;s.setDirty();}
                    }
                }
                // If a physical company marches into an ocean biome, remove
                // its entities and let the saved virtual company keep travelling.
                if(RegimentBiomeRules.isOceanBiome(level,p.x,p.z)){
                    virtualizePhysical(level,p);s.setDirty();
                    continue;
                }
                boolean marching=!"HOLD".equals(p.order)
                    && !inBattle
                    && distSq(p.x,p.z,p.targetX,p.targetZ)>16L*16L;
                BannerAI.ensure("npc:"+p.id,level,p.deployedUnits.values(),p.targetX,p.targetZ);
                BannerAI.refresh("npc:"+p.id,p.targetX,p.targetZ,marching);
                if(!RegimentChunkloadTest.isPinned("npc:"+p.id)
                    && !nearbyPlayer(level,p,true,inBattle)){
                    virtualizePhysical(level,p);
                }
            }else if(nearbyPlayer(level,p,false,inBattle)){
                // Deploy every eligible nearby NPC company. No global physicalization cap.
                spawnPhysical(level,k,p);
            }
        }
    }
    @SubscribeEvent public void onNpcDeath(LivingDeathEvent event){
        LivingEntity entity=event.getEntity();
        if(!(entity.level() instanceof ServerLevel level))return;
        String garrison=entity.getPersistentData().getString(GARRISON_TAG);
        if(!garrison.isEmpty()&&garrison.equals(ACTIVE_GARRISON_UNITS.remove(entity.getUUID()))){
            State gs=state(level.getServer());
            Map<Integer,UUID> slots=GARRISON_ENTITIES.get(garrison);
            if(slots!=null){
                Integer deadSlot=null;
                for(var entry:slots.entrySet())if(entry.getValue().equals(entity.getUUID())){deadSlot=entry.getKey();break;}
                if(deadSlot!=null){
                    slots.remove(deadSlot);
                    // Move the final physical guard into the vacancy, as with the
                    // roster below. Preserve entity-slot parity for later deaths.
                    int oldMax=slots.isEmpty()?-1:Collections.max(slots.keySet());
                    if(oldMax>deadSlot){
                        UUID survivor=slots.remove(oldMax);
                        slots.put(deadSlot,survivor);
                        Entity live=level.getEntity(survivor);
                        if(live!=null)live.getPersistentData().putInt(SLOT_TAG,deadSlot);
                    }
                }
            }
            for(Kingdom kingdom:gs.kingdoms.values())for(Territory holding:kingdom.territories)
                if(garrisonKey(kingdom,holding).equals(garrison)){
                    int killed=entity.getPersistentData().getInt(SLOT_TAG);
                    holding.reconcileGarrisonRoster();
                    if(killed>=0&&killed<holding.garrisonRoster.size()){
                        int last=holding.garrisonRoster.size()-1;
                        if(killed<last)holding.garrisonRoster.set(killed,holding.garrisonRoster.get(last));
                        holding.garrisonRoster.remove(last);
                    }
                    holding.garrisonSoldiers=holding.garrisonRoster.size();
                    // Killing a subject is a grave diplomatic incident whether
                    // the victim is a villager, a garrison guard or a soldier.
                    java.util.UUID killer=TerritoryConduct.playerKiller(event,level);
                    if(killer!=null)TerritoryConduct.subjectKilled(level,killer,
                        "npc:"+kingdom.name.toLowerCase(java.util.Locale.ROOT));
                    // Garrison casualties alone do not cause war weariness.
                    gs.setDirty();return;
                }
        }
        String id=entity.getPersistentData().getString(PHYSICAL_TAG);
        if(id.isEmpty()||!ACTIVE_ENTITIES.containsKey(entity.getUUID()))return;
        State s=state(level.getServer());
        NpcPatrol p=findPatrol(s,id);
        if(p==null)return;
        int slot=entity.getPersistentData().getInt(SLOT_TAG);
        boolean heroFell=p.veterans.heroAlive()&&slot==p.veterans.heroSlot;
        if(!entity.getUUID().equals(p.deployedUnits.remove(slot)))return;
        ACTIVE_ENTITIES.remove(entity.getUUID());
        Kingdom losingKingdom=owner(s,p);
        java.util.UUID killer=TerritoryConduct.playerKiller(event,level);
        if(killer!=null&&losingKingdom!=null)
            TerritoryConduct.subjectKilled(level,killer,
                "npc:"+losingKingdom.name.toLowerCase(java.util.Locale.ROOT));
        if(slot>=0&&slot<p.roster.size()){
            if(slot!=p.veterans.heroSlot)p.veterans.fallenItem=p.roster.get(slot);
            heroCasualty(level.getServer(),p,slot);
            p.veterans.lostSlot(slot,false);p.roster.set(slot,"");
        }
        p.strength=(int)p.roster.stream().filter(x->!x.isEmpty()).count();
        if(heroFell)for(var survivor:p.deployedUnits.entrySet()){
            Entity unit=level.getEntity(survivor.getValue());if(unit!=null)p.veterans.apply(unit,survivor.getKey());
        }
        if(p.strength==0){
            if(losingKingdom!=null)PatrolManager.physicalVictory(level.getServer(),event.getSource().getEntity(),ClaimEvents.npcOwnerId(losingKingdom.name));
            // Attribute the destruction of the whole company once, not every
            // individual soldier casualty, to the attacking player/kingdom.
            net.minecraft.world.entity.Entity deathSourceEntity=event.getSource().getEntity();
            java.util.UUID playerActor=deathSourceEntity instanceof net.minecraft.server.level.ServerPlayer sp
                ?sp.getUUID():deathSourceEntity instanceof net.minecraft.world.entity.OwnableEntity owned
                ?owned.getOwnerUUID():null;
            if(playerActor!=null&&losingKingdom!=null)
                DiplomacyManager.recordHostileAction(level.getServer(),playerActor,
                    "npc:"+losingKingdom.name.toLowerCase(Locale.ROOT),
                    DiplomacyManager.companyLossPenalty(losingKingdom,p.dimension,p.x,p.z));
            // Exactly one force-size-scaled loss when the last soldier dies.
            companyDestroyed(level.getServer(),losingKingdom,p);
            virtualizePhysical(level,p);
            for(Kingdom k:s.kingdoms.values())if(k.patrols.remove(p)){
                if(p.home>=0&&p.home<k.territories.size()){
                    Territory t=k.territories.get(p.home);t.active=Math.max(0,t.active-1);
                }
                break;
            }
        }
        s.setDirty();
    }
    @SubscribeEvent public void onNpcEntityJoin(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel))return;
        Entity entity=event.getEntity();
        String id=entity.getPersistentData().getString(PHYSICAL_TAG);
        if(!id.isEmpty()&&!ACTIVE_ENTITIES.containsKey(entity.getUUID()))event.setCanceled(true);
        String garrison=entity.getPersistentData().getString(GARRISON_TAG);
        if(!garrison.isEmpty()&&!garrison.equals(ACTIVE_GARRISON_UNITS.get(entity.getUUID())))event.setCanceled(true);
    }
    static int physicalDebug(CommandSourceStack src,String kingdom,String patrolId){
        Kingdom k=kingdom(src,kingdom);
        for(NpcPatrol p:k.patrols)if(p.id.equalsIgnoreCase(patrolId)){
            return reply(src,p.id+" physical="+p.deployed+" loaded soldiers="+p.deployedUnits.size()+" roster survivors="+p.strength+" (no global NPC regiment cap)");
        }
        throw new IllegalArgumentException("Unknown patrol: "+patrolId);
    }
    static int physicalForce(CommandSourceStack src,String kingdom,String patrolId,boolean spawn){
        Kingdom k=kingdom(src,kingdom);State s=state(src.getServer());
        for(NpcPatrol p:k.patrols)if(p.id.equalsIgnoreCase(patrolId)){
            ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
            if(dim==null)throw new IllegalArgumentException("Invalid patrol dimension");
            ServerLevel level=src.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null)throw new IllegalArgumentException("Dimension unavailable");
            if(PatrolManager.isNpcBattlezoneParticipant(p.id))
                throw new IllegalArgumentException("Battlezone deployment is controlled as a complete group");
            if(spawn){
                if(!spawnPhysical(level,k,p))throw new IllegalArgumentException("Could not spawn: ocean biome, destination not loaded, no valid HYW scrolls, or already deployed");
            }else virtualizePhysical(level,p);
            return physicalDebug(src,kingdom,patrolId);
        }
        throw new IllegalArgumentException("Unknown patrol: "+patrolId);
    }
    // NPC/player skirmishes default to ON, but the admin preference persists per world.
    static boolean skirmishesEnabled(MinecraftServer server){return enabled && state(server).skirmishes;}
    static int toggleSkirmishes(CommandSourceStack src,String mode){
        if(!mode.equalsIgnoreCase("on")&&!mode.equalsIgnoreCase("off"))throw new IllegalArgumentException("Use on or off");
        State s=state(src.getServer());s.skirmishes=mode.equalsIgnoreCase("on");s.setDirty();
        return reply(src,"NPC/player virtual skirmishes "+(s.skirmishes?"ON":"OFF"));
    }
    /** Do not lose named hero identity during compact or physical NPC losses. */
    private static void heroCasualty(MinecraftServer server,NpcPatrol patrol,int slot){
        if(slot<0||slot>=patrol.roster.size()||!patrol.veterans.heroAlive()
            ||patrol.veterans.heroSlot!=slot)return;
        State state=state(server);
        Kingdom owner=owner(state,patrol);
        if(owner==null)return;
        patrol.reconcileSoldierIds();
        FactionBlueprints.UnitSpec spec=slot<patrol.unitSpecs.size()
            ?patrol.unitSpecs.get(slot):null;
        if(spec==null)spec=new FactionBlueprints.UnitSpec(patrol.roster.get(slot));
        HeroRecovery.fall(server,patrol.veterans,slot,owner.kingdomId,owner.name,
            patrol.dimension,patrol.x,patrol.z,spec,patrol.soldierIds.get(slot),null);
    }

    /** A recovered NPC hero returns as a one-soldier virtual company at the
     * closest peaceful owned holding, without minting replacement troops. */
    static boolean returnHero(MinecraftServer server,CompoundTag entry){
        String ownerName=entry.getString("npc");
        State state=state(server);
        Kingdom kingdom=state.kingdoms.get(ownerName.toLowerCase(java.util.Locale.ROOT));
        if(kingdom==null||!entry.hasUUID("owner")
            ||!kingdom.kingdomId.equals(entry.getUUID("owner")))return false;
        if(kingdom.patrols.size()>=companyCap(kingdom))return false;
        Territory destination=null;int home=-1;long shortest=Long.MAX_VALUE;
        for(int i=0;i<kingdom.territories.size();i++){
            Territory hold=kingdom.territories.get(i);
            if(!hold.claimed||!hold.dimension.equals(entry.getString("dimension"))
                ||!hold.npcSiegeAttacker.isEmpty()||hold.active>=localDeploymentCap(hold))continue;
            long dx=(long)hold.x-entry.getInt("x"),dz=(long)hold.z-entry.getInt("z");
            long distance=dx*dx+dz*dz;
            if(distance<shortest){destination=hold;home=i;shortest=distance;}
        }
        if(destination==null)return false;
        RegimentVeterancy hero=RegimentVeterancy.load(entry.getCompound("hero"));
        FactionBlueprints.UnitSpec spec;
        try{spec=FactionBlueprints.GSON.fromJson(entry.getString("spec"),FactionBlueprints.UnitSpec.class);}
        catch(RuntimeException malformed){spec=null;}
        if(spec==null||spec.item==null||spec.item.isBlank())
            spec=new FactionBlueprints.UnitSpec("hundred_years_war:scroll_warrior");
        NpcPatrol returned=new NpcPatrol(kingdom.name+" Returned "+(++kingdom.patrolSerial),
            destination,home,"LINE");
        returned.roster.add(spec.item);
        returned.soldierIds.add(entry.getUUID("soldier"));
        returned.unitSpecs.add(spec.copy());
        returned.veterans=hero;hero.heroSlot=0;hero.rebuilding=true;
        returned.strength=1;returned.formation="square";
        returned.soldierVeteranLevels.add(hero.level);
        returned.soldierVeteranExperience.add(hero.experience);
        kingdom.patrols.add(returned);destination.active++;
        chooseTarget(kingdom,returned);
        record(kingdom,"MILITARY HERO RECOVERED: "+hero.heroName+
            " returned to "+destination.name+" after injury");
        state.setDirty();return true;
    }

    /** Return a snapshot to avoid modifying kingdom state while iterating player companies. */
    static List<NpcPatrol> nearbyEnemyPatrols(MinecraftServer server,String dimension,int x,int z,int radius){
        List<NpcPatrol> found=new ArrayList<>();
        if(!enabled)return found;
        long radiusSq=(long)radius*radius;
        for(Kingdom k:state(server).kingdoms.values())for(NpcPatrol p:k.patrols){
            long dx=(long)p.x-x,dz=(long)p.z-z;
            if(p.strength>0&&!p.deployed&&!p.roster.isEmpty()&&p.dimension.equals(dimension)&&dx*dx+dz*dz<=radiusSq)found.add(p);
        }
        return found;
    }
    /** A casualty permanently removes one roster slot; never replenishes it for free. */
    static boolean npcCasualty(MinecraftServer server,NpcPatrol patrol){
        if(patrol.roster.isEmpty()||patrol.deployed)return false;
        int deadSlot=server.overworld().random.nextInt(patrol.roster.size());
        if(deadSlot!=patrol.veterans.heroSlot)patrol.veterans.fallenItem=patrol.roster.get(deadSlot);
        heroCasualty(server,patrol,deadSlot);
        patrol.veterans.lostSlot(deadSlot,true);
        patrol.roster.remove(deadSlot);if(deadSlot<patrol.soldierIds.size())patrol.soldierIds.remove(deadSlot);
        if(deadSlot<patrol.unitSpecs.size())patrol.unitSpecs.remove(deadSlot);
        patrol.strength=patrol.roster.size();
        if(patrol.roster.isEmpty()){
            for(Kingdom k:state(server).kingdoms.values())if(k.patrols.remove(patrol)){
                if(patrol.home>=0&&patrol.home<k.territories.size())k.territories.get(patrol.home).active=Math.max(0,k.territories.get(patrol.home).active-1);
                break;
            }
        }
        state(server).setDirty();return true;
    }
    static int testCasualty(CommandSourceStack src,String name,String id){
        Kingdom k=kingdom(src,name);
        for(NpcPatrol p:new ArrayList<>(k.patrols))if(p.id.equalsIgnoreCase(id)){
            npcCasualty(src.getServer(),p);
            return reply(src,"Applied one permanent casualty to "+id+"; survivors="+p.roster.size());
        }
        throw new IllegalArgumentException("Unknown patrol "+id);
    }
    static int patrolRoster(CommandSourceStack src,String name,String id){Kingdom k=kingdom(src,name);for(NpcPatrol p:k.patrols)if(p.id.equalsIgnoreCase(id)){StringBuilder b=new StringBuilder(p.id+" ["+p.composition+"] "+p.roster.size()+" HYW recruitment items:");for(int i=0;i<p.roster.size();i++)b.append("\n").append(i+1).append(". ").append(p.roster.get(i));return reply(src,b.toString());}throw new IllegalArgumentException("Unknown patrol "+id);}
    static int patrolList(CommandSourceStack src,String name){Kingdom k=kingdom(src,name);StringBuilder b=new StringBuilder(k.name+" patrols: "+k.patrols.size());for(NpcPatrol p:k.patrols)b.append("\n").append(p.id).append(" home=").append(p.home).append(" ").append(p.composition).append(" ").append(p.order).append(" at ").append(p.x).append(",").append(p.z).append(" target ").append(p.targetX).append(",").append(p.targetZ).append(" strength=").append(p.strength).append(" deployed=").append(p.deployed).append(" ai=").append(k.ai).append(" destinationAssigned=").append(p.x!=p.targetX||p.z!=p.targetZ);return reply(src,b.toString());}
    static int patrolOrder(CommandSourceStack src,String name,String id,String order){Kingdom k=kingdom(src,name);for(NpcPatrol p:k.patrols)if(p.id.equalsIgnoreCase(id)){if(!order.equalsIgnoreCase("HOLD")&&!order.equalsIgnoreCase("TERRITORY"))throw new IllegalArgumentException("Use HOLD or TERRITORY");p.order=order.toUpperCase(Locale.ROOT);if(p.order.equals("TERRITORY"))chooseTarget(k,p);state(src.getServer()).setDirty();return reply(src,p.id+" order "+p.order);}throw new IllegalArgumentException("Unknown patrol "+id);}
    /** These are paid purchases, with the same blockade/capacity rules as ordinary recruitment. */
    private static void applyEdictInvestments(MinecraftServer server,State state,Kingdom k,int reserve){
        if(edict(k,NpcEdicts.Policy.RECONSTRUCTION)||edict(k,NpcEdicts.Policy.FRONTIER_DEFENSE)){
            List<Territory> holdings=new ArrayList<>(k.territories);
            holdings.sort(Comparator.comparingInt((Territory t)->incomingStrength(server,state,k,t)).reversed());
            int price=cost(SOLDIER_COST,k,"recruit");
            if(edict(k,NpcEdicts.Policy.FRONTIER_DEFENSE))price=(price*115+99)/100;
            int eligible=0,edictGarrisonBought=0;
            for(Territory t:holdings){
                if(!t.claimed||!canRecruitAt(server,state,k,t))continue;
                if(edict(k,NpcEdicts.Policy.FRONTIER_DEFENSE)&&
                    (incomingStrength(server,state,k,t)<=0||eligible++>=3))continue;
                int needed=Math.max(0,Math.min(garrisonCapacity(t),t.garrisonPolicyTarget)-t.garrisonSoldiers);
                boolean imminent=holdingThreat(server,state,k,t).imminent();
                int localPrice=HoldingInfrastructure.discounted(price,t.infrastructure.effect("recruitDiscount"));
                int netBefore=holdingIncome(k)+activeTradeIncome(state,k)-netEconomicUpkeep(k)
                    -foreignUpkeep(state,k)-edictUpkeep(k);
                if(!KingdomBudgetPolicy.garrisonRehire(simulationNow(server),
                    t.lastGarrisonDownsizeTick,netBefore,k.treasury,reserve,imminent))continue;
                int allowance=NpcKingdomStability.garrisonPurchaseAllowance(k.treasury,reserve,
                    holdingIncome(k)+activeTradeIncome(state,k),netEconomicUpkeep(k)+
                    foreignUpkeep(state,k)+edictUpkeep(k),localPrice,imminent,needed);
                int amount=Math.min(Math.max(0,10-edictGarrisonBought),allowance);
                if(amount>0){t.garrisonSoldiers+=amount;k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (amount*localPrice)),"NpcKingdomManager.java:3625");
                    edictGarrisonBought+=amount;
                    record(k,"MILITARY EDICT: prioritized "+amount+" paid garrison replacements at "+t.name);}
                if(edict(k,NpcEdicts.Policy.RECONSTRUCTION)&&
                    holdingIncome(k)+activeTradeIncome(state,k)>
                        netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k)
                    &&k.treasury>=reserve+Math.max(300,netEconomicUpkeep(k)*2)){
                    // Restore an additional paid reserve for future recovery, never above the true holding cap.
                    int wanted=Math.min(t.capacity,t.garrisonLevel*15);
                    int count=Math.min(Math.max(0,wanted-t.reserve),Math.max(0,(k.treasury-reserve)/localPrice));
                    if(count>0){t.reserve+=count;k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (count*localPrice)),"NpcKingdomManager.java:3635");
                        record(k,"MILITARY RECONSTRUCTION: purchased "+count+" reserve soldiers at "+t.name);}
                }
            }
        }
        if(edict(k,NpcEdicts.Policy.ARTILLERY_COMMISSION)){
            int converted=0;
            int desired=0;
            EdictCommitment commission=k.edicts.get(NpcEdicts.Policy.ARTILLERY_COMMISSION);
            for(Kingdom enemy:state.kingdoms.values())if(enemy!=k)
                for(Territory t:enemy.territories)if(commission.target.equals(enemy.name+":"+holdingKey(t)))
                    desired=Math.min(6,Math.max(2,fortificationBonus(t)));
            int equipped=k.patrols.stream().mapToInt(NpcKingdomManager::operationalArtillery).sum();
            for(NpcPatrol p:k.patrols){
                if(equipped>=desired)break;
                if(converted>=2)break;
                if(p.deployed||p.reliefSortie||p.veterans.heroAlive()||p.home<0||p.home>=k.territories.size()
                    ||p.strength!=RegimentTypes.plannedCount(p.composition)||operationalArtillery(p)>0||engaged(server,state,p))continue;
                Territory home=k.territories.get(p.home);
                if(!home.dimension.equals(p.dimension)||!canRecruitAt(server,state,k,home)
                    ||distSq(p.x,p.z,home.x,home.z)>192L*192L)continue;
                int price=(cost(artilleryRecruitSurcharge("ARTILLERY"),k,"recruit")*120+99)/100;
                if(k.treasury-price<reserve)break;
                // Re-equip the same ten soldiers; crew are part of the ten, not free new manpower.
                NpcPatrol template=new NpcPatrol(p.id,home,p.home,"ARTILLERY");generateRoster(k,template);
                p.roster.clear();p.roster.addAll(template.roster);p.unitSpecs.clear();p.designName="";p.composition="ARTILLERY";
                k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (price)),"NpcKingdomManager.java:3661");converted++;equipped+=operationalArtillery(p);
                record(k,"MILITARY ARTILLERY COMMISSION: re-equipped "+p.id+" with paid weapons and crews for "+price);
            }
        }
    }

    /** Fees are committed up front; expiry never silently refunds a broken policy. */
    static final class EdictCommitment {
        int remaining,fees,coverage; String target="",partner=""; boolean benefit=true;
        boolean advance(){
            if(remaining<=0)return false;
            int previous=remaining--;fees=fees*remaining/previous;
            return remaining>0;
        }
        CompoundTag save(NpcEdicts.Policy p){
            CompoundTag n=new CompoundTag();n.putString("policy",p.name());n.putInt("remaining",remaining);
            n.putInt("fees",fees);n.putInt("coverage",coverage);n.putString("target",target);
            n.putString("partner",partner);n.putBoolean("benefit",benefit);return n;
        }
        static EdictCommitment load(CompoundTag n,NpcEdicts.Policy p){
            EdictCommitment c=new EdictCommitment();c.remaining=Integer.MAX_VALUE;
            c.fees=Math.max(0,n.getInt("fees"));c.coverage=Math.max(0,Math.min(1000000,n.getInt("coverage")));
            c.target=n.getString("target");c.partner=n.getString("partner");c.benefit=n.getBoolean("benefit");return c;
        }
    }
    private static boolean edict(Kingdom k,NpcEdicts.Policy p){
        EdictCommitment c=k.edicts.get(p);return c!=null&&c.remaining>0&&c.benefit;
    }
    private static boolean compactPartner(Kingdom k,String name){
        EdictCommitment c=k.edicts.get(NpcEdicts.Policy.MERCHANT_COMPACT);
        return edict(k,NpcEdicts.Policy.MERCHANT_COMPACT)&&Arrays.stream(c.partner.split("\\|"))
            .anyMatch(name::equalsIgnoreCase);
    }
    private static int compactTradeValue(State state,Kingdom k){
        return state.tradeRoutes.values().stream().filter(r->r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name))
            .mapToInt(r->percent(r.lastProfit,mod(k,"trade"))).sorted().skip(Math.max(0,
                state.tradeRoutes.values().stream().filter(r->r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name)).count()-2)).sum();
    }
    private static int tradeProfit(Kingdom k,String partner,int profit){
        int normal=percent(profit,mod(k,"trade"));
        normal=normal*(100+Math.min(150,infrastructureBest(k,"tradePercent")))/100;
        return compactPartner(k,partner)?normal*125/100:normal;
    }
    private static int grossUpkeep(Kingdom k){
        int count=k.patrols.size(),soldiers=0,garrison=0;
        int savings=0;
        for(NpcPatrol p:k.patrols)soldiers+=Math.max(0,p.strength);
        for(NpcPatrol p:k.patrols)if(p.veterans.has("Quartermaster"))savings+=Math.max(1,(int)Math.ceil((3+p.strength/10.0)*.2));
        for(Territory t:k.territories)garrison+=Math.max(0,
            t.garrisonSoldiers*(100-Math.min(65,t.infrastructure.effect("garrisonUpkeepDiscount")))/100);
        int h=k.territories.size();
        return percent(Math.max(0,count*3+count*count/20+(soldiers+garrison)/10+Math.max(0,(h-1)*3)-savings),mod(k,"upkeep"));
    }
    private static int militaryUpkeep(Kingdom k){
        int h=k.territories.size();
        return Math.max(0,grossUpkeep(k)-percent(Math.max(0,(h-1)*3),mod(k,"upkeep")));
    }
    private static int supplyCovered(Kingdom k){
        EdictCommitment c=k.edicts.get(NpcEdicts.Policy.SUPPLY_CONTRACTS);
        return edict(k,NpcEdicts.Policy.SUPPLY_CONTRACTS)?Math.min(militaryUpkeep(k),c.coverage):0;
    }
    /** Campaign funding prioritizes a target; it never forbids other objectives. */
    private static boolean permittedObjective(Kingdom k,Kingdom enemy,Territory t){
        // Defense in depth: all campaign and audit callers obey the same
        // final-capital-only restriction as real combat resolution.
        return t!=null&&t.claimed&&siegeTarget(k,enemy,t);
    }
    /** Move only idle virtual soldiers into real available reserve capacity. No refunds or cloning. */
    private static int transferToReserves(MinecraftServer server,State state,Kingdom k,int desired,boolean paid){
        int moved=0;
        for(NpcPatrol p:new ArrayList<>(k.patrols)){
            if(moved>=desired)break;
            if(p.deployed||p.reliefSortie||p.strength<=0||engaged(server,state,p)
                ||!"TERRITORY".equals(p.order)||p.home<0||p.home>=k.territories.size())continue;
            Territory home=k.territories.get(p.home);
            if(!home.claimed||!home.dimension.equals(p.dimension)||distSq(home.x,home.z,p.x,p.z)>192L*192L
                ||holdingThreat(server,state,k,home).attackers()>0||home.capacity-home.reserve<p.strength
                ||(paid&&k.treasury<p.strength))continue;
            int count=p.strength;
            if(paid)k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (count)),"NpcKingdomManager.java:3734");
            home.reserve+=count;home.active=Math.max(0,home.active-1);k.patrols.remove(p);moved+=count;
            record(k,"MILITARY EDICT: "+p.id+" transferred "+count+" existing soldiers into "+home.name+" reserves");
        }
        return moved;
    }
    /** Existing simulation maps only: no chunk loads, entity scans or tick-time policy searches. */
    private static void reviewEdicts(MinecraftServer server,State state,Kingdom k){
        long now=simulationNow(server);
        if(!NpcEdicts.reviewDue(now,k.edictReviewTick))return;
        k.edictReviewTick=now;
        // Temporary initiatives expire without receiving their old duration again.
        for(var iter=k.edicts.entrySet().iterator();iter.hasNext();){
            var entry=iter.next();
            if(entry.getKey()==NpcEdicts.Policy.FRONTIER_RESETTLEMENT && --entry.getValue().remaining<=0){
                record(k,"POLITICS EDICT COMPLETED: "+entry.getKey().title);
                iter.remove();
            }
        }
        // One persistent, optional policy. Existing saves with multiple policies are
        // migrated on load. No expiration or prepaid multi-cycle commitments.
        for(var entry:k.edicts.entrySet()){
            NpcEdicts.Policy policy=entry.getKey();
            EdictCommitment commitment=entry.getValue();
            if(policy==NpcEdicts.Policy.DECISIVE_CAMPAIGN){
                boolean found=false;
                for(Kingdom other:state.kingdoms.values())if(other!=k)
                    for(Territory t:other.territories)if(t.claimed&&commitment.target.equals(other.name+":"+holdingKey(t)))found=true;
                commitment.benefit=found;
            }
        }
        int threat=0,missing=0,remote=0,garrisonMissing=0,development=0,defenseProjects=0;
        boolean war=DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name);
        for(Kingdom other:state.kingdoms.values())if(other!=k&&enemies(server,k,other))war=true;
        for(Territory t:k.territories)if(t.claimed){
            threat+=holdingThreat(server,state,k,t).attackers();
            if(canRecruitAt(server,state,k,t)){
                int target=t.garrisonPolicyTarget<0?garrisonCapacity(t):t.garrisonPolicyTarget;
                garrisonMissing+=Math.max(0,target-t.garrisonSoldiers);
                if(incomingStrength(server,state,k,t)>0&&
                    (t.garrisonLevel<5||t.garrisonSoldiers<target))defenseProjects++;
            }
            if(t.sizeChunks<12&&incomingStrength(server,state,k,t)==0)development+=12-t.sizeChunks;
        }
        for(NpcPatrol p:k.patrols)if(p.strength>0&&p.strength<RegimentTypes.plannedCount(p.composition)&&!p.deployed&&!p.reliefSortie
            &&p.home>=0&&p.home<k.territories.size()&&!engaged(server,state,p)){
            Territory t=k.territories.get(p.home);
            if(t.dimension.equals(p.dimension)&&canRecruitAt(server,state,k,t)){
                long d=distSq(t.x,t.z,p.x,p.z);
                if(d<=384L*384L){missing+=RegimentTypes.plannedCount(p.composition)-p.strength;if(d>192L*192L)remote+=RegimentTypes.plannedCount(p.composition)-p.strength;}
            }
        }
        int transferable=0;
        for(NpcPatrol p:k.patrols)if(!p.deployed&&!p.reliefSortie&&p.strength>0&&"TERRITORY".equals(p.order)
            &&p.home>=0&&p.home<k.territories.size()&&!engaged(server,state,p)){
            Territory home=k.territories.get(p.home);
            if(home.claimed&&home.dimension.equals(p.dimension)&&distSq(home.x,home.z,p.x,p.z)<=192L*192L
                &&holdingThreat(server,state,k,home).attackers()==0&&home.capacity-home.reserve>=p.strength)
                transferable+=p.strength;
        }
        int surplus=Math.min(transferable,Math.max(0,activeCompanies(k)-desiredCompanies(server,state,k,war))*NPC_COMPANY_SOLDIERS);
        WarOpportunity best=null;Kingdom target=null;
        for(Kingdom other:state.kingdoms.values())if(other!=k&&other.ai&&!compactPartner(k,other.name)){
            String a="npc:"+k.name.toLowerCase(Locale.ROOT),b="npc:"+other.name.toLowerCase(Locale.ROOT);
            boolean hostile=enemies(server,k,other);
            if(!hostile&&(DiplomacyManager.truceRemaining(server,a,b)>0||
                DiplomacyManager.score(server,a,b)>-60))continue;
            WarOpportunity o=bestWarOpportunity(server,state,k,other);
            if(o==null||!o.exposed()||o.freeAttackers()<Math.ceil(o.required()*1.25)
                ||o.score()<minimumOpportunityScore(k)||o.borderDistance()>1024)continue;
            if(best==null||o.score()>best.score()){best=o;target=other;}
        }
        int base=percent(rawHoldingIncome(k),mod(k,"income"));
        int military=militaryUpkeep(k);
        int value=best==null?0:Math.max(0,base*3+best.score()*5-best.required()*SOLDIER_COST);
        boolean siegeRecruitable=false;
        for(NpcPatrol p:k.patrols)if(p.strength==RegimentTypes.plannedCount(p.composition)&&!p.deployed&&!p.reliefSortie&&p.home>=0
            &&p.home<k.territories.size()&&operationalArtillery(p)==0&&!engaged(server,state,p)){
            Territory home=k.territories.get(p.home);
            if(home.dimension.equals(p.dimension)&&canRecruitAt(server,state,k,home)
                &&distSq(p.x,p.z,home.x,home.z)<=192L*192L)siegeRecruitable=true;
        }
        int siege=best==null||!siegeRecruitable?0:Math.max(0,fortificationBonus(best.holding())-
            k.patrols.stream().mapToInt(NpcKingdomManager::operationalArtillery).sum());
        NpcEdicts.Facts facts=new NpcEdicts.Facts(base,k.treasury,military,k.warWeariness,
            missing,remote,garrisonMissing,threat,surplus,siege,development,
            compactTradeValue(state,k),value,best==null?0:war?6:3,pref(k,"risk"),percent(war?180:120,pref(k,"reserve")),
            Math.max(0,expansionCost(k)-k.growthProgress),k.territories.size());
        EnumSet<NpcEdicts.Policy> eligible=EnumSet.allOf(NpcEdicts.Policy.class);
        if(defenseProjects==0)eligible.remove(NpcEdicts.Policy.FRONTIER_DEFENSE);
        if(remote==0)eligible.remove(NpcEdicts.Policy.EMERGENCY_REINFORCEMENT);
        if(siege==0)eligible.remove(NpcEdicts.Policy.ARTILLERY_COMMISSION);
        if(best==null)eligible.remove(NpcEdicts.Policy.DECISIVE_CAMPAIGN);
        if(military==0)eligible.remove(NpcEdicts.Policy.SUPPLY_CONTRACTS);
        if(surplus==0){eligible.remove(NpcEdicts.Policy.GARRISON_ROTATION);eligible.remove(NpcEdicts.Policy.PAID_DEMOBILIZATION);}
        NpcEdicts.Policy current=k.edicts.isEmpty()?null:k.edicts.keySet().iterator().next();
        NpcEdicts.Policy chosen=NpcEdicts.choose(facts,java.util.Collections.emptySet(),eligible);
        // The value of keeping a working policy must be beaten by a meaningful
        // margin. Otherwise save emeralds and preserve strategic continuity.
        double currentValue=current==null?0:NpcEdicts.value(current,facts,true);
        double newValue=chosen==null?0:NpcEdicts.value(chosen,facts);
        boolean change=current!=null && (currentValue<0 ||
            (chosen!=null&&chosen!=current&&newValue>Math.max(0,currentValue)+base*.25));
        if(current==null&&chosen!=null&&newValue<=0)chosen=null;
        if(current!=null&&!change)chosen=current;
        KingdomSimulationDebugger.decision(server,"EDICT_ALTERNATIVE_VALUATION",k,
            "existing",current==null?"NONE":current.name(),
            "candidate",chosen==null?"NONE":chosen.name(),
            "existingEstimatedValue",currentValue,"candidateEstimatedValue",newValue,
            "estimatedActivationCost",chosen==null?0:
                chosen.activation(base),
            "treasury",k.treasury,"economicIncome",holdingIncome(k)+activeTradeIncome(state,k),
            "economicUpkeep",netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k),
            "newEdictIsDifferent",chosen!=current);
        // Keep affordable policies long enough to work; economic emergencies
        // can still cancel a policy immediately. Prevent repeated expensive
        // enact/repeal oscillation on consecutive economic reviews.
        int currentFee=current==null?0:(current==NpcEdicts.Policy.SUPPLY_CONTRACTS?
            (int)Math.ceil(military*.80):current.fee(base));
        boolean currentAffordable=current==null||
            k.treasury-currentFee>=Math.max(base*2,facts.reserve());
        if(current!=null&&currentAffordable&&now-k.edictChangeTick<432000L)chosen=current;
        if(chosen!=null&&chosen!=current){
            int activation=Math.max(0,chosen.activation(base));
            int policyFee=chosen==NpcEdicts.Policy.SUPPLY_CONTRACTS?
                (int)Math.ceil(military*.80):chosen.fee(base);
            int futureNet=holdingIncome(k)+activeTradeIncome(state,k)
                -netEconomicUpkeep(k)-foreignUpkeep(state,k)-edictUpkeep(k);
            int forecastReserve=Math.max(facts.reserve(),base*2)+
                Math.max(0,-futureNet)*2;
            boolean forecastAffordable=k.treasury>=activation+policyFee*3+forecastReserve;
            if(!forecastAffordable||now-k.edictChangeTick<432000L){
                KingdomSimulationDebugger.decision(server,"EDICT_AFFORDABILITY",k,
                    "proposed",chosen.name(),"activation",activation,
                    "futureFeePerCycle",policyFee,"netBeforePolicy",futureNet,
                    "minimumForecastBuffer",forecastReserve,"affordable",forecastAffordable,
                    "cooldownRemaining",Math.max(0L,432000L-(now-k.edictChangeTick)));
                chosen=current;
            }
        }
        if(chosen!=current){
            k.edictChangeTick=now;
            if(current!=null){
                record(k,"POLITICS EDICT REPEALED: "+current.title);
                k.edicts.clear();
            }
            if(chosen!=null){
                EdictCommitment c=new EdictCommitment();c.remaining=chosen==NpcEdicts.Policy.FRONTIER_RESETTLEMENT?24:Integer.MAX_VALUE;
                c.coverage=chosen==NpcEdicts.Policy.SUPPLY_CONTRACTS?military:0;
                if((chosen==NpcEdicts.Policy.DECISIVE_CAMPAIGN||chosen==NpcEdicts.Policy.ARTILLERY_COMMISSION)&&best!=null)
                    c.target=target.name+":"+holdingKey(best.holding());
                if(chosen==NpcEdicts.Policy.DECISIVE_CAMPAIGN){k.campaignLockUntil=now+36000L;}
                if(chosen==NpcEdicts.Policy.MERCHANT_COMPACT){
                    List<String> partners=new ArrayList<>();
                    for(TradeRoute r:state.tradeRoutes.values().stream()
                        .sorted(Comparator.comparingInt((TradeRoute route)->route.lastProfit).reversed()).toList())if(r.lastProfit>0&&
                        (r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name)))
                        partners.add(r.first.equalsIgnoreCase(k.name)?r.second:r.first);
                    c.partner=partners.stream().limit(2).collect(java.util.stream.Collectors.joining("|"));
                }
                int activation=Math.max(0,chosen.activation(base));
                if(k.treasury-activation>=Math.max(facts.reserve(),base*2)){
                    k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (activation)),"NpcKingdomManager.java:3896");k.edicts.put(chosen,c);k.postureLockUntil=0;
                    record(k,"POLITICS EDICT ENACTED: "+chosen.title+"; activation "+activation);
                    if(chosen==NpcEdicts.Policy.GARRISON_ROTATION||chosen==NpcEdicts.Policy.PAID_DEMOBILIZATION){
                        int moved=transferToReserves(server,state,k,chosen==NpcEdicts.Policy.GARRISON_ROTATION?
                            Math.max(1,mobileStrength(k)/5):surplus,chosen==NpcEdicts.Policy.PAID_DEMOBILIZATION);
                        c.coverage=moved;
                    }
                }else chosen=null;
            }
        }
        // Charge maintenance on each economy review. No minimum edict count.
        if(chosen!=null&&k.edicts.containsKey(chosen)){
            int upkeep=chosen==NpcEdicts.Policy.SUPPLY_CONTRACTS?
                (int)Math.ceil(military*.80):chosen.fee(base);
            if(k.treasury-upkeep<Math.max(base*2,facts.reserve())){
                k.edicts.clear();k.edictChangeTick=now;
                record(k,"POLITICS EDICT REPEALED: unaffordable upkeep for "+chosen.title);
                chosen=null;
            }else k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (upkeep)),"NpcKingdomManager.java:3914");
        }
        k.edictAssessment=chosen==null?"Saving emeralds: no active edict":
            chosen.title+" (persistent; reevaluated every economy cycle)";
        int recovery=(edict(k,NpcEdicts.Policy.VETERANS_RELIEF)?4:0)+
            (edict(k,NpcEdicts.Policy.GARRISON_ROTATION)&&k.edicts.get(NpcEdicts.Policy.GARRISON_ROTATION).coverage>0?6:0);
        if(recovery>0&&k.warWeariness>0){
            int before=k.warWeariness;k.warWeariness=Math.max(0,k.warWeariness-recovery);
            if(k.warWeariness==0)k.fatigueRemainder=0;
            k.lastWearinessChange=k.warWeariness-before;k.lastWearinessEvent="Paid edict recovery";
        }
        state.setDirty();
    }

    /** Keep last attempted opening, so a failed siege cannot be re-declared on a timer alone. */
    private record WarOpeningMemory(String objectiveKey,int localMargin,int fieldMargin,boolean failed) {
        WarOpeningMemory markFailed(){return new WarOpeningMemory(objectiveKey,localMargin,fieldMargin,true);}
        CompoundTag save(){CompoundTag n=new CompoundTag();
            n.putString("objectiveKey",objectiveKey);n.putInt("localMargin",localMargin);
            n.putInt("fieldMargin",fieldMargin);n.putBoolean("failed",failed);return n;}
        static WarOpeningMemory load(CompoundTag n){return new WarOpeningMemory(
            n.getString("objectiveKey"),n.getInt("localMargin"),n.getInt("fieldMargin"),n.getBoolean("failed"));}
    }
    static class Kingdom {
        final CompoundTag analyticsTotals=new CompoundTag();
        String name; String culture=""; String primaryType="",secondaryType="",personality=""; UUID kingdomId=UUID.randomUUID(); int treasury=500;
        // A vassal retains its own capital, holdings, treasury, economy, military,
        // culture and AI. The liege is identified by its immutable UUID, not name.
        String overlordId="";
        long vassalizedAt=-1,lastTributeCycleAt=-1,lastMilitaryObligationAt=-1;
        int vassalTributePercent=VassalagePolicy.BASE_TRIBUTE_PERCENT;
        long totalTributePaid=0;
        int missedTributeCycles=0; int feudalLoyalty=60,independencePressure=0,lastTributePaid=0;
        // Resumable diplomatic talks; one counteroffer per petition, no
        // per-cycle spam or payout before the subject accepts actual terms.
        long lastFeudalPetitionAt=-1,counterOfferedAt=-1;
        int pendingIndependenceCounter=0,feudalPetitionRefusals=0;
        String counterOfferLiegeId="";
        long lastAutonomyCycleAt=-1; boolean ai=true; int growthProgress=0; int growthMilli=0; int consolidationCycles=0; int economicStagnationCycles=0; int financialDistressCycles=0; long lastVoluntaryContractionAt=-1; int expansionCount=0; int patrolSerial=0; int blockedExpansionCycles=0; int expansionRetryCycles=0; int migrationCooldown=0; int migrationAttempts=0; int expansionPressure=0; int warWeariness=0; double fatigueRemainder=0;
        int lastWearinessChange=0; String lastWearinessEvent="No weariness events recorded";
        AdminSnapshotPayload.CycleTrends cycleTrends=AdminSnapshotPayload.CycleTrends.unavailable();
        // Baseline taken at the end of the previous assessment. Comparing to it
        // includes battles, captures and spending during the entire intervening 30m.
        AdminSnapshotPayload.CycleTrends previousCycleValues=AdminSnapshotPayload.CycleTrends.unavailable();
        String pressureTarget=""; Map<String,List<String>> companyTemplates=new LinkedHashMap<>();
        List<FactionBlueprints.CompanySpec> editorCompanyDesigns=new ArrayList<>();
        Map<String,Integer> editorDesignCycles=new LinkedHashMap<>();
        List<NpcPatrol> patrols=new ArrayList<>(); List<ConstructionSite> constructionSites=new ArrayList<>(); Map<String,Integer> relations=new LinkedHashMap<>(); Map<String,Integer> recentRelationChanges=new LinkedHashMap<>(); List<Territory> territories=new ArrayList<>(); List<String> decisionHistory=new ArrayList<>();List<String> economyHistory=new ArrayList<>(),militaryHistory=new ArrayList<>(),politicsHistory=new ArrayList<>();int eventSerial=0;Map<String,Long> peaceUntil=new HashMap<>();Map<String,Integer> peaceProgress=new HashMap<>();final Map<String,WarOpeningMemory> warOpeningMemory=new HashMap<>();String nextDecision="Awaiting assessment";String militaryPlan="Awaiting strategic assessment";
        String grandPosture="ASSESSING",grandReason="Awaiting assessment",campaignTarget="";
        String longAmbition="Awaiting assessment",focusCompetition="No strategic review yet";
        String strategicFocus="",nationalChallenger="",nationalStrategyReason="Not reviewed";
        int nationalChallengerEvidence=0,nationalObjectiveGeneration=0;
        long nationalStrategySince=0L,nextNationalReview=0L;
        final Map<String,NationalObjective> nationalObjectives=new LinkedHashMap<>();
        String foreignAssessment="No foreign policy review yet";
        final Map<String,Integer> focusScores=new LinkedHashMap<>();
        final Map<String,CampaignObjective> campaignObjectives=new LinkedHashMap<>();
        // Transient military-review results: peace policy reads the same evaluated
        // candidates as campaign orders instead of running a second expensive scan.
        final Map<String,Boolean> actionableCampaignByOpponent=new HashMap<>();
        long lastOperationalReviewAt=Long.MIN_VALUE;
        String developmentAssessment="Awaiting economic cycle",localOpportunityAssessment="Awaiting military assessment";
        String battleAssessment="No contested field battle evaluated";
        String campaignAnalysis="Awaiting positional assessment",economicDirective="Maintain sustainable forces";
        String opportunityTarget="";int opportunityStrength=0;
        long demobilizationCooldownUntil=0L;
        long lastInsolvencyNoticeAt=Long.MIN_VALUE/2;
        long lastWarObservedTick=Long.MIN_VALUE/2;
        long lastDistressNewsDay=-1000L;
        long maneuverUntil=0L;
        long postureLockUntil=0L,campaignLockUntil=0L;
        final Map<NpcEdicts.Policy,EdictCommitment> edicts=new EnumMap<>(NpcEdicts.Policy.class);
        long edictReviewTick=-36000L,edictChangeTick=-36000L;
        String edictAssessment="Not reviewed yet";
        Kingdom(String n){name=n;
            primaryType=KingdomIdentity.randomId(KingdomIdentity.PRIMARY);
            secondaryType=KingdomIdentity.randomId(KingdomIdentity.SECONDARY);
            personality=KingdomIdentity.randomId(KingdomIdentity.PERSONALITY);
        }
        CompoundTag save(){CompoundTag t=new CompoundTag();t.putString("name",name);t.putString("culture",culture);t.putString("primaryType",primaryType);t.putString("secondaryType",secondaryType);t.putString("personality",personality);t.putUUID("kingdomId",kingdomId);t.putInt("treasury",treasury);
            t.putString("overlordId",overlordId);t.putLong("vassalizedAt",vassalizedAt);
            t.putLong("lastTributeCycleAt",lastTributeCycleAt);
            t.putLong("lastMilitaryObligationAt",lastMilitaryObligationAt);
            t.putInt("vassalTributePercent",vassalTributePercent);
            t.putLong("totalTributePaid",totalTributePaid);
             t.putInt("missedTributeCycles",missedTributeCycles);
            t.putInt("feudalLoyalty",feudalLoyalty);
            t.putInt("independencePressure",independencePressure);
            t.putInt("lastTributePaid",lastTributePaid);
            t.putLong("lastFeudalPetitionAt",lastFeudalPetitionAt);
            t.putLong("counterOfferedAt",counterOfferedAt);
            t.putInt("pendingIndependenceCounter",pendingIndependenceCounter);
            t.putInt("feudalPetitionRefusals",feudalPetitionRefusals);
            t.putString("counterOfferLiegeId",counterOfferLiegeId);
            t.putLong("lastAutonomyCycleAt",lastAutonomyCycleAt);
            t.putBoolean("ai",ai);t.putInt("growthProgress",growthProgress);t.putInt("growthMilli",growthMilli);t.putInt("consolidationCycles",consolidationCycles);t.put("analyticsTotals",analyticsTotals.copy());t.putInt("economicStagnationCycles",economicStagnationCycles);t.putInt("financialDistressCycles",financialDistressCycles);t.putLong("lastVoluntaryContractionAt",lastVoluntaryContractionAt);t.putInt("expansionCount",expansionCount);t.putInt("blockedExpansionCycles",blockedExpansionCycles);t.putInt("expansionRetryCycles",expansionRetryCycles);t.putInt("migrationCooldown",migrationCooldown);t.putInt("migrationAttempts",migrationAttempts);t.putInt("expansionPressure",expansionPressure);t.putInt("warWeariness",warWeariness);t.putDouble("fatigueRemainder",fatigueRemainder);
            ListTag policies=new ListTag();
            edicts.forEach((policy,commitment)->policies.add(commitment.save(policy)));
            t.put("edicts",policies);t.putLong("edictReviewTick",edictReviewTick);
            t.putLong("edictChangeTick",edictChangeTick);
            t.putString("edictAssessment",edictAssessment);
            t.putInt("lastWearinessChange",lastWearinessChange);t.putString("lastWearinessEvent",lastWearinessEvent);
            t.putBoolean("cycleTrendsAvailable",cycleTrends.available());
            t.putIntArray("cycleTrends",new int[]{cycleTrends.treasury(),cycleTrends.growth(),cycleTrends.income(),
                cycleTrends.upkeep(),cycleTrends.net(),cycleTrends.companies(),cycleTrends.garrison(),
                cycleTrends.holdings(),cycleTrends.weariness()});
            t.putBoolean("previousCycleValuesAvailable",previousCycleValues.available());
            t.putIntArray("previousCycleValues",new int[]{previousCycleValues.treasury(),previousCycleValues.growth(),
                previousCycleValues.income(),previousCycleValues.upkeep(),previousCycleValues.net(),
                previousCycleValues.companies(),previousCycleValues.garrison(),previousCycleValues.holdings(),
                previousCycleValues.weariness()});t.putString("pressureTarget",pressureTarget);
            CompoundTag editorTemplates=new CompoundTag();
            companyTemplates.forEach((composition,units)->{
                ListTag entries=new ListTag();
                for(String unit:units)entries.add(net.minecraft.nbt.StringTag.valueOf(unit));
                editorTemplates.put(composition,entries);
            });
            t.put("editorCompanyTemplates",editorTemplates);
            t.putString("editorCompanyDesigns",FactionBlueprints.GSON.toJson(editorCompanyDesigns));
            CompoundTag editorCycles=new CompoundTag();editorDesignCycles.forEach(editorCycles::putInt);
            t.put("editorDesignCycles",editorCycles);
            t.putInt("patrolSerial",patrolSerial);ListTag ps=new ListTag();for(NpcPatrol p:patrols)ps.add(p.save());t.put("npcPatrols",ps);CompoundTag r=new CompoundTag();relations.forEach(r::putInt);t.put("relations",r);
            CompoundTag trends=new CompoundTag();recentRelationChanges.forEach(trends::putInt);t.put("recentRelationChanges",trends);
            ListTag l=new ListTag();for(Territory v:territories)l.add(v.save());t.put("territories",l);ListTag projects=new ListTag();for(ConstructionSite site:constructionSites)projects.add(site.save());t.put("constructionSites",projects);ListTag history=new ListTag();for(String line:decisionHistory)history.add(net.minecraft.nbt.StringTag.valueOf(line));t.put("decisionHistory",history);t.put("economyHistory",saveLines(economyHistory));t.put("militaryHistory",saveLines(militaryHistory));t.put("politicsHistory",saveLines(politicsHistory));t.putInt("eventSerial",eventSerial);CompoundTag truces=new CompoundTag();peaceUntil.forEach(truces::putLong);t.put("peaceUntil",truces);CompoundTag progress=new CompoundTag();peaceProgress.forEach(progress::putInt);t.put("peaceProgress",progress);
            CompoundTag openingHistory=new CompoundTag();
            warOpeningMemory.forEach((key,value)->openingHistory.put(key,value.save()));
            t.put("warOpeningMemory",openingHistory);t.putString("nextDecision",nextDecision);t.putString("militaryPlan",militaryPlan);
            t.putString("grandPosture",grandPosture);t.putString("grandReason",grandReason);
            t.putString("longAmbition",longAmbition);t.putString("focusCompetition",focusCompetition);
            t.putString("strategicFocus",strategicFocus);t.putString("nationalChallenger",nationalChallenger);
            t.putString("nationalStrategyReason",nationalStrategyReason);
            t.putInt("nationalChallengerEvidence",nationalChallengerEvidence);
            t.putInt("nationalObjectiveGeneration",nationalObjectiveGeneration);
            t.putLong("nationalStrategySince",nationalStrategySince);t.putLong("nextNationalReview",nextNationalReview);
            ListTag nationalGoals=new ListTag();for(NationalObjective o:nationalObjectives.values())nationalGoals.add(o.save());
            t.put("nationalObjectives",nationalGoals);
            t.putString("foreignAssessment",foreignAssessment);
            CompoundTag assessments=new CompoundTag();focusScores.forEach(assessments::putInt);
            t.put("focusScores",assessments);
            t.putString("campaignTarget",campaignTarget);
            ListTag objectives=new ListTag();for(CampaignObjective o:campaignObjectives.values())objectives.add(o.save());t.put("campaignObjectives",objectives);
            t.putString("developmentAssessment",developmentAssessment);
            t.putString("localOpportunityAssessment",localOpportunityAssessment);
            t.putString("battleAssessment",battleAssessment);t.putString("campaignAnalysis",campaignAnalysis);t.putString("economicDirective",economicDirective);t.putString("opportunityTarget",opportunityTarget);t.putInt("opportunityStrength",opportunityStrength);t.putLong("demobilizationCooldownUntil",demobilizationCooldownUntil);t.putLong("lastInsolvencyNoticeAt",lastInsolvencyNoticeAt);t.putLong("lastWarObservedTick",lastWarObservedTick);t.putLong("lastDistressNewsDay",lastDistressNewsDay);t.putLong("maneuverUntil",maneuverUntil);
            t.putLong("postureLockUntil",postureLockUntil);t.putLong("campaignLockUntil",campaignLockUntil);
            return t;}
        static Kingdom load(CompoundTag t){Kingdom k=new Kingdom(t.getString("name"));k.culture=t.getString("culture");k.primaryType=t.getString("primaryType");k.secondaryType=t.getString("secondaryType");k.personality=t.getString("personality");if(t.hasUUID("kingdomId"))k.kingdomId=t.getUUID("kingdomId");if(k.primaryType.isBlank())k.primaryType=KingdomIdentity.defaultId(KingdomIdentity.PRIMARY,k.kingdomId,0x1A32);
            if(k.secondaryType.isBlank())k.secondaryType=KingdomIdentity.defaultId(KingdomIdentity.SECONDARY,k.kingdomId,0x4B51);
            if(k.personality.isBlank())k.personality=KingdomIdentity.defaultId(KingdomIdentity.PERSONALITY,k.kingdomId,0xB1C2);
            k.treasury=t.getInt("treasury");
            k.overlordId=t.getString("overlordId");
            k.vassalizedAt=t.contains("vassalizedAt")?t.getLong("vassalizedAt"):-1;
            k.lastTributeCycleAt=t.contains("lastTributeCycleAt")?t.getLong("lastTributeCycleAt"):-1;
            k.lastMilitaryObligationAt=t.contains("lastMilitaryObligationAt")?t.getLong("lastMilitaryObligationAt"):-1;
            k.vassalTributePercent=t.contains("vassalTributePercent")
                ?Math.max(0,Math.min(35,t.getInt("vassalTributePercent")))
                :VassalagePolicy.BASE_TRIBUTE_PERCENT;
            k.totalTributePaid=Math.max(0,t.getLong("totalTributePaid"));
            k.missedTributeCycles=Math.max(0,t.getInt("missedTributeCycles"));
            k.feudalLoyalty=t.contains("feudalLoyalty")
                ?Math.max(0,Math.min(100,t.getInt("feudalLoyalty"))):60;
            k.independencePressure=Math.max(0,Math.min(100,t.getInt("independencePressure")));
            k.lastTributePaid=Math.max(0,t.getInt("lastTributePaid"));
            k.lastFeudalPetitionAt=t.contains("lastFeudalPetitionAt")?t.getLong("lastFeudalPetitionAt"):-1;
            k.counterOfferedAt=t.contains("counterOfferedAt")?t.getLong("counterOfferedAt"):-1;
            k.pendingIndependenceCounter=Math.max(0,Math.min(10000,t.getInt("pendingIndependenceCounter")));
            k.feudalPetitionRefusals=Math.max(0,Math.min(10000,t.getInt("feudalPetitionRefusals")));
            k.counterOfferLiegeId=t.getString("counterOfferLiegeId");
            k.lastAutonomyCycleAt=t.contains("lastAutonomyCycleAt")
                ?t.getLong("lastAutonomyCycleAt"):-1;
            k.ai=t.contains("ai")?t.getBoolean("ai"):true;k.growthProgress=Math.max(0,t.getInt("growthProgress"));k.growthMilli=Math.max(0,Math.min(999,t.getInt("growthMilli")));k.consolidationCycles=Math.max(0,t.getInt("consolidationCycles"));k.economicStagnationCycles=Math.max(0,Math.min(12,t.getInt("economicStagnationCycles")));k.financialDistressCycles=Math.max(0,Math.min(24,t.getInt("financialDistressCycles")));k.lastVoluntaryContractionAt=t.contains("lastVoluntaryContractionAt")?t.getLong("lastVoluntaryContractionAt"):-1;if(t.contains("analyticsTotals",Tag.TAG_COMPOUND))k.analyticsTotals.merge(t.getCompound("analyticsTotals"));k.expansionCount=t.getInt("expansionCount");k.blockedExpansionCycles=t.getInt("blockedExpansionCycles");k.expansionRetryCycles=t.getInt("expansionRetryCycles");k.migrationCooldown=Math.max(0,t.getInt("migrationCooldown"));k.migrationAttempts=Math.max(0,t.getInt("migrationAttempts"));k.expansionPressure=t.getInt("expansionPressure");k.warWeariness=t.getInt("warWeariness");k.fatigueRemainder=t.getDouble("fatigueRemainder");
            k.edictReviewTick=t.contains("edictReviewTick")?t.getLong("edictReviewTick"):-36000L;
            k.edictChangeTick=t.contains("edictChangeTick")?t.getLong("edictChangeTick"):-36000L;
            k.edictAssessment=t.getString("edictAssessment");
            for(Tag entry:t.getList("edicts",Tag.TAG_COMPOUND)){
                CompoundTag n=(CompoundTag)entry;
                try{NpcEdicts.Policy policy=NpcEdicts.Policy.valueOf(n.getString("policy"));
                    if(k.edicts.isEmpty())k.edicts.put(policy,EdictCommitment.load(n,policy));
                }catch(IllegalArgumentException ignored){} // forward-compatible saved policies
            }
            k.lastWearinessChange=t.getInt("lastWearinessChange");
            if(t.contains("lastWearinessEvent"))k.lastWearinessEvent=t.getString("lastWearinessEvent");
            int[] previousTrend=t.getIntArray("cycleTrends");
            if(t.getBoolean("cycleTrendsAvailable")&&previousTrend.length==9)
                k.cycleTrends=new AdminSnapshotPayload.CycleTrends(true,previousTrend[0],previousTrend[1],
                    previousTrend[2],previousTrend[3],previousTrend[4],previousTrend[5],
                    previousTrend[6],previousTrend[7],previousTrend[8]);
            int[] baseline=t.getIntArray("previousCycleValues");
            if(t.getBoolean("previousCycleValuesAvailable")&&baseline.length==9)
                k.previousCycleValues=new AdminSnapshotPayload.CycleTrends(true,baseline[0],baseline[1],
                    baseline[2],baseline[3],baseline[4],baseline[5],baseline[6],baseline[7],baseline[8]);
            k.pressureTarget=t.getString("pressureTarget");
            CompoundTag customTemplates=t.getCompound("editorCompanyTemplates");
            for(String composition:customTemplates.getAllKeys()){
                if(!Arrays.asList(COMPOSITIONS).contains(composition))continue;
                ListTag units=customTemplates.getList(composition,Tag.TAG_STRING);
                if(units.size()!=10&&units.size()!=15&&units.size()!=20&&units.size()!=8&&units.size()!=NPC_COMPANY_SOLDIERS)continue;
                List<String> savedUnits=new ArrayList<>();
                for(int i=0;i<units.size();i++)savedUnits.add(units.getString(i));
                k.companyTemplates.put(composition,savedUnits);
            }
            k.editorCompanyDesigns=FactionBlueprints.readCompanies(t.getString("editorCompanyDesigns"));
            CompoundTag editorCycles=t.getCompound("editorDesignCycles");
            for(String comp:editorCycles.getAllKeys())if(FactionBlueprints.isComposition(comp))
                k.editorDesignCycles.put(comp,Math.max(0,editorCycles.getInt(comp)));
k.patrolSerial=t.getInt("patrolSerial");ListTag ps=t.getList("npcPatrols",Tag.TAG_COMPOUND);for(int i=0;i<ps.size();i++)k.patrols.add(NpcPatrol.load(ps.getCompound(i)));CompoundTag r=t.getCompound("relations");for(String key:r.getAllKeys())k.relations.put(key,r.getInt(key));
            CompoundTag trends=t.getCompound("recentRelationChanges");
            for(String key:trends.getAllKeys())k.recentRelationChanges.put(key,trends.getInt(key));
            ListTag l=t.getList("territories",Tag.TAG_COMPOUND);for(int i=0;i<l.size();i++)k.territories.add(Territory.load(l.getCompound(i)));ListTag projects=t.getList("constructionSites",Tag.TAG_COMPOUND);for(int i=0;i<projects.size();i++)k.constructionSites.add(ConstructionSite.load(projects.getCompound(i)));for(Tag h:t.getList("decisionHistory",Tag.TAG_STRING))k.decisionHistory.add(h.getAsString());
            if(t.contains("economyHistory",Tag.TAG_LIST)||t.contains("militaryHistory",Tag.TAG_LIST)||t.contains("politicsHistory",Tag.TAG_LIST)){
                loadLines(t,"economyHistory",k.economyHistory);loadLines(t,"militaryHistory",k.militaryHistory);loadLines(t,"politicsHistory",k.politicsHistory);
                k.eventSerial=t.getInt("eventSerial");
            }else for(String old:k.decisionHistory)categorize(k,"[Earlier] "+old,old);
            CompoundTag truces=t.getCompound("peaceUntil");for(String key:truces.getAllKeys())k.peaceUntil.put(key,truces.getLong(key));CompoundTag progress=t.getCompound("peaceProgress");for(String key:progress.getAllKeys())k.peaceProgress.put(key,progress.getInt(key));
            CompoundTag openingHistory=t.getCompound("warOpeningMemory");
            for(String key:openingHistory.getAllKeys())if(openingHistory.contains(key,Tag.TAG_COMPOUND))
                k.warOpeningMemory.put(key,WarOpeningMemory.load(openingHistory.getCompound(key)));
            k.nextDecision=t.contains("nextDecision")?t.getString("nextDecision"):"Awaiting assessment";k.militaryPlan=t.contains("militaryPlan")?t.getString("militaryPlan"):"Awaiting strategic assessment";
            k.grandPosture=t.contains("grandPosture")?t.getString("grandPosture"):"ASSESSING";
            k.grandReason=t.getString("grandReason");k.campaignTarget=t.getString("campaignTarget");
            if(t.contains("longAmbition"))k.longAmbition=t.getString("longAmbition");
            // Legacy saves used grandPosture for both strategy and operations.
            // Only migrate named peacetime foci; wartime postures receive a fresh national assessment.
            if(t.contains("strategicFocus"))k.strategicFocus=t.getString("strategicFocus");
            else try{String savedFocus=k.grandPosture.replace(' ','_');
                ForeignPolicyMath.Focus.valueOf(savedFocus);k.strategicFocus=savedFocus;}
                catch(IllegalArgumentException ignored){}
            if(strategicFocus(k)!=null)k.longAmbition=nationalAmbition(strategicFocus(k));
            k.nationalChallenger=t.getString("nationalChallenger");
            k.nationalStrategyReason=t.contains("nationalStrategyReason")?t.getString("nationalStrategyReason"):"Legacy strategy migrated";
            k.nationalChallengerEvidence=Math.max(0,t.getInt("nationalChallengerEvidence"));
            k.nationalObjectiveGeneration=t.getInt("nationalObjectiveGeneration");
            k.nationalStrategySince=t.getLong("nationalStrategySince");
            k.nextNationalReview=t.getLong("nextNationalReview");
            for(Tag entry:t.getList("nationalObjectives",Tag.TAG_COMPOUND)){
                NationalObjective o=NationalObjective.load((CompoundTag)entry);
                if(!o.key().isBlank()&&k.nationalObjectives.size()<8)k.nationalObjectives.put(o.key(),o);
            }
            if(t.contains("focusCompetition"))k.focusCompetition=t.getString("focusCompetition");
            if(t.contains("foreignAssessment"))k.foreignAssessment=t.getString("foreignAssessment");
            CompoundTag assessments=t.getCompound("focusScores");
            for(String key:assessments.getAllKeys())k.focusScores.put(key,assessments.getInt(key));
            for(Tag entry:t.getList("campaignObjectives",Tag.TAG_COMPOUND)){CampaignObjective o=CampaignObjective.load((CompoundTag)entry);if(!o.key.isBlank())k.campaignObjectives.put(o.key,o);}
            if(t.contains("developmentAssessment"))k.developmentAssessment=t.getString("developmentAssessment");
            if(t.contains("localOpportunityAssessment"))k.localOpportunityAssessment=t.getString("localOpportunityAssessment");
            if(t.contains("battleAssessment"))k.battleAssessment=t.getString("battleAssessment");if(t.contains("campaignAnalysis"))k.campaignAnalysis=t.getString("campaignAnalysis");if(t.contains("economicDirective"))k.economicDirective=t.getString("economicDirective");k.opportunityTarget=t.getString("opportunityTarget");k.opportunityStrength=t.getInt("opportunityStrength");k.demobilizationCooldownUntil=t.getLong("demobilizationCooldownUntil");k.lastInsolvencyNoticeAt=t.contains("lastInsolvencyNoticeAt")?t.getLong("lastInsolvencyNoticeAt"):Long.MIN_VALUE/2;k.lastWarObservedTick=t.contains("lastWarObservedTick")?t.getLong("lastWarObservedTick"):Long.MIN_VALUE/2;k.lastDistressNewsDay=t.contains("lastDistressNewsDay")?t.getLong("lastDistressNewsDay"):-1000L;k.maneuverUntil=t.getLong("maneuverUntil");
            k.postureLockUntil=t.getLong("postureLockUntil");k.campaignLockUntil=t.getLong("campaignLockUntil");return k;}
    }
    private static ListTag saveLines(List<String> lines){
        ListTag tags=new ListTag();for(String line:lines)tags.add(net.minecraft.nbt.StringTag.valueOf(line));return tags;
    }
    private static void loadLines(CompoundTag tag,String key,List<String> target){
        for(Tag line:tag.getList(key,Tag.TAG_STRING))target.add(line.getAsString());
        while(target.size()>70)target.remove(0);
    }
    private static void addEvent(List<String> lines,String event){
        lines.add(event);while(lines.size()>70)lines.remove(0);
    }
    private static void categorize(Kingdom k,String display,String original){
        String upper=original.toUpperCase(Locale.ROOT);
        if(upper.startsWith("MILITARY ")||upper.startsWith("COMBAT ")||upper.startsWith("CONQUEST ")){
            addEvent(k.militaryHistory,display);
            if(upper.startsWith("CONQUEST "))addEvent(k.politicsHistory,display);
        }else if(upper.startsWith("DIPLOMACY ")||upper.startsWith("STRATEGY ")
            ||upper.startsWith("ADMIN ENABLED")||upper.startsWith("ADMIN PAUSED")){
            // Routine +1 recovery for seven neighbours every cycle previously drowned out
            // actual wars, border incidents and strategic decisions. Keep significant
            // diplomatic changes, and show current relation values in the status panel.
            if(upper.startsWith("DIPLOMACY ")&&original.contains("(peacetime recovery +1)")){
                int arrow=original.indexOf(" -> ");int end=arrow<0?-1:original.indexOf(' ',arrow+4);
                if(end>arrow){try{if(Integer.parseInt(original.substring(arrow+4,end))%10!=0)return;}
                    catch(NumberFormatException ignored){}}
            }
            addEvent(k.politicsHistory,display);
        }else addEvent(k.economyHistory,display);
    }
    /** Structures cannot be erased in unloaded chunks; keep these snapshots until terrain is loaded. */
    static class RetiredHold {
        String owner; Territory territory;
        RetiredHold(String name,Territory t){owner=name;territory=t;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("owner",owner);n.put("territory",territory.save());return n;}
        static RetiredHold load(CompoundTag n){return new RetiredHold(n.getString("owner"),Territory.load(n.getCompound("territory")));}
    }
    /** Only the temporary chunks forced by this mod are tracked. Persist them so
     * a server restart cannot leave permanent NPC outpost chunk tickets behind. */
    static class HoldChunkTicket {
        String dimension;int cx,cz;
        HoldChunkTicket(String d,int x,int z){dimension=d;cx=x;cz=z;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("dimension",dimension);
            n.putInt("cx",cx);n.putInt("cz",cz);return n;}
        static HoldChunkTicket load(CompoundTag n){return new HoldChunkTicket(n.getString("dimension"),n.getInt("cx"),n.getInt("cz"));}
    }
    private static MinecraftServer ticketServer=null;
    private static boolean ticketsRecovered=false;
    private static int ticketsUntilTick=0;
    private static final Map<String,Integer> ticketLastAttempt=new HashMap<>();

    /** Bilateral virtual trade route: no physical entities, pathfinding or loaded chunks. */
    static class TradeRoute {
        String first,second;int cycles=0,lastProfit=0;
        TradeRoute(String a,String b){first=a;second=b;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("first",first);
            n.putString("second",second);n.putInt("cycles",cycles);n.putInt("lastProfit",lastProfit);return n;}
        static TradeRoute load(CompoundTag n){TradeRoute r=new TradeRoute(n.getString("first"),n.getString("second"));
            r.cycles=n.getInt("cycles");r.lastProfit=n.getInt("lastProfit");return r;}
    }
    /** Persistent, directional economic foreign policies. Charged only at the 30m cycle.
     * No phantom supply chains, invented character assassinations or physical caravans. */
    enum ForeignAction {
        EMBARGO(150,30), TARIFF(40,5), INFLUENCE(80,10), ISOLATION(200,40);
        final int setup,upkeep;
        ForeignAction(int s,int u){setup=s;upkeep=u;}
    }
    static class ForeignCommitment {
        String owner,target;ForeignAction action;int cycles,projectedImpact;
        ForeignCommitment(String o,String t,ForeignAction a){owner=o;target=t;action=a;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("owner",owner);
            n.putString("target",target);n.putString("action",action.name());n.putInt("cycles",cycles);
            n.putInt("projectedImpact",projectedImpact);return n;}
        static ForeignCommitment load(CompoundTag n){try{ForeignCommitment c=new ForeignCommitment(
            n.getString("owner"),n.getString("target"),ForeignAction.valueOf(n.getString("action")));
            c.cycles=Math.max(0,n.getInt("cycles"));
            c.projectedImpact=n.contains("projectedImpact")?Math.max(0,n.getInt("projectedImpact")):
                c.action==ForeignAction.EMBARGO?20:0; // legacy active embargo had a viable route at enactment
            return c;
        }catch(IllegalArgumentException ex){return null;}}
    }
    /** Bilateral diplomacy: costs come from BOTH treasuries; treaties are not domestic edicts. */
    enum TreatyKind {
        NON_AGGRESSION(150,0,12), DEFENSIVE_ALLIANCE(250,20,16);
        final int setup,upkeep,termCycles;
        TreatyKind(int setup,int upkeep,int termCycles){this.setup=setup;this.upkeep=upkeep;this.termCycles=termCycles;}
    }
    static class ForeignTreaty {
        String first,second;TreatyKind kind;long until;int cycles;
        ForeignTreaty(String a,String b,TreatyKind k,long expiry){first=a;second=b;kind=k;until=expiry;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("first",first);n.putString("second",second);
            n.putString("kind",kind.name());n.putLong("until",until);n.putInt("cycles",cycles);return n;}
        static ForeignTreaty load(CompoundTag n){try{ForeignTreaty t=new ForeignTreaty(n.getString("first"),
            n.getString("second"),TreatyKind.valueOf(n.getString("kind")),n.getLong("until"));
            t.cycles=Math.max(0,n.getInt("cycles"));return t;
        }catch(IllegalArgumentException ex){return null;}}
    }
    /** Reconnaissance is a paid observation that temporarily replaces a conservative
     * uncertainty margin in war planning. It never changes a battle die roll. */
    static class ForeignRecon {
        String owner,target;long until;int soldiers,holdings,treasury;
        ForeignRecon(String o,String t,long u,int troops,int holds,int money){owner=o;target=t;
            until=u;soldiers=troops;holdings=holds;treasury=money;}
        CompoundTag save(){CompoundTag n=new CompoundTag();n.putString("owner",owner);n.putString("target",target);
            n.putLong("until",until);n.putInt("soldiers",soldiers);n.putInt("holdings",holdings);
            n.putInt("treasury",treasury);return n;}
        static ForeignRecon load(CompoundTag n){return new ForeignRecon(n.getString("owner"),n.getString("target"),
            n.getLong("until"),n.getInt("soldiers"),n.getInt("holdings"),n.getInt("treasury"));}
    }
    private static String lower(Kingdom k){return k.name.toLowerCase(Locale.ROOT);}
    private static int foreignReserve(Kingdom k){return Math.max(350,upkeep(k)*2+350);}
    private static String pairKey(Kingdom a,Kingdom b){return tradeKey(a,b);}
    private static boolean hasTreaty(State s,Kingdom a,Kingdom b,TreatyKind kind,long now){
        ForeignTreaty t=s.foreignTreaties.get(pairKey(a,b));
        return t!=null&&t.kind==kind&&t.until>now;
    }
    private static void relationShift(MinecraftServer server,Kingdom a,Kingdom b,int delta){
        String ak="npc:"+lower(a),bk="npc:"+lower(b);
        int before=DiplomacyManager.score(server,ak,bk),after=Math.max(-100,Math.min(100,before+delta));
        // Opinion changes alone cannot declare war or manufacture a peace marker.
        if(after!=before)DiplomacyManager.setScore(server,ak,bk,after);
    }

    private static String foreignKey(Kingdom owner,Kingdom target){return owner.name.toLowerCase(Locale.ROOT)+"|"+target.name.toLowerCase(Locale.ROOT);}
    private static ForeignCommitment foreign(State s,Kingdom owner,Kingdom target){return s.foreignPolicies.get(foreignKey(owner,target));}
    private static boolean embargoed(State s,Kingdom a,Kingdom b){
        // Dormant pre-fealty sanctions cannot block lawful domestic trade.
        if(feudalAligned(a,b))return false;
        ForeignCommitment ab=foreign(s,a,b),ba=foreign(s,b,a);
        return ab!=null&&ab.action==ForeignAction.EMBARGO||ba!=null&&ba.action==ForeignAction.EMBARGO;
    }
    private static String tradeKey(Kingdom a,Kingdom b){
        String x=a.name.toLowerCase(Locale.ROOT),y=b.name.toLowerCase(Locale.ROOT);
        return x.compareTo(y)<0?x+"|"+y:y+"|"+x;
    }
    static class State extends SavedData {
        Map<String,TradeRoute> tradeRoutes=new LinkedHashMap<>();
        Map<String,ForeignCommitment> foreignPolicies=new LinkedHashMap<>();
        Map<String,ForeignTreaty> foreignTreaties=new LinkedHashMap<>();
        Map<String,Long> disruptedTradeUntil=new LinkedHashMap<>();
        Map<String,Long> tradeRefusalUntil=new LinkedHashMap<>();
        Map<String,ForeignRecon> foreignRecon=new LinkedHashMap<>();
        Map<String,Long> foreignOperationCooldown=new LinkedHashMap<>();
        // Legacy save reconciliation is a one-time operation per loaded world.
        // It must not rescan every company and holding on every state() lookup.
        transient boolean reconciled=false;
        Map<String,Kingdom> kingdoms=new LinkedHashMap<>();
        Map<String,String> editorDrafts=new LinkedHashMap<>();
        Map<String,String> editorUnitPresets=new LinkedHashMap<>();
        Map<String,String> editorCompanyPresets=new LinkedHashMap<>();
        List<RetiredHold> retiredHolds=new ArrayList<>();
        // Unfinished construction never forces chunks to load. Persist cleanup
        // operations until the original schematic footprint is naturally loaded.
        List<ConstructionSite> retiredConstruction=new ArrayList<>();
        List<HoldChunkTicket> forcedHoldChunks=new ArrayList<>();boolean skirmishes=true;
        long lastTick=0,virtualTimeOffset=0;
        /** Next automatic economic review measured in Realmforge virtual ticks. */
        long nextEconomicCycleAt=Long.MIN_VALUE;
        static State load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup){State s=new State();ListTag l=tag.getList("kingdoms",Tag.TAG_COMPOUND);for(int i=0;i<l.size();i++){Kingdom k=Kingdom.load(l.getCompound(i));s.kingdoms.put(k.name.toLowerCase(Locale.ROOT),k);}for(Tag abandoned:tag.getList("retiredHolds",Tag.TAG_COMPOUND))
            s.retiredHolds.add(RetiredHold.load((CompoundTag)abandoned));
            for(Tag retired:tag.getList("retiredConstruction",Tag.TAG_COMPOUND))
                s.retiredConstruction.add(ConstructionSite.load((CompoundTag)retired));
            for(Tag ticket:tag.getList("forcedHoldChunks",Tag.TAG_COMPOUND))
                s.forcedHoldChunks.add(HoldChunkTicket.load((CompoundTag)ticket));
            for(Tag route:tag.getList("tradeRoutes",Tag.TAG_COMPOUND)){
                TradeRoute r=TradeRoute.load((CompoundTag)route);
                s.tradeRoutes.put(r.first.compareTo(r.second)<0?r.first+"|"+r.second:r.second+"|"+r.first,r);
            }
            for(Tag entry:tag.getList("foreignPolicies",Tag.TAG_COMPOUND)){
                ForeignCommitment c=ForeignCommitment.load((CompoundTag)entry);
                if(c!=null)s.foreignPolicies.put(c.owner+"|"+c.target,c);
            }
            for(Tag entry:tag.getList("foreignTreaties",Tag.TAG_COMPOUND)){
                ForeignTreaty t=ForeignTreaty.load((CompoundTag)entry);
                if(t!=null)s.foreignTreaties.put(t.first.compareTo(t.second)<0?
                    t.first+"|"+t.second:t.second+"|"+t.first,t);
            }
            CompoundTag disruptions=tag.getCompound("disruptedTradeUntil");
            for(String key:disruptions.getAllKeys())s.disruptedTradeUntil.put(key,disruptions.getLong(key));
            CompoundTag refusals=tag.getCompound("tradeRefusalUntil");
            for(String key:refusals.getAllKeys())s.tradeRefusalUntil.put(key,refusals.getLong(key));
            for(Tag entry:tag.getList("foreignRecon",Tag.TAG_COMPOUND)){
                ForeignRecon r=ForeignRecon.load((CompoundTag)entry);
                if(!r.owner.isBlank()&&!r.target.isBlank())s.foreignRecon.put(r.owner+"|"+r.target,r);
            }
            CompoundTag operations=tag.getCompound("foreignOperationCooldown");
            for(String key:operations.getAllKeys())s.foreignOperationCooldown.put(key,operations.getLong(key));
            CompoundTag drafts=tag.getCompound("editorDrafts");
            for(String key:drafts.getAllKeys())s.editorDrafts.put(key,drafts.getString(key));
            CompoundTag units=tag.getCompound("editorUnitPresets");
            for(String key:units.getAllKeys())s.editorUnitPresets.put(key,units.getString(key));
            CompoundTag companies=tag.getCompound("editorCompanyPresets");
            for(String key:companies.getAllKeys())s.editorCompanyPresets.put(key,companies.getString(key));
            s.skirmishes=!tag.contains("skirmishes")||tag.getBoolean("skirmishes");s.lastTick=tag.getLong("lastTick");s.virtualTimeOffset=tag.getLong("virtualTimeOffset");
            if(tag.contains("nextEconomicCycleAt",Tag.TAG_LONG))s.nextEconomicCycleAt=tag.getLong("nextEconomicCycleAt");
            return s;}
        @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup){ListTag l=new ListTag();for(Kingdom k:kingdoms.values())l.add(k.save());tag.put("kingdoms",l);
            ListTag abandoned=new ListTag();for(RetiredHold h:retiredHolds)abandoned.add(h.save());
            tag.put("retiredHolds",abandoned);
            ListTag constructionCleanup=new ListTag();
            for(ConstructionSite site:retiredConstruction)constructionCleanup.add(site.save());
            tag.put("retiredConstruction",constructionCleanup);
            ListTag tickets=new ListTag();for(HoldChunkTicket h:forcedHoldChunks)tickets.add(h.save());
            tag.put("forcedHoldChunks",tickets);
            ListTag tradeList=new ListTag();for(TradeRoute r:tradeRoutes.values())tradeList.add(r.save());
            tag.put("tradeRoutes",tradeList);
            ListTag foreignList=new ListTag();for(ForeignCommitment c:foreignPolicies.values())foreignList.add(c.save());
            tag.put("foreignPolicies",foreignList);
            ListTag treatyList=new ListTag();for(ForeignTreaty t:foreignTreaties.values())treatyList.add(t.save());
            tag.put("foreignTreaties",treatyList);
            CompoundTag disruptions=new CompoundTag();disruptedTradeUntil.forEach(disruptions::putLong);
            tag.put("disruptedTradeUntil",disruptions);
            CompoundTag refusals=new CompoundTag();tradeRefusalUntil.forEach(refusals::putLong);
            tag.put("tradeRefusalUntil",refusals);
            ListTag observations=new ListTag();for(ForeignRecon r:foreignRecon.values())observations.add(r.save());
            tag.put("foreignRecon",observations);
            CompoundTag operations=new CompoundTag();foreignOperationCooldown.forEach(operations::putLong);
            tag.put("foreignOperationCooldown",operations);
            CompoundTag drafts=new CompoundTag();editorDrafts.forEach(drafts::putString);tag.put("editorDrafts",drafts);
            CompoundTag units=new CompoundTag();editorUnitPresets.forEach(units::putString);tag.put("editorUnitPresets",units);
            CompoundTag companies=new CompoundTag();editorCompanyPresets.forEach(companies::putString);tag.put("editorCompanyPresets",companies);
            tag.putBoolean("skirmishes",skirmishes);tag.putLong("lastTick",lastTick);tag.putLong("virtualTimeOffset",virtualTimeOffset);
            if(nextEconomicCycleAt!=Long.MIN_VALUE)tag.putLong("nextEconomicCycleAt",nextEconomicCycleAt);
            return tag;}
    }
    /** Real owner of an NPC holding; required for world-unique Great Work
     * ownership after conquest. No loaded chunk or client map is consulted. */
    static String realmHoldingAt(MinecraftServer server,String dimension,int x,int z){
        for(Kingdom k:state(server).kingdoms.values())for(Territory t:k.territories){
            if(t.claimed&&t.dimension.equals(dimension)&&t.x==x&&t.z==z)
                return "npc:"+k.name.toLowerCase(java.util.Locale.ROOT);
        }
        return "";
    }
    static State state(MinecraftServer server){
        ServerLevel level=server.overworld();
        State s=level.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(State::new,State::load,null),"bannerkingdoms_v01");
        if(s.reconciled)return s;
        s.reconciled=true;
        boolean migrated=assignLegacyCultures(s);
        if(migrateLegacyFounders(s))migrated=true;
        for(Kingdom k:s.kingdoms.values())if(!k.overlordId.isBlank()&&liege(s,k)==null){
            k.overlordId=""; // Stale/missing saved overlord cannot trap an autonomous realm.
            k.lastTributeCycleAt=-1;
            migrated=true;
        }
        for(Kingdom k:s.kingdoms.values()){
            int[] counts=new int[k.territories.size()];
            for(NpcPatrol p:k.patrols){
                if(p.home>=0&&p.home<counts.length)counts[p.home]++;
                if(p.roster.isEmpty()){
                    generateRoster(k,p);
                    // Reconstruct a legacy roster without minting 40 free soldiers.
                    while(p.roster.size()>p.strength)p.roster.remove(p.roster.size()-1);
                    migrated=true;
                }
            }
            for(int i=0;i<counts.length;i++){
                Territory t=k.territories.get(i);
                if(t.active!=counts[i]){t.active=counts[i];migrated=true;}
            }
        }
        if(migrated)s.setDirty();
        return s;
    }
    /** Used by claim cleanup to distinguish missing player banners from virtual NPC cores. */
    static boolean isRegisteredNpcTerritory(MinecraftServer server,String dim,int x,int z,UUID owner){
        for(Kingdom k:state(server).kingdoms.values())
            if(ClaimEvents.npcOwnerId(k.name).equals(owner))
                for(Territory t:k.territories)
                    if(t.claimed&&t.dimension.equals(dim)&&t.x==x&&t.z==z)return true;
        return false;
    }

    private static void releaseHoldChunkTickets(MinecraftServer server,State s){
        for(HoldChunkTicket ticket:s.forcedHoldChunks){
            ResourceLocation dim=ResourceLocation.tryParse(ticket.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null)level.setChunkForced(ticket.cx,ticket.cz,false);
        }
        if(!s.forcedHoldChunks.isEmpty()){s.forcedHoldChunks.clear();s.setDirty();}
        ticketsUntilTick=0;
    }

    /** At most one tower footprint is forced at a time, for 30s.
     * This allows terrain generation / LOD consumers to encounter remote outposts,
     * without keeping hundreds of NPC kingdom chunks permanently loaded. */
    private static void processHoldChunkTickets(MinecraftServer server,State s){
        int now=server.getTickCount();
        if(ticketServer!=server){
            ticketServer=server;ticketsRecovered=false;ticketsUntilTick=0;
            ticketLastAttempt.clear();
        }
        if(!ticketsRecovered){
            // After a crash/restart, release any tickets saved during the previous run.
            releaseHoldChunkTickets(server,s);ticketsRecovered=true;
        }
        if(ticketsUntilTick>0){
            if(now>=ticketsUntilTick)releaseHoldChunkTickets(server,s);
            else return;
        }
        for(Kingdom k:s.kingdoms.values())for(Territory t:k.territories){
            if(!t.claimed || (t.towerPlaced&&t.towerBuildRevision>=NpcHoldTower.REVISION&&!t.pending))continue;
            ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null||NpcHoldTower.footprintLoaded(level,t))continue;
            String key=t.dimension+":"+t.x+":"+t.z;
            if(now-ticketLastAttempt.getOrDefault(key,-12000)<400)continue;
            ticketLastAttempt.put(key,now);
            int[] bounds=NpcHoldTower.chunkBounds(level,t);
            for(int cx=bounds[0];cx<=bounds[1];cx++)
                for(int cz=bounds[2];cz<=bounds[3];cz++){
                    // Do not release a chunk that another system has already forced.
                    if(level.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(cx,cz)))continue;
                    if(level.setChunkForced(cx,cz,true))
                        s.forcedHoldChunks.add(new HoldChunkTicket(t.dimension,cx,cz));
                }
            if(!s.forcedHoldChunks.isEmpty()){
                ticketsUntilTick=now+600;s.setDirty();
                BannerClaim.LOGGER.info("Temporarily loading NPC tower {} ({} chunks, 30 seconds)",t.name,s.forcedHoldChunks.size());
                return;
            }
        }
    }

    static int deleteKingdom(CommandSourceStack src,String name){
        MinecraftServer server=src.getServer();State s=state(server);
        Kingdom k=kingdom(src,name);
        for(NpcPatrol p:k.patrols){
            ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
            if(dim!=null){ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                if(level!=null)virtualizePhysical(level,p);}
        }
        for(Territory t:k.territories){
            ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
            ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level!=null)clearGarrisonEntities(level,garrisonKey(k,t));
            if(t.claimed){
                ClaimEvents.unregisterNpcHolding(server,t.dimension,t.x,t.z,k.name);
                if(level!=null && t.y!=0 && level.hasChunk(t.x>>4,t.z>>4)){
                    BlockPos core=new BlockPos(t.x,t.y,t.z);
                    if(level.getBlockState(core).is(net.minecraft.world.level.block.Blocks.WHITE_BANNER))
                        level.setBlock(core,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                }
            }
            t.claimed=false;t.pending=false;
            if(t.towerPlaced){
                if(level==null||!NpcHoldTower.remove(level,t))s.retiredHolds.add(new RetiredHold(k.name,t));
            }
        }
        s.kingdoms.remove(k.name.toLowerCase(Locale.ROOT));invalidateGeopoliticalGeometry();s.setDirty();
        return reply(src,"Deleted "+k.name+". Any unloaded stone towers will be cleared when their chunks load.");
    }

    static Kingdom kingdom(CommandSourceStack src,String name){Kingdom k=state(src.getServer()).kingdoms.get(name.toLowerCase(Locale.ROOT));if(k==null)throw new IllegalArgumentException("Unknown NPC kingdom: "+name);return k;}
    static Territory territory(Kingdom k,int index){if(index<0||index>=k.territories.size())throw new IllegalArgumentException("Territory index must be 0 to "+(k.territories.size()-1));return k.territories.get(index);}
    static int reply(CommandSourceStack src,String msg){src.sendSuccess(()->Component.literal("[NPC Kingdoms] "+msg),false);return 1;}
    static int fail(CommandSourceStack src,Exception e){src.sendFailure(Component.literal("[NPC Kingdoms] "+e.getMessage()));return 0;}
    interface Op{int run() throws Exception;}
    static int safe(CommandSourceStack src,Op op){try{return op.run();}catch(Exception e){return fail(src,e);}}
    static String str(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c,String arg){return StringArgumentType.getString(c,arg);}
    static int num(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c,String arg){return IntegerArgumentType.getInteger(c,arg);}
    static int create(CommandSourceStack src,String name){State s=state(src.getServer());String key=name.toLowerCase(Locale.ROOT);if(s.kingdoms.containsKey(key))throw new IllegalArgumentException("Kingdom already exists");String culture=availableCulture(s);
        if(culture.isEmpty())throw new IllegalArgumentException("All eight unique kingdom cultures are assigned. Delete a kingdom or add more cultures before creating another.");
        Kingdom created=new Kingdom(name);created.culture=culture;created.ai=true;s.kingdoms.put(key,created);
        invalidateGeopoliticalGeometry();s.setDirty();return reply(src,"Created "+name+" with unique culture "+culture+" (AI ON)");}
    /**
     * One-click world setup: eight cultures, eight independent 3x3 starting holds.
     * Only samples climate data and writes virtual claims; no chunk generation/tickets.
     * The search area is a circle of radius 8000 blocks centred at the invoking admin player.
     */
    private static final String[] QUICKSTART_NAMES={
        "Saharim", "Greenwarden", "Eastfold", "Grukmar",
        "Khazrad", "Aeloria", "Mournhollow", "Ashenreach"
    };
    private static final int QUICKSTART_MIN_HOLDING_DISTANCE_BLOCKS = 1700;
    /** Preserve spacing when Quickstart is used in a partially populated world. */
    private static boolean quickstartSeparatedFromExistingHoldings(State state,String dimension,int x,int z){
        long minimum=(long)QUICKSTART_MIN_HOLDING_DISTANCE_BLOCKS*QUICKSTART_MIN_HOLDING_DISTANCE_BLOCKS;
        for(Kingdom kingdom:state.kingdoms.values())for(Territory hold:kingdom.territories){
            if(hold.dimension.equals(dimension)&&distSq(x,z,hold.x,hold.z)<minimum)return false;
        }
        return true;
    }
    private record QuickstartSite(Kingdom kingdom,int x,int z){}
    private static boolean quickstartNameUsed(List<Kingdom> kingdoms,String name){
        for(Kingdom k:kingdoms)if(k.name.equalsIgnoreCase(name))return true;
        return false;
    }
    static int quickstart(CommandSourceStack src){
        MinecraftServer server=src.getServer();State s=state(server);
        ServerLevel world=server.overworld();
        if(!(src.getEntity() instanceof ServerPlayer admin))
            throw new IllegalArgumentException("Quickstart must be run by an in-game admin so the 8000-block radius can be centred on their position");
        if(admin.serverLevel()!=world)
            throw new IllegalArgumentException("Run Quickstart in the Overworld; outposts are placed around your current Overworld position");
        final int centerX=admin.blockPosition().getX();
        final int centerZ=admin.blockPosition().getZ();
        String dimension=world.dimension().location().toString();
        if(s.kingdoms.size()>CULTURES.length)
            throw new IllegalArgumentException("More than eight NPC kingdoms already exist");
        // Keep existing kingdoms, names, holdings and cultures untouched.
        List<Kingdom> needsHold=new ArrayList<>();
        for(Kingdom k:s.kingdoms.values())if(k.territories.isEmpty())needsHold.add(k);
        List<Kingdom> newKingdoms=new ArrayList<>();
        Set<String> usedCultures=new HashSet<>();
        for(Kingdom k:s.kingdoms.values())if(validCulture(k.culture))usedCultures.add(k.culture);
        for(int i=0;i<CULTURES.length;i++){
            String culture=CULTURES[i];
            if(usedCultures.contains(culture))continue;
            String base=QUICKSTART_NAMES[i],name=base;
            int suffix=2;
            while(s.kingdoms.containsKey(name.toLowerCase(Locale.ROOT)) || quickstartNameUsed(newKingdoms,name)){
                name=base+(suffix++);
            }
            Kingdom k=new Kingdom(name);k.culture=culture;k.ai=true;
            newKingdoms.add(k);needsHold.add(k);
        }
        if(needsHold.isEmpty())return reply(src,"Quickstart already complete: all eight cultures have a starting holding");
        if(s.kingdoms.size()+newKingdoms.size()!=8)
            throw new IllegalArgumentException("Eight unique cultures could not be allocated; check existing kingdoms");
        // Distribute in angular sectors around the invoking admin, not world spawn or (0,0).
        // Including the admin's position in the seed gives a repeatable layout for this centre.
        Random random=new Random(world.getSeed()^0x5D4B5EEDL^((long)centerX*341873128712L)^((long)centerZ*132897987541L));
        List<QuickstartSite> sites=new ArrayList<>();
        for(int i=0;i<needsHold.size();i++){
            Kingdom k=needsHold.get(i);boolean found=false;
            for(int attempt=0;attempt<160;attempt++){
                double angle=2.0*Math.PI*(i+0.15+random.nextDouble()*0.70)/needsHold.size();
                double radius=3500.0+random.nextDouble()*4200.0;
                int x=(((int)Math.round(centerX+Math.cos(angle)*radius))>>4<<4)+8;
                int z=(((int)Math.round(centerZ+Math.sin(angle)*radius))>>4<<4)+8;
                long offsetX=(long)x-centerX,offsetZ=(long)z-centerZ;
                if(offsetX*offsetX+offsetZ*offsetZ>7900L*7900L)continue; // Reserve space for the entire 3x3 claim.
                if(!world.getWorldBorder().isWithinBounds(new BlockPos(x,world.getSeaLevel(),z)))continue;
                boolean close=false;
                for(QuickstartSite other:sites){
                    long dx=(long)x-other.x(),dz=(long)z-other.z();
                    if(dx*dx+dz*dz<(long)QUICKSTART_MIN_HOLDING_DISTANCE_BLOCKS*QUICKSTART_MIN_HOLDING_DISTANCE_BLOCKS){close=true;break;}
                }
                if(close||!quickstartSeparatedFromExistingHoldings(s,dimension,x,z)
                    ||!siteSeparated(server,dimension,x,z,ClaimEvents.npcOwnerId(k.name))||!dryExpansionSite(server,dimension,x,z))continue;
                sites.add(new QuickstartSite(k,x,z));found=true;break;
            }
            if(!found)throw new IllegalArgumentException("No safe separated dry-land site for "+k.name+
                " within 8000 blocks of your position ("+centerX+", "+centerZ+"). No kingdoms or holdings were created; move to another area or place outposts manually.");
        }
        // Validate all sites before mutating world data, then roll back if registration fails.
        List<QuickstartSite> registered=new ArrayList<>();
        try{
            for(QuickstartSite site:sites){
                Kingdom k=site.kingdom();
                String label=uniqueHoldingName(server,k,dimension,site.x(),site.z());
                if(!ClaimEvents.registerNpcHolding(server,dimension,site.x(),site.z(),k.name,label,3))
                    throw new IllegalArgumentException("Unable to register starting holding for "+k.name);
                Territory t=new Territory(label,dimension,site.x(),site.z());
                t.y=0;t.claimed=true;t.pending=true;t.garrisonSoldiers=0;foundBy(t,k);
                t.towerTemplate=NpcHoldTower.desiredTemplate(k,t);
                k.territories.add(t);registered.add(site);
            }
        }catch(Exception failure){
            for(QuickstartSite site:registered){
                ClaimEvents.unregisterNpcHolding(server,dimension,site.x(),site.z(),site.kingdom().name);
                site.kingdom().territories.removeIf(t->t.x==site.x()&&t.z==site.z()&&t.dimension.equals(dimension));
            }
            throw new IllegalArgumentException("Quickstart failed and was rolled back: "+failure.getMessage(),failure);
        }
        for(Kingdom k:newKingdoms)s.kingdoms.put(k.name.toLowerCase(Locale.ROOT),k);
        invalidateGeopoliticalGeometry();
        for(QuickstartSite site:sites){
            Territory founded=site.kingdom().territories.get(0);
            WorldChronicle.publish(server,"Founding",site.kingdom().name,"",founded.dimension,
                founded.x,founded.z,site.kingdom().name+" establishes its capital",
                "A new kingdom, "+site.kingdom().name+", has established itself.",
                site.kingdom().name+" founded its capital "+founded.name+
                    " at "+founded.x+", "+founded.z+". Its culture is "+
                    site.kingdom().culture.replace('_',' ')+", government "+
                    KingdomIdentity.get(KingdomIdentity.PRIMARY,site.kingdom().primaryType).name()+
                    ", and personality "+KingdomIdentity.get(KingdomIdentity.PERSONALITY,
                        site.kingdom().personality).name()+".",3);
            site.kingdom().ai=true;
            record(site.kingdom(),"Quickstart established "+site.kingdom().territories.get(0).name+
                " at "+site.x()+", "+site.z());
        }
        s.skirmishes=true;enabled=true;s.setDirty();
        // Only loaded footprints materialize. No forced chunk loading.
        materializeLoaded(server,s);
        StringBuilder report=new StringBuilder("Quickstart: "+newKingdoms.size()+" kingdoms created, "+
            sites.size()+" starting outposts registered within an 8000-block radius of admin at ("+centerX+", "+centerZ+"). AI and skirmishes ON.");
        for(QuickstartSite site:sites)report.append("\n").append(site.kingdom().name).append(" (")
            .append(site.kingdom().culture).append("): ").append(site.x()).append(", ").append(site.z());
        return reply(src,report.toString());
    }
    static int show(CommandSourceStack src,String name){Kingdom k=kingdom(src,name);StringBuilder b=new StringBuilder(k.name+" | Overlord: "+(liege(state(src.getServer()),k)==null?"Independent":liege(state(src.getServer()),k).name)+" | Tribute: "+(k.overlordId.isBlank()?0:k.vassalTributePercent)+"% surplus | Culture: "+k.culture+" | Type: "+k.primaryType+" + "+k.secondaryType+" | Personality: "+k.personality+" | UUID: "+k.kingdomId+" | Treasury: "+k.treasury+" | AI: "+k.ai+" | Growth: "+k.growthProgress+" | Territories: "+k.territories.size());for(int i=0;i<k.territories.size();i++){Territory t=k.territories.get(i);b.append("\n#").append(i).append(" ").append(t.claimed ? "[Holding] " : (t.pending ? "[Planned Kingdom Claim] " : "[Virtual] ")).append(t.name).append(" [").append(t.x).append(",").append(t.z).append("] tier=").append(t.sizeChunks).append("x").append(t.sizeChunks).append(" reserve=").append(t.reserve).append(" deployed=").append(t.active).append("/").append(localDeploymentCap(t));}for(ConstructionSite site:k.constructionSites)b.append("\n[UNCLAIMED CONSTRUCTION] ").append(site.name).append(" [").append(site.x).append(",").append(site.z).append("] ready at ").append(site.readyAt).append(" (").append(site.completionPercent(simulationNow(src.getServer()))).append("% constructed), ").append(site.status);if(!k.relations.isEmpty())b.append("\nRelations: ").append(k.relations);return reply(src,b.toString());}
    /** Manual outposts are created as real protected claims in a single command. */
    static int outpost(CommandSourceStack src,String name,String label){
        Kingdom k=kingdom(src,name);
        BlockPos feet=BlockPos.containing(src.getPosition());
        ServerLevel level=src.getLevel();
        String dim=level.dimension().location().toString();
        if(!siteSeparated(src.getServer(),dim,feet.getX(),feet.getZ(),ClaimEvents.npcOwnerId(k.name)))
            throw new IllegalArgumentException("Holding requires 32 clear chunks from claims and 608 blocks from other NPC holdings");
        if(!dryExpansionSite(src.getServer(),dim,feet.getX(),feet.getZ()))
            throw new IllegalArgumentException("Outposts require dry land");
        if(!ClaimEvents.registerNpcHolding(src.getServer(),dim,feet.getX(),feet.getZ(),k.name,label,3))
            throw new IllegalArgumentException("Unable to register NPC Holding claim");
        Territory holding=new Territory(label,dim,feet.getX(),feet.getZ());
        holding.y=0;holding.claimed=true;holding.pending=true;foundBy(holding,k);
        holding.garrisonSoldiers=0; // No free defenders from establishing a new holding.
        k.territories.add(holding);invalidateGeopoliticalGeometry();State s=state(src.getServer());s.setDirty();
        WorldChronicle.publish(src.getServer(),"Expansion",k.name,"",holding.dimension,
            holding.x,holding.z,k.name+" founds "+holding.name,
            k.name+" has established a new holding.",
            k.name+" established "+holding.name+" at "+holding.x+", "+holding.z+".",2);
        materializeLoaded(src.getServer(),s);
        return reply(src,"Registered protected NPC Holding "+label+" for "+k.name+" at "+feet.getX()+", "+feet.getZ()+"; tower and banner appear when loaded");
    }
    static int claim(CommandSourceStack src, String name, int index) {
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        if(t.claimed) throw new IllegalArgumentException("Territory is already marked as a real Holding");
        net.minecraft.resources.ResourceLocation dim=net.minecraft.resources.ResourceLocation.tryParse(t.dimension);
        if(dim==null) throw new IllegalArgumentException("Invalid dimension");
        ServerLevel level=src.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,dim));
        if(level==null) throw new IllegalArgumentException("Dimension unavailable");
        // Outposts store the player's feet Y, which is not necessarily a valid banner position.
        // Resolve the surface in the original outpost's chunk without loading new terrain.
        if (!level.hasChunk(t.x >> 4, t.z >> 4))
            throw new IllegalArgumentException("Outpost chunk is not loaded; visit the outpost and retry");
        if(!dryExpansionSite(src.getServer(),t.dimension,t.x,t.z))
            throw new IllegalArgumentException("Outpost site is ocean, river, beach, swamp or water-covered terrain");
        if(!ClaimEvents.registerNpcHolding(src.getServer(),t.dimension,t.x,t.z,k.name,t.name,3))
            throw new IllegalArgumentException("Unable to register NPC Holding claim");
        t.y=0;t.claimed=true;t.pending=true;State s=state(src.getServer());s.setDirty();
        materializeLoaded(src.getServer(),s);
        return reply(src,"Registered protected Holding "+t.name+" for "+k.name+"; randomized outpost materializes when loaded");
    }
    static void markHoldingRemoved(net.minecraft.server.MinecraftServer server, String dimension, int x, int y, int z) {
        State s = state(server);
        for (Kingdom kingdom : s.kingdoms.values()) {
            for (Territory t : kingdom.territories) {
                if (t.claimed && t.dimension.equals(dimension) && t.x == x && t.y == y && t.z == z) {
                    t.claimed = false;
                    t.pending = false;
                    ResourceLocation id=ResourceLocation.tryParse(t.dimension);
                    if(id!=null){
                        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
                        if(level!=null){
                            clearGarrisonEntities(level,garrisonKey(kingdom,t));
                            NpcHoldTower.remove(level,t);
                        }
                    }
                    s.setDirty();
                    return;
                }
            }
        }
    }

    static int removeHolding(CommandSourceStack src, String name, int index) {
        Kingdom k = kingdom(src, name);
        Territory t = territory(k, index);
        if (!t.claimed) throw new IllegalArgumentException("Territory #" + index + " is virtual; it has no real Holding to remove");
        net.minecraft.resources.ResourceLocation dim = net.minecraft.resources.ResourceLocation.tryParse(t.dimension);
        if (dim == null) throw new IllegalArgumentException("Invalid saved dimension");
        ServerLevel level = src.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dim));
        if (level == null) throw new IllegalArgumentException("Saved dimension is unavailable");
        if(t.towerPlaced && !NpcHoldTower.footprintLoaded(level,t))
            throw new IllegalArgumentException("Load all chunks around the tower before removing this Holding");
        BlockPos core = new BlockPos(t.x, t.y, t.z);
        String error = ClaimEvents.removeNpcHolding(level, core, k.name);
        if (error != null) throw new IllegalArgumentException(error);
        if(!NpcHoldTower.remove(level,t))throw new IllegalArgumentException("Tower restoration failed; remove it while fully loaded");
        clearGarrisonEntities(level,garrisonKey(k,t));
        // Keep the territory and its reserves, but it is no longer a protected claim.
        t.claimed = false;t.pending=false;
        state(src.getServer()).setDirty();
        return reply(src, "Removed real Holding #" + index + " (" + t.name + ") from " + k.name + "; virtual territory retained");
    }

    /** Sample the generator's biome without generating or loading a chunk. */
    private static boolean dryExpansionSite(MinecraftServer server,String dimension,int x,int z) {
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        // Use generator climate sampling: querying level.getBiome here would load chunks.
        var biome=level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(
            net.minecraft.core.QuartPos.fromBlock(x),
            net.minecraft.core.QuartPos.fromBlock(level.getSeaLevel()),
            net.minecraft.core.QuartPos.fromBlock(z),
            level.getChunkSource().randomState().sampler());
        if(biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN)
            || biome.is(net.minecraft.tags.BiomeTags.IS_RIVER)
            || biome.is(net.minecraft.tags.BiomeTags.IS_BEACH))return false;
        // Reject modded ocean/river variants even if their biome tags are incomplete.
        String name=biome.unwrapKey().map(key->key.location().getPath()).orElse("");
        if(name.contains("ocean")||name.contains("river")||name.contains("beach")
            ||name.contains("lake")||name.contains("swamp"))return false;
        // For already-loaded chunks, reject actual water and underwater ground.
        if(level.hasChunk(x>>4,z>>4)) {
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            BlockPos surface=new BlockPos(x,y,z);
            if(y<=level.getSeaLevel()+1 || !level.getFluidState(surface).isEmpty()
                || !level.getFluidState(surface.below()).isEmpty())return false;
        }
        return true;
    }

    /** Expansion checks biomes without generating chunks; terrain is checked when loaded. */
    private static ConstructionSite planExpansion(MinecraftServer server, Kingdom k) {
        if (k.territories.isEmpty() || k.territories.size()+k.constructionSites.size() >= 32
            || !k.constructionSites.isEmpty()) return null;
        net.minecraft.util.RandomSource rng=server.overworld().getRandom();
        for(int attempt=0;attempt<96;attempt++) {
            Territory origin=k.territories.get(rng.nextInt(k.territories.size()));
            double angle=rng.nextDouble()*Math.PI*2.0;
            double distance=640.0+rng.nextDouble()*640.0;
            int x=origin.x+(int)Math.round(Math.cos(angle)*distance);
            int z=origin.z+(int)Math.round(Math.sin(angle)*distance);
            if(!siteSeparated(server,origin.dimension,x,z,ClaimEvents.npcOwnerId(k.name)))continue;
            if(!dryExpansionSite(server,origin.dimension,x,z))continue;
            ConstructionSite site=startConstruction(server,k,
                uniqueHoldingName(server,k,origin.dimension,x,z),origin.dimension,x,z);
            return site;
        }
        return null;
    }
    private static ConstructionSite startConstruction(MinecraftServer server,Kingdom k,
            String name,String dim,int x,int z){
        // Construction is not ClaimEvents registration, and the site adds no
        // population, income, garrison or troop capacity until all three cycles finish.
        ConstructionSite site=new ConstructionSite(name,dim,x,z,
            simulationNow(server)+HoldingConstructionMath.constructionDuration());
        site.startedAt=simulationNow(server);
        site.garrisonSoldiers=10; // founding detachment is included in the expansion investment
        site.template=NpcHoldTower.desiredTemplate(k,new Territory(name,dim,x,z));
        k.constructionSites.add(site);k.blockedExpansionCycles=0;k.expansionRetryCycles=0;
        k.expansionPressure=Math.max(0,k.expansionPressure-40);
        state(server).setDirty();
        record(k,"CONSTRUCTION STARTED: "+name+" at "+x+", "+z+
            "; no land claim; founding garrison "+site.garrisonSoldiers+" soldiers; "+HoldingConstructionMath.BUILD_CYCLES+
            " 30-minute economic cycles until completion");
        WorldChronicle.publish(server,"Expansion",k.name,"",dim,x,z,
            k.name+" begins work on "+name,
            k.name+" has begun building a guarded frontier outpost.",
            k.name+" began an unclaimed construction project at "+x+", "+z+".",2);
        return site;
    }

    /** A project is destroyed only by an actual hostile army at the site without
     * a living friendly regiment present. No claims or chunks are loaded here. */
    private static void resolveConstructionRaids(MinecraftServer server,State state){
        for(Kingdom owner:state.kingdoms.values())for(Iterator<ConstructionSite> it=owner.constructionSites.iterator();it.hasNext();){
            ConstructionSite site=it.next();
            // Player claims can be placed while the project is still unclaimed.
            // Stop its physical construction rather than continue building in
            // somebody else's newly protected land.
            if(!ClaimEvents.npcLocationSeparated(server,site.dimension,site.x,site.z,3)){
                it.remove();
                ConstructionCrew.retire(server,"npc:"+owner.name.toLowerCase(Locale.ROOT)+"|"+site.dimension+"|"+site.x+"|"+site.z);
                if(!site.writtenIndices.isEmpty())state.retiredConstruction.add(site);
                state.setDirty();
                record(owner,"CONSTRUCTION ABANDONED: "+site.name+" site was claimed by another party");
                continue;
            }
            int attackers=hostileConstructionCompanies(server,state,owner,site,160L*160L);
            int defenders=friendlyConstructionCompanies(server,state,owner,site,160L*160L);
            // The founding ten-soldier detachment absorbs a limited number of
            // attackers instead of giving an unfinished site full land protection.
            int unopposed=Math.max(0,attackers-defenders);
            if(unopposed<=0)continue;
            if(site.garrisonSoldiers>0){
                int losses=Math.min(site.garrisonSoldiers,unopposed*5);
                site.garrisonSoldiers-=losses;state.setDirty();
                record(owner,"CONSTRUCTION DEFENDED: "+site.name+" lost "+losses+
                    " guards to "+unopposed+" unopposed attacking regiment(s); "+site.garrisonSoldiers+" survive");
                if(site.garrisonSoldiers>0)continue;
            }
            it.remove();
            ConstructionCrew.retire(server,"npc:"+owner.name.toLowerCase(Locale.ROOT)+"|"+site.dimension+"|"+site.x+"|"+site.z);
            if(!site.writtenIndices.isEmpty())state.retiredConstruction.add(site);
            state.setDirty();
            record(owner,"CONSTRUCTION DESTROYED: "+site.name+
                " overrun by "+attackers+" hostile regiment(s); all construction guards defeated; no claim existed");
            WorldChronicle.publish(server,"Warfare",owner.name,"",site.dimension,site.x,site.z,
                site.name+" construction destroyed",
                "Hostile forces overran an undefended frontier building site.",
                owner.name+" lost unfinished construction at "+site.x+", "+site.z+".",2);
            KingdomSimulationDebugger.decision(server,"CONSTRUCTION_RAID",owner,
                "site",site.name,"attackers",attackers,"defenders",defenders,"result","DESTROYED");
            // Investment was consumed when ground was broken, not when the claim is registered.
            // Other kingdoms are free to prospect this coordinate on their next cycle.
        }
    }

    private static int friendlyConstructionCompanies(MinecraftServer server,State state,Kingdom owner,
            ConstructionSite site,long radiusSq){
        int total=0;
        for(Kingdom ally:state.kingdoms.values()){
            if(ally!=owner && DiplomacyManager.score(server,"npc:"+owner.name.toLowerCase(Locale.ROOT),
                    "npc:"+ally.name.toLowerCase(Locale.ROOT))<26)continue;
            for(NpcPatrol p:ally.patrols)if(p.strength>0&&site.dimension.equals(p.dimension)
                &&distSq(p.x,p.z,site.x,site.z)<=radiusSq)total++;
        }
        total+=PatrolManager.constructionRegimentsNear(server,site.dimension,site.x,site.z,
            "npc:"+owner.name.toLowerCase(Locale.ROOT),true,radiusSq);
        return total;
    }
    private static int hostileConstructionCompanies(MinecraftServer server,State state,Kingdom owner,
            ConstructionSite site,long radiusSq){
        int total=0;
        for(Kingdom enemy:state.kingdoms.values())if(enemies(server,owner,enemy))
            for(NpcPatrol p:enemy.patrols)if(p.strength>0&&site.dimension.equals(p.dimension)
                &&distSq(p.x,p.z,site.x,site.z)<=radiusSq)total++;
        total+=PatrolManager.constructionRegimentsNear(server,site.dimension,site.x,site.z,
            "npc:"+owner.name.toLowerCase(Locale.ROOT),false,radiusSq);
        return total;
    }

    private static void finishConstructionSites(MinecraftServer server,State state){
        resolveConstructionRaids(server,state);
        for(Kingdom k:state.kingdoms.values())for(Iterator<ConstructionSite> it=k.constructionSites.iterator();it.hasNext();){
            ConstructionSite site=it.next();
            if(!HoldingConstructionMath.cycleCompleted(simulationNow(server),site.readyAt))continue;
            // Player claims can be established here during construction: they win
            // the race because the NPC hasn't protected any land yet.
            if(!ClaimEvents.npcLocationSeparated(server,site.dimension,site.x,site.z,3)
                ||!ClaimEvents.registerNpcHolding(server,site.dimension,site.x,site.z,k.name,site.name,3)){
                it.remove();
                ConstructionCrew.retire(server,"npc:"+k.name.toLowerCase(Locale.ROOT)+"|"+site.dimension+"|"+site.x+"|"+site.z);
                if(!site.writtenIndices.isEmpty())state.retiredConstruction.add(site);
                record(k,"CONSTRUCTION ABANDONED: "+site.name+
                    " could not register an unoccupied claim at completion");state.setDirty();continue;
            }
            Territory t=new Territory(site.name,site.dimension,site.x,site.z);
            t.claimed=true;t.pending=true;t.garrisonSoldiers=site.garrisonSoldiers;
            // Keep the exact staged design (including v1 seed) through founding and cleanup.
            t.towerTemplate=site.template;
            t.recentlyFoundedAt=simulationNow(server);t.y=0;foundBy(t,k);
            k.territories.add(t);k.expansionCount++;it.remove();
            ConstructionCrew.retire(server,"npc:"+k.name.toLowerCase(Locale.ROOT)+"|"+site.dimension+"|"+site.x+"|"+site.z);
            if(!site.writtenIndices.isEmpty())state.retiredConstruction.add(site);
            invalidateGeopoliticalGeometry();state.setDirty();
            record(k,"CONSTRUCTION COMPLETE: "+site.name+
                " is now a protected holding (garrison "+t.garrisonSoldiers+"); tower materializes as chunks become available");
            WorldChronicle.publish(server,"Expansion",k.name,"",t.dimension,t.x,t.z,
                k.name+" completes "+t.name,
                k.name+" has established a new protected holding.",
                k.name+" completed "+t.name+" at "+t.x+", "+t.z+".",2);
            KingdomSimulationDebugger.decision(server,"CONSTRUCTION_COMPLETE",k,
                "site",t.name,"holds",k.territories.size(),"garrison",t.garrisonSoldiers);
        }
    }

    /** Use actual orders and posture to distinguish armies defending their own
     * territory from armies preparing to counterattack. This is a preference, not
     * a prohibition on construction even near superior enemy numbers. */
    private static int constructionThreatIntent(Kingdom owner,Kingdom enemy,NpcPatrol patrol,
            ConstructionSite site){
        if(!site.dimension.equals(patrol.dimension)||patrol.strength<=0)return 0;
        long distanceSq=distSq(patrol.x,patrol.z,site.x,site.z);
        if(distanceSq>1024L*1024L)return 0;
        int score=HoldingConstructionMath.intentScore(patrol.order,enemy.grandPosture,
            enemy.personality,distSq(patrol.targetX,patrol.targetZ,site.x,site.z)<=256L*256L,
            distanceSq<=320L*320L);
        if(patrol.retreatUntil>0&&"WITHDRAW".equals(patrol.order))score=0;
        return score;
    }

    /** The default is one escort. Reinforcement is only considered when a real
     * enemy commits an offensive order against the site, not merely from counting
     * an enemy's defensive companies in a neighbouring hold. */
    private static void coordinateConstructionOperations(MinecraftServer server,State state){
        // Retire stale assignments before targeting new sites.
        for(Kingdom k:state.kingdoms.values())for(NpcPatrol p:k.patrols)
            if(("SITE_GUARD".equals(p.order)||"SITE_RAID".equals(p.order))&&
                state.kingdoms.values().stream().noneMatch(owner->owner.constructionSites.stream().anyMatch(site->
                    site.dimension.equals(p.dimension)&&site.x==p.targetX&&site.z==p.targetZ)))
                resumeTerritory(state,k,p);
        for(Kingdom owner:state.kingdoms.values())for(ConstructionSite site:owner.constructionSites){
            int intent=0;boolean targeted=false;
            Kingdom bestEnemy=null;NpcPatrol raidCandidate=null;int raidPriority=0;
            for(Kingdom enemy:state.kingdoms.values())if(enemies(server,owner,enemy)){
                for(NpcPatrol p:enemy.patrols){
                    int threat=constructionThreatIntent(owner,enemy,p,site);
                    intent=Math.max(intent,threat);
                    if(threat>=HoldingConstructionMath.COMMITTED_INTENT)targeted=true;
                    if(threat<3||p.deployed||engaged(server,state,p)||!p.objectiveKey.isBlank()
                        ||!"TERRITORY".equals(p.order))continue;
                    long approach=distSq(p.x,p.z,site.x,site.z);
                    if(approach>768L*768L)continue;
                    boolean offensivePosture=enemy.grandPosture.contains("OFFENSIVE")
                        ||enemy.grandPosture.contains("AGGRESSIVE");
                    int aggression=(offensivePosture?3:0)
                        +(enemy.personality.equals("aggressive")?2:0)
                        +(enemy.personality.equals("opportunistic")?1:0)
                        +(friendlyConstructionCompanies(server,state,owner,site,160L*160L)==0?2:0)
                        +(approach<=512L*512L?2:1);
                    if(aggression>raidPriority){raidPriority=aggression;bestEnemy=enemy;raidCandidate=p;}
                }
            }
            // An aggressive rival with a spare nearby patrol may raid a soft site.
            // Existing campaigns and defensive patrols are not commandeered.
            if(bestEnemy!=null&&raidCandidate!=null&&raidPriority>=6
                &&friendlyConstructionCompanies(server,state,owner,site,160L*160L)==0){
                setMilitaryOrder(state,raidCandidate,"SITE_RAID",site.x,site.z);
                targeted=true;intent=Math.max(intent,HoldingConstructionMath.COMMITTED_INTENT);
                record(bestEnemy,"MILITARY RAIDS CONSTRUCTION: "+raidCandidate.id+" targets "+site.name);
            }
            int localDefenders=friendlyConstructionCompanies(server,state,owner,site,160L*160L)+(site.garrisonSoldiers>0?1:0);
            int guards=0;
            for(NpcPatrol p:owner.patrols)if("SITE_GUARD".equals(p.order)
                &&p.targetX==site.x&&p.targetZ==site.z&&p.strength>0)guards++;
            int desired=HoldingConstructionMath.guardsRequested(intent,targeted,guards,localDefenders);
            if(desired>guards){
                List<NpcPatrol> available=new ArrayList<>();
                for(NpcPatrol p:owner.patrols)if(p.strength>0&&!p.deployed
                    &&site.dimension.equals(p.dimension)&&!engaged(server,state,p)
                    &&p.objectiveKey.isBlank()&&"TERRITORY".equals(p.order)
                    &&distSq(p.x,p.z,site.x,site.z)<=1024L*1024L)available.add(p);
                available.sort(Comparator.comparingLong(p->distSq(p.x,p.z,site.x,site.z)));
                for(NpcPatrol p:available){
                    if(guards>=desired)break;
                    setMilitaryOrder(state,p,"SITE_GUARD",site.x,site.z);
                    site.assignedGuard=p.id;guards++;
                    record(owner,"MILITARY CONSTRUCTION ESCORT: "+p.id+" guarding "+site.name+
                        " (enemy intent "+intent+")");
                }
            }
            String status=targeted?"Hostile advance reported":
                guards>0?"Guard regiment ordered":intent>0?"Enemy presence watched":"Construction underway";
            if(site.danger!=intent||!status.equals(site.status)){
                site.danger=intent;site.status=status;state.setDirty();
            }
        }
    }

    /** Last-resort distant founding for kingdoms repeatedly denied local sites.
     * The search expands in distance after failures, but uses normal protection,
     * dry-land and spacing rules and never loads terrain chunks. Existing holdings
     * remain protected until a separate safe abandonment mechanic is available.
     */
    private static ConstructionSite planMigration(MinecraftServer server, State state, Kingdom k) {
        if(k.territories.size()!=1 || !k.constructionSites.isEmpty() || k.blockedExpansionCycles<6 || k.migrationCooldown>0)return null;
        Territory origin=k.territories.get(0);
        int stage=Math.min(8,k.migrationAttempts/2);
        int inner=1800+stage*1400, outer=inner+2000;
        int price=1500+stage*1250;
        if(k.treasury<price+Math.max(500,upkeep(k)*4) || k.growthProgress<expansionCost(k))return null;
        net.minecraft.util.RandomSource rng=server.overworld().getRandom();
        for(int attempt=0;attempt<96;attempt++){
            double angle=rng.nextDouble()*Math.PI*2.0;
            double radius=inner+rng.nextDouble()*(outer-inner);
            int x=((origin.x+(int)Math.round(Math.cos(angle)*radius))>>4<<4)+8;
            int z=((origin.z+(int)Math.round(Math.sin(angle)*radius))>>4<<4)+8;
            ResourceLocation migrationDimension=ResourceLocation.tryParse(origin.dimension);
            ServerLevel migrationLevel=migrationDimension==null?null:server.getLevel(
                ResourceKey.create(Registries.DIMENSION,migrationDimension));
            if(migrationLevel==null || !migrationLevel.getWorldBorder().isWithinBounds(
                new BlockPos(x,migrationLevel.getSeaLevel(),z)))continue;
            // Nearby hostile forces influence escort planning, not a hard ban on
            // founding a refuge. Construction can be intercepted before ownership.
            if(!siteSeparated(server,origin.dimension,x,z,ClaimEvents.npcOwnerId(k.name))
                || !dryExpansionSite(server,origin.dimension,x,z))continue;
            String label=uniqueHoldingName(server,k,origin.dimension,x,z);
            ConstructionSite site=startConstruction(server,k,label,origin.dimension,x,z);
            k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (price)),"NpcKingdomManager.java:4944");k.growthProgress-=expansionCost(k);
            k.blockedExpansionCycles=0;k.expansionRetryCycles=0;
            k.migrationAttempts=0;k.migrationCooldown=24;
            invalidateGeopoliticalGeometry();state.setDirty();
            record(k,"MIGRATION began distant refuge construction "+label+" at "+x+", "+z+" for "+price+" emeralds; original holding retained");
            return site;
        }
        k.migrationAttempts=Math.min(16,k.migrationAttempts+1);
        k.migrationCooldown=12;
        state.setDirty();
        record(k,"MIGRATION search failed at distance "+inner+"-"+outer+" blocks; next attempt will widen the search");
        return null;
    }
    static int holdingFounder(CommandSourceStack src,String ownerName,int index,String founderName){
        State s=state(src.getServer());
        Kingdom owner=kingdom(src,ownerName),founder=kingdom(src,founderName);
        Territory holding=territory(owner,index);
        String previous=holding.founderName;
        foundBy(holding,founder);
        record(owner,"ADMIN HOLDING FOUNDER: "+holding.name+" founded by "+founder.name+
            " (previous attribution "+previous+")");
        s.setDirty();
        return reply(src,"Confirmed original founder of "+owner.name+" / "+holding.name+
            " as "+founder.name+"; future captures preserve this identity");
    }
    static int expandReal(CommandSourceStack src,String name){
        Kingdom k=kingdom(src,name);
        if(k.territories.isEmpty())throw new IllegalArgumentException("Create a first outpost at your location");
        ConstructionSite t=planExpansion(src.getServer(),k);
        if(t==null)throw new IllegalArgumentException("No separated expansion site found, or 32-territory cap reached");
        return reply(src,"Started UNCLAIMED construction of "+t.name+" at "+t.x+", "+t.z+"; finishes after "+HoldingConstructionMath.BUILD_CYCLES+" economic cycles if defended");
    }
    private static void record(Kingdom k,String message){
        k.decisionHistory.add(message);
        while(k.decisionHistory.size()>30)k.decisionHistory.remove(0);
        k.eventSerial++;
        KingdomAnalytics.note(k,message);
        categorize(k,"#"+k.eventSerial+"  "+message,message);
        k.nextDecision=message;
    }
    private static int companyCap(Kingdom k){
        int capacity=0;
        for(Territory t:k.territories)capacity+=localDeploymentCap(t);
        return capacity;
    }
    private static int expansionCost(Kingdom k){return cost(30+2*k.territories.size(),k,"expansion");}
    /** Forecast the value of an EMPTY frontier holding separately from the
     * value of developing its three new infrastructure slots. Construction itself
     * still pays the normal price, claims no free revenue, and builds no farms.
     * A bankrolled productive plan uses two actual Tier II charters: Tenant Farms
     * and Municipal Bazaar, with their complete recurring maintenance and growth
     * costs. No territorial growth is justified by imaginary passive chunk income. */
    private record ExpansionInvestment(boolean worthwhile,String reason,
                                       int marginalIncome,int marginalUpkeep,
                                       int remainingGrowthCost,int expectedPaybackCycles){}
    private static ExpansionInvestment expansionInvestment(MinecraftServer server,State state,
                                                            Kingdom k,boolean atWar,int reserve){
        int count=k.territories.size();
        if(count==0||count>=32)
            return new ExpansionInvestment(false,"no valid expansion capacity",0,0,0,-1);
        int oldTerm=Math.max(0,(count-1)*3),nextTerm=count*3;
        int extraHoldingUpkeep=Math.max(0,percent(nextTerm,mod(k,"upkeep"))-
            percent(oldTerm,mod(k,"upkeep")));
        int claimed=0,development=0;
        for(Territory hold:k.territories)if(hold.claimed){claimed++;development+=Math.max(0,hold.sizeChunks-3);}
        int currentIncome=holdingIncome(k);
        int immediateAdministration=HoldingInfrastructure.administration(
            NpcKingdomStability.administration(claimed+1,development,currentIncome),
            infrastructureEffect(k,"adminPercent"));
        // The founding detachment of ten soldiers has real upkeep after completion.
        int foundingGarrisonUpkeep=Math.max(1,percent(10,mod(k,"upkeep"))/10);
        int immediateUpkeep=extraHoldingUpkeep+foundingGarrisonUpkeep+
            Math.max(0,immediateAdministration-administrativeUpkeep(k));
        int immediateNet=-immediateUpkeep;
        int operatingNet=currentIncome+activeTradeIncome(state,k)-netEconomicUpkeep(k)-
            foreignUpkeep(state,k)-edictUpkeep(k);
        int slots=Math.max(0,companyCap(k)-activeCompanies(k));
        boolean militaryCapacityNeeded=slots<2&&(
            desiredCompanies(server,state,k,atWar)>activeCompanies(k)||atWar||
            "MILITARY_PREPARATION".equals(k.strategicFocus)||
            "FRONTIER_SECURITY".equals(k.strategicFocus));
        int foundationPrice=100;
        boolean solvent=operatingNet>=0||k.treasury>=reserve+foundationPrice+
            Math.max(0,-operatingNet)*4;
        boolean baseFunded=solvent&&k.treasury>=reserve+foundationPrice;
        boolean capacityCase=militaryCapacityNeeded&&operatingNet>=0&&
            immediateNet>=-Math.max(3,currentIncome/20)&&
            k.treasury>=reserve+foundationPrice+200;
        boolean strategicCase="TERRITORIAL_EXPANSION".equals(k.strategicFocus)&&
            operatingNet>=-immediateNet&&
            k.treasury>=reserve+foundationPrice+Math.max(250,currentIncome/2);

        // A normal economic kingdom can expand to create *future* productive
        // capacity, but only if it can pay for the infrastructure, not merely
        // the initial empty outpost. Both buildings fit inside three slots.
        HoldingInfrastructure.Building farms=new HoldingInfrastructure.Building(
            HoldingInfrastructure.Category.FARMS,2,"tenants");
        HoldingInfrastructure.Building market=new HoldingInfrastructure.Building(
            HoldingInfrastructure.Category.MARKET,2,"bazaar");
        int futureRawIncome=HoldingInfrastructure.effect(farms,"income")+
            HoldingInfrastructure.effect(market,"income");
        int futureIncome=percent(rawHoldingIncome(k)+futureRawIncome,mod(k,"income"))*
            (edict(k,NpcEdicts.Policy.MARTIAL_LAW)?85:100)/100-currentIncome;
        int futureHoldingIncome=currentIncome+futureIncome;
        int futureAdministration=HoldingInfrastructure.administration(
            NpcKingdomStability.administration(claimed+1,development,futureHoldingIncome),
            infrastructureEffect(k,"adminPercent"));
        int futureUpkeep=extraHoldingUpkeep+foundingGarrisonUpkeep+
            HoldingInfrastructure.maintenance(farms)+HoldingInfrastructure.maintenance(market)+
            futureAdministration-administrativeUpkeep(k);
        int futureNet=futureIncome-futureUpkeep;
        int businessPrice=2*(200+680);
        int totalProjectCost=foundationPrice+businessPrice;
        int futureGrowthNeeded=expansionCost(k)+2*(5+12);
        int growthWait=growthWaitCycles(k,Math.max(0,futureGrowthNeeded-k.growthProgress));
        int payback=ProductiveFrontierMath.paybackCycles(totalProjectCost,futureNet,growthWait);
        // Governing additional holdings has nonlinear administrative cost;
        // allow a longer but still finite return for a well-capitalized realm.
        int acceptablePayback=Math.min(320,180+60*Math.max(0,count-1));
        int openingPhase=foundationPrice+200; // paid first Tier-I business; no phantom charter
        boolean productive=baseFunded&&ProductiveFrontierMath.stagedJustified(k.treasury,reserve,
            openingPhase,immediateUpkeep,operatingNet,futureNet,payback,acceptablePayback);
        boolean worthwhile=baseFunded&&(productive||capacityCase||strategicCase)&&
            (!atWar||operatingNet>=0||k.treasury>=reserve+foundationPrice+500);
        String reason=worthwhile?
            productive?"staged productive frontier: founding and first business affordable; full plan net +"+
                futureNet+"/cycle, payback "+payback+" cycles":
            capacityCase?"needed deployment capacity":"territorial ambition funded from sustainable surplus":
            !baseFunded?"project financing or upkeep runway insufficient":
            futureNet<=0&&!capacityCase&&!strategicCase?
                "productive frontier would not cover its projected infrastructure and holding upkeep":
            !productive&&!capacityCase&&!strategicCase?
                "frontier needs "+openingPhase+" emeralds for founding and first farm, " +
                "six cycles of immediate upkeep, and a realistic full-project payback":
            "wartime liquidity preference";
        return new ExpansionInvestment(worthwhile,reason,
            futureIncome,futureUpkeep,openingPhase,payback);
    }

    /** Territorial confinement creates an economic incentive for conquest. Never loads chunks. */
    private static void evaluateExpansionPressure(MinecraftServer server,Kingdom k){
        if(k.territories.isEmpty()||!k.ai)return;
        // Only mark confinement after repeated failed searches, not a single unlucky attempt.
        if(k.blockedExpansionCycles<3){
            if(k.expansionPressure>0)k.expansionPressure=Math.max(0,k.expansionPressure-5);
            return;
        }
        k.expansionPressure=Math.min(100,k.expansionPressure+15);
        State s=state(server);
        // A war-weary kingdom must recover before deliberately provoking a new war.
        // A kingdom already at war must concentrate on that war, not provoke another.
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other)){
            if(!other.name.equalsIgnoreCase(k.pressureTarget))k.pressureTarget=other.name;
            record(k,"STRATEGY Existing war with "+other.name+"; additional war provocations suspended");
            s.setDirty();return;
        }
        Kingdom weakest=null;long lowest=Long.MAX_VALUE;
        // Retain the original selected opponent while it remains a valid neighbour.
        for(Kingdom other:s.kingdoms.values())if(other!=k&&other.name.equalsIgnoreCase(k.pressureTarget)){
            long pair=Long.MAX_VALUE;
            for(Territory ours:k.territories)for(Territory theirs:other.territories)
                if(ours.dimension.equals(theirs.dimension))
                    pair=Math.min(pair,distSq(ours.x,ours.z,theirs.x,theirs.z));
            if(relativeNeighbor(s,k,other,pair))weakest=other;
        }
        // Neighbours are other kingdoms with holdings within 2048 blocks of ours.
        for(Kingdom other:s.kingdoms.values()){
            if(other==k||other.territories.isEmpty())continue;
            long pair=Long.MAX_VALUE;
            for(Territory ours:k.territories)for(Territory theirs:other.territories)
                if(ours.dimension.equals(theirs.dimension))
                    pair=Math.min(pair,distSq(ours.x,ours.z,theirs.x,theirs.z));
            boolean neighbour=relativeNeighbor(s,k,other,pair);
            if(!neighbour)continue;
            int force=0;for(NpcPatrol p:other.patrols)force+=Math.max(0,p.strength);
            int guards=0;for(Territory t:other.territories)guards+=Math.max(0,t.garrisonSoldiers);
            long power=(long)force*10L+(long)guards*5L+other.territories.size()*50L+Math.max(0,other.treasury)/10L;
            if(weakest==null&&power<lowest){lowest=power;weakest=other;}
        }
        if(weakest==null){k.pressureTarget="";record(k,"STRATEGY Expansion blocked; no neighbouring NPC kingdom found");s.setDirty();return;}
        k.pressureTarget=weakest.name;
        int companies=0;for(NpcPatrol p:k.patrols)if(p.strength>0)companies++;
        int cap=companyCap(k);
        // Build up first. An understrength kingdom can still eventually start a war.
        if(companies<Math.max(2,desiredCompanies(server,s,k,false))&&k.expansionPressure<90){
            record(k,"STRATEGY Expansion blocked ("+k.blockedExpansionCycles+
                " searches); retain a sustainable field army "+companies+"/"+cap+
                "; neighboring rival "+weakest.name);
            s.setDirty();return;
        }
        // Profitable trade is preferable to forcing a war solely because space is tight.
        TradeRoute partner=s.tradeRoutes.get(tradeKey(k,weakest));
        if(partner!=null&&partner.lastProfit>0&&k.treasury>=upkeep(k)*2&&
            k.blockedExpansionCycles<3){
            record(k,"POLITICS ECONOMIC CHOICE: retain profitable trade with "+weakest.name+
                " rather than provoke a territorial war");s.setDirty();return;
        }
        // Mere poverty, or hypothetical border pressure without a field army,
        // cannot inflict automatic diplomatic hostility on another kingdom.
        int net=holdingIncome(k)+activeTradeIncome(s,k)-netEconomicUpkeep(k)
            -foreignUpkeep(s,k)-edictUpkeep(k);
        if(!KingdomBudgetPolicy.territorialGrievance(k.blockedExpansionCycles,
                companies,net,k.treasury,true)){
            record(k,"STRATEGY Frontier search blocked; rebuilding a financed field army before any territorial grievance against "+weakest.name);
            s.setDirty();return;
        }
        // Increase hostility gradually; this uses the same diplomatic store as the war AI.
        String key=weakest.name.toLowerCase(Locale.ROOT);
        int old=k.relations.getOrDefault(key,0);
        int updated=Math.max(-100,old-15);
        if(updated!=old){
            String ours="npc:"+k.name.toLowerCase(Locale.ROOT),theirs="npc:"+key;
            // Political grievance alters opinion, not formal war or truce status.
            k.relations.put(key,updated);
            DiplomacyManager.setScore(server,ours,theirs,updated);
        }
        // Diplomatic war readiness evaluates this pressure alongside local
        // conquest odds and existing-front reserves at the next review. Do not
        // bypass it with an unconditional territorial-pressure declaration.
        record(k,"STRATEGY Territorial confinement: "+weakest.name+" selected as weakest neighbour; regiments "+companies+"/"+cap+
            "; hostility "+updated+" (new wars require truce expiry)");
        s.setDirty();
    }

    /** Diplomatic war plans use the same bounded, virtual map as the campaign AI.
     * A weak *local* holding is a possible conquest even when the defender has a
     * larger army somewhere else. Every number here is an actual holding,
     * company, treasury, or diplomatic state: no unloaded chunks are visited. */
    private record WarOpportunity(Territory holding,int borderDistance,int attackers,
                                  int immediateDefense,int reserveDefense,int required,
                                  int freeAttackers,int warReserve,int existingFronts,
                                  int score,boolean exposed,boolean encroaching,
                                  boolean ancestralTarget,int occupiedAncestral,int reclaimBonus){}
    private static int existingWarFronts(MinecraftServer server,State s,Kingdom k){
        int fronts=0;
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))fronts++;
        if(DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name))fronts++;
        return fronts;
    }
    /** A second front consumes a defensible share of the standing field army.
     * Cautious rulers retain more troops against their current enemies; an
     * overwhelming existing enemy can absorb the entire available force.
     * This is a budget, NOT a prohibition on opening another war. */
    private static int existingWarReserve(MinecraftServer server,State s,Kingdom k){
        int total=mobileStrength(k);
        double reserveFraction=Math.max(0.35,Math.min(0.90,
            0.60+pref(k,"risk")/100.0));
        int reserve=0;
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))
            reserve+=(int)Math.ceil(mobileStrength(other)*reserveFraction);
        if(DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name))
            reserve+=Math.max(15,(int)Math.ceil(total*reserveFraction));
        return Math.min(total,reserve);
    }
    /** When assessing an EXISTING war, troops already assigned to that opponent
     * are available for that front. Reserve only against OTHER active enemies. */
    private static int reserveForOtherFronts(MinecraftServer server,State s,
                                              Kingdom attacker,Kingdom currentEnemy){
        int total=mobileStrength(attacker);
        double fraction=Math.max(0.35,Math.min(0.90,0.60+pref(attacker,"risk")/100.0));
        int reserve=0;
        for(Kingdom other:s.kingdoms.values())if(other!=attacker&&other!=currentEnemy
            &&enemies(server,attacker,other))
            reserve+=(int)Math.ceil(mobileStrength(other)*fraction);
        if(DiplomacyManager.npcAtWarWithPlayerKingdom(server,attacker.name))
            reserve+=Math.max(15,(int)Math.ceil(total*fraction));
        return Math.min(total,reserve);
    }
    private static int minimumOpportunityScore(Kingdom k){
        return Math.max(4,12+pref(k,"opportunity")/3+
            Math.max(0,pref(k,"risk"))/2);
    }
    /** Against a dramatically weaker new rival, an AI may risk a *small*
     * detachment from its existing-front reserve. The discount never reduces
     * a larger reserve below half the field army; no soldiers move here. */
    private static int warReserveForTarget(MinecraftServer server,State s,
                                           Kingdom attacker,Kingdom defender){
        int reserve=existingWarReserve(server,s,attacker);
        int own=mobileStrength(attacker),enemy=mobileStrength(defender);
        if(reserve>0&&own>0&&enemy*2<own){
            double weakness=1.0-2.0*enemy/own;
            int release=(int)Math.floor(reserve*0.25*weakness);
            reserve=Math.max(Math.min(reserve,(own+1)/2),reserve-release);
        }
        return reserve;
    }
    /** Find the best noncapital enemy holding using the actual relative border
     * geometry. Nearby companies can muster for the invasion; distant companies
     * do not count as though they were already on that flank. Defender garrisons
     * never count as mobile troops, and reserves are discounted by arrival time. */
    private static WarOpportunity bestWarOpportunity(MinecraftServer server,State s,
                                                     Kingdom attacker,Kingdom defender){
        if(feudalAligned(attacker,defender)
            ||attacker.territories.isEmpty()||defender.territories.size()<2)return null;
        boolean currentWar=enemies(server,attacker,defender);
        int ownForce=mobileStrength(attacker),warReserve=currentWar?
            reserveForOtherFronts(server,s,attacker,defender):
            warReserveForTarget(server,s,attacker,defender);
        int fronts=Math.max(0,existingWarFronts(server,s,attacker)-(currentWar?1:0));
        int defenderForce=mobileStrength(defender);
        int occupiedAncestral=ancestralHoldingsIn(attacker,defender);
        int reclaimPercent=Math.max(0,100+mod(attacker,"reclaim")+pref(attacker,"reclaim"));
        int secondFrontPenalty=fronts*(6+Math.min(18,defenderForce/5));
        TradeRoute partner=s.tradeRoutes.get(tradeKey(attacker,defender));
        int tradePenalty=partner==null?0:(int)Math.ceil(
            (partner.lastProfit*2.0+18.0)*Math.max(0,100+pref(attacker,"trade_bias"))/100.0);
        int defenderNet=holdingIncome(defender)+activeTradeIncome(s,defender)
            -netEconomicUpkeep(defender)-foreignUpkeep(s,defender)-edictUpkeep(defender);
        int enemyEconomicWeakness=(defenderNet<0?8:0)+
            (defender.treasury<Math.max(150,netEconomicUpkeep(defender)*2)?4:0);
        // Home-front vulnerability is shared by all possible targets: calculate
        // it once per pair, rather than rescanning every company per holding.
        int homeRisk=0;
        for(int hi=0;hi<attacker.territories.size();hi++){
            Territory home=attacker.territories.get(hi);
            if(!home.claimed)continue;
            int nearbyThreat=0;
            for(Kingdom foe:s.kingdoms.values())if(foe!=attacker
                &&(foe==defender||enemies(server,attacker,foe)))
                for(NpcPatrol p:foe.patrols)if(p.strength>0&&home.dimension.equals(p.dimension)
                    &&distSq(p.x,p.z,home.x,home.z)<=512L*512L)nearbyThreat+=p.strength;
            int localCover=Math.max(0,home.garrisonSoldiers);
            for(NpcPatrol p:attacker.patrols)if(p.strength>0&&home.dimension.equals(p.dimension)
                &&distSq(p.x,p.z,home.x,home.z)<=192L*192L)localCover+=p.strength;
            if(nearbyThreat>localCover+5)homeRisk+=hi==0?24:10;
        }
        WarOpportunity best=null;
        for(int ti=firstTargetIndex(attacker,defender);ti<defender.territories.size();ti++){
            Territory target=defender.territories.get(ti);
            if(!target.claimed)continue;
            long nearest=Long.MAX_VALUE;
            for(Territory home:attacker.territories)if(home.claimed&&home.dimension.equals(target.dimension))
                nearest=Math.min(nearest,distSq(home.x,home.z,target.x,target.z));
            boolean ancestralTarget=ancestral(attacker,target);
            // A former home holding remains a target farther from today's border,
            // but must still be within a credible staging distance.
            if(nearest==Long.MAX_VALUE)continue;
            int distance=(int)Math.ceil(Math.sqrt(nearest));
            long defenderSupport=Long.MAX_VALUE;
            for(Territory back:defender.territories)if(back!=target&&back.claimed
                &&back.dimension.equals(target.dimension))
                defenderSupport=Math.min(defenderSupport,distSq(back.x,back.z,target.x,target.z));
            // Use the closest operational cluster, not an arbitrary 1200-block
            // eligibility radius or every company in a potentially huge world.
            long nearestCompany=Long.MAX_VALUE;
            for(NpcPatrol p:attacker.patrols)if(p.strength>0&&target.dimension.equals(p.dimension))
                nearestCompany=Math.min(nearestCompany,distSq(p.x,p.z,target.x,target.z));
            int attackers=0;
            if(nearestCompany!=Long.MAX_VALUE){
                double stagingDistance=Math.sqrt(nearestCompany);
                double maxDistance=stagingDistance*1.5+256;
                for(NpcPatrol p:attacker.patrols)if(p.strength>0&&target.dimension.equals(p.dimension)
                    &&distSq(p.x,p.z,target.x,target.z)<=maxDistance*maxDistance)
                    attackers+=p.strength;
            }
            int free=Math.min(attackers,Math.max(0,ownForce-warReserve));
            int immediate=Math.max(0,target.garrisonSoldiers),reserves=0,slow=0;
            for(NpcPatrol p:defender.patrols)if(p.strength>0&&target.dimension.equals(p.dimension)){
                long d=distSq(p.x,p.z,target.x,target.z);
                if(d<=288L*288L)immediate+=p.strength;
                else if(d<=864L*864L)reserves+=p.strength;
                else if(d<=1440L*1440L)slow+=p.strength;
            }
            int effectiveDefense=immediate+(int)Math.ceil(reserves*0.65+slow*0.25);
            int required=Math.max(10,(int)Math.ceil((effectiveDefense+3)*doctrine(attacker).attackMargin));
            boolean exposed=immediate<=16&&reserves<=10;
            // Territorial pressure is relative to the two kingdoms' current
            // holding distribution. No fixed 768-block geopolitical gate.
            boolean encroaching=relativeNeighbor(s,attacker,defender,nearest)||
                (defenderSupport!=Long.MAX_VALUE&&nearest*2<defenderSupport);
            int borderValue=(int)Math.round(25.0/(1.0+distance/750.0));
            int isolated=defenderSupport>=768L*768L?8:0;
            int localValue=immediate<=10?15:immediate<=20?8:0;
            int reclaimBonus=(int)Math.round((Math.min(40,occupiedAncestral*8)+
                (ancestralTarget?18:0))*reclaimPercent/100.0);
            int score=(int)Math.round((free-required)*1.3)+borderValue+localValue-
                (int)Math.min(35,Math.round(distance/450.0))+
                enemyEconomicWeakness+isolated+reclaimBonus-secondFrontPenalty-tradePenalty-homeRisk;
            WarOpportunity choice=new WarOpportunity(target,distance,attackers,immediate,
                reserves,required,free,warReserve,fronts,score,exposed,encroaching,ancestralTarget,occupiedAncestral,reclaimBonus);
            boolean viable=choice.freeAttackers()>=choice.required()&&
                choice.score()>=minimumOpportunityScore(attacker);
            boolean bestViable=best!=null&&best.freeAttackers()>=best.required()&&
                best.score()>=minimumOpportunityScore(attacker);
            if(best==null||(viable&&!bestViable)||
                (viable==bestViable&&(choice.score()>best.score()||
                (choice.score()==best.score()&&choice.borderDistance()<best.borderDistance()))))best=choice;
        }
        return best;
    }
    /** A close, genuinely exposed enemy outpost is a territorial grievance.
     * This allows an incursion to motivate a limited war at -20 relations,
     * but not a surprise war against a friendly or well-defended neighbour. */
    private static boolean territorialGrievance(Kingdom k,WarOpportunity o){
        return o!=null&&o.encroaching()&&o.exposed()&&o.freeAttackers()>=o.required()
            &&o.score()>=minimumOpportunityScore(k)+8;
    }
    /** Historical ownership changes diplomatic motivation, never bypasses the
     * troop, treasury, war weariness or truce gates. */
    private static boolean ancestralGrievance(Kingdom k,WarOpportunity o){
        return o!=null&&o.ancestralTarget()&&o.freeAttackers()>=o.required()
            &&o.score()>=minimumOpportunityScore(k);
    }
    private static void assessPoliticalOpportunity(MinecraftServer server,State s,Kingdom k){
        String old=k.opportunityTarget;
        k.opportunityTarget="";k.opportunityStrength=0;
        if(!k.ai||!k.overlordId.isBlank()
            ||edict(k,NpcEdicts.Policy.RECONSTRUCTION)||k.territories.isEmpty()
            ||k.treasury<Math.max(150,Math.min(500,upkeep(k)))||mobileStrength(k)<10){
            if(!old.isBlank()){
                record(k,"POLITICS OPPORTUNITY CANCELLED: insufficient troops, treasury or readiness");
                s.setDirty();
            }
            return;
        }
        int best=Integer.MIN_VALUE;
        for(Kingdom other:s.kingdoms.values())if(other!=k&&other.ai
            &&!other.overlordId.equals(k.kingdomId.toString())
            &&!enemies(server,k,other)){
            int relations=DiplomacyManager.score(server,"npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT));
            if(relations>0||DiplomacyManager.truceRemaining(server,
                "npc:"+k.name.toLowerCase(Locale.ROOT),"npc:"+other.name.toLowerCase(Locale.ROOT))>0)continue;
            WarOpportunity o=bestWarOpportunity(server,s,k,other);
            if(o==null||o.freeAttackers()<o.required()||o.score()<minimumOpportunityScore(k))continue;
            if(relations>-20&&!territorialGrievance(k,o)&&!ancestralGrievance(k,o))continue;
            if(o.score()>best){best=o.score();k.opportunityTarget=other.name;
                k.opportunityStrength=o.freeAttackers()-o.required();}
        }
        if(!old.equals(k.opportunityTarget)){
            record(k,k.opportunityTarget.isBlank()?"POLITICS OPPORTUNITY EXPIRED: no accessible exposed border holding":
                "POLITICS OPPORTUNITY: "+k.opportunityTarget+
                " has a conquerable border holding; free attack strength above required "+
                k.opportunityStrength+" after existing-war reserves");
            s.setDirty();
        }
    }
    private record BorderWarReadiness(boolean ready,String reason,int threshold,
                                      int force,int enemyForce,int nearestHoldDistance,
                                      WarOpportunity opportunity,int fronts,int reserve,
                                      String casusBelli,CampaignChoice opening){}
    /** War declarations must have at least one objective that the SAME
     * campaign planner can launch. A political grievance alone never orders
     * recruitment into an unwinnable or inaccessible war. */
    private static CampaignChoice launchableOpeningCampaign(MinecraftServer server,State s,
                                                              Kingdom attacker,Kingdom defender){
        if(!attacker.overlordId.isBlank()
            ||defender.overlordId.equals(attacker.kingdomId.toString())
            ||attacker.treasury<200||
            netEconomicUpkeep(attacker)+foreignUpkeep(s,attacker)+edictUpkeep(attacker)>
                Math.max(1,holdingIncome(attacker)+activeTradeIncome(s,attacker))*1.15||
            "STRATEGIC RECOVERY".equals(attacker.grandPosture)||
            "MILITARY BUILDUP".equals(attacker.grandPosture)||
            "DESPERATE DEFENSE".equals(attacker.grandPosture))return null;
        CampaignChoice best=null;
        double bestValue=Double.NEGATIVE_INFINITY;
        for(int i=firstTargetIndex(attacker,defender);i<defender.territories.size();i++){
            Territory target=defender.territories.get(i);
            if(!target.claimed||!permittedObjective(attacker,defender,target))continue;
            CampaignChoice c=assessCampaignTarget(server,s,attacker,defender,target);
            if(c==null)continue;
            double value=operationalValue(attacker,c);
            if(value<8||c.score<8||
                allocatableStrength(server,s,attacker,target)<campaignRequired(attacker,c))continue;
            if(value>bestValue){best=c;bestValue=value;}
        }
        return best;
    }
    /** Political thresholds still apply. A valid military target is now required
     * before a political decision can initiate an offensive war. */
    private static boolean contestedInfluence(Kingdom first,Kingdom second){
        for(Territory a:first.territories)if(a.claimed)
            for(Territory b:second.territories)if(b.claimed&&a.dimension.equals(b.dimension)){
                long reach=HoldingInfrastructure.influenceRadius(a.infrastructure)+
                    HoldingInfrastructure.influenceRadius(b.infrastructure);
                if(distSq(a.x,a.z,b.x,b.z)<=reach*reach)return true;
            }
        return false;
    }

    private static BorderWarReadiness borderWarReadiness(MinecraftServer server,State s,
                                                         Kingdom attacker,Kingdom defender,int relations){
        ForeignRecon current=s.foreignRecon.get(foreignKey(attacker,defender));
        boolean informed=current!=null&&current.until>simulationNow(server);
        return borderWarReadiness(server,s,attacker,defender,relations,informed);
    }
    /** Counterfactual evaluation for paid intelligence: the SAME war planner
     * decides if information would make a permitted opening feasible. No
     * mutation, forged recon report, or money changes during evaluation. */
    private static BorderWarReadiness borderWarReadiness(MinecraftServer server,State s,
                                                         Kingdom attacker,Kingdom defender,
                                                         int relations,boolean informed){
        int normalThreshold=Math.max(-80,Math.min(-45,
            -60-pref(attacker,"risk")/2-pref(attacker,"opportunity")/3));
        int force=mobileStrength(attacker),enemyForce=mobileStrength(defender);
        int fronts=existingWarFronts(server,s,attacker),reserve=warReserveForTarget(server,s,attacker,defender);
        WarOpportunity opportunity=bestWarOpportunity(server,s,attacker,defender);
        long nearest=Long.MAX_VALUE;
        for(Territory ours:attacker.territories)for(Territory theirs:defender.territories)
            if(ours.dimension.equals(theirs.dimension))
                nearest=Math.min(nearest,distSq(ours.x,ours.z,theirs.x,theirs.z));
        int distance=nearest==Long.MAX_VALUE?-1:(int)Math.ceil(Math.sqrt(nearest));
        boolean grievance=territorialGrievance(attacker,opportunity);
        boolean homeland=ancestralGrievance(attacker,opportunity);
        int threshold=homeland?Math.max(-10,normalThreshold):
            grievance?Math.max(-20,normalThreshold):normalThreshold;
        String ak="npc:"+attacker.name.toLowerCase(Locale.ROOT),
            bk="npc:"+defender.name.toLowerCase(Locale.ROOT);
        long truce=DiplomacyManager.truceRemaining(server,ak,bk);
        long recoveryUntil=Math.max(attacker.peaceUntil.getOrDefault(defender.name.toLowerCase(Locale.ROOT),0L),
            defender.peaceUntil.getOrDefault(attacker.name.toLowerCase(Locale.ROOT),0L));
        boolean homelandDanger=false;
        if(!attacker.territories.isEmpty()){
            Territory capital=attacker.territories.get(0);
            int foreignIntruders=0;
            // A postwar exception must be a NEW incursion by this specific
            // former opponent. Generic danger from a third kingdom does not
            // justify immediately restarting this bilateral war.
            for(NpcPatrol intruder:nearbyPatrols(defender,capital.dimension,
                    capital.x,capital.z,192))if(intruder.strength>0
                &&intruder.dimension.equals(capital.dimension)
                &&distSq(intruder.x,intruder.z,capital.x,capital.z)<=192L*192L)
                foreignIntruders+=intruder.strength;
            homelandDanger=relations<=-40&&foreignIntruders>Math.max(8,
                friendlyStrengthNear(attacker,capital,192L*192L)/2);
        }
        int recurringNet=holdingIncome(attacker)+activeTradeIncome(s,attacker)-
            netEconomicUpkeep(attacker)-foreignUpkeep(s,attacker)-edictUpkeep(attacker);
        int treasuryFloor=Math.max(250,Math.min(700,netEconomicUpkeep(attacker)+edictUpkeep(attacker)));
        boolean localReady=opportunity!=null&&opportunity.freeAttackers()>=opportunity.required()
            &&opportunity.score()>=minimumOpportunityScore(attacker)-(informed?8:0);
        boolean ambitions=localReady&&(homeland||
            (grievance&&contestedInfluence(attacker,defender))||
            (pref(attacker,"opportunity")>=20&&opportunity.exposed()));
        String blocker=null;
        if(!enabled)blocker="NPC simulation disabled";
        else if(!attacker.ai||!defender.ai)blocker="kingdom AI disabled";
        else if(attacker.territories.isEmpty()||defender.territories.isEmpty())blocker="one kingdom has no holdings";
        else if(DiplomacyManager.isAtWar(server,ak,bk))blocker="already at war";
        else if(DiplomacyManager.hasFormalAlliance(server,ak,bk))blocker="formal defensive alliance";
        else if(DiplomacyManager.hasNonAggressionPact(server,ak,bk))blocker="non-aggression agreement";
        else if(edict(attacker,NpcEdicts.Policy.RECONSTRUCTION))blocker="reconstruction commitment";
        else if(compactPartner(attacker,defender.name))blocker="Merchant Compact protects this trading partner";
        else if(truce>0)blocker="truce active for "+duration(truce);
        else if(NpcKingdomStability.warReadinessBlocked(simulationNow(server),recoveryUntil,
            attacker.warWeariness,attacker.treasury,recurringNet,homelandDanger))
            blocker="postwar reconstruction for "+duration(recoveryUntil-simulationNow(server));
        else if(attacker.warWeariness>=75&&recurringNet<0)
            blocker="army and treasury have not recovered from war exhaustion";
        else if(relations>threshold&&!ambitions)blocker="relations "+relations+" (needs "+threshold+
            " or lower"+(homeland?" to reclaim a founding holding":grievance?" for exposed border holding":"")+")";
        else if(distance<0)blocker="no reachable holdings in the same dimension";
        else if(force<10)blocker="field army "+force+" soldiers (needs at least 10)";
        else if(attacker.treasury<treasuryFloor)blocker="treasury "+attacker.treasury+
            " emeralds (needs "+treasuryFloor+")";
        else if(localReady)blocker=null;
        else if(fronts>0)blocker="second-front reserve "+reserve+"/"+force+
            " for "+fronts+" existing war(s); "+(opportunity==null?"no exposed noncapital target":
            opportunity.holding().name+" local free "+opportunity.freeAttackers()+
            "/"+opportunity.required()+", score "+opportunity.score()+
            "/"+minimumOpportunityScore(attacker));
        else{
            // No isolated outpost: sufficiently hostile peers may still start
            // a conventional first war, subject to personality and force odds.
            double odds=Math.max(0.5,(informed?0.70:0.75)*(100.0+pref(attacker,"risk")+
                pref(attacker,"opportunity")/2.0)/100.0);
            int needed=Math.max(10,(int)Math.ceil(enemyForce*odds));
            if(force<needed)blocker="field army "+force+" vs "+enemyForce+
                " enemy soldiers (needs at least "+needed+")";
        }
        CampaignChoice opening=blocker==null?
            launchableOpeningCampaign(server,s,attacker,defender):null;
        if(blocker==null&&opening==null)
            blocker="no launchable campaign (eligible troops, value, posture or operating costs)";
        WarOpeningMemory failedOpening=attacker.warOpeningMemory.get(lower(defender));
        if(blocker==null&&opening!=null&&failedOpening!=null&&failedOpening.failed()&&
            !NpcKingdomStability.repeatWarOpeningAllowed(
                failedOpening.objectiveKey().equals(campaignKey(opening)),homelandDanger,
                failedOpening.localMargin(),
                allocatableStrength(server,s,attacker,opening.holding())-campaignRequired(attacker,opening),
                failedOpening.fieldMargin(),force-enemyForce))
            blocker="previous no-objective campaign unchanged: need improved siege and field advantage or new target";
        String cause=localReady&&opportunity!=null?
            (opportunity.ancestralTarget()?"reclaim founding holding ":"exposed "+defender.name+" holding ")+opportunity.holding().name+
            " ("+opportunity.freeAttackers()+" free vs "+opportunity.required()+
            " required; score "+opportunity.score()+
            (opportunity.occupiedAncestral()>0?", "+opportunity.occupiedAncestral()+
                " occupied ancestral holdings, reclaim bonus +"+opportunity.reclaimBonus():"")+")":
            "prolonged border hostility (relations "+relations+")";
        KingdomSimulationDebugger.decision(server,"WAR_DECLARATION_READINESS",attacker,
            "defender",defender.name,"relations",relations,"requiredRelations",threshold,
            "ready",blocker==null,"blocker",blocker==null?"NONE":blocker,
            "ownFieldStrength",force,"enemyFieldStrength",enemyForce,"warFronts",fronts,
            "reservedFieldStrength",reserve,"nearestBorderDistance",distance,"truceTicks",truce,
            "recoveryRemainingTicks",Math.max(0L,recoveryUntil-simulationNow(server)),
            "recurringNet",recurringNet,"capitalThreatException",homelandDanger,
            "informedReconAssumption",informed,
            "localTarget",opportunity==null?"NONE":opportunity.holding().name,
            "localScore",opportunity==null?null:opportunity.score(),
            "localRequired",opportunity==null?null:opportunity.required(),
            "localFree",opportunity==null?null:opportunity.freeAttackers(),
            "minimumOpportunityScore",minimumOpportunityScore(attacker),
            "launchableOpeningTarget",opening==null?"NONE":campaignKey(opening));
        return new BorderWarReadiness(blocker==null,blocker==null?
            (localReady?"exposed holding within reach":"ready for conventional border war"):blocker,
            threshold,force,enemyForce,distance,opportunity,fronts,reserve,cause,opening);
    }
    private static Kingdom chooseBorderWarAggressor(Kingdom a,Kingdom b,
                                                     BorderWarReadiness ar,BorderWarReadiness br){
        if(!ar.ready())return br.ready()?b:null;
        if(!br.ready())return a;
        double aDrive=(double)ar.force()/Math.max(1,ar.enemyForce())
            +(ar.opportunity()==null?0:ar.opportunity().score()/100.0)
            -pref(a,"risk")/100.0-pref(a,"opportunity")/200.0;
        double bDrive=(double)br.force()/Math.max(1,br.enemyForce())
            +(br.opportunity()==null?0:br.opportunity().score()/100.0)
            -pref(b,"risk")/100.0-pref(b,"opportunity")/200.0;
        if(aDrive!=bDrive)return aDrive>bDrive?a:b;
        return a.name.compareToIgnoreCase(b.name)<=0?a:b;
    }
    /** Peace uses the outcome of the actual 60-second military review, not a
     * second potentially divergent or expensive target scan. If a review is
     * missing or stale, the kingdom has not demonstrated a genuine deadlock. */
    private static boolean operationalOffensiveFeasible(MinecraftServer server,
                                                        Kingdom attacker,Kingdom defender){
        long age=simulationNow(server)-attacker.lastOperationalReviewAt;
        boolean reviewed=attacker.lastOperationalReviewAt!=Long.MIN_VALUE &&
            age>=0&&age<=18000L;
        boolean actionable=attacker.actionableCampaignByOpponent.getOrDefault(
            defender.name.toLowerCase(Locale.ROOT),false);
        if(KingdomSimulationDebugger.active())
            KingdomSimulationDebugger.decision(server,"WAR_PEACE_OPERATIONAL_CHECK",attacker,
                "opponent",defender.name,"reviewAvailable",reviewed,
                "reviewAgeTicks",reviewed?age:null,"actionable",actionable,
                "source","Latest actual campaign eligibility review");
        // An outdated or absent operational review is NOT affirmative evidence
        // that a future attack remains viable. Otherwise a stranded war with
        // zero current objectives can suppress recovery and diplomacy forever.
        // The peace loop separately requires several consecutive deadlock cycles
        // and checks active engagements / mobilizing objectives before settling.
        return reviewed && actionable;
    }
    /** A war is not stalled while troops are fighting or committed companies
     * are making actual progress. Only then assess the objective-level costs. */
    private static boolean warDeadlocked(MinecraftServer server,State s,Kingdom a,Kingdom b){
        for(NpcPatrol p:a.patrols)if(p.strength>0&&engaged(server,s,p))return false;
        for(NpcPatrol p:b.patrols)if(p.strength>0&&engaged(server,s,p))return false;
        long now=simulationNow(server);
        for(Kingdom commander:List.of(a,b)){
            Kingdom foe=commander==a?b:a;
            for(CampaignObjective objective:commander.campaignObjectives.values()){
                if(!objective.key.startsWith(foe.name+":"))continue;
                if(now-objective.lastProgressAt>36000L)continue;
                int assigned=0;boolean mobilizing=false;
                for(NpcPatrol patrol:commander.patrols)if(patrol.strength>0&&
                    objective.key.equals(patrol.objectiveKey)){
                    assigned+=patrol.strength;
                    mobilizing|="OFFENSIVE".equals(patrol.order)||"MUSTER".equals(patrol.order);
                }
                if(mobilizing&&assigned>=objective.required)return false;
            }
        }
        // Campaign feasibility is a military choice; political hostility is not
        // itself proof that a practical assault is available.
        return !operationalOffensiveFeasible(server,a,b)
            &&!operationalOffensiveFeasible(server,b,a);
    }
    private static int deadlockPeaceCycles(Kingdom a,Kingdom b,boolean economicStrain){
        int personality=a==b?pref(a,"peace"):
            (pref(a,"peace")+pref(b,"peace"));
        return Math.max(economicStrain?2:4,
            (economicStrain?3:6)+(int)Math.round(personality/(economicStrain?30.0:20.0)));
    }
    private static int isolationValue(MinecraftServer server,State s,Kingdom owner,Kingdom target){
        int value=0;
        for(Kingdom third:s.kingdoms.values())if(third!=owner&&third!=target&&third.ai){
            int ownRel=DiplomacyManager.score(server,"npc:"+lower(owner),"npc:"+lower(third));
            int theirRel=DiplomacyManager.score(server,"npc:"+lower(target),"npc:"+lower(third));
            TradeRoute route=s.tradeRoutes.get(tradeKey(target,third));
            // Third parties participate only if favouring the sponsor makes sense.
            if(route!=null&&ownRel>=30&&ownRel>=theirRel+10&&theirRel>-10)
                value=Math.max(value,tradeProfit(target,third.name,route.lastProfit));
        }
        return value;
    }
    private static void applyIsolation(MinecraftServer server,State s,Kingdom owner,Kingdom target){
        Kingdom chosen=null;int best=0;
        for(Kingdom third:s.kingdoms.values())if(third!=owner&&third!=target&&third.ai){
            int ownRel=DiplomacyManager.score(server,"npc:"+lower(owner),"npc:"+lower(third));
            int theirRel=DiplomacyManager.score(server,"npc:"+lower(target),"npc:"+lower(third));
            TradeRoute route=s.tradeRoutes.get(tradeKey(target,third));
            if(route==null||ownRel<30||ownRel<theirRel+10||theirRel<=-10)continue;
            int value=tradeProfit(target,third.name,route.lastProfit);
            if(value>best){best=value;chosen=third;}
        }
        if(chosen==null||owner.treasury<foreignReserve(owner)+20)return;
        // Incentive for the independent partner: this is a paid diplomatic concession,
        // not a free order overriding another kingdom's economic preferences.
        owner.treasury=KingdomSimulationDebugger.emeraldChange(owner,(owner.treasury - (20)),"NpcKingdomManager.java:5567");chosen.treasury=KingdomSimulationDebugger.emeraldChange(chosen,(Math.min(1_000_000,chosen.treasury+20)),"NpcKingdomManager.java:5567");
        relationShift(server,target,chosen,-8);
        record(owner,"FOREIGN ISOLATION: paid 20 emeralds to "+chosen.name+
            " to distance it from "+target.name+"; their relations -8");
        record(chosen,"FOREIGN CONCESSION: received 20 emeralds from "+owner.name+
            "; relations with "+target.name+" declined by 8");
        s.setDirty();
    }
    /** Conservative local-access assessment. No pathfinding, chunk loads or transports. */
    private static boolean reachableKingdoms(Kingdom a,Kingdom b,int distance){
        long limit=(long)distance*distance;
        for(Territory x:a.territories)for(Territory y:b.territories)
            if(x.dimension.equals(y.dimension)&&distSq(x.x,x.z,y.x,y.z)<=limit)return true;
        return false;
    }
    private static boolean sharedThreat(MinecraftServer server,State s,Kingdom a,Kingdom b){
        for(Kingdom foe:s.kingdoms.values())if(foe!=a&&foe!=b){
            String id="npc:"+lower(foe);
            int x=DiplomacyManager.score(server,"npc:"+lower(a),id);
            int y=DiplomacyManager.score(server,"npc:"+lower(b),id);
            if(x<=-25&&y<=-25&&(reachableKingdoms(a,foe,2048)||reachableKingdoms(b,foe,2048)))return true;
        }
        return false;
    }
    // Directional, persisted diplomatic favor. This is an invitation to negotiate,
    // never an obligation to surrender soldiers, money or sovereign territory.
    private static String favorKey(Kingdom petitioner,Kingdom recipient){
        return "tribute:favor:"+lower(petitioner)+":"+lower(recipient);
    }
    private static boolean activeFavor(State s,Kingdom petitioner,Kingdom recipient,long now){
        return now<s.foreignOperationCooldown.getOrDefault(favorKey(petitioner,recipient),0L);
    }
    private static boolean pendingFavor(State s,Kingdom a,Kingdom b,long now){
        return activeFavor(s,a,b,now)||activeFavor(s,b,a,now);
    }
    private static void consumeFavor(State s,Kingdom a,Kingdom b,long now){
        if(activeFavor(s,a,b,now))s.foreignOperationCooldown.remove(favorKey(a,b));
        else if(activeFavor(s,b,a,now))s.foreignOperationCooldown.remove(favorKey(b,a));
        s.setDirty();
    }
    // Recipient's cash need is based on actual military expenses and income.
    private static int tributeNeed(Kingdom receiver){
        return Math.max(600,Math.max(upkeep(receiver)*6,
            Math.max(0,upkeep(receiver)-holdingIncome(receiver))*8+foreignReserve(receiver)));
    }
    /** Alliances are scarce political commitments, never automatic friendships.
     * Each active partner consumes a slot and may become a future rival. */
    private static int defensiveTreatyCount(State state,Kingdom k,long now){
        int total=0;
        String id=lower(k);
        for(ForeignTreaty treaty:state.foreignTreaties.values())
            if(treaty.kind==TreatyKind.DEFENSIVE_ALLIANCE&&treaty.until>now&&
                (treaty.first.equals(id)||treaty.second.equals(id)))total++;
        return total;
    }

    private static void foreignTreatiesCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(var it=s.foreignTreaties.entrySet().iterator();it.hasNext();){
            ForeignTreaty treaty=it.next().getValue();
            Kingdom a=s.kingdoms.get(treaty.first),b=s.kingdoms.get(treaty.second);
            boolean active=a!=null&&b!=null&&a.ai&&b.ai;
            int rel=active?DiplomacyManager.score(server,"npc:"+lower(a),"npc:"+lower(b)):0;
            // Internal feudal protection supersedes paid external treaties.
            // Termination has no refund, and prevents duplicated upkeep.
            boolean broke=!active||feudalAligned(a,b)||now>=treaty.until||
                DiplomacyManager.isAtWar(server,"npc:"+treaty.first,"npc:"+treaty.second)||
                (treaty.kind==TreatyKind.DEFENSIVE_ALLIANCE?rel<25:rel<0);
            if(!broke&&treaty.kind.upkeep>0){
                broke=a.treasury<foreignReserve(a)+treaty.kind.upkeep ||
                    b.treasury<foreignReserve(b)+treaty.kind.upkeep;
                if(!broke){a.treasury=KingdomSimulationDebugger.emeraldChange(a,(a.treasury - (treaty.kind.upkeep)),"NpcKingdomManager.java:5625");b.treasury=KingdomSimulationDebugger.emeraldChange(b,(b.treasury - (treaty.kind.upkeep)),"NpcKingdomManager.java:5625");
                    record(a,"FOREIGN TREATY "+treaty.kind+" with "+b.name+
                        ": -"+treaty.kind.upkeep+" emerald upkeep");
                    record(b,"FOREIGN TREATY "+treaty.kind+" with "+a.name+
                        ": -"+treaty.kind.upkeep+" emerald upkeep");}
            }
            if(broke){
                it.remove();
                if(active){record(a,"FOREIGN TREATY "+treaty.kind+" with "+b.name+" ended: "+
                    (feudalAligned(a,b)?"shared overlord provides internal protection":
                        "expired or no longer sustainable"));
                    record(b,"FOREIGN TREATY "+treaty.kind+" with "+a.name+" ended");}
                s.setDirty();
            }else {treaty.cycles++;s.setDirty();}
        }
        // Consider each potential agreement once per unordered pair per review.
        List<Kingdom> kingdoms=new ArrayList<>(s.kingdoms.values());
        for(int i=0;i<kingdoms.size();i++)for(int j=i+1;j<kingdoms.size();j++){
            Kingdom a=kingdoms.get(i),b=kingdoms.get(j);
            if(!a.ai||!b.ai||a.territories.isEmpty()||b.territories.isEmpty()
                ||feudalAligned(a,b))continue; // No fee to purchase existing feudal protection.
            String key=pairKey(a,b);
            if(s.foreignTreaties.containsKey(key)||now<s.foreignOperationCooldown.getOrDefault("treaty:"+key,0L))continue;
            int rel=DiplomacyManager.score(server,"npc:"+lower(a),"npc:"+lower(b));
            if(DiplomacyManager.isAtWar(server,"npc:"+lower(a),"npc:"+lower(b)))continue;
            boolean neighbour=reachableKingdoms(a,b,1536);
            TradeRoute sharedRoute=s.tradeRoutes.get(key);
            boolean trading=sharedRoute!=null;
            boolean threat=sharedThreat(server,s,a,b);
            boolean borderRisk=neighbour&&(a.expansionPressure>=30||b.expansionPressure>=30||
                a.personality.equals("aggressive")||b.personality.equals("aggressive")||
                a.personality.equals("expansionist")||b.personality.equals("expansionist"));
            boolean profitableTrade=trading&&tradeProfit(a,b.name,sharedRoute.lastProfit)>=20&&
                tradeProfit(b,a.name,sharedRoute.lastProfit)>=20;
            // A substantial gift temporarily opens negotiation below the usual
            // standing threshold; mutual interests and affordability still decide.
            boolean favor=pendingFavor(s,a,b,now);
            TreatyKind proposed=(rel>=50||favor&&rel>=30)&&threat?TreatyKind.DEFENSIVE_ALLIANCE:
                (rel>=25||favor&&rel>=10)&&(neighbour||trading)&&
                (threat||borderRisk||profitableTrade&&rel<45)?TreatyKind.NON_AGGRESSION:null;
            if(proposed==null)continue;
            int aScore=KingdomPersonality163.treatyScore(a.personality,threat,neighbour,rel,mobileStrength(b));
            int bScore=KingdomPersonality163.treatyScore(b.personality,threat,neighbour,rel,mobileStrength(a));
            int aAlliances=defensiveTreatyCount(s,a,now),bAlliances=defensiveTreatyCount(s,b,now);
            boolean allianceCapacity=aAlliances<KingdomPersonality163.treatyLimit(a.personality)&&
                bAlliances<KingdomPersonality163.treatyLimit(b.personality);
            // The 1.6 coherence rule can downgrade an unaffordable / unapproved
            // defensive treaty into an independently eligible peace pact rather
            // than discarding negotiations altogether. It never skips the later
            // real treasury, reserve or diplomatic eligibility checks.
            proposed=StrategicCoherenceMath.chooseEligibleTreaty(proposed,aScore,bScore,
                allianceCapacity,rel,favor,neighbour,trading,threat,borderRisk,profitableTrade);
            if(proposed==null)continue;
            int minimum=StrategicCoherenceMath.treatyScoreRequired(proposed);
            boolean treatyCapacity=StrategicCoherenceMath.treatyCapacitySatisfied(proposed,allianceCapacity);
            KingdomSimulationDebugger.decision(server,"FORMAL_TREATY_CANDIDATE",a,
                "target",b.name,"kind",proposed.name(),"relations",rel,"sharedThreat",threat,
                "borderRisk",borderRisk,"trade",trading,"aScore",aScore,"bScore",bScore,
                "requiredScore",minimum,"aAlliances",aAlliances,"bAlliances",bAlliances,
                "allianceCapacity",treatyCapacity,"aPersonality",a.personality,
                "bPersonality",b.personality);
            if(!treatyCapacity||aScore<minimum||bScore<minimum)continue;
            // The anticipated mutual defensive benefit or trade protection must exceed costs.
            if(a.treasury<foreignReserve(a)+proposed.setup+proposed.upkeep||
                b.treasury<foreignReserve(b)+proposed.setup+proposed.upkeep)continue;
            if(proposed==TreatyKind.DEFENSIVE_ALLIANCE&&mobileStrength(a)+mobileStrength(b)<10)continue;
            a.treasury=KingdomSimulationDebugger.emeraldChange(a,(a.treasury - (proposed.setup)),"NpcKingdomManager.java:5667");b.treasury=KingdomSimulationDebugger.emeraldChange(b,(b.treasury - (proposed.setup)),"NpcKingdomManager.java:5667");
            long expiry=now+(long)proposed.termCycles*36000L;
            ForeignTreaty treaty=new ForeignTreaty(lower(a),lower(b),proposed,expiry);
            s.foreignTreaties.put(key,treaty);
            KingdomDistinctions.record(server,"npc:"+lower(a),"TREATY_SIGNED");
            KingdomDistinctions.record(server,"npc:"+lower(b),"TREATY_SIGNED");
            if(favor){consumeFavor(s,a,b,now);
                record(a,"DIPLOMATIC FAVOR redeemed in treaty negotiations with "+b.name);
                record(b,"DIPLOMATIC FAVOR redeemed in treaty negotiations with "+a.name);}
            // NAP creates an actual truce recognized by the existing war declaration system.
            if(proposed==TreatyKind.NON_AGGRESSION)
                DiplomacyManager.makePeace(server,"npc:"+lower(a),"npc:"+lower(b),expiry-now);
            s.foreignOperationCooldown.put("treaty:"+key,expiry+2L*36000L);
            record(a,"FOREIGN TREATY SIGNED "+proposed+" with "+b.name+": -"+proposed.setup+
                " emeralds; upkeep "+proposed.upkeep+"/cycle; term "+proposed.termCycles+" cycles");
            record(b,"FOREIGN TREATY SIGNED "+proposed+" with "+a.name+": -"+proposed.setup+
                " emeralds; upkeep "+proposed.upkeep+"/cycle; term "+proposed.termCycles+" cycles");
            if(!a.territories.isEmpty()) {
                Territory court=a.territories.get(0);
                String kind=proposed==TreatyKind.DEFENSIVE_ALLIANCE ? "defensive alliance" : "non-aggression pact";
                WorldChronicle.publish(server,"Diplomacy",a.name,b.name,
                    court.dimension,court.x,court.z,
                    a.name+" and "+b.name+" sign a "+kind,
                    "The courts of "+a.name+" and "+b.name+" have signed a "+kind+".",
                    "The agreement lasts "+proposed.termCycles+" strategic cycles unless it ends earlier.",2);
            }
            s.setDirty();
        }
    }
    private static boolean threateningPartner(Kingdom enemy,Kingdom partner){
        for(NpcPatrol p:enemy.patrols)if(p.strength>0)
            for(Territory home:partner.territories)if(p.dimension.equals(home.dimension)&&
                distSq(p.x,p.z,home.x,home.z)<=1024L*1024L)return true;
        return false;
    }
    /**
     * A cornered political kingdom can cultivate a REAL prospective partner,
     * instead of treating its national ambition as a prohibition on recruiting
     * or fighting. This is a paid diplomatic approach, not a guaranteed ally:
     * the other court must already be receptive and have a shared interest.
     */
    private static void politicalAppealsCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom petitioner:s.kingdoms.values())if(petitioner.ai&&
            "DIPLOMATIC_OUTREACH".equals(petitioner.strategicFocus)&&
            !petitioner.territories.isEmpty()&&petitioner.territories.size()<=3&&
            (petitioner.expansionPressure>=70||warActive(server,s,petitioner))&&
            now>=s.foreignOperationCooldown.getOrDefault("aidappeal:"+lower(petitioner),0L)&&
            petitioner.treasury>=Math.max(250,upkeep(petitioner)*3)+80){
            Kingdom candidate=null;double best=0;
            for(Kingdom neighbor:s.kingdoms.values())if(neighbor!=petitioner&&neighbor.ai&&
                !neighbor.territories.isEmpty()&&!feudalAligned(petitioner,neighbor)
                &&reachableKingdoms(petitioner,neighbor,3072)){
                String own="npc:"+lower(petitioner),other="npc:"+lower(neighbor);
                int relation=DiplomacyManager.score(server,own,other);
                if(relation<10||relation>=75||
                    DiplomacyManager.isAtWar(server,own,other)
                    ||hasTreaty(s,petitioner,neighbor,TreatyKind.DEFENSIVE_ALLIANCE,now))continue;
                boolean threat=sharedThreat(server,s,petitioner,neighbor);
                boolean trading=s.tradeRoutes.containsKey(pairKey(petitioner,neighbor));
                // Relations alone are not enough: there must be a common
                // security or trading interest beyond the offered gift.
                if(!threat&&!trading)continue;
                double score=relation/3.0+(threat?25:0)+(trading?10:0)
                    +(neighbor.treasury>Math.max(1000,upkeep(neighbor)*5)?6:0);
                if(score>best){best=score;candidate=neighbor;}
            }
            if(candidate==null)continue;
            // Both treasuries and the reciprocal diplomatic score change for real.
            petitioner.treasury=KingdomSimulationDebugger.emeraldChange(petitioner,(petitioner.treasury - (80)),"NpcKingdomManager.java:5735");candidate.treasury=KingdomSimulationDebugger.emeraldChange(candidate,(Math.min(1_000_000,candidate.treasury+80)),"NpcKingdomManager.java:5735");
            relationShift(server,petitioner,candidate,6);
            s.foreignOperationCooldown.put("aidappeal:"+lower(petitioner),now+12L*36000L);
            record(petitioner,"POLITICAL APPEAL: sent 80 emeralds to "+candidate.name+
                " to deepen a shared trade or security partnership (relations +6); " +
                "seeking actual future allies and assistance, not instant protection");
            record(candidate,"POLITICAL APPROACH: received 80 emeralds from "+petitioner.name+
                " while developing mutual interests; relations +6");
// Private/internal information remains available to administrators and spies.

            KingdomSimulationDebugger.decision(server,"POLITICAL_ALLIANCE_APPEAL",petitioner,
                "prospectivePartner",candidate.name,"cost",80,
                "relationAfter",DiplomacyManager.score(server,"npc:"+lower(petitioner),
                    "npc:"+lower(candidate)),"mutualThreat",sharedThreat(server,s,petitioner,candidate));
            s.setDirty();
        }
    }

    /**
     * Optional material cooperation between actual allied NPC powers. Nothing here
     * overrides national strategy, creates soldiers or growth, fabricates claims,
     * or makes military intervention mandatory. Each aid decision spends one of
     * the donor's real assets, with strong relationship, strategic-interest,
     * affordability and multi-cycle cooldown gates. Older saves need no migration:
     * aid cooldowns reuse the persisted foreignOperationCooldown map.
     */
    private static void alliedSupportCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom donor:s.kingdoms.values())if(donor.ai&&!donor.territories.isEmpty()){
            String donorKey="allyaid:donor:"+lower(donor);
            if(now<s.foreignOperationCooldown.getOrDefault(donorKey,0L))continue;
            // War expenditure, strategic reserves and domestic investment always
            // take precedence over voluntary generosity.
            if(warActive(server,s,donor))continue;
            boolean donorPolitical="DIPLOMATIC_OUTREACH".equals(donor.strategicFocus);
            int safetyReserve=Math.max(foreignReserve(donor)+foreignUpkeep(s,donor)*4,
                Math.max(upkeep(donor)*6,holdingIncome(donor)*2));
            Kingdom chosen=null;String action="";NpcPatrol gifted=null;
            Territory giftedHolding=null;int giftedHome=-1,grant=0,territoryPrice=0;
            double best=0;
            for(Kingdom recipient:s.kingdoms.values())if(recipient!=donor&&recipient.ai
                &&!recipient.territories.isEmpty()){
                String pair="allyaid:pair:"+foreignKey(donor,recipient);
                String receive="allyaid:recipient:"+lower(recipient);
                if(now<s.foreignOperationCooldown.getOrDefault(pair,0L)
                    ||now<s.foreignOperationCooldown.getOrDefault(receive,0L))continue;
                int relations=DiplomacyManager.score(server,"npc:"+lower(donor),"npc:"+lower(recipient));
                boolean alliance=hasTreaty(s,donor,recipient,TreatyKind.DEFENSIVE_ALLIANCE,now);
                boolean requestedFavor=activeFavor(s,recipient,donor,now);
                boolean cooperative=AllianceSupportMath.trusted(relations,alliance)
                    ||(requestedFavor&&relations>=30)
                    ||(relations>=60&&donor.personality.equals("diplomatic"));
                if(!cooperative
                    ||DiplomacyManager.isAtWar(server,"npc:"+lower(donor),"npc:"+lower(recipient))
                    ||!reachableKingdoms(donor,recipient,3072))continue;
                boolean commonThreat=sharedThreat(server,s,donor,recipient);
                if(!alliance&&!commonThreat&&!donorPolitical&&!requestedFavor)continue;
                boolean aidRequested=(recipient.territories.size()<=2 &&
                    (recipient.expansionPressure>=55||warActive(server,s,recipient))) ||
                    (warActive(server,s,recipient)&&activeCompanies(recipient)<desiredCompanies(server,s,recipient,false));
                int generosity=switch(donor.personality){
                    case "diplomatic", "honorable", "benevolent", "loyal" -> 14;
                    case "mercantile", "opportunistic" -> 6;
                    case "treacherous", "isolationist", "suspicious" -> -12;
                    default -> 0;
                };
                boolean recipientWar=warActive(server,s,recipient);
                boolean hardPressed=recipient.territories.size()<=2&&recipient.expansionPressure>=60;
                // Do not run the expensive wartime campaign portfolio just to
                // estimate the amount of a modest allied treasury grant.
                int mobilizationAllowance=Math.min(6,Math.max(2,(recipient.territories.size()+1)/2));
                int recipientNeed=Math.max(1800,Math.max(upkeep(recipient)*8,
                    foreignReserve(recipient)+cost(50,recipient,"recruit")*mobilizationAllowance));
                // 1. Material economic help: a real treasury-to-treasury grant.
                // Only a struggling partner with a genuine war or development
                // need can request it; excess wealth is not redistributed.
                int offered=(recipientWar||hardPressed||requestedFavor)?AllianceSupportMath.grant(
                    donor.treasury,safetyReserve,recipient.treasury,recipientNeed):0;
                if(offered>=150){
                    double value=12+Math.min(18,offered/75.0)+(recipientWar?7:0)
                        +(commonThreat?8:0)+(donorPolitical?8:0)+(alliance?10:0)
                        +(aidRequested?12:0)+(requestedFavor?15:0)+generosity;
                    if(value>best){chosen=recipient;action="TREASURY_GRANT";best=value;
                        grant=offered;gifted=null;giftedHolding=null;}
                }
                // 2. Military aid: transfer one existing, uncommitted and
                // undeployed company near an actual safe recipient holding.
                // No soldiers appear from nowhere and no troops teleport.
                if((recipientWar||aidRequested)&&relations>=40&&(alliance||commonThreat||requestedFavor)){
                    int donorCount=activeCompanies(donor),recipientCount=activeCompanies(recipient);
                    int donorNeed=desiredCompanies(server,s,donor,false);
                    int recipientCap=companyCap(recipient);
                    for(NpcPatrol p:donor.patrols){
                        boolean idle=p.strength>=8&&!p.reliefSortie&&!p.deployed&&
                            p.deployedUnits.isEmpty()&&p.objectiveKey.isBlank()&&
                            p.assistAllyId.isBlank()&&p.retreatUntil<=now&&
                            (p.order.equals("TERRITORY")||p.order.equals("PATROL"));
                        if(!idle)continue;
                        for(int i=0;i<recipient.territories.size();i++){
                            Territory home=recipient.territories.get(i);
                            boolean near=home.claimed&&home.dimension.equals(p.dimension)&&
                                distSq(home.x,home.z,p.x,p.z)<=512L*512L&&
                                home.active<localDeploymentCap(home)&&
                                canRecruitAt(server,s,recipient,home);
                            if(!AllianceSupportMath.canGiftCompany(donorCount,donorNeed,
                                recipientCount,recipientCap,recipient.treasury,
                                Math.max(250,upkeep(recipient)*4),idle,near,true))continue;
                            double value=33+(recipientCount<=2?14:0)+(commonThreat?7:0)
                                +(donorPolitical?5:0)+(aidRequested?12:0)+(requestedFavor?15:0)+generosity;
                            if(value>best){chosen=recipient;action="COMPANY_TRANSFER";
                                best=value;gifted=p;giftedHome=i;giftedHolding=null;grant=0;}
                            break;
                        }
                    }
                }
                // A blocked, solvent kingdom may seek a *paid* frontier holding from
                // a friendly neighbour. This reuses the safe real-claim transfer
                // below; it does not spawn a settlement or bypass military rules.
                // Price and willingness are assessed by the prospective SELLER.
                boolean contained=recipient.blockedExpansionCycles>=3&&
                    recipient.expansionPressure>=60&&recipient.territories.size()<8;
                boolean willingSeller=relations>=45&&donor.territories.size()>=4&&
                    !recipientWar&&!warActive(server,s,donor)&&
                    (alliance||requestedFavor||relations>=65||
                        donor.personality.equals("mercantile")||
                        donor.personality.equals("diplomatic")||
                        donor.personality.equals("benevolent"));
                if(contained&&willingSeller&&
                    now>=s.foreignOperationCooldown.getOrDefault("allyaid:land:"+lower(donor),0L)){
                    Territory capital=donor.territories.get(0);
                    for(int i=1;i<donor.territories.size();i++){
                        Territory offer=donor.territories.get(i);
                        if(!offer.claimed||offer.sizeChunks>6||offer.active>0||
                            offer.npcSiegeProgress>0||!offer.npcSiegeAttacker.isBlank()||
                            incomingStrength(server,s,donor,offer)>0||
                            !offer.dimension.equals(capital.dimension)||
                            distSq(capital.x,capital.z,offer.x,offer.z)<768L*768L)continue;
                        boolean hasHomeCompany=false;
                        for(NpcPatrol patrol:donor.patrols)
                            if(patrol.home==i){hasHomeCompany=true;break;}
                        if(hasHomeCompany)continue;
                        boolean nearBuyer=false;
                        for(Territory home:recipient.territories)
                            if(home.claimed&&home.dimension.equals(offer.dimension)&&
                                distSq(home.x,home.z,offer.x,offer.z)<=1536L*1536L){
                                nearBuyer=true;break;
                            }
                        if(!nearBuyer)continue;
                        // Payment must be meaningful to the seller and leave the
                        // buyer with a functional reserve after relocating.
                        int price=3000+offer.sizeChunks*1250+
                            Math.max(0,offer.garrisonSoldiers)*75;
                        if(recipient.treasury<price+Math.max(500,foreignReserve(recipient)))continue;
                        double value=75+(recipient.territories.size()==1?15:0)+
                            (requestedFavor?10:0)+generosity;
                        if(value>best){chosen=recipient;action="HOLDING_PURCHASE";
                            best=value;giftedHolding=offer;giftedHome=i;
                            territoryPrice=price;gifted=null;grant=0;}
                        break;
                    }
                }
                // 3. Territorial sponsorship: rare, consensual geopolitical
                // buffer-building. Only a secure peripheral, NON-CAPITAL hold
                // with no home companies or active siege can be donated. Both
                // kingdoms must have a defensive alliance and common threat.
                boolean landTrust=AllianceSupportMath.canGiftHolding(donor.territories.size(),
                    recipient.territories.size(),relations,alliance,commonThreat,false,
                    recipientWar,true);
                if(landTrust&&(donorPolitical||donor.territories.size()>=18)&&
                    recipient.expansionPressure>=80&&
                    now>=s.foreignOperationCooldown.getOrDefault("allyaid:land:"+lower(donor),0L)){
                    Territory capital=donor.territories.get(0);
                    for(int i=1;i<donor.territories.size();i++){
                        Territory offer=donor.territories.get(i);
                        boolean homeCompanies=false;
                        for(NpcPatrol p:donor.patrols)if(p.home==i){homeCompanies=true;break;}
                        if(homeCompanies||!offer.claimed||offer.sizeChunks>6||
                            offer.active>0||offer.npcSiegeProgress>0||
                            !offer.npcSiegeAttacker.isBlank()||
                            incomingStrength(server,s,donor,offer)>0||
                            !offer.dimension.equals(capital.dimension)||
                            distSq(capital.x,capital.z,offer.x,offer.z)<768L*768L)continue;
                        boolean nearRecipient=false;
                        for(Territory other:recipient.territories)if(other.claimed&&
                            other.dimension.equals(offer.dimension)&&
                            distSq(other.x,other.z,offer.x,offer.z)<=1536L*1536L){
                            nearRecipient=true;break;
                        }
                        if(!nearRecipient)continue;
                        // The holding itself, its garrison, and its existing
                        // reserves are the donor's actual cost of the gift.
                        double value=48+(donorPolitical?25:0)+
                            (recipient.territories.size()==1?8:0);
                        if(value>best){chosen=recipient;action="HOLDING_CESSION";
                            best=value;giftedHolding=offer;giftedHome=i;gifted=null;grant=0;}
                        break;
                    }
                }
            }
            if(chosen==null)continue;
            record(chosen,"DIPLOMATIC ASSISTANCE: "+donor.name+" considers "+action+" following allied need and cooperation assessment");
            int relation=DiplomacyManager.score(server,"npc:"+lower(donor),"npc:"+lower(chosen));
            boolean completed=false;
            switch(action){
                case "TREASURY_GRANT" -> {
                    if(grant>0&&donor.treasury-grant>=safetyReserve&&
                        chosen.treasury<=1_000_000-grant){
                        donor.treasury=KingdomSimulationDebugger.emeraldChange(donor,(donor.treasury - (grant)),"NpcKingdomManager.java:5942");chosen.treasury=KingdomSimulationDebugger.emeraldChange(chosen,(chosen.treasury + (grant)),"NpcKingdomManager.java:5942");
                        record(donor,"ALLIED AID: sent "+grant+" treasury emeralds to "+chosen.name+
                            " to support its actual defense and development; our treasury -"+grant);
                        record(chosen,"ALLIED AID: received "+grant+" treasury emeralds from "+donor.name+
                            "; financial assistance is not a free recruitment or growth grant");
                        // Treasury donations are private unless publicly announced elsewhere.

                        completed=true;
                    }
                }
                case "COMPANY_TRANSFER" -> {
                    if(gifted!=null&&giftedHome>=0&&giftedHome<chosen.territories.size()
                        &&donor.patrols.contains(gifted)&&!gifted.deployed&&
                        gifted.deployedUnits.isEmpty()&&gifted.objectiveKey.isBlank()){
                        Territory newHome=chosen.territories.get(giftedHome);
                        if(newHome.active<localDeploymentCap(newHome)&&
                            canRecruitAt(server,s,chosen,newHome)&&
                            activeCompanies(chosen)<companyCap(chosen)&&
                            chosen.patrols.size()<companyCap(chosen)&&
                            gifted.home>=0&&gifted.home<donor.territories.size()){
                            donor.territories.get(gifted.home).active=Math.max(0,
                                donor.territories.get(gifted.home).active-1);
                            donor.patrols.remove(gifted);
                            String oldId=gifted.id;
                            gifted.id=chosen.name+" "+ordinal(++chosen.patrolSerial);
                            gifted.home=giftedHome;gifted.order="TERRITORY";
                            gifted.objectiveKey="";clearAssist(gifted);
                            gifted.retreatUntil=0L;
                            gifted.targetX=newHome.x;gifted.targetZ=newHome.z;
                            newHome.active++;chosen.patrols.add(gifted);
                            chosen.demobilizationCooldownUntil=Math.max(chosen.demobilizationCooldownUntil,
                                now+6L*36000L);
                            record(donor,"ALLIED MILITARY AID: ceded existing regiment "+oldId+
                                " ("+gifted.strength+" soldiers) to "+chosen.name+
                                "; our active army loses these soldiers and their future upkeep");
                            record(chosen,"ALLIED MILITARY AID: received actual regiment "+gifted.id+
                                " ("+gifted.strength+" soldiers) from "+donor.name+
                                "; our treasury now pays its future upkeep");
                            WorldChronicle.publish(server,"Aid",donor.name,chosen.name,
                                newHome.dimension,newHome.x,newHome.z,
                                donor.name+" transfers a regiment to "+chosen.name,
                                donor.name+" has sent a regiment of soldiers to serve under "+chosen.name+".",
                                "A real regiment of "+gifted.strength+" soldiers changed allegiance from "+donor.name+
                                    " to "+chosen.name+"; its upkeep follows its new banner.",2);
                            completed=true;
                        }
                    }
                }
                case "HOLDING_CESSION", "HOLDING_PURCHASE" -> {
                    boolean purchased="HOLDING_PURCHASE".equals(action);
                    if((!purchased||(territoryPrice>0&&
                        chosen.treasury>=territoryPrice+Math.max(500,foreignReserve(chosen))))&&giftedHolding!=null&&giftedHome>0&&
                        giftedHome<donor.territories.size()&&
                        donor.territories.get(giftedHome)==giftedHolding&&
                        ClaimEvents.transferNpcHolding(server,giftedHolding.dimension,
                            giftedHolding.x,giftedHolding.y,giftedHolding.z,
                            donor.name,chosen.name,giftedHolding.name)){
                        if(purchased){
                            chosen.treasury=KingdomSimulationDebugger.emeraldChange(chosen,(chosen.treasury - (territoryPrice)),"NpcKingdomManager.java:6000");
                            donor.treasury=KingdomSimulationDebugger.emeraldChange(donor,(Math.min(1_000_000,donor.treasury+territoryPrice)),"NpcKingdomManager.java:6001");
                        }
                        donor.territories.remove(giftedHome);
                        for(NpcPatrol p:donor.patrols)if(p.home>giftedHome)p.home--;
                        chosen.territories.add(giftedHolding);
                        ResourceLocation dim=ResourceLocation.tryParse(giftedHolding.dimension);
                        ServerLevel level=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
                        if(level!=null){
                            clearGarrisonEntities(level,garrisonKey(donor,giftedHolding));
                            NpcHoldTower.refreshBanners(level,giftedHolding,chosen.name);
                        }
                        invalidateGeopoliticalGeometry();
                        s.foreignOperationCooldown.put("allyaid:land:"+lower(donor),
                            now+AllianceSupportMath.LAND_COOLDOWN);
                        record(donor,(purchased?"TERRITORIAL SALE: ":"ALLIED TERRITORIAL CESSION: ")+"transferred actual holding "+
                            giftedHolding.name+" to "+chosen.name+
                            (purchased?" by negotiated purchase; ownership and income lost; received "+territoryPrice+" emeralds":
                                " as a strategically valuable allied buffer; ownership and income lost"));
                        record(chosen,(purchased?"TERRITORIAL PURCHASE: ":"ALLIED TERRITORIAL CESSION: ")+"received actual holding "+
                            giftedHolding.name+" from "+donor.name+
                            "; acquired its income, garrison and reserves with no free units created"+
                            (purchased?"; paid "+territoryPrice+" emeralds":""));
                        WorldChronicle.publish(server,"Diplomacy",donor.name,chosen.name,
                            giftedHolding.dimension,giftedHolding.x,giftedHolding.z,
                            donor.name+(purchased?" sells ":" cedes ")+giftedHolding.name+" to "+chosen.name,
                            purchased?"A frontier holding has been sold by agreement.":
                                "An allied holding has changed hands by agreement.",
                            donor.name+(purchased?" sold ":" ceded ")+"its real holding "+giftedHolding.name+" to "+chosen.name+
                                (purchased?" for "+territoryPrice+" emeralds.":
                                    " to support their shared regional security."),2);
                        completed=true;
                    }
                }
                default -> {}
            }
            KingdomSimulationDebugger.decision(server,"ALLIED_SUPPORT_DECISION",donor,
                "recipient",chosen.name,"action",action,"completed",completed,
                "relationship",relation,"sharedThreat",sharedThreat(server,s,donor,chosen),
                "treasuryAfter",donor.treasury,"recipientTreasuryAfter",chosen.treasury,
                "donorHoldingsAfter",donor.territories.size(),
                "recipientHoldingsAfter",chosen.territories.size());
            if(completed){
                s.foreignOperationCooldown.put(donorKey,now+AllianceSupportMath.DONOR_COOLDOWN);
                s.foreignOperationCooldown.put("allyaid:recipient:"+lower(chosen),
                    now+AllianceSupportMath.RECIPIENT_COOLDOWN);
                s.foreignOperationCooldown.put("allyaid:pair:"+foreignKey(donor,chosen),
                    now+AllianceSupportMath.PAIR_COOLDOWN);
                s.setDirty();
            }
        }
    }

    /** Alliances and high-standing friends can be asked to join a defensive war.
     * A request costs 300 actual emeralds and may be declined due to distance,
     * military risk, prior truce, or the requester's finances. */
    private static void foreignInterventionsCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom requester:s.kingdoms.values())if(requester.ai){
            for(Kingdom helper:s.kingdoms.values())if(helper!=requester&&helper.ai){
                boolean alliance=hasTreaty(s,requester,helper,TreatyKind.DEFENSIVE_ALLIANCE,now);
                int friendship=DiplomacyManager.score(server,"npc:"+lower(requester),"npc:"+lower(helper));
                if(!alliance)continue; // Friendly opinion alone creates no defensive military obligation.
                for(Kingdom attacker:s.kingdoms.values())if(attacker!=requester&&attacker!=helper&&attacker.ai){
                    // Internal feudal peers may not be targeted by a paid foreign
                    // intervention. Check BEFORE the requester spends 300 emeralds.
                    if(feudalAligned(helper,attacker)||feudalAligned(requester,attacker))continue;
                    String req="npc:"+lower(requester),help="npc:"+lower(helper),foe="npc:"+lower(attacker);
                    if(!DiplomacyManager.isAtWar(server,req,foe)||DiplomacyManager.isAtWar(server,help,foe)
                        ||DiplomacyManager.truceRemaining(server,help,foe)>0)continue;
                    if(!threateningPartner(attacker,requester))continue; // defense, not a blank cheque for conquest
                    if(!reachableKingdoms(helper,requester,3072)&&!reachableKingdoms(helper,attacker,3072))continue;
                    if(requester.treasury<foreignReserve(requester)+300||helper.treasury<foreignReserve(helper))continue;
                    if(mobileStrength(helper)<10||mobileStrength(helper)+mobileStrength(requester)<mobileStrength(attacker)*0.75)continue;
                    int enemyAffinity=DiplomacyManager.score(server,help,foe);
                    if(!alliance&&enemyAffinity>0)continue;
                    requester.treasury=KingdomSimulationDebugger.emeraldChange(requester,(requester.treasury - (300)),"NpcKingdomManager.java:6073");
                    if(DiplomacyManager.declareWar(server,help,foe,false)){
                        record(requester,"FOREIGN INTERVENTION: paid 300 emeralds to seek "+helper.name+
                            "'s help against invading "+attacker.name+"; assistance accepted");
                        record(helper,"FOREIGN INTERVENTION: joined "+requester.name+"'s defense against "+attacker.name+
                            (alliance?" under defensive alliance":" as a diplomatic partner"));
                        record(attacker,"FOREIGN INTERVENTION: "+helper.name+" joined "+requester.name+
                            " against our military incursion");
                        if(!requester.territories.isEmpty()) {
                            Territory court=requester.territories.get(0);
                            WorldChronicle.publish(server,"Military",helper.name,requester.name,
                                court.dimension,court.x,court.z,
                                helper.name+" intervenes to defend "+requester.name,
                                helper.name+" has entered the war to aid "+requester.name+".",
                                helper.name+" joined the defense against "+attacker.name+
                                    " after an accepted request costing 300 emeralds.",3);
                        }
                        s.setDirty();
                    }else{requester.treasury=KingdomSimulationDebugger.emeraldChange(requester,(requester.treasury + (300)),"NpcKingdomManager.java:6091");}
                    break;
                }
            }
        }
    }
    /** A paid formal NPC-player defensive alliance carries the same serious
     *  military commitment as an NPC-NPC alliance. NPC armies can intervene in
     *  an existing war initiated against their player ally, subject to real
     *  readiness, reach and truce limits. Opinion alone is never enough. */
    private static void npcDefendPlayerAlliesCycle(MinecraftServer server,State s){
        for(Kingdom helper:s.kingdoms.values())if(helper.ai&&mobileStrength(helper)>=10
            &&helper.treasury>=foreignReserve(helper)&&!helper.territories.isEmpty()){
            String hid="npc:"+lower(helper);
            boolean intervened=false;
            for(String playerRealm:DiplomacyManager.activePlayerKingdomKeys(server)){
                if(!DiplomacyManager.hasFormalAlliance(server,hid,playerRealm))continue;
                for(Kingdom foe:s.kingdoms.values())if(foe!=helper&&foe.ai&&!foe.territories.isEmpty()){
                    String fid="npc:"+lower(foe);
                    if(!DiplomacyManager.isAtWar(server,playerRealm,fid)
                        ||!DiplomacyManager.initiatedWar(server,fid,playerRealm)
                        ||DiplomacyManager.isAtWar(server,hid,fid)
                        ||DiplomacyManager.hasFormalAlliance(server,hid,fid)
                        ||DiplomacyManager.truceRemaining(server,hid,fid)>0
                        ||!reachableKingdoms(helper,foe,3072))continue;
                    if(mobileStrength(helper)*2<mobileStrength(foe))continue;
                    if(DiplomacyManager.declareWar(server,hid,fid,false)){
                        record(helper,"FOREIGN ALLIANCE INTERVENTION: defending player kingdom "+
                            DiplomacyManager.displayName(server,playerRealm)+" against "+foe.name+
                            "; real field army "+mobileStrength(helper));
                        KingdomSimulationDebugger.decision(server,"PLAYER_ALLIANCE_DEFENSE",helper,
                            "ally",playerRealm,"enemy",foe.name,
                            "ownFieldStrength",mobileStrength(helper),"enemyFieldStrength",mobileStrength(foe),
                            "actualTreaty",true,"result","DECLARED_DEFENSIVE_INTERVENTION");
                        s.setDirty();intervened=true;
                    }
                    if(intervened)break;
                }
                if(intervened)break; // no simultaneous forced multiple fronts
            }
        }
    }
    /** Sponsor a rival's enemy with REAL emeralds. Recipients retain agency over
     * war declarations; money and lobbying only improve the opportunity to act.
     * This does not create a scripted war or invent a resource reward. */
    private static void foreignWarSubsidiesCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        for(Kingdom sponsor:s.kingdoms.values())if(sponsor.ai&&!sponsor.territories.isEmpty()){
            String cooldown="proxywar:"+lower(sponsor);
            if(now<s.foreignOperationCooldown.getOrDefault(cooldown,0L))continue;
            if(sponsor.treasury<foreignReserve(sponsor)+800)continue;
            Kingdom recipient=null,foe=null;double best=0;
            for(Kingdom rival:s.kingdoms.values())if(rival!=sponsor&&rival.ai&&!rival.territories.isEmpty()){
                if(feudalAligned(sponsor,rival))continue; // No proxy wars against political siblings.
                String sid="npc:"+lower(sponsor),fid="npc:"+lower(rival);
                int hostility=DiplomacyManager.score(server,sid,fid);
                if(hostility>-65||DiplomacyManager.hasFormalAlliance(server,sid,fid))continue;
                for(Kingdom partner:s.kingdoms.values())if(partner!=sponsor&&partner!=rival&&partner.ai
                    &&!partner.territories.isEmpty()){
                    if(feudalAligned(partner,rival))continue; // Never bribe a peer to attack its bloc.
                    String pid="npc:"+lower(partner);
                    int good=DiplomacyManager.score(server,sid,pid);
                    int bad=DiplomacyManager.score(server,pid,fid);
                    boolean activeWar=DiplomacyManager.isAtWar(server,pid,fid);
                    if(good<30||bad> (activeWar?0:-30)||
                        DiplomacyManager.hasFormalAlliance(server,pid,fid)||
                        DiplomacyManager.truceRemaining(server,pid,fid)>0||
                        partner.treasury>foreignReserve(partner)+4000)continue;
                    if(!activeWar&&mobileStrength(partner)<15)continue;
                    if(!activeWar&&!reachableKingdoms(partner,rival,2000))continue;
                    double score=(-hostility)*0.5+(-bad)*0.35+good*0.25+
                        (activeWar?35:0)+(partner.treasury<700?15:0);
                    if(sponsor.personality.equals("vengeful")||sponsor.personality.equals("treacherous"))
                        score*=1.2;
                    if(score>best){best=score;recipient=partner;foe=rival;}
                }
            }
            if(recipient==null||foe==null)continue;
            // Intentionally limited to one partnership per sponsor per 12 cycles.
            int donation=300;
            sponsor.treasury=KingdomSimulationDebugger.emeraldChange(sponsor,sponsor.treasury-donation,
                "FOREIGN_PROXY_WAR_SUBSIDY_OUT");
            recipient.treasury=KingdomSimulationDebugger.emeraldChange(recipient,recipient.treasury+donation,
                "FOREIGN_PROXY_WAR_SUBSIDY_IN");
            boolean fighting=DiplomacyManager.isAtWar(server,"npc:"+lower(recipient),"npc:"+lower(foe));
            if(!fighting)relationShift(server,recipient,foe,-6);
            s.foreignOperationCooldown.put(cooldown,now+12L*36000L);
            record(sponsor,"FOREIGN WAR SUBSIDY: paid "+donation+" real treasury emeralds to "+recipient.name+
                " to oppose rival "+foe.name+"; "+(fighting?"ongoing war effort":"political pressure, not a war declaration"));
            record(recipient,"FOREIGN WAR SUBSIDY: received "+donation+" emeralds from "+sponsor.name+
                " to oppose "+foe.name+(fighting?" during an active war":"; strategic readiness still governs war"));
            KingdomSimulationDebugger.decision(server,"PROXY_WAR_SPONSORSHIP",sponsor,
                "target",foe.name,"recipient",recipient.name,"cost",donation,"score",best,
                "alreadyAtWar",fighting,"recipientTreasuryAfter",recipient.treasury,
                "recipientOpponentRelations",DiplomacyManager.score(server,"npc:"+lower(recipient),"npc:"+lower(foe)));
            s.setDirty();
        }
    }
    /** Paid one-shot espionage. No extra world tick, spawned spy, or fictitious supply node. */
    private static void foreignOperationsCycle(MinecraftServer server,State s){
        long now=simulationNow(server);
        if(s.disruptedTradeUntil.entrySet().removeIf(e->e.getValue()<=now))s.setDirty();
        if(s.tradeRefusalUntil.entrySet().removeIf(e->e.getValue()<=now))s.setDirty();
        if(s.foreignRecon.entrySet().removeIf(e->e.getValue().until<=now))s.setDirty();
        if(s.foreignOperationCooldown.entrySet().removeIf(e->e.getValue()+36000L*3<=now))s.setDirty();
        for(Kingdom owner:s.kingdoms.values())if(owner.ai&&!owner.territories.isEmpty()){
            int policiesPurchased=0,policiesMaintained=0,optionsReviewed=0;
            String strongestAlternative="No profitable new action";
            double strongestAlternativeScore=Double.NEGATIVE_INFINITY;
            int reserve=foreignReserve(owner);
            for(Kingdom target:s.kingdoms.values())if(target!=owner&&target.ai&&!target.territories.isEmpty()){
                String key=foreignKey(owner,target),aId="npc:"+lower(owner),bId="npc:"+lower(target);
                // No reconnaissance, unilateral trade shutdown or sabotage
                // directed at another member of the same feudal realm.
                if(feudalAligned(owner,target))continue;
                int relations=DiplomacyManager.score(server,aId,bId);
                if(now<s.foreignOperationCooldown.getOrDefault(key,0L))continue;
                boolean war=DiplomacyManager.isAtWar(server,aId,bId);
                // Paid unilateral termination is distinct from war/insolvency closures.
                // It stops automatic re-opening for four cycles. No fake convoy entities.
                TradeRoute mutual=s.tradeRoutes.get(tradeKey(owner,target));
                if(!war&&mutual!=null&&relations>=-10&&relations<=5&&
                    !s.tradeRefusalUntil.containsKey(key)&&owner.treasury>=reserve+25){
                    int ourIncome=tradeProfit(owner,target.name,mutual.lastProfit);
                    int rivalIncome=tradeProfit(target,owner.name,mutual.lastProfit);
                    if((rivalIncome-ourIncome)*4>35&&
                        (owner.personality.equals("treacherous")||owner.strategicFocus.equals("FOREIGN_INTRIGUE"))){
                        owner.treasury=KingdomSimulationDebugger.emeraldChange(owner,(owner.treasury - (25)),"NpcKingdomManager.java:6123");s.tradeRefusalUntil.put(key,now+4L*36000L);
                        s.foreignOperationCooldown.put(key,now+4L*36000L);
                        relationShift(server,owner,target,-3);
                        record(owner,"FOREIGN TRADE TERMINATION with "+target.name+
                            ": paid 25 emeralds; market closed for four cycles, relations -3");
                        record(target,"ECONOMY TRADE TERMINATION: "+owner.name+
                            " ended bilateral trade; route cannot reopen for four cycles");
                        s.setDirty();continue;
                    }
                }
                if(relations>-20)continue;
                // Military intelligence only matters when a reachable hostile border is relevant.
                ForeignRecon old=s.foreignRecon.get(key);
                if(owner.treasury<reserve+100||relations>-25||old!=null&&old.until>now
                    ||!reachableKingdoms(owner,target,1536)||mobileStrength(owner)<10)continue;
                int comparison=Math.abs(mobileStrength(owner)-mobileStrength(target));
                if(comparison>Math.max(10,mobileStrength(owner))&&!war)continue;
                // The report only changes WAR DECLARATION readiness: the
                // campaign executor and combat systems do not read it. Paying
                // 100 emeralds after war begins has zero operational effect.
                // Historical war reports were purchased repeatedly for no gain.
                if(war)continue;
                // At peace, purchase only if intelligence would *change* the
                // actual permitted campaign outcome, not just decorate a ledger.
                // Counterfactual evaluations do not change saved AI state.
                BorderWarReadiness baseline=borderWarReadiness(server,s,owner,target,relations,false);
                BorderWarReadiness informed=borderWarReadiness(server,s,owner,target,relations,true);
                if(!NpcKingdomStability.reconPurchaseChangesWarReadiness(
                        baseline.ready(),informed.ready())){
                    KingdomSimulationDebugger.decision(server,"FOREIGN_RECON_VALUE_REJECTION",owner,
                        "target",target.name,"reason",informed.reason(),
                        "baselineReady",baseline.ready(),"informedReady",informed.ready(),
                        "treasury",owner.treasury,"reserve",reserve,
                        "cost",100,"alternative","retain real treasury for productive investment");
                    continue;
                }
                owner.treasury=KingdomSimulationDebugger.emeraldChange(owner,(owner.treasury - (100)),"NpcKingdomManager.java:6172");
                ForeignRecon report=new ForeignRecon(lower(owner),lower(target),now+6L*36000L,
                    mobileStrength(target),target.territories.size(),target.treasury);
                s.foreignRecon.put(key,report);
                s.foreignOperationCooldown.put(key,now+4L*36000L);
                record(owner,"FOREIGN RECONNAISSANCE of "+target.name+": paid 100 emeralds; observed "+
                    report.soldiers+" field soldiers, "+report.holdings+" holdings, "+report.treasury+
                    " emerald treasury; reduces war-planning uncertainty for six cycles (no combat bonus)");
                s.setDirty();
            }
        }
    }

    /** Evaluate actual net effects, treasury reserves, and personality preferences.
     * Candidate actions must beat their opportunity cost; never force a policy quota. */
    private static void foreignAffairsCycle(MinecraftServer server,State s){
        s.foreignPolicies.entrySet().removeIf(e->!s.kingdoms.containsKey(e.getValue().owner)
            ||!s.kingdoms.containsKey(e.getValue().target));
        for(Kingdom owner:s.kingdoms.values())if(owner.ai&&!owner.territories.isEmpty()){
            int optionsReviewed=0;
            int policiesPurchased=0;
            int policiesMaintained=0;
            double strongestAlternativeScore=Double.NEGATIVE_INFINITY;
            String strongestAlternative="No viable foreign policy opportunity";
            int reserve=foreignReserve(owner)+foreignUpkeep(s,owner)*2;
            if(owner.strategicFocus.equals("ECONOMIC_DEVELOPMENT"))reserve+=Math.max(100,holdingIncome(owner)/2);
            for(Kingdom target:s.kingdoms.values())if(target!=owner&&target.ai&&!target.territories.isEmpty()){
                String key=foreignKey(owner,target),aId="npc:"+owner.name.toLowerCase(Locale.ROOT),
                    bId="npc:"+target.name.toLowerCase(Locale.ROOT);
                int relations=DiplomacyManager.score(server,aId,bId);
                boolean war=DiplomacyManager.isAtWar(server,aId,bId);
                TradeRoute route=s.tradeRoutes.get(tradeKey(owner,target));
                int tradeValue=route==null?0:tradeProfit(owner,target.name,route.lastProfit);
                int targetTrade=route==null?0:tradeProfit(target,owner.name,route.lastProfit);
                ForeignCommitment active=s.foreignPolicies.get(key);
                if(feudalAligned(owner,target)){
                    // A new common liege ends paid hostile foreign policy
                    // immediately, without refunds or artificial goodwill.
                    if(active!=null){
                        s.foreignPolicies.remove(key);
                        record(owner,"FOREIGN POLICY ENDED "+active.action+" vs "+target.name+
                            ": shared feudal realm forbids hostile internal sanctions");
                        s.setDirty();
                    }
                    continue;
                }
                if(active!=null){
                    boolean relevant=switch(active.action){
                        case EMBARGO -> !war&&relations<=10&&active.projectedImpact>=10&&active.cycles<6;
                        case TARIFF -> !war&&relations<=20&&route!=null&&tradeValue>=12;
                        case INFLUENCE -> !war&&relations>=-30&&relations<55;
                        case ISOLATION -> !war&&relations<=-25&&isolationValue(server,s,owner,target)>10;
                    };
                    boolean affordable=owner.treasury-active.action.upkeep>=reserve;
                    KingdomSimulationDebugger.decision(server,"FOREIGN_POLICY_MAINTENANCE",owner,
                        "target",target.name,"policy",active.action.name(),"relevant",relevant,
                        "affordable",affordable,"upkeep",active.action.upkeep,"reserve",reserve,
                        "treasury",owner.treasury,"cyclesActive",active.cycles);
                    if(!relevant||!affordable){
                        s.foreignPolicies.remove(key);
                        s.foreignOperationCooldown.put("policy:"+key,simulationNow(server)+4L*36000L);
                        record(owner,"FOREIGN POLICY ENDED "+active.action+" vs "+target.name+
                            ": "+(!relevant?"no longer beneficial":"upkeep would violate treasury reserve"));
                        s.setDirty();
                    }else{
                        policiesMaintained++;
                        owner.treasury=KingdomSimulationDebugger.emeraldChange(owner,(owner.treasury - (active.action.upkeep)),"NpcKingdomManager.java:6226");active.cycles++;
                        if(active.action==ForeignAction.ISOLATION){
                            applyIsolation(server,s,owner,target);
                        }else if(active.action==ForeignAction.INFLUENCE||active.action==ForeignAction.EMBARGO||active.action==ForeignAction.TARIFF){
                            int old=relations,updated=active.action==ForeignAction.INFLUENCE?
                                Math.min(55,relations+3):Math.max(-100,relations-(active.action==ForeignAction.EMBARGO?2:1));
                            // setScore also updates both relation-trend maps; do not double-count.
                            if(updated!=old)DiplomacyManager.setScore(server,aId,bId,updated);
                        }
                        record(owner,"FOREIGN POLICY "+active.action+" vs "+target.name+
                            ": paid "+active.action.upkeep+" emeralds, cycle "+active.cycles+
                            (active.action==ForeignAction.INFLUENCE?", relations +3 (cap +55)":
                                active.action==ForeignAction.EMBARGO?", relations -2":
                                active.action==ForeignAction.ISOLATION?", applying third-party diplomatic pressure":", relations -1"));
                        s.setDirty();
                    }
                    continue;
                }
                // Avoid re-buying a recently canceled policy at the same unchanged bilateral opportunity.
                if(s.foreignOperationCooldown.getOrDefault("policy:"+key,0L)>simulationNow(server))continue;
                // Mutual trade routes are inexpensive: tariffs transfer some of the actual route profit.
                // Embargoes must cause more strategic damage than they cost; this stops random
                // cash-burning against a barely profitable route.
                int surplus=owner.treasury-reserve;
                if(surplus<ForeignAction.INFLUENCE.setup+ForeignAction.INFLUENCE.upkeep)continue;
                double hostility=Math.max(0,-relations)/100.0;
                double merchant=(pref(owner,"trade_bias")+mod(owner,"trade"))/100.0;
                double intrigue=(owner.personality.equals("treacherous")||owner.secondaryType.equals("shadow_court"))?1.6:1.0;
                double diplomatic=(owner.personality.equals("diplomatic")||owner.personality.equals("mercantile"))?1.8:1.0;
                if(owner.strategicFocus.equals("DIPLOMATIC_OUTREACH"))diplomatic*=1.6;
                if(owner.strategicFocus.equals("FOREIGN_INTRIGUE"))intrigue*=1.6;
                double embargoScore=!war&&relations<=5&&route!=null&&
                    (relations<=-5||owner.opportunityTarget.equalsIgnoreCase(target.name))?
                    (targetTrade*6.0*intrigue)-(tradeValue*6.0)-ForeignAction.EMBARGO.upkeep-30:
                    Double.NEGATIVE_INFINITY;
                double tariffScore=!war&&relations<=5&&route!=null&&
                    (relations<0||owner.personality.equals("treacherous")||owner.personality.equals("opportunistic"))?
                    ((ForeignPolicyMath.tariffTransfer(targetTrade)-ForeignAction.TARIFF.upkeep)*6.0
                    -ForeignAction.TARIFF.setup)*intrigue
                    -tradeValue*(relations>=0?3.0:1.0):Double.NEGATIVE_INFINITY;
                double isolationScore=!war&&relations<=-35?
                    isolationValue(server,s,owner,target)*7.0*hostility*intrigue
                    -ForeignAction.ISOLATION.upkeep-20:Double.NEGATIVE_INFINITY;
                boolean sharedRisk=sharedThreat(server,s,owner,target);
                int projectedGain=0;
                if(route==null&&relations < -10&&reachableKingdoms(owner,target,4096)){
                    int projectedBase=Math.min(30,Math.max(5,Math.min(holdingIncome(owner),holdingIncome(target))/12));
                    projectedGain=TradeRouteEconomics.net(tradeProfit(owner,target.name,projectedBase));
                }
                // Outreach matters if it protects a profitable partner, permits an
                // actual trade route, or may support a genuine defensive coalition.
                double influenceScore=!war&&relations>=-25&&relations<55&&
                    (route!=null||projectedGain>0||sharedRisk)?
                    (projectedGain*1.8+(route!=null?12:0)+(sharedRisk?42:0))*diplomatic
                    *(1.0+Math.max(0,merchant)/3.0)-ForeignAction.INFLUENCE.upkeep-8:
                    Double.NEGATIVE_INFINITY;
                // A meaningful margin covers setup over several cycles and foregone investments.
                optionsReviewed++;
                ForeignAction choice=null;double best=12;
                if(embargoScore>best){choice=ForeignAction.EMBARGO;best=embargoScore;}
                if(tariffScore>best){choice=ForeignAction.TARIFF;best=tariffScore;}
                if(influenceScore>best){choice=ForeignAction.INFLUENCE;best=influenceScore;}
                if(isolationScore>best){choice=ForeignAction.ISOLATION;best=isolationScore;}
                KingdomSimulationDebugger.decision(server,"FOREIGN_POLICY_CANDIDATES",owner,
                    "target",target.name,"relations",relations,"war",war,"treasury",owner.treasury,
                    "protectedReserve",reserve,"tradeValue",tradeValue,"targetTradeValue",targetTrade,
                    "embargoScore",embargoScore,"tariffScore",tariffScore,
                    "influenceScore",influenceScore,"isolationScore",isolationScore,
                    "investmentHurdle",12,"selected",choice==null?"NONE":choice.name(),
                    "selectedScore",best,"affordable",choice!=null&&
                        ForeignPolicyMath.canFund(owner.treasury,reserve,choice.setup,choice.upkeep));
                if(best>strongestAlternativeScore){
                    strongestAlternativeScore=best;
                    strongestAlternative=choice==null?"No policy exceeded the 12-point investment hurdle against "+target.name:
                        choice+" toward "+target.name+" with estimated value "+
                        String.format(Locale.ROOT,"%.1f",best);
                }
                if(choice==null||!ForeignPolicyMath.canFund(owner.treasury,reserve,choice.setup,choice.upkeep)){
                    if(choice!=null&&surplus<choice.setup+choice.upkeep)
                        strongestAlternative=choice+" deferred: "+(choice.setup+choice.upkeep)+
                            " emerald setup + first-cycle cost exceeds available discretionary funds "+surplus;
                    continue;
                }
                policiesPurchased++;
                owner.treasury=KingdomSimulationDebugger.emeraldChange(owner,(owner.treasury - (choice.setup+choice.upkeep)),"NpcKingdomManager.java:6308");
                ForeignCommitment c=new ForeignCommitment(owner.name.toLowerCase(Locale.ROOT),
                    target.name.toLowerCase(Locale.ROOT),choice);c.cycles=1;
                c.projectedImpact=targetTrade;
                s.foreignPolicies.put(key,c);
                if(choice==ForeignAction.EMBARGO||choice==ForeignAction.ISOLATION)
                    KingdomDistinctions.record(server,"npc:"+lower(owner),"FOREIGN_SUBTERFUGE");
                if(choice==ForeignAction.INFLUENCE){int updated=Math.min(55,relations+3);
                    DiplomacyManager.setScore(server,aId,bId,updated);}
                record(owner,"FOREIGN POLICY ENACTED "+choice+" toward "+target.name+
                    ": setup "+choice.setup+", first upkeep "+choice.upkeep+
                    " emeralds; assessed advantage "+String.format(Locale.ROOT,"%.1f",best));
                s.setDirty();
            }
            owner.foreignAssessment="Reviewed "+optionsReviewed+" available bilateral opportunities; " +
                policiesPurchased+" new commitments, "+policiesMaintained+" maintained. " +
                "Best alternative: "+strongestAlternative+". Protected treasury reserve: "+reserve+
                " emeralds; next review in 30 minutes";
            s.setDirty();
        }
    }
    /** Distances between holdings are stable across movement and ordinary military
     * reviews. Cache the pair geometry and each kingdom's closest neighbor, then
     * invalidate on actual territorial changes. No arbitrary world-size radius. */
    private static State geopoliticalGeometryState;
    private static final Map<Kingdom,Map<Kingdom,Long>> geopoliticalPairDistances=new IdentityHashMap<>();
    private static final Map<Kingdom,Long> geopoliticalNearestDistances=new IdentityHashMap<>();
    private static void invalidateGeopoliticalGeometry(){
        geopoliticalGeometryState=null;
        geopoliticalPairDistances.clear();geopoliticalNearestDistances.clear();
    }
    private static void ensureGeopoliticalGeometry(State state){
        if(geopoliticalGeometryState==state)return;
        long started=System.nanoTime();
        geopoliticalPairDistances.clear();geopoliticalNearestDistances.clear();
        List<Kingdom> kingdoms=new ArrayList<>(state.kingdoms.values());
        for(Kingdom owner:kingdoms){
            geopoliticalPairDistances.put(owner,new IdentityHashMap<>());
            geopoliticalNearestDistances.put(owner,Long.MAX_VALUE);
        }
        for(int i=0;i<kingdoms.size();i++)for(int j=i+1;j<kingdoms.size();j++){
            Kingdom a=kingdoms.get(i),b=kingdoms.get(j);
            long distance=Long.MAX_VALUE;
            for(Territory own:a.territories)if(own.claimed)
                for(Territory other:b.territories)if(other.claimed&&own.dimension.equals(other.dimension))
                    distance=Math.min(distance,distSq(own.x,own.z,other.x,other.z));
            geopoliticalPairDistances.get(a).put(b,distance);
            geopoliticalPairDistances.get(b).put(a,distance);
            if(distance!=Long.MAX_VALUE){
                geopoliticalNearestDistances.put(a,Math.min(geopoliticalNearestDistances.get(a),distance));
                geopoliticalNearestDistances.put(b,Math.min(geopoliticalNearestDistances.get(b),distance));
            }
        }
        geopoliticalGeometryState=state;
        KingdomSimulationDebugger.measure("GEOPOLITICAL_GEOMETRY_REBUILD",System.nanoTime()-started);
    }
    private static long geopoliticalPairDistanceSq(State state,Kingdom a,Kingdom b){
        ensureGeopoliticalGeometry(state);
        return geopoliticalPairDistances.getOrDefault(a,Map.of()).getOrDefault(b,Long.MAX_VALUE);
    }
    private static boolean relativeNeighbor(State state,Kingdom a,Kingdom b,long pairDistanceSq){
        if(pairDistanceSq==Long.MAX_VALUE)return false;
        ensureGeopoliticalGeometry(state);
        long aNearest=geopoliticalNearestDistances.getOrDefault(a,Long.MAX_VALUE);
        long bNearest=geopoliticalNearestDistances.getOrDefault(b,Long.MAX_VALUE);
        if(aNearest==Long.MAX_VALUE||bNearest==Long.MAX_VALUE)return false;
        // The neighbor relationship is relative to actual kingdom distribution.
        return pairDistanceSq<=Math.max(aNearest,bNearest)*2.25;
    }
    /** Choose a reachable recovery partner, never the occupier of our homeland.
     * Pure selection: no new diplomacy events, payments or chunk access. */
    private static Kingdom diplomaticRecoveryTarget(MinecraftServer server,State state,
                                                      List<Kingdom> kingdoms,Kingdom seeker){
        if(seeker.territories.isEmpty())return null;
        boolean displaced=false;
        for(Kingdom enemy:kingdoms)if(enemy!=seeker&&ancestralHoldingsIn(seeker,enemy)>0){
            displaced=true;break;
        }
        if(!displaced)return null;
        Kingdom best=null;long bestScore=Long.MIN_VALUE;
        for(Kingdom other:kingdoms){
            if(other==seeker||!other.ai||other.territories.isEmpty()
                ||enemies(server,seeker,other)||ancestralHoldingsIn(seeker,other)>0)continue;
            long distance=geopoliticalPairDistanceSq(state,seeker,other);
            if(!relativeNeighbor(state,seeker,other,distance))continue;
            int relation=DiplomacyManager.score(server,
                "npc:"+seeker.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT));
            if(relation < -10||relation>=65)continue;
            int sharedThreats=0;
            for(Kingdom enemy:kingdoms)if(enemy!=seeker&&enemy!=other
                &&ancestralHoldingsIn(seeker,enemy)>0&&enemies(server,other,enemy))sharedThreats++;
            long score=relation*10L+Math.min(250,mobileStrength(other)/4)
                +Math.min(100,other.treasury/100)+sharedThreats*150L;
            if(score>bestScore){bestScore=score;best=other;}
        }
        return best;
    }

    /** Virtual trade and diplomacy: at most 28 pair evaluations per 30-minute cycle. */
    private static void diplomaticCycle(MinecraftServer server,State state){
        List<Kingdom> kingdoms=new ArrayList<>(state.kingdoms.values());
        // Remove orphaned trade routes if an admin has deleted a kingdom.
        if(state.tradeRoutes.entrySet().removeIf(e->!state.kingdoms.containsKey(e.getValue().first)
            ||!state.kingdoms.containsKey(e.getValue().second)))state.setDirty();
        long now=simulationNow(server);
        Set<String> tributePayers=new HashSet<>();
        for(int i=0;i<kingdoms.size();i++)for(int j=i+1;j<kingdoms.size();j++){
            Kingdom a=kingdoms.get(i),b=kingdoms.get(j);
            if(!a.ai||!b.ai||a.territories.isEmpty()||b.territories.isEmpty())continue;
            String ak="npc:"+a.name.toLowerCase(Locale.ROOT),bk="npc:"+b.name.toLowerCase(Locale.ROOT);
            String routeKey=tradeKey(a,b);
            int old=DiplomacyManager.score(server,ak,bk);
            boolean bloc=feudalAligned(a,b);
            boolean war=DiplomacyManager.isAtWar(server,ak,bk);
            if(bloc&&war){
                // Enforce the liege's domestic peace even if this war predates
                // submission or subject succession. Preserve old opinions and
                // historical claims rather than forging permanent friendship.
                DiplomacyManager.makePeace(server,ak,bk,
                    2L*VassalagePolicy.TRIBUTE_CYCLE_TICKS);
                KingdomSimulationDebugger.decision(server,"FEUDAL_INTERNAL_PEACE",a,
                    "peer",b.name,"previousWar",true,"emeraldsTransferred",0);
                record(a,"FEUDAL PEACE: hostilities with "+b.name+
                    " ended under shared overlord; grievances retained");
                record(b,"FEUDAL PEACE: hostilities with "+a.name+
                    " ended under shared overlord; grievances retained");
                state.setDirty();
                war=false;
            }
            boolean treaty=DiplomacyManager.hasPeaceTreaty(server,ak,bk);
            boolean nearbyHoldings=false,nearbyMilitary=false,tradeReach=false;
            final long MILITARY=512L*512L;
            long pairDistanceSq=geopoliticalPairDistanceSq(state,a,b);
            for(Territory at:a.territories){
                for(NpcPatrol bp:b.patrols)if(bp.strength>0&&at.dimension.equals(bp.dimension)
                    &&distSq(at.x,at.z,bp.x,bp.z)<=MILITARY){nearbyMilitary=true;break;}
            }
            for(Territory bt:b.territories)for(NpcPatrol ap:a.patrols)
                if(ap.strength>0&&bt.dimension.equals(ap.dimension)
                    &&distSq(bt.x,bt.z,ap.x,ap.z)<=MILITARY){nearbyMilitary=true;break;}
            nearbyHoldings=relativeNeighbor(state,a,b,pairDistanceSq);
            long maxReach=8192L+Math.max(infrastructureBest(a,"movementPercent"),
                infrastructureBest(b,"movementPercent"))*16L;
            tradeReach=pairDistanceSq<=maxReach*maxReach;
            int aLostToB=ancestralHoldingsIn(a,b),bLostToA=ancestralHoldingsIn(b,a);
            boolean aOpportunity=b.name.equalsIgnoreCase(a.opportunityTarget);
            boolean bOpportunity=a.name.equalsIgnoreCase(b.opportunityTarget);
            boolean sharedEnemy=false,aFightingElsewhere=false,bFightingElsewhere=false;
            for(Kingdom third:kingdoms)if(third!=a&&third!=b){
                boolean aHostile=enemies(server,a,third),bHostile=enemies(server,b,third);
                sharedEnemy|=aHostile&&bHostile;
                aFightingElsewhere|=aHostile;bFightingElsewhere|=bHostile;
            }
            // War fatigue governs peace independently of whether kingdoms like one another.
            // Require a genuine stalemate or a losing side: victorious armies may push on.
            if(war){
                boolean noConquest=warDeadlocked(server,state,a,b);
                String aKey=b.name.toLowerCase(Locale.ROOT),bKey=a.name.toLowerCase(Locale.ROOT);
                int deadlock=noConquest?Math.min(100,a.peaceProgress.getOrDefault(aKey,0)+1):0;
                if(a.peaceProgress.getOrDefault(aKey,-1)!=deadlock||
                    b.peaceProgress.getOrDefault(bKey,-1)!=deadlock)state.setDirty();
                a.peaceProgress.put(aKey,deadlock);b.peaceProgress.put(bKey,deadlock);
                int netA=holdingIncome(a)+activeTradeIncome(state,a)-netEconomicUpkeep(a)-
                    foreignUpkeep(state,a)-edictUpkeep(a);
                int netB=holdingIncome(b)+activeTradeIncome(state,b)-netEconomicUpkeep(b)-
                    foreignUpkeep(state,b)-edictUpkeep(b);
                boolean economicStrain=netA<0||netB<0||a.treasury<200||b.treasury<200;
                int peaceCycles=deadlockPeaceCycles(a,b,economicStrain);
                boolean strategicPeace=noConquest&&deadlock>=peaceCycles;
                WarSustainability aHealth=warSustainability(server,state,a);
                WarSustainability bHealth=warSustainability(server,state,b);
                int aForce=mobileStrength(a),bForce=mobileStrength(b);
                int fatigue=Math.max(a.warWeariness,b.warWeariness);
                boolean stalemate=aForce*3>=bForce*2&&bForce*3>=aForce*2;
                boolean desperate=a.warWeariness>=Math.min(99,Math.max(60,90+pref(a,"peace")))&&b.warWeariness>=Math.min(99,Math.max(60,90+pref(b,"peace")));
                boolean bothTired=a.warWeariness>=55+pref(a,"peace")&&b.warWeariness>=40+pref(b,"peace")
                    ||b.warWeariness>=55+pref(b,"peace")&&a.warWeariness>=40+pref(a,"peace");
                boolean losingSide=(a.warWeariness>=65+pref(a,"peace")&&aForce*3<bForce*2)
                    ||(b.warWeariness>=65+pref(b,"peace")&&bForce*3<aForce*2);
                // A losing, financially exhausted kingdom can push for an
                // earlier truce only when neither side has recently conquered
                // territory and the opponent also has a reason to stop.
                // Financial pressure DOES NOT add passive war weariness.
                boolean exhaustedLosing=(aHealth.critical()&&aForce*3<bForce*2
                    ||bHealth.critical()&&bForce*3<aForce*2);
                boolean viableSettlement=noConquest&&deadlock>=2&&
                    (Math.min(a.warWeariness,b.warWeariness)>=25||
                     aHealth.strained()&&bHealth.strained());
                boolean economicSettlement=exhaustedLosing&&viableSettlement;
                KingdomSimulationDebugger.decision(server,"WAR_SUSTAINABILITY_PEACE",a,
                    "opponent",b.name,"aNet",aHealth.net(),"bNet",bHealth.net(),
                    "aRunway",aHealth.runwayCycles(),"bRunway",bHealth.runwayCycles(),
                    "aStrength",aForce,"bStrength",bForce,"noConquest",noConquest,
                    "deadlockCycles",deadlock,"economicSettlementEligible",economicSettlement);
                if((stalemate&&bothTired)||desperate||(losingSide&&fatigue>=75&&Math.min(a.warWeariness,b.warWeariness)>=35)||strategicPeace||economicSettlement){
                    DiplomacyManager.makePeace(server,ak,bk,72000L);
                    // Peace fatigue previously expired after two economic cycles,
                    // enabling the same pair to restart a ruinous war instantly.
                    // Bilateral recovery persists independently of base truce.
                    long recovery=(strategicPeace&&!economicStrain?4L:8L)*36000L;
                    a.peaceUntil.put(b.name.toLowerCase(Locale.ROOT),now+recovery);
                    b.peaceUntil.put(a.name.toLowerCase(Locale.ROOT),now+recovery);
                    if(strategicPeace){
                        WarOpeningMemory aAttempt=a.warOpeningMemory.get(aKey);
                        WarOpeningMemory bAttempt=b.warOpeningMemory.get(bKey);
                        if(aAttempt!=null)a.warOpeningMemory.put(aKey,aAttempt.markFailed());
                        if(bAttempt!=null)b.warOpeningMemory.put(bKey,bAttempt.markFailed());
                    }
                    // Signing peace does not instantly erase battle losses.
                    // Remaining weariness recovers gradually during peaceful
                    // economic cycles, preserving meaningful postwar recovery.
                    a.lastWearinessChange=0;b.lastWearinessChange=0;
                    a.lastWearinessEvent="Peace agreement with "+b.name+"; recovery begins";
                    b.lastWearinessEvent="Peace agreement with "+a.name+"; recovery begins";
                    String peaceReason=economicSettlement?"WAR SUSTAINABILITY PEACE: exhausted weaker side, mutually tolerable truce":
                        strategicPeace?"STRATEGIC PEACE: no conquerable objective for "+
                        deadlock+" diplomatic cycles"+(economicStrain?"; economic strain":""):
                        "WAR FATIGUE PEACE: sustained military losses";
                    record(a,"POLITICS "+peaceReason+" with "+b.name+
                        "; grievances and founding claims retained (relations "+old+")"+
                        "; bilateral rebuilding window "+(recovery/36000L)+" cycles");
                    record(b,"POLITICS "+peaceReason+" with "+a.name+
                        "; grievances and founding claims retained (relations "+old+")"+
                        "; bilateral rebuilding window "+(recovery/36000L)+" cycles");
                    a.peaceProgress.remove(aKey);b.peaceProgress.remove(bKey);
                    state.setDirty();
                    war=false;treaty=true;
                }
            }
            if(!war){
                if(a.peaceProgress.remove(b.name.toLowerCase(Locale.ROOT))!=null||
                    b.peaceProgress.remove(a.name.toLowerCase(Locale.ROOT))!=null)state.setDirty();
            }
            int delta=0;
            StringBuilder why=new StringBuilder("no passive goodwill");
            if(!war&&!bloc&&!DiplomacyManager.hasFormalAlliance(server,ak,bk)){
                // Formal allies do not accrue passive border/ancestral/opportunity hate.
                // Proximity magnifies actual territorial or military competition;
                // it does not cause inevitable hostility simply from elapsed time.
                boolean contestedBorder=(nearbyHoldings&&(nearbyMilitary||aOpportunity||bOpportunity||
                    aLostToB+bLostToA>0))||contestedInfluence(a,b);
                if(contestedBorder){delta-=2;why.append(", contested border friction -2");}
                if(aLostToB+bLostToA>0){
                    int grievancePoints=Math.min(6,(aLostToB+bLostToA)*2);
                    delta-=grievancePoints;
                    why.append(", ").append(aLostToB+bLostToA)
                        .append(" occupied founding holdings -").append(grievancePoints);
                }
                if(nearbyMilitary){delta-=3;why.append(", nearby mobile forces -3");}
                if(sharedEnemy){delta+=2;why.append(", shared enemy +2");}
                if((aFightingElsewhere||bFightingElsewhere)&&delta<0&&!aOpportunity&&!bOpportunity&&aLostToB+bLostToA==0){
                    delta=0;why.append(", avoid second front");
                }
                if(aOpportunity||bOpportunity){
                    int pressure=aOpportunity&&bOpportunity?8:6;
                    delta-=pressure;why.append(", exploitable military opportunity -").append(pressure);
                    if(aOpportunity)record(a,"POLITICS OPPORTUNITY: "+b.name+" offers an exposed holding; weighing conquest against trade");
                    if(bOpportunity)record(b,"POLITICS OPPORTUNITY: "+a.name+" offers an exposed holding; weighing conquest against trade");
                }
            }
            // Real trade requires two solvent, accessible, non-belligerent partners.
            // Existing routes are not magically immune to renewed hostilities.
            TradeRoute route=state.tradeRoutes.get(routeKey);
            boolean sabotaged=!bloc&&state.disruptedTradeUntil.getOrDefault(routeKey,0L)>now;
            boolean refused=!bloc&&(state.tradeRefusalUntil.getOrDefault(foreignKey(a,b),0L)>now||
                state.tradeRefusalUntil.getOrDefault(foreignKey(b,a),0L)>now);
            // Cash ≥150 is an ENTRY condition, not a reason to tear down an
            // already paid, profitable route when a kingdom makes an investment.
            boolean willing=tradeReach&&!war&&!refused&&!embargoed(state,a,b)&&(bloc||old>=-40)
                &&(route!=null||(a.treasury>=150&&b.treasury>=150))
                &&holdingIncome(a)>0&&holdingIncome(b)>0;
            if(route!=null&&!willing){
                state.tradeRoutes.remove(routeKey);
                record(a,"ECONOMY TRADE INTERRUPTED with "+b.name+
                    (war?" by war":sabotaged?" by paid covert trade sabotage":refused?
                        " by paid trade termination":" by deteriorating relations, access or strategic rivalry"));
                record(b,"ECONOMY TRADE INTERRUPTED with "+a.name);
                if(!a.territories.isEmpty()){
                    Territory market=a.territories.get(0);
                    WorldChronicle.publish(server,"Trade",a.name,b.name,market.dimension,
                        market.x,market.z,"Trade ends between "+a.name+" and "+b.name,
                        "A trade route between "+a.name+" and "+b.name+" has closed.",
                        "The trade route between "+a.name+" and "+b.name+
                            " ended due to "+(war?"warfare":"deteriorating relations or strategic access")+".",2);
                }
                route=null;state.setDirty();
            }
            if(route==null&&willing&&!sabotaged){
                int projectedBase=Math.min(30,Math.max(5,Math.min(holdingIncome(a),holdingIncome(b))/12));
                int projectedA=tradeProfit(a,b.name,projectedBase);
                int projectedB=tradeProfit(b,a.name,projectedBase);
                // Forecast the same tariff transfers that settlement applies.
                ForeignCommitment setupTariffA=foreign(state,a,b),setupTariffB=foreign(state,b,a);
                if(setupTariffA!=null&&setupTariffA.action==ForeignAction.TARIFF){
                    int duty=ForeignPolicyMath.tariffTransfer(projectedB);
                    projectedB-=duty;projectedA+=duty;
                }
                if(setupTariffB!=null&&setupTariffB.action==ForeignAction.TARIFF){
                    int duty=ForeignPolicyMath.tariffTransfer(projectedA);
                    projectedA-=duty;projectedB+=duty;
                }
                int reserveA=Math.max(350,upkeep(a)*2+350),reserveB=Math.max(350,upkeep(b)*2+350);
                // The setup still costs 100 each. A small lawful route is
                // viable if its *net* revenue pays for setup within 60 cycles.
                int maintenanceA=TradeRouteEconomics.maintenance(projectedA);
                int maintenanceB=TradeRouteEconomics.maintenance(projectedB);
                if(TradeRouteEconomics.justifiesSetup(projectedA,100,60)
                    &&TradeRouteEconomics.justifiesSetup(projectedB,100,60)
                    &&a.treasury>=reserveA+100&&b.treasury>=reserveB+100){
                a.treasury=KingdomSimulationDebugger.emeraldChange(a,(a.treasury - (100)),"NpcKingdomManager.java:6578");b.treasury=KingdomSimulationDebugger.emeraldChange(b,(b.treasury - (100)),"NpcKingdomManager.java:6578");
                route=new TradeRoute(a.name.toLowerCase(Locale.ROOT),b.name.toLowerCase(Locale.ROOT));
                state.tradeRoutes.put(routeKey,route);
                record(a,"ECONOMY TRADE SETUP: -100 emeralds with "+b.name+"; " +maintenanceA+" emerald upkeep per cycle");
                record(b,"ECONOMY TRADE SETUP: -100 emeralds with "+a.name+"; " +maintenanceB+" emerald upkeep per cycle");
                record(a,"POLITICS TRADE AGREEMENT: opened virtual route with "+b.name+"; mutual economic interest");
                record(b,"POLITICS TRADE AGREEMENT: opened virtual route with "+a.name+"; mutual economic interest");
                if(!a.territories.isEmpty()){
                    Territory market=a.territories.get(0);
                    WorldChronicle.publish(server,"Trade",a.name,b.name,market.dimension,
                        market.x,market.z,"New trade between "+a.name+" and "+b.name,
                        a.name+" and "+b.name+" have opened a trade route.",
                        a.name+" and "+b.name+" established a mutually profitable trade route.",2);
                }
                state.setDirty();
                }
            }
            if(route!=null&&willing){
                route.cycles++;
                if(sabotaged){
                    record(a,"ECONOMY TRADE DISRUPTED: "+b.name+" route suspended temporarily, treaty and invested setup preserved");
                    record(b,"ECONOMY TRADE DISRUPTED: "+a.name+" route suspended temporarily, treaty and invested setup preserved");
                    state.setDirty();continue;
                }
                // Revenue is deliberately modest relative to holding income; no free soldiers.
                int profit=Math.min(30,Math.max(5,Math.min(holdingIncome(a),holdingIncome(b))/12));
                int profitA=tradeProfit(a,b.name,profit),profitB=tradeProfit(b,a.name,profit);
                ForeignCommitment tariffA=foreign(state,a,b),tariffB=foreign(state,b,a);
                if(tariffA!=null&&tariffA.action==ForeignAction.TARIFF){int duty=ForeignPolicyMath.tariffTransfer(profitB);
                    profitB-=duty;profitA+=duty;}
                if(tariffB!=null&&tariffB.action==ForeignAction.TARIFF){int duty=ForeignPolicyMath.tariffTransfer(profitA);
                    profitA-=duty;profitB+=duty;}
                route.lastProfit=profit;
                // Existing routes predating paid diplomacy pay upkeep but no retroactive setup.
                int upkeepA=TradeRouteEconomics.maintenance(profitA);
                int upkeepB=TradeRouteEconomics.maintenance(profitB);
                if(a.treasury<upkeepA||b.treasury<upkeepB||profitA<=upkeepA||profitB<=upkeepB){
                    state.tradeRoutes.remove(routeKey);
                    record(a,"ECONOMY TRADE CLOSED with "+b.name+": upkeep exceeds route viability");
                    record(b,"ECONOMY TRADE CLOSED with "+a.name+": upkeep exceeds route viability");
                    state.setDirty();
                }else{
                profitA-=upkeepA;profitB-=upkeepB;
                a.treasury=KingdomSimulationDebugger.emeraldChange(a,(Math.min(1000000,a.treasury+profitA)),"NpcKingdomManager.java:6614");
                b.treasury=KingdomSimulationDebugger.emeraldChange(b,(Math.min(1000000,b.treasury+profitB)),"NpcKingdomManager.java:6615");
                if(route.cycles%3==0&&old+delta<60){
                    delta++;why.append(", sustained trade +1");
                }
                record(a,"ECONOMY TRADE: net +"+profitA+" emeralds with "+b.name+
                    "; route cycle "+route.cycles);
                record(b,"ECONOMY TRADE: net +"+profitB+" emeralds with "+a.name+
                    "; route cycle "+route.cycles);
                state.setDirty();
                }
            }
            // Tribute must purchase sustained goodwill. Predictable border and
            // ancestral grievances must not nullify a paid diplomatic gesture.
            // An embattled realm may instead cultivate a viable, stronger partner.
            Kingdom payer=null,receiver=null;
            if(!war&&!bloc&&old<0&&nearbyHoldings&&!aOpportunity&&!bOpportunity
                &&aLostToB+bLostToA==0&&delta>=-3){
                Kingdom candidate=mobileStrength(a)<mobileStrength(b)?a:b;
                Kingdom opponent=candidate==a?b:a;
                if(mobileStrength(candidate)*4<mobileStrength(opponent)*3
                    &&candidate.treasury>=Math.max(1400,upkeep(candidate)*3+700)){
                    payer=candidate;receiver=opponent;
                }
            }
            // Select a better ally target when a kingdom has lost its ancestral
            // holdings. Only the strongest candidate receives paid outreach this
            // cycle; ordinary reconciliation remains possible when viable.
            if(!war&&!bloc&&old>=-10&&old<65&&aLostToB+bLostToA==0&&delta>=0){
                Kingdom candidate=null,partner=null;
                if(diplomaticRecoveryTarget(server,state,kingdoms,a)==b){candidate=a;partner=b;}
                else if(diplomaticRecoveryTarget(server,state,kingdoms,b)==a){candidate=b;partner=a;}
                if(candidate!=null&&!tributePayers.contains(candidate.name.toLowerCase(Locale.ROOT))){
                    payer=candidate;receiver=partner;
                }
            }
            int goodwill=(mod(a,"goodwill")+mod(b,"goodwill"))/2;
            int adjustedDelta=delta>0?percent(delta,goodwill):delta;
            int updated=Math.max(-100,Math.min(100,old+adjustedDelta));
            // Do not buy repeated futile gestures. Tribute may raise relations
            // beyond +26; its return depends on the RECEIVER's real cash need.
            // A sufficiently meaningful payment earns a short-lived favor, which
            // opens a treaty negotiation but does not force agreement.
            if(payer!=null&&!tributePayers.contains(lower(payer))&&updated>=old-2){
                int reserve=Math.max(500,upkeep(payer)*3+foreignReserve(payer));
                int available=Math.max(0,payer.treasury-reserve);
                int need=tributeNeed(receiver);
                boolean alreadyFavored=activeFavor(state,payer,receiver,now);
                long cooldown=state.foreignOperationCooldown.getOrDefault(
                    "tribute:repeat:"+lower(payer)+":"+lower(receiver),0L);
                boolean usefulPartner=old>=-10&&ancestralHoldingsIn(payer,receiver)==0;
                if(now>=cooldown&&!alreadyFavored&&available>=200){
                    // Large gifts are chosen only for viable recovery partners,
                    // with a smaller gesture available to ordinary diplomacy.
                    int desired=usefulPartner&&payer.treasury>=reserve+1600?
                        Math.max(1000,Math.min(4000,need)):800;
                    int cost=Math.min(desired,available);
                    cost=(cost/100)*100;
                    int shortage=Math.max(0,need-receiver.treasury);
                    // Cash-strapped courts value aid more than wealthy courts.
                    int points=cost/200;
                    if(shortage>0)points=points*(shortage>=need/2?3:2)/2;
                    else if(receiver.treasury>=need*4)points=Math.max(1,points/4);
                    else if(receiver.treasury>=need*2)points=Math.max(1,points/2);
                    points=Math.min(24,Math.max(1,points));
                    points=Math.min(points,100-updated);
                    // No payout if predictable friction cancels almost all gain.
                    if(cost>=200&&points>0&&updated+points-old>=3){
                        payer.treasury=KingdomSimulationDebugger.emeraldChange(payer,(payer.treasury - (cost)),"NpcKingdomManager.java:6682");
                        receiver.treasury=KingdomSimulationDebugger.emeraldChange(receiver,(Math.min(1_000_000,receiver.treasury+cost)),"NpcKingdomManager.java:6683");
                        tributePayers.add(lower(payer));updated+=points;
                        why.append(", paid need-sensitive tribute +").append(points);
                        boolean favor=usefulPartner&&cost>=1000&&
                            cost>=Math.max(1000,need/2)&&updated>=10;
                        if(favor){
                            state.foreignOperationCooldown.put(favorKey(payer,receiver),
                                now+4L*36000L);
                            record(payer,"DIPLOMATIC FAVOR gained with "+receiver.name+
                                ": treaty negotiation window lasts 4 cycles; recipient may refuse");
                        }
                        // Repeated tributes become less attractive, and cannot
                        // be spammed to force a reluctant partner's hand.
                        state.foreignOperationCooldown.put(
                            "tribute:repeat:"+lower(payer)+":"+lower(receiver),
                            now+(favor?8L:3L)*36000L);
                        record(payer,"POLITICS TRIBUTE: paid "+cost+" emeralds to "+receiver.name+
                            " for +"+points+" relations (recipient need "+need+")"+
                            (favor?"; temporary diplomatic favor granted":""));
                        record(receiver,"ECONOMY TRIBUTE: received "+cost+" emeralds from "+payer.name);
// Private/internal information remains available to administrators and spies.

                        state.setDirty();
                    }
                }
            }
            if(updated!=old){
                DiplomacyManager.setScore(server,ak,bk,updated);
                String event="POLITICS RELATIONS "+a.name+" / "+b.name+": "+old+" -> "+updated+" ("+why+")";
                record(a,event);record(b,event);state.setDirty();
// Private/internal information remains available to administrators and spies.

            }
            // A relation drop is NOT an implicit war declaration. If hostility
            // crosses -26 while at peace, retain a zero-length peace treaty so
            // only the readiness system can explicitly open hostilities.
            // (Applied before setScore above, see relation update block.)
            if(!war&&!bloc&&DiplomacyManager.truceRemaining(server,ak,bk)==0){
                BorderWarReadiness ar=borderWarReadiness(server,state,a,b,updated);
                BorderWarReadiness br=borderWarReadiness(server,state,b,a,updated);
                Kingdom aggressor=chooseBorderWarAggressor(a,b,ar,br);
                if(aggressor!=null&&KingdomSimulationDebugger.active()){
                    Kingdom defender=aggressor==a?b:a;
                    BorderWarReadiness readiness=aggressor==a?ar:br;
                    double bestValue=Double.NEGATIVE_INFINITY;
                    String bestTarget="NONE";
                    int feasible=0;
                    for(int targetIndex=1;targetIndex<defender.territories.size();targetIndex++){
                        Territory target=defender.territories.get(targetIndex);
                        if(!target.claimed)continue;
                        CampaignChoice campaign=assessCampaignTarget(server,state,aggressor,defender,target);
                        if(campaign==null)continue;
                        double value=operationalValue(aggressor,campaign);
                        if(value>bestValue){bestValue=value;bestTarget=campaignKey(campaign);}
                        if(value>=8&&campaign.score>=8)feasible++;
                    }
                    KingdomSimulationDebugger.decision(server,"WAR_DECLARATION_OPERATIONAL_CROSSCHECK",aggressor,
                        "defender",defender.name,"declaredReason",readiness.casusBelli(),
                        "bestOperationalTarget",bestTarget,"bestOperationalValue",bestValue,
                        "operationalTargetsPassingValueThreshold",feasible,
                        "declarationReady",readiness.ready(),
                        "campaignWouldStartImmediately",feasible>0,
                        "interpretation","Political war declaration and offensive launch are independent decisions");
                }
                // Preserve the actual selected aggressor in saved Diplomacy
                // warInitiators. The pair is unordered for hostility, but the
                // initiator is directional: feudal defensive obligations rely
                // on this record and must never inherit an offensive war.
                if(aggressor!=null&&DiplomacyManager.declareWar(server,
                    aggressor==a?ak:bk,aggressor==a?bk:ak,false)){
                    BorderWarReadiness plan=aggressor==a?ar:br;
                    Kingdom defender=aggressor==a?b:a;
                    CampaignChoice selectedOpening=plan.opening();
                    if(selectedOpening!=null)aggressor.warOpeningMemory.put(lower(defender),
                        new WarOpeningMemory(campaignKey(selectedOpening),
                            allocatableStrength(server,state,aggressor,selectedOpening.holding())-
                                campaignRequired(aggressor,selectedOpening),
                            plan.force()-plan.enemyForce(),false));
                    String cause=plan.casusBelli();
                    record(a,"POLITICS WAR DECLARED: "+aggressor.name+" attacked "+
                        (aggressor==a?b.name:a.name)+" over "+cause+
                        "; existing fronts "+plan.fronts()+", troops reserved "+plan.reserve());
                    record(b,"POLITICS WAR DECLARED: "+aggressor.name+" attacked "+
                        (aggressor==a?b.name:a.name)+" over "+cause);
                    state.setDirty();
                }
            }
        }
    }


    /** Never remove physical fortification support or delete occupied garrison capacity.
     * All checks precede the atomic replacement/demolition. */
    private static boolean safeInfrastructureRemoval(Territory t,HoldingInfrastructure.Building old){
        if(old==null)return false;
        if(old.category()==HoldingInfrastructure.Category.FORT
            &&t.sizeChunks>3)return false;
        return garrisonCapacity(t)-HoldingInfrastructure.effect(old,"garrisonCapacity")>=t.garrisonSoldiers;
    }
    /** A rebuild is safe if the replacement preserves current occupied soldier
     * capacity and the existing real-claim physical footprint. */
    private static boolean safeInfrastructureReplacement(Territory t,
            HoldingInfrastructure.Building old,HoldingInfrastructure.Building next){
        if(old==null||next==null)return false;
        int fort=old.category()==HoldingInfrastructure.Category.FORT
            ?(next.category()==HoldingInfrastructure.Category.FORT?next.tier():0)
            :t.infrastructure.level(HoldingInfrastructure.Category.FORT);
        if(t.sizeChunks>3+3*fort)return false;
        return garrisonCapacity(t)-HoldingInfrastructure.effect(old,"garrisonCapacity")
            +HoldingInfrastructure.effect(next,"garrisonCapacity")>=t.garrisonSoldiers;
    }
    /** Emergency infrastructure pruning costs nothing, grants no refund, and
     * saves only genuine recurring maintenance. Run before the zero-cash
     * insolvency exit so obsolete level III sites can stop the deficit.
     * At most one demolition per kingdom and economic cycle. */
    private static boolean trimUnsustainableInfrastructure(MinecraftServer server,State state,
            Kingdom k,boolean atWar,int trueIncome){
        int shortfall=netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k)-trueIncome;
        if(shortfall<=0)return false;
        Territory target=null;HoldingInfrastructure.Building scrap=null;
        HoldingInfrastructure.Building downgrade=null;
        int saving=0,contractTo=0;
        for(Territory t:k.territories)if(t.claimed&&t.npcSiegeAttacker.isEmpty()
                &&canRecruitAt(server,state,k,t)){
            boolean imminent=holdingThreat(server,state,k,t).imminent();
            for(HoldingInfrastructure.Building b:t.infrastructure.buildings()){
                // Keep true imminent defenses, but not a permanent, unaffordable
                // citadel just because a distant war is technically ongoing.
                if(imminent&&(b.category()==HoldingInfrastructure.Category.FORT
                        ||b.category()==HoldingInfrastructure.Category.BARRACKS))continue;
                if(safeInfrastructureRemoval(t,b)){
                    // The projected function returns new net minus old net.
                    int delta=projectedInfrastructureNet(state,k,t,b,null);
                    if(InfrastructureAdaptationMath.shouldEmergencyDemolish(delta,shortfall,b.tier())
                        &&delta>saving){target=t;scrap=b;downgrade=null;saving=delta;contractTo=0;}
                }
                if(b.category()!=HoldingInfrastructure.Category.FORT||imminent)continue;
                int newTier=b.tier()-1;
                HoldingInfrastructure.Building reduced=newTier==0?null:
                    new HoldingInfrastructure.Building(b.category(),newTier,
                        newTier==1?"":b.charter());
                int capacity=garrisonCapacity(t)-HoldingInfrastructure.effect(b,"garrisonCapacity")
                    +(reduced==null?0:HoldingInfrastructure.effect(reduced,"garrisonCapacity"));
                if(capacity<t.garrisonSoldiers)continue;
                int delta=projectedInfrastructureNet(state,k,t,b,reduced);
                if(InfrastructureAdaptationMath.shouldEmergencyDemolish(delta,shortfall,b.tier())
                    &&delta>saving){target=t;scrap=b;downgrade=reduced;saving=delta;
                        contractTo=Math.min(t.sizeChunks,3+3*newTier);}
            }
        }
        if(target==null)return false;
        int beforeSize=target.sizeChunks;
        if(scrap.category()==HoldingInfrastructure.Category.FORT && contractTo>0
                &&contractTo<beforeSize){
            if(!ClaimEvents.shrinkNpcHolding(server,target.dimension,target.x,target.z,
                    k.name,target.name,beforeSize,contractTo)){
                KingdomSimulationDebugger.decision(server,"INFRASTRUCTURE_FORT_SHRINK_REJECTED",k,
                    "holding",target.name,"oldFootprint",beforeSize,"requested",contractTo);
                return false; // Keep the building until its physical claim is safe to shrink.
            }
            target.sizeChunks=contractTo;
        }
        if(downgrade!=null){
            target.infrastructure.restore(scrap.category(),downgrade.tier(),downgrade.charter());
        }else{
            target.infrastructure.apply(target.sizeChunks,scrap.category(),"demolish","");
        }
        target.lastInfrastructureDemolitionTick=simulationNow(server);
        target.lastInfrastructureDemolishedCategory=scrap.category().name();
        record(k,"ECONOMY INFRASTRUCTURE RESTRUCTURE: "+
            (downgrade==null?"removed ":"downgraded ")+scrap.title()+
            " at "+target.name+"; saved at least "+saving+" net emeralds/cycle; no refund"+
            (contractTo<beforeSize&&contractTo>0?"; claim footprint "+beforeSize+" -> "+contractTo:""));
        KingdomSimulationDebugger.decision(server,"INFRASTRUCTURE_EMERGENCY_REDUCTION",k,
            "holding",target.name,"category",scrap.category().name(),"netSavings",saving,
            "shortfall",shortfall,"fortDowngrade",downgrade!=null,
            "oldFootprint",beforeSize,"newFootprint",target.sizeChunks,"noRefund",true);
        state.setDirty();return true;
    }

    /** Deliberately conservative final escape for a financially inert NPC realm.
     * No forced conquest or player claim removal. A passive non-capital outpost can
     * be relinquished only after 24 *safe* cycles of a non-improving budget.
     * This is a real saved-claim transaction, not a free treasury rescue.
     * The abandoned structure remains untouched so player-built blocks are safe.
     */
    private static boolean relinquishInsolventOutpost(MinecraftServer server,State state,Kingdom k){
        long now=simulationNow(server);
        if(k.territories.size()<2||k.financialDistressCycles<24
                ||(k.lastVoluntaryContractionAt>=0&&now-k.lastVoluntaryContractionAt<72L*36000L))
            return false;
        int oldNet=holdingIncome(k)+activeTradeIncome(state,k)-netEconomicUpkeep(k)
            -foreignUpkeep(state,k)-edictUpkeep(k);
        Territory best=null;int bestIndex=-1,bestImprovement=0;
        for(int i=1;i<k.territories.size();i++){
            Territory t=k.territories.get(i);
            if(!t.claimed||t.pending||!t.npcSiegeAttacker.isEmpty()||t.active>0
                    ||t.garrisonSoldiers>0
                    ||holdingThreat(server,state,k,t).imminent())continue;
            boolean occupied=false;
            for(NpcPatrol p:k.patrols)if(p.home==i||p.dimension.equals(t.dimension)
                    &&distSq(p.x,p.z,t.x,t.z)<256L*256L){occupied=true;break;}
            if(occupied)continue;
            for(ServerPlayer player:server.getPlayerList().getPlayers())
                if(player.level().dimension().location().toString().equals(t.dimension)
                    &&distSq(player.blockPosition().getX(),player.blockPosition().getZ(),t.x,t.z)<256L*256L){occupied=true;break;}
            if(occupied)continue;
            // Snapshot-only, bounded counterfactual. Always restore the live
            // territory list before attempting any world/claim mutation.
            int newNet;
            k.territories.remove(i);
            try{newNet=holdingIncome(k)+activeTradeIncome(state,k)-netEconomicUpkeep(k)
                    -foreignUpkeep(state,k)-edictUpkeep(k);}
            finally{k.territories.add(i,t);}
            int improvement=newNet-oldNet;
            if(improvement>bestImprovement){best=t;bestIndex=i;bestImprovement=improvement;}
        }
        if(best==null)return false;
        if(!ClaimEvents.relinquishNpcHoldingForRecovery(server,best.dimension,best.x,best.z,
                k.name,best.name,best.sizeChunks)){
            KingdomSimulationDebugger.decision(server,"RECOVERY_CONTRACTION_BLOCKED",k,
                "holding",best.name,"reason","Claim/player ownership or saved size conflict");
            return false;
        }
        k.territories.remove(bestIndex);
        for(NpcPatrol p:k.patrols)if(p.home>bestIndex)p.home--;
        // Do not erase the physical tower, terrain, inventories, or player-built
        // blocks. No attached NPC troops or garrisons may be stranded here.
        k.lastVoluntaryContractionAt=now;
        k.financialDistressCycles=0;
        record(k,"ECONOMY LAST-RESORT RETREAT: relinquished undefended "+best.name+
            "; recurring sovereign balance improves +"+bestImprovement+
            " emeralds/cycle; original structures left as neutral ruins");
        KingdomSimulationDebugger.decision(server,"RECOVERY_VOLUNTARY_CONTRACTION",k,
            "holding",best.name,"improvement",bestImprovement,"remainingHoldings",k.territories.size(),
            "physicalStructuresPreserved",true,"capitalPreserved",true);
        invalidateGeopoliticalGeometry();state.setDirty();return true;
    }

    /** Evaluate actual recurring sovereign budget effects without mutating a
     * holding: production, administration, guard upkeep and building maintenance.
     * World/claim upgrades still use their existing safety and funding checks. */
    private static int projectedInfrastructureNet(State state,Kingdom k,Territory t,
            HoldingInfrastructure.Building before,HoldingInfrastructure.Building after){
        int oldIncome=holdingIncome(k);
        int oldEffect=before==null?0:HoldingInfrastructure.effect(before,"income");
        int newEffect=after==null?0:HoldingInfrastructure.effect(after,"income");
        int futureIncome=percent(Math.max(0,rawHoldingIncome(k)+newEffect-oldEffect),
            mod(k,"income"))*(edict(k,NpcEdicts.Policy.MARTIAL_LAW)?85:100)/100
            +(k.territories.isEmpty()?0:6);
        int count=0,development=0;
        for(Territory home:k.territories)if(home.claimed){
            count++;development+=Math.max(0,home.sizeChunks-3);
        }
        int newAdminPercent=infrastructureEffect(k,"adminPercent")+
            (after==null?0:HoldingInfrastructure.effect(after,"adminPercent"))-
            (before==null?0:HoldingInfrastructure.effect(before,"adminPercent"));
        int futureAdmin=HoldingInfrastructure.administration(
            NpcKingdomStability.administration(count,development,futureIncome),newAdminPercent);
        int oldGuardDiscount=t.infrastructure.effect("garrisonUpkeepDiscount");
        int futureGuardDiscount=oldGuardDiscount+
            (after==null?0:HoldingInfrastructure.effect(after,"garrisonUpkeepDiscount"))-
            (before==null?0:HoldingInfrastructure.effect(before,"garrisonUpkeepDiscount"));
        int oldEquivalent=InfrastructureBalanceProjection.effectiveGarrison(
            t.garrisonSoldiers,oldGuardDiscount);
        int futureEquivalent=InfrastructureBalanceProjection.effectiveGarrison(
            t.garrisonSoldiers,futureGuardDiscount);
        int oldMaintenance=before==null?0:HoldingInfrastructure.maintenance(before);
        int newMaintenance=after==null?0:HoldingInfrastructure.maintenance(after);
        return InfrastructureBalanceProjection.marginalNet(oldIncome,futureIncome,
            administrativeUpkeep(k),futureAdmin,oldEquivalent,futureEquivalent,
            newMaintenance-oldMaintenance,mod(k,"upkeep"))
            +projectedTradeDelta(state,k,t,before,after,futureIncome);
    }

    /** Reprice only existing, real, un-disrupted trade routes under the proposed
     * infrastructure change. The same trade percent (kingdom's best local bonus),
     * tariff and maintenance formula is used by settlement. No phantom new routes. */
    private static int projectedTradeDelta(State s,Kingdom k,Territory holding,
            HoldingInfrastructure.Building before,HoldingInfrastructure.Building after,
            int futureHoldingIncome){
        int best=0;
        for(Territory t:k.territories)if(t.claimed){
            int bonus=t.infrastructure.effect("tradePercent");
            if(t==holding)bonus+=(after==null?0:HoldingInfrastructure.effect(after,"tradePercent"))
                -(before==null?0:HoldingInfrastructure.effect(before,"tradePercent"));
            best=Math.max(best,bonus);
        }
        int projected=0;
        for(TradeRoute r:s.tradeRoutes.values()){
            if(!r.first.equalsIgnoreCase(k.name)&&!r.second.equalsIgnoreCase(k.name))continue;
            if(s.disruptedTradeUntil.containsKey(r.first+"|"+r.second)
                ||s.disruptedTradeUntil.containsKey(r.second+"|"+r.first))continue;
            Kingdom partner=s.kingdoms.get((r.first.equalsIgnoreCase(k.name)?r.second:r.first).toLowerCase(Locale.ROOT));
            if(partner==null||futureHoldingIncome<=0)continue;
            int previousBase=Math.min(30,Math.max(5,Math.min(holdingIncome(k),holdingIncome(partner))/12));
            int futureBase=Math.min(30,Math.max(5,Math.min(futureHoldingIncome,holdingIncome(partner))/12));
            int grossBase=Math.max(0,r.lastProfit+futureBase-previousBase);
            int ours=percent(grossBase,mod(k,"trade"));
            ours=ours*(100+Math.min(150,best))/100;
            if(compactPartner(k,partner.name))ours=ours*125/100;
            int theirs=tradeProfit(partner,k.name,grossBase);
            ForeignCommitment tariff=foreign(s,k,partner),foreignTariff=foreign(s,partner,k);
            if(tariff!=null&&tariff.action==ForeignAction.TARIFF)ours+=ForeignPolicyMath.tariffTransfer(theirs);
            if(foreignTariff!=null&&foreignTariff.action==ForeignAction.TARIFF)
                ours-=ForeignPolicyMath.tariffTransfer(ours);
            projected+=TradeRouteEconomics.net(ours);
        }
        return projected-activeTradeIncome(s,k);
    }

    /** Infrastructure competes with other investments each economic cycle. Every
     * candidate is a real affordable build/charter/tier transition; personalities
     * change the VALUE of a capability, never secretly supply free resources. */
    private static void reviewInfrastructure(MinecraftServer server,State s,Kingdom k,
                                             int cashReserve,boolean threatened,boolean recovery){
        record Candidate(Territory hold,HoldingInfrastructure.Category category,String action,
                         String charter,double value,String motivation,
                         HoldingInfrastructure.Category remove,int protectedCash){}
        Candidate best=null;
        int considered=0,rejected=0;
        int income=holdingIncome(k)+activeTradeIncome(s,k);
        int net=income-netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k);
        for(Territory t:k.territories)if(KingdomBootstrapPolicy.canDevelopVirtualHolding(
                t.claimed,t.pending,!t.npcSiegeAttacker.isEmpty())){
            for(HoldingInfrastructure.Category category:HoldingInfrastructure.Category.values()){
                var current=t.infrastructure.get(category);
                String action=current==null?"build":current.tier()==1?"specialize":current.tier()==2?"upgrade":"";
                if(action.isEmpty())continue;
                String[] candidates=current!=null&&current.tier()==1?category.branchIds:new String[]{""};
                for(String charter:candidates){
                    considered++;
                    String fail=t.infrastructure.rejection(t.sizeChunks,category,action,charter);
                    var price=t.infrastructure.price(category,action);
                    if(!fail.isEmpty()||k.growthProgress<price.growth()) {rejected++;continue;}
                    HoldingInfrastructure.Building before=current;
                    HoldingInfrastructure.Building after=new HoldingInfrastructure.Building(category,
                        before==null?1:before.tier()+1,before==null?"":before.tier()==1?charter:before.charter());
                    int revenue=HoldingInfrastructure.effect(after,"income")-(before==null?0:HoldingInfrastructure.effect(before,"income"));
                    int growth=HoldingInfrastructure.effect(after,"growthMilli")-(before==null?0:HoldingInfrastructure.effect(before,"growthMilli"));
                    int trade=HoldingInfrastructure.effect(after,"tradePercent")-(before==null?0:HoldingInfrastructure.effect(before,"tradePercent"));
                    int fort=HoldingInfrastructure.effect(after,"fortification")-(before==null?0:HoldingInfrastructure.effect(before,"fortification"));
                    int troops=HoldingInfrastructure.effect(after,"deployment")-(before==null?0:HoldingInfrastructure.effect(before,"deployment"));
                    double econValue=revenue+growth/160.0+(trade*activeTradePartners(s,k)*0.42);
                    int maint=HoldingInfrastructure.maintenance(after)-(before==null?0:HoldingInfrastructure.maintenance(before));
                    int netRevenue=projectedInfrastructureNet(s,k,t,before,after);
                    if((net<-15||recovery)&&!threatened&&netRevenue<=0){rejected++;continue;}
                    int protectedCash=EconomicRecoveryPolicy.investmentReserve(cashReserve,
                        recovery,netRevenue,price.emeralds(),
                        revenue>0&&(category==HoldingInfrastructure.Category.FARMS
                            ||category==HoldingInfrastructure.Category.MARKET
                            ||category==HoldingInfrastructure.Category.WORKSHOP
                            ||category==HoldingInfrastructure.Category.ADMIN));
                    if(!KingdomBudgetPolicy.rebuildAllowed(simulationNow(server),
                        t.lastInfrastructureDemolitionTick,t.lastInfrastructureDemolishedCategory,category.name())
                        ||!KingdomBudgetPolicy.invest(threatened,net,netRevenue,
                            k.treasury,price.emeralds(),protectedCash)){rejected++;continue;}
                    if(k.treasury<protectedCash+price.emeralds()){rejected++;continue;}
                    double value=econValue-maint+(netRevenue-(revenue-maint))
                        +fort*(threatened?17:4)+troops*(threatened?17:8)
                        +KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,category,charter,threatened)
                        -price.emeralds()/Math.max(30.0,Math.min(100.0,25.0+Math.max(0,k.treasury)/150.0));
                    if(income==0&&netRevenue>0)value+=15;
                    // A long-stalled kingdom must recognize a genuine cheap
                    // productive starter as preferable to permanent inactivity.
                    if(recovery&&netRevenue>0&&price.emeralds()==200)
                        value+=Math.min(15,8+2*netRevenue);
                    if(current!=null)value+=4.0; // existing investment continuity
                    if(best==null||value>best.value())best=new Candidate(t,category,action,charter,value,
                        "netIncomeDelta="+netRevenue+", growthMilli="+growth+", trade="+trade+
                        ", fort="+fort+", deployment="+troops+", personality="+k.personality,null,protectedCash);
                }
            }
            // A fully developed hold is not condemned to its first three choices.
            // Assess the complete opportunity cost of removing a saved building;
            // never count the old building's effects as if they survive replacement.
            if(t.infrastructure.remainingSlots(t.sizeChunks)==0){
                for(HoldingInfrastructure.Building obsolete:t.infrastructure.buildings()){
                    for(HoldingInfrastructure.Category next:HoldingInfrastructure.Category.values()){
                        if(t.infrastructure.get(next)!=null)continue;
                        considered++;
                        HoldingInfrastructure.Building built=new HoldingInfrastructure.Building(next,1,"");
                        if(!safeInfrastructureReplacement(t,obsolete,built)){rejected++;continue;}
                        int free=t.infrastructure.slotsUsed()-obsolete.slots()+built.slots();
                        var price=t.infrastructure.price(next,"build");
                        if(free>t.infrastructure.slotsAvailable(t.sizeChunks)
                            ||k.growthProgress<price.growth()){
                            rejected++;continue;
                        }
                        int revenue=HoldingInfrastructure.effect(built,"income")-HoldingInfrastructure.effect(obsolete,"income");
                        int growth=HoldingInfrastructure.effect(built,"growthMilli")-HoldingInfrastructure.effect(obsolete,"growthMilli");
                        int trade=HoldingInfrastructure.effect(built,"tradePercent")-HoldingInfrastructure.effect(obsolete,"tradePercent");
                        int fort=HoldingInfrastructure.effect(built,"fortification")-HoldingInfrastructure.effect(obsolete,"fortification");
                        int troops=HoldingInfrastructure.effect(built,"deployment")-HoldingInfrastructure.effect(obsolete,"deployment");
                        int maintenance=HoldingInfrastructure.maintenance(built)-HoldingInfrastructure.maintenance(obsolete);
                        int deltaNet=projectedInfrastructureNet(s,k,t,obsolete,built);
                        if(recovery&&!threatened&&deltaNet<=0){rejected++;continue;}
                        int protectedCash=EconomicRecoveryPolicy.investmentReserve(cashReserve,
                            recovery,deltaNet,price.emeralds(),revenue>0);
                        if(!KingdomBudgetPolicy.rebuildAllowed(simulationNow(server),
                            t.lastInfrastructureDemolitionTick,t.lastInfrastructureDemolishedCategory,next.name())
                            ||!KingdomBudgetPolicy.replace(threatened,net,deltaNet,
                                k.treasury,price.emeralds(),protectedCash)){rejected++;continue;}
                        if(k.treasury<protectedCash+price.emeralds()){rejected++;continue;}
                        double preference=KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,next,"",threatened)
                            -KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,obsolete.category(),obsolete.charter(),threatened);
                        double value=InfrastructureAdaptationMath.replacementScore(net,deltaNet,growth,trade,
                            activeTradePartners(s,k),fort,troops,preference,threatened,price.emeralds());
                        if(best==null||value>best.value())best=new Candidate(t,next,"replace","",value,
                            "remove="+obsolete.title()+", netIncomeDelta="+deltaNet+
                            ", growthMilli="+growth+", trade="+trade+
                            ", fort="+fort+", deployment="+troops+
                            ", personalityDelta="+preference,obsolete.category(),protectedCash);
                    }
                    // An obsolete charter is another deadlock: a Tier II/III
                    // specialized building cannot use the normal upgrade path to
                    // change purpose. A recharter fully repays the Tier I and II
                    // costs and forfeits any old Tier III investment.
                    if(obsolete.tier()>=2)for(String charter:obsolete.category().branchIds){
                        if(charter.equals(obsolete.charter()))continue;
                        considered++;
                        HoldingInfrastructure.Building built=new HoldingInfrastructure.Building(
                            obsolete.category(),2,charter);
                        int used=t.infrastructure.slotsUsed()-obsolete.slots()+built.slots();
                        int funds=t.infrastructure.price(obsolete.category(),"build").emeralds()
                            +t.infrastructure.price(obsolete.category(),"specialize").emeralds();
                        int growthCost=t.infrastructure.price(obsolete.category(),"build").growth()
                            +t.infrastructure.price(obsolete.category(),"specialize").growth();
                        if(used>t.infrastructure.slotsAvailable(t.sizeChunks)
                            ||!safeInfrastructureReplacement(t,obsolete,built)
                            ||k.growthProgress<growthCost){
                            rejected++;continue;
                        }
                        int revenue=HoldingInfrastructure.effect(built,"income")-HoldingInfrastructure.effect(obsolete,"income");
                        int growth=HoldingInfrastructure.effect(built,"growthMilli")-HoldingInfrastructure.effect(obsolete,"growthMilli");
                        int trade=HoldingInfrastructure.effect(built,"tradePercent")-HoldingInfrastructure.effect(obsolete,"tradePercent");
                        int fort=HoldingInfrastructure.effect(built,"fortification")-HoldingInfrastructure.effect(obsolete,"fortification");
                        int troops=HoldingInfrastructure.effect(built,"deployment")-HoldingInfrastructure.effect(obsolete,"deployment");
                        int deltaNet=projectedInfrastructureNet(s,k,t,obsolete,built);
                        if(recovery&&!threatened&&deltaNet<=0){rejected++;continue;}
                        int protectedCash=EconomicRecoveryPolicy.investmentReserve(cashReserve,
                            recovery,deltaNet,funds,revenue>0);
                        if(!KingdomBudgetPolicy.replace(threatened,net,deltaNet,
                            k.treasury,funds,protectedCash)
                            ||k.treasury<protectedCash+funds){rejected++;continue;}
                        double preference=KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,
                                obsolete.category(),charter,threatened)
                            -KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,
                                obsolete.category(),obsolete.charter(),threatened);
                        double value=InfrastructureAdaptationMath.replacementScore(net,deltaNet,growth,trade,
                            activeTradePartners(s,k),fort,troops,preference,threatened,funds);
                        if(best==null||value>best.value())best=new Candidate(t,obsolete.category(),"recharter",
                            charter,value,"rebuild "+obsolete.title()+" as "+built.title()+
                            ", netIncomeDelta="+deltaNet+", personalityDelta="+preference,obsolete.category(),protectedCash);
                    }
                }
            }
        }
        if(best!=null&&best.value()>-2.0){
            HoldingInfrastructure.Price price=best.action().equals("recharter")
                ?new HoldingInfrastructure.Price(
                    best.hold().infrastructure.price(best.category(),"build").emeralds()
                        +best.hold().infrastructure.price(best.category(),"specialize").emeralds(),
                    best.hold().infrastructure.price(best.category(),"build").growth()
                        +best.hold().infrastructure.price(best.category(),"specialize").growth())
                :best.hold().infrastructure.price(best.category(),
                    best.remove()==null?best.action():"build");
            // Recheck after every other economic purchase and at execution.
            int liveNet=holdingIncome(k)+activeTradeIncome(s,k)-netEconomicUpkeep(k)
                -foreignUpkeep(s,k)-edictUpkeep(k);
            HoldingInfrastructure.Building oldBuilding=best.remove()==null
                ?best.hold().infrastructure.get(best.category())
                :best.hold().infrastructure.get(best.remove());
            // An upgrade must retain its installed charter, not the empty
            // candidate field used for Level III upgrade selections.
            String nextCharter=oldBuilding!=null&&best.remove()==null
                &&oldBuilding.tier()>=2?oldBuilding.charter():best.charter();
            HoldingInfrastructure.Building newBuilding=new HoldingInfrastructure.Building(
                best.category(),best.action().equals("recharter")?2:
                oldBuilding!=null&&best.remove()==null?Math.min(3,oldBuilding.tier()+1):1,nextCharter);
            int liveDelta=projectedInfrastructureNet(s,k,best.hold(),oldBuilding,newBuilding);
            if(KingdomBudgetPolicy.invest(threatened,liveNet,liveDelta,
                    k.treasury,price.emeralds(),best.protectedCash())
                &&k.treasury>=best.protectedCash()+price.emeralds()&&k.growthProgress>=price.growth()
                &&(best.remove()!=null
                    ?best.hold().infrastructure.get(best.remove())!=null
                        &&(best.action().equals("recharter")
                            ?best.hold().infrastructure.get(best.remove()).tier()>=2
                                &&best.category().accepts(best.charter())
                                &&!best.hold().infrastructure.get(best.remove()).charter().equals(best.charter())
                            :best.hold().infrastructure.get(best.category())==null)
                        &&safeInfrastructureReplacement(best.hold(),
                            best.hold().infrastructure.get(best.remove()),
                            new HoldingInfrastructure.Building(best.category(),
                                best.action().equals("recharter")?2:1,best.charter()))
                        &&best.hold().infrastructure.slotsUsed()
                            -best.hold().infrastructure.get(best.remove()).slots()
                            +(best.action().equals("recharter")
                                ?new HoldingInfrastructure.Building(best.category(),2,best.charter()).slots():1)
                            <=best.hold().infrastructure.slotsAvailable(best.hold().sizeChunks)
                    :best.hold().infrastructure.rejection(best.hold().sizeChunks,
                        best.category(),best.action(),best.charter()).isEmpty())){
                if(best.remove()!=null){
                    best.hold().lastInfrastructureDemolitionTick=simulationNow(server);
                    best.hold().lastInfrastructureDemolishedCategory=best.remove().name();
                    best.hold().infrastructure.apply(best.hold().sizeChunks,best.remove(),"demolish","");
                    best.hold().infrastructure.apply(best.hold().sizeChunks,best.category(),"build","");
                    if(best.action().equals("recharter"))
                        best.hold().infrastructure.apply(best.hold().sizeChunks,
                            best.category(),"specialize",best.charter());
                }else best.hold().infrastructure.apply(best.hold().sizeChunks,best.category(),best.action(),best.charter());
                k.treasury=KingdomSimulationDebugger.emeraldChange(k,k.treasury-price.emeralds(),"PHASE16_4_INFRASTRUCTURE");
                k.growthProgress-=price.growth();
                record(k,"ECONOMY INFRASTRUCTURE: "+best.hold().name+" "+best.action()+" "+
                    best.category()+" "+best.charter()+"; -"+price.emeralds()+" emeralds, -"+price.growth()+
                    " growth; score "+String.format(java.util.Locale.ROOT,"%.1f",best.value())+
                    "; "+best.motivation());
                KingdomSimulationDebugger.decision(server,"INFRASTRUCTURE_INVESTMENT",k,
                    "holding",best.hold().name,"category",best.category().name(),"charter",best.charter(),
                    "action",best.action(),"demolished",best.remove()==null?"NONE":best.remove().name(),
                    "score",best.value(),"spent",price.emeralds(),
                    "reason",best.motivation(),"candidates",considered,"rejected",rejected);
                s.setDirty();
            }
        }else KingdomSimulationDebugger.decision(server,"INFRASTRUCTURE_DEFERRED",k,
            "candidates",considered,"rejected",rejected,"bestScore",best==null?0.0:best.value(),
            "reason",best==null?"No affordable eligible project":"Insufficient projected utility");
    }
    /** Only one of a unique Great Work can exist worldwide. NPCs must justify
     * its real recurring cost and strong strategic location before constructing. */
    private static void considerPestilentCrucible(MinecraftServer server,State s,Kingdom k,int cashReserve){
        if(GreatWorks164.get(server,GreatWorks164.CRUCIBLE)!=null)return;
        if(k.treasury<cashReserve+GreatWorks164.COST||k.growthProgress<GreatWorks164.GROWTH)return;
        Territory candidate=null;double best=-1.0;
        for(Territory t:k.territories){
            if(!KingdomBootstrapPolicy.canDevelopVirtualHolding(
                    t.claimed,t.pending,!t.npcSiegeAttacker.isEmpty()))continue;
            if(!GreatWorks164.rejection(server,GreatWorks164.CRUCIBLE,t.dimension,t.x,t.z,
                    t.sizeChunks,t.infrastructure).isEmpty())continue;
            int threat=holdingThreat(server,s,k,t).attackers();
            int nearby=0;for(Kingdom enemy:s.kingdoms.values())if(enemy!=k&&
                DiplomacyManager.isAtWar(server,"npc:"+k.name.toLowerCase(java.util.Locale.ROOT),
                    "npc:"+enemy.name.toLowerCase(java.util.Locale.ROOT)))
                for(NpcPatrol p:enemy.patrols)if(p.dimension.equals(t.dimension)
                    &&distSq(p.x,p.z,t.x,t.z)<=512L*512L)nearby+=p.strength;
            double score=threat*1.5+nearby*0.8+Math.max(0,t.infrastructure.effect("fortification"))*5
                +KingdomInfrastructurePersonality.weight(k.personality,k.primaryType,k.secondaryType,
                    HoldingInfrastructure.Category.FORT,"outworks",true)*0.25;
            if(score>best){best=score;candidate=t;}
        }
        // Do not build one merely because the world slot happens to be available.
        if(candidate==null||best<35||netEconomicUpkeep(k)+GreatWorks164.UPKEEP>holdingIncome(k)+activeTradeIncome(s,k))return;
        GreatWorks164.complete(server,GreatWorks164.CRUCIBLE,candidate.dimension,candidate.x,candidate.z,
            candidate.sizeChunks,candidate.infrastructure,simulationNow(server));
        k.treasury=KingdomSimulationDebugger.emeraldChange(k,k.treasury-GreatWorks164.COST,"GREAT_WORK_CRUCIBLE");
        k.growthProgress-=GreatWorks164.GROWTH;s.setDirty();
        record(k,"GREAT WORK CONSTRUCTED: Pestilent Crucible at "+candidate.name+
            "; paid "+GreatWorks164.COST+" emeralds and "+GreatWorks164.GROWTH+
            " growth; expected hostile exposure score "+Math.round(best));
        KingdomSimulationDebugger.decision(server,"GREAT_WORK_INVESTMENT",k,
            "work",GreatWorks164.CRUCIBLE,"holding",candidate.name,"score",best,
            "reason","Hostile activity threatens a strategically fortified holding; miasma has real roster attrition");
    }
    /** Apply miasma once per economic cycle, never once per physical server tick.
     * This also executes during accelerated simulations without loading chunks. */
    private static void applyNpcMiasma(MinecraftServer server,State s){
        if(GreatWorks164.get(server,GreatWorks164.CRUCIBLE)==null)return;
        for(Kingdom k:s.kingdoms.values())for(NpcPatrol p:new java.util.ArrayList<>(k.patrols)){
            if(p.strength<=0||p.deployed)continue;
            String realm="npc:"+k.name.toLowerCase(java.util.Locale.ROOT);
            boolean hazard=GreatWorks164.activeFor(server,p.dimension,p.x,p.z,realm);
            p.miasmaExposureCycles=hazard?Math.min(32,p.miasmaExposureCycles+1):
                Math.max(0,p.miasmaExposureCycles-2);
            if(!hazard)continue;
            int losses=Math.min(p.strength,GreatWorks164.casualties(p.miasmaExposureCycles));
            int actual=0;
            for(int i=0;i<losses;i++){
                if(!npcCasualty(server,p))break;
                actual++;
                if(p.strength==0){companyDestroyed(server,k,p);break;}
            }
            if(actual>0)record(k,"GREAT WORK MIASMA: "+p.id+" lost "+actual+
                " soldiers after "+p.miasmaExposureCycles+" exposure cycles");
            s.setDirty();
        }
    }

    private static int activeTradePartners(State s,Kingdom k){
        int n=0;for(TradeRoute r:s.tradeRoutes.values())
            if((r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name))
                &&!s.disruptedTradeUntil.containsKey(r.first+"|"+r.second)
                &&!s.disruptedTradeUntil.containsKey(r.second+"|"+r.first))n++;
        return n;
    }

    private static int rawHoldingIncome(Kingdom k){
        int total=0;
        for(Territory t:k.territories){
            if(KingdomBootstrapPolicy.canDevelopVirtualHolding(t.claimed,t.pending,false))
                total+=t.infrastructure.effect("income");
        }
        return total;
    }
    /** Progressive costs of governing a developed realm. Small frontier kingdoms
     * remain viable; high-tier multi-holding states retain only a fraction of
     * gross production for discretionary spending. This is not a treasury tax. */
    private static int administrativeUpkeep(Kingdom k){
        int holdings=0,development=0;
        for(Territory t:k.territories)if(t.claimed){
            holdings++;
            development+=Math.max(0,t.sizeChunks-3);
        }
        return HoldingInfrastructure.administration(
            NpcKingdomStability.administration(holdings,development,holdingIncome(k)),
            infrastructureEffect(k,"adminPercent"));
    }
    /** Growth capacity tied up maintaining existing developed holdings.
     * Applied to newly produced growth, not retroactively to saved stockpiles. */
    private static double developmentGrowthUpkeep(Kingdom k){
        int holdings=0,development=0;
        for(Territory t:k.territories)if(t.claimed){holdings++;development+=Math.max(0,t.sizeChunks-3);}
        if(holdings<=1&&development<=3)return 0.0;
        return Math.pow(Math.max(0,holdings-1),1.35)*0.48
            +Math.pow(Math.max(0,development-3),1.25)*0.19;
    }
    private static int infrastructureUpkeep(Kingdom k){
        int sum=0;for(Territory t:k.territories)if(t.claimed)sum+=t.infrastructure.maintenance();
        // Miasma upkeep is world-unique and charged to whichever kingdom controls its holding.
        // The server context is unavailable here; charged in the economic cycle separately.
        return sum;
    }
    private static int netEconomicUpkeep(Kingdom k){return upkeep(k)+administrativeUpkeep(k)+infrastructureUpkeep(k);}
    private static int holdingIncome(Kingdom k){
        // A single real capital represents unavoidable civilian production and taxes.
        // This is NOT a blanket guarantee to pay for any size army or Fortress.
        return percent(rawHoldingIncome(k),mod(k,"income"))*(edict(k,NpcEdicts.Policy.MARTIAL_LAW)?85:100)/100
            +(k.territories.isEmpty()?0:6);
    }
    // Read-only snapshots for the village Chronicle. Use the SAME economic
    // calculations as the Admin panel, never a separate approximate formula.
    static int chronicleHoldingIncome(Kingdom k) { return holdingIncome(k); }
    static int chronicleUpkeep(Kingdom k) { return netEconomicUpkeep(k); }
    static int chronicleTradeIncome(State s, Kingdom k) {
        return activeTradeIncome(s,k);
    }
    /** Price reflects recurring income, an extra local deployment slot, one global
     * company slot and +2 on holding-defense rolls. Every increment costs more. */
    private static int holdingUpgradePrice(int nextSize){
        return NpcStrategicMath.upgradeBasePrice(nextSize);
    }
    /** Candidate evaluation runs only in the existing 30-minute economy cycle.
     * This is an investment comparison, NOT a mandatory development quota. */
    private record DevelopmentChoice(Territory holding,int next,int price,int growthRequired,
                                     double score,String reason){}
    /** Growth is a shared development resource: founding, recruiting and upgrading
     * compete for the same stored progress. Higher settlement tiers need more growth. */
    static int holdingUpgradeGrowth(int nextSize){
        int tier=Math.max(4,Math.min(12,nextSize));
        return 8+(tier-3)*4+(tier-3)*(tier-3)/2;
    }
    private static DevelopmentChoice bestDevelopment(MinecraftServer server,State state,Kingdom k,
                                                     boolean atWar,boolean underAttack,int reserve){
        int currentIncome=holdingIncome(k),expenses=netEconomicUpkeep(k)+
            foreignUpkeep(state,k)+edictUpkeep(k),cap=companyCap(k);
        int companies=activeCompanies(k);
        int desired=desiredCompanies(server,state,k,atWar);
        int deficit=Math.max(0,expenses-currentIncome);
        DevelopmentChoice best=null;
        for(Territory t:k.territories){
            if(!KingdomBootstrapPolicy.canDevelopVirtualHolding(t.claimed,t.pending,false)
                ||t.sizeChunks>=HoldingInfrastructure.maxFootprint(t.infrastructure))continue;
            int next=t.sizeChunks+1,price=cost(holdingUpgradePrice(next),k,"upgrade");
            int threat=incomingStrength(server,state,k,t);
            int immediate=committedEnemyStrength(server,state,k,t);
            // No investments in holdings already under an active enemy assault.
            if(immediate>friendlyStrengthNear(k,t,192L*192L))continue;
            int buffer=reserve+deficit*(atWar?2:4);
            if(k.treasury<price+buffer)continue;
            // Capital and safe rear holdings retain their investment value longer.
            long front=frontDistance(server,state,k,t.dimension,t.x,t.z);
            double security=threat>t.garrisonSoldiers+12?0.35:
                threat>t.garrisonSoldiers?0.60:1.0;
            int growthRequired=holdingUpgradeGrowth(next);
            double military=(companies>=cap-2?16:companies>=cap-5?8:2)
                +(t.active>=localDeploymentCap(t)-1&&companies<desired?10:0);
            double defensive=threat>0?Math.min(15,threat*0.75):
                front<1024L*1024L?6:2;
            double personality=(pref(k,"reserve")+pref(k,"opportunity")/2.0)/30.0;
            double score=(military+defensive+personality)*security
                -growthWaitCycles(k,growthRequired)*0.5
                -price/(double)Math.max(150,k.treasury)*12.0
                -(underAttack?16:0);
            String reason="Defensive Works unlock the footprint; +1 local deployment, +1 global regiment cap, "
                +"+2 virtual fortification; "+growthRequired+" growth, local threat "+threat+", reserve "+buffer;
            if(best==null||score>best.score())best=new DevelopmentChoice(t,next,price,growthRequired,score,reason);
        }
        return best;
    }
    private static String developmentBlockers(MinecraftServer server,State state,Kingdom k,
                                               boolean atWar,int reserve){
        int maxed=0,unclaimed=0,threatened=0,unaffordable=0;
        int cheapest=Integer.MAX_VALUE;String cheapestName="";
        int deficit=Math.max(0,netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k)-
            holdingIncome(k)-activeTradeIncome(state,k));
        int buffer=reserve+deficit*(atWar?2:4);
        for(Territory t:k.territories){
            if(!t.claimed){unclaimed++;continue;}
            if(t.sizeChunks>=HoldingInfrastructure.maxFootprint(t.infrastructure)){maxed++;continue;}
            int price=cost(holdingUpgradePrice(t.sizeChunks+1),k,"upgrade");
            if(price<cheapest){cheapest=price;cheapestName=t.name;}
            if(committedEnemyStrength(server,state,k,t)>friendlyStrengthNear(k,t,192L*192L))
                threatened++;
            else if(k.treasury<price+buffer)unaffordable++;
        }
        if(cheapest==Integer.MAX_VALUE)return "No eligible holding: "+maxed+" at their Defensive Works limit, "+unclaimed+" not yet claimed";
        return "No eligible affordable safe upgrade: "+threatened+" under threat, "
            +unaffordable+" insufficient treasury, "+maxed+" max tier; cheapest "
            +cheapestName+" costs "+cheapest+" + reserve/runway "+buffer+
            ", treasury "+k.treasury;
    }
    /** A successful claim resize is charged once; failed attempts never spend. */
    private static String upgradeHolding(MinecraftServer server,Kingdom k,DevelopmentChoice choice){
        if(choice==null)return null;
        Territory t=choice.holding();
        if(!t.claimed||t.sizeChunks+1!=choice.next()||choice.next()>HoldingInfrastructure.maxFootprint(t.infrastructure)
            ||k.treasury<choice.price()
            ||k.growthProgress<choice.growthRequired())return null;
        if(!ClaimEvents.resizeNpcHolding(server,t.dimension,t.x,t.z,k.name,t.name,choice.next()))return null;
        int old=t.sizeChunks;
        t.sizeChunks=choice.next();
        if((old<6&&t.sizeChunks>=6)||(old<9&&t.sizeChunks>=9)
            ||(old<12&&t.sizeChunks>=12))t.pending=true;
        k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (choice.price())),"NpcKingdomManager.java:6898");
        k.growthProgress-=choice.growthRequired();
        String result="ECONOMY Expanded "+t.name+" from "+old+"x"+old+" to "+t.sizeChunks+"x"+t.sizeChunks+
            " for "+choice.price()+" emeralds and "+choice.growthRequired()+" growth; "+choice.reason();
        record(k,result);state(server).setDirty();return result;
    }
    private static int upkeep(Kingdom k){return Math.max(0,grossUpkeep(k)-supplyCovered(k));}
    private static int edictUpkeep(Kingdom k){
        if(k.edicts.isEmpty())return 0;
        NpcEdicts.Policy p=k.edicts.keySet().iterator().next();
        int base=percent(rawHoldingIncome(k),mod(k,"income"));
        return p==NpcEdicts.Policy.SUPPLY_CONTRACTS?
            (int)Math.ceil(militaryUpkeep(k)*0.80):p.fee(base);
    }
    private static long frontDistance(MinecraftServer server,State state,Kingdom k,String dim,int x,int z){
        long best=Long.MAX_VALUE;
        for(Kingdom other:state.kingdoms.values())if(other!=k&&enemies(server,k,other))
            for(Territory t:other.territories)if(dim.equals(t.dimension))best=Math.min(best,distSq(x,z,t.x,t.z));
        return best;
    }
    /** For peacetime savings, the rear is measured from any foreign border;
     * wartime savings measure distance from actual enemies. */
    private static long rearDistance(MinecraftServer server,State s,Kingdom k,
                                     String dimension,int x,int z,boolean war){
        long nearest=Long.MAX_VALUE;
        for(Kingdom other:s.kingdoms.values())if(other!=k&&(!war||enemies(server,k,other)))
            for(Territory t:other.territories)if(t.claimed&&dimension.equals(t.dimension))
                nearest=Math.min(nearest,distSq(x,z,t.x,t.z));
        return nearest;
    }
    /** Exact strategic garrison goals, evaluated once per economic cycle. None
     * of the targets mints soldiers, changes garrison level, or changes a claim. */
    private static int strategicGarrisonTarget(MinecraftServer server,State s,Kingdom k,
                                               Territory t,int index,boolean atWar,
                                               boolean strained,int capacity){
        HoldingThreat threat=holdingThreat(server,s,k,t);
        long enemy=frontDistance(server,s,k,t.dimension,t.x,t.z);
        long foreign=rearDistance(server,s,k,t.dimension,t.x,t.z,false);
        int warning=t.infrastructure.effect("defenseRadius");
        boolean frontier=enemy<=(1536L+warning)*(1536L+warning);
        boolean border=frontier||foreign<=1024L*1024L;
        boolean occupation=t.recentlyCapturedAt>=0&&simulationNow(server)>=t.recentlyCapturedAt
            &&simulationNow(server)-t.recentlyCapturedAt<3L*36000L;
        int mobile=Math.max(0,threat.defenders()-t.garrisonSoldiers);
        int desired=NpcKingdomStability.garrisonTarget(capacity,index==0,frontier,border,
            occupation,threat.attackers(),mobile,strained,atWar);
        // A newly funded construction detachment is a real investment. Keep
        // its surviving guards while the new holding establishes itself, then
        // reassess as ordinary border/interior defense. Do not preserve it in
        // a genuine solvency emergency.
        boolean founded=t.recentlyFoundedAt>=0&&simulationNow(server)>=t.recentlyFoundedAt
            &&simulationNow(server)-t.recentlyFoundedAt<2L*36000L;
        if(founded&&!strained)desired=Math.max(desired,
            Math.min(capacity,Math.min(10,t.garrisonSoldiers)));
        int strategicValue=Math.max(0,t.infrastructure.effect("income"))/12
            +Math.max(0,t.infrastructure.effect("tradePercent"))/20
            +Math.max(0,t.infrastructure.effect("deployment"));
        int baseTarget=Math.min(capacity,desired+Math.min(10,strategicValue));
        int protectedTarget=NpcKingdomStability.protectRecentOccupationGarrison(
            baseTarget,capacity,t.garrisonSoldiers,occupation,atWar,strained);
        if(protectedTarget>baseTarget)
            KingdomSimulationDebugger.decision(server,"RECENT_OCCUPATION_GARRISON_PROTECTED",k,
                "hold",t.name,"baseTarget",baseTarget,"protectedTarget",protectedTarget,
                "stationedRealSoldiers",t.garrisonSoldiers,"financialStress",strained,
                "atWar",atWar,"recentlyCaptured",occupation,
                "reason","preserve actual victorious roster during active wartime occupation");
        // Generic wartime hysteresis must not turn three cycles of paid
        // occupation security into a permanent rear garrison. After that
        // existing window, allow the normal multi-review reductions only if no
        // enemy is actually attacking or approaching the holding.
        boolean hasBeenCaptured=t.recentlyCapturedAt>=0
            &&simulationNow(server)>=t.recentlyCapturedAt;
        boolean keepHysteresis=NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            atWar,hasBeenCaptured,occupation,strained,threat.attackers(),threat.imminent());
        return StrategicCoherenceMath.stableGarrisonTarget(
            protectedTarget,t,simulationNow(server),keepHysteresis,strained,
            threat.attackers(),capacity);
    }
    /** Do not erase or teleport physical guards in front of nearby players.
     * The existing twelve-chunk hostile blockade also protects both ends of
     * a roster transfer. */
    private static boolean safeGarrisonAdministration(MinecraftServer server,State s,
                                                       Kingdom k,Territory t){
        if(!t.claimed||!t.npcSiegeAttacker.isBlank()||!canRecruitAt(server,s,k,t))return false;
        ResourceLocation id=ResourceLocation.tryParse(t.dimension);
        ServerLevel level=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        return level==null||!playerNearHolding(level,t);
    }
    /** Transfer nearby real soldiers without any purchase, refund, UUID change
     * or instant cross-realm teleport. Longer logistical moves require physical
     * regiments and the existing station/consolidation system. */
    private static int redistributeGarrisons(MinecraftServer server,State s,Kingdom k){
        int moved=0;
        for(Territory need:k.territories){
            if(need.garrisonPolicyTarget<=need.garrisonSoldiers||
                !safeGarrisonAdministration(server,s,k,need))continue;
            for(Territory donor:k.territories){
                if(donor==need||!donor.dimension.equals(need.dimension)
                    ||distSq(donor.x,donor.z,need.x,need.z)>384L*384L
                    ||donor.garrisonSoldiers<=Math.max(0,donor.garrisonPolicyTarget)
                    ||!safeGarrisonAdministration(server,s,k,donor))continue;
                donor.reconcileGarrisonRoster();need.reconcileGarrisonRoster();
                int available=Math.min(donor.garrisonSoldiers-Math.max(0,donor.garrisonPolicyTarget),
                    Math.min(need.garrisonPolicyTarget-need.garrisonSoldiers,12-moved));
                if(available<=0)continue;
                for(int i=0;i<available;i++)need.garrisonRoster.add(
                    donor.garrisonRoster.remove(donor.garrisonRoster.size()-1));
                donor.garrisonSoldiers=donor.garrisonRoster.size();
                need.garrisonSoldiers=need.garrisonRoster.size();
                moved+=available;
                record(k,"MILITARY GARRISON TRANSFER: "+available+" saved soldiers "+
                    donor.name+" -> "+need.name+"; retained individual identities and equipment");
                s.setDirty();
                if(moved>=12||need.garrisonSoldiers>=need.garrisonPolicyTarget)break;
            }
            if(moved>=12)break;
        }
        return moved;
    }
    /** The expensive 300-cycle failure arose from adding soldiers to every
     * capacity slot, then dismissing them only after cash reached zero.
     * Instead, a sustainable policy explicitly lowers rear targets first and
     * lets the economic cycle spend only on deficits against those targets. */
    private static int rebalanceGarrisons(MinecraftServer server,State s,Kingdom k,
                                          boolean atWar,boolean strained){
        for(int i=0;i<k.territories.size();i++){
            Territory t=k.territories.get(i);
            t.garrisonPolicyTarget=t.claimed?strategicGarrisonTarget(server,s,k,t,i,
                atWar,strained,Math.max(0,garrisonCapacity(t))):0;
        }
        int moved=redistributeGarrisons(server,s,k);
        List<Territory> surplus=new ArrayList<>(k.territories);
        surplus.sort((a,b)->Long.compare(
            rearDistance(server,s,k,b.dimension,b.x,b.z,atWar),
            rearDistance(server,s,k,a.dimension,a.x,a.z,atWar)));
        int cut=0,limit=strained?36:12;
        for(Territory t:surplus){
            if(cut>=limit||t.garrisonSoldiers<=t.garrisonPolicyTarget||
                !safeGarrisonAdministration(server,s,k,t)||
                holdingThreat(server,s,k,t).attackers()>0)continue;
            t.reconcileGarrisonRoster();
            int loss=Math.min(limit-cut,t.garrisonSoldiers-Math.max(0,t.garrisonPolicyTarget));
            for(int n=0;n<loss;n++)t.garrisonRoster.remove(t.garrisonRoster.size()-1);
            t.garrisonSoldiers=t.garrisonRoster.size();cut+=loss;
            t.lastGarrisonDownsizeTick=simulationNow(server);
            record(k,"ECONOMY GARRISON DOWNSIZING: "+t.name+" dismissed "+loss+
                " excess soldiers; target "+t.garrisonPolicyTarget+" / capacity "+garrisonCapacity(t)+
                "; "+(strained?"projected financial stress":"strategic rear allocation"));
            s.setDirty();
        }
        int actual=0,targets=0;
        for(Territory t:k.territories){actual+=t.garrisonSoldiers;targets+=Math.max(0,t.garrisonPolicyTarget);}
        KingdomSimulationDebugger.decision(server,"GARRISON_PORTFOLIO",k,
            "atWar",atWar,"financialStress",strained,"actualSoldiers",actual,
            "targetSoldiers",targets,"rosterTransfers",moved,"demobilized",cut,
            "projectedNet",holdingIncome(k)+activeTradeIncome(s,k)-
                netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k),
            "treasury",k.treasury);
        s.setDirty();return cut;
    }
    private static void demobilize(MinecraftServer server,Kingdom k,int income){
        State st=state(server);
        if(k.treasury>0||upkeep(k)<=income)return;
        // Interior garrisons first: farthest from any hostile holding.
        List<Territory> guards=new ArrayList<>(k.territories);
        guards.sort((a,b)->Long.compare(frontDistance(server,st,k,b.dimension,b.x,b.z),frontDistance(server,st,k,a.dimension,a.x,a.z)));
        for(Territory t:guards){
            ResourceLocation id=ResourceLocation.tryParse(t.dimension);
            ServerLevel loaded=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            // A financial decision must not silently delete loaded physical guards.
            if(loaded!=null&&playerNearHolding(loaded,t))continue;
            t.reconcileGarrisonRoster();
            while(t.garrisonSoldiers>0&&upkeep(k)>income){
                t.garrisonSoldiers--;
                if(!t.garrisonRoster.isEmpty())t.garrisonRoster.remove(t.garrisonRoster.size()-1);
            }
            if(upkeep(k)<=income)break;
        }
        // Idle interior companies before active frontline companies.
        List<NpcPatrol> companies=new ArrayList<>(k.patrols);
        companies.sort((a,b)->{
            int aDuty=(a.deployed||"OFFENSIVE".equals(a.order)||"RELIEF".equals(a.order))?1:0;
            int bDuty=(b.deployed||"OFFENSIVE".equals(b.order)||"RELIEF".equals(b.order))?1:0;
            if(aDuty!=bDuty)return Integer.compare(aDuty,bDuty);
            return Long.compare(frontDistance(server,st,k,b.dimension,b.x,b.z),frontDistance(server,st,k,a.dimension,a.x,a.z));
        });
        for(NpcPatrol p:companies){
            if(upkeep(k)<=income)break;
            // Never mutate a physically deployed roster: wait until it virtualizes.
            if(p.deployed)continue;
            k.patrols.remove(p);
            if(p.home>=0&&p.home<k.territories.size())k.territories.get(p.home).active=Math.max(0,k.territories.get(p.home).active-1);
            record(k,"ECONOMY Bankruptcy: disbanded "+p.id+" ("+p.strength+" troops)");
        }
        k.demobilizationCooldownUntil=Math.max(k.demobilizationCooldownUntil,
            simulationNow(server)+72000L);
        record(k,"ECONOMY Bankruptcy demobilization; projected income "+income+
            ", upkeep "+upkeep(k)+"; recruitment cooldown engaged");
        st.setDirty();
    }
    /** Peaceful economies and lopsided wars can shed costly rear companies.
     * Never disband relief detachments, active operations, physical troops,
     * besieged defenders or a force needed for a committed offensive.
     * Only one company per economic cycle, with a two-cycle rehire lockout. */
    private static String optimizeFieldArmy(MinecraftServer server,State s,Kingdom k,
                                            boolean war,boolean threatened){
        long now=simulationNow(server);
        if(now<k.demobilizationCooldownUntil||threatened)return "";
        // A change from wartime to peace must not instantly undo mobilization.
        // Three cycles of observed peacetime precede voluntary downsizing;
        // financial insolvency remains handled by the separate bankruptcy path.
        if(!war&&!GrandStrategyPlanning.peacetimeStandDownAllowed(now,k.lastWarObservedTick))return "";
        int target=desiredCompanies(server,s,k,war);
        boolean recovery=!war&&k.economicStagnationCycles>=EconomicRecoveryPolicy.STALLED_CYCLES
            &&holdingIncome(k)+activeTradeIncome(s,k)<=netEconomicUpkeep(k)+foreignUpkeep(s,k)+edictUpkeep(k)
            &&k.treasury<520&&activeCompanies(k)>0;
        if(recovery)target=Math.min(target,Math.max(0,activeCompanies(k)-1));
        int own=mobileStrength(k),enemy=hostileMobileStrength(server,s,k);
        int income=holdingIncome(k)+activeTradeIncome(s,k),cost=netEconomicUpkeep(k)+foreignUpkeep(s,k)+edictUpkeep(k);
        boolean needSavings=cost>income*doctrine(k).upkeepComfortFraction
            ||k.treasury<Math.max(250,income*2);
        boolean safeWar=war&&own>enemy*1.5&&k.warWeariness<35;
        WarSustainability health=war?warSustainability(server,s,k):null;
        boolean financialEmergency=war&&health!=null&&health.strained()&&health.net()<0;
        if(war&&!safeWar&&!financialEmergency)return "";
        // Never disband fighting, deployed or committed companies. In peaceful
        // economic recovery, an uncommitted MUSTER company already at a safe
        // home holding can stand down instead of waiting for bankruptcy.
        if(war&&!k.campaignObjectives.isEmpty()&&!financialEmergency)return "";
        if(activeCompanies(k)<=target||(!needSavings&&war))return "";
        if(!war&&!recovery&&!k.opportunityTarget.isBlank()&&activeCompanies(k)<=target+2
            &&k.treasury>=400){
            record(k,"ECONOMY CAMPAIGN OPTION: retain surplus mobile regiments rather than refund them; "+
                k.opportunityTarget+" presents a potential offensive opportunity");
            return "";
        }
        NpcPatrol choice=null;long farthest=-1;
        for(NpcPatrol p:k.patrols){
            if(p.strength<=0||p.deployed||p.reliefSortie||engaged(server,s,p)
                ||!p.objectiveKey.isBlank()
                ||"OFFENSIVE".equals(p.order)

                ||"RELIEF".equals(p.order)||"ASSIST".equals(p.order)
                ||"RETURN".equals(p.order))continue;
            Territory home=p.home>=0&&p.home<k.territories.size()?k.territories.get(p.home):null;
            if(home==null||!home.claimed)continue;
            if("MUSTER".equals(p.order)||"WITHDRAW".equals(p.order)){
                boolean allowed=GrandStrategyPlanning.recoveryStandDownAllowed(
                    p.order,recovery,war,home.dimension.equals(p.dimension),
                    distSq(home.x,home.z,p.x,p.z)<=192L*192L,
                    p.savedOrder.isBlank()&&p.assistAllyId.isBlank()&&!p.battlefieldRetreating,
                    now>=p.retreatUntil&&p.disorganizedStacks==0&&
                        distSq(p.x,p.z,p.targetX,p.targetZ)<=24L*24L,
                    distSq(home.x,home.z,p.targetX,p.targetZ)<=24L*24L);
                if(!allowed)continue;
            }
            if(holdingThreat(server,s,k,home).attackers()>0)continue;
            if(hostileStrengthNear(server,s,k,p.dimension,p.x,p.z,800L*800L)>0)continue;
            long distance=rearDistance(server,s,k,p.dimension,p.x,p.z,war);
            if(choice==null||distance>farthest){choice=p;farthest=distance;}
        }
        if(choice==null)return "";
        int soldiers=Math.max(0,choice.strength);
        int refund=Math.min(45,(50+soldiers*SOLDIER_COST)*
            doctrine(k).disbandRefundPercent/100);
        String id=choice.id;
        Territory home=k.territories.get(choice.home);
        k.patrols.remove(choice);
        home.active=Math.max(0,home.active-1);
        k.treasury=KingdomSimulationDebugger.emeraldChange(k,(Math.min(1000000,k.treasury+refund)),"NpcKingdomManager.java:7125");
        k.demobilizationCooldownUntil=now+72000L;
        String reason=war?"enemy mobile forces are weaker and no campaign needs the reserve":
            recovery?"prolonged peaceful break-even economy needs productive investment capital":
                "rear regiment exceeds the lean peacetime requirement";
        record(k,"ECONOMY DEMOBILIZATION: "+id+" ("+soldiers+" soldiers), refunded "+
            refund+" emeralds; "+reason+"; upkeep now "+upkeep(k)+"/"+income);
        record(k,"MILITARY RESERVE REDUCTION: "+id+" stood down at "+home.name+
            "; local threats checked, active operations protected");
        s.setDirty();return "; demobilized "+id+" (+"+refund+" emeralds)";
    }
    private record SiegeDemand(Territory target,int fortification,int existing,int wanted){}
    /** Check only known hostile holdings at an existing 30-minute economic cycle.
     * Artillery is useful only if a real fortification is on the campaign agenda. */
    private static SiegeDemand siegeDemand(MinecraftServer server,State state,Kingdom k){
        if(k.grandPosture.equals("STRATEGIC RECOVERY")
            ||k.grandPosture.equals("MILITARY BUILDUP")
            ||k.grandPosture.equals("DESPERATE DEFENSE")
            ||k.treasury<200||upkeep(k)>holdingIncome(k)*1.25)return null;
        Territory target=null;
        for(Kingdom enemy:state.kingdoms.values())if(enemies(server,k,enemy))
            for(Territory t:enemy.territories)if(t.claimed&&fortificationBonus(t)>0
                &&(enemy.name+":"+holdingKey(t)).equals(k.campaignTarget)){
                target=t;break;
            }
        if(target==null)return null;
        int fort=fortificationBonus(target),available=0;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&target.dimension.equals(p.dimension))
            available+=operationalArtillery(p);
        // Enough to matter, but do not demand an artillery-only army.
        int wanted=Math.min(fort,Math.max(2,2+fort/3));
        return new SiegeDemand(target,fort,available,wanted);
    }
    /** Recruit toward the kingdom's actual strategic target in ONE economic cycle.
     * The holding-tier deployment capacity and treasury, growth,
     * upkeep, demobilization and local-security constraints are the limits;
     * there is no additional kingdom-wide per-cycle company quota. */
    private static String mobilizeToStrategy(MinecraftServer server,State s,Kingdom k,
                                             boolean atWar,int reserve){
        // Edicts are persistent optional investments, not global recruitment locks.
        // Recruitment is decided by company demand, secure hold slots, treasury,
        // growth and upkeep runway. A kingdom can build and recruit in one cycle.
        int cap=companyCap(k),count=0,spent=0;
        int income=holdingIncome(k)+activeTradeIncome(s,k);
        int target=desiredCompanies(server,s,k,atWar);
        SiegeDemand siege=atWar?siegeDemand(server,s,k):null;
        int artilleryNeed=siege==null?0:Math.max(0,siege.wanted()-siege.existing());
        // A needed siege company can justify one additional company beyond the
        // peacetime/war target, but never bypasses the true kingdom company cap.
        if(artilleryNeed>0&&target<cap)target=Math.min(cap,target+1);
        long now=simulationNow(server);
        Map<String,Integer> byHolding=new LinkedHashMap<>();
        String blocker="";
        if(now<k.demobilizationCooldownUntil){
            blocker="demobilization cooldown "+Math.max(1,(k.demobilizationCooldownUntil-now+1199)/1200)+" min";
        }else while(activeCompanies(k)<target&&k.patrols.size()<cap){
            int home=-1;double best=Double.NEGATIVE_INFINITY;
            int blockaded=0;
            for(int i=0;i<k.territories.size();i++){
                Territory t=k.territories.get(i);
                if(!t.claimed||t.active>=localDeploymentCap(t))continue;
                if(!canRecruitAt(server,s,k,t)){blockaded++;continue;}
                // Prefer threatened/frontier holdings that are still safe to raise troops.
                int approaching=incomingStrength(server,s,k,t);
                long distance=frontDistance(server,s,k,t.dimension,t.x,t.z);
                double score=approaching*3.0+(distance<1536L*1536L?30:0)
                    -t.active*18+(i==0?5:0);
                if(score>best){best=score;home=i;}
            }
            if(home<0){
                blocker=blockaded>0?"no secure recruiting holding ("+blockaded+" blockaded)":
                    "all recruiting holdings at local deployment capacity";
                break;
            }
            int missingGrowth=Math.max(0,10-k.growthProgress);
            if(missingGrowth>0){blocker="waiting for natural population growth ("+missingGrowth+" needed)";break;}
            boolean recruitArtillery=artilleryNeed>0&&atWar;
            String type=recruitArtillery?"ARTILLERY":composition(k);
            int establishment=RegimentTypes.plannedCount(type);
            Territory t=k.territories.get(home);
            int price=HoldingInfrastructure.discounted(
                cost(establishment*SOLDIER_COST+artilleryRecruitSurcharge(type),k,"recruit"),
                t.infrastructure.effect("recruitDiscount")
                    +(recruitArtillery?t.infrastructure.effect("artilleryDiscount"):0));
            if(k.treasury-price<reserve){blocker="insufficient treasury after reserve floor";break;}
            // Allow wartime deficit spending when a real treasury buffer exists.
            // Keep at least two cycles of projected deficit at war, four in peace.
            int projectedUpkeep=netEconomicUpkeep(k)+edictUpkeep(k)+foreignUpkeep(s,k)
                +Math.max(6,4+k.patrols.size()/10);
            int deficit=Math.max(0,projectedUpkeep-income);
            int runway=atWar?2:4;
            // Ordinary peace-time recruitment must not spend the last money that
            // could establish a productive economy. An actually threatened realm
            // continues to use wartime recruitment above and siege emergency rules.
            if(!atWar&&!KingdomBootstrapPolicy.canRecruitInPeace(income,
                netEconomicUpkeep(k)+edictUpkeep(k)+foreignUpkeep(s,k),
                projectedUpkeep,k.treasury-price,reserve)){
                blocker="no sustainable peacetime regiment budget; develop economy first";break;
            }
            if(k.treasury-price<reserve+deficit*runway){
                blocker="insufficient upkeep runway ("+runway+" cycles)";break;
            }
            // All affordability and safety checks precede any permanent changes.
            t.reserve=Math.min(t.capacity,t.reserve+establishment);
            NpcPatrol patrol=createPatrol(k,home,type);
            if(patrol==null){blocker="recruitment capacity unavailable";break;}
            k.growthProgress-=10;
            k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (price)),"NpcKingdomManager.java:7220");
            spent+=price;count++;
            if(recruitArtillery)artilleryNeed=Math.max(0,artilleryNeed-operationalArtillery(patrol));
            byHolding.merge(t.name+(recruitArtillery?" (artillery + engineers)":""),1,Integer::sum);
        }
        KingdomSimulationDebugger.decision(server,"WARTIME_RECRUITMENT_AUDIT",k,
            "atWar",atWar,"treasury",k.treasury,"reserveFloor",reserve,
            "income",income,"upkeep",upkeep(k),"companyCap",cap,
            "ownMobileStrength",mobileStrength(k),
            "hostileMobileStrength",atWar?hostileMobileStrength(server,s,k):0,
            "baselineWartimeEnemyMatchingCompanies",atWar?
                Math.max(1,(int)Math.ceil(hostileMobileStrength(server,s,k)/(double)NPC_COMPANY_SOLDIERS*1.15)+1):0,
            "existingCampaigns",k.campaignObjectives.size(),
            "activeCompanies",activeCompanies(k),"desiredCompanies",target,
            "operationalDemandCompanies",atWar?wartimeOperationalCompanyDemand(server,s,k):0,
            "recruitedThisCycle",count,"spent",spent,"blocker",blocker,
            "demobilizationCooldownRemainingTicks",Math.max(0, k.demobilizationCooldownUntil-now),
            "siegeArtilleryNeedRemaining",artilleryNeed,
            "unfilledTarget",Math.max(0,target-activeCompanies(k)),
            "holds",k.territories.stream().map(t->java.util.Map.of(
                "name",t.name,"claimed",t.claimed,"active",t.active,
                "localCap",localDeploymentCap(t),"safeToRecruit",canRecruitAt(server,s,k,t),
                "garrison",t.garrisonSoldiers)).toList());
        String directive=atWar?"Wartime mobile target "+target+"/"+cap+
            "; enemy mobile "+hostileMobileStrength(server,s,k)+", own "+mobileStrength(k)+
            "; preserve "+reserve+" emeralds":
            "Peacetime force target "+target+"/"+cap+
            "; preserve "+reserve+" emeralds and affordable upkeep";
        if(!blocker.isEmpty()&&activeCompanies(k)<target)directive+="; mobilization blocked: "+blocker;
        if(!directive.equals(k.economicDirective)){
            k.economicDirective=directive;
            record(k,"ECONOMY DIRECTIVE: "+directive);
        }
        if(count>0){
            Territory rally=k.territories.isEmpty()?null:k.territories.get(0);
            if(rally!=null) WorldChronicle.publish(server,"Military",k.name,"",
                rally.dimension,rally.x,rally.z,k.name+" mobilizes new regiments",
                k.name+" has recruited additional military regiments.",
                k.name+" recruited "+count+" regiments at "+byHolding+".",1);
            record(k,"ECONOMY MOBILIZATION: recruited "+count+" regiments at "+byHolding+
                "; spent "+spent+" emeralds; force "+activeCompanies(k)+"/"+target+
                " desired (capacity "+cap+"), upkeep "+upkeep(k)+" vs income "+income);
            s.setDirty();
        }
        return count>0?"mobilized "+count+" regiments for "+spent+" emeralds at "+byHolding:"";
    }
    /** Economy uses the same regional threat picture as military strategy.
     * One decision per 30-minute cycle; all spending is paid from treasury. */
    private static String simulateDecision(MinecraftServer server,Kingdom k,boolean allowGrowth){
        State state=state(server);
        recoverPeacetimeWeariness(server,state,k);
        int holdings=k.territories.size(),income=holdingIncome(k),baseExpenses=netEconomicUpkeep(k);
        int expenses=baseExpenses;
        var unique=GreatWorks164.get(server,GreatWorks164.CRUCIBLE);
        if(unique!=null&&("npc:"+k.name.toLowerCase(java.util.Locale.ROOT)).equals(
            ClaimEvents.holdingRealmAt(server,unique.dimension(),unique.x(),unique.z())))
            expenses+=GreatWorks164.UPKEEP;
        // Charge precisely the historic upkeep once. Treaty/edict balances are
        // settled by their own economic systems; include them in solvency tests
        // and the demobilization budget, not as a duplicate treasury debit.
        k.treasury=KingdomSimulationDebugger.emeraldChange(k,(Math.max(0,Math.min(1000000,k.treasury+income-expenses))),"NpcKingdomManager.java:7275");
        int trueIncome=income+activeTradeIncome(state,k);
        int otherObligations=administrativeUpkeep(k)+infrastructureUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k)
            +(unique!=null&&("npc:"+k.name.toLowerCase(java.util.Locale.ROOT)).equals(
                ClaimEvents.holdingRealmAt(server,unique.dimension(),unique.x(),unique.z()))
                ?GreatWorks164.UPKEEP:0);
        boolean atWar=false,underAttack=false;
        int strongestThreat=0;
        for(Kingdom other:state.kingdoms.values())if(other!=k&&enemies(server,k,other))atWar=true;
        for(Territory t:k.territories){
            HoldingThreat situation=holdingThreat(server,state,k,t);
            if(situation.imminent())underAttack=true;
            strongestThreat=Math.max(strongestThreat,situation.attackers());
        }
        int forecastExpenses=expenses+foreignUpkeep(state,k)+edictUpkeep(k);
        boolean strained=NpcKingdomStability.financialStress(trueIncome,forecastExpenses,k.treasury);
        int garrisonCuts=rebalanceGarrisons(server,state,k,atWar,strained||
            (!atWar&&!underAttack&&k.economicStagnationCycles>=EconomicRecoveryPolicy.STALLED_CYCLES));
        forecastExpenses=netEconomicUpkeep(k)+(expenses-baseExpenses)+
            foreignUpkeep(state,k)+edictUpkeep(k);
        // Check this before the insolvency early-return: a kingdom must be
        // allowed to use its *last* safe recovery option rather than freeze.
        boolean safeDistress=!atWar&&!underAttack&&k.territories.size()>1
            &&k.treasury<200&&forecastExpenses>=trueIncome;
        k.financialDistressCycles=safeDistress
            ?Math.min(24,k.financialDistressCycles+1):0;
        if(safeDistress&&k.financialDistressCycles>=24
                &&relinquishInsolventOutpost(server,state,k)){
            trueIncome=holdingIncome(k)+activeTradeIncome(state,k);
            forecastExpenses=netEconomicUpkeep(k)+(expenses-baseExpenses)+
                foreignUpkeep(state,k)+edictUpkeep(k);
        }
        if(k.treasury==0&&forecastExpenses>trueIncome){
            trimUnsustainableInfrastructure(server,state,k,atWar,trueIncome);
            demobilize(server,k,Math.max(0,trueIncome-otherObligations));
            if(netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k)>trueIncome){
                long now=simulationNow(server);
                if(now>=k.lastInsolvencyNoticeAt+12L*36000L){
                    record(k,"ECONOMY Insolvent: expenses exceed income after proactive reductions; no recruitment");
                    k.lastInsolvencyNoticeAt=now;
                }
                state.setDirty();return "Insolvent; demobilizing";
            }
            record(k,"ECONOMY Solvency restored; recruitment deferred this cycle");
            state.setDirty();return "Demobilized to balance upkeep";
        }
        int reserve=percent(underAttack?100:atWar?180:120,pref(k,"reserve"));
        if(!atWar&&!underAttack&&k.strategicFocus.equals("ECONOMIC_DEVELOPMENT"))reserve+=Math.max(100,income/2);
        reserve+=Math.min(450,Math.max(0,forecastExpenses-trueIncome)*3);
        if(activeCompanies(k)<Math.min(2,Math.max(1,desiredCompanies(server,state,k,atWar)))
            &&!underAttack)reserve+=100;
        k.economicStagnationCycles=EconomicRecoveryPolicy.nextStalledCycles(
            k.economicStagnationCycles,!atWar&&!underAttack,
            trueIncome-forecastExpenses,k.treasury,reserve);
        boolean recovery=EconomicRecoveryPolicy.recoveryActive(k.economicStagnationCycles,
            !atWar&&!underAttack,trueIncome-forecastExpenses,k.treasury,reserve);
        // A costly tier-II/III project can otherwise lock a realm in a permanently
        // balanced economy. One protected, no-refund austerity decision per cycle.
        if(recovery&&trimUnsustainableInfrastructure(server,state,k,false,trueIncome)){
            forecastExpenses=netEconomicUpkeep(k)+(expenses-baseExpenses)+
                foreignUpkeep(state,k)+edictUpkeep(k);
        }
        KingdomSimulationDebugger.decision(server,"ECONOMIC_STAGNATION_RECOVERY",k,
            "consecutiveCycles",k.economicStagnationCycles,"active",recovery,
            "netIncome",trueIncome-forecastExpenses,"treasury",k.treasury,
            "ordinaryReserve",reserve,"productiveBuildCost",200,
            "recoveryReserve",EconomicRecoveryPolicy.PRODUCTIVE_RESERVE);
        KingdomSimulationDebugger.decision(server,"KINGDOM_FINANCIAL_PLAN",k,
            "income",trueIncome,"recurringExpenses",forecastExpenses,
            "net",trueIncome-forecastExpenses,"treasury",k.treasury,
            "infrastructureMaintenance",infrastructureUpkeep(k),"infrastructureIncome",infrastructureEffect(k,"income"),
            "reserve",reserve,"stress",strained,"garrisonDismissed",garrisonCuts);
        String decision="Income +"+income+", upkeep -"+expenses+" (administration "+administrativeUpkeep(k)+")"+
            "; "+(underAttack?"under attack":atWar?"wartime":"peacetime")+"; ";
        boolean acted=false;
        // Fund attainable wartime military needs before optional development
        // and edict investments. The existing reserve and upkeep checks apply.
        if(atWar&&allowGrowth){
            String mobilization=mobilizeToStrategy(server,state,k,true,reserve);
            if(!mobilization.isEmpty()){decision+=mobilization+"; ";acted=true;}
        }
        if(!recovery)applyEdictInvestments(server,state,k,reserve);
        // War status alone is not an imminent physical threat: normal funding
        // tests continue to apply to offensive or speculative Barracks spending.
        if(allowGrowth)reviewInfrastructure(server,state,k,reserve,underAttack,recovery);
        if(allowGrowth&&!recovery)considerPestilentCrucible(server,state,k,reserve);
        int soldierPrice=cost(SOLDIER_COST,k,"recruit");
        int replacementPrice=edict(k,NpcEdicts.Policy.EMERGENCY_REINFORCEMENT)?(soldierPrice*125+99)/100:soldierPrice;

        // Companies must return near a SAFE home holding to receive replacements.
        // No remote battlefield replenishment, and no resupply of physical combatants.
        List<NpcPatrol> damagedCompanies=new ArrayList<>();
        for(NpcPatrol p:k.patrols)if(p.strength>0&&p.strength<RegimentTypes.plannedCount(p.composition)&&!p.deployed
            &&!p.reliefSortie&&p.home>=0&&p.home<k.territories.size()){
            Territory home=k.territories.get(p.home);
            if(!home.dimension.equals(p.dimension)||!canRecruitAt(server,state,k,home)
                ||distSq(p.x,p.z,home.x,home.z)>(edict(k,NpcEdicts.Policy.EMERGENCY_REINFORCEMENT)?384L*384L:192L*192L)||engaged(server,state,p))continue;
            damagedCompanies.add(p);
        }
        damagedCompanies.sort(Comparator.comparingInt((NpcPatrol p)->p.strength));
        int replacements=0;Map<String,Integer> replenished=new LinkedHashMap<>();
        for(NpcPatrol p:damagedCompanies){
            int net=trueIncome-(netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k));
            int protectedCash=reserve+Math.max(0,-net)*4;
            // Do not refill peaceful regiments with the treasury needed for
            // the first genuinely productive infrastructure investment.
            if(!atWar&&!underAttack&&net<=0)
                protectedCash=Math.max(protectedCash,reserve+200);
            int count=Math.min(RegimentTypes.plannedCount(p.composition)-p.strength,
                Math.min(10,Math.max(0,(k.treasury-protectedCash)/replacementPrice)));
            if(net<0&&k.treasury<protectedCash+Math.max(200,-net*6))count=0;
            if(count<=0)break;
            NpcPatrol template=new NpcPatrol("template",k.territories.get(p.home),p.home,p.composition);
            generateRoster(k,template);
            for(int i=0;i<count;i++)p.roster.add(
                template.roster.get(Math.min(p.roster.size(),template.roster.size()-1)));
            p.strength=p.roster.size();k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (count*replacementPrice)),"NpcKingdomManager.java:7344");
            replacements+=count;replenished.put(p.id,count);
        }
        if(replacements>0){
            decision+="regiments replenished +"+replacements+" soldiers at "+replenished+"; ";
            acted=true;
        }

        // An economically sound upgrade competes for treasury with recruitment.
        // It can be selected even during war; never require an empty action cycle.
        if(allowGrowth){
            DevelopmentChoice investment=bestDevelopment(server,state,k,atWar,underAttack,reserve);
            if(investment==null){
                k.developmentAssessment=developmentBlockers(server,state,k,atWar,reserve);
            }else{
                double threshold=k.strategicFocus.equals("ECONOMIC_DEVELOPMENT")?7.0:
                    k.strategicFocus.equals("TERRITORIAL_EXPANSION")?7.5:9.0;
                threshold+=KingdomPersonality163.developmentThreshold(k.personality);
                boolean worthwhile=investment.score()>=threshold;
                if(atWar&&warSustainability(server,state,k).strained())worthwhile=false;
                String detail=investment.holding().name+" "+investment.holding().sizeChunks+"x"+
                    investment.holding().sizeChunks+" -> "+investment.next()+"x"+investment.next()+
                    ", cost "+investment.price()+", score "+String.format(Locale.ROOT,"%.1f",investment.score())+
                    "/"+threshold+"; "+investment.reason();
                if(worthwhile&&k.growthProgress<investment.growthRequired()){
                    k.developmentAssessment="AWAITING NATURAL GROWTH: "+detail+
                        "; stored "+k.growthProgress+"/"+investment.growthRequired();
                }else if(worthwhile){
                    String upgraded=upgradeHolding(server,k,investment);
                    if(upgraded!=null){
                        decision+="invested in "+investment.holding().name+"; ";acted=true;
                        if(edict(k,NpcEdicts.Policy.ROYAL_BUILDING)){
                            DevelopmentChoice extra=bestDevelopment(server,state,k,atWar,underAttack,reserve);
                            if(extra!=null&&extra.score()>=9&&k.growthProgress>=extra.growthRequired())
                                upgradeHolding(server,k,extra);
                        }
                        k.developmentAssessment="UPGRADED: "+detail;
                    }else k.developmentAssessment="RESIZE REJECTED (claim overlap or missing claim): "+detail;
                }else k.developmentAssessment="DEFERRED: investment benefit below alternatives; "+detail;
            }
        }

        // Military mobilization is not mutually exclusive with replenishment.
        // Recruit to the AI's desired force in this same 30-minute cycle,
        // bounded by each holding's 3..12 deployment slots, security and money.
        if(allowGrowth&&!atWar&&!recovery){
            String mobilization=mobilizeToStrategy(server,state,k,false,reserve);
            if(!mobilization.isEmpty()){decision+=mobilization+"; ";acted=true;}
        }

        // Restore troops only to strategic targets, never automatically to
        // purchased capacity. Nearby surplus rosters were transferred above.
        // No new defenders may be hired under the existing enemy blockade.
        List<Territory> garrisonNeeds=new ArrayList<>();
        for(Territory t:k.territories)if(t.claimed&&t.garrisonSoldiers<t.garrisonPolicyTarget)
            garrisonNeeds.add(t);
        garrisonNeeds.sort((a,b)->{
            int ta=incomingStrength(server,state,k,a),tb=incomingStrength(server,state,k,b);
            if(ta!=tb)return Integer.compare(tb,ta);
            long da=frontDistance(server,state,k,a.dimension,a.x,a.z);
            long db=frontDistance(server,state,k,b.dimension,b.x,b.z);
            return Long.compare(da,db);
        });
        int garrisonBought=0,garrisonSpent=0;
        Map<String,Integer> reinforcedHoldings=new LinkedHashMap<>();
        for(Territory t:garrisonNeeds){
            if(!canRecruitAt(server,state,k,t))continue;
            boolean imminent=holdingThreat(server,state,k,t).imminent();
            int needed=Math.max(0,Math.min(garrisonCapacity(t),t.garrisonPolicyTarget)-t.garrisonSoldiers);
            int localPrice=HoldingInfrastructure.discounted(soldierPrice,t.infrastructure.effect("recruitDiscount"));
            int netBefore=holdingIncome(k)+activeTradeIncome(state,k)-netEconomicUpkeep(k)
                -foreignUpkeep(state,k)-edictUpkeep(k);
            if(!KingdomBudgetPolicy.garrisonRehire(simulationNow(server),
                t.lastGarrisonDownsizeTick,netBefore,k.treasury,reserve,imminent))continue;
            int allowance=NpcKingdomStability.garrisonPurchaseAllowance(k.treasury,reserve,
                holdingIncome(k)+activeTradeIncome(state,k),netEconomicUpkeep(k)+
                foreignUpkeep(state,k)+edictUpkeep(k),localPrice,imminent,needed);
            int amount=Math.min(Math.max(0,(imminent?20:12)-garrisonBought),allowance);
            if(amount<=0)continue;
            t.garrisonSoldiers+=amount;k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (amount*localPrice)),"NpcKingdomManager.java:7422");
            garrisonBought+=amount;garrisonSpent+=amount*localPrice;reinforcedHoldings.put(t.name,amount);
        }
        KingdomSimulationDebugger.decision(server,"GARRISON_RECRUITMENT_BUDGET",k,
            "purchased",garrisonBought,"spent",garrisonSpent,
            "unfilledTarget",garrisonNeeds.stream().mapToInt(t->Math.max(0,
                t.garrisonPolicyTarget-t.garrisonSoldiers)).sum(),
            "treasury",k.treasury,"reserve",reserve,
            "financialStress",strained);
        if(garrisonBought>0){
            decision+="garrisons +"+garrisonBought+" soldiers at "+reinforcedHoldings+"; ";
            acted=true;
        }

        // Expansion is an investment competing against recruitment, upgrades
        // and cash reserves, not an automatic action whenever a cycle is idle.
        // Keep Growth Points temporarily for backward save compatibility;
        // this is the *valuation* change, not the future construction rewrite.
        boolean stable=!edict(k,NpcEdicts.Policy.RECONSTRUCTION)&&
            !edict(k,NpcEdicts.Policy.GARRISON_ROTATION)&&
            !edict(k,NpcEdicts.Policy.PAID_DEMOBILIZATION)&&
            !underAttack&&(k.lastVoluntaryContractionAt<0||
                simulationNow(server)-k.lastVoluntaryContractionAt>=72L*36000L)&&
            !k.grandPosture.equals("MILITARY BUILDUP")&&
            !k.grandPosture.equals("STRATEGIC RECOVERY")&&
            (!atWar||(k.warWeariness<12&&k.treasury>=350&&strongestThreat==0));
        ExpansionInvestment expansion=allowGrowth?
            expansionInvestment(server,state,k,atWar,reserve):null;
        // Failed placement searches pause retries, not expansion forever. A blocked
        // kingdom gets one new search every 12 development cycles; a new holding
        // clears the failure streak and timer. No additional chunk loading occurs.
        if(allowGrowth&&k.blockedExpansionCycles>=3)
            k.expansionRetryCycles=Math.min(12,k.expansionRetryCycles+1);
        boolean retrySite=k.blockedExpansionCycles>=3&&k.expansionRetryCycles>=12;
        boolean expansionWanted=allowGrowth&&stable&&expansion!=null&&expansion.worthwhile()
            &&(k.blockedExpansionCycles<3 || retrySite ||
                (companyCap(k)-activeCompanies(k)<2));
        if(allowGrowth&&KingdomSimulationDebugger.active())
            KingdomSimulationDebugger.decision(server,"EXPANSION_INVESTMENT",k,
                "worthwhile",expansionWanted,"reason",!stable?"instability or military priority":
                    k.blockedExpansionCycles>=3 && !retrySite && companyCap(k)-activeCompanies(k)>=2?
                        "repeated site failures":expansion==null?"not reviewed":expansion.reason(),
                "currentHoldings",holdings,"growthProgress",k.growthProgress,
                "growthRequired",expansionCost(k),"remainingProjectEmeralds",
                    expansion==null?0:expansion.remainingGrowthCost(),
                "incomeAddedImmediately",0,
                "plannedTierTwoBusinessIncome",expansion==null?0:expansion.marginalIncome(),
                "upkeepAdded",expansion==null?0:expansion.marginalUpkeep(),
                "paybackEconomicCycles",expansion==null?-1:expansion.expectedPaybackCycles(),
                "treasury",k.treasury,"reserveFloor",reserve);
        if(expansionWanted&&holdings>0&&holdings+k.constructionSites.size()<32
            &&k.constructionSites.isEmpty()&&
            k.growthProgress>=expansionCost(k)&&k.treasury>=reserve+100){
            ConstructionSite next=planExpansion(server,k);
            if(next!=null){
                k.growthProgress-=expansionCost(k);
                // No post-expansion demographic slowdown: growth is intended to support recovery in established realms.
                decision+="started three-cycle construction at "+next.name+" (no claim or garrison yet); ";acted=true;
            }else{
                k.blockedExpansionCycles=Math.min(1000,k.blockedExpansionCycles+1);
                k.expansionRetryCycles=0;
                decision+="expansion site search failed; ";
            }
        }else if(expansionWanted&&k.growthProgress<expansionCost(k)){
            decision+="awaiting natural growth for expansion; ";
        }
        // A contained one-holding kingdom can establish a distant refuge at a
        // substantial cost, after ordinary nearby expansion has repeatedly failed.
        // This is a fallback, not a separate strategic planner or a guaranteed rescue.
        if(allowGrowth&&k.migrationCooldown>0)k.migrationCooldown--;
        if(allowGrowth&&k.territories.size()==1&&k.blockedExpansionCycles>=6
            &&k.migrationCooldown==0){
            ConstructionSite refuge=planMigration(server,state,k);
            if(refuge!=null){decision+="began distant refuge construction "+refuge.name+"; ";acted=true;}
        }
        if((!acted||edict(k,NpcEdicts.Policy.FRONTIER_DEFENSE))&&allowGrowth&&holdings>0&&k.treasury>=reserve+100){
            Territory border=null;double best=Double.NEGATIVE_INFINITY;
            for(int i=0;i<k.territories.size();i++){
                Territory t=k.territories.get(i);
                if(t.garrisonLevel>=5||!canRecruitAt(server,state,k,t))continue;
                int threat=incomingStrength(server,state,k,t);
                long front=frontDistance(server,state,k,t.dimension,t.x,t.z);
                if(threat==0&&front>1024L*1024L)continue;
                // Buying unused capacity is not itself a defense plan.
                int desiredCapacity=strategicGarrisonTarget(server,state,k,t,i,atWar,
                    strained,50);
                if(desiredCapacity<=garrisonCapacity(t)||
                    t.garrisonSoldiers<garrisonCapacity(t)-2)continue;
                if(trueIncome<=netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k))continue;
                double score=threat*10+(front<=512L*512L?20:0)-t.garrisonLevel*5;
                if(score>best){best=score;border=t;}
            }
            if(border!=null){
                int price=cost(border.garrisonLevel*100,k,"upgrade");
                if(edict(k,NpcEdicts.Policy.FRONTIER_DEFENSE))price=(price*115+99)/100;
                if(k.treasury>=price+reserve){
                    k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (price)),"NpcKingdomManager.java:7515");border.garrisonLevel++;
                    decision+="fortified "+border.name+" to garrison level "+border.garrisonLevel+
                        " for demonstrated frontline demand (not automatic refill capacity)";
                    acted=true;
                }
            }
        }
        if(!acted)decision+=underAttack?"holding reserves for relief":
            atWar?"saving wartime reserves":"saving treasury";
        if(allowGrowth){
            decision+=optimizeFieldArmy(server,state,k,atWar,underAttack);
        }
        record(k,decision+"; balance "+k.treasury+", weariness "+k.warWeariness);
        if(allowGrowth)evaluateExpansionPressure(server,k);
        state.setDirty();return decision;
    }
    static void openAdmin(ServerPlayer player){
        if(!player.hasPermissions(2))return;
        adminViewers.put(player.getUUID(),player.server.getTickCount()+1728000);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,adminSnapshot(player.server));
    }
    /** These panels report live state and the AI's actual priorities, not invented intentions. */
    private static List<String> economyObjectives(MinecraftServer server,State s,Kingdom k,int income,int expenses){
        List<String> lines=new ArrayList<>();
        boolean war=false,attack=false;Territory priority=null;double best=Double.NEGATIVE_INFINITY;
        int blockadedHoldings=0,blockedGarrisonNeeds=0,secureRecruitingHoldings=0,openCompanySlots=0;
        for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))war=true;
        for(int i=0;i<k.territories.size();i++){
            Territory t=k.territories.get(i);HoldingThreat situation=holdingThreat(server,s,k,t);
            int incoming=situation.attackers();
            if(situation.imminent())attack=true;
            if(!t.claimed)continue;
            if(!canRecruitAt(server,s,k,t)){
                blockadedHoldings++;
                if(t.garrisonSoldiers<(t.garrisonPolicyTarget<0?garrisonCapacity(t):t.garrisonPolicyTarget))blockedGarrisonNeeds++;
                continue;
            }
            if(t.active<localDeploymentCap(t)){secureRecruitingHoldings++;openCompanySlots+=localDeploymentCap(t)-t.active;}
            int missing=Math.max(0,(t.garrisonPolicyTarget<0?garrisonCapacity(t):t.garrisonPolicyTarget)-t.garrisonSoldiers);
            if(missing==0)continue;
            long front=frontDistance(server,s,k,t.dimension,t.x,t.z);
            double score=incoming*10.0+(front<=1024L*1024L?35:0)+(i==0?18:0)+missing*0.6;
            if(score>best){best=score;priority=t;}
        }
        int reserve=percent(attack?100:war?180:120,pref(k,"reserve"));
        lines.add("GRAND STRATEGY: "+k.longAmbition+" ("+k.strategicFocus+")");
        lines.add("NATIONAL OBJECTIVES: "+String.join("; ",nationalObjectiveDescriptions(k)));
        lines.add("OPERATIONAL POSTURE: "+k.grandPosture+" - "+k.grandReason);
        lines.add("FOCUS COMPETITION: "+k.focusCompetition);
        lines.add("NEXT NATIONAL REVIEW: in "+duration(Math.max(0L,k.nextNationalReview-simulationNow(server)))+
            " (emergencies alter operations immediately, not this national commitment)");
        int actualGarrison=0,plannedGarrison=0;
        for(Territory hold:k.territories){
            actualGarrison+=Math.max(0,hold.garrisonSoldiers);
            plannedGarrison+=Math.max(0,hold.garrisonPolicyTarget<0?
                hold.garrisonLevel*10:hold.garrisonPolicyTarget);
        }
        int allIncome=holdingIncome(k)+activeTradeIncome(s,k);
        int allExpenses=netEconomicUpkeep(k)+foreignUpkeep(s,k)+edictUpkeep(k);
        lines.add("RECURRING ECONOMY: "+allIncome+" income - "+allExpenses+
            " obligations = "+signed(allIncome-allExpenses)+" emeralds/cycle; administration "+administrativeUpkeep(k));
        lines.add("STRATEGIC GARRISON ALLOCATION: "+actualGarrison+" present / "+plannedGarrison+
            " target across "+k.territories.size()+" holdings; capacity is not a hiring order");
        lines.add("ECONOMIC DIRECTIVE: "+k.economicDirective);
        lines.add("HOLDING DEVELOPMENT: "+k.developmentAssessment);
        int active=activeCompanies(k),desired=Math.max(1,desiredCompanies(server,s,k,war));
        if(active>desired)
            lines.add("FORCE SURPLUS: "+active+" active regiments vs "+desired+
                " desired; "+(active-desired)+" above the current strategic target");
        else lines.add("@PROGRESS|Mobile regiment target|"+active+"|"+desired+
            "|Active regiments compared with the AI's current desired force. " +
            (k.cycleTrends.available()?"Actual last-cycle regiment count change "+signed(k.cycleTrends.companies())+".":"No completed-cycle trend yet."));
        if(war&&!k.campaignObjectives.isEmpty())lines.add(
            "ACTIVE OPERATIONS: "+k.campaignObjectives.size()+" | "+k.militaryPlan);
        lines.add("Posture: "+(attack?"EMERGENCY DEFENSE":war?"WARTIME MOBILIZATION":"PEACETIME DEVELOPMENT")+
            " | Reserve floor: "+reserve+" emeralds");
        // A 1,876 / 120 full bar adds little; surface reserve readiness when close to risk.
        if(k.treasury<reserve*2)
            lines.add("@PROGRESS|Treasury reserve|"+k.treasury+"|"+Math.max(1,reserve)+
                "|Emeralds available against this kingdom's current reserve floor");
        lines.add("@PROGRESS|Expansion growth|"+k.growthProgress+"|"+Math.max(1,expansionCost(k))+
            "|Growth points accumulated toward the next holding. " +
            (k.cycleTrends.available()?"Actual last-cycle change "+signed(k.cycleTrends.growth())+".":"No completed-cycle trend yet."));
        int tradeIncome=activeTradeIncome(s,k);
        for(TradeRoute r:s.tradeRoutes.values())if(r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name)){
            String partner=r.first.equalsIgnoreCase(k.name)?r.second:r.first;
            int gross=tradeProfit(k,partner,r.lastProfit);
            lines.add("TRADE ROUTE: "+partner+" | indicative +"+gross+
                " gross / 30 min, "+TradeRouteEconomics.maintenance(gross)+
                " upkeep; forecast includes tariffs and temporary disruption | "+r.cycles+" cycles active");
        }
        long ticksToEconomy=untilEconomicCycle(server,s);
        lines.add("NEXT ECONOMIC CYCLE: in "+duration(ticksToEconomy)+
            "; projected operating flow "+signed(income+tradeIncome-expenses)+
            " emeralds / 30m before recruitment, expansion, upgrades or diplomatic payments. " +
            "This is not a guaranteed treasury change.");
        if(expenses>income+tradeIncome)lines.add("RISK: upkeep exceeds holding and active trade income by "+
            (expenses-income-tradeIncome)+" emeralds / cycle");
        if(k.treasury==0&&expenses>income){lines.add("NEXT: demobilize until upkeep is affordable");return lines;}
        if(blockadedHoldings>0&&(blockedGarrisonNeeds>0||active<desired))lines.add("RECRUITMENT BLOCKED: "+blockadedHoldings+
            " holding"+(blockadedHoldings==1?" has":"s have")+
            " hostile regiments within 12 chunks; no new troops may be raised there");
        if(priority!=null){
            int missing=priority.garrisonLevel*10-priority.garrisonSoldiers;
            lines.add("Garrison priority: "+priority.name+" needs "+missing+" soldiers ("+
                priority.garrisonSoldiers+"/"+(priority.garrisonLevel*10)+")");
            if(k.treasury>=cost(SOLDIER_COST,k,"recruit")+reserve){
                lines.add("NEXT: fund defenders at "+priority.name+" before new expansion");
            }else{
                lines.add("SAVING FOR: "+priority.name+" garrison reinforcements; need "+
                    (reserve+cost(SOLDIER_COST,k,"recruit"))+" treasury");
            }
        }
        NpcPatrol damaged=null;double worst=Double.NEGATIVE_INFINITY;
        for(NpcPatrol p:k.patrols)if(p.strength>0&&p.strength<RegimentTypes.plannedCount(p.composition)&&!p.deployed
            &&!p.reliefSortie&&p.home>=0&&p.home<k.territories.size()){
            Territory home=k.territories.get(p.home);
            if(!home.dimension.equals(p.dimension)||!canRecruitAt(server,s,k,home)
                ||distSq(p.x,p.z,home.x,home.z)>192L*192L||engaged(server,s,p))continue;
            long front=frontDistance(server,s,k,p.dimension,p.x,p.z);
            double score=(RegimentTypes.plannedCount(p.composition)-p.strength)*2+(front<1024L*1024L?30:0)+("RELIEF".equals(p.order)?60:0);
            if(score>worst){worst=score;damaged=p;}
        }
        if(damaged!=null){lines.add("Regiment losses: "+damaged.id+" needs "+(RegimentTypes.plannedCount(damaged.composition)-damaged.strength)+" replacements");
            if(k.treasury>=cost(SOLDIER_COST,k,"recruit")+reserve)
                lines.add("NEXT: replenish "+damaged.id+" at its secure home holding");}
        int cap=companyCap(k);
        if(activeCompanies(k)<desiredCompanies(server,s,k,war)&&k.patrols.size()<cap){
            lines.add("MOBILIZATION CAPACITY: "+openCompanySlots+
                " open slots across "+secureRecruitingHoldings+" secure holdings; "+
                k.patrols.size()+"/"+cap+" kingdom regiment capacity");
            Territory recruiting=null;double bestRecruit=Double.NEGATIVE_INFINITY;
            for(Territory t:k.territories){
                if(t.active>=localDeploymentCap(t)||!canRecruitAt(server,s,k,t))continue;
                int threat=incomingStrength(server,s,k,t);
                long front=frontDistance(server,s,k,t.dimension,t.x,t.z);
                double score=threat*3+(front<=1536L*1536L?25:0)-t.active*12+(k.territories.indexOf(t)==0?4:0);
                if(score>bestRecruit){bestRecruit=score;recruiting=t;}
            }
            if(recruiting!=null){
                int growthMissing=Math.max(0,10-k.growthProgress);
                int recruitPrice=cost(50,k,"recruit");
                int deficit=Math.max(0,upkeep(k)+Math.max(6,4+k.patrols.size()/10)-income);
                int runway=war?2:4;
                if(growthMissing==0&&k.treasury>=reserve+recruitPrice+deficit*runway
                    &&simulationNow(server)>=k.demobilizationCooldownUntil)
                    lines.add("NEXT: mobilize at "+recruiting.name+" ("+
                        recruitPrice+" emeralds and 10 natural growth; recruit toward strategic target)");
                else if(simulationNow(server)<k.demobilizationCooldownUntil)
                    lines.add("RECRUITMENT WAIT: "+recruiting.name+"; demobilization cooldown "+
                        Math.max(1,(k.demobilizationCooldownUntil-simulationNow(server)+1199)/1200)+" minutes");
                else if(growthMissing>0)lines.add("RECRUITMENT GROWTH WAIT: "+recruiting.name+"; need "+growthMissing+" more natural growth");
                else lines.add("RECRUITMENT FUNDING GAP: "+recruiting.name+
                    "; treasury "+k.treasury+"/"+(reserve+recruitPrice+deficit*runway)+
                    " including reserve and "+runway+"-cycle upkeep buffer");
            }else if(blockadedHoldings>0){
                lines.add("MOBILIZATION PAUSED: no secure holding with available regiment capacity");
            }
        }
        boolean stable=!attack&&!k.grandPosture.equals("MILITARY BUILDUP")
            &&!k.grandPosture.equals("STRATEGIC RECOVERY")
            &&(!war||k.treasury>=350);
        if(!stable)lines.add("Expansion deferred: "+(attack?"enemy approaching holdings":
            k.grandPosture.equals("MILITARY BUILDUP")?"military buildup in progress":
            k.grandPosture.equals("STRATEGIC RECOVERY")?"strategic recovery in progress":
            "wartime treasury "+k.treasury+" (requires at least 350)"));
        else if(k.growthProgress>=expansionCost(k)&&k.territories.size()<32)
            lines.add("Expansion readiness: "+k.growthProgress+"/"+expansionCost(k)+" growth, "+
                k.treasury+"/"+(reserve+100)+" treasury; site selection required");
        else if(k.territories.size()>=32)
            lines.add("DEVELOPMENT: holding limit reached (32); invest in troops and upgrades");
        else lines.add("DEVELOPMENT: growth "+k.growthProgress+"/"+expansionCost(k)+
            " for next holding; treasury "+k.treasury+"/"+(reserve+100)+" minimum");
        return lines;
    }
    private static List<String> militaryObjectives(MinecraftServer server,State s,Kingdom k){
        List<String> lines=new ArrayList<>();
        lines.add("GRAND STRATEGY: "+k.longAmbition+" ("+k.strategicFocus+")");
        lines.add("NATIONAL OBJECTIVES: "+String.join("; ",nationalObjectiveDescriptions(k)));
        lines.add("OPERATIONAL POSTURE: "+k.grandPosture+" - "+k.grandReason);
        lines.add("CAMPAIGN OBJECTIVES: "+k.localOpportunityAssessment);
        SiegeDemand siege=siegeDemand(server,s,k);
        if(siege!=null)lines.add("ARTILLERY PLANNING: "+siege.target().name+
            " fort +"+siege.fortification()+", operational weapons "+siege.existing()+
            ", desired "+siege.wanted()+"; artillery regiment surcharge "
            +cost(artilleryRecruitSurcharge("ARTILLERY"),k,"recruit")+
            " emeralds; one engineer required per weapon");
        // The stored plan is the order actually chosen by the AI, not a freshly
        // invented recommendation. Split its numeric assessment into measurable
        // progress and explain the *real* gating conditions for that order.
        java.util.regex.Matcher planNumbers=java.util.regex.Pattern.compile(
            "available (\\d+), assembled (\\d+) vs required (\\d+); immediate (\\d+), response reserves (\\d+)")
            .matcher(k.militaryPlan);
        boolean hasCampaignNumbers=planNumbers.find();
        String shortPlan=k.militaryPlan;
        int numericStart=shortPlan.indexOf("; available ");
        if(numericStart>=0)shortPlan=shortPlan.substring(0,numericStart);
        lines.add("STRATEGIC ORDER: "+shortPlan);
        if(hasCampaignNumbers){
            int available=Integer.parseInt(planNumbers.group(1));
            int assembled=Integer.parseInt(planNumbers.group(2));
            int required=Integer.parseInt(planNumbers.group(3));
            int immediate=Integer.parseInt(planNumbers.group(4));
            int responders=Integer.parseInt(planNumbers.group(5));
            lines.add("@PROGRESS|Available campaign force|"+available+"|"+required+
                "|Eligible mobile soldiers versus the force required for this target");
            lines.add("@PROGRESS|Army at staging area|"+assembled+"|"+required+
                (k.militaryPlan.startsWith("REBUILD:")?
                    "|Staging is suspended by REBUILD; zero assembled is expected until recovery clears":
                    "|Eligible soldiers already near the chosen staging point or target"));
            lines.add("ENEMY DEFENSE: "+immediate+" immediate defenders; "+responders+
                " additional response reserves considered in the attack estimate");
            boolean recovery=k.grandPosture.equals("STRATEGIC RECOVERY")
                ||k.grandPosture.equals("MILITARY BUILDUP")
                ||k.grandPosture.equals("DESPERATE DEFENSE");
            boolean treasuryRisk=k.treasury<200;
            boolean upkeepRisk=upkeep(k)>holdingIncome(k)*1.25;
            List<String> blockers=new ArrayList<>();
            String nextRebuildStep="Keep regiments on territorial duty while the AI reassesses its recovery conditions";
            if(recovery){
                String reason="operational posture "+k.grandPosture+" ("+k.grandReason+")";
                if(k.grandPosture.equals("MILITARY BUILDUP")){
                    int totalMobile=0,strongestThreat=0;boolean atWar=false;
                    for(NpcPatrol p:k.patrols)totalMobile+=Math.max(0,p.strength);
                    for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other))atWar=true;
                    for(Territory t:k.territories)if(t.claimed)
                        strongestThreat=Math.max(strongestThreat,holdingThreat(server,s,k,t).attackers());
                    if(atWar){
                        int minimum=Math.max(20,strongestThreat+10);
                        reason="field army "+totalMobile+" / "+minimum+
                            " minimum under MILITARY BUILDUP";
                        nextRebuildStep="Restore mobile army strength from "+totalMobile+" to at least "+minimum+
                            " soldiers; regiments remain on territorial duty until the next eligible offensive review";
                        // The available campaign force and the total field army are
                        // different measures. Avoid a second identical progress bar.
                        if(totalMobile!=available||minimum!=required)
                            lines.add("@PROGRESS|Total field army recovery|"+totalMobile+"|"+minimum+
                                "|All mobile soldiers versus the minimum for the next posture review");
                    }
                }
                blockers.add(reason);
                if(nextRebuildStep.startsWith("Keep regiments"))
                    nextRebuildStep="Wait for "+k.grandPosture+" to clear; regiments remain on territorial duty";
            }
            if(treasuryRisk){
                blockers.add("treasury "+k.treasury+" below 200 emeralds");
                if(!recovery)nextRebuildStep="Rebuild treasury by "+(200-k.treasury)+
                    " emeralds to reach the offensive safety floor";
            }
            if(upkeepRisk){
                blockers.add("upkeep "+upkeep(k)+" exceeds 125% of holding income "+holdingIncome(k));
                if(!recovery&&!treasuryRisk)nextRebuildStep="Reduce upkeep or raise holding income until upkeep is at most 125% of income";
            }
            String phase=shortPlan.contains(":")?shortPlan.substring(0,shortPlan.indexOf(":")):shortPlan;
            if(phase.equals("REBUILD")){
                lines.add("ATTACK BLOCKED: "+(blockers.isEmpty()?"rebuild order awaiting the next AI reassessment":String.join("; ",blockers)));
                lines.add("NEXT MILITARY STEP: "+nextRebuildStep);
            }else if(phase.equals("MUSTER")){
                List<String> needs=new ArrayList<>();
                if(available<required)needs.add("raise "+(required-available)+" more eligible soldiers");
                if(assembled<required)needs.add("concentrate "+(required-assembled)+" more soldiers at staging");
                long wait=k.maneuverUntil-simulationNow(server);
                if(wait>0)needs.add("finish "+Math.max(1,(wait+1199)/1200)+" minutes of maneuver commitment");
                lines.add("NEXT MILITARY STEP: "+(needs.isEmpty()?"Await the next attack reassessment":String.join("; ",needs)));
            }else if(phase.equals("ATTACK")){
                lines.add("NEXT MILITARY STEP: Eligible regiments are ordered toward the selected hostile holding");
            }
            if(treasuryRisk)lines.add("@PROGRESS|Treasury attack floor|"+k.treasury+"|200|Minimum treasury for an offensive under the current financial-risk check");
        }
        lines.add("FIELD BATTLE ASSESSMENT: "+k.battleAssessment);
        lines.add("POSITIONAL PLAN: "+k.campaignAnalysis);
        long lockTicks=k.campaignLockUntil-simulationNow(server);
        if(k.campaignObjectives.isEmpty()&&!k.campaignTarget.isBlank()&&lockTicks>0)
            lines.add("TARGET LOCK: "+Math.max(1,(lockTicks+1199)/1200)+
                " game minutes remaining before routine target reconsideration");
        int relief=0,offense=0,returning=0,territory=0,hold=0,assisting=0,mustering=0,withdrawing=0;
        Map<String,Integer> reliefTargets=new LinkedHashMap<>(),offenseTargets=new LinkedHashMap<>();
        for(NpcPatrol p:k.patrols)if(p.strength>0){
            switch(p.order){
                case "RELIEF"->{relief+=p.strength;String key=targetLabel(s,p.targetX,p.targetZ);
                    reliefTargets.merge(key,p.strength,Integer::sum);}
                case "OFFENSIVE"->{offense+=p.strength;String key=targetLabel(s,p.targetX,p.targetZ);
                    offenseTargets.merge(key,p.strength,Integer::sum);}
                case "ASSIST"->assisting+=p.strength;
                case "MUSTER"->mustering+=p.strength;
                case "WITHDRAW"->withdrawing+=p.strength;
                case "RETURN"->returning+=p.strength;
                case "HOLD"->hold+=p.strength;
                default->territory+=p.strength;
            }
        }
        lines.add("Troop orders: relief "+relief+", attack "+offense+", battle aid "+assisting+
            ", muster "+mustering+", withdraw "+withdrawing+
            ", return "+returning+", patrol "+territory+", hold "+hold);
        if(mustering>0)lines.add("CAMPAIGN MUSTER: "+mustering+
            " soldiers assembling before the next attack decision");
        for(NpcPatrol p:k.patrols)if("WITHDRAW".equals(p.order))lines.add(
            "WITHDRAWAL: "+p.id+" regrouping toward ("+p.targetX+", "+p.targetZ+")");
        for(NpcPatrol p:k.patrols)if("ASSIST".equals(p.order))lines.add("BATTLE DETOUR: "+p.id+
            " aiding "+p.assistAllyId+"; then resume "+p.savedOrder+
            " toward ("+p.savedTargetX+", "+p.savedTargetZ+")");
        int listed=0;
        for(var e:reliefTargets.entrySet())if(listed++<5)lines.add("REINFORCING "+e.getKey()+" with "+e.getValue()+" soldiers en route");
        if(reliefTargets.size()>5)lines.add("... plus "+(reliefTargets.size()-5)+" other relief destinations");
        listed=0;
        for(var e:offenseTargets.entrySet())if(listed++<5)lines.add("ADVANCING on "+e.getKey()+" with "+e.getValue()+" soldiers assigned");
        if(offenseTargets.size()>5)lines.add("... plus "+(offenseTargets.size()-5)+" other offensive destinations");
        int threats=0;Territory worst=null;int strongest=0;
        for(Territory t:k.territories)if(t.claimed){
            int incoming=incomingStrength(server,s,k,t);
            if(incoming>0){threats++;if(incoming>strongest){strongest=incoming;worst=t;}}
        }
        if(worst!=null)lines.add("ALERT: "+threats+" threatened holdings; worst: "+worst.name+
            " ("+strongest+" hostile vs "+friendlyStrengthNear(k,worst,192L*192L)+" local)");
        else lines.add("Home front: no enemy concentration currently detected at holdings");
        if(!k.ai)lines.add("AI PAUSED: these orders will not be strategically reassessed");
        return lines;
    }
    private static String targetLabel(State s,int x,int z){
        for(Kingdom owner:s.kingdoms.values())for(Territory t:owner.territories)
            if(t.x==x&&t.z==z)return owner.name+" / "+t.name+" ("+x+", "+z+")";
        return "("+x+", "+z+")";
    }
    private static List<String> politicsObjectives(MinecraftServer server,State s,Kingdom k){
        List<String> lines=new ArrayList<>();
        List<String> wars=new ArrayList<>(),border=new ArrayList<>();
        for(Kingdom other:s.kingdoms.values())if(other!=k){
            int score=DiplomacyManager.score(server,"npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT));
            if(enemies(server,k,other))wars.add(other.name+" ("+score+")");
            long separation=geopoliticalPairDistanceSq(s,k,other);
            if(relativeNeighbor(s,k,other,separation))border.add(other.name);
        }
        lines.add("GRAND STRATEGY: "+k.longAmbition+" | OPERATIONAL POSTURE: "+k.grandPosture);
        lines.add("NATIONAL OBJECTIVES: "+String.join("; ",nationalObjectiveDescriptions(k)));
        lines.add("STRATEGIC REVIEW: "+k.nationalStrategyReason+"; next national review in "+
            duration(Math.max(0L,k.nextNationalReview-simulationNow(server))));
        for(var score:k.focusScores.entrySet())lines.add("@PROGRESS|"+
            score.getKey().replace('_',' ')+" priority|"+Math.max(0,score.getValue())+
            "|400|Actual evaluated priority "+score.getValue()+" points; scoring combines identity preferences with measurable circumstances. This is NOT a progress toward completion.");
        lines.add("FOREIGN ASSESSMENT: "+k.foreignAssessment);
        lines.add("FOREIGN AFFAIRS: paid actions evaluated every 30 minutes; setup and upkeep compete with army and development spending");
        int foreignCost=0;
        for(ForeignCommitment c:s.foreignPolicies.values())if(c.owner.equalsIgnoreCase(k.name)){
            foreignCost+=c.action.upkeep;
            lines.add("FOREIGN POLICY: "+c.action+" toward "+c.target+" | "+c.cycles+
                " cycles | "+c.action.upkeep+" emeralds/30m | next review in "+
                duration(untilEconomicCycle(server,s))+
                (c.action==ForeignAction.EMBARGO?" | maximum six paid cycles":" | continues only while worthwhile"));
        }
        lines.add("FOREIGN POLICY UPKEEP: -"+foreignCost+" emeralds per 30m unilateral; -"+
            (foreignUpkeep(s,k)-foreignCost)+" treaty upkeep; next review at economic cycle");
        for(ForeignTreaty t:s.foreignTreaties.values())if((t.first.equalsIgnoreCase(k.name)||t.second.equalsIgnoreCase(k.name))
            &&t.until>simulationNow(server)){
            String partner=t.first.equalsIgnoreCase(k.name)?t.second:t.first;
            lines.add("ACTIVE TREATY: "+t.kind+" with "+partner+" | "+t.kind.upkeep+
                " emeralds/30m from each partner | expires in "+duration(t.until-simulationNow(server)));
        }
        for(ForeignRecon r:s.foreignRecon.values())if(r.owner.equalsIgnoreCase(k.name)&&r.until>simulationNow(server))
            lines.add("INTELLIGENCE: "+r.target+" | last observed "+r.soldiers+" soldiers, "+r.holdings+
                " holdings, "+r.treasury+" emeralds | planning benefit until "+duration(r.until-simulationNow(server)));
        for(var disruption:s.disruptedTradeUntil.entrySet())if(disruption.getValue()>simulationNow(server)
            &&(disruption.getKey().startsWith(lower(k)+"|")||disruption.getKey().endsWith("|"+lower(k))))
            lines.add("TRADE DISRUPTION: "+disruption.getKey()+" | "+duration(disruption.getValue()-simulationNow(server))+" remaining");
        for(var refusal:s.tradeRefusalUntil.entrySet())if(refusal.getKey().startsWith(lower(k)+"|")
            &&refusal.getValue()>simulationNow(server))
            lines.add("TRADE TERMINATION: "+refusal.getKey().substring(lower(k).length()+1)+
                " | refuses reopening for "+duration(refusal.getValue()-simulationNow(server)));
        lines.add("DIPLOMATIC STATUS: "+(wars.isEmpty()?"PEACE":"AT WAR with "+String.join(", ",wars)));
        int companies=activeCompanyCount(k),holdings=k.territories.size();
        String companyPreview=companies==0?"none available":nextWearinessLoss(k,companyLossWeariness(companies));
        String holdingPreview=holdings<=1?"capital cannot be captured":nextWearinessLoss(k,holdingLossWeariness(holdings));
        lines.add("EDICT REVIEW: "+k.edictAssessment+" | Diplomatic war fatigue "+k.warWeariness);
        k.edicts.forEach((policy,c)->lines.add("EDICT: "+policy.title+" | active (persistent) | supply allowance "+c.coverage+
            (c.target.isBlank()?"":" | objective "+c.target)));
        lines.add("@PROGRESS|War weariness|"+k.warWeariness+"|100|Last change: "+
            signed(k.lastWearinessChange)+" ("+k.lastWearinessEvent+"). " +
            "Next regiment loss: "+companyPreview+" ("+companies+" regiments); " +
            "next holding loss: "+holdingPreview+" ("+holdings+" holdings). " +
            "Primary + secondary weariness modifier: "+signed(mod(k,"fatigue"))+"% of size-adjusted base; " +
            "stored fractional progress "+String.format(Locale.ROOT,"%.2f",k.fatigueRemainder)+". " +
            (k.cycleTrends.available()?"Actual last-cycle weariness change "+signed(k.cycleTrends.weariness())+".":"No completed-cycle trend yet."));
        long ticksToCycle=untilEconomicCycle(server,s);
        boolean npcWar=warActive(server,s,k);
        boolean playerWar=DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name);
        if(k.warWeariness==0)lines.add("RECOVERY CLOCK: Fully recovered (0/100); next economy cycle in "+duration(ticksToCycle));
        else if(!enabled||!k.ai)lines.add("RECOVERY CLOCK: Paused ("+(!enabled?"simulation disabled":"kingdom AI disabled")+"); current "+k.warWeariness+"/100");
        else if(edict(k,NpcEdicts.Policy.VETERANS_RELIEF)||edict(k,NpcEdicts.Policy.GARRISON_ROTATION))
            lines.add("RECOVERY CLOCK: Edict effects at next policy cycle; fatigue resets when completely at peace.");
        else if(npcWar||playerWar)lines.add("RECOVERY CLOCK: Not recovering while at war. " +
            "No passive wartime increase; recovery resumes at -4 per 30m after peace.");
        else{
            int cycles=(k.warWeariness+3)/4;
            long totalTicks=ticksToCycle+(long)(cycles-1)*36000;
            lines.add("RECOVERY CLOCK: -"+Math.min(4,k.warWeariness)+" in "+duration(ticksToCycle)+
                " (next 30m economy cycle); 0/100 in "+duration(totalTicks)+
                " if peace continues and no new losses ("+cycles+" recovery cycles).");
        }
        lines.add("@PROGRESS|Expansion pressure|"+k.expansionPressure+"|100|Higher pressure can drive military buildup when not at war; changes are event-driven, not a fixed next-cycle increment");
        for(Territory h:k.territories)if(!h.founderId.isBlank()&&!ancestral(k,h))
            lines.add("OCCUPIED HOLDING: "+h.name+" originally founded by "+h.founderName+
                (h.founderInferred?" (estimated from legacy records)":" (confirmed founder)")+
                "; the founding kingdom retains a diplomatic reclamation claim");
        for(Kingdom occupier:s.kingdoms.values())if(occupier!=k){
            List<String> lost=new ArrayList<>();
            for(Territory h:occupier.territories)if(ancestral(k,h))
                lost.add(h.name+(h.founderInferred?" [legacy estimate]":""));
            if(!lost.isEmpty())lines.add("ANCESTRAL CLAIM vs "+occupier.name+": "+
                lost.size()+" founding holding(s) occupied: "+String.join(", ",lost)+
                "; contributes up to -"+Math.min(6,lost.size()*2)+
                " relations / 30m (bilateral grievance capped at -6); war still requires readiness and truce expiry");
        }
        if(!k.opportunityTarget.isBlank())lines.add("OPPORTUNITY: "+k.opportunityTarget+
            " has an accessible weak holding ("+k.opportunityStrength+
            " free soldiers above the estimated attack requirement after other-front reserves)");
        if(!wars.isEmpty()&&!k.campaignObjectives.isEmpty()){
            lines.add("ACTIVE CAMPAIGNS: "+k.campaignObjectives.size());
            for(CampaignObjective operation:k.campaignObjectives.values()){
                int committed=0;
                for(NpcPatrol p:k.patrols)if(operation.key.equals(p.objectiveKey))committed+=Math.max(0,p.strength);
                lines.add("WAR AIM: "+operation.key+" | "+committed+"/"+operation.required+" assigned troops");
            }
        }
        if(!border.isEmpty())lines.add("Disputed neighbours (within 1,024 blocks): "+String.join(", ",border));
        if(!wars.isEmpty()){
            // Use the same conditions as diplomaticCycle, not a generic description
            // of peace mechanics. The status is an assessment, not a promise.
            for(Kingdom other:s.kingdoms.values())if(other!=k&&enemies(server,k,other)){
                int own=mobileStrength(k),enemy=mobileStrength(other);
                int fatigue=Math.max(k.warWeariness,other.warWeariness);
                boolean stalemate=own*3>=enemy*2&&enemy*3>=own*2;
                boolean desperate=k.warWeariness>=Math.min(99,Math.max(50,80+pref(k,"peace")))
                    ||other.warWeariness>=Math.min(99,Math.max(50,80+pref(other,"peace")));
                boolean bothTired=k.warWeariness>=55+pref(k,"peace")&&other.warWeariness>=40+pref(other,"peace")
                    ||other.warWeariness>=55+pref(other,"peace")&&k.warWeariness>=40+pref(k,"peace");
                boolean losingSide=k.warWeariness>=65+pref(k,"peace")&&own*3<enemy*2
                    ||other.warWeariness>=65+pref(other,"peace")&&enemy*3<own*2;
                boolean eligible=(stalemate&&bothTired)||desperate||(losingSide&&fatigue>=75);
                int netA=holdingIncome(k)+activeTradeIncome(s,k)
                    -netEconomicUpkeep(k)-foreignUpkeep(s,k)-edictUpkeep(k);
                int netB=holdingIncome(other)+activeTradeIncome(s,other)
                    -netEconomicUpkeep(other)-foreignUpkeep(s,other)-edictUpkeep(other);
                boolean strained=netA<0||netB<0||k.treasury<200||other.treasury<200;
                int deadlock=k.peaceProgress.getOrDefault(other.name.toLowerCase(Locale.ROOT),0);
                int requiredCycles=deadlockPeaceCycles(k,other,strained);
                boolean noConquest=warDeadlocked(server,s,k,other);
                lines.add("PEACE OUTLOOK vs "+other.name+": "+
                    (eligible?"fatigue peace eligible":noConquest&&deadlock>=requiredCycles?
                        "strategic peace eligible":noConquest?"no viable conquest; deadlock "+deadlock+
                        "/"+requiredCycles+" diplomatic cycles":"conquest remains viable; deadlock resets")+
                    " | net "+signed(netA)+"/"+signed(netB)+" emeralds / 30m"+
                    " | mobile "+own+":"+enemy+" | fatigue "+k.warWeariness+":"+other.warWeariness);
                if(ancestralHoldingsIn(k,other)>0)lines.add("PEACE CONSEQUENCE: " +
                    ancestralHoldingsIn(k,other)+" founding holding(s) remain occupied by "+
                    other.name+" after a treaty; reclamation pressure resumes when truce expires");
            }
        }else if(k.blockedExpansionCycles>=3){
            lines.add("TERRITORIAL PRESSURE: expansion repeatedly blocked ("+k.blockedExpansionCycles+" searches)");
            lines.add(k.pressureTarget.isBlank()?"No neighbouring kingdom selected as pressure target":
                "Pressure target: "+k.pressureTarget+"; build forces before escalation");
        }
        for(Kingdom other:s.kingdoms.values())if(other!=k&&other.ai&&!other.territories.isEmpty()
            &&!enemies(server,k,other)){
            String own="npc:"+k.name.toLowerCase(Locale.ROOT),rival="npc:"+other.name.toLowerCase(Locale.ROOT);
            int relations=DiplomacyManager.score(server,own,rival);
            BorderWarReadiness ours=borderWarReadiness(server,s,k,other,relations);
            if(ours.nearestHoldDistance()<0||ours.nearestHoldDistance()>1536)continue;
            if(relations>-10&&!territorialGrievance(k,ours.opportunity())
                &&ancestralHoldingsIn(k,other)==0)continue;
            BorderWarReadiness theirs=borderWarReadiness(server,s,other,k,relations);
            String outcome=ours.ready()?"READY to declare at next diplomatic cycle":
                "BLOCKED: "+ours.reason();
            String rivalOutcome=theirs.ready()?"rival also ready":"rival blocked: "+theirs.reason();
            lines.add("WAR OUTLOOK vs "+other.name+": "+outcome+"; "+rivalOutcome+
                "; relations "+relations+" (needs "+ours.threshold()+")"+
                "; mobile "+ours.force()+":"+ours.enemyForce()+
                "; existing wars "+ours.fronts()+", reserved "+ours.reserve()+
                "; next review in "+duration(ticksToCycle));
            WarOpportunity target=ours.opportunity();
            if(target!=null)lines.add("CONQUEST WINDOW vs "+other.name+" / "+target.holding().name+
                ": distance "+target.borderDistance()+" blocks; local force "+target.attackers()+
                ", available after other fronts "+target.freeAttackers()+
                ", needed "+target.required()+"; holding defenders "+target.immediateDefense()+
                ", reinforcements "+target.reserveDefense()+
                "; score "+target.score()+" (needs "+minimumOpportunityScore(k)+")"+
                (target.encroaching()?"; close to our holdings":"")+
                (target.exposed()?"; lightly defended":"")+
                (target.occupiedAncestral()>0?"; ancestral holds occupied "+target.occupiedAncestral()+
                    ", reclaim score "+signed(target.reclaimBonus()):"")+
                (target.ancestralTarget()?"; RECLAIM founding hold "+
                    (target.holding().founderInferred?"(legacy attribution)":"(confirmed founder)"):""));
        }
        for(Kingdom other:s.kingdoms.values())if(other!=k&&DiplomacyManager.hasPeaceTreaty(server,
            "npc:"+k.name.toLowerCase(Locale.ROOT),"npc:"+other.name.toLowerCase(Locale.ROOT))){
            long remaining=DiplomacyManager.truceRemaining(server,"npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT));
            lines.add("PEACE TREATY: "+other.name+(remaining>0?
                "; truce "+duration(remaining)+" remaining":
                "; truce expired; treaty stays in force until war is explicitly declared"));
        }
        if(!k.ai)lines.add("AI PAUSED: diplomatic and strategic plans will not advance normally");
        return lines;
    }
    /** Personality reasoning first, followed by primary and secondary type effects. */
    private static List<String> identityDetails(Kingdom k){
        return KingdomIdentity.profile(k.primaryType,k.secondaryType,k.personality);
    }
    /** Show only useful *live* mechanical consequences, not duplicated economy totals or zero-effect rules. */
    private static List<String> identityEffects(Kingdom k){
        List<String> lines=new ArrayList<>();
        int companyCost=cost(50,k,"recruit"),soldierCost=cost(5,k,"recruit");
        if(companyCost!=50||soldierCost!=5)
            lines.add("Recruitment: regiment 50 -> "+companyCost+" emeralds; replacement soldier 5 -> "+soldierCost+" emeralds");
        int defense=companyRoll(k,false),offense=companyRoll(k,true),garrison=mod(k,"garrison");
        if(defense!=0||offense!=0||garrison!=0)
            lines.add("Combat: regiment defense "+signed(defense)+", offense "+signed(offense)+
                ", garrison "+signed(garrison)+" (flat 1d20 modifiers)");
        int movement=percent(24,mod(k,"speed"));
        if(movement!=24)lines.add("Movement: "+movement+" blocks per virtual step (base 24)");
        int fatigue=100+mod(k,"fatigue");
        int companyCount=activeCompanyCount(k),holdingCount=k.territories.size();
        lines.add("War weariness: primary + secondary modifier "+signed(mod(k,"fatigue"))+"%; " +
            "each loss is "+fatigue+"% of the size-adjusted base (25 / regiments; 45 / holdings). " +
            "Next regiment loss: "+(companyCount>0?nextWearinessLoss(k,companyLossWeariness(companyCount)):"none")+
            "; next holding loss: "+(holdingCount>1?nextWearinessLoss(k,holdingLossWeariness(holdingCount)):"capital protected")+".");
        int reclaimModifier=mod(k,"reclaim")+pref(k,"reclaim");
        if(reclaimModifier!=0)lines.add("Reclamation priority: "+signed(reclaimModifier)+
            "% to ancestral-holding conquest score (base +18 for the target and +8 per occupied founding holding, capped at +40 across holdings)");
        int loot=mod(k,"loot");
        if(loot!=0)lines.add("Victory rewards: "+signed(loot)+"% from regiment wins and holding captures");
        int upgrade=mod(k,"upgrade");
        if(upgrade!=0)lines.add("Holding upgrades: "+signed(upgrade)+"% emerald cost");
        int trade=mod(k,"trade");
        if(trade!=0)lines.add("Trade routes: "+signed(trade)+"% emerald payout");
        int income=mod(k,"income"),upkeep=mod(k,"upkeep");
        if(income!=0||upkeep!=0)
            lines.add("Economy modifiers: holding income "+signed(income)+"%, upkeep "+signed(upkeep)+"% (totals on Economy tab)");
        return lines;
    }
    private static String signed(int n){return n>0?"+"+n:String.valueOf(n);}
    private static int desiredPeacetimeCompanies(Kingdom k){
        return Math.min(companyCap(k),Math.max(1,percent(Math.max(1,(k.territories.size()+1)/2),pref(k,"army"))));
    }
    private static String cultureLabel(String id){
        StringBuilder b=new StringBuilder();
        for(String part:id.replace('_',' ').split(" "))if(!part.isEmpty()){
            if(!b.isEmpty())b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }
    private static List<String> identitySummary(Kingdom k){
        return List.of("Visual culture: "+cultureLabel(k.culture),
            "Personality: "+KingdomIdentity.get(KingdomIdentity.PERSONALITY,k.personality).name(),
            "Primary type: "+KingdomIdentity.get(KingdomIdentity.PRIMARY,k.primaryType).name(),
            "Secondary type: "+KingdomIdentity.get(KingdomIdentity.SECONDARY,k.secondaryType).name());
    }
    private static List<String> adminIdentityWithDistinctions(Kingdom k,Map<String,List<String>> all){
        List<String> lines=new ArrayList<>(identitySummary(k));
        for(String text:KingdomDistinctions.forKingdom(all,"npc:"+k.name.toLowerCase(Locale.ROOT))){
            if(text.startsWith("No current distinction"))continue;
            lines.add("Distinction: "+text);
            if(lines.size()>=8)break;
        }
        return lines;
    }
    private static int foreignUpkeep(State s,Kingdom k){
        int total=0;
        for(ForeignCommitment c:s.foreignPolicies.values())if(c.owner.equalsIgnoreCase(k.name))total+=c.action.upkeep;
        for(ForeignTreaty t:s.foreignTreaties.values())if(t.first.equalsIgnoreCase(k.name)||t.second.equalsIgnoreCase(k.name))
            total+=t.kind.upkeep;
        return total;
    }
    private static int activeTradeIncome(State s,Kingdom k){
        int total=0;
        for(TradeRoute r:s.tradeRoutes.values())
            if((r.first.equalsIgnoreCase(k.name)||r.second.equalsIgnoreCase(k.name))
                &&!s.disruptedTradeUntil.containsKey(r.first+"|"+r.second)
                &&!s.disruptedTradeUntil.containsKey(r.second+"|"+r.first)){
                Kingdom other=s.kingdoms.get((r.first.equalsIgnoreCase(k.name)?r.second:r.first).toLowerCase(Locale.ROOT));
                if(other==null)continue;
                int ours=tradeProfit(k,other.name,r.lastProfit),theirs=tradeProfit(other,k.name,r.lastProfit);
                ForeignCommitment ownTariff=foreign(s,k,other),theirTariff=foreign(s,other,k);
                if(ownTariff!=null&&ownTariff.action==ForeignAction.TARIFF){int duty=ForeignPolicyMath.tariffTransfer(theirs);ours+=duty;theirs-=duty;}
                if(theirTariff!=null&&theirTariff.action==ForeignAction.TARIFF)ours-=ForeignPolicyMath.tariffTransfer(ours);
                total+=TradeRouteEconomics.net(ours);
            }
        return total;
    }
    static AdminSnapshotPayload adminSnapshot(MinecraftServer server){
        Map<String,List<String>> distinctions=KingdomDistinctions.titles(server);
        List<AdminSnapshotPayload.KingdomView> views=new ArrayList<>();
        for(Kingdom k:state(server).kingdoms.values()){
            int income=holdingIncome(k);
            int soldiers=0,garrison=0;for(NpcPatrol pat:k.patrols)soldiers+=pat.strength;
            for(Territory t:k.territories)garrison+=t.garrisonSoldiers;
            int count=k.patrols.size(),holdings=k.territories.size();
            int upkeep=netEconomicUpkeep(k)+foreignUpkeep(state(server),k)+edictUpkeep(k);
            int netIncome=income+activeTradeIncome(state(server),k)-upkeep;
            List<AdminSnapshotPayload.RelationView> relations=new ArrayList<>();
            for(Kingdom other:state(server).kingdoms.values())if(other!=k){
                int score=DiplomacyManager.score(server,"npc:"+k.name.toLowerCase(Locale.ROOT),
                    "npc:"+other.name.toLowerCase(Locale.ROOT));
                relations.add(new AdminSnapshotPayload.RelationView(other.name,score,
                    k.recentRelationChanges.getOrDefault(other.name.toLowerCase(Locale.ROOT),0)));
            }
            relations.sort(Comparator.comparingInt(AdminSnapshotPayload.RelationView::score)
                .thenComparing(AdminSnapshotPayload.RelationView::name));
            int power=soldiers*5+garrison*2+holdings*25+Math.max(0,income-upkeep)*2+k.treasury/20;
            List<String> garrisons=new ArrayList<>();
            for(ConstructionSite site:k.constructionSites)garrisons.add(site.name+
                " [UNCLAIMED CONSTRUCTION "+site.completionPercent(simulationNow(server))+
                "%, 0 garrison] "+site.status+
                " ("+site.x+", "+site.z+")");
            for(Territory t:k.territories)garrisons.add(t.name+"  "+t.sizeChunks+"x"+t.sizeChunks+"  Garrison Lv"+t.garrisonLevel+" ("+t.garrisonSoldiers+"/"+(garrisonCapacity(t))+")  Fort +"+fortificationBonus(t)+"  Deploy "+t.active+"/"+localDeploymentCap(t)+"  Global cap +"+localDeploymentCap(t));
            views.add(new AdminSnapshotPayload.KingdomView(k.name,k.treasury,k.growthProgress,income,upkeep,netIncome,holdings,count,companyCap(k),garrison,power,k.ai,
                DiplomacyManager.presentLines(server,economyObjectives(server,state(server),k,income,upkeep)),
                DiplomacyManager.presentLines(server,militaryObjectives(server,state(server),k)),DiplomacyManager.presentLines(server,politicsObjectives(server,state(server),k)),
                DiplomacyManager.presentLines(server,k.economyHistory),DiplomacyManager.presentLines(server,k.militaryHistory),DiplomacyManager.presentLines(server,k.politicsHistory),garrisons,
                adminIdentityWithDistinctions(k,distinctions),identityDetails(k),identityEffects(k),relations,k.cycleTrends));
        }
        return new AdminSnapshotPayload(views,enabled);
    }
    private static String nextKind(KingdomIdentity.Kind[] pool,String current){
        for(int i=0;i<pool.length;i++)if(pool[i].id().equals(current))return pool[(i+1)%pool.length].id();
        return pool[0].id();
    }
    static void adminAction(ServerPlayer player,AdminActionPayload payload){
        adminAction(player,payload,true);
    }
    /** Web admin actions must not force open the legacy native AdminScreen. */
    static void adminWebAction(ServerPlayer player,AdminActionPayload payload){
        adminAction(player,payload,false);
    }
    private static void adminAction(ServerPlayer player,AdminActionPayload payload,boolean reopen){
        if(!player.hasPermissions(2))return;
        String action=payload.action();
        if(action.equals("close")){adminViewers.remove(player.getUUID());adminSnapshotHashes.remove(player.getUUID());return;}
        if(action.startsWith("cmd:")){adminCommand(player,action.substring(4),payload.kingdom(),payload.argument());if(reopen)openAdmin(player);return;}
        if(action.equals("refresh")){if(reopen)openAdmin(player);return;}
        if(action.equals("debug_record_start")){player.sendSystemMessage(Component.literal(KingdomSimulationDebugger.start(player.server,state(player.server))));if(reopen)openAdmin(player);return;}
        if(action.equals("debug_record_stop")){player.sendSystemMessage(Component.literal(KingdomSimulationDebugger.stop(player.server,state(player.server))));if(reopen)openAdmin(player);return;}
        if(action.equals("debug_dump")){player.sendSystemMessage(Component.literal(KingdomSimulationDebugger.dump(player.server,state(player.server))));if(reopen)openAdmin(player);return;}
        if(action.equals("debug_audit_mode")){
            player.sendSystemMessage(Component.literal(KingdomSimulationDebugger.cycleRecordingLevel()));
            if(reopen)openAdmin(player);return;
        }
        if(action.equals("debug_sim_start")){
            int cycles;
            try{cycles=Integer.parseInt(payload.argument().trim());}catch(NumberFormatException ex){cycles=30;}
            player.sendSystemMessage(Component.literal(startFastForward(player.server,cycles)));if(reopen)openAdmin(player);return;
        }
        if(action.equals("debug_sim_cancel")){player.sendSystemMessage(Component.literal(stopFastForward(player.server,false)));if(reopen)openAdmin(player);return;}
        if(action.equals("debug_sim_status")){
            FastForward f=fastForward;
            player.sendSystemMessage(Component.literal(f==null?"No fast-forward running.":
                "Virtual cycle "+((f.virtualTick-f.initialVirtualTick)/36000)+"/"+(f.cycles==0?"unlimited":f.cycles)+
                ", movement steps "+f.completedMovementSteps+", virtual elapsed ticks "+(f.virtualTick-f.initialVirtualTick)));
            if(reopen)openAdmin(player);return;
        }
        if(action.equals("simulation")){enabled=!enabled;if(reopen)openAdmin(player);return;}
        if(action.equals("quickstart")){
            CommandSourceStack source=player.createCommandSourceStack();
            safe(source,()->quickstart(source));
            if(reopen)openAdmin(player);return;
        }
        Kingdom k=state(player.server).kingdoms.get(payload.kingdom().toLowerCase(Locale.ROOT));
        if(k==null)return;
        if(action.equals("cycle_primary")){
            k.primaryType=nextKind(KingdomIdentity.PRIMARY,k.primaryType);
            record(k,"POLITICS ADMIN IDENTITY: primary type changed to "+k.primaryType);
        }else if(action.equals("cycle_secondary")){
            k.secondaryType=nextKind(KingdomIdentity.SECONDARY,k.secondaryType);
            record(k,"POLITICS ADMIN IDENTITY: secondary type changed to "+k.secondaryType);
        }else if(action.equals("cycle_personality")){
            k.personality=nextKind(KingdomIdentity.PERSONALITY,k.personality);
            record(k,"POLITICS ADMIN IDENTITY: personality changed to "+k.personality);
        }else if(action.equals("toggle_ai")){k.ai=!k.ai;record(k,"Admin "+(k.ai?"enabled":"paused")+" AI");}
        else if(action.equals("force_cycle")){
            player.sendSystemMessage(Component.literal(advanceAdminEconomicCycle(player.server)));
        }
        else if(action.equals("upgrade_holding")){
            CommandSourceStack source=player.createCommandSourceStack();
            safe(source,()->upgradeHoldingStep(source,k.name,payload.index()));
        }
        else if(action.equals("upgrade_garrison")){
            int index=payload.index();if(index>=0&&index<k.territories.size()){
                Territory t=k.territories.get(index);int cost=cost(t.garrisonLevel*100,k,"upgrade");
                if(t.garrisonLevel<5&&k.treasury>=cost){k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury - (cost)),"NpcKingdomManager.java:8195");t.garrisonLevel++;record(k,"Admin upgraded "+t.name+" to garrison level "+t.garrisonLevel+" for "+cost+" emeralds");}
            }
        }
        state(player.server).setDirty();if(reopen)openAdmin(player);
    }
    private static void adminCommand(ServerPlayer player,String action,String kingdom,String input){
        // Never accept arbitrary command strings from clients. All actions are server-side allowlisted.
        String arg=input.trim();
        if(arg.length()>80||arg.contains("\n")||arg.contains("\r"))return;
        String claim=arg.replaceAll("[^A-Za-z0-9_ -]","").trim();
        String username=arg.matches("[A-Za-z0-9_]{1,16}")?arg:"";
        String selected=kingdom.matches("[A-Za-z0-9_-]{1,64}")?kingdom:"";
        String cmd=switch(action){
            case "Kingdom info" -> "npckingdom info "+selected;
            case "Kingdom debug" -> "npckingdom debug "+selected;
            case "Expand outpost" -> "npckingdom expand "+selected;
            case "List patrols" -> "npckingdom patrols "+selected;
            case "Deploy patrol" -> "npckingdom patrol deploy "+selected+" 0";
            case "Recall patrol" -> "npckingdom patrol recall "+selected+" 0";
            case "Destroy patrol" -> "npckingdom patrol destroy "+selected+" 0";
            case "Add 100 emeralds" -> "npckingdom treasury add "+selected+" 100";
            case "Remove 100 emeralds" -> "npckingdom treasury add "+selected+" -100";
            case "Set growth 30" -> "npckingdom growth set "+selected+" 30";
            case "AI on" -> "npckingdom ai "+selected+" on";
            case "AI off" -> "npckingdom ai "+selected+" off";
            case "Skirmishes on" -> "npckingdom skirmishes on";
            case "Skirmishes off" -> "npckingdom skirmishes off";
            case "Teleport to claim" -> claim.isEmpty()?"":"bannerclaim teleport "+claim;
            case "End siege" -> claim.isEmpty()?"":"bannerclaim endsiege "+claim;
            case "Reset claim cooldown" -> claim.isEmpty()?"":"bannerclaim resetcooldown claim "+claim;
            case "Reset player cooldown" -> username.isEmpty()?"":"bannerclaim resetcooldown "+username;
            case "Test mode fast" -> "bannerclaim testmode";
            case "Test mode normal" -> "bannerclaim testmode normal";
            case "Test mode off" -> "bannerclaim testmode off";
            case "POI outputs" -> "bannerclaim adminpoi listoutput";
            default -> "";
        };
        if(!cmd.isEmpty()&&!cmd.endsWith(" "))player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(),cmd);
    }
    static int economy(CommandSourceStack src,String name,int delta){
        Kingdom k=kingdom(src,name);k.treasury=KingdomSimulationDebugger.emeraldChange(k,(Math.max(0,Math.min(1000000,k.treasury+delta))),"NpcKingdomManager.java:8235");state(src.getServer()).setDirty();return reply(src,k.name+" treasury: "+k.treasury);
    }
    static int growth(CommandSourceStack src,String name,int amount){
        Kingdom k=kingdom(src,name);k.growthProgress=Math.max(0,Math.min(100000,amount));k.growthMilli=0;state(src.getServer()).setDirty();return reply(src,k.name+" growth progress: "+k.growthProgress);
    }
    static int debug(CommandSourceStack src,String name){
        Kingdom k=kingdom(src,name);int pending=0,real=0,virtual=0,reserve=0,active=0;
        for(Territory t:k.territories){if(t.claimed)real++;else if(t.pending)pending++;else virtual++;reserve+=t.reserve;active+=t.active;}
        return reply(src,k.name+" | AI="+k.ai+" | treasury="+k.treasury+" | growth="+k.growthProgress+" | completed expansions="+k.expansionCount+" | holds="+real+" unclaimed construction sites="+k.constructionSites.size()+" | pending tower placement="+pending+" | reserve="+reserve+" active patrols="+active+" | moving patrol records="+k.patrols.size());
    }
    static int hostileConstructionCompaniesForPlayer(MinecraftServer server,UUID playerOwner,
            String dimension,int x,int z){
        int result=0;
        for(Kingdom k:state(server).kingdoms.values()){
            if(!DiplomacyManager.hostileOwners(server,playerOwner,ClaimEvents.npcOwnerId(k.name)))continue;
            for(NpcPatrol p:k.patrols)if(p.strength>0&&dimension.equals(p.dimension)
                &&distSq(p.x,p.z,x,z)<=160L*160L)result++;
        }
        return result;
    }
    static boolean nearConstructionSite(MinecraftServer server,String dimension,int x,int z){
        for(Kingdom k:state(server).kingdoms.values())for(ConstructionSite site:k.constructionSites)
            if(site.dimension.equals(dimension)&&Math.abs((site.x>>4)-(x>>4))<35
                &&Math.abs((site.z>>4)-(z>>4))<35)return true;
        return false;
    }
    static boolean activeConstructionSite(MinecraftServer server,String id){
        for(Kingdom k:state(server).kingdoms.values())for(ConstructionSite site:k.constructionSites)
            if(("npc:"+k.name.toLowerCase(Locale.ROOT)+"|"+site.dimension+"|"+site.x+"|"+site.z).equals(id))return true;
        return false;
    }
    static void addConstructionWorksites(MinecraftServer server,List<ConstructionCrew.Worksite> sites){
        for(Kingdom k:state(server).kingdoms.values())for(ConstructionSite site:k.constructionSites)
            sites.add(new ConstructionCrew.Worksite("npc:"+k.name.toLowerCase(Locale.ROOT)+"|"+
                site.dimension+"|"+site.x+"|"+site.z,site.dimension,site.x,site.z,k.name,null));
    }
    private static final int NPC_HOLDING_MIN_AXIS_SEPARATION_BLOCKS = 608;
    private static boolean siteSeparated(MinecraftServer server,String dimension,int x,int z,UUID owner){
        // New NPC holds require twice the previous 304-block axis separation.
        // Existing holds are never moved or removed for violating the new rule.
        for(Kingdom other:state(server).kingdoms.values())for(Territory t:other.territories){
            if(!t.dimension.equals(dimension))continue;
            long dx=(long)x-t.x,dz=(long)z-t.z;
            if(Math.abs(dx)<NPC_HOLDING_MIN_AXIS_SEPARATION_BLOCKS
                &&Math.abs(dz)<NPC_HOLDING_MIN_AXIS_SEPARATION_BLOCKS)return false;
        }
        // Unclaimed projects deliberately reserve no land against rival kingdoms.
        // If two projects overlap, the first completed claim wins the site.
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        ServerLevel level=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        return level!=null&&!PlayerHoldingConstruction.locationReserved(server,dimension,x,z)
            &&ClaimEvents.npcLocationSeparated(server,dimension,x,z,3)
            &&ClaimEvents.foundingInfluenceClear(level,owner,x,z,3);
    }
    static boolean foreignInfluence(MinecraftServer server,String dimension,UUID actor,
                                    int minX,int maxX,int minZ,int maxZ,boolean allowAllies){
        for(Kingdom k:state(server).kingdoms.values()){
            for(Territory t:k.territories){
                if(!t.claimed||!dimension.equals(t.dimension)||!HoldingInfrastructure.intersectsInfluence(
                    t.x,t.z,HoldingInfrastructure.influenceRadius(t.infrastructure),minX,maxX,minZ,maxZ))continue;
                if(!ClaimEvents.influenceAccess(server,actor,ClaimEvents.npcOwnerId(k.name),allowAllies))return true;
                break;
            }
        }
        return false;
    }
    static boolean playerLocationSeparated(MinecraftServer server,String dim,int x,int z,int size){
        int minX=(x>>4)-size/2,maxX=minX+size-1,minZ=(z>>4)-size/2,maxZ=minZ+size-1;
        for(Kingdom k:state(server).kingdoms.values())for(Territory t:k.territories){
            if(!t.dimension.equals(dim))continue;
            int tx=(t.x>>4)-1,tz=(t.z>>4)-1;
            if(minX<=tx+2+ClaimEvents.NEW_HOLDING_CLEARANCE_CHUNKS
                &&maxX>=tx-ClaimEvents.NEW_HOLDING_CLEARANCE_CHUNKS
                &&minZ<=tz+2+ClaimEvents.NEW_HOLDING_CLEARANCE_CHUNKS
                &&maxZ>=tz-ClaimEvents.NEW_HOLDING_CLEARANCE_CHUNKS)return false;
        }
        return true;
    }
    /** Read-only holding details for the existing map snapshot; no chunk/entity lookups. */
    /** Public, observable kingdom standings. Derived from actual saved
     * economy/rosters, not inferred from descriptions or random snapshots. */
    static java.util.List<java.util.Map<String,Object>> publicStandings(MinecraftServer server){
        State state=state(server);
        java.util.List<java.util.Map<String,Object>> entries=new java.util.ArrayList<>();
        for(Kingdom k:state.kingdoms.values()){
            java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();
            row.put("name",k.name);row.put("type","NPC kingdom");
            row.put("holdings",(int)k.territories.stream().filter(t->t.claimed).count());
            row.put("field",mobileStrength(k));
            row.put("regiments",activeCompanies(k));
            row.put("garrison",k.territories.stream().filter(t->t.claimed).mapToInt(t->t.garrisonSoldiers).sum());
            row.put("treasury",k.treasury);
            row.put("grossIncome",holdingIncome(k)+activeTradeIncome(state,k));
            row.put("upkeep",netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k));
            row.put("netIncome",(int)row.get("grossIncome")-(int)row.get("upkeep"));
            row.put("development",k.territories.stream().filter(t->t.claimed).mapToInt(t->t.sizeChunks-3).sum());
            row.put("infrastructure",k.territories.stream().filter(t->t.claimed).mapToInt(t->t.infrastructure.buildings().size()).sum());
            row.put("trading",activeTradePartners(state,k));
            row.put("wars",(int)state.kingdoms.values().stream().filter(other->other!=k&&
                DiplomacyManager.isAtWar(server,"npc:"+k.name.toLowerCase(java.util.Locale.ROOT),
                    "npc:"+other.name.toLowerCase(java.util.Locale.ROOT))).count());
            entries.add(row);
        }
        return entries;
    }

    static String mapHoldingInfo(MinecraftServer server,String dimension,int x,int z){
        for(Kingdom k:state(server).kingdoms.values())for(Territory t:k.territories)
            if(t.claimed&&t.dimension.equals(dimension)&&t.x==x&&t.z==z)
                return "Hold Lv"+Math.max(1,t.sizeChunks-2)+"  Garrison Lv"+t.garrisonLevel+
                    " ("+t.garrisonSoldiers+"/"+(garrisonCapacity(t))+")"+
                    (t.infrastructure.buildings().isEmpty()?"":" | "+t.infrastructure.summary());
        return "";
    }
    /** Expose pending claims on Xaero's map before their physical chunks exist. */
    static void addPendingMapClaims(MinecraftServer server,ServerPlayer viewer,
            java.util.List<HoldingMapVisibility.Observer> observers,boolean reveal,
            java.util.List<ClaimMapSyncPayload.MapClaim> claims){
        HoldingDiscoveryData known=HoldingDiscoveryData.get(server);
        for(Kingdom k:state(server).kingdoms.values())for(Territory t:k.territories){
            if(!t.pending||t.claimed)continue;
            if(!reveal && !known.knowsOrDetects(viewer.getUUID(),t.dimension,t.x,t.z,
                    HoldingMapVisibility.detects(observers,t.dimension,t.x,t.z))) continue;
            int minX=(t.x>>4)-1,minZ=(t.z>>4)-1;
            claims.add(new ClaimMapSyncPayload.MapClaim(t.dimension,t.name,minX,minX+2,minZ,minZ+2,
                false,"NPC Kingdom: "+k.name,"",false,"",-1L,"Pending construction",t.x,t.y,t.z,false,""));
        }
    }
    /** Virtual protection is immediate; stone tower and white core banner are deferred until
     * every tower-footprint chunk is already loaded. Refresh owner banners after conquest. */
    private static int constructionWorkCursor=0;
    /** Spread construction work over normal server ticks rather than placing
     * thousands of NBT blocks when a player loads the footprint. Only one
     * naturally loaded site receives up to 128 edits every other tick.
     * Cleanup takes priority so completed towers receive correct terrain
     * restoration snapshots. */
    private static void advancePhysicalConstruction(MinecraftServer server,State s){
        if(!s.retiredConstruction.isEmpty()){
            int count=s.retiredConstruction.size();
            int start=Math.floorMod(constructionWorkCursor,count);
            for(int offset=0;offset<count;offset++){
                int index=(start+offset)%count;
                ConstructionSite site=s.retiredConstruction.get(index);
                ResourceLocation dimension=ResourceLocation.tryParse(site.dimension);
                if(dimension==null)continue;
                ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
                if(level==null||!NpcHoldTower.constructionFootprintLoaded(level,site))continue;
                boolean complete=NpcHoldTower.revertConstruction(level,site,128);
                if(site.cleanupDirty){s.setDirty();site.cleanupDirty=false;}
                if(complete){s.retiredConstruction.remove(index);s.setDirty();}
                constructionWorkCursor=index+1;
                return;
            }
        }
        List<ConstructionSite> active=new ArrayList<>();
        for(Kingdom k:s.kingdoms.values())active.addAll(k.constructionSites);
        int count=active.size();
        if(count==0)return;
        int start=Math.floorMod(constructionWorkCursor,count);
        for(int offset=0;offset<count;offset++){
            int index=(start+offset)%count;
            ConstructionSite site=active.get(index);
            int stage=HoldingConstructionMath.visualStage(simulationNow(server),site.startedAt,site.readyAt);
            if(stage<=site.appliedStage)continue;
            boolean pendingCleanup=false;
            for(ConstructionSite retired:s.retiredConstruction)if(retired.dimension.equals(site.dimension)
                &&retired.x==site.x&&retired.z==site.z){pendingCleanup=true;break;}
            if(pendingCleanup)continue;
            ResourceLocation dimension=ResourceLocation.tryParse(site.dimension);
            if(dimension==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
            if(level==null||!NpcHoldTower.constructionFootprintLoaded(level,site))continue;
            if(NpcHoldTower.reconcileConstruction(level,site,simulationNow(server),128))s.setDirty();
            constructionWorkCursor=index+1;
            return;
        }
    }

    private static void materializeLoaded(MinecraftServer server,State s){
        for(Iterator<RetiredHold> it=s.retiredHolds.iterator();it.hasNext();){
            RetiredHold retired=it.next();Territory old=retired.territory;
            ResourceLocation dim=ResourceLocation.tryParse(old.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null||!NpcHoldTower.remove(level,old))continue;
            if(old.y!=0&&level.hasChunk(old.x>>4,old.z>>4)){
                BlockPos core=new BlockPos(old.x,old.y,old.z);
                if(level.getBlockState(core).is(net.minecraft.world.level.block.Blocks.WHITE_BANNER))
                    level.setBlock(core,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            }
            it.remove();s.setDirty();
        }
        int checks=0;
        for(Kingdom k:s.kingdoms.values())for(Territory t:k.territories){
            if(++checks>256)return;
            // A finished holding can retain unfinished geometry from its site.
            // Ensure the precise pre-construction terrain is restored before
            // letting the normal full tower builder capture its before-snapshot.
            boolean pendingCleanup=false;
            for(ConstructionSite abandoned:s.retiredConstruction)if(
                abandoned.dimension.equals(t.dimension)&&abandoned.x==t.x&&abandoned.z==t.z){
                pendingCleanup=true;break;
            }
            if(pendingCleanup)continue;
            ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
            if(dim==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(level==null)continue;
            // Existing saves may contain planned-but-unregistered legacy territories.
            if(t.pending && !t.claimed){
                if(!siteSeparatedExcludingSelf(server,k,t))continue;
                if(!ClaimEvents.registerNpcHolding(server,t.dimension,t.x,t.z,k.name,t.name,3))continue;
                t.claimed=true;s.setDirty();
            }
            if(!t.claimed){
                if(t.towerPlaced && NpcHoldTower.remove(level,t))s.setDirty();
                continue;
            }
            // Reconcile missing saved claims even before terrain is physically generated.
            // Older versions deleted the Y=0 virtual core when its chunk loaded.
            if(!ClaimEvents.ensureRegisteredNpcHolding(level,t.dimension,t.x,t.z,k.name,t.name,t.sizeChunks))continue;
            // Old buildings retain their original template until their snapshot has been
            // restored. Never overwrite towerTemplate before remove(): its volume matters.
            String desired=NpcHoldTower.desiredTemplate(k,t);
            if(desired.isEmpty())continue; // Unassigned legacy kingdom: preserve its hold.
            boolean replaced=false;
            if(t.towerPlaced && !desired.equals(t.towerTemplate)){
                if(!NpcHoldTower.replace(level,t,k.name,desired))continue;
                replaced=true;s.setDirty();
            }
            if(!t.towerPlaced && !desired.equals(t.towerTemplate)){
                t.towerTemplate=desired;s.setDirty();
            }
            if(!NpcHoldTower.footprintLoaded(level,t))continue;
            if(t.towerPlaced && t.towerBuildRevision<NpcHoldTower.REVISION){
                if(!NpcHoldTower.repair(level,t,k.name))continue;
                s.setDirty();
            }
            // Template reconciliation is handled above. Do not repeat it here:
            // repeating it shadowed 'desired' and referenced an unavailable command source.
            boolean justBuilt=replaced;
            if(!t.towerPlaced){
                if(!NpcHoldTower.build(level,t,k.name))continue;
                s.setDirty();justBuilt=true;
            }
            NpcHoldTower.refreshBanners(level,t,k.name);
            // A tower is not a completed physical holding until the white core exists.
            // Check on every loaded cycle, even for previously completed holdings: this
            // repairs older saves that had a tower but no banner or stale claim Y.
            if(!NpcHoldTower.ensureClaimBanner(level,t))continue;
            BlockPos core=NpcHoldTower.findClaimBanner(level,t);
            if(core!=null && ClaimEvents.placeRegisteredNpcBannerAt(level,t.dimension,t.x,t.z,k.name,t.name,core)){
                if(t.y!=core.getY() || t.pending){
                    t.y=core.getY();t.pending=false;s.setDirty();
                }
                // Limit expensive full-schematic placements to one holding per cycle.
                if(justBuilt)return;
            } else if(!t.pending){
                t.pending=true;s.setDirty();
                BannerClaim.LOGGER.warn("NPC hold {} has a tower but its white core banner could not be placed at {}",t.name,core);
            }
        }
    }
    private static boolean siteSeparatedExcludingSelf(MinecraftServer server,Kingdom owner,Territory current){
        // Only used to restore older pending/unregistered holdings. Do not strand their
        // saved coordinates merely because new founding distances were doubled.
        for(Kingdom k:state(server).kingdoms.values())for(Territory t:k.territories){
            if(t==current||!t.dimension.equals(current.dimension))continue;
            if(Math.abs((long)t.x-current.x)<304
                &&Math.abs((long)t.z-current.z)<304)return false;
        }
        return ClaimEvents.npcLocationSeparatedLegacy(server,current.dimension,current.x,current.z,3);
    }
    static int relation(CommandSourceStack src,String name,String target,int value,boolean add){Kingdom k=kingdom(src,name);int old=k.relations.getOrDefault(target.toLowerCase(Locale.ROOT),0);int v=Math.max(-100,Math.min(100,add?old+value:value));k.relations.put(target.toLowerCase(Locale.ROOT),v);
        DiplomacyManager.setScore(src.getServer(),"npc:"+k.name.toLowerCase(Locale.ROOT),
            "npc:"+target.toLowerCase(Locale.ROOT),v);
        state(src.getServer()).setDirty();return reply(src,k.name+" -> "+target+": "+old+" to "+v);}
    /** Advance one settlement tier; uses the same claim-resize and rebuilding path as tier commands.
     * Admin operation intentionally has no emerald charge. */
    static int upgradeHoldingStep(CommandSourceStack src,String name,int index){
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        if(t.sizeChunks>=12)throw new IllegalArgumentException(t.name+" is already a 12x12 citadel");
        int next=t.sizeChunks+1;
        return setHoldingTier(src,name,index,next);
    }
    /** Admin-only accelerated tier progression for validating all four schematics. */
    static int setHoldingTier(CommandSourceStack src,String name,int index,int size){
        if(size<4||size>12)
            throw new IllegalArgumentException("Holding upgrades are incremental: 3x3 through 12x12");
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        if(!t.claimed||size<=t.sizeChunks)
            throw new IllegalArgumentException("Holding must be claimed and new tier must be larger");
        if(!ClaimEvents.resizeNpcHolding(src.getServer(),t.dimension,t.x,t.z,k.name,t.name,size))
            throw new IllegalArgumentException("Claim resize rejected (overlap or missing claim)");
        int old=t.sizeChunks;t.sizeChunks=size;
        if((old<6&&size>=6)||(old<9&&size>=9)||(old<12&&size>=12))t.pending=true;
        State s=state(src.getServer());s.setDirty();
        materializeLoaded(src.getServer(),s);
        return reply(src,"Upgraded "+t.name+" "+old+"x"+old+" -> "+size+"x"+size
            +"; "+k.culture+" structure will rebuild when all required chunks are loaded");
    }
    /** Read-only experimental layout grammar inspection. Does not change saved designs or place blocks. */
    static int layoutPreview(CommandSourceStack src,String name,int index,int requestedTier,String family){
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        int tier=requestedTier==0?(t.sizeChunks<6?1:t.sizeChunks<9?2:t.sizeChunks<12?3:4):requestedTier;
        long seed=HoldLayoutPlan.seed(k.culture,t.dimension,t.x,t.z,tier);
        HoldLayoutPlan.Plan plan;
        if(family.isEmpty())plan=HoldLayoutPlan.generate(k.culture,tier,seed);
        else plan=HoldLayoutPlan.generate(k.culture,tier,seed,HoldLayoutPlan.Family.valueOf(family.toUpperCase(Locale.ROOT)));
        reply(src,"Layout preview ONLY for "+t.name+": L"+tier+" "+plan.family()+" / "+k.culture+
            " | "+plan.size()+"x"+plan.size()+" planning envelope | "+plan.wards()+" ward(s) | "+
            plan.gates().size()+" gate(s) | "+plan.towers().size()+" tower anchors | "+plan.stairs().size()+" wall-stair reservations | seed "+Long.toUnsignedString(seed,16));
        reply(src,"Local coordinates: keep and building plots (roof envelopes): "+plan.plots().stream().map(p->
            p.role()+" "+p.bounds().w()+"x"+p.bounds().d()+" at "+p.bounds().x()+","+p.bounds().z()+" ("+p.floors()+" floor target)").collect(java.util.stream.Collectors.joining("; ")));
        return reply(src,"Prototype plan only; no blocks placed, no routes certified. Use Gradle previewHoldLayouts for diagrams.");
    }
    /** Read-only circulation lab. The reserved planar routes do not certify Minecraft movement. */
    static int circulationPreview(CommandSourceStack src,String name,int index,int requestedTier,String family){
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        int tier=requestedTier==0?(t.sizeChunks<6?1:t.sizeChunks<9?2:t.sizeChunks<12?3:4):requestedTier;
        long seed=HoldLayoutPlan.seed(k.culture,t.dimension,t.x,t.z,tier);
        HoldCirculationPlan.Plan plan=family.isEmpty()?HoldCirculationPlan.generate(k.culture,tier,seed):
            HoldCirculationPlan.generate(k.culture,tier,seed,HoldLayoutPlan.Family.valueOf(family.toUpperCase(Locale.ROOT)));
        var layout=plan.layout();
        reply(src,"Circulation preview ONLY: "+t.name+" | L"+tier+" "+layout.family()+" / "+k.culture+
            " | "+layout.size()+"x"+layout.size()+" | layout seed "+Long.toUnsignedString(layout.seed(),16)+
            (layout.seed()==seed?"":" (regenerated to fit corridors)"));
        reply(src,plan.links().size()+" connected route(s) | "+plan.main().cardinality()+" primary road cells (5 wide) | "+
            plan.secondary().cardinality()+" additional secondary path cells (3 wide) | "+plan.wallWalks().size()+
            " planned elevated wall-walk component(s) | "+layout.stairs().size()+" stair reservations");
        return reply(src,"All planned entries linked to the courtyard. No blocks placed; no physical stair or siege AI certification. Run previewHoldCirculation for diagrams.");
    }
    /** Read-only architecture and local biome material preview. */
    static int culturePreview(CommandSourceStack src,String name,int index){
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
        if(dim==null)throw new IllegalArgumentException("Invalid holding dimension");
        ServerLevel level=src.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)throw new IllegalArgumentException("Holding dimension unavailable");
        if(!level.hasChunk(t.x>>4,t.z>>4))return reply(src,"Load the holding center chunk for biome preview.");
        int tier=t.sizeChunks<6?1:t.sizeChunks<9?2:t.sizeChunks<12?3:4;
        long seed=HoldLayoutPlan.seed(k.culture,t.dimension,t.x,t.z,tier);
        int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,t.x,t.z);
        y=Math.max(level.getMinBuildHeight(),Math.min(level.getMaxBuildHeight()-1,y));
        var local=HoldBiomeMaterials.resolve(level,new BlockPos(t.x,y,t.z),seed);
        var style=HoldCulturalArchitecture.style(k.culture);
        reply(src,"Architecture preview ONLY: "+t.name+" | "+k.culture+" | "+style.roof()+", "+style.tower()+", "+style.crown()+", "+style.arch());
        reply(src,"Local biome: "+local.biome()+" | "+local.region()+" | base temperature "+local.temperature());
        return reply(src,"Palette: "+String.join(", ",local.palette().blocks())+" | no blocks placed or saved design changed.");
    }
    static int towerStatus(CommandSourceStack src,String name,int index,boolean attempt){
        Kingdom k=kingdom(src,name);Territory t=territory(k,index);
        ResourceLocation dim=ResourceLocation.tryParse(t.dimension);
        if(dim==null)throw new IllegalArgumentException("Invalid holding dimension");
        ServerLevel level=src.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        if(level==null)throw new IllegalArgumentException("Holding dimension is not available");
        if(attempt){
            if(!t.claimed)throw new IllegalArgumentException("This territory has no registered holding");
            if(!NpcHoldTower.footprintLoaded(level,t))
                return reply(src,"Outpost not loaded. "+NpcHoldTower.status(level,t));
            String desired=NpcHoldTower.desiredTemplate(k,t);
            if(desired.isEmpty())throw new IllegalArgumentException("No unique culture assigned to this kingdom");
            if(t.towerPlaced && !desired.equals(t.towerTemplate)){
                if(!NpcHoldTower.replace(level,t,k.name,desired))
                    return reply(src,"Replacement postponed; existing hold retained. Check latest.log for footprint, height or protected block reason.");
                state(src.getServer()).setDirty();
            }
            if(!t.towerPlaced)t.towerTemplate=desired;
            if(!t.towerPlaced){
                if(!NpcHoldTower.build(level,t,k.name))
                    return reply(src,"Outpost build FAILED. "+NpcHoldTower.status(level,t)+". Check latest.log for NPC outpost warnings");
                state(src.getServer()).setDirty();
            }
            if(t.towerPlaced&&!NpcHoldTower.repair(level,t,k.name))
                return reply(src,"Hold repair postponed. "+NpcHoldTower.status(level,t));
            NpcHoldTower.ensureClaimBanner(level,t);
            BlockPos core=NpcHoldTower.findClaimBanner(level,t);
            if(core!=null&&ClaimEvents.placeRegisteredNpcBannerAt(level,t.dimension,t.x,t.z,k.name,t.name,core)){
                t.y=core.getY();t.pending=false;state(src.getServer()).setDirty();
            }
        }
        return reply(src,t.name+": claimed="+t.claimed+" pending="+t.pending+" "+NpcHoldTower.status(level,t));
    }
    static int reserve(CommandSourceStack src,String name,int index,int amount,boolean add){Kingdom k=kingdom(src,name);Territory t=territory(k,index);t.reserve=Math.max(0,Math.min(t.capacity,add?t.reserve+amount:amount));state(src.getServer()).setDirty();return reply(src,t.name+" reserves: "+t.reserve);}
    static int deploy(CommandSourceStack src,String name,int index){Kingdom k=kingdom(src,name);Territory t=territory(k,index);if(t.active>=localDeploymentCap(t))throw new IllegalArgumentException("Holding at "+localDeploymentCap(t)+" regiment capacity");if(t.reserve<NPC_COMPANY_SOLDIERS)throw new IllegalArgumentException("Need "+NPC_COMPANY_SOLDIERS+" reserve strength");
        if(k.patrols.size()>=companyCap(k))throw new IllegalArgumentException("Kingdom global regiment cap reached");
        NpcPatrol p=createPatrol(k,index);if(p==null)throw new IllegalArgumentException("Regiment capacity unavailable");
        state(src.getServer()).setDirty();return reply(src,"Deployed "+p.id+" ["+p.composition+"] from "+t.name+"; reserve "+t.reserve);}
    static int loss(CommandSourceStack src,String name,int index){Kingdom k=kingdom(src,name);Territory t=territory(k,index);if(t.active==0)throw new IllegalArgumentException("No active patrol to destroy");NpcPatrol removed=null;for(NpcPatrol p:k.patrols)if(p.home==index){removed=p;break;}if(removed!=null){
            ResourceLocation dim=ResourceLocation.tryParse(removed.dimension);
            if(dim!=null){ServerLevel level=src.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));if(level!=null)virtualizePhysical(level,removed);}
            k.patrols.remove(removed);
        }t.active--;state(src.getServer()).setDirty();return reply(src,"Patrol destroyed; "+(removed==null?0:removed.strength)+" soldiers lost permanently. Active "+t.active+"/"+localDeploymentCap(t)+", reserve "+t.reserve);}
    static int recall(CommandSourceStack src,String name,int index){Kingdom k=kingdom(src,name);Territory t=territory(k,index);int returned=0;for(NpcPatrol patrol:k.patrols)if(patrol.home==index)returned+=Math.max(0,patrol.strength);t.reserve=Math.min(t.capacity,t.reserve+returned);t.active=0;
        for(NpcPatrol p:new ArrayList<>(k.patrols))if(p.home==index){
            ResourceLocation dim=ResourceLocation.tryParse(p.dimension);
            if(dim!=null){ServerLevel level=src.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));if(level!=null)virtualizePhysical(level,p);}
            k.patrols.remove(p);
        }
        state(src.getServer()).setDirty();return reply(src,"Recalled virtual patrols, returned "+returned+" strength");}
    static int tick(CommandSourceStack src,String name){Kingdom k=kingdom(src,name);return reply(src,"Simulated "+k.name+": "+simulateDecision(src.getServer(),k,true));}
    @SubscribeEvent public void commands(RegisterCommandsEvent e){var root=Commands.literal("npckingdom").requires(s->s.hasPermission(2));
      root.then(Commands.literal("create").then(Commands.argument("name",StringArgumentType.word()).executes(c->safe(c.getSource(),()->create(c.getSource(),str(c,"name"))))));
      root.then(Commands.literal("quickstart").executes(c->safe(c.getSource(),()->quickstart(c.getSource()))));
      root.then(Commands.literal("list").executes(c->reply(c.getSource(),"Kingdoms: "+state(c.getSource().getServer()).kingdoms.keySet())));
      root.then(Commands.literal("info").then(Commands.argument("name",StringArgumentType.word()).executes(c->safe(c.getSource(),()->show(c.getSource(),str(c,"name"))))));
      root.then(Commands.literal("delete").then(Commands.argument("name",StringArgumentType.word()).executes(c->safe(c.getSource(),()->{State s=state(c.getSource().getServer());Kingdom k=kingdom(c.getSource(),str(c,"name"));return deleteKingdom(c.getSource(),k.name);}))));
      root.then(Commands.literal("outpost").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("label",StringArgumentType.word()).executes(c->safe(c.getSource(),()->outpost(c.getSource(),str(c,"kingdom"),str(c,"label")))))));
      for(String action:new String[]{"towerstatus","towerbuild"})
        root.then(Commands.literal(action).then(Commands.argument("kingdom",StringArgumentType.word())
          .then(Commands.argument("territory",IntegerArgumentType.integer(0))
          .executes(c->safe(c.getSource(),()->towerStatus(c.getSource(),str(c,"kingdom"),num(c,"territory"),action.equals("towerbuild")))))));
      root.then(Commands.literal("layoutpreview").then(Commands.argument("kingdom",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
          .executes(c->safe(c.getSource(),()->layoutPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),0,"")))
          .then(Commands.argument("tier",IntegerArgumentType.integer(1,4))
            .executes(c->safe(c.getSource(),()->layoutPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"tier"),"")))
            .then(Commands.argument("family",StringArgumentType.word())
              .executes(c->safe(c.getSource(),()->layoutPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"tier"),str(c,"family")))))))));
      root.then(Commands.literal("circulationpreview").then(Commands.argument("kingdom",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
          .executes(c->safe(c.getSource(),()->circulationPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),0,"")))
          .then(Commands.argument("tier",IntegerArgumentType.integer(1,4))
            .executes(c->safe(c.getSource(),()->circulationPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"tier"),"")))
            .then(Commands.argument("family",StringArgumentType.word())
              .executes(c->safe(c.getSource(),()->circulationPreview(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"tier"),str(c,"family")))))))));
      root.then(Commands.literal("culturepreview").then(Commands.argument("kingdom",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
          .executes(c->safe(c.getSource(),()->culturePreview(c.getSource(),str(c,"kingdom"),num(c,"territory")))))));
      root.then(Commands.literal("expand").then(Commands.argument("kingdom",StringArgumentType.word()).executes(c->safe(c.getSource(),()->expandReal(c.getSource(),str(c,"kingdom"))))));
      root.then(Commands.literal("claim").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("territory",IntegerArgumentType.integer(0)).executes(c->safe(c.getSource(),()->claim(c.getSource(),str(c,"kingdom"),num(c,"territory")))))));
      root.then(Commands.literal("holding").then(Commands.literal("founder")
        .then(Commands.argument("owner",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
        .then(Commands.argument("founder",StringArgumentType.word())
        .executes(c->safe(c.getSource(),()->holdingFounder(c.getSource(),str(c,"owner"),num(c,"territory"),str(c,"founder")))))))));
      root.then(Commands.literal("holding").then(Commands.literal("upgrade")
        .then(Commands.argument("kingdom",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
        .executes(c->safe(c.getSource(),()->upgradeHoldingStep(c.getSource(),str(c,"kingdom"),num(c,"territory"))))))));
      root.then(Commands.literal("holding").then(Commands.literal("tier")
        .then(Commands.argument("kingdom",StringArgumentType.word())
        .then(Commands.argument("territory",IntegerArgumentType.integer(0))
        .then(Commands.argument("size",IntegerArgumentType.integer(6,12))
        .executes(c->safe(c.getSource(),()->setHoldingTier(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"size")))))))));
      root.then(Commands.literal("holding").then(Commands.literal("remove").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("territory",IntegerArgumentType.integer(0)).executes(c->safe(c.getSource(),()->removeHolding(c.getSource(),str(c,"kingdom"),num(c,"territory"))))))));
      root.then(Commands.literal("relation").then(Commands.literal("set").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("target",StringArgumentType.word()).then(Commands.argument("score",IntegerArgumentType.integer(-100,100)).executes(c->safe(c.getSource(),()->relation(c.getSource(),str(c,"kingdom"),str(c,"target"),num(c,"score"),false))))))));
      root.then(Commands.literal("relation").then(Commands.literal("add").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("target",StringArgumentType.word()).then(Commands.argument("delta",IntegerArgumentType.integer(-200,200)).executes(c->safe(c.getSource(),()->relation(c.getSource(),str(c,"kingdom"),str(c,"target"),num(c,"delta"),true))))))));
      root.then(Commands.literal("strength").then(Commands.literal("set").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("territory",IntegerArgumentType.integer(0)).then(Commands.argument("amount",IntegerArgumentType.integer(0)).executes(c->safe(c.getSource(),()->reserve(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"amount"),false))))))));
      root.then(Commands.literal("strength").then(Commands.literal("add").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("territory",IntegerArgumentType.integer(0)).then(Commands.argument("amount",IntegerArgumentType.integer(-10000,10000)).executes(c->safe(c.getSource(),()->reserve(c.getSource(),str(c,"kingdom"),num(c,"territory"),num(c,"amount"),true))))))));
      for(String action:new String[]{"deploy","destroy","recall"})root.then(Commands.literal("patrol").then(Commands.literal(action).then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("territory",IntegerArgumentType.integer(0)).executes(c->safe(c.getSource(),()->{String n=str(c,"kingdom");int i=num(c,"territory");return switch(action){case "deploy"->deploy(c.getSource(),n,i);case "destroy"->loss(c.getSource(),n,i);default->recall(c.getSource(),n,i);};}))))));
      root.then(Commands.literal("skirmishes").then(Commands.argument("mode",StringArgumentType.word()).executes(c->safe(c.getSource(),()->toggleSkirmishes(c.getSource(),str(c,"mode"))))));
      root.then(Commands.literal("patrolcasualty").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).executes(c->safe(c.getSource(),()->testCasualty(c.getSource(),str(c,"kingdom"),str(c,"id")))))));
      root.then(Commands.literal("patroldebug").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).executes(c->safe(c.getSource(),()->physicalDebug(c.getSource(),str(c,"kingdom"),str(c,"id")))))));
      root.then(Commands.literal("patrolspawn").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).executes(c->safe(c.getSource(),()->physicalForce(c.getSource(),str(c,"kingdom"),str(c,"id"),true))))));
      root.then(Commands.literal("patrolvirtualize").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).executes(c->safe(c.getSource(),()->physicalForce(c.getSource(),str(c,"kingdom"),str(c,"id"),false))))));
      root.then(Commands.literal("patrolroster").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).executes(c->safe(c.getSource(),()->patrolRoster(c.getSource(),str(c,"kingdom"),str(c,"id")))))));
      root.then(Commands.literal("patrols").then(Commands.argument("kingdom",StringArgumentType.word()).executes(c->safe(c.getSource(),()->patrolList(c.getSource(),str(c,"kingdom"))))));
      root.then(Commands.literal("patrolorder").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("id",StringArgumentType.word()).then(Commands.argument("order",StringArgumentType.word()).executes(c->safe(c.getSource(),()->patrolOrder(c.getSource(),str(c,"kingdom"),str(c,"id"),str(c,"order"))))))));
      root.then(Commands.literal("debug").then(Commands.argument("kingdom",StringArgumentType.word()).executes(c->safe(c.getSource(),()->debug(c.getSource(),str(c,"kingdom"))))));
      root.then(Commands.literal("treasury").then(Commands.literal("add").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("amount",IntegerArgumentType.integer(-1000000,1000000)).executes(c->safe(c.getSource(),()->economy(c.getSource(),str(c,"kingdom"),num(c,"amount"))))))));
      root.then(Commands.literal("growth").then(Commands.literal("set").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("progress",IntegerArgumentType.integer(0,100000)).executes(c->safe(c.getSource(),()->growth(c.getSource(),str(c,"kingdom"),num(c,"progress"))))))));
      root.then(Commands.literal("tick").then(Commands.argument("kingdom",StringArgumentType.word()).executes(c->safe(c.getSource(),()->tick(c.getSource(),str(c,"kingdom"))))));
      root.then(Commands.literal("ai").then(Commands.argument("kingdom",StringArgumentType.word()).then(Commands.argument("enabled",StringArgumentType.word()).executes(c->safe(c.getSource(),()->{Kingdom k=kingdom(c.getSource(),str(c,"kingdom"));k.ai=str(c,"enabled").equalsIgnoreCase("on");state(c.getSource().getServer()).setDirty();return reply(c.getSource(),"AI "+(k.ai?"enabled":"disabled"));})))));
      root.then(Commands.literal("enable").executes(c->{enabled=true;return reply(c.getSource(),"NPC simulation enabled");}));
      root.then(Commands.literal("disable").executes(c->{enabled=false;return reply(c.getSource(),"NPC simulation paused (data retained)");}));
      root.then(Commands.literal("status").executes(c->reply(c.getSource(),"NPC simulation: "+(enabled?"enabled":"paused")+"; kingdoms: "+state(c.getSource().getServer()).kingdoms.size())));
      e.getDispatcher().register(root);
    }
    private static AdminSnapshotPayload.CycleTrends cycleMeasurements(State s,Kingdom k){
        int garrison=0;
        for(Territory t:k.territories)garrison+=t.garrisonSoldiers;
        int income=holdingIncome(k),expenses=netEconomicUpkeep(k)+edictUpkeep(k);
        return new AdminSnapshotPayload.CycleTrends(true,k.treasury,k.growthProgress,income,
            expenses+foreignUpkeep(s,k),income+activeTradeIncome(s,k)-expenses-foreignUpkeep(s,k),k.patrols.size(),garrison,
            k.territories.size(),k.warWeariness);
    }
    /** Established-kingdom demographic growth: half the earlier holding-and-tier
     * growth model. Growth accrues naturally and is never directly purchased.
     * Fractional progress is persisted in growthMilli. */
    private static double naturalGrowthPerCycle(Kingdom k){
        double growth=1.0;
        for(Territory t:k.territories)if(t.claimed)
            growth+=1.0+0.5*(Math.max(0,t.sizeChunks-3)/3);
        // Expensive government edicts can accelerate, but never directly purchase, growth.
        if(edict(k,NpcEdicts.Policy.ROYAL_BUILDING))growth+=0.60;
        if(edict(k,NpcEdicts.Policy.LAND_SETTLEMENT_GRANTS))growth+=0.35;
        if(edict(k,NpcEdicts.Policy.PUBLIC_GRANARIES))growth+=0.25;
        if(edict(k,NpcEdicts.Policy.FRONTIER_RESETTLEMENT))growth+=0.85;
        for(Territory t:k.territories)if(t.claimed)growth+=t.infrastructure.effect("growthMilli")/1000.0;
        return Math.max(0.0,growth);
    }
    private static int growthWaitCycles(Kingdom k,int missing){
        if(missing<=0)return 0;
        return (int)Math.min(100000,Math.ceil((missing-k.growthMilli/1000.0)/
            Math.max(0.001,naturalGrowthPerCycle(k))));
    }
    /** Compact source-backed rows for the 1.6 analytics lineage. Ownership is
     * virtual, so unfinished tower placement does not erase claimed holdings. */
    static List<Map<String,Object>> analyticsRows(MinecraftServer server){
        State state=state(server);
        List<Map<String,Object>> result=new ArrayList<>();
        for(Kingdom k:state.kingdoms.values()){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("kingdom",k.name);row.put("treasury",k.treasury);
            row.put("income",holdingIncome(k)+activeTradeIncome(state,k));
            row.put("recurringExpenses",netEconomicUpkeep(k)+foreignUpkeep(state,k)+edictUpkeep(k));
            row.put("growth",k.growthProgress);row.put("holdings",(int)k.territories.stream().filter(t->t.claimed).count());
            row.put("unfinishedTowers",(int)k.territories.stream().filter(t->t.claimed&&t.pending).count());
            row.put("fieldRegiments",activeCompanies(k));row.put("soldiers",mobileStrength(k));
            row.put("garrisonSoldiers",k.territories.stream().mapToInt(t->t.garrisonSoldiers).sum());
            row.put("infrastructure",k.territories.stream().filter(t->t.claimed)
                .mapToInt(t->t.infrastructure.buildings().size()).sum());
            Map<String,Integer> events=new LinkedHashMap<>();
            for(String key:k.analyticsTotals.getAllKeys())events.put(key,k.analyticsTotals.getInt(key));
            row.put("events",events);
            result.add(row);
        }
        return result;
    }
    private static void runEconomicCycle(MinecraftServer server){
        State s=state(server);
        finishConstructionSites(server,s);
        PlayerHoldingConstruction.finishCycle(server);
        applyNpcMiasma(server,s);
        PatrolManager.applyGreatWorkExposure(server);
        invalidateGeopoliticalGeometry();
        Map<Kingdom,AdminSnapshotPayload.CycleTrends> before=new IdentityHashMap<>();
        for(Kingdom k:s.kingdoms.values())if(k.ai)before.put(k,cycleMeasurements(s,k));
        // Start a new 30-minute trend window. Real score changes (including those
        // caused by an admin) are accumulated until the following assessment.
        for(Kingdom kingdom:s.kingdoms.values())kingdom.recentRelationChanges.clear();
        for(Kingdom kingdom:s.kingdoms.values())if(kingdom.ai){
            double rate=Math.max(0.0,naturalGrowthPerCycle(kingdom)-developmentGrowthUpkeep(kingdom));
            int milli=(int)Math.round(rate*1000.0);
            int total=kingdom.growthMilli+milli;
            int gained=total/1000;
            kingdom.growthMilli=total%1000;
            kingdom.growthProgress=Math.min(100000,kingdom.growthProgress+gained);

            KingdomSimulationDebugger.decision(server,"NATURAL_GROWTH",kingdom,
                "earned",gained,"earnedMilli",milli,"fractionalBalance",kingdom.growthMilli,
                "growthRate",rate,"developmentMaintenance",developmentGrowthUpkeep(kingdom),"available",kingdom.growthProgress,"holdings",kingdom.territories.size(),
                "consolidationRemaining",0,
                "growthEdict",kingdom.edicts.keySet().toString());
        }
        long phase=System.nanoTime();
        for(Kingdom kingdom:s.kingdoms.values())if(kingdom.ai)reviewEdicts(server,s,kingdom);
        KingdomSimulationDebugger.measure("ECONOMIC_EDICT_REVIEW",System.nanoTime()-phase);
        phase=System.nanoTime();
        for(Kingdom kingdom:new ArrayList<>(s.kingdoms.values()))if(kingdom.ai)simulateDecision(server,kingdom,true);
        KingdomSimulationDebugger.measure("ECONOMIC_DEVELOPMENT",System.nanoTime()-phase);
        phase=System.nanoTime();
        for(Kingdom kingdom:s.kingdoms.values())if(kingdom.ai)
            assessPoliticalOpportunity(server,s,kingdom);
        foreignAffairsCycle(server,s);
        foreignOperationsCycle(server,s);
        KingdomSimulationDebugger.measure("ECONOMIC_FOREIGN_AFFAIRS",System.nanoTime()-phase);
        long diplomacyStart=System.nanoTime();
        diplomaticCycle(server,s);
        KingdomSimulationDebugger.measure("DIPLOMACY_CYCLE",System.nanoTime()-diplomacyStart);
        politicalAppealsCycle(server,s);
        foreignTreatiesCycle(server,s);
        alliedSupportCycle(server,s);
        foreignInterventionsCycle(server,s);
        npcDefendPlayerAlliesCycle(server,s);
        foreignWarSubsidiesCycle(server,s);
        vassalTributeCycle(server,s);
        vassalProtectionCycle(server,s);
        vassalAutonomyCycle(server,s);
        strategicOrders(server,s);
        for(var entry:before.entrySet()){
            Kingdom k=entry.getKey();
            AdminSnapshotPayload.CycleTrends after=cycleMeasurements(s,k);
            AdminSnapshotPayload.CycleTrends baseline=k.previousCycleValues.available()
                ?k.previousCycleValues:entry.getValue();
            k.cycleTrends=AdminSnapshotPayload.CycleTrends.difference(after,baseline);
            k.previousCycleValues=after;
            long today=simulationNow(server)/24000L;
// Private/internal information remains available to administrators and spies.

        }
        long snapshotStart=System.nanoTime();
        HeroRecovery.tick(server);
        KingdomAnalytics.sample(server);
        KingdomSimulationDebugger.snapshot(server,s,"STRATEGIC_CYCLE");
        KingdomSimulationDebugger.measure("ECONOMIC_DEBUGGER_SNAPSHOT",System.nanoTime()-snapshotStart);
        s.setDirty();
    }
    @SubscribeEvent public void onTick(ServerTickEvent.Post event){
        long benchmarkStart=RegimentBenchmarkServer.beginTask();
        try {
        MinecraftServer server=event.getServer();
        // Construction is visual-only while unclaimed. Make short, bounded
        // progress twice per four ticks if naturally loaded, never chunkloading.
        if(fastForward==null && server.getTickCount()%2==0){
            State constructionState=state(server);
            if(!constructionState.retiredConstruction.isEmpty()
                ||constructionState.kingdoms.values().stream().anyMatch(k->!k.constructionSites.isEmpty()))
                advancePhysicalConstruction(server,constructionState);
        }
        // Push snapshots only when the state changes, at most once per second.
        if(fastForward!=null && server.getTickCount()%20==0
            && state(server).kingdoms.values().stream().anyMatch(k->!k.constructionSites.isEmpty())){
            // One lightweight marker refresh per real second while accelerating;
            // do not load the remote construction chunks or place any blocks.
            for(ServerPlayer viewer:server.getPlayerList().getPlayers())PatrolManager.snapshot(viewer);
        }
        if(server.getTickCount()%20==0&&!adminViewers.isEmpty()){
            AdminSnapshotPayload snap=adminSnapshot(server);
            int hash=snap.hashCode();
            for(var it=adminViewers.entrySet().iterator();it.hasNext();){
                var entry=it.next();ServerPlayer viewer=server.getPlayerList().getPlayer(entry.getKey());
                if(viewer==null||server.getTickCount()>entry.getValue()||!viewer.hasPermissions(2)){
                    adminSnapshotHashes.remove(entry.getKey());it.remove();continue;
                }
                if(!Objects.equals(adminSnapshotHashes.get(entry.getKey()),hash)){
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer,snap);
                    adminSnapshotHashes.put(entry.getKey(),hash);
                }
            }
        }
        if(server.getTickCount()%20!=0&&fastForward==null)return;
        State s=state(server);
        if(fastForward!=null){
            advanceFastForward(server,s);
            // Preserve physical / chunk bookkeeping only on its normal schedule.
            if(server.getTickCount()%20==0)processHoldChunkTickets(server,s);
            return;
        }
        processHoldChunkTickets(server,s);
        if(server.getTickCount()%100!=0)return;
        materializeLoaded(server,s);
        if(!enabled)return;
        updatePhysical(server,s);
        updateGarrisons(server,s);
        reconcilePhysicalNpcSieges(server,s);
        if(server.getTickCount()%1200==0){strategicOrders(server,s);resolveWarfare(server,s);
            PatrolManager.assessBattlefieldMorale(server);
            consolidateHoldings(server,s);
            reinforceNearbyRegiments(server,s);
            KingdomSimulationDebugger.observe(server,s,"MILITARY");}
        if(server.getTickCount()%200==0){movePatrols(server,s);reorganizeRegiments(server,s);
            KingdomSimulationDebugger.observe(server,s,"MOVEMENT");}
        long now=simulationNow(server);
        if(!EconomicCycleClock.isDue(now,nextEconomicCycleAt(server,s)))return;
        runEconomicCycle(server);
        // Normal play runs one economic assessment at each virtual 30m interval;
        // a manual step resets this deadline so the next real tick cannot
        // immediately repeat the cycle. Persist across restarts.
        s.nextEconomicCycleAt=EconomicCycleClock.afterCycle(now);
        s.setDirty();
    
        } finally {RegimentBenchmarkServer.finishTask("kingdom",benchmarkStart);}
    }
}
