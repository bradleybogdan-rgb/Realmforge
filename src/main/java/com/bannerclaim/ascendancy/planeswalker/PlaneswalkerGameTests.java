package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ascendancy.progression.Progress;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("bannerclaim")
@PrefixGameTestTemplate(false)
public final class PlaneswalkerGameTests {
    @GameTest(template = "lycanthrope_trail_test")
    public static void riftStepMovesAlongSafePathAndChargesOnce(GameTestHelper test) {
        FakePlayer player = placePlayer(test);
        Vec3 start = player.position();
        test.assertTrue(!Planeswalker.castRiftStep(player), "Unawakened player cast Rift Step");
        test.assertTrue(Planeswalker.beginTrial(player), "Trial rejected a fresh player");
        test.assertTrue(Planeswalker.castRiftStep(player), "Safe wilderness path was denied");
        test.assertTrue(start.distanceToSqr(player.position()) >= 16, "Player did not traverse the safe path");
        PlanarState saved = Progress.load(player).planar;
        test.assertTrue(saved.resources().charge() == 88 && saved.resources().instability() == 8, "Wrong stored meters");
        test.assertTrue(!Planeswalker.castRiftStep(player), "An immediate replay passed the cooldown");
        test.assertTrue(Progress.load(player).planar.equals(saved), "A denied replay changed resources");
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void riftStepRejectsWallWithoutCharging(GameTestHelper test) {
        FakePlayer player = placePlayer(test);
        Vec3 start = player.position();
        test.setBlock(new BlockPos(2, 2, 2), Blocks.STONE);
        test.setBlock(new BlockPos(2, 3, 2), Blocks.STONE);
        test.assertTrue(Planeswalker.beginTrial(player), "Trial rejected a fresh player");
        test.assertTrue(!Planeswalker.castRiftStep(player), "Phase bypassed a wall");
        test.assertTrue(player.position().equals(start) && Progress.load(player).planar.resources().charge() == 100,
                "Failed cast moved the player or spent charge");
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void alignmentCostsChargeAndRequiresTheSameSite(GameTestHelper test) {
        FakePlayer player = placePlayer(test);
        BlockPos anchor = new BlockPos(2, 2, 3);
        test.setBlock(anchor, Blocks.LODESTONE);
        Vec3 aim = test.absolutePos(anchor).getCenter().subtract(player.getEyePosition());
        player.setXRot((float)Math.toDegrees(Math.atan2(-aim.y, aim.horizontalDistance())));
        test.assertTrue(Planeswalker.beginTrial(player), "Trial rejected a fresh player");
        try {
            test.assertTrue(PlanarAlignment.start(player) == 1, "Visible wilderness lodestone was denied");
            PlanarState started = Progress.load(player).planar;
            test.assertTrue(started.resources().charge() == 90, "Alignment start spent the wrong charge");
            test.assertTrue(PlanarAlignment.start(player) == 0, "Alignment start ignored its cooldown");
            test.assertTrue(PlanarAlignment.turn(player, 0) == 1, "An eligible rotation failed");
            test.setBlock(anchor, Blocks.AIR);
            test.assertTrue(PlanarAlignment.seal(player) == 0, "Alignment sealed after its site disappeared");
            test.assertTrue(Progress.load(player).planar.equals(started), "A stale puzzle changed stored resources");
            test.succeed();
        } finally {
            PlanarAlignment.clear(player);
        }
    }

    private static FakePlayer placePlayer(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "PlaneswalkerTest")) {
            @Override
            public void teleportTo(double x, double y, double z) {
                moveTo(x, y, z, getYRot(), getXRot());
            }
        };
        for (int z = 1; z <= 7; z++) {
            test.setBlock(new BlockPos(2, 1, z), Blocks.STONE);
            test.setBlock(new BlockPos(2, 2, z), Blocks.AIR);
            test.setBlock(new BlockPos(2, 3, z), Blocks.AIR);
        }
        Vec3 origin = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 1)));
        Vec3 forward = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))).subtract(origin);
        float yaw = (float)Math.toDegrees(Math.atan2(-forward.x, forward.z));
        player.moveTo(origin.x, origin.y, origin.z, yaw, 0);
        return player;
    }
}
