package com.bannerclaim;

import java.util.ArrayDeque;
import java.util.Deque;

/** Bounded real-travel history shared by the entire regiment. Cache the arc
 * length index once per center step, making repeated soldier target samples
 * logarithmic rather than full 520-block history scans. */
final class RegimentTravelCorridor {
    record Point(double x,double z) {}
    record Pose(double x,double z,double forwardX,double forwardZ) {}
    private final Deque<Point> history=new ArrayDeque<>();
    private static final int MAX_POINTS=2600;
    private static final double MAX_LENGTH=520.0;
    private double length;
    private Point[] indexed;
    private double[] arc;

    void reset(double x,double z,double forwardX,double forwardZ){
        history.clear();length=0;indexed=null;arc=null;
        double norm=Math.max(1e-6,Math.hypot(forwardX,forwardZ));
        forwardX/=norm;forwardZ/=norm;
        // Seed only the starting formation's footprint: don't fabricate an
        // entire 520-block straight route that soldiers can never traverse.
        for(int i=0;i<=32;i++)history.addLast(
            new Point(x-forwardX*i*2.0,z-forwardZ*i*2.0));
        length=64.0;
    }
    void record(double x,double z){
        if(history.isEmpty()){reset(x,z,0,1);return;}
        Point newest=history.peekFirst();
        double ds=Math.hypot(x-newest.x,z-newest.z);
        if(ds<.04)return;
        if(ds>6){Pose heading=behind(.25);reset(x,z,heading.forwardX,heading.forwardZ);return;}
        history.addFirst(new Point(x,z));length+=ds;
        while(history.size()>MAX_POINTS||length>MAX_LENGTH+.10){
            Point removed=history.removeLast(),prior=history.peekLast();
            if(prior!=null)length-=Math.hypot(removed.x-prior.x,removed.z-prior.z);
        }
        indexed=null;arc=null;
    }
    private void ensureIndex(){
        if(indexed!=null)return;
        indexed=history.toArray(new Point[0]);
        arc=new double[indexed.length];
        for(int i=1;i<indexed.length;i++)
            arc[i]=arc[i-1]+Math.hypot(indexed[i].x-indexed[i-1].x,
                indexed[i].z-indexed[i-1].z);
    }
    private Point positionBehind(double distance){
        ensureIndex();
        if(indexed.length==0)return new Point(0,0);
        if(indexed.length==1)return indexed[0];
        distance=Math.max(0,distance);
        if(distance>=arc[arc.length-1])return indexed[indexed.length-1];
        int low=0,high=arc.length-1;
        while(high-low>1){
            int mid=(low+high)>>>1;
            if(arc[mid]<distance)low=mid;else high=mid;
        }
        double gap=arc[high]-arc[low];
        if(gap<1e-8)return indexed[high];
        double t=(distance-arc[low])/gap;
        return new Point(indexed[low].x+(indexed[high].x-indexed[low].x)*t,
            indexed[low].z+(indexed[high].z-indexed[low].z)*t);
    }
    Pose behind(double distance){
        Point here=positionBehind(distance);
        Point ahead=positionBehind(Math.max(0,distance-.8));
        Point behind=positionBehind(distance+.8);
        double dx=ahead.x-behind.x,dz=ahead.z-behind.z;
        double d=Math.hypot(dx,dz);
        return d<1e-6?new Pose(here.x,here.z,0,1):
            new Pose(here.x,here.z,dx/d,dz/d);
    }
    /** Rare reattachment projection, not a per-tick soldier path search. */
    double nearestDistanceBehind(double x,double z,double searchLimit){
        ensureIndex();
        if(indexed.length<2)return 0;
        double best=Double.POSITIVE_INFINITY,bestBehind=0;
        for(int i=1;i<indexed.length && arc[i-1]<searchLimit;i++){
            Point a=indexed[i-1],b=indexed[i];
            double dx=b.x-a.x,dz=b.z-a.z,dist2=dx*dx+dz*dz;
            if(dist2<1e-12)continue;
            double u=Math.max(0,Math.min(1,((x-a.x)*dx+(z-a.z)*dz)/dist2));
            double px=a.x+u*dx,pz=a.z+u*dz;
            double error=(x-px)*(x-px)+(z-pz)*(z-pz);
            if(error<best){best=error;bestBehind=arc[i-1]+u*(arc[i]-arc[i-1]);}
        }
        return bestBehind;
    }
    int recordedPoints(){return history.size();}
}
