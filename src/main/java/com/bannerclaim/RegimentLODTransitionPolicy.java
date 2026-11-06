package com.bannerclaim;

/**
 * Small, Minecraft-independent decision policy for the client-side impostor
 * renderer. Keeping the transition rules separate makes them straightforward
 * to test and revert without touching the rendering pipeline.
 */
final class RegimentLODTransitionPolicy {
    private RegimentLODTransitionPolicy(){}

    /**
     * Distance hysteresis: once a proxy is visible it remains visible until
     * the camera is noticeably closer than the threshold; the native model
     * stays visible until the camera is noticeably farther away.
     */
    static boolean useProxy(boolean previouslyProxy,double distanceSquared,int near,int margin){
        double limit=previouslyProxy?Math.max(0,near-margin):near+margin;
        return distanceSquared>=limit*limit;
    }

    /** Nearest cached camera direction, with hysteresis to avoid jitter at sprite boundaries. */
    static int stableAngle(int previous,double bearingDegrees,int marginDegrees,int directions){
        if(directions!=4 && directions!=8 && directions!=16 && directions!=32)
            throw new IllegalArgumentException("directions must be 4, 8, 16 or 32");
        double angle=((bearingDegrees%360)+360)%360;
        double step=360.0/directions;
        int nearest=((int)Math.floor((angle+step*.5)/step))%directions;
        if(previous<0 || previous>=directions)return nearest;
        double delta=Math.abs(((angle-previous*step+540)%360)-180);
        double hysteresis=Math.min(Math.max(0,marginDegrees),step*.3);
        return delta>step*.5+hysteresis?nearest:previous;
    }
    static int stableAngle(int previous,double bearingDegrees,int marginDegrees){
        return stableAngle(previous,bearingDegrees,marginDegrees,4);
    }
    /** Canonical 32-slot directions retain every older 4-direction capture. */
    static int slotFor(double bearingDegrees,int directions){
        return stableAngle(-1,bearingDegrees,0,directions)*(32/directions);
    }
    /** Prefer the closest captured view; reuse the displayed view near a missing slot. */
    static int capturedAngle(int wanted,int previous,int mask){
        if(wanted<0 || wanted>=32)return -1;
        if((mask&(1<<wanted))!=0)return wanted;
        if(previous>=0 && previous<32 && (mask&(1<<previous))!=0 &&
                circularDistance(wanted,previous)<=4)return previous;
        for(int d=1;d<=16;d++){
            int clockwise=(wanted+d)&31,counterclockwise=(wanted-d+32)&31;
            if((mask&(1<<clockwise))!=0)return clockwise;
            if((mask&(1<<counterclockwise))!=0)return counterclockwise;
        }
        return -1;
    }
    private static int circularDistance(int a,int b){
        int distance=Math.abs(a-b);return Math.min(distance,32-distance);
    }
}
