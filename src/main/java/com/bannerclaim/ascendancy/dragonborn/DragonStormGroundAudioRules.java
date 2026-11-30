package com.bannerclaim.ascendancy.dragonborn;

/** Pure rules for the V19 storm-ground sound debounce and area key. */
public final class DragonStormGroundAudioRules {
    public static final long COOLDOWN_TICKS = 55L;

    private DragonStormGroundAudioRules() {}

    /** Preserve the V19 floor-to-chunk packing for valid Minecraft world coordinates. */
    public static long chunkKey(double x, double z) {
        long cx = ((long) Math.floor(x)) >> 4;
        long cz = ((long) Math.floor(z)) >> 4;
        return packChunks(cx, cz);
    }

    /** Pack signed 32-bit chunk coordinates into a collision-free 64-bit key. */
    public static long packChunks(long cx, long cz) {
        return (cx << 32) ^ (cz & 0xffffffffL);
    }

    /** True when no prior zone event exists, the clock reset, or the debounce elapsed. */
    public static boolean shouldPlay(long tick, Long lastTick) {
        if (lastTick == null || tick < lastTick) return true;
        if (lastTick > Long.MAX_VALUE - COOLDOWN_TICKS) return false;
        return tick >= lastTick + COOLDOWN_TICKS;
    }
}
