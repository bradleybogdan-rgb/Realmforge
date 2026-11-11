package com.bannerclaim.ascendancy.ability;

/** Navigation vector for a temporary, server-authorized possessed mob.
 * All inputs are clamped to [-1, 1]; no client target coordinates are accepted.
 */
public final class PossessionSteering {
    public static double[] direction(float yaw,int forward,int strafe) {
        if(!Float.isFinite(yaw)||forward < -1||forward>1||strafe < -1||strafe>1)
            return new double[]{0,0};
        double radians=Math.toRadians(yaw);
        double dx=-Math.sin(radians)*forward+Math.cos(radians)*strafe;
        double dz= Math.cos(radians)*forward+Math.sin(radians)*strafe;
        double length=Math.hypot(dx,dz);
        return length<0.1?new double[]{0,0}:new double[]{dx/length,dz/length};
    }
    private PossessionSteering() { }
}
