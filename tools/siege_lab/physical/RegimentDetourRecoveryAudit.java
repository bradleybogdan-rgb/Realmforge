package com.bannerclaim;

/** Pure policy regression: distinct from the physical NeoForge entity tests. */
public final class RegimentDetourRecoveryAudit {
    private RegimentDetourRecoveryAudit() {}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentDetourRecoveryPolicy.progressing(8,7.1,0,false),
            "direct slot approach must count as progress");
        check(!RegimentDetourRecoveryPolicy.progressing(8,7.8,.4,false),
            "small shuffling motions must not indefinitely reset a stall");
        check(!RegimentDetourRecoveryPolicy.progressing(8,8.2,3.0,false),
            "moving sideways to a wall without shared route is not progress");
        check(RegimentDetourRecoveryPolicy.progressing(8,10,2.0,true),
            "long safe detours may initially move away from the final slot");
        check(!RegimentDetourRecoveryPolicy.progressing(8,10,.3,true),
            "a stalled corridor follower is not rescued merely by jitter");
        check(!RegimentDetourRecoveryPolicy.queuedWaypointReady(10,6,0),
            "virtual checkpoint must not skip ahead while four soldiers are behind");
        check(RegimentDetourRecoveryPolicy.queuedWaypointReady(10,7,0),
            "physical quorum must release a queued checkpoint");
        check(RegimentDetourRecoveryPolicy.queuedWaypointReady(10,1,160),
            "finite fallback must keep queued tasks from freezing indefinitely");
        check(RegimentDetourRecoveryPolicy.queuedWaypointReady(0,0,0),
            "empty regiment must not hold waypoint queue hostage");
        check(RegimentDetourRecoveryPolicy.obstructedCompression(0)==1.0,
            "ordinary movement must preserve narrow bottleneck lanes");
        check(RegimentDetourRecoveryPolicy.obstructedCompression(4)<0.5,
            "repeated center stalls must relax permanent compression");
        check(RegimentDetourRecoveryPolicy.arrivalCompression(0,true)==1.0,
            "preserve lanes on immediate arrival while tail is crossing");
        check(RegimentDetourRecoveryPolicy.arrivalCompression(40,true)<1.0,
            "compression must loosen when the center has no distance to consume");
        check(RegimentDetourRecoveryPolicy.arrivalCompression(64,true)==0.0,
            "compression must fully release instead of freezing forever");
        check(RegimentDetourRecoveryPolicy.arrivalCompression(0,false)==0.0,
            "fully regrouped company must reform immediately");
        System.out.println("Long-detour progress and post-arrival formation-release audit passed.");
    }
}
