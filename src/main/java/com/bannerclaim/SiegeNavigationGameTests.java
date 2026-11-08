package com.bannerclaim;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real-server, disposable Minecraft physics tests. These do NOT simulate HYW
 * artillery, wall destruction, red-banner permissions or KOTH outcomes.
 *
 * The test actually spawns a Minecraft Mob, registers it under production
 * BannerAI / BannerPath, and checks physical movement through a wall opening.
 */
@GameTestHolder(BannerClaim.MODID)
@PrefixGameTestTemplate(false)
public final class SiegeNavigationGameTests {
    private SiegeNavigationGameTests() {}

    @GameTest(template = "siege_lane", timeoutTicks = 450)
    public static void infantry_passes_existing_wall_gap(GameTestHelper helper) {
        runCorridor(helper, false);
    }

    @GameTest(template = "siege_lane", timeoutTicks = 450)
    public static void infantry_uses_newly_opened_wall_gap(GameTestHelper helper) {
        runCorridor(helper, true);
    }

    private static void runCorridor(GameTestHelper helper, boolean delayedOpening) {
        ServerLevel level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(7, 1, 3));
        BlockPos goal = helper.absolutePos(new BlockPos(7, 1, 20));
        BlockPos wall = helper.absolutePos(new BlockPos(7, 1, 12));
        if (delayedOpening) {
            // This is a controlled TEST-FIXTURE block edit, not HYW artillery.
            for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
        }
        Vindicator soldier = new Vindicator(EntityType.VINDICATOR, level);
        soldier.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5, 0, 0);
        soldier.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(soldier), "Failed to spawn a real physical test soldier");
        String key = "lab:gametest:" + soldier.getUUID();
        Vec3 target = new Vec3(goal.getX() + .5, goal.getY(), goal.getZ() + .5);
        Vec3 origin = soldier.position();
        double dx = target.x - origin.x, dz = target.z - origin.z;
        BannerAI.register(key, level, List.of(soldier.getUUID()), start.getX(), start.getZ(),
            origin, Math.atan2(dx, dz));
        BannerAI.labOrder(key, target, true);

        // Check movement through the wall plane, not just the final destination.
        boolean[] crossed = {false};
        double length = Math.hypot(dx, dz);
        double wallAlong = ((wall.getX() + .5 - origin.x) * dx
            + (wall.getZ() + .5 - origin.z) * dz) / length;
        double[] previous = {-1.0};
        helper.onEachTick(() -> {
            if (!soldier.isAlive()) return;
            double along = ((soldier.getX() - origin.x) * dx
                + (soldier.getZ() - origin.z) * dz) / length;
            double lateral = Math.abs((soldier.getX() - wall.getX() - .5) * dz
                - (soldier.getZ() - wall.getZ() - .5) * dx) / length;
            if (previous[0] < wallAlong && along >= wallAlong && lateral <= 2.1)
                crossed[0] = true;
            previous[0] = along;
        });
        if (delayedOpening) {
            helper.runAtTickTime(100, () -> {
                for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
                    helper.setBlock(new BlockPos(x, y, 12), Blocks.AIR);
            });
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(soldier.isAlive(), "Physicalized soldier died during the navigation test");
            helper.assertTrue(crossed[0], "Soldier did not physically cross the wall opening");
            helper.assertTrue(soldier.distanceToSqr(target) <= 9.0,
                "Soldier has not actually reached the target beyond the wall");
            BannerAI.unregister(key);
            soldier.discard();
        });
    }
}
