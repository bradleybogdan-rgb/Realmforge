package com.bannerclaim;

public final class StrategicCoherenceAudit {
    private static int n;
    private static void check(boolean ok,String description){n++;if(!ok)throw new AssertionError(description);}
    public static void main(String[] args){
        check(!StrategicCoherenceMath.canFundPolicy(100,100,20,1),"setup plus reserve plus upkeep");
        check(StrategicCoherenceMath.canFundPolicy(126,100,20,1),"six cycle funding");
        check(!StrategicCoherenceMath.canFundPolicy(-1,0,0,0),"no negative funding");
        Object k=new Object();long time=36_000L;
        check(StrategicCoherenceMath.stableFieldTarget(5,k,time,false,500,10)==5,"initial army target");
        check(StrategicCoherenceMath.stableFieldTarget(1,k,time,false,500,10)==5,"no same cycle downsize");
        check(StrategicCoherenceMath.stableFieldTarget(1,k,time+36_000,false,500,10)==5,"first review");
        check(StrategicCoherenceMath.stableFieldTarget(1,k,time+72_000,false,500,10)==1,"third review downsizes");
        check(StrategicCoherenceMath.stableFieldTarget(7,k,time+72_000,false,500,10)==7,"immediate army increase");
        check(StrategicCoherenceMath.stableFieldTarget(2,k,time+72_000,false,20,10)==2,"financial emergency downsize");
        Object hold=new Object();
        check(StrategicCoherenceMath.stableGarrisonTarget(10,hold,0,false,false,0,30)==10,"initial hold");
        check(StrategicCoherenceMath.stableGarrisonTarget(20,hold,36_000,false,false,0,30)==10,"quiet growth requires review");
        check(StrategicCoherenceMath.stableGarrisonTarget(20,hold,72_000,false,false,0,30)==20,"second review grows");
        check(StrategicCoherenceMath.stableGarrisonTarget(5,hold,72_000,false,true,0,30)==5,"stress cuts immediately");
        check(StrategicCoherenceMath.stableGarrisonTarget(20,hold,108_000,false,false,0,30)==5,"stress recovery cooldown");
        check(StrategicCoherenceMath.stableGarrisonTarget(25,hold,108_000,true,false,12,30)==25,"attack demands immediate guards");
        var alliance=NpcKingdomManager.TreatyKind.DEFENSIVE_ALLIANCE;
        var pact=NpcKingdomManager.TreatyKind.NON_AGGRESSION;
        check(StrategicCoherenceMath.chooseEligibleTreaty(alliance,92,90,true,
            55,false,true,true,true,false,false)==alliance,
            "well qualified alliance is preserved");
        check(StrategicCoherenceMath.chooseEligibleTreaty(alliance,30,31,false,
            35,false,true,false,true,false,false)==pact,
            "invalid alliance may become a valid non aggression pact");
        check(StrategicCoherenceMath.chooseEligibleTreaty(alliance,30,31,false,
            10,false,false,false,false,false,false)==null,
            "failed alliance may not invent relations or a contact motive");
        check(StrategicCoherenceMath.chooseEligibleTreaty(pact,39,39,false,
            35,false,true,false,false,true,false)==pact,
            "existing pact proposal is not subject to alliance limits");
        check(StrategicCoherenceMath.treatyScoreRequired(alliance)==80,
            "defensive alliance needs strong support");
        check(StrategicCoherenceMath.treatyScoreRequired(pact)==38,
            "peace pact has lower political threshold");
        check(!StrategicCoherenceMath.treatyCapacitySatisfied(alliance,false)
            &&StrategicCoherenceMath.treatyCapacitySatisfied(pact,false),
            "alliance limits do not prevent peace pacts");
        System.out.println("Consolidated strategic coherence audit passed: "+n+" assertions");
    }
}
