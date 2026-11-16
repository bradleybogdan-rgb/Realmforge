package com.bannerclaim.ascendancy.ability;

/**
 * Pure deterministic rules for a Dragonborn's pressure-based breath.
 * Charge, shape, damage and reach are defined once for client display and server combat.
 * Charge time always comes from authoritative server game ticks for combat.
 */
public final class DragonBreathRules {
    public static final int MIN_TICKS = 12;
    public static final int MAX_TICKS = 65;
    public static final int COOLDOWN_TICKS = 100;

    public enum Stage { INHALING, READY, PRESSURIZED, OVERHEATED }
    public static int boundedTicks(long heldTicks) {
        return (int)Math.max(0, Math.min(MAX_TICKS, heldTicks));
    }
    public static Stage stage(long heldTicks) {
        if(heldTicks < MIN_TICKS) return Stage.INHALING;
        if(heldTicks > MAX_TICKS) return Stage.OVERHEATED;
        if(heldTicks >= 45) return Stage.PRESSURIZED;
        return Stage.READY;
    }
    public static boolean validRelease(long heldTicks) {
        return heldTicks >= MIN_TICKS && heldTicks <= MAX_TICKS;
    }
    public static double normalizedPressure(long heldTicks) {
        return boundedTicks(heldTicks)/(double)MAX_TICKS;
    }
    public static double reach(long heldTicks) {
        int ticks=boundedTicks(heldTicks);
        return Math.min(12.0,5.0 + ticks*0.11);
    }
    public static float damage(long heldTicks) {
        int ticks=boundedTicks(heldTicks);
        return 2.0f + Math.min(5.0f,ticks*0.085f);
    }
    public static double aimDotThreshold(long heldTicks) {
        return boundedTicks(heldTicks)>=45?0.70:0.79;
    }
    public static boolean coolingDown(long now,long lastReleaseTick) {
        return lastReleaseTick >= 0 && now >= lastReleaseTick
            && now-lastReleaseTick < COOLDOWN_TICKS;
    }
    private DragonBreathRules(){}
}
