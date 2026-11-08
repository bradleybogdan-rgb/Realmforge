package com.bannerclaim;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Live HYW tests: only meaningful when -PsiegeHywRuntime=true loads the
 * official optional HYW NeoForge jar in the dedicated GameTest server.
 * The regular no-HYW server explicitly logs SKIPPED rather than claiming HYW passed.
 * No test pretends a manually opened wall is native HYW projectile damage.
 */
@GameTestHolder(BannerClaim.MODID)
@PrefixGameTestTemplate(false)
public final class SiegeHywGameTests {
    private SiegeHywGameTests() {}

    /**
     * Give the physical siege fixture 64 solid blocks below the walking surface.
     * HYW artillery may crater the surface; a one-block floating platform can
     * falsely turn a breach test into a fall-through-the-world test.
     */
    private static void buildDeepBattlefieldFloor(GameTestHelper helper, int width, int depth) {
        ServerLevel level = helper.getLevel();
        BlockPos surface = helper.absolutePos(BlockPos.ZERO).above(64);
        int bottomY = surface.getY() - 63;
        helper.assertTrue(bottomY >= level.getMinBuildHeight(),
            "GameTest fixture is too low for the required 64-block-deep siege battlefield");
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) {
            BlockPos top = helper.absolutePos(new BlockPos(x, 0, z)).above(64);
            for (int y = bottomY; y <= top.getY(); y++)
                level.setBlock(new BlockPos(top.getX(), y, top.getZ()), Blocks.STONE.defaultBlockState(), 3);
        }
    }

    /** Matches real NPC deployment: HYW archers cannot safely construct
     * a vanilla arrow projectile while holding an invalid/non-bow weapon.
     * Always equip a genuine projectile weapon in physical test fixtures. */
    private static void armTestRangedTroop(Mob mob){
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if(type==null||!"hundred_years_war".equals(type.getNamespace()))return;
        String name=type.getPath();
        if(!(name.contains("archer")||name.contains("crossbowman")))return;
        if(mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem)return;
        mob.setItemSlot(EquipmentSlot.MAINHAND,
            new ItemStack(name.contains("crossbowman")?Items.CROSSBOW:Items.BOW));
    }

    private static boolean requireHyw(GameTestHelper helper) {
        if (Boolean.getBoolean("realmforge.siege.requireHyw")) return true;
        BannerClaim.LOGGER.info("SKIPPED real-HYW test: enable -PsiegeHywRuntime=true");
        helper.succeed();
        return false;
    }

    private static List<ResourceLocation> hywEntities() {
        return BuiltInRegistries.ENTITY_TYPE.keySet().stream()
            .filter(id -> id.getNamespace().equals("hundred_years_war"))
            .sorted(Comparator.comparing(ResourceLocation::toString)).toList();
    }

    private static ResourceLocation findType(List<ResourceLocation> ids, String... names) {
        for (String name : names) {
            for (ResourceLocation id : ids)
                if (id.getPath().equals(name)) return id;
        }
        return null;
    }

    @GameTest(template = "siege_lane", timeoutTicks = 80)
    public static void real_hyw_registry_has_siege_weapon_and_crew(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        List<ResourceLocation> ids = hywEntities();
        BannerClaim.LOGGER.info("HYW native entity registry entries ({}): {}", ids.size(), ids);
        helper.assertTrue(ids.size() >= 8, "Real HYW entity registry missing or incomplete");
        ResourceLocation crew = ids.stream().filter(id -> id.getPath().contains("siege_engineer"))
            .findFirst().orElse(null);
        ResourceLocation weapon = ids.stream().filter(id -> Stream.of("springald", "cannon",
                "trebuchet", "mangonel", "culverin", "bombard").anyMatch(term ->
                    id.getPath().contains(term))).findFirst().orElse(null);
        helper.assertTrue(crew != null, "HYW siege_engineer not registered");
        helper.assertTrue(weapon != null, "No registered HYW siege gun/engine; inspect logged IDs");
        BannerClaim.LOGGER.info("HYW runtime verified: crew={} weapon={}", crew, weapon);
        helper.succeed();
    }

    @GameTest(template = "siege_lane", timeoutTicks = 500)
    public static void real_hyw_infantry_crosses_physical_gap(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        List<ResourceLocation> ids = hywEntities();
        ResourceLocation id = findType(ids, "warrior", "shieldman", "spear_man",
            "archer", "crossbowman", "soldier");
        helper.assertTrue(id != null, "No expected native HYW infantry entity type; inspect logged registry");
        ServerLevel level = helper.getLevel();
        // Isolated fixture: real floor, two-block-wide gap, no synthetic teleport.
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        }
        for (int x = 0; x < 15; x++) if (x != 7 && x != 8)
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12).above(64), Blocks.STONE);
        Entity entity = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        helper.assertTrue(entity instanceof Mob, "Native HYW infantry is not a Mob: " + id);
        Mob mob = (Mob) entity;
        BlockPos source = helper.absolutePos(new BlockPos(7, 1, 3)).above(64);
        BlockPos targetBlock = helper.absolutePos(new BlockPos(7, 1, 20)).above(64);
        Vec3 goal = new Vec3(targetBlock.getX() + .5, targetBlock.getY(), targetBlock.getZ() + .5);
        mob.moveTo(source.getX() + .5, source.getY(), source.getZ() + .5, 0, 0);
        mob.setPersistenceRequired();
        armTestRangedTroop(mob);
        helper.assertTrue(level.addFreshEntity(mob), "Native HYW troop failed to spawn: " + id);
        BannerClaim.LOGGER.info("HYW actual physical infantry spawned: {} class={}",
            id, mob.getClass().getName());
        String key = "lab:hyw-gametest:" + mob.getUUID();
        BannerAI.register(key, level, List.of(mob.getUUID()),
            source.getX(), source.getZ(), mob.position(), 0.0);
        BannerAI.labOrder(key, goal, true);
        double wallZ = helper.absolutePos(new BlockPos(7, 1, 12)).above(64).getZ() + .5;
        boolean[] crossed = {false};
        double[] prior = {mob.getZ()};
        helper.onEachTick(() -> {
            if (prior[0] < wallZ && mob.getZ() >= wallZ) crossed[0] = true;
            prior[0] = mob.getZ();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(mob.isAlive(), "Actual HYW troop died during movement");
            helper.assertTrue(crossed[0] && mob.distanceToSqr(goal) <= 9.0,
                "Native HYW regiment movement failed: " + id + " pos=" + mob.position()
                    + " crossed=" + crossed[0] + " goal=" + goal
                    + " ai=" + BannerAI.status());
            BannerAI.unregister(key);
            mob.discard();
        });
    }

    /**
     * NPC artillery has native HYW demolition mode enabled by default and
     * re-enabled after any external toggle. Player-controlled cannons remain
     * unchanged. A Nest of Bees battery is anti-personnel, never a breacher.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 100)
    public static void npc_kingdom_artillery_always_uses_native_destruction_mode(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        ResourceLocation cannonId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "cannon");
        ResourceLocation engineerId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "siege_engineer");
        ResourceLocation beesId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "nest_of_bees");
        Entity npcCannon = BuiltInRegistries.ENTITY_TYPE.get(cannonId).create(level);
        Entity playerCannon = BuiltInRegistries.ENTITY_TYPE.get(cannonId).create(level);
        Entity engineer = BuiltInRegistries.ENTITY_TYPE.get(engineerId).create(level);
        Entity bees = BuiltInRegistries.ENTITY_TYPE.get(beesId).create(level);
        helper.assertTrue(npcCannon != null && playerCannon != null && engineer != null && bees != null,
            "Native HYW cannon/engineer/Nest of Bees types missing");
        for (int x = 2; x <= 12; x++) for (int z = 2; z <= 9; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 5; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        BlockPos base = helper.absolutePos(new BlockPos(4, 1, 4));
        npcCannon.moveTo(base.getX() + .5, base.getY(), base.getZ() + .5);
        engineer.moveTo(base.getX() + 1.5, base.getY(), base.getZ() + 1.5);
        playerCannon.moveTo(base.getX() + 5.5, base.getY(), base.getZ() + .5);
        bees.moveTo(base.getX() + 8.5, base.getY(), base.getZ() + .5);
        helper.assertTrue(level.addFreshEntity(npcCannon)
                && level.addFreshEntity(playerCannon) && level.addFreshEntity(engineer)
                && level.addFreshEntity(bees), "HYW artillery test entities failed to spawn");
        RegimentArtilleryCrew.assign(level,
            java.util.Map.of(0, npcCannon.getUUID(), 1, engineer.getUUID()));
        helper.assertTrue(engineer.getVehicle() == npcCannon, "NPC cannon lacks native engineer");
        try {
            var read = npcCannon.getClass().getMethod("isSiegeModeEnabled");
            var write = npcCannon.getClass().getMethod("setSiegeModeEnabled", boolean.class);
            write.invoke(npcCannon, false);
            write.invoke(playerCannon, false);
            int enabled = RegimentArtilleryCrew.ensureNpcDestructionMode(level,
                java.util.Map.of(0, npcCannon.getUUID(), 1, engineer.getUUID(), 2, bees.getUUID()));
            helper.assertTrue(enabled == 1 && Boolean.TRUE.equals(read.invoke(npcCannon)),
                "NPC cannon siege mode was not enabled by production NPC policy");
            helper.assertTrue(Boolean.FALSE.equals(read.invoke(playerCannon)),
                "NPC artillery rule modified a player-controlled cannon");
            write.invoke(npcCannon, false); // Simulates a native external order resetting mode.
            enabled = RegimentArtilleryCrew.ensureNpcDestructionMode(level,
                java.util.Map.of(0, npcCannon.getUUID(), 1, engineer.getUUID(), 2, bees.getUUID()));
            helper.assertTrue(enabled == 1 && Boolean.TRUE.equals(read.invoke(npcCannon)),
                "NPC cannon demolition mode was not restored after reset");
            BannerClaim.LOGGER.info("NPC artillery native destruction mode defaults ON and reasserts after reset; player cannon and Nest of Bees unaffected");
            npcCannon.discard();
            engineer.discard();
            playerCannon.discard();
            bees.discard();
            helper.succeed();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("HYW native siege-mode API changed", ex);
        }
    }

    /**
     * Reproduce the exact SERVER states behind F4 + V (siege mode), followed
     * by a NEW position attack command. This verifies native HYW command
     * state, not that a cannonball was fired or that a wall was damaged.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 100)
    public static void real_hyw_cannon_toggles_siege_mode_before_area_order(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        ResourceLocation cannonId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "cannon");
        ResourceLocation engineerId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "siege_engineer");
        Entity cannon = BuiltInRegistries.ENTITY_TYPE.get(cannonId).create(level);
        Entity crew = BuiltInRegistries.ENTITY_TYPE.get(engineerId).create(level);
        helper.assertTrue(cannon != null && crew != null, "Real HYW cannon or engineer unavailable");
        for (int x = 4; x <= 9; x++) for (int z = 2; z <= 7; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        BlockPos at = helper.absolutePos(new BlockPos(7, 1, 4));
        BlockPos target = helper.absolutePos(new BlockPos(7, 2, 19));
        cannon.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
        crew.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 1.5);
        helper.assertTrue(level.addFreshEntity(cannon) && level.addFreshEntity(crew),
            "Native HYW cannon/engineer failed to spawn");
        RegimentArtilleryCrew.assign(level, java.util.Map.of(0, cannon.getUUID(), 1, crew.getUUID()));
        helper.assertTrue(crew.getVehicle() == cannon, "Real HYW artillery crew did not mount cannon");
        try {
            var enable = cannon.getClass().getMethod("setSiegeModeEnabled", boolean.class);
            var mode = cannon.getClass().getMethod("isSiegeModeEnabled");
            var order = cannon.getClass().getMethod("setPositionTarget", Vec3.class);
            var hasTarget = cannon.getClass().getMethod("hasPositionTarget");
            // First toggle ON as F4 V does. Only THEN issue an area target order.
            enable.invoke(cannon, true);
            helper.assertTrue(Boolean.TRUE.equals(mode.invoke(cannon)),
                "HYW cannon did not enter native siege mode after toggle");
            order.invoke(cannon, Vec3.atCenterOf(target));
            helper.assertTrue(Boolean.TRUE.equals(hasTarget.invoke(cannon)),
                "Area attack command was not accepted in native cannon");
            BannerClaim.LOGGER.info("HYW real cannon F4 V-equivalent mode ON and fresh target accepted: {}",
                target.toShortString());
            cannon.discard();
            crew.discard();
            helper.succeed();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("HYW native F4 siege/position command API incompatible", ex);
        }
    }

    /**
     * Real ammunition and real destruction experiment, NOT a scripted breach.
     * The only test-controlled edits create the target wall BEFORE the shot.
     * A pass demands native HYW cannon + engineer + siege toggle + position
     * order cause at least one stone wall block to become non-stone.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void native_hyw_cannon_projectile_must_damage_stone_wall(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            for (int y = 1; y <= 7; y++)
                helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        }
        java.util.List<BlockPos> targetBlocks = new java.util.ArrayList<>();
        for (int x = 4; x <= 10; x++) for (int y = 1; y <= 6; y++) {
            BlockPos pos = new BlockPos(x, y, 19);
            helper.setBlock(pos, Blocks.STONE);
            targetBlocks.add(helper.absolutePos(pos));
        }
        Entity gun = BuiltInRegistries.ENTITY_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("hundred_years_war", "cannon")).create(level);
        Entity crew = BuiltInRegistries.ENTITY_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("hundred_years_war", "siege_engineer")).create(level);
        helper.assertTrue(gun != null && crew != null, "Actual HYW cannon/crew missing");
        BlockPos from = helper.absolutePos(new BlockPos(7, 1, 3)).above(64);
        BlockPos aim = helper.absolutePos(new BlockPos(7, 3, 19)).above(64);
        gun.moveTo(from.getX() + .5, from.getY(), from.getZ() + .5, 0, 0);
        crew.moveTo(from.getX() + 1.5, from.getY(), from.getZ() + 1.5);
        helper.assertTrue(level.addFreshEntity(gun) && level.addFreshEntity(crew),
            "HYW cannon/crew failed to spawn");
        RegimentArtilleryCrew.assign(level,
            java.util.Map.of(0, gun.getUUID(), 1, crew.getUUID()));
        helper.assertTrue(crew.getVehicle() == gun, "Real HYW cannon has no crew");
        try {
            gun.getClass().getMethod("setSiegeModeEnabled", boolean.class).invoke(gun, true);
            boolean siegeOn = Boolean.TRUE.equals(gun.getClass()
                .getMethod("isSiegeModeEnabled").invoke(gun));
            helper.assertTrue(siegeOn, "Native HYW cannon siege toggle was not enabled");
            var canFire = gun.getClass().getMethod("canFireAtPosition", Vec3.class);
            var attack = gun.getClass().getMethod("setPositionTarget", Vec3.class);
            Vec3 area = Vec3.atCenterOf(aim);
            BannerClaim.LOGGER.info("Native HYW cannon test: siegeMode={}, canFireAtPosition={}, target={} distance={}",
                siegeOn, canFire.invoke(gun, area), aim.toShortString(), gun.position().distanceTo(area));
            // Just as with F4: toggle V first, issue the actual native position order next.
            attack.invoke(gun, area);
            helper.assertTrue(Boolean.TRUE.equals(gun.getClass()
                .getMethod("hasPositionTarget").invoke(gun)),
                "Native HYW position order was rejected");
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Native HYW cannon siege/position API incompatible", ex);
        }
        final int[] observedProjectiles = {0};
        helper.onEachTick(() -> {
            int n = level.getEntitiesOfClass(Entity.class,
                new net.minecraft.world.phys.AABB(from).inflate(28, 12, 28),
                e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()
                    .equals("hundred_years_war:cannonball")).size();
            observedProjectiles[0] = Math.max(observedProjectiles[0], n);
        });
        helper.runAtTickTime(1100, () -> BannerClaim.LOGGER.warn(
            "HYW native cannon test status: crew={}, gunAlive={}, projectilesObserved={}, targetWallBlocksRemaining={}/{}",
            crew.getVehicle() == gun, gun.isAlive(), observedProjectiles[0],
            targetBlocks.stream().filter(pos -> level.getBlockState(pos).is(Blocks.STONE)).count(),
            targetBlocks.size()));
        helper.succeedWhen(() -> {
            long remaining = targetBlocks.stream()
                .filter(pos -> level.getBlockState(pos).is(Blocks.STONE)).count();
            helper.assertTrue(remaining < targetBlocks.size(),
                "No native HYW cannon terrain breach yet: wall still "
                    + remaining + "/" + targetBlocks.size() + " stone; crewMounted="
                    + (crew.getVehicle() == gun) + " cannonballsObserved=" + observedProjectiles[0]);
            BannerClaim.LOGGER.info("HYW cannon actually breached stone: {}/{} blocks removed",
                targetBlocks.size() - remaining, targetBlocks.size());
            crew.discard();
            gun.discard();
        });
    }

    /**
     * Complete real HYW breach-to-movement chain. The test NEVER removes wall
     * blocks after combat starts. A real cannon must first open at least two
     * blocks of headroom, then a real HYW warrior controlled by BannerAI must
     * physically cross that exact new gap.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1800)
    public static void native_hyw_cannon_breach_allows_real_warrior_to_cross(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            for (int y = 1; y <= 7; y++)
                helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        }
        // A fully closed 15-wide, 4-high stone cross-wall: no initial hole.
        for (int x = 0; x < 15; x++) for (int y = 1; y <= 4; y++)
            helper.setBlock(new BlockPos(x, y, 19).above(64), Blocks.STONE);
        Entity gun = BuiltInRegistries.ENTITY_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("hundred_years_war", "cannon")).create(level);
        Entity engineer = BuiltInRegistries.ENTITY_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("hundred_years_war", "siege_engineer")).create(level);
        helper.assertTrue(gun != null && engineer != null, "Native HYW cannon and crew unavailable");
        BlockPos cannonPos = helper.absolutePos(new BlockPos(7, 1, 3)).above(64);
        BlockPos aim = helper.absolutePos(new BlockPos(7, 2, 19)).above(64);
        gun.moveTo(cannonPos.getX() + .5, cannonPos.getY(), cannonPos.getZ() + .5, 0, 0);
        engineer.moveTo(cannonPos.getX() + 1.5, cannonPos.getY(), cannonPos.getZ() + 1.5);
        helper.assertTrue(level.addFreshEntity(gun) && level.addFreshEntity(engineer),
            "Native cannon and engineer could not spawn");
        RegimentArtilleryCrew.assign(level,
            java.util.Map.of(0, gun.getUUID(), 1, engineer.getUUID()));
        helper.assertTrue(engineer.getVehicle() == gun,
            "Cannot test cannon demolition without an actual mounted HYW engineer");

        final java.lang.reflect.Method toggle;
        final java.lang.reflect.Method retarget;
        try {
            toggle = gun.getClass().getMethod("setSiegeModeEnabled", boolean.class);
            retarget = gun.getClass().getMethod("setPositionTarget", Vec3.class);
            toggle.invoke(gun, true);
            retarget.invoke(gun, Vec3.atCenterOf(aim));
            helper.assertTrue(Boolean.TRUE.equals(gun.getClass()
                .getMethod("hasPositionTarget").invoke(gun)),
                "Native HYW cannon did not accept a fresh siege-mode position order");
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Native HYW F4 V/area-attack API mismatch", ex);
        }

        final SiegePhysicalTrace trace = new SiegePhysicalTrace(helper);
        Entity[] soldier = {null};
        String[] regiment = {null};
        boolean[] breached = {false}, crossed = {false};
        long[] breachTick = {-1L};
        int[] retargets = {0};
        double[] previousZ = {Double.NaN};
        BlockPos[] goal = {helper.absolutePos(new BlockPos(7, 1, 22)).above(64)};
        double wallZ = helper.absolutePos(new BlockPos(7, 1, 19)).above(64).getZ() + .5;
        helper.onEachTick(() -> {
            trace.capture(gun, engineer, soldier[0]);
            if (!breached[0] && helper.getTick() > 0 && helper.getTick() % 180 == 0) {
                // Aim subsequent real volleys at remaining obstruction rather
                // than expecting one stochastic blast to open a complete door.
                // This retargets a native HYW weapon; it NEVER edits terrain.
                BlockPos next = null;
                int leastBlocked = Integer.MAX_VALUE;
                for (int x = 6; x <= 9; x++) {
                    int obstructed = 0;
                    for (int y = 1; y <= 2; y++)
                        if (!level.getBlockState(helper.absolutePos(new BlockPos(x, y, 19)).above(64)).isAir()) obstructed++;
                    if (obstructed == 0) continue;
                    // Prefer a column already partially opened, with solid footing.
                    if (level.getBlockState(helper.absolutePos(new BlockPos(x, 0, 19)).above(64)).isAir()) continue;
                    if (obstructed < leastBlocked) {
                        leastBlocked = obstructed;
                        int y = level.getBlockState(helper.absolutePos(new BlockPos(x, 1, 19)).above(64)).isAir() ? 2 : 1;
                        next = helper.absolutePos(new BlockPos(x, y, 19)).above(64);
                    }
                }
                if (next != null) {
                    try {
                        toggle.invoke(gun, true);
                        retarget.invoke(gun, Vec3.atCenterOf(next));
                        retargets[0]++;
                        trace.note(helper.getTick(), "artillery_retarget", "Native HYW cannon retargeted remaining stone");
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException("HYW re-aim after incomplete breach failed", ex);
                    }
                }
            }
            if (!breached[0]) {
                // Any x near the target is acceptable, but head + feet must
                // truly be clear. This is actual post-shot world collision.
                for (int x = 6; x <= 9; x++) {
                    if (!level.getBlockState(helper.absolutePos(new BlockPos(x, 1, 19)).above(64)).isAir()
                        || !level.getBlockState(helper.absolutePos(new BlockPos(x, 2, 19)).above(64)).isAir()
                        || level.getBlockState(helper.absolutePos(new BlockPos(x, 0, 19)).above(64)).isAir())
                        continue;
                    breached[0] = true;
                    breachTick[0] = helper.getTick();
                    trace.note(breachTick[0], "breach_opened", "Actual HYW cannon fire cleared a two-high passage through the stone wall");
                    try {
                        // Coordinated army doctrine: cease artillery once an
                        // actually usable corridor exists.
                        toggle.invoke(gun, false);
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException("HYW siege-mode disable failed", ex);
                    }
                    Entity created = BuiltInRegistries.ENTITY_TYPE.get(
                        ResourceLocation.fromNamespaceAndPath("hundred_years_war", "warrior")).create(level);
                    helper.assertTrue(created instanceof Mob, "Actual native HYW warrior missing");
                    Mob warrior = (Mob) created;
                    // Approach from precisely the opening's column so the
                    // path test examines the actual created corridor.
                    goal[0] = helper.absolutePos(new BlockPos(x, 1, 22)).above(64);
                    trace.setGoal(x, 22);
                    BlockPos staging = helper.absolutePos(new BlockPos(x, 1, 12)).above(64);
                    warrior.moveTo(staging.getX() + .5, staging.getY(), staging.getZ() + .5, 0, 0);
                    warrior.setPersistenceRequired();
                    helper.assertTrue(level.addFreshEntity(warrior), "Native HYW warrior failed to spawn after breach");
                    soldier[0] = warrior;
                    previousZ[0] = warrior.getZ();
                    regiment[0] = "lab:hyw-breach:" + warrior.getUUID();
                    BannerAI.register(regiment[0], level, List.of(warrior.getUUID()),
                        staging.getX(), staging.getZ(), warrior.position(), 0.0);
                    BannerAI.labOrder(regiment[0], Vec3.atCenterOf(goal[0]), true);
                    trace.note(helper.getTick(), "infantry_order", "Real HYW warrior ordered through cannon-created wall opening");
                    BannerClaim.LOGGER.info("Real HYW projectile opened foot-and-head passage at {} on tick {}. Ordered real HYW warrior through.",
                        helper.absolutePos(new BlockPos(x, 1, 19)).above(64).toShortString(), breachTick[0]);
                    break;
                }
            }
            if (soldier[0] != null) {
                Entity walker = soldier[0];
                if (previousZ[0] < wallZ && walker.getZ() >= wallZ
                    && Math.abs(walker.getX() - helper.absolutePos(new BlockPos(7, 1, 19)).above(64).getX() - 0.5) < 3.5)
                    {
                        crossed[0] = true;
                        trace.note(helper.getTick(), "infantry_crossed", "Real HYW warrior physically crossed the wall plane");
                    }
                previousZ[0] = walker.getZ();
            }
        });
        // Always keep a replay when the physical trial does not complete.
        helper.runAtTickTime(1770, () -> trace.finish("failed_or_unfinished"));
        helper.runAtTickTime(1650, () -> BannerClaim.LOGGER.warn(
            "Real HYW breach/advance status: cannonMounted={}, gunAlive={}, opening={}, soldierSpawned={}, crossed={}, tick={}, retargets={}, unitPos={}, goal={}, AI={}",
            engineer.getVehicle() == gun, gun.isAlive(), breached[0], soldier[0] != null, crossed[0], breachTick[0], retargets[0],
            soldier[0] == null ? "none" : soldier[0].position(), goal[0], BannerAI.status()));
        helper.succeedWhen(() -> {
            helper.assertTrue(breached[0], "Native HYW cannon has not opened any valid two-high path");
            helper.assertTrue(soldier[0] != null && soldier[0].isAlive(),
                "Actual HYW warrior not alive after opening");
            helper.assertTrue(crossed[0], "HYW warrior did not physically cross cannon-created opening: pos="
                + soldier[0].position() + " goal=" + goal[0] + " AI=" + BannerAI.status());
            helper.assertTrue(soldier[0].distanceToSqr(Vec3.atCenterOf(goal[0])) <= 9.0,
                "HYW warrior crossed but did not reach post-breach objective: " + soldier[0].position());
            trace.capture(gun, engineer, soldier[0]);
            trace.note(helper.getTick(), "objective_reached", "Real HYW warrior reached the far-side objective");
            trace.finish("passed");
            BannerClaim.LOGGER.info("Verified actual HYW cannon breach and real infantry passage after {} ticks",
                helper.getTick() - breachTick[0]);
            BannerAI.unregister(regiment[0]);
            soldier[0].discard();
            engineer.discard();
            gun.discard();
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 250)
    public static void real_hyw_siege_engineer_uses_native_springald_seat(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        ResourceLocation gunId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "springald");
        ResourceLocation crewId = ResourceLocation.fromNamespaceAndPath("hundred_years_war", "siege_engineer");
        Entity gun = BuiltInRegistries.ENTITY_TYPE.get(gunId).create(level);
        Entity engineer = BuiltInRegistries.ENTITY_TYPE.get(crewId).create(level);
        helper.assertTrue(gun != null && engineer != null,
            "HYW springald and siege_engineer must instantiate");
        BlockPos at = helper.absolutePos(new BlockPos(7, 1, 6)).above(64);
        helper.setBlock(new BlockPos(7, 0, 6).above(64), Blocks.STONE);
        helper.setBlock(new BlockPos(8, 0, 6).above(64), Blocks.STONE);
        gun.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
        engineer.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + .5);
        helper.assertTrue(level.addFreshEntity(gun) && level.addFreshEntity(engineer),
            "HYW gun and native engineer failed to spawn");
        // Production crew assignment; do not substitute a fake test mount.
        RegimentArtilleryCrew.assign(level, java.util.Map.of(0, gun.getUUID(), 1, engineer.getUUID()));
        helper.succeedWhen(() -> {
            helper.assertTrue(gun.isAlive() && engineer.isAlive(),
                "Native HYW gun or siege engineer did not survive the test");
            helper.assertTrue(engineer.getVehicle() == gun,
                "Production crew assignment did not mount native engineer into the HYW gun: gun="
                    + gun.getClass().getName() + " passengers=" + gun.getPassengers()
                    + " engineerVehicle=" + engineer.getVehicle());
            BannerClaim.LOGGER.info("HYW native crew/seat verified: gun={} engineer={}",
                gunId, crewId);
            engineer.discard();
            gun.discard();
        });
    }


    /**
     * Concurrent GameTest fixtures exercise actual multi-regiment HYW movement.
     * The pre-existing wall opening isolates troop coordination/pathing from
     * the separate native-cannon demolition experiment.
     */
    private static void multiRegimentPhysicalAssault(GameTestHelper helper, String scenario, String[] types) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++)
            for (int y = 1; y <= 5; y++) helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        for (int x = 0; x < 15; x++) if (x < 5 || x > 9)
            for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 14).above(64), Blocks.STONE);
        java.util.List<Mob> troops = new java.util.ArrayList<>();
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("hundred_years_war", types[i]);
            Entity spawned = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            helper.assertTrue(spawned instanceof Mob, "Missing physical HYW troop " + id);
            Mob mob = (Mob) spawned;
            int x = 6 + i % 3;
            BlockPos at = helper.absolutePos(new BlockPos(x, 1, 3 + i / 3 * 2)).above(64);
            mob.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            mob.setPersistenceRequired();
            armTestRangedTroop(mob);
            helper.assertTrue(level.addFreshEntity(mob), "Failed to spawn actual HYW " + id);
            troops.add(mob);
            String key = "lab:physical-mixed:" + scenario + ":" + mob.getUUID();
            keys.add(key);
            BannerAI.register(key, level, List.of(mob.getUUID()),
                at.getX(), at.getZ(), mob.position(), 0.0);
            BlockPos target = helper.absolutePos(new BlockPos(x, 1, 20)).above(64);
            BannerAI.labOrder(key, Vec3.atCenterOf(target), true);
        }
        BannerClaim.LOGGER.info("PHYSICAL_MULTI_REGIMENT_START scenario={} realHYWTypes={} uuids={}",
            scenario, java.util.Arrays.toString(types), troops.stream().map(Entity::getUUID).toList());
        helper.succeedWhen(() -> {
            long reached = troops.stream().filter(m -> m.isAlive()
                && m.getZ() >= helper.absolutePos(new BlockPos(7, 1, 18)).above(64).getZ()).count();
            helper.assertTrue(reached == troops.size(),
                "Physical " + scenario + " reached=" + reached + "/" + troops.size()
                    + " positions=" + troops.stream().map(Entity::position).toList()
                    + " AI=" + BannerAI.status());
            BannerClaim.LOGGER.info("PHYSICAL_MULTI_REGIMENT_PASS scenario={} arrived={}/{}",
                scenario, reached, troops.size());
            for (String key : keys) BannerAI.unregister(key);
            troops.forEach(Entity::discard);
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 1000)
    public static void physical_three_warrior_regiments_assault(GameTestHelper helper) {
        multiRegimentPhysicalAssault(helper, "three_warriors",
            new String[]{"warrior", "warrior", "warrior"});
    }

    @GameTest(template = "siege_lane", timeoutTicks = 1000)
    public static void physical_mixed_warrior_archer_regiments_assault(GameTestHelper helper) {
        multiRegimentPhysicalAssault(helper, "warriors_archer",
            new String[]{"warrior", "archer", "warrior"});
    }

    @GameTest(template = "siege_lane", timeoutTicks = 1000)
    public static void physical_mixed_warrior_crossbow_regiments_assault(GameTestHelper helper) {
        multiRegimentPhysicalAssault(helper, "warriors_crossbow",
            new String[]{"warrior", "crossbowman", "warrior"});
    }


    /**
     * Real-entity battalion-versus-battalion combat fixture. This is deliberately
     * NOT reported as an NPC claim conquest: the small siege_lane template cannot
     * accommodate a full central chunk keep or production NPC flag progression.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void physical_battalion_vs_battalion_fortified_hold(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++)
            for (int y = 1; y <= 8; y++) helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        // Square defensive enclosure, four elevated corners and a compact keep.
        for (int x = 1; x <= 13; x++) for (int z = 9; z <= 22; z++) {
            boolean wall = x == 1 || x == 13 || z == 9 || z == 22;
            if (wall) for (int y = 1; y <= 4; y++)
                helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.STONE);
        }
        for (int x = 5; x <= 9; x++) for (int z = 14; z <= 18; z++)
            for (int y = 1; y <= 6; y++) helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.STONE);
        for (int x = 6; x <= 8; x++) for (int y = 1; y <= 3; y++)
            helper.setBlock(new BlockPos(x, y, 12).above(64), Blocks.AIR);
        for (int x : new int[]{1, 13}) for (int z : new int[]{9, 22})
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                helper.setBlock(new BlockPos(x + dx, 5, z + dz).above(64), Blocks.STONE);
        final SiegePhysicalTrace trace = new SiegePhysicalTrace(helper, "battalion_vs_battalion_fortified_hold", 15, 24, 64);
        java.util.List<Mob> attackers = new java.util.ArrayList<>();
        java.util.List<Mob> defenders = new java.util.ArrayList<>();
        java.util.List<String> regimentKeys = new java.util.ArrayList<>();
        java.util.List<Mob> attackInfantry = new java.util.ArrayList<>();
        java.util.List<Mob> attackArchers = new java.util.ArrayList<>();
        java.util.List<Mob> garrisonInfantry = new java.util.ArrayList<>();
        java.util.List<Mob> garrisonArchers = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            boolean ranged = i >= 8;
            String type = ranged ? "archer" : "warrior";
            for (int side = 0; side < 2; side++) {
                Entity e = BuiltInRegistries.ENTITY_TYPE.get(
                    ResourceLocation.fromNamespaceAndPath("hundred_years_war", type)).create(level);
                helper.assertTrue(e instanceof Mob, "Missing real HYW battalion troop " + type);
                Mob mob = (Mob) e;
                int x = side == 1 && ranged ? (i % 2 == 0 ? 1 : 13) : 3 + (i % 4) * 2;
                int z = side == 0 ? 3 + i / 4 * 2 : (ranged ? (i < 10 ? 9 : 22) : 11 + i / 4);
                int y = side == 1 && ranged ? 6 : 1;
                BlockPos at = helper.absolutePos(new BlockPos(x, y, z)).above(64);
                mob.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                mob.setPersistenceRequired();
                armTestRangedTroop(mob);
                helper.assertTrue(level.addFreshEntity(mob), "Failed spawning battalion " + side + " " + type);
                (side == 0 ? attackers : defenders).add(mob);
                (side == 0 ? (ranged ? attackArchers : attackInfantry)
                    : (ranged ? garrisonArchers : garrisonInfantry)).add(mob);
            }
        }
        // Actual battalion regiments, not one independent pathfinder for
        // every soldier. Lab authorization explicitly makes the opponents
        // hostile without fabricating attacks, projectiles or casualties.
        for(int group=0;group<3;group++){
            java.util.List<Mob> members=group==0?attackInfantry:
                group==1?attackArchers:garrisonInfantry;
            String label=group==0?"Assault Infantry":group==1?"Assault Archers":"Garrison Infantry";
            String key="lab:battalion:"+group+":"+members.get(0).getUUID();
            Mob first=members.get(0);
            BannerAI.register(key,level,members.stream().map(Entity::getUUID).toList(),
                first.getBlockX(),first.getBlockZ(),first.position(),0.0);
            BlockPos goal=helper.absolutePos(new BlockPos(7,1,group==0?17:group==1?8:11)).above(64);
            BannerAI.labOrder(key,Vec3.atCenterOf(goal),group==0 || group==1);
            BannerAI.setLabOpponents(key,
                (group==2?attackers:defenders).stream().map(Entity::getUUID).toList());
            trace.registerRegiment(key,label,members);
            regimentKeys.add(key);
        }
        // The roof garrison remains at its physical towers; it is NOT a
        // fabricated marching regiment. Only its actual roster is recorded.
        trace.registerRegiment("fixture:garrison-roof-archers","Garrison Tower Archers",garrisonArchers);
        BannerClaim.LOGGER.info("PHYSICAL_BATTALION_START 12 attackers (8 warriors 4 archers), 12 defenders (8 warriors 4 archers); square stone hold; central keep; elevated battlements. This fixture does NOT invoke NPC flag placement.");
        helper.onEachTick(() -> trace.captureBattle(attackers, defenders));
        helper.runAfterDelay(800, () -> {
            long attackersAlive = attackers.stream().filter(Entity::isAlive).count();
            long defendersAlive = defenders.stream().filter(Entity::isAlive).count();
            long inside = attackers.stream().filter(m -> m.isAlive()
                && m.getZ() >= helper.absolutePos(new BlockPos(7, 1, 9)).above(64).getZ()).count();
            BannerClaim.LOGGER.info("PHYSICAL_BATTALION_RESULT attackerAlive={} defenderAlive={} attackersInside={} attackerPositions={} defenderPositions={}",
                attackersAlive, defendersAlive, inside,
                attackers.stream().map(Entity::position).toList(),
                defenders.stream().map(Entity::position).toList());
            trace.captureBattle(attackers, defenders);
            trace.note(helper.getTick(), "battle_summary", "Attackers alive: " + attackersAlive + ", defenders alive: " + defendersAlive + ", attackers inside: " + inside);
            trace.finish("completed_observation");
            for (String key : regimentKeys) BannerAI.unregister(key);
            attackers.forEach(Entity::discard);
            defenders.forEach(Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 80)
    public static void real_hyw_siege_implement_instantiates(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        List<ResourceLocation> ids = hywEntities();
        ResourceLocation id = findType(ids, "springald", "mangonel", "cannon",
            "trebuchet", "culverin", "bombard", "great_bombard");
        helper.assertTrue(id != null, "No expected HYW siege implement ID. Registry=" + ids);
        ServerLevel level = helper.getLevel();
        Entity engine = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        helper.assertTrue(engine != null, "Native HYW siege implement cannot instantiate: " + id);
        BlockPos at = helper.absolutePos(new BlockPos(6, 1, 5));
        engine.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
        helper.assertTrue(level.addFreshEntity(engine), "Native HYW siege implement failed to spawn: " + id);
        String methods = java.util.Arrays.stream(engine.getClass().getMethods())
            .map(m -> m.getName()).distinct()
            .filter(name -> {
                String n = name.toLowerCase(Locale.ROOT);
                return Stream.of("fire", "shoot", "seat", "crew", "target", "ammo", "attack")
                    .anyMatch(n::contains);
            }).sorted().limit(40).toList().toString();
        BannerClaim.LOGGER.info("Native HYW siege engine: {} class={} methods={}",
            id, engine.getClass().getName(), methods);
        for (Class<?> c = engine.getClass(), base = Entity.class; c != null && c != base; c = c.getSuperclass()) {
            java.util.List<String> signatures = java.util.Arrays.stream(c.getDeclaredMethods())
                .filter(m -> {
                    String n = m.getName().toLowerCase(Locale.ROOT);
                    return Stream.of("fire", "shoot", "reload", "seat", "crew",
                        "target", "ammo", "attack", "bullet", "projectile", "launch")
                        .anyMatch(n::contains);
                })
                .map(java.lang.reflect.Method::toGenericString)
                .sorted().limit(40).toList();
            if (!signatures.isEmpty()) BannerClaim.LOGGER.info(
                "HYW gun native class methods [{}]: {}", c.getName(), signatures);
        }
        engine.discard();
        helper.succeed();
    }

    /**
     * Regression for rigid-formation corner clipping. Two identical real
     * NeoForge/HYW regiments assault a stone enclosure; one has no opening.
     * A passing sealed-wall case proves the troops cannot slip through via
     * formation rotation, local steering, group-path anchor, or native motion.
     * The open-gate variant proves narrowing lets the rear ranks follow.
     *
     * This focused fixture is intentionally separate from the 384x384 battle
     * replay; it is cheap enough to run alongside the existing HYW GameTests.
     */
    private static void physicalRegimentVersusWall(GameTestHelper helper, boolean gateway) {
        if (!requireHyw(helper)) return;
        ServerLevel level = helper.getLevel();
        buildDeepBattlefieldFloor(helper, 15, 24);
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++)
            for (int y = 1; y <= 8; y++)
                helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.AIR);
        // A fully enclosed five-high stone perimeter cannot be flanked.
        for (int x = 2; x <= 12; x++) for (int z = 10; z <= 20; z++) {
            boolean perimeter = x == 2 || x == 12 || z == 10 || z == 20;
            if (perimeter && !(gateway && z == 10 && x >= 6 && x <= 8))
                for (int y = 1; y <= 5; y++)
                    helper.setBlock(new BlockPos(x, y, z).above(64), Blocks.STONE);
        }
        java.util.List<Mob> soldiers = new java.util.ArrayList<>();
        java.util.List<java.util.UUID> soldierIds = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Entity entity = BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("hundred_years_war", "warrior")).create(level);
            helper.assertTrue(entity instanceof Mob, "Required real HYW warrior not registered");
            Mob soldier = (Mob) entity;
            BlockPos start = helper.absolutePos(
                new BlockPos(4 + (i % 4) * 2, 1, 3 + (i / 4) * 2)).above(64);
            soldier.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5, 0, 0);
            soldier.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(soldier), "Failed to spawn real HYW formation member");
            soldiers.add(soldier);
            soldierIds.add(soldier.getUUID());
        }
        String key = "lab:wall-regression:" + (gateway ? "gate:" : "sealed:") + soldierIds.get(0);
        BlockPos start = helper.absolutePos(new BlockPos(7, 1, 5)).above(64);
        BlockPos goal = helper.absolutePos(new BlockPos(7, 1, 16)).above(64);
        BannerAI.register(key, level, soldierIds, start.getX(), start.getZ(),
            Vec3.atCenterOf(start), 0.0);
        BannerAI.labOrder(key, new Vec3(goal.getX() + .5, goal.getY(), goal.getZ() + .5), true);
        BlockPos insideMin = helper.absolutePos(new BlockPos(3, 1, 11)).above(64);
        BlockPos insideMax = helper.absolutePos(new BlockPos(11, 1, 19)).above(64);
        helper.onEachTick(() -> {
            for (Mob soldier : soldiers) {
                if (!soldier.isAlive()) continue;
                // Validate entire hitbox, not merely the blue marker/leader.
                helper.assertTrue(!level.getBlockCollisions(soldier,
                    soldier.getBoundingBox().inflate(-.025)).iterator().hasNext(),
                    "Real HYW soldier overlapped a solid wall during rotation: "
                        + soldier.position());
                boolean inside = soldier.getX() >= insideMin.getX()
                    && soldier.getX() <= insideMax.getX() + 1
                    && soldier.getZ() >= insideMin.getZ()
                    && soldier.getZ() <= insideMax.getZ() + 1;
                if (!gateway) helper.assertTrue(!inside,
                    "Sealed stone wall penetrated by regiment at tick "
                        + helper.getTick() + ": " + soldier.position());
            }
        });
        helper.runAfterDelay(gateway ? 1050 : 700, () -> {
            long entered = soldiers.stream().filter(Mob::isAlive)
                .filter(soldier -> soldier.getX() >= insideMin.getX()
                    && soldier.getX() <= insideMax.getX() + 1
                    && soldier.getZ() >= insideMin.getZ()
                    && soldier.getZ() <= insideMax.getZ() + 1).count();
            int wallBlocks = 0;
            for (int y = 1; y <= 5; y++)
                for (int x = 6; x <= 8; x++)
                    if (level.getBlockState(helper.absolutePos(
                        new BlockPos(x, y, 10)).above(64)).is(Blocks.STONE)) wallBlocks++;
            helper.assertTrue(wallBlocks == (gateway ? 0 : 15),
                "Unexpected wall destruction in formation-only regression");
            helper.assertTrue(gateway ? entered >= 8 : entered == 0,
                "Regiment crossing test " + (gateway ? "gate" : "sealed")
                    + " arrived=" + entered + "/12"
                    + " positions=" + soldiers.stream().map(Entity::position).toList()
                    + " AI=" + BannerAI.status());
            BannerClaim.LOGGER.info("PHYSICAL_REGIMENT_WALL_PASS variant={} arrived={}/12; real HYW bounding boxes remained collision-safe",
                gateway ? "three-wide-gate" : "sealed", entered);
            BannerAI.unregister(key);
            soldiers.forEach(Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 900)
    public static void physical_twelve_warriors_cannot_cross_sealed_stone_wall(GameTestHelper helper) {
        physicalRegimentVersusWall(helper, false);
    }

    @GameTest(template = "siege_lane", timeoutTicks = 1250)
    public static void physical_twelve_warriors_use_three_wide_gateway(GameTestHelper helper) {
        physicalRegimentVersusWall(helper, true);
    }

    /**
     * Physical battlefield-general sight regression. The commander has three
     * real HYW eyes, a pair of visible hostile mobs, a hostile behind a solid
     * wall, and a neutral cow. ONLY the commander surveys, chooses one opposing
     * force, and distributes attack targets. No synthetic combat or wall edits.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 120)
    public static void physical_commander_detects_visible_enemies_not_through_stone(GameTestHelper helper) {
        if (!requireHyw(helper)) return;
        ServerLevel level=helper.getLevel();
        buildDeepBattlefieldFloor(helper,15,24);
        for(int x=0;x<15;x++)for(int z=0;z<24;z++)
            for(int y=1;y<=7;y++)
                helper.setBlock(new BlockPos(x,y,z).above(64),Blocks.AIR);
        for(int x=0;x<15;x++)for(int y=1;y<=5;y++)
            helper.setBlock(new BlockPos(x,y,12).above(64),Blocks.STONE);
        java.util.List<Mob> eyes=new java.util.ArrayList<>();
        for(int i=0;i<3;i++){
            Entity created=BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("hundred_years_war","warrior")).create(level);
            helper.assertTrue(created instanceof Mob,"Real HYW warrior missing");
            Mob troop=(Mob)created;
            BlockPos p=helper.absolutePos(new BlockPos(6+i,1,5+i)).above(64);
            troop.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            troop.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(troop),"Failed to spawn HYW sight observer");
            eyes.add(troop);
        }
        java.util.List<Mob> near=new java.util.ArrayList<>();
        for(int i=0;i<2;i++){
            Mob enemy=EntityType.HUSK.create(level);
            helper.assertTrue(enemy!=null,"Missing vanilla hostile test entity");
            BlockPos p=helper.absolutePos(new BlockPos(5+i,1,9)).above(64);
            enemy.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            enemy.setNoAi(true);enemy.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(enemy),"Failed to spawn visible hostile");
            near.add(enemy);
        }
        Mob hidden=EntityType.HUSK.create(level);
        helper.assertTrue(hidden!=null,"Missing hidden hostile");
        BlockPos behind=helper.absolutePos(new BlockPos(7,1,17)).above(64);
        hidden.moveTo(behind.getX()+.5,behind.getY(),behind.getZ()+.5,0,0);
        hidden.setNoAi(true);hidden.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(hidden),"Failed spawning hidden hostile");
        Mob cow=EntityType.COW.create(level);
        helper.assertTrue(cow!=null,"Missing neutral cow");
        BlockPos peaceful=helper.absolutePos(new BlockPos(9,1,9)).above(64);
        cow.moveTo(peaceful.getX()+.5,peaceful.getY(),peaceful.getZ()+.5,0,0);
        cow.setNoAi(true);cow.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(cow),"Failed spawning neutral bystander");

        String key="npc:commander-test:"+eyes.get(0).getUUID();
        java.util.UUID ally=java.util.UUID.randomUUID();
        java.util.List<RegimentBattlefieldGeneral.Force> forces=List.of(
            new RegimentBattlefieldGeneral.Force(key,ally,
                eyes.stream().map(Entity::getUUID).toList(),true,false,false),
            new RegimentBattlefieldGeneral.Force("enemy-visible",
                java.util.UUID.randomUUID(),
                near.stream().map(Entity::getUUID).toList(),false,false,false),
            new RegimentBattlefieldGeneral.Force("enemy-hidden",
                java.util.UUID.randomUUID(),
                List.of(hidden.getUUID()),false,false,false));
        BlockPos anchor=helper.absolutePos(new BlockPos(7,1,6)).above(64);
        BannerAI.register(key,level,eyes.stream().map(Entity::getUUID).toList(),
            anchor.getX(),anchor.getZ(),Vec3.atCenterOf(anchor),0.0);
        helper.runAfterDelay(5,()->{
            int centerX=anchor.getX(),centerZ=helper.absolutePos(
                new BlockPos(7,1,12)).above(64).getZ();
            RegimentBattlefieldGeneral.SightReport picture=
                RegimentBattlefieldGeneral.observe(level,centerX,centerZ,forces);
            var threats=picture.seenBySide.getOrDefault(ally.toString(),java.util.Map.of());
            helper.assertTrue(threats.containsKey("enemy-visible"),
                "General missed a real visible enemy regiment");
            helper.assertTrue(threats.get("enemy-visible").members.size()==2,
                "General did not recognize both soldiers of visible hostile force");
            helper.assertTrue(!threats.containsKey("enemy-hidden"),
                "General saw through a completely sealed five-high stone wall");
            helper.assertTrue(threats.values().stream().noneMatch(
                seen->seen.members.contains(cow.getUUID())),
                "General misidentified a neutral animal as hostile");
            var decision=RegimentBattlefieldGeneral.command(level,centerX,centerZ,forces);
            helper.assertTrue("enemy-visible".equals(decision.assignedEnemyForces.get(key)),
                "General failed to assign the visible hostile force");
            helper.assertTrue(eyes.stream().anyMatch(mob->mob.getTarget()!=null
                && near.stream().anyMatch(enemy->enemy.getUUID().equals(mob.getTarget().getUUID()))),
                "General did not distribute a physical native-HYW attack target");
            BannerClaim.LOGGER.info("PHYSICAL_GENERAL_SIGHT_PASS visible={} hiddenExcluded=true neutralExcluded=true assignment={}",
                threats.get("enemy-visible").members.size(),decision.assignedEnemyForces.get(key));
            BannerAI.unregister(key);
            eyes.forEach(Entity::discard);
            near.forEach(Entity::discard);
            hidden.discard();cow.discard();
            helper.succeed();
        });
    }
}
