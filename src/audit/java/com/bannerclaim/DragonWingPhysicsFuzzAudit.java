package com.bannerclaim;

import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
import java.util.Random;

/** Deterministic edge and fuzz audit for the pure DragonWingPhysics helper. */
public final class DragonWingPhysicsFuzzAudit {
    private static long assertions;
    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message + " (#" + assertions + ")");
    }

    public static void main(String[] args) {
        deploymentSweep();
        deploymentGateExhaustive();
        nonFiniteInputs();
        zeroLookMomentumProbe();
        randomizedSweep();
        System.out.println("DragonWingPhysics fuzz audit PASS: " + assertions + " assertions; seed 0x5246445241474f4e");
    }

    private static void deploymentSweep() {
        double prior = 0;
        for (int ticks = -64; ticks <= 64; ticks++) {
            double value = DragonWingPhysics.deployment(ticks);
            check(Double.isFinite(value) && value >= 0 && value <= 1, "deployment bounded at tick " + ticks);
            check(value >= prior, "deployment monotone at tick " + ticks);
            if (ticks <= 0) check(value == 0, "deployment remains folded at tick " + ticks);
            if (ticks >= 8) check(value == 1, "deployment saturated at tick " + ticks);
            prior = value;
        }
    }

    private static void deploymentGateExhaustive() {
        for (int mask = 0; mask < 128; mask++) {
            boolean dragon = (mask & 1) != 0, membranes = (mask & 2) != 0;
            boolean grounded = (mask & 4) != 0, liquid = (mask & 8) != 0;
            boolean flying = (mask & 16) != 0, riding = (mask & 32) != 0;
            boolean spectator = (mask & 64) != 0;
            boolean expected = dragon && membranes && !grounded && !liquid && !flying && !riding && !spectator;
            check(DragonWingPhysics.canDeploy(dragon, membranes, grounded, liquid, flying, riding, spectator) == expected,
                "deployment gate mask " + mask);
        }
    }

    private static void nonFiniteInputs() {
        double[] invalid = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (int field = 0; field < 6; field++) for (double bad : invalid) {
            double vx=.2, vy=-.4, vz=.1, lx=1, ly=0, lz=0;
            switch (field) {
                case 0 -> vx=bad;
                case 1 -> vy=bad;
                case 2 -> vz=bad;
                case 3 -> lx=bad;
                case 4 -> ly=bad;
                case 5 -> lz=bad;
                default -> throw new AssertionError();
            }
            var result = DragonWingPhysics.advanceDeployed(true, true, false, 8, vx, vy, vz, lx, ly, lz);
            check(result.mode() == DragonWingPhysics.Mode.FOLDED && !result.stabilized(), "nonfinite rejected field=" + field);
            check(result.motion().x() == 0 && result.motion().y() == 0 && result.motion().z() == 0,
                "nonfinite motion sanitized field=" + field);
        }
    }

    private static void zeroLookMomentumProbe() {
        var result = DragonWingPhysics.advanceDeployed(true, true, false, 8,
            2, -.5, 2, 0, 0, 0);
        check(result.mode() == DragonWingPhysics.Mode.GLIDING, "vertical look keeps glide mode");
        check(Math.abs(result.motion().x() - 1.97) < 1e-12
                && Math.abs(result.motion().z() - 1.97) < 1e-12,
            "near-zero horizontal look damps inherited momentum without adding thrust");
    }

    private static void randomizedSweep() {
        Random rng = new Random(0x5246445241474f4eL);
        for (int i = 0; i < 100_000; i++) {
            boolean deployed = rng.nextBoolean(), gliding = rng.nextBoolean(), gripping = rng.nextBoolean();
            boolean safeGripEntry = rng.nextBoolean();
            int ticks = rng.nextInt(41) - 20;
            double vx = range(rng, -3, 3), vy = range(rng, -3, 3), vz = range(rng, -3, 3);
            double lx = range(rng, -1, 1), ly = range(rng, -1, 1), lz = range(rng, -1, 1);
            var result = DragonWingPhysics.advanceDeployed(deployed, gliding, gripping, ticks,
                vx, vy, vz, lx, ly, lz, safeGripEntry);
            var m = result.motion();
            check(Double.isFinite(m.x()) && Double.isFinite(m.y()) && Double.isFinite(m.z()), "finite random output " + i);
            if (result.mode() == DragonWingPhysics.Mode.FOLDED) {
                check(!result.stabilized(), "folded state never stabilizes " + i);
            } else if (result.mode() == DragonWingPhysics.Mode.GRIPPING) {
                check(result.stabilized() == (ticks >= 8 && safeGripEntry && vy >= -.22), "grip proof gate " + i);
                check(m.y() < 0, "grip output remains descending " + i);
            } else {
                check(result.stabilized() == (ticks >= 8 && m.y() >= -.22), "deployment proof gate " + i);
                check(m.y() < 0, "deployed output does not create ascent " + i);
                if (result.mode() == DragonWingPhysics.Mode.GLIDING && ticks >= 8
                        && Math.hypot(lx, lz) >= 1.0e-5)
                    check(Math.hypot(m.x(), m.z()) <= DragonWingPhysics.MAX_HORIZONTAL + 1e-9,
                        "fully deployed glide horizontal cap " + i);
            }
        }
    }

    private static double range(Random rng, double min, double max) {
        return min + rng.nextDouble() * (max - min);
    }

    private DragonWingPhysicsFuzzAudit() {}
}
