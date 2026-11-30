package com.bannerclaim.ascendancy.dragonborn;

import java.math.BigInteger;
import java.util.Random;

/** Deterministic regression/fuzz audit for V19 area-key and sound debounce rules. */
public final class DragonStormGroundAudioRulesAudit {
    private static long assertions;
    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }
    private static boolean oracle(long now, Long last) {
        if (last == null || now < last) return true;
        return BigInteger.valueOf(now).subtract(BigInteger.valueOf(last))
            .compareTo(BigInteger.valueOf(55L)) >= 0;
    }
    private static long oracleKey(double x, double z) {
        long cx = ((long) Math.floor(x)) >> 4;
        long cz = ((long) Math.floor(z)) >> 4;
        return (cx << 32) ^ (cz & 0xffffffffL);
    }
    public static void main(String[] args) {
        check(DragonStormGroundAudioRules.COOLDOWN_TICKS == 55L, "cooldown constant");
        check(DragonStormGroundAudioRules.shouldPlay(100L, null), "first zone event");
        check(!DragonStormGroundAudioRules.shouldPlay(154L, 100L), "54-tick debounce");
        check(DragonStormGroundAudioRules.shouldPlay(155L, 100L), "55-tick expiry");
        check(DragonStormGroundAudioRules.shouldPlay(99L, 100L), "tick rollback clears debounce");
        check(!DragonStormGroundAudioRules.shouldPlay(Long.MAX_VALUE, Long.MAX_VALUE - 54L), "high-end 54 ticks");
        check(DragonStormGroundAudioRules.shouldPlay(Long.MAX_VALUE, Long.MAX_VALUE - 55L), "high-end exact expiry");
        check(DragonStormGroundAudioRules.shouldPlay(Long.MIN_VALUE, Long.MAX_VALUE), "clock rollback across extremes");
        check(DragonStormGroundAudioRules.shouldPlay(Long.MAX_VALUE, Long.MIN_VALUE), "overflow-safe extreme elapsed");

        double[] edge = {-30_000_000.1, -16.001, -16.0, -15.999, -1.0, -0.001, 0.0, 15.999, 16.0, 30_000_000.1};
        for (double x : edge) for (double z : edge)
            check(DragonStormGroundAudioRules.chunkKey(x, z) == oracleKey(x, z), "coordinate boundary key");

        Random rng = new Random(0x563139415544494fL);
        for (int i = 0; i < 100_000; i++) {
            int cx = rng.nextInt(), cz = rng.nextInt();
            long key = DragonStormGroundAudioRules.packChunks(cx, cz);
            check(key == (((long) cx << 32) ^ (cz & 0xffffffffL)), "packed chunk key");
            double x = rng.nextDouble() * 60_000_000.0 - 30_000_000.0;
            double z = rng.nextDouble() * 60_000_000.0 - 30_000_000.0;
            check(DragonStormGroundAudioRules.chunkKey(x, z) == oracleKey(x, z), "seeded coordinate key");
            long now = rng.nextLong(), last = rng.nextLong();
            check(DragonStormGroundAudioRules.shouldPlay(now, last) == oracle(now, last), "seeded debounce oracle");
        }
        System.out.println("PASS: V19 storm-ground audio rules " + assertions + " assertions (seed 0x563139415544494f)");
    }
}
