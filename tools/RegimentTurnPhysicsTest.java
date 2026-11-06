package com.bannerclaim;

/** Standalone Java 21 smoke tests: no Minecraft/NeoForge dependencies. */
public final class RegimentTurnPhysicsTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static double turn(double width, double depth, double step, double speed) {
        return RegimentTurnPhysics.limitedAngle(0, 1, 1, 0, 0, step, speed,
                -width / 2, width / 2, -depth / 2, depth / 2);
    }
    public static void main(String[] args) {
        double small = turn(4, 4, .19, .58);
        double medium = turn(14, 14, .19, .58);
        double large = turn(35, 28, .19, .58);
        check(small < 0 && medium < 0 && large < 0, "Turn direction must match target");
        check(Math.abs(small) > Math.abs(medium) && Math.abs(medium) > Math.abs(large),
              "Wider regiments must turn more slowly at the same soldier speed");
        check(RegimentTurnPhysics.maxSlotStep(0, 1, large, 0, .19,
                -17.5, 17.5, -14, 14) <= .58001, "Corner must not exceed running speed");
        double left = RegimentTurnPhysics.limitedAngle(0, 1, -1, 0, 0, .19,
                .58, -17.5, 17.5, -14, 14);
        check(left > 0 && Math.abs(left + large) < 1e-5, "Left/right turns should be symmetric");
        double atRest = RegimentTurnPhysics.limitedAngle(0, 1, 1, 0, 0, 0,
                .58, -17.5, 17.5, -14, 14);
        check(Math.abs(atRest) > Math.abs(large), "A stationary center has more turning budget");
        double aligned = RegimentTurnPhysics.limitedAngle(0, 1, 0, 1, 0, .19,
                .58, -17.5, 17.5, -14, 14);
        check(aligned == 0, "Straight marching must not introduce a turn");
        check(Math.abs(turn(0, 0, .19, .58)) > 1.5,
                "A single central soldier has no rigid-body turning constraint");
        java.util.Random random = new java.util.Random(42);
        for (int i = 0; i < 2000; i++) {
            double heading = random.nextDouble() * Math.PI * 2;
            double wanted = random.nextDouble() * Math.PI * 2;
            double fx = Math.sin(heading), fz = Math.cos(heading);
            double tx = Math.sin(wanted), tz = Math.cos(wanted);
            double cx = random.nextDouble() * .35 - .175;
            double cz = random.nextDouble() * .35 - .175;
            double halfWidth = random.nextDouble() * 24;
            double halfDepth = random.nextDouble() * 24;
            double budget = .29 + random.nextDouble() * .30;
            double allowed = RegimentTurnPhysics.limitedAngle(fx, fz, tx, tz,
                    cx, cz, budget, -halfWidth, halfWidth, -halfDepth, halfDepth);
            double required = RegimentTurnPhysics.maxSlotStep(fx, fz, allowed,
                    cx, cz, -halfWidth, halfWidth, -halfDepth, halfDepth);
            check(required <= budget + 1e-4, "A corner exceeded speed budget at case " + i);
        }
        System.out.printf("PASS: turn limits: small=%.2f, medium=%.2f, large=%.2f degrees/tick%n",
                Math.toDegrees(small), Math.toDegrees(medium), Math.toDegrees(large));
    }
}
