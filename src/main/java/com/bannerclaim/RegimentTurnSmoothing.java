package com.bannerclaim;

/**
 * Inertial-looking wheel motion without extra world queries or individual AI.
 *
 * The existing RegimentTurnPhysics calculation is the HARD physical limit: this
 * helper can only use a smaller rotation. A short angular-acceleration ramp
 * and a braking-distance target ease into and out of bends. Both are scaled
 * from the soldier's speed budget and the formation's outermost radius, so
 * larger formations naturally take longer to build and shed angular speed.
 *
 * No allocations, trigonometric search, entity iteration, or world access.
 */
final class RegimentTurnSmoothing {
    private RegimentTurnSmoothing() {}

    static double acceleration(double soldierStepBudget,
                               double minAcross, double maxAcross,
                               double minDepth, double maxDepth) {
        double across = Math.max(Math.abs(minAcross), Math.abs(maxAcross));
        double depth = Math.max(Math.abs(minDepth), Math.abs(maxDepth));
        double radius = Math.hypot(across, depth);
        // Reach the physically possible wheel speed over roughly four ticks.
        // The small minimum keeps even exceptionally long formations responsive.
        return Math.max(0.00035, Math.min(0.16,
            soldierStepBudget * 0.28 / Math.max(1.4, radius)));
    }

    /**
     * @param physicalAngle the already-computed hard limit, signed toward target
     * @param previousAngle the actual angle used on the preceding tick
     * @return an angle with the same sign as the requested turn, never greater
     *         than the physical cap or remaining target angle
     */
    static double easeAngle(double forwardX, double forwardZ,
                            double targetX, double targetZ,
                            double physicalAngle, double previousAngle,
                            double soldierStepBudget,
                            double minAcross, double maxAcross,
                            double minDepth, double maxDepth) {
        double remaining = Math.atan2(forwardX * targetZ - forwardZ * targetX,
                                      forwardX * targetX + forwardZ * targetZ);
        if (!Double.isFinite(remaining) || !Double.isFinite(physicalAngle)
                || Math.abs(remaining) < 1.0e-7 || Math.abs(physicalAngle) < 1.0e-8)
            return 0;
        double sign = Math.signum(remaining);
        if (Math.signum(physicalAngle) != sign) return 0;
        // Settle within a quarter degree; avoid a long, invisible asymptotic tail.
        if (Math.abs(remaining) <= .004 && Math.abs(physicalAngle) >= Math.abs(remaining))
            return remaining;
        double accel = acceleration(soldierStepBudget,
                                    minAcross, maxAcross, minDepth, maxDepth);
        double cap = Math.min(Math.abs(remaining), Math.abs(physicalAngle));
        // As the corner finishes, lower the desired angular speed early enough
        // to brake rather than abruptly snapping to the final orientation.
        double brakingSpeed = Math.sqrt(2.0 * accel * Math.abs(remaining));
        // Proportional final approach rounds off the last few degrees instead
        // of consuming the entire remaining angle in one abrupt final tick.
        double desired = Math.min(cap, Math.min(brakingSpeed, Math.abs(remaining) * 0.24));
        double previousAlong = Double.isFinite(previousAngle) ? previousAngle * sign : 0;
        double speed;
        if (previousAlong < desired)
            speed = Math.min(desired, Math.max(0, previousAlong + accel));
        else
            speed = Math.max(desired, previousAlong - accel);
        // A new command can reverse direction; wait for the old wheel to
        // decelerate rather than briefly turning away from the new destination.
        return sign * Math.min(cap, Math.max(0, speed));
    }
}
