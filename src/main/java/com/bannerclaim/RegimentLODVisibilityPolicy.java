package com.bannerclaim;

/** Math-only LOD culling/grouping policy; no client or Minecraft dependency. */
final class RegimentLODVisibilityPolicy {
    private RegimentLODVisibilityPolicy(){}
    /** The caller supplies a circumscribed view cone and padding in radians. */
    static boolean insideViewCone(double dx,double dy,double dz,double fx,double fy,double fz,
                                  double halfAngle,double margin,double radius){
        double d2=dx*dx+dy*dy+dz*dz;
        if(!Double.isFinite(d2) || !Double.isFinite(fx) || !Double.isFinite(fy) || !Double.isFinite(fz))return false;
        if(d2<=radius*radius)return true;
        double forwardLength=Math.sqrt(fx*fx+fy*fy+fz*fz);
        if(forwardLength<1e-8)return true; // camera data unavailable: fail open
        double angle=Math.min(Math.PI,Math.max(0,halfAngle+Math.max(0,margin)+Math.asin(Math.min(1,radius/Math.sqrt(d2)))));
        return dx*fx+dy*fy+dz*fz>=Math.sqrt(d2)*forwardLength*Math.cos(angle);
    }
    static boolean grouped(boolean enabled,String regiment,double distanceSquared,int threshold){
        return enabled && regiment!=null && !regiment.isBlank() && threshold>0 &&
            distanceSquared>=(double)threshold*threshold;
    }
}
