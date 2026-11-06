package com.bannerclaim;

/** Deterministic, server-authoritative campaign battlefield rules. No world/chunk access. */
public final class BattlefieldMath {
    private BattlefieldMath() {}
    public static final double ENTRY_RADIUS = 128.0; // 8 chunks
    public static final double DEPARTURE_RADIUS = 192.0; // +4 chunks beyond the edge
    public static final double SUPPORT_RADIUS = 64.0; // 4 chunks
    public static final double CENTER_EASING = 0.20; // once per 40 ticks
    public static final double MAX_CENTER_STEP = 24.0; // prevent moving boundaries teleporting
    public static final int SUPPORT_STRENGTH_FOR_FULL_SPEED = 100;
    public static final int PENALTY_PER_WITHDRAWAL = 2;
    public static final long TICKS_PER_MINUTE = 1200;
    public static boolean inside(double cx,double cz,double x,double z,double radius){
        return Math.hypot(cx-x,cz-z)<=radius;
    }
    public static double ease(double current,double target,double maximumStep){
        double change=(target-current)*CENTER_EASING;
        return current+Math.copySign(Math.min(Math.abs(change),maximumStep),change);
    }
    /** Base recovery for retreating through an enemy of a given remaining strength.
     * The ratio uses opposing EFFECTIVE strength / own-side EFFECTIVE strength. */
    public static long recoveryTicks(double enemyStrength,double ownStrength){
        double ratio=Math.max(0,enemyStrength)/Math.max(1,ownStrength);
        int minutes=ratio<.25?10:ratio<.50?20:ratio<1.0?30:ratio<2.0?45:60;
        return minutes*TICKS_PER_MINUTE;
    }
    /** Progress rate as a multiplier of base time. Home recovery is twice as fast.
     * Hostile territory requires a concentration of fully organized support. */
    public static double recoveryRate(boolean friendlyTerritory,double availableOrganizedSupport){
        return friendlyTerritory?2.0:Math.min(1.0,Math.max(0.0,availableOrganizedSupport)/SUPPORT_STRENGTH_FOR_FULL_SPEED);
    }
    /** Initial battlefield-level withdrawal assessment. The losses and strength
     * ratios are side-wide; single-regiment physical tactical morale is separate.
     * A materially losing side must have taken casualties before choosing retreat. */
    public static boolean shouldWithdraw(int startingStrength,int remainingStrength,
                                         int enemyStrength,double doctrineWithdrawalOdds){
        if(remainingStrength<=0||enemyStrength<=0||startingStrength<=0)return false;
        double loss=Math.max(0,startingStrength-remainingStrength)/(double)startingStrength;
        double enemyRatio=enemyStrength/(double)Math.max(1,remainingStrength);
        double threshold=Math.max(0.70,Math.min(2.25,doctrineWithdrawalOdds));
        return (loss>=0.60 && enemyRatio>=0.85*threshold)
            ||(loss>=0.35 && enemyRatio>=1.45*threshold)
            ||(loss>=0.20 && enemyRatio>=2.50*threshold);
    }
}
