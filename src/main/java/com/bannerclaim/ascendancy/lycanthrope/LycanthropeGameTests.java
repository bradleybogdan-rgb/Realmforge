package com.bannerclaim.ascendancy.lycanthrope;

import com.bannerclaim.ascendancy.progression.Progress;
import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bannerclaim")
@PrefixGameTestTemplate(false)
public final class LycanthropeGameTests {
    @GameTest(template = "lycanthrope_trail_test")
    public static void riteRequiresPlayerInputAndPersists(GameTestHelper test) {
        var level = test.getLevel();
        long dayTime = level.getDayTime();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MoonRiteTest"));
        try {
            level.setDayTime(4 * 24000L);
            Lycanthrope.manage(player, "choose", "", 0);
            Lycanthrope.manage(player, "lineage", "bear", 0);
            Lycanthrope.manage(player, "coat", "frost", 0);
            reject(test, () -> Lycanthrope.manage(player, "path", "moonshaper", 0));
            reject(test, () -> Lycanthrope.manage(player, "trial", "read_sign", 1));

            position(test, player, 3.5, 2.5, false, 0);
            Lycanthrope.manage(player, "trial", "read_sign", 0);
            position(test, player, 3.5, 5.5, false, 0);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).trial().step(), 1, "First stone");
            position(test, player, 3.5, 8.5, false, 0);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).trial().step(), 1, "Walking cannot clear a new moon stone");
            position(test, player, 3.5, 8.5, true, 45);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).trial().step(), 2, "Read the new moon stone");
            position(test, player, 3.5, 11.5, true, 45);
            Lycanthrope.tick(player);
            test.assertTrue(view(player).owned().contains("lycan_read_sign"), "Base rite unlocks the actual art");

            walkNewMoonRite(test, player, "read_sign", 1, 45);
            reject(test, () -> Lycanthrope.manage(player, "trial", "read_sign", 2));
            Lycanthrope.manage(player, "rank", "read_sign", 0);
            Lycanthrope.manage(player, "rank", "read_sign", 2);
            reject(test, () -> Lycanthrope.manage(player, "rank", "read_sign", 4));

            walkNewMoonRite(test, player, "transform", 0, -45);
            test.assertTrue(Lycanthrope.cast(player, "lycan_transform").contains("after dusk"), "Daytime gates shifting");
            level.setDayTime(4 * 24000L + 14500);
            test.assertTrue(Lycanthrope.cast(player, "lycan_transform").contains("bear"), "Chosen beast shifts at night");
            test.assertValueEqual(view(player).form(), 2, "Bear form active");
            level.setDayTime(5 * 24000L);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).form(), 0, "Daylight restores human shape");

            Lycanthrope.clear(player);
            var saved = view(player);
            test.assertValueEqual(saved.coat(), "frost", "Coat saved in player data");
            test.assertValueEqual(saved.rites(), 3, "Completed rites saved");
            test.assertValueEqual(saved.ranks().get("read_sign")[2], 1, "Tertiary ranks saved");
            test.assertValueEqual(saved.modulations().get("read_sign"), 1, "Chosen modulation saved");
            test.succeed();
        } finally {
            level.setDayTime(dayTime);
            Lycanthrope.reset(player);
        }
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void catalogueAndSoundsLoad(GameTestHelper test) {
        var catalogue = LycanthropeDesign.CATALOGUE;
        test.assertValueEqual(catalogue.skills().stream().filter(art -> art.path().isBlank()).count(), 5L, "Core arts");
        test.assertValueEqual(catalogue.paths().size(), 5, "Ascendancies");
        var ids = new HashSet<String>();
        for (var art : catalogue.skills()) {
            test.assertTrue(ids.add(art.id()), "Each art is unique");
            test.assertValueEqual(art.modulations().size(), 3, art.title());
            test.assertValueEqual(art.tertiaries().size(), 6, art.title());
        }
        for (var path : catalogue.paths()) {
            test.assertValueEqual(path.skills().size(), 3, path.title());
            for (String id : path.skills()) {
                test.assertValueEqual(LycanthropeDesign.skill(id).path(), path.id(), "Art belongs to the correct path");
            }
        }
        for (SoundEvent sound : List.of(LycanthropeSounds.RITE, LycanthropeSounds.SHIFT, LycanthropeSounds.HOWL,
                LycanthropeSounds.SPOOR, LycanthropeSounds.CLAW, LycanthropeSounds.MARKER)) {
            test.assertValueEqual(BuiltInRegistries.SOUND_EVENT.get(sound.getLocation()), sound, "Registered class audio");
        }
        test.succeed();
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void fieldSignsRequireFollowingTheTrack(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MoonTrackTest"));
        var sheep = test.spawn(EntityType.SHEEP, 3, 1, 5);
        var progress = new Progress();
        progress.primary = "lycanthrope";
        progress.unlocked.addAll(List.of("lycan_read_sign", "lycan_mark_territory"));
        progress.save(player);
        try {
            position(test, player, 3.5, 2.5, true, 18);
            player.tickCount = 60;
            Lycanthrope.tick(player);
            Vec3 print = test.absoluteVec(new Vec3(3.5, 1, 7.5));
            sheep.setPos(print);
            sheep.setOnGround(true);
            player.tickCount = 72;
            Lycanthrope.tick(player);
            test.assertTrue(view(player).signs().isEmpty(), "Uninspected spoor stays out of the journal");
            String reading = Lycanthrope.cast(player, "lycan_read_sign");
            test.assertTrue(reading.contains("Sheep"), "Read Sign uses an actual animal: " + reading);
            test.assertValueEqual(view(player).marks(), 0, "Casting alone does not award a hunt mark");
            position(test, player, 3.5, 7.5, true, 18);
            player.setYRot(180);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).marks(), 0, "The wrong direction cannot confirm the track");
            player.setYRot(0);
            Lycanthrope.tick(player);
            test.assertValueEqual(view(player).marks(), 1, "Reading the track awards one hunt mark");
            Lycanthrope.cast(player, "lycan_mark_territory");
            Lycanthrope.clear(player);
            test.assertValueEqual(view(player).range().size(), 1, "Boundary mark survives clearing transient hunt state");
            test.succeed();
        } finally {
            sheep.discard();
            Lycanthrope.reset(player);
        }
    }

    private static void walkNewMoonRite(GameTestHelper test, FakePlayer player, String art, int modulation, float finalPitch) {
        position(test, player, 3.5, 2.5, false, 0);
        Lycanthrope.manage(player, "trial", art, modulation);
        position(test, player, 3.5, 5.5, false, 0);
        Lycanthrope.tick(player);
        position(test, player, 3.5, 8.5, true, 45);
        Lycanthrope.tick(player);
        position(test, player, 3.5, 11.5, true, finalPitch);
        Lycanthrope.tick(player);
    }

    private static void position(GameTestHelper test, FakePlayer player, double x, double z, boolean crouch, float pitch) {
        Vec3 at = test.absoluteVec(new Vec3(x, 1, z));
        player.moveTo(at.x, at.y, at.z, 0, pitch);
        player.setOnGround(true);
        player.setShiftKeyDown(crouch);
    }

    private static Lycanthrope.View view(FakePlayer player) {
        return Lycanthrope.view(player, Progress.load(player));
    }

    private static void reject(GameTestHelper test, Runnable action) {
        boolean rejected = false;
        try { action.run(); }
        catch (IllegalArgumentException expected) { rejected = true; }
        test.assertTrue(rejected, "Progression restriction must reject this action");
    }

    private LycanthropeGameTests() {}
}
