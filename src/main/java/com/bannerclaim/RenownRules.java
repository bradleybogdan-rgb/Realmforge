package com.bannerclaim;

/** Pure, dependency-free renown balancing. No world ticks, entities or chunk reads. */
final class RenownRules {
    private RenownRules() {}
    static final int MAX_ACTIVE_FEATS = 80;
    static final int MAX_FOREIGN_RENOWN = 65;
    static final int MAX_LEGACY_ECHO = 12;
    static int dailyUpgrade(int credited,int candidate){return Math.max(0,Math.max(0,candidate)-Math.max(0,credited));}

    static int clamp(int value) { return Math.max(0, Math.min(100, value)); }
    static String tier(int score) {
        return score >= 90 ? "Living Legend" : score >= 70 ? "Legendary"
            : score >= 50 ? "Renowned Champion" : score >= 30 ? "Proven Warrior"
            : score >= 15 ? "Recognized" : "Unknown";
    }
    /** Old deeds retain a small collective echo, but cannot maintain maximum fame. */
    static double liveContribution(int points, long elapsedDays, int grade) {
        long halfLife = grade >= 3 ? 400 : grade == 2 ? 270 : 110;
        return points * 0.92 * Math.pow(0.5, Math.max(0L, elapsedDays) / (double) halfLife);
    }
    static double legacyContribution(int points) { return points * 0.08; }
    static int constrainedScore(double local, double foreign, double echo, int majorKinds, int epicKinds) {
        int raw = clamp((int) Math.round(local + Math.min(MAX_FOREIGN_RENOWN, foreign)
            + Math.min(MAX_LEGACY_ECHO, echo)));
        // Top levels require different remarkable deeds, not repeated farmable kills.
        if (majorKinds < 1) return Math.min(raw, 29);
        if (majorKinds < 2) return Math.min(raw, 49);
        if (epicKinds < 1 || majorKinds < 3) return Math.min(raw, 69);
        if (epicKinds < 2 || majorKinds < 4) return Math.min(raw, 89);
        return raw;
    }
    static int repeatedFeatPoints(int base, int sameTypeRecent) {
        if (sameTypeRecent <= 0) return base;
        return Math.max(1, (int) Math.round(base * (sameTypeRecent == 1 ? 0.38 : 0.15)));
    }
    static String title(String creatureName, int grade, long seed) {
        String name = creatureName == null ? "Creature" : creatureName.trim();
        if (name.length() > 52) name = name.substring(0, 52).trim();
        if (name.isBlank()) name = "Creature";
        String[] suffixes = grade >= 3 ? new String[]{"Slayer", "Bane", "Conqueror", "Vanquisher"}
            : grade == 2 ? new String[]{"Slayer", "Hewer", "Bane", "Hunter"}
            : new String[]{"Hunter", "Foe", "Hewer"};
        return name + " " + suffixes[(int) Math.floorMod(seed, suffixes.length)];
    }
    static long delay(String storyKey, String kingdom, int grade) {
        long hash = (long) storyKey.hashCode() * 0x9E3779B97F4A7C15L ^ kingdom.hashCode();
        return grade >= 3 ? 3 + Math.floorMod(hash, 13L)
            : grade == 2 ? 12 + Math.floorMod(hash, 35L)
            : 30 + Math.floorMod(hash, 70L);
    }
}
