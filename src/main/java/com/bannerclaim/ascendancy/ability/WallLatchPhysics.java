package com.bannerclaim.ascendancy.ability;

/** Shared deterministic client/server wall-hold model. No Minecraft dependencies.
 * The 20-tick pause fires ONCE per continuous crouched wall contact; maintaining
 * contact thereafter gives a controlled slide, not infinite stationary hovering.
 */
public final class WallLatchPhysics {
    public static int holdTicks(int durationRanks) {
        return 20 + 5 * Math.max(0, Math.min(4, durationRanks));
    }
    public static double verticalSpeed(long elapsedTicks, int durationRanks, double verticalVelocity) {
        if (elapsedTicks < holdTicks(durationRanks)) return 0;
        return Math.max(-0.065, Math.min(0, verticalVelocity));
    }
    public static boolean eligible(boolean sneaking, boolean airborne, boolean adjacent,
                                   boolean passenger, boolean water, boolean canUseSkill) {
        return sneaking && airborne && adjacent && !passenger && !water && canUseSkill;
    }
    private WallLatchPhysics() { }
}
