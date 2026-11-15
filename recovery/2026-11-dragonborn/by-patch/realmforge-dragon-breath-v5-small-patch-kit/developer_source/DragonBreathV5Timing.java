package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Collections;

/** Server-side impact gate: gameplay rays arrive after the visible jet flight time. */
public final class DragonBreathV5Timing {
    private DragonBreathV5Timing() { }
    // One flight delay per breath cast, so minor aim changes cannot skip/double a 12-tick pulse.
    private static final Map<DragonCompanion, Integer> CAST_DELAYS = Collections.synchronizedMap(new WeakHashMap<>());

    public static int travelTicks(double distance) {
        // Effective advance of the traveling central flame, allowing for drag.
        return Math.max(2, Math.min(18, (int)Math.ceil(Math.max(0.0, distance) / 3.2) + 1));
    }

    private static int lead(DragonCompanion dragon, Vec3 aim, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE || aim == null || aim.lengthSqr() < 0.01) return 0;
        Vec3 mouth = CompanionBreath.mouth(dragon);
        BlockHitResult hit = CompanionBreath.trace(dragon, mouth, mouth.add(aim.normalize().scale(48.0)));
        return travelTicks(mouth.distanceTo(hit.getLocation()));
    }

    /** Extend only FIRE channel duration by flight lag, preserving pulse count/cadence. */
    public static long extendEnd(long end, DragonCompanion dragon, Vec3 aim, CompanionBreath.Kind kind) {
        int delay = lead(dragon, aim, kind);
        if (delay > 0) CAST_DELAYS.put(dragon, delay);
        else CAST_DELAYS.remove(dragon);
        return end + delay;
    }

    /** Adjust the existing modulo-12 pulse gate without changing other breath kinds. */
    public static long pulseAge(long castAge, DragonCompanion dragon, Vec3 aim, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.FIRE) return castAge;
        Integer frozenDelay = CAST_DELAYS.get(dragon);
        int lag = frozenDelay != null ? frozenDelay : lead(dragon, aim, kind);
        if (lag == 0) return castAge;
        return castAge < lag ? 1L : castAge - lag;
    }
}
