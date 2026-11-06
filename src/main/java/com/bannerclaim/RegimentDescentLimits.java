package com.bannerclaim;

/** Pure, inexpensive bounds for exceptional downhill follower corrections. */
final class RegimentDescentLimits {
    private RegimentDescentLimits(){}
    static boolean allowed(double soldierFeet,double landing,double centerFeet){
        double drop=soldierFeet-landing;
        return Double.isFinite(drop) && Double.isFinite(centerFeet)
            && centerFeet<soldierFeet-3.0 && drop>3.0 && drop<=24.0
            && Math.abs(landing-centerFeet)<=10.0;
    }
}
