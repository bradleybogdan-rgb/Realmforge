package com.bannerclaim.ascendancy.ability;

/** Timing and geometry shared by the authoritative phases and their combat HUD. */
public final class VampireManeuverRules {
    private VampireManeuverRules() {}

    public static boolean onBeat(long elapsed, int controlRank, int pressure) {
        return elapsed >= 18 && elapsed <= 26 + Math.clamp(controlRank, 0, 4) * 2 && pressure >= 12;
    }

    public static double segmentParameter(double x, double y, double z, double dx, double dy, double dz) {
        double length = dx*dx + dy*dy + dz*dz;
        return length < 1e-8 ? 0 : Math.clamp((x*dx + y*dy + z*dz) / length, 0, 1);
    }

    public static boolean crossedForecast(double distanceSquared, double alignment) {
        return distanceSquared >= 2.25 && Math.abs(alignment) <= .65;
    }
}
