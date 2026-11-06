package com.bannerclaim;

/** Server-thread-only timing policy; no Minecraft calls or per-soldier allocations. */
final class RegimentIdleBudget {
    private RegimentIdleBudget() {}
    static boolean shouldPoll(long gameTick,int interval,int phase){
        return Math.floorMod(gameTick,interval)==phase;
    }
    static boolean settled(boolean aligned,double maxSquaredError,double tolerance,
            int stableFrames,int requiredFrames){
        return aligned && maxSquaredError<=tolerance*tolerance && stableFrames>=requiredFrames;
    }
}
