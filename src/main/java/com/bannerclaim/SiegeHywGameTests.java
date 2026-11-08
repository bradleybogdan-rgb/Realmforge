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
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        for (int x = 0; x < 15; x++) if (x != 7 && x != 8)
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
        Entity entity = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        helper.assertTrue(entity instanceof Mob, "Native HYW infantry is not a Mob: " + id);
        Mob mob = (Mob) entity;
        BlockPos source = helper.absolutePos(new BlockPos(7, 1, 3));
        BlockPos targetBlock = helper.absolutePos(new BlockPos(7, 1, 20));
        Vec3 goal = new Vec3(targetBlock.getX() + .5, targetBlock.getY(), targetBlock.getZ() + .5);
        mob.moveTo(source.getX() + .5, source.getY(), source.getZ() + .5, 0, 0);
        mob.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(mob), "Native HYW troop failed to spawn: " + id);
        BannerClaim.LOGGER.info("HYW actual physical infantry spawned: {} class={}",
            id, mob.getClass().getName());
        String key = "lab:hyw-gametest:" + mob.getUUID();
        BannerAI.register(key, level, List.of(mob.getUUID()),
            source.getX(), source.getZ(), mob.position(), 0.0);
        BannerAI.labOrder(key, goal, true);
        double wallZ = helper.absolutePos(new BlockPos(7, 1, 12)).getZ() + .5;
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
        BlockPos at = helper.absolutePos(new BlockPos(7, 1, 6));
        helper.setBlock(new BlockPos(7, 0, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(8, 0, 6), Blocks.STONE);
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
}
