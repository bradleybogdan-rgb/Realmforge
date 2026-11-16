package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ascendancy.progression.Progress;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("bannerclaim")
@PrefixGameTestTemplate(false)
public final class SlipstreamGameTests {
    @GameTest(template = "lycanthrope_trail_test")
    public static void gapStudyAndAnchorAuthorizeTheSlipstreamTree(GameTestHelper test) {
        FakePlayer player = floor(test);
        trial(test, player);
        test.setBlock(new BlockPos(2, 1, 3), Blocks.AIR);
        test.setBlock(new BlockPos(2, 1, 4), Blocks.AIR);
        test.assertTrue(Planeswalker.castRiftStep(player), "Rift Step failed to cross a surveyed gap");
        test.assertTrue(Progress.load(player).achievements.contains(Slipstream.GAP_STUDY), "Gap Study missing");
        test.assertTrue(!Slipstream.configure(player, "learn_slipstream", "").success(), "Learned away from a lodestone");
        BlockPos anchor = new BlockPos(2, 2, 9);
        test.setBlock(anchor, Blocks.LODESTONE);
        Vec3 look = test.absolutePos(anchor).getCenter().subtract(player.getEyePosition());
        player.setXRot((float)Math.toDegrees(Math.atan2(-look.y, look.horizontalDistance())));
        test.assertTrue(Slipstream.configure(player, "learn_slipstream", "").success(), "Gap Study did not unlock the modifier");
        test.assertTrue(Slipstream.configure(player, "equip_slipstream", "").success(), "Learned modifier could not equip");
        String upgrade = Slipstream.Upgrade.SLIP_TURN.id;
        test.assertTrue(!Slipstream.configure(player, "learn_slipstream_node", upgrade).success(), "Accepted an unaffordable upgrade");
        test.assertTrue(PlanarAlignment.start(player) == 1, "Could not begin the post-study Alignment");
        var puzzle = PlanarAlignment.view(player);
        int[] turns = PlaneswalkerGameTests.solve(puzzle);
        for (int ring = 0; ring < turns.length; ring++) {
            for (int i = 0; i < turns[ring]; i++) {
                test.assertTrue(PlanarAlignment.interact(player, "turn", ring, puzzle.id(), puzzle.revision()).success(), "Valid turn lost");
                puzzle = PlanarAlignment.view(player);
            }
        }
        test.assertTrue(PlanarAlignment.interact(player, "seal", 0, puzzle.id(), puzzle.revision()).success(), "Correct Alignment rejected");
        test.assertTrue(Progress.load(player).planar.studyPoints() == 1, "Alignment did not award a study point");
        test.assertTrue(!Slipstream.configure(player, "learn_slipstream_node",
                "planeswalker/farstrider/rift_step/needlepoint/edge_finder").success(), "Accepted a different branch");
        test.assertTrue(Slipstream.configure(player, "learn_slipstream_node", upgrade).success(), "Upgrade was rejected");
        test.assertTrue(!Slipstream.configure(player, "learn_slipstream_node", upgrade).success(), "Upgrade purchase replayed");
        var status = Slipstream.status(Progress.load(player));
        test.assertTrue(status.equipped() && status.studyPoints() == 0 && status.learnedNodes().equals(java.util.List.of(upgrade)),
                "Selection and the purchased node did not survive save/load");
        test.assertTrue(Slipstream.configure(player, "equip_base", "").success(), "Could not return to base Rift Step");
        test.assertTrue(!Slipstream.status(Progress.load(player)).equipped(), "Base selection did not persist");
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void slipstreamSteersCatchesDraftsAndBanksSprint(GameTestHelper test) {
        FakePlayer player = floor(test);
        trial(test, player);
        equip(player, Slipstream.Upgrade.WAKE_DRAFT, Slipstream.Upgrade.BANKED_MOMENTUM,
                Slipstream.Upgrade.SLIP_TURN, Slipstream.Upgrade.AIR_CATCH, Slipstream.Upgrade.WIND_SHEAR);
        Vec3 origin = player.position();
        player.setDeltaMovement(0, -.6, .4);
        player.fallDistance = 7;
        player.setSprinting(true);
        var level = test.getLevel();
        var enemy = test.spawn(EntityType.SKELETON, new BlockPos(5, 2, 6));
        var arrow = new Arrow(EntityType.ARROW, level);
        arrow.setOwner(enemy);
        arrow.setPos(origin.x + .36, origin.y + .8, origin.z + .55);
        arrow.setDeltaMovement(0, 0, -.8);
        level.addFreshEntity(arrow);
        test.assertTrue(Planeswalker.castRiftStep(player), "Glide was rejected");
        test.assertTrue(Slipstream.active(player) && origin.distanceTo(player.position()) < 1, "Slipstream moved as an instant blink");
        test.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED), "Wake Draft did not benefit the solo runner");
        test.assertTrue(Math.abs(arrow.getDeltaMovement().x) > .1, "Wind Shear did not turn a nearby hostile arrow");
        player.setYRot(player.getYRot() - 30);
        finish(test, player);
        test.assertTrue(player.position().x > origin.x + .2, "Slip Turn did not change the landing");
        test.assertTrue(player.getDeltaMovement().horizontalDistance() >= .27, "Banked Momentum did not carry horizontal sprint");
        test.assertTrue(player.getDeltaMovement().y == 0 && player.fallDistance == 0, "Air Catch did not clear the unsafe descent");
        test.assertTrue(Progress.load(player).planar.resources().charge() == 88, "Glide spent charge more than once");
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void chainCurrentOnlyAllowsOneFollowUpAcrossARealGap(GameTestHelper test) {
        FakePlayer player = floor(test);
        trial(test, player);
        equip(player, Slipstream.Upgrade.CHAIN_CURRENT);
        test.assertTrue(Planeswalker.castRiftStep(player), "Initial glide failed");
        finish(test, player);
        test.assertTrue(Slipstream.canChain(player, Planeswalker.time(player)), "Chain did not arm");
        test.assertTrue(!Planeswalker.castRiftStep(player), "Chain Current accepted a flat path");
        test.setBlock(new BlockPos(2, 1, 9), Blocks.AIR);
        test.setBlock(new BlockPos(2, 1, 10), Blocks.AIR);
        Vec3 beforeChain = player.position();
        test.assertTrue(Planeswalker.castRiftStep(player), "Follow-up blink across a gap was rejected");
        test.assertTrue(player.position().distanceTo(beforeChain) >= 4 && !Slipstream.active(player), "Follow-up was not a blink");
        test.assertTrue(!Slipstream.canChain(player, Planeswalker.time(player)), "Chain rearmed itself");
        test.assertTrue(!Planeswalker.castRiftStep(player), "Third cast bypassed ordinary cooldown");
        test.assertTrue(Progress.load(player).planar.resources().charge() == 76, "Chain charge total was wrong");
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void slipstreamRechecksNewObstructionsDuringMovement(GameTestHelper test) {
        FakePlayer player = floor(test);
        trial(test, player);
        equip(player);
        test.assertTrue(Planeswalker.castRiftStep(player), "Initial glide failed");
        Vec3 previous = player.position();
        test.setBlock(new BlockPos(2, 2, 3), Blocks.STONE);
        Slipstream.tick(player);
        test.assertTrue(!Slipstream.active(player) && player.position().equals(previous), "The glide went through a new wall");
        test.succeed();
    }

    private static void trial(GameTestHelper test, FakePlayer player) {
        test.assertTrue(Planeswalker.beginTrial(player), "Trial rejected a fresh player");
        Progress progress = Progress.load(player);
        progress.achievements.add(Planeswalker.FIRST_ALIGNMENT);
        progress.save(player);
        test.assertTrue(Planeswalker.unlockRiftStep(player), "Could not unlock Rift Step");
    }

    private static void equip(FakePlayer player, Slipstream.Upgrade... upgrades) {
        Progress progress = Progress.load(player);
        progress.unlocked.add(Slipstream.ID);
        progress.unlocked.add(Slipstream.EQUIPPED);
        for (var upgrade : upgrades) progress.unlocked.add(upgrade.id);
        progress.save(player);
    }

    private static void finish(GameTestHelper test, FakePlayer player) {
        for (int i = 0; i < 10 && Slipstream.active(player); i++) Slipstream.tick(player);
        test.assertTrue(!Slipstream.active(player), "Flight exceeded its bounded duration");
    }

    private static FakePlayer floor(GameTestHelper test) {
        for (int x = 1; x <= 5; x++) for (int z = 1; z <= 16; z++) {
            test.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            test.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
            test.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
        }
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "SlipstreamTest")) {
            @Override
            public void teleportTo(double x, double y, double z) {
                moveTo(x, y, z, getYRot(), getXRot());
            }
        };
        Vec3 origin = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 1)));
        Vec3 forward = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))).subtract(origin);
        player.moveTo(origin.x, origin.y, origin.z, (float)Math.toDegrees(Math.atan2(-forward.x, forward.z)), 0);
        return player;
    }
}
