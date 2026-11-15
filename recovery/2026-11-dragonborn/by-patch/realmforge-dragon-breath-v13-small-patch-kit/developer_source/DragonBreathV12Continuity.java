package com.bannerclaim.ascendancy.dragonborn;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Additional dense, velocity-aligned combustion for the V10/V11 two-form breath.
 * Runs client-side alongside the existing V5 emitter. No combat or gameplay changes.
 */
public final class DragonBreathV12Continuity {
    private static final double RANGE = 48.0;
    private static final double FRONT_SPEED = 3.1;
    private static final double TAU = Math.PI * 2.0;
    private DragonBreathV12Continuity() {}

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim,
                            int ticks, boolean trained, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE || aim.lengthSqr() < 0.01 || ticks <= 0) return;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 axis = aim.normalize();
        Vec3 mouth = CompanionBreath.mouth(dragon);
        Vec3 side = CompanionBreath.crosswind(axis).normalize();
        if (side.lengthSqr() < 0.001) side = new Vec3(1, 0, 0);
        Vec3 up = side.cross(axis).normalize();
        // V13: a broad, overlapping V5-style flame BODY travels below the existing
        // velocity-aligned lances. Life=33 is a visual-only atlas marker: it selects
        // the rounded, detailed flame sprites even when the particle moves quickly.
        // This restores combustion volume, not an additional attack or hitbox.
        double rhythm = Math.sin(dragon.tickCount * 0.145 + 0.4) * 2.5
                      + Math.sin(dragon.tickCount * 0.051 + 1.8) * 1.8;
        int bodyCount = Math.max(27, 33 + (int)Math.round(rhythm));
        for (int i = 0; i < bodyCount; i++) {
            boolean hotCore = i < (bodyCount * 0.56);
            double angle = rng.nextDouble() * TAU;
            Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double radius = hotCore ? 0.065 + rng.nextDouble() * 0.19
                                    : 0.19 + rng.nextDouble() * 0.36;
            // All particles launch along the nozzle: no beam pre-filling.
            double phase = (i + rng.nextDouble()) / (double) bodyCount;
            Vec3 origin = mouth.add(axis.scale(phase * 3.00)).add(radial.scale(radius));
            double divergence = hotCore ? 0.010 + rng.nextDouble() * 0.025
                                        : 0.042 + rng.nextDouble() * 0.065;
            Vec3 direction = axis.add(radial.scale(divergence)).normalize();
            double speed = hotCore ? 3.45 + rng.nextDouble() * 0.46
                                   : 3.05 + rng.nextDouble() * 0.60;
            Vec3 velocity = direction.scale(speed);
            int color = hotCore ? (rng.nextBoolean() ? 0xFFF3BE : 0xFFE39A)
                                : (rng.nextBoolean() ? 0xFFBA3E : 0xFF9324);
            int endColor = hotCore ? 0xFFAD42 : 0xB93D19;
            float size = hotCore ? 1.20f + rng.nextFloat() * 0.43f
                                 : 1.10f + rng.nextFloat() * 0.47f;
            float alpha = hotCore ? 0.98f : 0.91f;
            DragonBreathEffects.plume(level, origin, velocity, size, 33,
                                      color, endColor, alpha, true, true);
        }
        // Preserve distinct directional firebolt tongues on top of the dense body.
        // These aren't the main flame volume, and their emission rhythm differs.
        int lanceCount = 5 + (int) Math.round(1.2 * Math.sin(dragon.tickCount * 0.23));
        for (int i = 0; i < lanceCount; i++) {
            boolean core = i < 3;
            double angle = rng.nextDouble() * TAU;
            Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double radius = core ? 0.13 : 0.34;
            Vec3 origin = mouth.add(axis.scale(rng.nextDouble() * 3.0))
                               .add(radial.scale(radius * Math.sqrt(rng.nextDouble())));
            double divergence = core ? 0.014 + rng.nextDouble() * 0.020
                                     : 0.065 + rng.nextDouble() * 0.04;
            Vec3 velocity = axis.add(radial.scale(divergence)).normalize()
                                .scale(core ? 3.55 + rng.nextDouble() * 0.25
                                            : 3.00 + rng.nextDouble() * 0.35);
            DragonBreathEffects.plume(level, origin, velocity,
                                     core ? 0.97f : 0.86f, 29,
                                     core ? 0xFFF2AE : 0xEB4F1A,
                                     core ? 0xFFBE62 : 0xAB2F19,
                                     core ? .95f : .86f, true, true);
        }

        // Pre-impact turbulence bridges long, fast lances to the existing rounded V5 fire.
        // It follows the advancing visual front and only starts near a reachable surface.
        Vec3 end = mouth.add(axis.scale(RANGE));
        BlockHitResult hit = CompanionBreath.trace(dragon, mouth, end);
        Vec3 impact = hit.getLocation();
        double distance = Math.min(RANGE, Math.sqrt(impact.subtract(mouth).lengthSqr()));
        double front = Math.min(distance, ticks * FRONT_SPEED);
        if (distance > 3 && distance < RANGE - 0.75 && front >= distance - 8.0) {
            int breakupCount = 6 + (dragon.tickCount & 3);
            for (int i=0;i<breakupCount;i++) {
                double angle = rng.nextDouble() * TAU;
                Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                double shift = 0.65 + rng.nextDouble() * 3.0;
                Vec3 origin = mouth.add(axis.scale(Math.max(0.3, Math.min(front, distance) - shift)))
                                   .add(radial.scale(0.20 + rng.nextDouble() * 0.85));
                Vec3 velocity = axis.scale(0.85 + rng.nextDouble() * 0.32)
                                    .add(radial.scale(0.14 + rng.nextDouble() * 0.12));
                DragonBreathEffects.plume(level, origin, velocity,
                                         1.08f + rng.nextFloat() * 0.48f, 20,
                                         0xFFAB35, 0xE64418, .88f, true, true);
            }
        }
    }
}
