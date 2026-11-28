package com.bannerclaim;

import com.bannerclaim.ascendancy.ability.DragonBreathRules;
import java.util.Random;

/** Independent boundary-weighted oracle for pure breath rules. */
public final class DragonBreathRulesFuzzAudit {
    private static long assertions;
    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }
    private static int boundedOracle(long value) {
        if (value < 0) return 0;
        if (value > 65) return 65;
        return (int)value;
    }
    private static DragonBreathRules.Stage stageOracle(long value) {
        if (value < 12) return DragonBreathRules.Stage.INHALING;
        if (value > 65) return DragonBreathRules.Stage.OVERHEATED;
        if (value >= 45) return DragonBreathRules.Stage.PRESSURIZED;
        return DragonBreathRules.Stage.READY;
    }
    private static long sample(Random rng, long[] edges) {
        return rng.nextInt(4) == 0 ? edges[rng.nextInt(edges.length)] : rng.nextLong();
    }
    private static boolean cooldownOracle(long now, long last) {
        if (last < 0 || now < last) return false;
        return now - last < 100;
    }
    public static void main(String[] args) {
        long[] heldEdges = {Long.MIN_VALUE, -1, 0, 1, 11, 12, 44, 45, 64, 65, 66, 100, Long.MAX_VALUE};
        long[] tickEdges = {Long.MIN_VALUE, -1000000, -1, 0, 1, 99, 100, 101, 200, Long.MAX_VALUE};
        for (long value : heldEdges) {
            check(DragonBreathRules.boundedTicks(value) == boundedOracle(value), "fixed clamp " + value);
            check(DragonBreathRules.validRelease(value) == (value >= 12 && value <= 65), "fixed release " + value);
            check(DragonBreathRules.stage(value) == stageOracle(value), "fixed stage " + value);
        }
        for (int t = 0; t <= 65; t++) {
            check(DragonBreathRules.reach(t) >= (t == 0 ? 5.0 : DragonBreathRules.reach(t-1)), "reach monotonic " + t);
            check(DragonBreathRules.damage(t) >= (t == 0 ? 2.0f : DragonBreathRules.damage(t-1)), "damage monotonic " + t);
            check(DragonBreathRules.normalizedPressure(t) >= (t == 0 ? 0.0 : DragonBreathRules.normalizedPressure(t-1)), "pressure monotonic " + t);
        }
        check(DragonBreathRules.reach(Long.MAX_VALUE) == 12.0, "reach saturation");
        check(DragonBreathRules.damage(Long.MAX_VALUE) == DragonBreathRules.damage(65), "damage saturation");
        check(DragonBreathRules.aimDotThreshold(44) == 0.79 && DragonBreathRules.aimDotThreshold(45) == 0.70, "aim threshold step");
        Random rng = new Random(0x5246445245415448L);
        for (int i = 0; i < 100_000; i++) {
            long held = sample(rng, heldEdges);
            int bounded = boundedOracle(held);
            check(DragonBreathRules.boundedTicks(held) == bounded, "fuzz clamp " + i);
            check(DragonBreathRules.validRelease(held) == (held >= 12 && held <= 65), "fuzz release " + i);
            check(DragonBreathRules.stage(held) == stageOracle(held), "fuzz stage " + i);
            check(DragonBreathRules.normalizedPressure(held) == bounded / 65.0, "fuzz pressure " + i);
            check(DragonBreathRules.reach(held) == Math.min(12.0, 5.0 + bounded * 0.11), "fuzz reach " + i);
            float expectedDamage = 2.0f + Math.min(5.0f, bounded * 0.085f);
            check(DragonBreathRules.damage(held) == expectedDamage, "fuzz damage " + i);
            check(DragonBreathRules.aimDotThreshold(held) == (bounded >= 45 ? 0.70 : 0.79), "fuzz aim " + i);
            long now = sample(rng, tickEdges), last = sample(rng, tickEdges);
            check(DragonBreathRules.coolingDown(now, last) == cooldownOracle(now, last), "fuzz cooldown " + i);
        }
        System.out.println("DragonBreathRules fuzz audit passed: " + assertions + " assertions; seed 0x5246445245415448");
    }
}
