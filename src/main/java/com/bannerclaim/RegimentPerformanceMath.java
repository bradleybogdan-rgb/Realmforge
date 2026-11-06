package com.bannerclaim;

import java.util.List;

/** Allocation-free, Minecraft-independent hot-path predicates.
 * Pure logic so the production sync/visibility decisions can be regression tested.
 */
final class RegimentPerformanceMath {
    private RegimentPerformanceMath() {}

    /** A packet is needed when its content changed, after a 30 s keepalive,
     * or whenever a server clock/session reset is detected. */
    static <T> boolean shouldSendRoster(boolean optimizationEnabled, List<T> current,
            List<T> previous, Long lastSendTick, long now) {
        return !optimizationEnabled || previous==null || lastSendTick==null
            || now<lastSendTick || now-lastSendTick>=600L || !current.equals(previous);
    }

    /** Cheap precondition before evaluating owner hostility. This only culls
     * impossibly distant map markers, never actual battlefield contacts. */
    static boolean withinSight(int x1,int z1,int x2,int z2,double sight) {
        long dx=(long)x1-x2, dz=(long)z1-z2;
        return dx*dx+dz*dz<=sight*sight;
    }
}
