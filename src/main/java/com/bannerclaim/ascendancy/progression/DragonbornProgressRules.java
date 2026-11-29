package com.bannerclaim.ascendancy.progression;

/** Pure bounds and safety rules for the additive Dragonborn progression data. */
public final class DragonbornProgressRules {
    public static final int MAX_DISCOVERIES = 64;
    public static final int MAX_DISCOVERY_KEY_LENGTH = 64;
    public static final int MAX_POINTS = 100000;

    private DragonbornProgressRules() {}

    /** Keep unknown future clue IDs in saves, but reject blank and oversized strings. */
    public static boolean validStoredDiscovery(String key) {
        return key != null && !key.isBlank() && key.length() <= MAX_DISCOVERY_KEY_LENGTH;
    }

    public static boolean canDiscover(String primary, String key, boolean known, boolean already) {
        return "dragonborn".equals(primary) && validStoredDiscovery(key) && known && !already;
    }

    /** Generic class nodes remain unavailable until Dragonborn's authored graph/runtime is wired. */
    public static boolean canUnlockGenericSkill(String primary) {
        return !"dragonborn".equals(primary);
    }

    public static boolean canSelectArchetype(String primary) {
        return !"dragonborn".equals(primary);
    }

    public static int rewardPoints(int current, int amount) {
        long total = (long)Math.max(0, current) + (long)Math.max(0, amount);
        return (int)Math.min(MAX_POINTS, total);
    }
}
