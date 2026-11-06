package com.bannerclaim;

/** Small renderer-independent helper: selection perimeter and order line
 * share the exact oriented rectangle geometry. No world lookups or entity AI. */
final class RegimentOutlineMath {
    private RegimentOutlineMath(){}
    static double[] routeEdge(double heading,int columns,int rows,double dx,double dz){
        double cos=Math.cos(heading),sin=Math.sin(heading);
        double across=dx*cos-dz*sin,depth=dx*sin+dz*cos;
        double halfW=Math.max(.9,columns*1.4/2.0);
        double halfD=Math.max(.9,rows*1.4/2.0);
        if(Math.hypot(dx,dz)<.001){across=0;depth=1;}
        double scale=1.0/Math.max(1.0e-9,
            Math.max(Math.abs(across)/halfW,Math.abs(depth)/halfD));
        return new double[]{(across*scale)*cos+(depth*scale)*sin,
            -(across*scale)*sin+(depth*scale)*cos};
    }
}
