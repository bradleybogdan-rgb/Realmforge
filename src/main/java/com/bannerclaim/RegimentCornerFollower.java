package com.bannerclaim;

/**
 * Lightweight recovery for a straggler whose *formation slot* lies across an
 * obstacle while the formation center has already rounded its corner.
 *
 * The regiment still owns the only A* route. This uses its traveled centerline
 * and checks short straight segments; it never performs a per-soldier search.
 */
final class RegimentCornerFollower {
    private RegimentCornerFollower() {}

    @FunctionalInterface
    interface ClearSegment {
        boolean clear(double fromX,double fromZ,double toX,double toZ);
    }

    record Target(double x,double z,double distanceBehind) {}

    /**
     * Read the current SHARED planned A* route when the center hasn't yet
     * rounded a corner. Historical center positions alone cannot tell the
     * front ranks where to go if the entire company is held back by its tail.
     * Try nearby waypoints from furthest-ahead to nearest, always requiring
     * physical clearance. At most ten sampled waypoints, no route searches.
     */
    static Target planned(java.util.List<dev.bannerpath.core.Grid.Pos> route,
                          int centerWaypoint,double soldierX,double soldierZ,
                          double slotX,double slotZ,ClearSegment clearance) {
        if(route.isEmpty() || Math.hypot(slotX-soldierX,slotZ-soldierZ)<1.35)
            return null;
        int end=Math.min(route.size()-1,Math.max(0,centerWaypoint)+7);
        int first=Math.max(0,Math.max(0,centerWaypoint)-13);
        int attempts=0;
        for(int i=end;i>=first && attempts++<11;i-=2){
            dev.bannerpath.core.Grid.Pos p=route.get(i);
            double px=p.x()+.5,pz=p.z()+.5;
            double distance=Math.hypot(px-soldierX,pz-soldierZ);
            if(distance<.48||distance>9.0)continue;
            if(clearance.clear(soldierX,soldierZ,px,pz))
                return new Target(px,pz,i);
        }
        return null;
    }

    /**
     * Rare rescue path shared by the separated cluster when the original
     * centerline lies on the opposite side or elevation of a wall. The path
     * itself is one budgeted A* for the REGIMENT, never one search per soldier.
     * Use collision-tested intermediate waypoints; never teleport or push a
     * soldier toward a path position through the wall.
     */
    static Target rejoin(java.util.List<dev.bannerpath.core.Grid.Pos> route,
                         double soldierX,double soldierZ,double slotX,double slotZ,
                         ClearSegment clearance) {
        if(route.isEmpty() || Math.hypot(slotX-soldierX,slotZ-soldierZ)<1.35)
            return null;
        int closest=-1;
        double best=Double.POSITIVE_INFINITY;
        // Bounded by the shared search's max generated path. Sampling every
        // second point avoids scanning hundreds of tiles at 20 Hz; this runs
        // only for actively stranded troops on a six-tick cadence.
        for(int i=0;i<route.size();i+=2){
            var p=route.get(i);
            double px=p.x()+.5,pz=p.z()+.5;
            double distance=Math.hypot(px-soldierX,pz-soldierZ);
            if(distance<.35 || distance>11.8 || distance>=best)continue;
            if(clearance.clear(soldierX,soldierZ,px,pz)){
                best=distance;closest=i;
            }
        }
        if(closest<0)return null;
        for(int i=Math.min(route.size()-1,closest+7);i>=closest;i--){
            var p=route.get(i);
            double px=p.x()+.5,pz=p.z()+.5;
            double distance=Math.hypot(px-soldierX,pz-soldierZ);
            if(distance<.55 || distance>11.8)continue;
            if(clearance.clear(soldierX,soldierZ,px,pz))
                return new Target(px,pz,i);
        }
        return null;
    }

    static Target next(RegimentTravelCorridor corridor,double soldierX,double soldierZ,
                       double actualSlotX,double actualSlotZ,double searchLimit,
                       ClearSegment clearance) {
        // Do not hijack formation members that are already in place.
        if(Math.hypot(actualSlotX-soldierX,actualSlotZ-soldierZ)<1.35)return null;
        double behind=corridor.nearestDistanceBehind(soldierX,soldierZ,searchLimit);
        if(behind<0.80)return null;
        // Try a short look-ahead along the *traveled* path before falling back
        // to the nearest projection. The long look-ahead may cut through a
        // convex wall corner, so every candidate is collision checked.
        // A long detour can leave the old formation slot on the other side
        // of an intact wall. Try a few positions immediately ahead and back
        // along the actual traversed centerline, never a straight shortcut.
        for(double advance:new double[]{5.0,3.0,1.6,.75,0.0,-1.5,-3.5,-6.0,-9.0}) {
            double distance=Math.max(0,behind-advance);
            RegimentTravelCorridor.Pose pose=corridor.behind(distance);
            double remaining=Math.hypot(pose.x()-soldierX,pose.z()-soldierZ);
            // clearCenterSegment() itself caps checks at 12 blocks.
            if(remaining<.48||remaining>11.8)continue;
            if(clearance.clear(soldierX,soldierZ,pose.x(),pose.z()))
                return new Target(pose.x(),pose.z(),distance);
        }
        return null; // Let bounded local collision avoidance handle a dead end.
    }
}
