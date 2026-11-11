package com.bannerclaim.ascendancy.ability;

/** Shared pure wall-grip rules: a crouched airborne vampire remains latched until
 * they release Sneak, leave the wall, or actively cast a new leap. No hold timer.
 */
public final class WallLatchPhysics {
    public static double verticalSpeed(long elapsedTicks,int ignoredDurationRanks,double ignoredVelocity) {
        return 0; // Grip remains stationary indefinitely; no forced sliding.
    }
    public static boolean eligible(boolean sneaking,boolean airborne,boolean adjacent,
                                   boolean passenger,boolean water,boolean unlocked) {
        return sneaking && airborne && adjacent && !passenger && !water && unlocked;
    }
    private WallLatchPhysics() { }
}
