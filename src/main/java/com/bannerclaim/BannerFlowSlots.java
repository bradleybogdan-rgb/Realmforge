package com.bannerclaim;

/** Pure path-relative geometry. Turns are read from the traveled centerline;
 * nobody rotates a rigid rectangle or recomputes slot IDs during a wheel. */
final class BannerFlowSlots {
    private BannerFlowSlots(){}
    static final double ROW=1.4,COLUMN=1.4;
    record Slot(double behind,double side){}
    static Slot slot(int originalIndex,int columns){
        int width=Math.max(1,columns);
        int row=Math.max(0,originalIndex)/width;
        int column=Math.max(0,originalIndex)%width;
        return new Slot(row*ROW+.5,(column-(width-1)*.5)*COLUMN);
    }
    record Target(double x,double z){}
    static Target target(RegimentTravelCorridor.Pose pose,double side,double scale){
        double across=side*scale;
        return new Target(pose.x()+pose.forwardZ()*across,
                          pose.z()-pose.forwardX()*across);
    }
}