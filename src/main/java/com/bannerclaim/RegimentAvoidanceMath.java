package com.bannerclaim;

/**
 * Small, allocation-free-in-the-common-case steering fan for a soldier whose
 * regiment slot is temporarily blocked. This is NOT a pathfinder: it examines
 * at most six headings on one side of the target and, if necessary, six on the
 * other side. The caller supplies the world/collision probe.
 */
final class RegimentAvoidanceMath {
    private RegimentAvoidanceMath(){}
    private static final double[] ANGLES={35,55,75,95,120,150};

    @FunctionalInterface interface Probe {
        boolean clear(double directionX,double directionZ);
    }
    record Choice(double directionX,double directionZ,int side) {}

    static Choice choose(double targetX,double targetZ,int preferredSide,Probe probe){
        double length=Math.hypot(targetX,targetZ);
        if(length<.001)return null;
        double fx=targetX/length,fz=targetZ/length;
        int side=preferredSide<0?-1:1;
        // Keep the selected side of an obstacle until it is passed. A soldier
        // never alternates left/right merely because its target slot moves.
        Choice found=sideChoice(fx,fz,side,probe);
        if(found!=null)return found;
        return sideChoice(fx,fz,-side,probe);
    }
    private static Choice sideChoice(double fx,double fz,int side,Probe probe){
        for(double degrees:ANGLES){
            double angle=Math.toRadians(degrees)*side;
            double cos=Math.cos(angle),sin=Math.sin(angle);
            double x=fx*cos-fz*sin,z=fx*sin+fz*cos;
            if(probe.clear(x,z))return new Choice(x,z,side);
        }
        return null;
    }
}
