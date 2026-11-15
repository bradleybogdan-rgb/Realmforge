package com.bannerclaim.ascendancy.dragonborn;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Dense, multi-temperature fire nozzle with inherited momentum and curved trailing stream. */
public final class DragonBreathFlowV6 {
    private DragonBreathFlowV6() {}
    private static final double TAU = 2.0 * Math.PI;
    // Gold never fades to orange/red. Textures are neutral luminance masks.
    private static final int[] CORE = {0xFFF8DF, 0xFFF4BB, 0xFFF0A1, 0xFFE88C, 0xFFEDD0};
    private static final int[] MID = {0xFFD45C, 0xFFBA31, 0xFFB126, 0xFFC247};
    private static final int[] OUTER = {0xF65A1C, 0xE94514, 0xD93415, 0xC52B18};
    private static final Map<DragonCompanion, Motion> MOTION = Collections.synchronizedMap(new WeakHashMap<>());
    private static final class Motion {
        final int tick;
        final Vec3 mouth;
        final Vec3 axis;
        final Vec3 offset;
        Motion(int tick, Vec3 mouth, Vec3 axis, Vec3 offset) {
            this.tick = tick; this.mouth = mouth; this.axis = axis; this.offset = offset;
        }
    }
    private static double clamp(double n, double low, double high) {
        return Math.max(low, Math.min(high, n));
    }
    private static Vec3 inheritedMotion(DragonCompanion dragon, Vec3 mouth, Vec3 axis) {
        synchronized (MOTION) {
            Motion p = MOTION.get(dragon);
            int now = dragon.tickCount;
            if (p != null && p.tick == now) return p.offset;
            Vec3 motion = new Vec3(0, 0, 0);
            if (p != null && now > p.tick && now - p.tick <= 2) {
                double elapsed = now - p.tick;
                double dx = clamp((mouth.x - p.mouth.x) / elapsed, -0.80, 0.80);
                double dy = clamp((mouth.y - p.mouth.y) / elapsed, -0.80, 0.80);
                double dz = clamp((mouth.z - p.mouth.z) / elapsed, -0.80, 0.80);
                // Keep some of the previous muzzle heading for a gently curved trail.
                double drift = 0.12;
                motion = new Vec3(dx * 0.22 + (p.axis.x - axis.x) * drift,
                                  dy * 0.22 + (p.axis.y - axis.y) * drift,
                                  dz * 0.22 + (p.axis.z - axis.z) * drift);
            }
            MOTION.put(dragon, new Motion(now, mouth, axis, motion));
            return motion;
        }
    }

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim,
                            int ticks, boolean trained, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE || aim.lengthSqr() < .01) return;
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        Vec3 axis = aim.normalize();
        Vec3 mouth = CompanionBreath.mouth(dragon);
        Vec3 side = CompanionBreath.crosswind(axis);
        Vec3 up = side.cross(axis).normalize();
        Vec3 carry = inheritedMotion(dragon, mouth, axis);
        int time = dragon.tickCount;
        // Four dense gold lanes, three rolling amber lanes, two sparse red edge lanes.
        for (int lane = 0; lane < 9; lane++) {
            final boolean core = lane < 4;
            final boolean amber = lane >= 4 && lane < 7;
            double base = core ? (lane == 0 ? 6.3 : 5.4) : amber ? 3.0 : 2.35;
            double rhythm = 1.0 + 0.16 * Math.sin(time * (0.18 + lane * 0.024) + lane * 1.73)
                             + 0.07 * Math.sin(time * (0.061 + lane * 0.007) + lane * 2.13);
            double expected = base * rhythm;
            int count = (int)expected + (rand.nextDouble() < expected - (int)expected ? 1 : 0);
            for (int n=0; n<count; n++) {
                // Temporal jitter fills gaps without pre-spawning a finished flame beam.
                double ahead = rand.nextDouble() * 2.65;
                double phi = TAU * rand.nextDouble() + Math.sin(time * 0.13 + lane * 1.9) * 0.08;
                Vec3 radial = side.scale(Math.cos(phi)).add(up.scale(Math.sin(phi)));
                double radius = core ? (lane == 0 ? 0.035 : 0.08) : amber ? 0.22 : 0.38;
                Vec3 origin = mouth.add(axis.scale(ahead)).add(radial.scale(radius * Math.sqrt(rand.nextDouble())));
                double divergence = core ? 0.008 + rand.nextDouble() * 0.018
                                : amber ? 0.042 + rand.nextDouble() * 0.044
                                : 0.098 + rand.nextDouble() * 0.050;
                Vec3 direction = axis.add(radial.scale(divergence)).normalize();
                double speed = core ? 3.58 + rand.nextDouble() * .34
                             : amber ? 3.06 + rand.nextDouble() * .44
                             : 2.54 + rand.nextDouble() * .49;
                Vec3 velocity = direction.scale(speed).add(carry);
                int start, end;
                float size, alpha;
                if (core) {
                    start = CORE[rand.nextInt(CORE.length)];
                    end = rand.nextBoolean() ? 0xFFE7A3 : 0xFFF0AF;
                    size = 0.81f + rand.nextFloat() * 0.41f;
                    alpha = 0.92f;
                } else if (amber) {
                    start = MID[rand.nextInt(MID.length)];
                    end = 0xFF9327;
                    size = 0.82f + rand.nextFloat() * 0.33f;
                    alpha = 0.83f;
                } else {
                    start = OUTER[rand.nextInt(OUTER.length)];
                    end = 0x9C261A;
                    size = 0.68f + rand.nextFloat() * 0.29f;
                    alpha = 0.62f;
                }
                DragonBreathEffects.plume(level, origin, velocity, size, 29, start, end, alpha, true, true);
            }
        }
        // Carefully distributed, fullbright visual highlights (not real block lighting).
        // Restrict midstream glow to the region already reached by the fast leading jet.
        if ((time & 3) == 0) {
            DragonBreathEffects.plume(level, mouth.add(axis.scale(.65)), axis.scale(1.15),
                    .64f, 15, 0xFFF9E1, 0xFFEDBD, .80f, true, true);
        }
        if (time % 3 == 0 && ticks >= 2) {
            double arrivedFront = Math.min(43.0, ticks * 3.1);
            Vec3 anchor = mouth.add(axis.scale(arrivedFront * (0.55 + rand.nextDouble() * .25)));
            DragonBreathEffects.plume(level, anchor, axis.scale(1.95),
                    .77f, 16, 0xFFF7C5, 0xFFEFA2, .60f, true, true);
        }
    }
}
