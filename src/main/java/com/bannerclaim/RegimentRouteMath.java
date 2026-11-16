package com.bannerclaim;

/** Deterministic, allocation-free campaign waypoint progression. */
public final class RegimentRouteMath {
    private RegimentRouteMath(){}
    public static final int MAX_WAYPOINTS=32;
    static final double WAYPOINT_RADIUS=3.5;
    static final double LOOP_CLOSE_RADIUS=8.0;
    static boolean reached(double x,double z,int targetX,int targetZ,double radius) {
        double dx=x-targetX,dz=z-targetZ;
        return dx*dx+dz*dz<=radius*radius;
    }
    public static boolean isLoopClosure(int startX,int startZ,int x,int z,int routeSize) {
        return routeSize>=2 && reached(x,z,startX,startZ,LOOP_CLOSE_RADIUS);
    }
    public static int next(int activeIndex,int count,boolean looping){
        if(count<2||activeIndex<0||activeIndex>=count)return -1;
        int next=activeIndex+1;
        return next<count?next:(looping?0:-1);
    }
}
