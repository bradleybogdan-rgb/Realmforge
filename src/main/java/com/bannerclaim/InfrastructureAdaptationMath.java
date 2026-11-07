package com.bannerclaim;

/** Deterministic, world-independent infrastructure opportunity-cost policy. */
public final class InfrastructureAdaptationMath {
    private InfrastructureAdaptationMath() {}
    /** An intentional replacement must beat the demolished investment AND
     * amortize its new construction cost. Poor finances increase the value
     * of recurring income, but never waive the actual purchase requirements. */
    public static double replacementScore(int kingdomNet,int netIncomeDelta,
            int growthMilli,int tradePercent,int partners,int fortification,int deployment,
            double personalityDelta,boolean threatened,int emeraldCost){
        double revenueWeight=kingdomNet<=0?4.5:1.0;
        return netIncomeDelta*revenueWeight+growthMilli/160.0
            +tradePercent*partners*0.42+fortification*(threatened?17:4)
            +deployment*(threatened?17:8)+personalityDelta
            -emeraldCost/60.0-12.0; // hysteresis prevents pointless swap loops
    }
    /** No-refund emergency austerity: even a tier-I barracks can trap a bankrupt
     * realm. Never scrap a profitable building; tier II/III demand larger savings.
     * Physical claim and occupied-garrison safety are checked by the caller. */
    public static boolean shouldEmergencyDemolish(int netSavings,int shortfall,int tier){
        int minimum=tier>=2?Math.max(6,Math.min(shortfall,12)):
            Math.max(1,Math.min(shortfall,4));
        return tier>=1&&shortfall>0&&netSavings>=minimum;
    }
}
