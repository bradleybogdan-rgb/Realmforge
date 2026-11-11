package com.bannerclaim.ascendancy.ability;

/** Pure server-authoritative blood economy rules, separately testable without Minecraft. */
public final class VampireBalance {
    public static final int MAX_BLOOD = 100;
    public static final int INITIAL_BLOOD = 45;
    public static final int RECOVERY_THRESHOLD = 50;
    public static final int SUN_DAMAGE_THRESHOLD = 10;

    public static int clamp(int amount) { return Math.max(0, Math.min(MAX_BLOOD, amount)); }
    public static String state(int blood) {
        if (blood <= 9) return "Starving";
        if (blood <= 29) return "Famished";
        if (blood <= 74) return "Hunting";
        return "Sated";
    }
    public static boolean canRecover(int blood, boolean exposedToSun, boolean injured) {
        return !exposedToSun && injured && blood >= RECOVERY_THRESHOLD;
    }
    public static int recoveryCost(boolean hasBloodControl, boolean isBloodSovereign) {
        return hasBloodControl || isBloodSovereign ? 1 : 2;
    }
    public static int feedGain(boolean sovereignCirculation, boolean alchemist) {
        return 7 + (sovereignCirculation ? 2 : 0) + (alchemist ? 1 : 0);
    }
    private VampireBalance() {}
}
