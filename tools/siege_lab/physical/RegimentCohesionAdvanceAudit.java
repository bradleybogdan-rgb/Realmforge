package com.bannerclaim;

/** Deterministic checks for the production shared-regiment movement governor.
 * Actual movement/collision is tested separately by NeoForge GameTests.
 */
public final class RegimentCohesionAdvanceAudit {
    private RegimentCohesionAdvanceAudit(){}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentCohesionAdvance.fraction(12,0,0)==1,
            "unobstructed regiment must march at full speed");
        double previous=1.0;
        for(int stuck=0;stuck<=12;stuck++){
            double scale=RegimentCohesionAdvance.fraction(12,stuck,stuck);
            check(scale>0 && scale<=1,"out-of-rank troops must never stop clear centerline");
            check(scale<=previous,"additional stuck soldiers must not speed up regiment");
            previous=scale;
        }
        check(RegimentCohesionAdvance.fraction(12,8,0)>=.35,
            "majority of delayed troops must slow, not immobilize, the unit");
        check(RegimentCohesionAdvance.fraction(12,12,12)>=.25,
            "a temporarily trapped formation must preserve incremental escape progress");
        check(RegimentCohesionAdvance.fraction(2,2,2)==1,
            "one/two-soldier patrols do not use big-regiment formation lag policy");
        System.out.println("Regiment cohesion advance regression audit passed.");
    }
}
