package com.bannerclaim;

/** Pure policy regression for open-terrain crowding; live entity collision and
 * formation spread are covered by SiegeNavigationGameTests. */
public final class BannerFlowRegroupAudit {
    private BannerFlowRegroupAudit() {}
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        check(BannerFlowRegroupPolicy.followFormation(true,0),
            "open ground must preserve each soldier's separate formation slot");
        check(BannerFlowRegroupPolicy.followFormation(true,2),
            "temporary catch-up distance is NOT terrain obstruction");
        check(!BannerFlowRegroupPolicy.followFormation(false,0),
            "solid block obstruction must switch to safe shared corridor");
        check(!BannerFlowRegroupPolicy.followFormation(true,3),
            "genuinely stalled troop can still use fallback recovery");
        check(BannerFlowRegroupPolicy.directProbeReach(50)==9.5,
            "distant formation slot must not fail just because visibility caps at 12 blocks");
        check(BannerFlowRegroupPolicy.directProbeReach(4)==4,
            "nearby formation slot is fully visible");
        check(Math.abs(BannerFlowRegroupPolicy.corridorSide(-2.1,0)+2.1)<1e-5
            && Math.abs(BannerFlowRegroupPolicy.corridorSide(2.1,0)-2.1)<1e-5,
            "soldiers in different columns retain distinct corridor lanes when open");
        check(Math.abs(BannerFlowRegroupPolicy.corridorSide(2.1,1))<.5,
            "real constrictions still support narrow funneling");
        System.out.println("BannerFlow open-ground formation, obstruction fallback and lane audit passed");
    }
}