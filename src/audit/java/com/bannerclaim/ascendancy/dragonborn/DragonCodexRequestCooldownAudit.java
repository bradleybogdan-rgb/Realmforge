package com.bannerclaim.ascendancy.dragonborn;

import java.math.BigInteger;
import java.util.Random;

public final class DragonCodexRequestCooldownAudit {
    private static long assertions;
    private static void check(boolean actual, boolean expected, String label) {
        assertions++;
        if (actual != expected) throw new AssertionError(label + " expected=" + expected + " actual=" + actual);
    }
    private static boolean oracle(long now, long previous, int cooldown) {
        if (cooldown <= 0 || now < previous) return false;
        BigInteger elapsed = BigInteger.valueOf(now).subtract(BigInteger.valueOf(previous));
        return elapsed.signum() >= 0 && elapsed.compareTo(BigInteger.valueOf(cooldown)) < 0;
    }
    public static void main(String[] args) {
        check(DragonCodexRequestCooldownRules.isCoolingDown(0, -1000, 10), false, "first request");
        check(DragonCodexRequestCooldownRules.isCoolingDown(0, 0, 10), true, "zero elapsed");
        check(DragonCodexRequestCooldownRules.isCoolingDown(9, 0, 10), true, "inside window");
        check(DragonCodexRequestCooldownRules.isCoolingDown(10, 0, 10), false, "exact boundary");
        check(DragonCodexRequestCooldownRules.isCoolingDown(11, 0, 10), false, "past boundary");
        check(DragonCodexRequestCooldownRules.isCoolingDown(0, 1000, 10), false, "clock rewind");
        check(DragonCodexRequestCooldownRules.isCoolingDown(Long.MIN_VALUE, Long.MIN_VALUE, 10), true, "min equality");
        check(DragonCodexRequestCooldownRules.isCoolingDown(Long.MAX_VALUE, Long.MAX_VALUE - 9, 10), true, "max near boundary");
        check(DragonCodexRequestCooldownRules.isCoolingDown(Long.MAX_VALUE, Long.MAX_VALUE - 10, 10), false, "max exact boundary");
        check(DragonCodexRequestCooldownRules.isCoolingDown(Long.MAX_VALUE, Long.MIN_VALUE, 10), false, "overflowed elapsed");
        check(DragonCodexRequestCooldownRules.isCoolingDown(Long.MIN_VALUE, Long.MAX_VALUE, 10), false, "reverse extreme clock");
        check(DragonCodexRequestCooldownRules.isCoolingDown(5, 5, 0), false, "zero cooldown");
        check(DragonCodexRequestCooldownRules.isCoolingDown(5, 5, -1), false, "negative cooldown");

        Random random = new Random(0x434f444558434f4fL);
        for (int i = 0; i < 100_000; i++) {
            long now = random.nextLong(), previous = random.nextLong();
            int cooldown = random.nextInt(65) - 1;
            check(DragonCodexRequestCooldownRules.isCoolingDown(now, previous, cooldown),
                    oracle(now, previous, cooldown), "random signed long " + i);
        }
        for (int i = 0; i < 50_000; i++) {
            long previous = random.nextLong();
            int cooldown = random.nextInt(64) + 1;
            for (long delta : new long[]{-1, 0, 1, cooldown - 1L, cooldown, cooldown + 1L}) {
                long now = previous + delta;
                check(DragonCodexRequestCooldownRules.isCoolingDown(now, previous, cooldown),
                        oracle(now, previous, cooldown), "boundary sweep " + i + "/" + delta);
            }
        }
        System.out.println("DragonCodexRequestCooldownAudit: " + assertions + " assertions passed; seed=0x434f444558434f4f");
    }
}
