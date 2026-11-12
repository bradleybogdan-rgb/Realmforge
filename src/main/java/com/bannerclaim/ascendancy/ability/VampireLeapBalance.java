package com.bannerclaim.ascendancy.ability;

/** Deterministic timing for Predator's Leap contact impacts and held prey. */
public final class VampireLeapBalance {
    public static float impactDamage(boolean apex) {return 2.5F+(apex?.5F:0);}
    public static boolean contactWindow(long now,long start,int windowTicks) {
        return now-start>=2&&now-start<=windowTicks;
    }
    public static boolean readyToLand(long now,long started,boolean onGround,int windowTicks) {
        return onGround&&now-started>=5&&now-started<=windowTicks;
    }
    /** Control ranks extend the actual immobilization, not the leap's direction or damage. */
    public static int pinTicks(int controlRanks) {
        return 20+2*Math.max(0,Math.min(4,controlRanks));
    }
    private VampireLeapBalance() { }
}
