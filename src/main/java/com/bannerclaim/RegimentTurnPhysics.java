package com.bannerclaim;

/**
 * Constant-time, allocation-free rigid-formation turning limit.
 *
 * The formation center is free to continue translating. For a proposed turn we
 * evaluate the exact displacement of its four outermost formation slots:
 *   soldier step = center step + (rotated slot offset - current slot offset).
 * The largest permitted angle is the one for which no corner travels farther
 * than a soldier's normal movement budget in one tick. This is geometry, not a
 * hard-coded degrees-per-tick penalty or a stop-before-turn state.
 *
 * The inputs describe the regiment footprint in local coordinates: 'across'
 * increases to its right, 'depth' increases toward its rear. The method is
 * independent of Minecraft and does not query the world or individual AI.
 */
final class RegimentTurnPhysics {
    private RegimentTurnPhysics() {}

    static double limitedAngle(double forwardX, double forwardZ,
                               double targetX, double targetZ,
                               double centerStepX, double centerStepZ,
                               double soldierStepBudget,
                               double minAcross, double maxAcross,
                               double minDepth, double maxDepth) {
        if (!(soldierStepBudget > 0) || !Double.isFinite(soldierStepBudget)) return 0;
        double desired = Math.atan2(forwardX * targetZ - forwardZ * targetX,
                                    forwardX * targetX + forwardZ * targetZ);
        if (!Double.isFinite(desired) || Math.abs(desired) < 1.0e-7) return 0;
        if (fits(forwardX, forwardZ, desired, centerStepX, centerStepZ,
                 soldierStepBudget, minAcross, maxAcross, minDepth, maxDepth)) return desired;

        // A monotonic search on the maximum outer-slot displacement. Only four
        // points are evaluated per iteration, regardless of soldier count.
        double sign = Math.signum(desired), low = 0, high = Math.abs(desired);
        for (int i = 0; i < 13; i++) {
            double mid = (low + high) * .5;
            if (fits(forwardX, forwardZ, sign * mid, centerStepX, centerStepZ,
                     soldierStepBudget, minAcross, maxAcross, minDepth, maxDepth)) low = mid;
            else high = mid;
        }
        return sign * low;
    }

    static double maxSlotStep(double forwardX, double forwardZ, double angle,
                              double centerStepX, double centerStepZ,
                              double minAcross, double maxAcross,
                              double minDepth, double maxDepth) {
        double cs = Math.cos(angle) - 1.0, sn = Math.sin(angle);
        double maximum = 0;
        for (int side = 0; side < 2; side++) {
            double across = side == 0 ? minAcross : maxAcross;
            for (int end = 0; end < 2; end++) {
                double depth = end == 0 ? minDepth : maxDepth;
                double rx = across * forwardZ - depth * forwardX;
                double rz = -across * forwardX - depth * forwardZ;
                double dx = centerStepX + cs * rx - sn * rz;
                double dz = centerStepZ + sn * rx + cs * rz;
                maximum = Math.max(maximum, Math.hypot(dx, dz));
            }
        }
        return maximum;
    }

    private static boolean fits(double fx, double fz, double angle,
                                double stepX, double stepZ, double budget,
                                double minAcross, double maxAcross,
                                double minDepth, double maxDepth) {
        // Include a tiny numerical tolerance; this is not an extra speed allowance.
        double limitSq = budget * budget + 1.0e-10;
        double cs = Math.cos(angle) - 1.0, sn = Math.sin(angle);
        for (int side = 0; side < 2; side++) {
            double across = side == 0 ? minAcross : maxAcross;
            for (int end = 0; end < 2; end++) {
                double depth = end == 0 ? minDepth : maxDepth;
                double rx = across * fz - depth * fx;
                double rz = -across * fx - depth * fz;
                double dx = stepX + cs * rx - sn * rz;
                double dz = stepZ + sn * rx + cs * rz;
                if (dx * dx + dz * dz > limitSq) return false;
            }
        }
        return true;
    }
}
