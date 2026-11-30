package com.bannerclaim.ascendancy.dragonborn;

/** Overflow-safe, dimension/server clock-reset tolerant request throttle. */
public final class DragonCodexRequestCooldownRules {
    private DragonCodexRequestCooldownRules() {}

    public static boolean isCoolingDown(long now, long previous, int cooldownTicks) {
        if (cooldownTicks <= 0 || now < previous) return false;
        long elapsed = now - previous;
        return elapsed >= 0 && elapsed < cooldownTicks;
    }
}
