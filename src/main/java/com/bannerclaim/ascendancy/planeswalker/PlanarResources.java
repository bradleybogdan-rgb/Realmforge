package com.bannerclaim.ascendancy.planeswalker;

/** Pure rules shared by the cast, resource display, and audit. */
public record PlanarResources(int charge, int instability, long lockUntil) {
    public static final int MAX = 100;
    public static final int STEP_COST = 12;
    public static final int STEP_INSTABILITY = 8;
    public static final int STEP_COOLDOWN = 80;
    public static final int RUPTURE_LOCK = 200;

    public PlanarResources {
        charge = Math.clamp(charge, 0, MAX);
        instability = Math.clamp(instability, 0, MAX);
        lockUntil = Math.max(0, lockUntil);
    }

    public enum Band { STABLE, RESONANCE, FRACTURE, CRITICAL, RUPTURE }

    public Band band() {
        if (instability < 25) return Band.STABLE;
        if (instability < 50) return Band.RESONANCE;
        if (instability < 80) return Band.FRACTURE;
        return instability < MAX ? Band.CRITICAL : Band.RUPTURE;
    }

    public boolean canCast(long tick) {
        return tick >= lockUntil && charge >= STEP_COST && instability < MAX;
    }

    public PlanarResources spendStep(long tick) {
        if (!canCast(tick)) throw new IllegalStateException("Planar resources unavailable");
        return changeInstability(charge - STEP_COST, STEP_INSTABILITY, tick);
    }

    public PlanarResources changeInstability(int remainingCharge, int delta, long tick) {
        return instability + delta >= MAX
                ? new PlanarResources(remainingCharge, 55, Math.max(lockUntil, tick + RUPTURE_LOCK))
                : new PlanarResources(remainingCharge, instability + delta, lockUntil);
    }

    public PlanarResources recover(boolean resting) {
        return new PlanarResources(charge + 2, instability - (resting ? 1 : 0), lockUntil);
    }
}
