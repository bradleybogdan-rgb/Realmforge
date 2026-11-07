package com.bannerclaim;

import java.util.Map;

/** National strategy is an enduring objective, not an operational war/peace posture.
 * Pure decision math so reversals can be regression tested without Minecraft. */
final class GrandStrategyPlanning {
    private GrandStrategyPlanning(){}
    static final long REVIEW_TICKS=36000L; // economic cycle, not the 60-second battle review
    static final int NORMAL_EVIDENCE=6;
    static final int CRISIS_EVIDENCE=3;
    static final int NORMAL_ADVANTAGE=65;
    static final int CRISIS_ADVANTAGE=100;
    static final long MIN_TENURE=12*REVIEW_TICKS;
    /** Emergency defence must persist for a strategic review even when tactical
     * threat scans flicker. This does not delay entering emergency defence. */
    static long operationalPostureCommitTicks(String proposed,long normalTicks){
        long base=Math.max(0L,normalTicks);
        return isEmergencyPosture(proposed)?Math.max(base,REVIEW_TICKS):base;
    }
    private static boolean isEmergencyPosture(String posture){
        return "DEFENSIVE WAR".equals(posture)||"DESPERATE DEFENSE".equals(posture);
    }
    /** Immediate defence from peaceful/offensive positions, immediate escalation
     * from DEFENSIVE WAR to DESPERATE DEFENSE, but no rapid de-escalation or
     * sideways emergency switching before the commitment expires. */
    static boolean operationalPostureAccepted(String incumbent,String proposed,
                                               long now,long lockUntil){
        if(proposed.equals(incumbent)||"ASSESSING".equals(incumbent)||now>=lockUntil)return true;
        if("DESPERATE DEFENSE".equals(proposed)
            &&!"DESPERATE DEFENSE".equals(incumbent))return true;
        return isEmergencyPosture(proposed)&&!isEmergencyPosture(incumbent);
    }
    /** A completed withdrawal is not an active retreat. A paid, uncommitted
     * home reserve may stand down during genuine peaceful stagnation, but not
     * while travelling, disorganized, following a saved mission or threatened.
     * Callers perform the world, combat and campaign checks independently. */
    static boolean recoveryStandDownAllowed(String order,boolean recovery,boolean atWar,
            boolean homeDimension,boolean nearHome,boolean uncommitted,
            boolean retreatFinished,boolean targetAtHome){
        if(!recovery||atWar||!homeDimension||!nearHome||!uncommitted)return false;
        if("MUSTER".equals(order))return true;
        return "WITHDRAW".equals(order)&&retreatFinished&&targetAtHome;
    }
    /** Mobilization is an investment. Short peace intervals do not justify
     * paying the recruitment cost again on the next declaration. */
    static boolean peacetimeStandDownAllowed(long now,long lastWarObserved){
        return now>=lastWarObserved&&now-lastWarObserved>=3*REVIEW_TICKS;
    }
    record Decision(ForeignPolicyMath.Focus selected,ForeignPolicyMath.Focus challenger,
                    int evidence,int incumbentScore,int challengerScore,boolean changed,String reason) {}
    /** Evidence accumulates only if the same challenger convincingly wins successive
     * reviews. Small score changes and war/peace flags cannot reset the ambition. */
    static Decision choose(ForeignPolicyMath.Focus incumbent,
                           ForeignPolicyMath.Focus pending,int previousEvidence,
                           Map<ForeignPolicyMath.Focus,Integer> scores,long tenureTicks,
                           boolean financialCrisis,int commitmentModifier){
        ForeignPolicyMath.Focus best=ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT;
        for(ForeignPolicyMath.Focus f:ForeignPolicyMath.Focus.values())
            if(scores.getOrDefault(f,Integer.MIN_VALUE)>scores.getOrDefault(best,Integer.MIN_VALUE))best=f;
        if(incumbent==null)return new Decision(best,null,0,0,scores.getOrDefault(best,0),true,
            "initial national assessment");
        int current=scores.getOrDefault(incumbent,0);
        int proposed=scores.getOrDefault(best,0);
        if(best==incumbent)return new Decision(incumbent,null,0,current,proposed,false,
            "incumbent remains the strongest national direction");
        // Patient/steadfast identities can require more evidence; opportunists less.
        int margin=NORMAL_ADVANTAGE+Math.max(-15,Math.min(25,commitmentModifier/4));
        boolean crisis=financialCrisis&&best==ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT
            &&proposed-current>=CRISIS_ADVANTAGE;
        if(!crisis&&proposed-current<margin)
            return new Decision(incumbent,null,0,current,proposed,false,
                "alternative advantage "+(proposed-current)+" below national threshold "+margin);
        int evidence=best==pending?Math.min(1000,previousEvidence+1):1;
        int required=crisis?CRISIS_EVIDENCE:Math.max(4,NORMAL_EVIDENCE+commitmentModifier/20);
        long minimum=crisis?2*REVIEW_TICKS:Math.max(8*REVIEW_TICKS,
            MIN_TENURE+commitmentModifier*REVIEW_TICKS/10);
        if(evidence>=required&&tenureTicks>=minimum)
            return new Decision(best,null,0,current,proposed,true,
                "sustained "+evidence+" reviews with "+(proposed-current)+" priority advantage"+
                (crisis?" during financial crisis":""));
        return new Decision(incumbent,best,evidence,current,proposed,false,
            "evidence "+evidence+"/"+required+"; "+
            Math.max(0,(minimum-tenureTicks+REVIEW_TICKS-1)/REVIEW_TICKS)+
            " minimum-tenure cycles remaining");
    }
}
