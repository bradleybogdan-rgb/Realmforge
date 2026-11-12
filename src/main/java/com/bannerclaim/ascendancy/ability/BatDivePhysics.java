package com.bannerclaim.ascendancy.ability;

/** Pure, bounded dive and modifier timing; shared by client prediction and server. */
public final class BatDivePhysics {
    public static final double MAX_FALL_SPEED=2.15;
    public static final double SHOCK_RADIUS=5.5;
    /** Dive starts immediately fast, accelerates to terminal speed, and kills sideways drift. */
    public static double[] step(double vx,double vy,double vz) {
        if(!Double.isFinite(vx)||!Double.isFinite(vy)||!Double.isFinite(vz))
            return new double[]{0,-1.45,0};
        return new double[]{vx*.50,Math.max(-MAX_FALL_SPEED,Math.min(-1.45,vy-.40)),vz*.50};
    }
    public static int decoyTicks(int controlRanks) {
        return 20+2*Math.max(0,Math.min(4,controlRanks));
    }
    public static double knockback(double horizontalDistance,int forceRanks) {
        if(!Double.isFinite(horizontalDistance)||horizontalDistance<0
                ||horizontalDistance>SHOCK_RADIUS)return 0;
        double falloff=Math.max(.55,1-.45*horizontalDistance/SHOCK_RADIUS);
        return 1.90*(1+.05*Math.max(0,Math.min(4,forceRanks)))*falloff;
    }
    private BatDivePhysics(){}
}
