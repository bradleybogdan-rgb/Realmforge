package com.bannerclaim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Physical 24-by-24-chunk / 12-chunk-radius siege battlefield. The NBT is a
 * sparse 416-by-416 anchor with a chunk-alignment margin. The world, walls,
 * keep, HYW soldiers and artillery are REAL server-side Minecraft objects.
 * This is an assault observation fixture, NOT a claim or NPC siege victory test:
 * it does not fabricate capture progress or invoke NPC red-banner placement.
 */
@GameTestHolder(BannerClaim.MODID)
@PrefixGameTestTemplate(false)
public final class SiegeFullBattlefieldGameTests {
    private SiegeFullBattlefieldGameTests() {}

    private static final int FIELD = 384;
    private static final int SURFACE_OFFSET = 64;
    private static final int HOLD_MIN = 160;
    private static final int HOLD_MAX = 239;
    private static final int GATE_MIN = 196;
    private static final int GATE_MAX = 203;

    private static BlockPos worldOrigin(GameTestHelper helper) {
        // The 416-block structure provides 16+ blocks on both sides for
        // rounding up to the *actual* Minecraft chunk grid.
        BlockPos a = helper.absolutePos(BlockPos.ZERO).above(SURFACE_OFFSET).offset(16, 0, 16);
        return a.offset(Math.floorMod(-a.getX(), 16), 0, Math.floorMod(-a.getZ(), 16));
    }

    private static void place(ServerLevel level, BlockPos origin, int x, int y, int z, BlockState state) {
        level.setBlock(origin.offset(x, y, z), state, 2);
    }

    private static void fill(ServerLevel level, BlockPos origin, int x0, int x1, int z0, int z1,
                             int y0, int y1, BlockState state) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = y0; y <= y1; y++)
                    place(level, origin, x, y, z, state);
    }

    private static void buildTerrain(GameTestHelper helper, ServerLevel level, BlockPos origin) {
        helper.assertTrue(origin.getY() - 63 >= level.getMinBuildHeight(),
            "Full siege battlefield needs 64 blocks under the cannon's impact corridor");
        helper.assertTrue((origin.getX() & 15) == 0 && (origin.getZ() & 15) == 0,
            "Full battlefield origin must align to real chunk boundaries");
        // Force the entire 24x24-chunk footprint into the GameTest server.
        for (int cx = 0; cx < 24; cx++)
            for (int cz = 0; cz < 24; cz++)
                level.getChunkAt(origin.offset(cx * 16, 0, cz * 16));

        // Two real, walkable Minecraft layers across the entire 384x384 field.
        // The deeper 64-block pad is concentrated where cannon fire hits.
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int x = 0; x < FIELD; x++)
            for (int z = 0; z < FIELD; z++) {
                place(level, origin, x, -1, z, stone);
                place(level, origin, x, 0, z, grass);
            }
        // The artillery landing zone and gateway have the full 64-deep floor.
        for (int x = 176; x < 224; x++)
            for (int z = 112; z < 176; z++)
                for (int y = -63; y <= 0; y++)
                    place(level, origin, x, y, z, stone);
    }

    private static void buildHold(ServerLevel level, BlockPos origin) {
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        fill(level, origin, HOLD_MIN, HOLD_MAX, HOLD_MIN, HOLD_MIN + 2, 1, 7, wall);
        fill(level, origin, HOLD_MIN, HOLD_MAX, HOLD_MAX - 2, HOLD_MAX, 1, 7, wall);
        fill(level, origin, HOLD_MIN, HOLD_MIN + 2, HOLD_MIN, HOLD_MAX, 1, 7, wall);
        fill(level, origin, HOLD_MAX - 2, HOLD_MAX, HOLD_MIN, HOLD_MAX, 1, 7, wall);

        // Fully CLOSED eight-block-wide timber gate. Any opening in this gate
        // must be caused by physical HYW weapons or entity-driven world edits,
        // never a pre-scripted breach.
        fill(level, origin, GATE_MIN, GATE_MAX, HOLD_MIN, HOLD_MIN + 2, 1, 4,
            Blocks.OAK_PLANKS.defaultBlockState());

        // Four solid towers, 7x7 at the wall corners, with real roof platforms.
        for (int x : new int[]{158, 235})
            for (int z : new int[]{158, 235})
                fill(level, origin, x, x + 6, z, z + 6, 1, 11, wall);

        // Fully occupy an actual, aligned 16x16 core chunk; deliberately NO
        // ground-level free block exists for center-of-chunk red flag placement.
        fill(level, origin, 192, 207, 192, 207, 1, 15, wall);
        // Physical white banner is an OBSERVATION MARKER, not registered
        // claim data and not a simulated KOTH or NPC siege capture.
        place(level, origin, 200, 16, 200, Blocks.WHITE_BANNER.defaultBlockState());

        // A long, walkable approach road across the real 12-chunk-radius field.
        for (int z = 32; z < 160; z++)
            for (int x = 196; x <= 203; x++)
                place(level, origin, x, 0, z, Blocks.COARSE_DIRT.defaultBlockState());

        // Shallow defender-side ditches and attacker-side earthworks create
        // authentic pathfinding obstructions without blocking the central road.
        fill(level, origin, 155, 176, 149, 153, 0, 0, Blocks.AIR.defaultBlockState());
        fill(level, origin, 224, 246, 149, 153, 0, 0, Blocks.AIR.defaultBlockState());
        fill(level, origin, 145, 165, 125, 129, 1, 2, Blocks.DIRT.defaultBlockState());
        fill(level, origin, 231, 252, 132, 137, 1, 2, Blocks.DIRT.defaultBlockState());

        // A few genuine low stone cover positions on the outer approach.
        for (int x : new int[]{174, 190, 210, 226})
            fill(level, origin, x, x + 2, 144, 145, 1, 2, Blocks.COBBLESTONE.defaultBlockState());
    }

    private static Mob soldier(GameTestHelper helper, ServerLevel level, BlockPos origin,
                               String type, int x, int y, int z) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("hundred_years_war", type);
        Entity e = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        helper.assertTrue(e instanceof Mob, "Missing real HYW soldier " + id);
        Mob mob = (Mob)e;
        BlockPos p = origin.offset(x, y, z);
        mob.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5, 0, 0);
        mob.setPersistenceRequired();
        if("archer".equals(type))mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
        helper.assertTrue(level.addFreshEntity(mob), "Failed spawning real HYW soldier " + id);
        return mob;
    }

    private static void commandRegiment(ServerLevel level, List<Mob> members, Vec3 goal,
                                        List<String> keys, SiegePhysicalTrace trace, String label) {
        if (members.isEmpty()) return;
        Mob first = members.get(0);
        String key = "lab:fullsiege:" + label + ":" + first.getUUID();
        List<UUID> ids = members.stream().map(Entity::getUUID).toList();
        BannerAI.register(key, level, ids, first.getBlockX(), first.getBlockZ(), first.position(), 0.0);
        BannerAI.labOrder(key, goal, true);
        trace.registerRegiment(key,label,members);
        keys.add(key);
    }

    // Live reinforcement bridge for the physical GameTest. This is deliberately
    // scoped to the currently running test world, not the production kingdom AI.
    private static final java.util.Map<ServerLevel,LiveSiege> LIVE = new java.util.IdentityHashMap<>();
    private static final class LiveSiege {
        final BlockPos origin;
        final List<Mob> attackers, defenders;
        final List<String> keys;
        final SiegePhysicalTrace trace;
        final java.util.Map<String,Boolean> attackerRegiments=new HashMap<>();
        int attackerWaves, defenderWaves;
        int combatAssignments;
        boolean breachReleased;
        LiveSiege(BlockPos origin,List<Mob> attackers,List<Mob> defenders,
                  List<String> keys,SiegePhysicalTrace trace){
            this.origin=origin;this.attackers=attackers;this.defenders=defenders;
            this.keys=keys;this.trace=trace;
        }
    }
    // A passable gate must provide two clear blocks of headroom through the entire
    // three-block-thick wall. A single damaged plank is not a usable breach.
    private static boolean gatePassable(ServerLevel level,BlockPos origin){
        for(int x=GATE_MIN;x<=GATE_MAX;x++){
            boolean clear=true;
            for(int z=HOLD_MIN;z<=HOLD_MIN+2;z++)
                for(int y=1;y<=2;y++)
                    if(!level.getBlockState(origin.offset(x,y,z)).getCollisionShape(level,origin.offset(x,y,z)).isEmpty())
                        clear=false;
            if(clear)return true;
        }
        return false;
    }
    static String reinforce(ServerLevel level,boolean attacker,String type,int count){
        LiveSiege siege=LIVE.get(level);
        if(siege==null)return "No active physical siege GameTest in this dimension.";
        if(count<1||count>4)return "Choose 1 to 4 companies per command.";
        if(!type.equals("infantry")&&!type.equals("archers"))return "Supported: infantry, archers.";
        int wave=attacker?++siege.attackerWaves:++siege.defenderWaves;
        int spawned=0;
        for(int company=0;company<count;company++){
            List<Mob> members=new ArrayList<>();
            int lane=(wave+company)%3;
            int x=184+lane*16;
            int z=attacker?56-(company/3)*12:217+(company/3)*8;
            for(int i=0;i<8;i++){
                ResourceLocation id=ResourceLocation.fromNamespaceAndPath("hundred_years_war",
                    type.equals("archers")?"archer":"warrior");
                Entity entity=BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
                if(!(entity instanceof Mob mob))return "Missing HYW entity "+id;
                BlockPos pos=siege.origin.offset(x+(i%4)*2,1,z+(i/4)*2);
                if(!level.hasChunkAt(pos))return "Reinforcement staging chunk is not loaded.";
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                mob.setPersistenceRequired();
                if(type.equals("archers"))mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
                if(level.addFreshEntity(mob)){
                    members.add(mob);
                    (attacker?siege.attackers:siege.defenders).add(mob);
                }
            }
            if(!members.isEmpty()){
                int goalZ=attacker?(type.equals("archers")?151:181):
                    (type.equals("archers")?206:177);
                if(attacker && type.equals("infantry") && !siege.breachReleased)goalZ=143;
                commandRegiment(level,members,Vec3.atCenterOf(siege.origin.offset(x,1,goalZ)),
                    siege.keys,siege.trace,(attacker?"Attacker":"Defender")+" "+type+" wave "+wave+"-"+company);
                String key=siege.keys.get(siege.keys.size()-1);
                siege.attackerRegiments.put(key,attacker);
                spawned++;
            }
        }
        siege.trace.note(0,"reinforcement",
            (attacker?"attacker":"defender")+" "+type+" companies="+spawned);
        return "Deployed "+spawned+" HYW "+type+" companies to "+(attacker?"attacker":"defender")+
            " staging; BannerAI has their initial lane orders.";
    }
    private static void assignCombat(ServerLevel level,LiveSiege siege){
        // Explicit test hostility: freshly spawned HYW soldiers have no kingdom
        // affiliation, so their native diplomacy does not identify the opposing side.
        // Authorize only the opposite physical roster, never friendly regiments.
        java.util.List<UUID> attackerIds=siege.attackers.stream().filter(Entity::isAlive)
            .map(Entity::getUUID).toList();
        java.util.List<UUID> defenderIds=siege.defenders.stream().filter(Entity::isAlive)
            .map(Entity::getUUID).toList();
        for(var entry:siege.attackerRegiments.entrySet())
            BannerAI.setLabOpponents(entry.getKey(),entry.getValue()?defenderIds:attackerIds);
        // Close contact is delegated to the native HYW goals. Assign targets
        // only within 18 blocks; the commander, not every soldier, scans the rosters.
        for(boolean attacking:new boolean[]{true,false}){
            List<Mob> own=attacking?siege.attackers:siege.defenders;
            List<Mob> opponents=attacking?siege.defenders:siege.attackers;
            for(Mob soldier:own){
                if(!soldier.isAlive())continue;
                Mob closest=null;
                double best=18.0*18.0;
                for(Mob enemy:opponents){
                    if(!enemy.isAlive())continue;
                    double d=soldier.distanceToSqr(enemy);
                    if(d<best){best=d;closest=enemy;}
                }
                if(closest!=null && soldier.getTarget()!=closest){
                    soldier.setTarget(closest);
                    siege.combatAssignments++;
                }
            }
        }
    }
    static String liveStatus(ServerLevel level){
        LiveSiege siege=LIVE.get(level);
        if(siege==null)return "No active physical siege GameTest in this dimension.";
        long a=siege.attackers.stream().filter(Entity::isAlive).count();
        long d=siege.defenders.stream().filter(Entity::isAlive).count();
        return "Physical siege active: attackers alive="+a+", defenders alive="+d+
            ", registered regiments="+siege.keys.size()+", waves="+siege.attackerWaves+
            "/"+siege.defenderWaves+", combat assignments="+siege.combatAssignments+
            ". GameTest ends after its fixed observation window.";
    }

    @GameTest(template = "siege_field_24_chunks", timeoutTicks = 1800)
    public static void physical_full_12_chunk_radius_fortified_hold(GameTestHelper helper) {
        if (!Boolean.getBoolean("realmforge.siege.requireHyw")) {
            BannerClaim.LOGGER.info("SKIPPED full physical battlefield (requires real HYW runtime)");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos origin = worldOrigin(helper);
        buildTerrain(helper, level, origin);
        buildHold(level, origin);

        SiegePhysicalTrace trace = new SiegePhysicalTrace(helper,
            "physical_full_12_chunk_radius_fortified_hold", FIELD, FIELD, origin);
        trace.setGoal(200, 182);
        trace.note(0, "hold_generated",
            "Real 384x384 battlefield; 80x80 walled hold; four towers; full-chunk solid keep; real roof banner (fixture marker, not NPC claim)");
        trace.note(0, "claim_not_registered",
            "NPC siege capture/flag logic and KOTH radius NOT activated by this physical assault fixture");

        // Start attackers two chunks farther from the fortress so the approach is observable.
        List<Mob> attackers = new ArrayList<>();
        List<Mob> defenders = new ArrayList<>();
        List<Mob> attackerInfantry = new ArrayList<>();
        List<Mob> attackerReserve = new ArrayList<>();
        List<Mob> attackerArchers = new ArrayList<>();
        List<Mob> defenderInfantry = new ArrayList<>();
        List<Mob> defenderArchers = new ArrayList<>();
        List<String> regimentKeys = new ArrayList<>();
        List<Entity> artillery = new ArrayList<>();

        for (int i = 0; i < 16; i++) {
            Mob a = soldier(helper, level, origin, "warrior", 184 + (i % 8) * 4, 1, i < 8 ? 36 : 87);
            attackers.add(a);
            (i < 8 ? attackerReserve : attackerInfantry).add(a);
            Mob d = soldier(helper, level, origin, "warrior", 174 + (i % 8) * 8, 1, 178 + (i / 8) * 4);
            defenders.add(d);
            defenderInfantry.add(d);
        }
        for (int i = 0; i < 8; i++) {
            Mob a = soldier(helper, level, origin, "archer", 184 + (i % 8) * 4, 1, 76);
            attackers.add(a);
            attackerArchers.add(a);
            int x = i % 2 == 0 ? 160 : 239;
            int z = i < 4 ? 160 : 239;
            Mob towerArcher=soldier(helper, level, origin, "archer", x + (i % 2), 12, z + (i / 4));
            defenders.add(towerArcher);
            defenderArchers.add(towerArcher);
        }

        commandRegiment(level, attackerReserve, Vec3.atCenterOf(origin.offset(200, 1, 143)),
            regimentKeys, trace, "Assault Reserve Infantry");
        commandRegiment(level, attackerInfantry, Vec3.atCenterOf(origin.offset(200, 1, 143)),
            regimentKeys, trace, "Assault Frontline Infantry");
        commandRegiment(level, attackerArchers, Vec3.atCenterOf(origin.offset(200, 1, 152)),
            regimentKeys, trace, "Assault Archer Regiment");
        commandRegiment(level, defenderInfantry, Vec3.atCenterOf(origin.offset(200, 1, 177)),
            regimentKeys, trace, "Garrison Infantry");
        trace.registerRegiment("fixture:garrison-archers","Fortress Tower Archers",defenderArchers);

        // One full HYW artillery COMPANY is FOUR real weapons with four
        // mounted siege engineers (roster slots 0+1,2+3,4+5,6+7).
        // No synthetic cannonballs, artificial wall damage or scripted breaches.
        Map<Integer,UUID> artillerySlots=new HashMap<>();
        for(int i=0;i<4;i++){
            Entity cannon=BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("hundred_years_war","cannon")).create(level);
            Entity engineer=BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("hundred_years_war","siege_engineer")).create(level);
            helper.assertTrue(cannon!=null&&engineer!=null,"Native HYW siege gun/crew missing for gun "+i);
            BlockPos cannonPos=origin.offset(188+8*i,1,133);
            cannon.moveTo(cannonPos.getX()+.5,cannonPos.getY(),cannonPos.getZ()+.5);
            engineer.moveTo(cannonPos.getX()+1.5,cannonPos.getY(),cannonPos.getZ()+1.5);
            helper.assertTrue(level.addFreshEntity(cannon)&&level.addFreshEntity(engineer),
                "Failed spawning full four-cannon HYW battery gun "+i);
            artillery.add(cannon);
            artillery.add(engineer);
            artillerySlots.put(2*i,cannon.getUUID());
            artillerySlots.put(2*i+1,engineer.getUUID());
        }
        RegimentArtilleryCrew.assign(level,artillerySlots);
        for(int i=0;i<4;i++){
            Entity cannon=artillery.get(i*2),engineer=artillery.get(i*2+1);
            helper.assertTrue(engineer.getVehicle()==cannon,
                "Full battery gun "+i+" has no physically seated HYW engineer");
            try{
                cannon.getClass().getMethod("setSiegeModeEnabled",boolean.class).invoke(cannon,true);
                // Split the battery's native fire across the actual timber gate.
                int impactX=GATE_MIN+i*2;
                cannon.getClass().getMethod("setPositionTarget",Vec3.class)
                    .invoke(cannon,Vec3.atCenterOf(origin.offset(impactX,3,HOLD_MIN)));
            }catch(ReflectiveOperationException ex){
                throw new IllegalStateException("Native HYW artillery command API mismatch at gun "+i,ex);
            }
        }
        LiveSiege live=new LiveSiege(origin,attackers,defenders,regimentKeys,trace);
        for(String key:regimentKeys)
            live.attackerRegiments.put(key,key.contains("Assault"));
        LIVE.put(level,live);
        assignCombat(level,live);
        trace.registerRegiment("fixture:assault-battery","Assault Artillery Company (4 Cannons)",artillery);
        trace.note(0,"assault_started",
            "24 real HYW attackers, 24 real defenders, actual registered infantry/archer groups, four real mounted HYW cannons and four native engineers");

        helper.onEachTick(() -> {
            LiveSiege siege=LIVE.get(level);
            if(siege!=null && helper.getTick()%10==0)assignCombat(level,siege);
            if(siege!=null && !siege.breachReleased && helper.getTick()%10==0
                && gatePassable(level,origin)){
                siege.breachReleased=true;
                for(String key:siege.keys)
                    if(key.contains("Assault Frontline Infantry") || key.contains("Assault Reserve Infantry")
                        || key.contains("Attacker infantry wave"))
                        BannerAI.labOrder(key,Vec3.atCenterOf(origin.offset(200,1,180)),true);
                trace.note(helper.getTick(),"breach_passable",
                    "Physical gate opened with 2-block headroom; assault infantry released from reserve");
            }
            trace.captureWide(attackers, defenders, artillery);
        });
        helper.runAtTickTime(1550, () -> trace.finish("completed_observation"));
        helper.runAfterDelay(1500, () -> {
            long a = attackers.stream().filter(Entity::isAlive).count();
            long d = defenders.stream().filter(Entity::isAlive).count();
            long inside = attackers.stream().filter(m -> m.isAlive()
                && m.getZ() >= origin.getZ() + HOLD_MIN + 3).count();
            trace.note(helper.getTick(), "battle_summary",
                "Actual survivors: attackers " + a + "/24, defenders " + d
                    + "/24; attacking troops past perimeter: " + inside);
            trace.captureWide(attackers, defenders, artillery);
            trace.finish("completed_observation");
            BannerClaim.LOGGER.info(
                "PHYSICAL_FULL_FIELD_RESULT attackersAlive={} defendersAlive={} insideHold={} origin={} AI={}",
                a, d, inside, origin, BannerAI.status());
            LIVE.remove(level);
            for (String key : regimentKeys) BannerAI.unregister(key);
            attackers.forEach(Entity::discard);
            defenders.forEach(Entity::discard);
            artillery.forEach(Entity::discard);
            helper.succeed();
        });
    }
}
