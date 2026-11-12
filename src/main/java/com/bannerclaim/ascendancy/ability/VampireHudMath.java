package com.bannerclaim.ascendancy.ability;

/** Pure deterministic HUD timing math; never a source of ability authority. */
public final class VampireHudMath {
    /** Remaining ticks, including handling old absent/negative and rewound clocks. */
    public static int remaining(long now,long began,int cooldownTicks) {
        if(began<0||now<began||cooldownTicks<=0)return 0;
        long elapsed=now-began;
        return elapsed>=cooldownTicks?0:(int)(cooldownTicks-elapsed);
    }
    /** Rendered progress rounds toward the nearest pixel, always bounded. */
    public static int width(int pixels,int remaining,int total) {
        if(pixels<=0||total<=0||remaining<=0)return 0;
        return Math.max(0,Math.min(pixels,
                (int)Math.round((double)pixels*Math.min(remaining,total)/total)));
    }
    public static int secondsTenths(int remainingTicks) {
        return Math.max(0,(remainingTicks+1)/2); // 20 ticks/s => tenths
    }
    /** An intense gust every quarter-second, not a per-tick physics push. */
    public static boolean veilPulse(long gameTick) {
        return gameTick>=0&&gameTick%5==0;
    }
    public static int segments(int current,int capacity) {
        return Math.max(0,Math.min(Math.max(0,capacity),current));
    }
    private VampireHudMath() {}
}
