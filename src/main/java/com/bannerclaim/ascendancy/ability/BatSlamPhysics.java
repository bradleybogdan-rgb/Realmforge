package com.bannerclaim.ascendancy.ability;

/** Deterministic 20 Hz motion model for the momentum Slam.
 * Inputs are bounded directions, not trusted coordinates or client damage.
 * Sneak accelerates into the camera look vector; turning becomes deliberately sluggish.
 */
public final class BatSlamPhysics {
    public static final int BASE_BOOST_TICKS = 60;
    public static final double IMPULSE = .83;
    public static final double TOP_SPEED = 2.08;
    public static final double RADIUS = 6.0;
    private BatSlamPhysics() {}
    public static int boostTicks(int ranks) {
        return BASE_BOOST_TICKS + 20*Math.max(0,Math.min(4,ranks));
    }
    public static int swarmCount(int ranks) {
        return 1+Math.max(0,Math.min(4,ranks));
    }
    public static int veilTicks(int ranks) {
        return 600+200*Math.max(0,Math.min(4,ranks));
    }
    public static double carryMultiplier(int caught) {
        if(caught<=0)return 1;
        return Math.max(.12,.30-.10*(caught-1));
    }
    /** Look direction derives from vanilla camera yaw (0 faces south) and pitch. */
    public static double[] forward(float yaw,float pitch) {
        if(!Float.isFinite(yaw)||!Float.isFinite(pitch))return new double[]{0,0,1};
        double a=Math.toRadians(yaw), p=Math.toRadians(pitch);
        double horizontal=Math.cos(p);
        return new double[]{-Math.sin(a)*horizontal,-Math.sin(p),Math.cos(a)*horizontal};
    }
    public static double speed(double x,double y,double z) {
        return Math.sqrt(x*x+y*y+z*z);
    }
    /** Returns x/y/z velocity. After boost expires momentum gently disperses. */
    public static double[] step(double vx,double vy,double vz,
                                float yaw,float pitch,int elapsed,int carried,boolean accelerating) {
        return step(vx,vy,vz,yaw,pitch,elapsed,carried,accelerating,0);
    }
    public static double[] step(double vx,double vy,double vz,
                                float yaw,float pitch,int elapsed,int carried,boolean accelerating,
                                int controlRanks) {
        if(!Double.isFinite(vx)||!Double.isFinite(vy)||!Double.isFinite(vz))
            return new double[]{0,0,0};
        double[] look=forward(yaw,pitch);
        double current=speed(vx,vy,vz);
        if(elapsed<=0 || current<.04){
            double kick=IMPULSE*carryMultiplier(carried);
            return new double[]{look[0]*kick,look[1]*kick,look[2]*kick};
        }
        // Wing Steering improves slow, inertial turning without permitting sharp pivots.
        double steering=.035*(1+.08*Math.max(0,Math.min(4,controlRanks)));
        double nx=vx/current*(1-steering)+look[0]*steering;
        double ny=vy/current*(1-steering)+look[1]*steering;
        double nz=vz/current*(1-steering)+look[2]*steering;
        double norm=Math.max(0.00001,speed(nx,ny,nz));
        double target=accelerating ? Math.min(TOP_SPEED,Math.max(IMPULSE,current+.041)) : current*.985;
        target=Math.min(target,TOP_SPEED*carryMultiplier(carried));
        return new double[]{nx/norm*target,ny/norm*target,nz/norm*target};
    }
    /** Strong but bounded impulse, scaled by actual speed at collision. */
    public static double shock(double velocity,double distance,int forceRanks){
        if(!Double.isFinite(velocity)||!Double.isFinite(distance)||distance<0||distance>RADIUS)return 0;
        double energy=Math.max(.5,Math.min(TOP_SPEED,velocity));
        double falloff=Math.max(.24,1-distance/RADIUS);
        return Math.min(5.5,(.6+2.1*energy)*(1+.05*Math.max(0,Math.min(4,forceRanks)))*falloff);
    }
    public static int trailDensity(double velocity){
        if(!Double.isFinite(velocity)||velocity<=0)return 0;
        return Math.max(5,Math.min(28,5+(int)Math.round(velocity*9)));
    }
}
