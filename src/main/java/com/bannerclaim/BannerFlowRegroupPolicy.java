package com.bannerclaim;

/**
 * BannerFlow mode selection is based on local terrain clearance, never on
 * how far a soldier has fallen behind a fast-moving virtual leader.
 * Collision still decides whether an individual physical step succeeds.
 */
final class BannerFlowRegroupPolicy {
    private BannerFlowRegroupPolicy() {}

    static boolean followFormation(boolean clearTowardSlot,int stalledSamples) {
        return clearTowardSlot && stalledSamples<3;
    }

    /** Probe a short, affordable segment toward even distant formation slots.
     * A 12-block visibility cutoff must not masquerade as a terrain obstacle.
     */
    static double directProbeReach(double slotDistance) {
        return Math.min(9.5,Math.max(0,slotDistance));
    }

    /** Keep distinct company lanes when the shared corridor is broad enough;
     * narrow only as the regiment's genuine bottleneck compression increases.
     */
    static double corridorSide(double formationSide,double compression) {
        double narrow=1.0-0.80*Math.max(0,Math.min(1,compression));
        return Math.max(-4.2,Math.min(4.2,formationSide*narrow));
    }
}
