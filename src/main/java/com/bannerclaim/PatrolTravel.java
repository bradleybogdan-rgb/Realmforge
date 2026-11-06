package com.bannerclaim;

/** Fractional travel is retained between observations, regardless of map refresh rate. */
final class PatrolTravel {
    private PatrolTravel() {}

    static double advance(double position, int target, long elapsed, long duration) {
        if (elapsed <= 0) return position;
        if (duration <= elapsed) return target;
        return position + (target - position) * ((double) elapsed / duration);
    }
}
