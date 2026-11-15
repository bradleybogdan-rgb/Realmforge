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
        double pulse = Math.sin(dragon.tickCount * 0.19 + 0.8) * 1.1;
        int count = Math.max(5, 9 + (int)Math.round(pulse));

        // Initial positions spread sub-tick along the nozzle, preventing gaps in the jet
        // without generating finished fire at long distance before it can travel there.
        for (int i = 0; i < count; i++) {
            boolean core = i < 6;
            double angle = rng.nextDouble() * TAU;
            Vec3 sideways = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double spread = (core ? 0.095 : 0.23) * Math.sqrt(rng.nextDouble());
            double initialAdvance = rng.nextDouble() * 2.85;
            Vec3 origin = mouth.add(axis.scale(initialAdvance)).add(sideways.scale(spread));
            double divergence = core ? 0.009 + rng.nextDouble() * .014
                                      : 0.045 + rng.nextDouble() * .035;
            Vec3 velocity = axis.add(sideways.scale(divergence)).normalize()
                                .scale(core ? 3.30 + rng.nextDouble() * .35
                                            : 2.95 + rng.nextDouble() * .40);
            int start = core ? (rng.nextBoolean() ? 0xFFF2BD : 0xFFE1A0)
                             : (rng.nextBoolean() ? 0xF77420 : 0xEC5317);
            int end = core ? 0xFFBB52 : 0xA92B16;
            float size = core ? .95f + rng.nextFloat() * .23f
                              : .80f + rng.nextFloat() * .24f;
            float alpha = core ? .93f : .83f;
            DragonBreathEffects.plume(level, origin, velocity, size, 29,
                                      start, end, alpha, true, true);
        }

        // Pre-impact turbulence bridges long, fast lances to the existing rounded V5 fire.
        // It follows the advancing visual front and only starts near a reachable surface.
        Vec3 end = mouth.add(axis.scale(RANGE));
        BlockHitResult hit = CompanionBreath.trace(dragon, mouth, end);
        Vec3 impact = hit.getLocation();
        double distance = Math.min(RANGE, Math.sqrt(impact.subtract(mouth).lengthSqr()));
        double front = Math.min(distance, ticks * FRONT_SPEED);
        if (distance > 3 && distance < RANGE - 0.75 && front >= distance - 5.0) {
            int breakupCount = 3 + (dragon.tickCount & 1);
            for (int i=0;i<breakupCount;i++) {
                double angle = rng.nextDouble() * TAU;
                Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                double shift = 0.5 + rng.nextDouble() * 1.8;
                Vec3 origin = mouth.add(axis.scale(Math.max(0.3, Math.min(front, distance) - shift)))
                                   .add(radial.scale(0.25 + rng.nextDouble() * 0.65));
                Vec3 velocity = axis.scale(0.68 + rng.nextDouble() * 0.20)
                                    .add(radial.scale(0.14 + rng.nextDouble() * 0.12));
                DragonBreathEffects.plume(level, origin, velocity,
                                         0.9f + rng.nextFloat() * 0.37f, 20,
                                         0xFFAB35, 0xE64418, .88f, true, true);
            }
        }
    }
}
