package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.ThreadLocalRandom;

/** Additional lightweight cinders/soot that survive the end of the main fire jet. */
public final class DragonBreathEmbers {
    private DragonBreathEmbers() {}
    // Called after the existing particle emission; does not alter combat or breath timing.
    public static void afterPlume(ClientLevel level, Vec3 point, Vec3 flow, float size,
                                  int color, int endColor, int lifetime, float opacity,
                                  boolean luminous, boolean flame) {
        if (!flame) return; // Only enhance ordinary fire, not frost or electricity.
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (rng.nextInt(30) == 0) {
            Vec3 movement = new Vec3(flow.x * (0.60 + rng.nextDouble() * 0.18) + (rng.nextDouble() - .5) * .09,
                                     flow.y * 0.66 + (rng.nextDouble() - .4) * .10,
                                     flow.z * (0.60 + rng.nextDouble() * 0.18) + (rng.nextDouble() - .5) * .09);
            DragonBreathEffects.Plume cinder = new DragonBreathEffects.Plume(
                    level, point, movement, 0.11f + rng.nextFloat() * 0.15f,
                    90, 0xFFD26E, 0x582019, 0.80f, true, false);
            Minecraft.getInstance().particleEngine.add(cinder);
        }
        if (rng.nextInt(85) == 0) {
            Vec3 drift = new Vec3(flow.x * .08 + (rng.nextDouble() - .5) * .03,
                                  .025 + rng.nextDouble() * .03,
                                  flow.z * .08 + (rng.nextDouble() - .5) * .03);
            DragonBreathEffects.Plume soot = new DragonBreathEffects.Plume(
                    level, point, drift, 0.36f + rng.nextFloat() * .18f,
                    27 + rng.nextInt(14), 0x806B5A, 0x353235,
                    0.24f, false, false);
            Minecraft.getInstance().particleEngine.add(soot);
        }
    }
}
