package com.bannerclaim.ascendancy.ability;

/** Bounded, frame-rate-independent 20 Hz steering shared by server and local prediction.
 * No world coordinates, player trust or entity IDs are accepted here.
 */
public final class BatFlightPhysics {
    public static final double HORIZONTAL_SPEED=.36, ASCENT_SPEED=.29, DESCENT_SPEED=.36;
    private static final double RESPONSE=.28;
    private BatFlightPhysics() { }
    public static double[] step(double vx,double vy,double vz,int forward,int strafe,int climb,float yaw){
        if(!Float.isFinite(yaw)||!Double.isFinite(vx)||!Double.isFinite(vy)||!Double.isFinite(vz))
            return new double[]{0,0,0};
        double angle=Math.toRadians(yaw),sin=Math.sin(angle),cos=Math.cos(angle);
        // Minecraft yaw 0 points +Z; camera-right is -X, not +X.
        // Keep this handedness in the shared solver for client prediction AND server steering.
        double dx=-sin*forward-cos*strafe,dz=cos*forward-sin*strafe;
        double scale=Math.max(1,Math.hypot(dx,dz));
        double targetX=HORIZONTAL_SPEED*dx/scale,targetZ=HORIZONTAL_SPEED*dz/scale;
        double targetY=climb>0?ASCENT_SPEED:climb<0?-DESCENT_SPEED:0;
        return new double[]{
            clamp(vx*(1-RESPONSE)+targetX*RESPONSE,-HORIZONTAL_SPEED,HORIZONTAL_SPEED),
            clamp(vy*(1-RESPONSE)+targetY*RESPONSE,-DESCENT_SPEED,ASCENT_SPEED),
            clamp(vz*(1-RESPONSE)+targetZ*RESPONSE,-HORIZONTAL_SPEED,HORIZONTAL_SPEED)
        };
    }
    private static double clamp(double n,double low,double high){return Math.max(low,Math.min(high,n));}
}
