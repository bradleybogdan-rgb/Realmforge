package com.bannerclaim.ascendancy.dragonborn;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Quality-first V5: retain V4's traveling seven lanes, add a translucent golden bridge. */
public final class DragonBreathFlowV5 {
    private static final double TAU = 2.0 * Math.PI;
    private static final int[] WHITE_GOLD = {0xFFF8BF, 0xFFF5A1, 0xFFE971, 0xFFE66C};
    private static final int[] HONEY_GOLD = {0xFFE15B, 0xFFCC42, 0xFFDB4C};
    private DragonBreathFlowV5() { }

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim,
                            int ticks, boolean trained, CompanionBreath.Kind kind) {
        DragonBreathFlowV4.emit(dragon, level, aim, ticks, trained, kind);
        if (kind != CompanionBreath.Kind.FIRE || aim.lengthSqr() < 0.01) return;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 axis = aim.normalize();
        Vec3 mouth = CompanionBreath.mouth(dragon);
        Vec3 side = CompanionBreath.crosswind(axis);
        Vec3 up = side.cross(axis);
        int cycle = dragon.tickCount;
        // Overlapping, independently phase-modulated golden body. This is a density
        // pass, not a substitute for genuine additive light-buffer compositing.
        for (int lane = 0; lane < 3; lane++) {
            final double phase = cycle * (0.135 + lane * 0.023) + lane * 2.39;
            final double rate = 2.65 + 0.35 * Math.sin(phase) + 0.19 * Math.sin(cycle * 0.057 + lane);
            final int count = (int) rate + (rng.nextDouble() < rate - (int) rate ? 1 : 0);
            for (int i = 0; i < count; i++) {
                double phi = TAU * rng.nextDouble();
                double radius = (lane == 0 ? 0.032 : lane == 1 ? 0.105 : 0.18) * Math.sqrt(rng.nextDouble());
                Vec3 radial = side.scale(Math.cos(phi)).add(up.scale(Math.sin(phi)));
                // Sub-tick launch offset fills gaps created by high-speed travel.
                Vec3 origin = mouth.add(axis.scale(rng.nextDouble() * 3.45)).add(radial.scale(radius));
                double divergence = (lane == 0 ? .007 : lane == 1 ? .023 : .040) + rng.nextDouble() * .018;
                Vec3 direction = axis.add(radial.scale(divergence)).normalize();
                double speed = 3.15 + rng.nextDouble() * 0.65;
                final int start = lane == 0 ? WHITE_GOLD[rng.nextInt(WHITE_GOLD.length)] : HONEY_GOLD[rng.nextInt(HONEY_GOLD.length)];
                final int end = lane == 0 ? 0xFFCF5A : 0xFFAC35;
                // Slightly bigger, softer golden particles bridge the starburst gaps.
                final float size = lane == 0 ? 0.93f + rng.nextFloat() * 0.40f : 0.79f + rng.nextFloat() * 0.34f;
                final float alpha = lane == 0 ? 0.76f : 0.69f;
                DragonBreathEffects.plume(level, origin, direction.scale(speed), size,
                        29, start, end, alpha, true, true);
            }
        }
    }
}
