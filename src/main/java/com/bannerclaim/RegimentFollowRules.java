package com.bannerclaim;

/** Pure movement-policy decisions for a saved, owner-following player regiment.
 *  Position and path execution remain with PatrolManager and BannerAI.
 */
public final class RegimentFollowRules {
    private RegimentFollowRules() {}

    public static final int STOP_RADIUS = 16;
    public static final int START_RADIUS = 24;
    public static final int RETARGET_RADIUS = 12;
    public static final int MAX_SEPARATION = 256;

    public enum Action { KEEP, START, RETARGET, STOP }

    public static Action decide(boolean ownerPresentInDimension, boolean destinationValid,
                                boolean marching, double separationSq, double targetDriftSq) {
        if (!ownerPresentInDimension || !destinationValid || !Double.isFinite(separationSq)
                || separationSq > (double)MAX_SEPARATION * MAX_SEPARATION)
            return Action.STOP;
        if (separationSq <= (double)STOP_RADIUS * STOP_RADIUS)
            return Action.STOP;
        if (!marching)
            return separationSq > (double)START_RADIUS * START_RADIUS ? Action.START : Action.KEEP;
        if (!Double.isFinite(targetDriftSq) || targetDriftSq < 0.0 || targetDriftSq >= (double)RETARGET_RADIUS * RETARGET_RADIUS)
            return Action.RETARGET;
        return Action.KEEP;
    }
}
