package com.bannerclaim;

/** Deterministic incremental economic comparison for a holding investment.
 * Positive means greater recurring sovereign surplus, not a free cash grant.
 */
public final class InfrastructureBalanceProjection {
    private InfrastructureBalanceProjection() {}
    public static int marginalNet(int currentIncome,int futureIncome,
                                  int currentAdministration,int futureAdministration,
                                  int oldGarrisonEquivalent,int newGarrisonEquivalent,
                                  int maintenanceDelta,int upkeepPercent) {
        int garrisonSavings=(int)Math.floor((oldGarrisonEquivalent-newGarrisonEquivalent)
            *Math.max(0,upkeepPercent)/1000.0);
        return futureIncome-currentIncome + currentAdministration-futureAdministration
            +garrisonSavings-maintenanceDelta;
    }
    public static int effectiveGarrison(int soldiers,int upkeepDiscount) {
        return Math.max(0,soldiers)*(100-Math.min(65,Math.max(0,upkeepDiscount)))/100;
    }
}
