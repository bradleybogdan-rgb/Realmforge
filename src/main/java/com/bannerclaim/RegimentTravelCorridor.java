package com.bannerclaim;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Shared, bounded arc-length history for a regiment's traveling centerline.
 * Soldiers follow parallel lanes along this history rather than chasing
 * positions obtained by rotating a rigid rectangle around the current anchor.
 *
 * Pure geometry: terrain collision and pathfinding are handled by BannerAI.
 */
final class RegimentTravelCorridor {
    record Point(double x, double z) {}
    record Pose(double x, double z, double forwardX, double forwardZ) {}

    private final Deque<Point> history = new ArrayDeque<>(); // newest first
    private static final int MAX_POINTS = 2600;
    private static final double MAX_LENGTH = 520.0;
    private double length;

    void reset(double x, double z, double forwardX, double forwardZ) {
        history.clear();
        length = 0;
        double norm = Math.max(1.0e-6, Math.hypot(forwardX, forwardZ));
        forwardX /= norm;
        forwardZ /= norm;
        // Only seed the formation's likely starting footprint. Previously
        // the full 520-block history was INVENTED as a straight line behind
        // the initial center. Around walls and successive waypoint orders,
        // a trailing soldier could project onto that phantom line instead of
        // following the actual path, then freeze at an impossible corner.
        // The remaining 440+ blocks of capacity are reserved for real travel.
        for(int i=0;i<=32;i++)
            history.addLast(new Point(x-forwardX*i*2.0,z-forwardZ*i*2.0));
        length=64.0;
    }

    void record(double x, double z) {
        if (history.isEmpty()) { reset(x, z, 0, 1); return; }
        Point newest = history.peekFirst();
        double ds = Math.hypot(x - newest.x, z - newest.z);
        if (ds < 0.04) return;
        // A discontinuous external relocation resets the route, rather than
        // manufacturing an enormous segment through intervening geometry.
        if (ds > 6) {
            Pose direction = behind(0.25);
            reset(x, z, direction.forwardX, direction.forwardZ);
            return;
        }
        history.addFirst(new Point(x, z));
        length += ds;
        while (history.size() > MAX_POINTS || length > MAX_LENGTH + 0.1) {
            Point removed = history.removeLast();
            Point prior = history.peekLast();
            if (prior != null) length -= Math.hypot(removed.x - prior.x, removed.z - prior.z);
        }
    }

    /** Interpolate an arc-length position; no individual Minecraft route search. */
    private Point positionBehind(double distance) {
        if(history.isEmpty())return new Point(0,0);
        Iterator<Point> it=history.iterator();
        Point near=it.next();
        double remaining=Math.max(0,distance);
        while(it.hasNext()){
            Point far=it.next();
            double span=Math.hypot(near.x-far.x,near.z-far.z);
            if(span>1.0e-7){
                if(remaining<=span){
                    double t=remaining/span;
                    return new Point(near.x+(far.x-near.x)*t,
                                     near.z+(far.z-near.z)*t);
                }
                remaining-=span;
            }
            near=far;
        }
        return near;
    }

    Pose behind(double distance) {
        Point position=positionBehind(distance);
        // Derive the lane direction over two blocks of travel. Taking the
        // derivative over an interval eliminates sharp sideways slot jumps at
        // an A* waypoint corner without smoothing across a solid wall.
        Point ahead=positionBehind(Math.max(0,distance-.8));
        Point back=positionBehind(distance+.8);
        double dx=ahead.x-back.x,dz=ahead.z-back.z;
        double length=Math.hypot(dx,dz);
        if(length<1.0e-6) return new Pose(position.x,position.z,0,1);
        return new Pose(position.x,position.z,dx/length,dz/length);
    }

    /** Nearest progress behind the leading anchor, in path arc-length.
     * Sample sparsely for bounded cost; an exact estimate is unnecessary for
     * smooth catch-up and costs less than independent mob navigation.
     */
    double nearestDistanceBehind(double x,double z,double searchLimit){
        Iterator<Point> it=history.iterator();
        if(!it.hasNext())return 0;
        Point prev=it.next();double traveled=0,bestAlong=0,best=Double.POSITIVE_INFINITY;
        int count=0;
        while(it.hasNext() && traveled<searchLimit){
            Point next=it.next();
            double dx=next.x-prev.x,dz=next.z-prev.z;
            double ds=Math.hypot(dx,dz);
            if(ds>1.0e-6){
                double u=Math.max(0,Math.min(1,((x-prev.x)*dx+(z-prev.z)*dz)/(ds*ds)));
                double px=prev.x+dx*u,pz=prev.z+dz*u;
                double d2=(x-px)*(x-px)+(z-pz)*(z-pz);
                if(d2<best){best=d2;bestAlong=traveled+u*ds;}
            }
            traveled+=ds;prev=next;
            // A long wall detour may put a real soldier over 100 blocks
            // behind the virtual center. The old 240-segment early exit
            // returned an unrelated nearby point, leaving stragglers stuck.
            // History itself is capped at MAX_POINTS / MAX_LENGTH. This
            // operation only runs for soldiers actively recovering, not all
            // marching troops on every tick.
            if(++count>=MAX_POINTS)break;
        }
        return bestAlong;
    }

    int recordedPoints() { return history.size(); }
}
