package com.bannerclaim;
public final class RegimentVisualRoutePolicyTest {
    static void check(boolean value,String description){
        if(!value)throw new AssertionError(description);
    }
    public static void main(String[] args){
        check(RegimentVisualRoutePolicy.showMoveMarker(false,true),
            "ordinary move has its next waypoint icon");
        check(!RegimentVisualRoutePolicy.showMoveMarker(false,false),
            "completed move icon disappears");
        check(!RegimentVisualRoutePolicy.showRouteLines(false,false),
            "completed move line disappears");
        check(RegimentVisualRoutePolicy.showRouteLines(false,true),
            "remaining queue keeps its line");
        check(!RegimentVisualRoutePolicy.showMoveMarker(true,true),
            "closed patrol hides destination icon");
        check(RegimentVisualRoutePolicy.showRouteLines(true,true),
            "closed patrol keeps the loop lines");
        check(RegimentVisualRoutePolicy.reached(9.5,10.5,10,10,3.5),
            "arrived within 3.5 blocks");
        check(!RegimentVisualRoutePolicy.reached(16,10,10,10,3.5),
            "still traveling toward waypoint");
        System.out.println("Regiment visual-route policy tests passed");
    }
}
