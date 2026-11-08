package com.bannerclaim;

/** Spatially faithful battalion movement, independent of entity AI. */
final class BattalionFormationMath {
    private BattalionFormationMath(){}
    static double[] rotate(double x,double z,double degrees){
        double radians=Math.toRadians(degrees);
        double sin=Math.sin(radians),cos=Math.cos(radians);
        return new double[]{x*cos-z*sin,x*sin+z*cos};
    }
    static double[] anchorAtPlayer(double playerX,double playerZ,
                                   double savedPlayerOffsetX,double savedPlayerOffsetZ,
                                   double turnDegrees){
        double[] offset=rotate(savedPlayerOffsetX,savedPlayerOffsetZ,turnDegrees);
        return new double[]{playerX-offset[0],playerZ-offset[1]};
    }
    static double[] position(double centerX,double centerZ,double dx,double dz,double turnDegrees){
        double[] offset=rotate(dx,dz,turnDegrees);
        return new double[]{centerX+offset[0],centerZ+offset[1]};
    }
}
