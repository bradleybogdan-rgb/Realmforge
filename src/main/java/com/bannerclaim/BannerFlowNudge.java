package com.bannerclaim;

/** Low-cost, deterministic local nudge directions. Terrain probes and actual
 * movement remain in BannerFlowClean; this has no independent pathfinder.
 */
final class BannerFlowNudge {
    private BannerFlowNudge(){}
    record Point(double x,double z){}
    static boolean stalled(double netTravel,double earlierDistance,double nowDistance){
        return nowDistance>1.4 && (netTravel<.45
            || (netTravel<1.0 && earlierDistance-nowDistance<.25));
    }
    static Point around(double x,double z,double goalX,double goalZ,
                        int side,double angle,double stride){
        double dx=goalX-x,dz=goalZ-z,dist=Math.hypot(dx,dz);
        if(dist<.001){dx=1;dz=0;dist=1;}
        dx/=dist;dz/=dist;
        double cs=Math.cos(angle),sn=Math.sin(angle)*(side>=0?1:-1);
        return new Point(x+(dx*cs-dz*sn)*stride,
                         z+(dx*sn+dz*cs)*stride);
    }
}
