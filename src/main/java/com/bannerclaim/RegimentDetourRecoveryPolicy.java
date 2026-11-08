package com.bannerclaim;

/**
 * Small, deterministic rules for recognizing formation deadlocks without
 * mistaking a legitimate long route around a wall for a stationary soldier.
 * Used only by BannerAI's already-budgeted movement samples.
 */
final class RegimentDetourRecoveryPolicy {
    private RegimentDetourRecoveryPolicy() {}

    /** Did a soldier advance toward its current reachable target, or make
     * meaningful net travel while following the regiment's shared corridor?
     * Pure tangential shuffling outside a shared route is not progress.
     */
    static boolean progressing(double previousError,double currentError,
                               double netTravel,boolean sharedRoute) {
        if(currentError<=1.4)return true;
        if(previousError-currentError>=.55)return true;
        return sharedRoute && netTravel>=1.4;
    }

    /** The virtual center reaching a queued checkpoint does not mean its
     * physical ranks have made it around the wall. Give them a bounded
     * regroup interval, then continue if a few are still stranded; the
     * shared rescue route handles the stragglers.
     */
    static boolean queuedWaypointReady(int living,int arrived,long waitTicks) {
        if(living<=0)return true;
        int quorum=Math.max(1,(living*2+2)/3);
        return arrived>=quorum || waitTicks>=160;
    }

    /** A stationary center at a complex wall corner should temporarily
     * loosen its ranks, not keep them squeezed against the same obstacle.
     * Block collision remains authoritative; this never moves through stone.
     */
    static double obstructedCompression(int stagnantWindows) {
        return stagnantWindows>=3?0.35:1.0;
    }

    /** Keep the two lanes during the actual bottleneck, but don't leave the
     * survivors squeezed indefinitely once the virtual center has arrived.
     * Their shared recorded history remains available while they regroup.
     */
    static double arrivalCompression(long ticksAfterArrival,boolean soldiersStillSeparated) {
        if(!soldiersStillSeparated)return 0.0;
        if(ticksAfterArrival<32)return 1.0;
        if(ticksAfterArrival>=64)return 0.0;
        return (64-ticksAfterArrival)/32.0;
    }
}
