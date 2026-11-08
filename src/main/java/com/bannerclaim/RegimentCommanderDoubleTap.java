package com.bannerclaim;

/** Tick-poll based quick double-tap detection with a held-key exclusion. */
final class RegimentCommanderDoubleTap {
    static final long MAX_GAP_MS=360L;
    static final long MAX_TAP_MS=260L;
    private long firstReleaseMs=-1L,pressedMs;
    private boolean previousDown,consumedSecondTap;

    boolean update(boolean down,long nowMs){
        boolean activated=false;
        if(down&&!previousDown){
            pressedMs=nowMs;
            consumedSecondTap=false;
            if(firstReleaseMs>=0 && nowMs>=firstReleaseMs
                && nowMs-firstReleaseMs<=MAX_GAP_MS){
                activated=true;
                consumedSecondTap=true;
                firstReleaseMs=-1L;
            }else if(firstReleaseMs>=0 && nowMs-firstReleaseMs>MAX_GAP_MS)
                firstReleaseMs=-1L;
        }
        if(!down&&previousDown){
            if(!consumedSecondTap && nowMs>=pressedMs
                && nowMs-pressedMs<=MAX_TAP_MS){
                // The second tap already performed its action on key-down.
                if(firstReleaseMs<0)firstReleaseMs=nowMs;
            }else firstReleaseMs=-1L;
        }
        previousDown=down;
        return activated;
    }

    boolean shortPress(long nowMs){
        return previousDown && nowMs>=pressedMs && nowMs-pressedMs<MAX_TAP_MS;
    }
    void reset(){
        firstReleaseMs=-1L;pressedMs=0;previousDown=false;consumedSecondTap=false;
    }
}
