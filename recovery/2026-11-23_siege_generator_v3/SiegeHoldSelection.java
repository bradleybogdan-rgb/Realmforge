package com.bannerclaim;

public final class SiegeHoldSelection {
    private SiegeHoldSelection() {}
    private static final int START = 256, STEP = 512, CULTURES = 22, LEVELS = 4;
    public static final String[] NAMES = {
        "ashspire", "canopyhewn", "cloudstep", "crescentvault", "crownvault",
        "crownward", "crowstep", "deephewn", "earthpylon", "eavecrest",
        "granitecoil", "gravevault", "hearthring", "ironbraced", "luminarch",
        "reedbound", "ridgehall", "stavecrest", "sunstep", "tideward",
        "vaultspan", "veilarch"
    };
    public static int encode(int base, int cultureIndex, int levelIndex, boolean siege) {
        if (!siege) return base;
        if (cultureIndex < 0 || cultureIndex >= CULTURES || levelIndex < 0 || levelIndex >= LEVELS)
            throw new IllegalArgumentException("Invalid siege culture or level");
        if (base < START + 24 || base > START + 160)
            throw new IllegalArgumentException("Invalid siege distance");
        return base + STEP * (cultureIndex * LEVELS + levelIndex);
    }
    public static boolean siege(int encoded) {
        if (encoded < START + 24) return false;
        int amount = encoded - START;
        int index = amount / STEP;
        int distance = amount % STEP;
        return index >= 0 && index < CULTURES * LEVELS && distance >= 24 && distance <= 160;
    }
    public static int distance(int encoded) {
        return siege(encoded) ? (encoded - START) % STEP : encoded;
    }
    public static int cultureIndex(int encoded) {
        if (!siege(encoded)) throw new IllegalArgumentException("Not a valid siege setup");
        return (encoded - START) / STEP / LEVELS;
    }
    public static String culture(int encoded) { return NAMES[cultureIndex(encoded)]; }
    public static int tier(int encoded) {
        if (!siege(encoded)) throw new IllegalArgumentException("Not a valid siege setup");
        return (encoded - START) / STEP % LEVELS + 1;
    }
    public static String cultureButton(int index) {
        return "Hold culture: " + NAMES[Math.floorMod(index,NAMES.length)].toUpperCase(java.util.Locale.ROOT);
    }
    public static String tierButton(int index) {
        return "Hold level: " + (Math.floorMod(index,LEVELS)+1) + " / 4";
    }
    public static void requireValid(int encoded) {
        if (!siege(encoded) && (encoded < 24 || encoded > 160))
            throw new IllegalArgumentException("Unsupported or mismatched battlefield setup packet");
    }
}
