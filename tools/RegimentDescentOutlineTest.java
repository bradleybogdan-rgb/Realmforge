package com.bannerclaim;

/** Pure-math regressions for steep recovery limits and order-line perimeter. */
public final class RegimentDescentOutlineTest {
    static void check(boolean ok,String description){if(!ok)throw new AssertionError(description);}
    static void near(double actual,double expected,String message){
        check(Math.abs(actual-expected)<.000001,message+": "+actual+" != "+expected);
    }
    public static void main(String[] args){
        check(RegimentDescentLimits.allowed(100,90,90),"10-block drop to formation");
        check(RegimentDescentLimits.allowed(100,76,77),"max 24-block drop");
        check(!RegimentDescentLimits.allowed(100,75,76),"do not step more than 24 blocks");
        check(!RegimentDescentLimits.allowed(100,97,97),"not an exceptional short step");
        check(!RegimentDescentLimits.allowed(100,90,100),"no downhill target");
        check(!RegimentDescentLimits.allowed(100,90,65),"reject remote unsupported landing");
        check(!RegimentDescentLimits.allowed(Double.NaN,90,90),"reject NaN");
        for(int columns=1;columns<=80;columns+=3)for(int rows=1;rows<=50;rows+=4){
            double hw=Math.max(.9,columns*1.4/2.0),hd=Math.max(.9,rows*1.4/2.0);
            for(int i=0;i<400;i++){
                double heading=i*Math.PI/199.0;
                double dx=Math.sin(i*.7)*70,dz=Math.cos(i*.5)*70;
                double[] p=RegimentOutlineMath.routeEdge(heading,columns,rows,dx,dz);
                double cos=Math.cos(heading),sin=Math.sin(heading);
                double a=p[0]*cos-p[1]*sin,d=p[0]*sin+p[1]*cos;
                near(Math.max(Math.abs(a)/hw,Math.abs(d)/hd),1,"origin on selection perimeter");
                check(dx*p[0]+dz*p[1]>=-1e-7,"edge faces waypoint");
            }
        }
        System.out.println("PASS: downhill safety bounds and 140,400 rotated selection-edge cases");
    }
}
