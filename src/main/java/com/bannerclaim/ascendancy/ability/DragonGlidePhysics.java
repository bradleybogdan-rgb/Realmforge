package com.bannerclaim.ascendancy.ability;

/**
 * Deterministic wing-motion model, shared by client prediction and server authority.
 * The model consumes existing velocity and pitch, never teleports or changes blocks.
 * It adds no free sustained lift: a climb consumes horizontal momentum.
 */
public final class DragonGlidePhysics {
    public record Motion(double x, double y, double z, boolean active, boolean gripping) {}
    public static boolean eligible(boolean dragonborn, boolean hasWingMembranes,
                                   boolean crouching, boolean airborne, boolean passenger,
                                   boolean wet, boolean fallFlying, boolean creativeFlying) {
        return dragonborn && hasWingMembranes && crouching && airborne && !passenger
            && !wet && !fallFlying && !creativeFlying;
    }
    public static Motion step(double vx, double vy, double vz,
                              double lookX, double lookY, double lookZ,
                              boolean glidingMastery, boolean wallGrip) {
        if (!finite(vx,vy,vz,lookX,lookY,lookZ)) return new Motion(vx,vy,vz,false,false);
        if (wallGrip) {
            // Talons arrest downward speed; they never propel the player upward.
            return new Motion(vx * 0.72, Math.min(0,Math.max(-0.075,vy)),vz * 0.72,true,true);
        }
        double horizontal=Math.hypot(vx,vz);
        double lookHorizontal=Math.hypot(lookX,lookZ);
        double fx=lookHorizontal<0.01?0:lookX/lookHorizontal;
        double fz=lookHorizontal<0.01?0:lookZ/lookHorizontal;
        double pitch=Math.max(-0.9,Math.min(0.9,lookY));
        double dive=glidingMastery?Math.max(0,-pitch):0;
        double pullup=glidingMastery?Math.max(0,pitch):0;
        // Momentum is lost to aerodynamic drag. Diving accelerates along aim.
        double drag=glidingMastery?0.985:0.965;
        double acceleration=(glidingMastery?0.013:0.006)+dive*0.034;
        double nx=vx*drag+fx*acceleration;
        double nz=vz*drag+fz*acceleration;
        double speed=Math.hypot(nx,nz);
        double cap=glidingMastery?0.83:0.39;
        if(speed>cap){double scale=cap/speed;nx*=scale;nz*=scale;speed=cap;}
        double descent=glidingMastery?-0.085:-0.14;
        double ny=vy*0.56+descent-dive*0.14;
        if(glidingMastery && pullup>0 && speed>0.31){
            // The only source of upward lift is previously earned kinetic speed.
            double conversion=Math.min(0.16,pullup*speed*0.26);
            ny+=conversion;
            double energyCost=1.0-conversion*1.25;
            nx*=energyCost;nz*=energyCost;
        }
        ny=Math.max(glidingMastery?-0.30:-0.19,Math.min(glidingMastery?0.055:-0.07,ny));
        return new Motion(nx,ny,nz,true,false);
    }
    public static boolean safeLanding(double downwardSpeed) {
        return downwardSpeed >= -0.22;
    }
    private static boolean finite(double... numbers){
        for(double value:numbers)if(!Double.isFinite(value))return false;
        return true;
    }
    private DragonGlidePhysics() {}
}
