package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Two-form visual atlas selector for V5/V9 dragon breath.
 *
 * Index 0..5: untouched V5 particle sprites, 6..12: new inferno textures.
 * This class has no gameplay effects and is only loaded client-side.
 */
public final class DragonBreathV10Sprites {
    private DragonBreathV10Sprites() {}
    private static final int LAST = 18;

    // package-visible for a pure headless integration regression test.
    static int choose(int previousIndex, Vec3 velocity, float size, int life,
                      int firstColor, boolean luminous, boolean flame, int pattern) {
        int original = Math.max(0, Math.min(5, previousIndex));
        double speedSq = velocity.lengthSqr();
        if (!flame) {
            // V15's non-fire species-specific atlas markers. POISON gameplay = water visual
            // (forest dragon), STORM gameplay = poison gas visual (sea dragon).
            if (life == 61) return 13; // directional water core
            if (life == 62) return 14; // spray
            if (life == 63) return 15; // impact splash
            if (life == 71) return 16; // fast poison curl
            if (life == 72) return 17; // rolling poison cloud
            if (life == 73) return 18; // ground mist
            // Preserve older short-lived smoke and cinders
            // the added long-lived fire cinders and low-opacity smoke.
            if (luminous && size <= 0.28f && life >= 50) return 11;
            if (!luminous && life >= 24 && life <= 45 && size >= .30f
                    && red(firstColor) > green(firstColor) * 1.07f) return 12;
            return original;
        }
        // V13 fire body: the thick core must use round V5 combustion sprites
        // even though it moves at the same high speed as the lance details.
        // The emitter marks these visual-only particles with requested life=33.
        if (flame && life == 33 && speedSq >= 1.96) {
            return 3 + Math.floorMod(pattern, 3);
        }
        if (speedSq >= 1.96) {
            // The V4/V5 forward jets are 2.5–4 blocks/tick; only these get
            // the directional firebolt textures. Color chooses inner vs outer.
            return green(firstColor) >= 159 ? 6 : 7;
        }
        if (speedSq >= 0.45) {
            // Most mid-speed flames curl into the breakup texture for a smoother jet-to-bloom transition.
            return (pattern & 3) != 0 ? 8 : original;
        }
        // Crucial: preserve the existing rounded V5 fire on most impacts.
        // Impact bursts use a dedicated mushroom; lower, slower ground flames remain predominantly V5.
        if (size >= 1.18f && speedSq <= .085) {
            return 9;
        }
        if ((pattern & 3) == 0) return 10;
        if ((pattern & 7) == 3) return 8;
        return original;
    }

    private static int green(int rgb) { return (rgb >>> 8) & 0xff; }
    private static int red(int rgb) { return (rgb >>> 16) & 0xff; }

    public static TextureAtlasSprite select(SpriteSet sprites, int originalIndex, int originalLast,
                                            Vec3 velocity, float size, int life,
                                            int color, boolean luminous, boolean flame) {
        // Use stable small integer entropy already selected in the old sprite,
        // plus size and color; no new thread scheduling or mutable state.
        int variation = Float.floatToRawIntBits(size) ^ (color >>> 4)
                ^ (originalIndex * 311) ^ (life * 17);
        int selected = choose(originalIndex, velocity, size, life, color, luminous, flame, variation);
        // The SpriteSet now contains 19 items. Previous 0..12 atlas indices remain
        // identical and all lookups use the full 18-index denominator.
        return sprites.get(selected, LAST);
    }

    /**
     * Align the elongated flame so its long axis follows the breath direction on screen.
     *
     * V10's helper left the firebolt textures appearing sideways in-game. These sprites are
     * horizontally painted, while TextureSheetParticle's billboard roll basis effectively needs
     * a quarter-turn correction to make the jet read as a forward-projected flame stream.
     */
    public static float projectedRoll(double dx, double dy, double dz, Camera camera, float fallback) {
        if (camera == null) return fallback;
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        double sx = -(dx * left.x() + dy * left.y() + dz * left.z());
        double sy = dx * up.x() + dy * up.y() + dz * up.z();
        if (sx * sx + sy * sy < 0.005) return fallback;
        return (float) (Math.atan2(sy, sx) + (Math.PI * 0.5));
    }
}
