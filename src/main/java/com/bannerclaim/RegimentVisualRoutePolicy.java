package com.bannerclaim;

/** Presentation-only state: never ends an authoritative patrol or movement
 * command. A closed patrol has connecting lines, but NO move crosshair;
 * a completed non-loop move has neither. */
final class RegimentVisualRoutePolicy {
    private RegimentVisualRoutePolicy(){}
    static boolean reached(double x,double z,double waypointX,double waypointZ,double radius){
        double dx=x-waypointX,dz=z-waypointZ;
        return dx*dx+dz*dz<=radius*radius;
    }
    static boolean showMoveMarker(boolean patrolClosed,boolean hasUnreachedWaypoint){
        return !patrolClosed&&hasUnreachedWaypoint;
    }
    static boolean showRouteLines(boolean patrolClosed,boolean hasUnreachedWaypoint){
        return patrolClosed||hasUnreachedWaypoint;
    }
}
