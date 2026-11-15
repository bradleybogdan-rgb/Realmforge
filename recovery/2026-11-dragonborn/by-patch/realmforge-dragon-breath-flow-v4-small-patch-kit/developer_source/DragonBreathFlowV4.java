package com.bannerclaim.ascendancy.dragonborn;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.particles.ParticleOptions;

/**
 * Client-only, physical dragon breath emitter: emits from the mouth with a staggered,
 * velocity-driven cone. Game damage and block ignition remain in their original systems.
 */
public final class DragonBreathFlowV4 {
    private DragonBreathFlowV4() {}
    private static final double TAU = Math.PI * 2.0;
    private static final int[] CORE = {0xFFF6BD, 0xFFE668, 0xFFD94B, 0xFFE882};
    private static final int[] ORANGE = {0xFFB72D, 0xFF9A19, 0xFFBC3B};
    private static final int[] RED = {0xF45220, 0xE54619, 0xDB301A};

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim,
                            int ticks, boolean trained, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE || aim.lengthSqr() < .01) return;
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        final Vec3 axis = aim.normalize();
        final Vec3 mouth = CompanionBreath.mouth(dragon);
        final Vec3 side = CompanionBreath.crosswind(axis);
        final Vec3 up = side.cross(axis);
        final double front = Math.min(48.0, Math.max(1, ticks) * 9.0);
        final BlockHitResult hit = CompanionBreath.trace(dragon, mouth, mouth.add(axis.scale(front)));
        final double length = mouth.distanceTo(hit.getLocation());
        final int cycle = dragon.tickCount;

        // Each lane has a distinct slowly varying phase and spawn period. No 2-tick
        // ring gate or rigid rotating ring; base rates favor a brilliant central body.
        for (int lane = 0; lane < 7; lane++) {
            int count = countForLane(lane, cycle, random.nextDouble());
            for (int sample = 0; sample < count; sample++) {
                final double distance = random.nextDouble() * 2.4; // sub-tick emission offset
                final double angle = TAU * random.nextDouble();
                final double jitter = lane < 3 ? 0.08 : lane < 5 ? 0.14 : 0.24;
                final Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                final Vec3 launch = mouth.add(axis.scale(distance)).add(radial.scale(jitter * Math.sqrt(random.nextDouble())));
                final double divergence = lane < 3 ? 0.006 + random.nextDouble() * 0.024
                        : lane < 5 ? 0.052 + random.nextDouble() * 0.052
                        : 0.116 + random.nextDouble() * 0.060;
                final Vec3 travel = axis.add(radial.scale(divergence)).normalize();
                final double speed = lane < 3 ? 3.2 + random.nextDouble() * 0.65
                        : lane < 5 ? 2.65 + random.nextDouble() * 0.55
                        : 2.35 + random.nextDouble() * 0.45;
                final Vec3 velocity = travel.scale(speed);

                final int start, end;
                final float size, alpha;
                if (lane < 3) {
                    start = CORE[random.nextInt(CORE.length)];
                    end = random.nextInt(5) == 0 ? 0xFFC34C : 0xFFBA31;
                    size = 0.64f + random.nextFloat() * 0.27f;
                    alpha = 0.94f;
                } else if (lane < 5) {
                    start = ORANGE[random.nextInt(ORANGE.length)];
                    end = 0xE95615;
                    size = 0.78f + random.nextFloat() * 0.32f;
                    alpha = 0.82f;
                } else {
                    start = RED[random.nextInt(RED.length)];
                    end = 0x812019;
                    size = 0.64f + random.nextFloat() * 0.25f;
                    alpha = 0.58f;
                }
                DragonBreathEffects.plume(level, launch, velocity, size,
                        26, start, end, alpha, true, true);
            }
        }
        // Preserve the original trace-based impact and spill logic (it still runs in
        // DragonBreathEffects.emit); this emitter only handles the airborne stream.
    }

    /** Keep non-fire vanilla accents, remove duplicate fixed-path flame speckles. */
    public static void emitAccent(ClientLevel level, ParticleOptions particle,
                                  double x, double y, double z, double vx, double vy, double vz,
                                  CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE) {
            level.addParticle(particle, x, y, z, vx, vy, vz);
        }
    }

    static int countForLane(int lane, int tick, double jitter) {
        double base = lane < 3 ? (lane == 0 ? 4.7 : 4.1) : lane < 5 ? 2.35 : 1.45;
        double wave = 1.0 + 0.12 * Math.sin((tick + lane * 13.0) * (0.23 + lane * 0.037))
                          + 0.05 * Math.sin(tick * (0.071 + lane * 0.016) + lane * 1.91);
        double amount = base * wave;
        return (int)Math.floor(amount) + (jitter < amount - Math.floor(amount) ? 1 : 0);
    }
}
