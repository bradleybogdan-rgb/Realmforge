package com.bannerclaim;

import java.util.EnumMap;

/** Standalone Java 21 national-commitment regression checks. */
public final class GrandStrategyPlanningAudit {
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static EnumMap<ForeignPolicyMath.Focus,Integer> scores(int economy,int expansion,int military){
        var map=new EnumMap<ForeignPolicyMath.Focus,Integer>(ForeignPolicyMath.Focus.class);
        for(var f:ForeignPolicyMath.Focus.values())map.put(f,0);
        map.put(ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT,economy);
        map.put(ForeignPolicyMath.Focus.TERRITORIAL_EXPANSION,expansion);
        map.put(ForeignPolicyMath.Focus.MILITARY_PREPARATION,military);
        return map;
    }
    public static void main(String[] args){
        require(!GrandStrategyPlanning.peacetimeStandDownAllowed(3*36000L,36000L),
            "one-cycle peace demobilized a recently mobilized army");
        require(GrandStrategyPlanning.peacetimeStandDownAllowed(4*36000L,36000L),
            "sustained peace should permit voluntary demobilization");
        var economic=ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT;
        var expansion=ForeignPolicyMath.Focus.TERRITORIAL_EXPANSION;
        var military=ForeignPolicyMath.Focus.MILITARY_PREPARATION;
        var state=GrandStrategyPlanning.choose(null,null,0,scores(110,160,80),0,false,0);
        require(state.selected()==expansion&&state.changed(),"initial identity/situation selection");
        for(int i=0;i<100;i++){
            var d=GrandStrategyPlanning.choose(expansion,state.challenger(),state.evidence(),
                scores(i%2==0?181:170,160,80),i*36000L,false,0);
            require(!d.changed()&&d.selected()==expansion,"minor fluctuations reversed ambition");state=d;
        }
        state=GrandStrategyPlanning.choose(expansion,null,0,scores(120,160,280),20*36000L,false,0);
        require(!state.changed()&&state.challenger()==military,"single score spike must not change strategy");
        for(int i=1;i<6;i++)state=GrandStrategyPlanning.choose(expansion,state.challenger(),state.evidence(),
            scores(120,160,280),(20+i)*36000L,false,0);
        require(state.changed()&&state.selected()==military,"sustained advantage should change ambition");
        state=GrandStrategyPlanning.choose(military,null,0,scores(330,160,160),36000L,true,0);
        require(!state.changed(),"single crisis tick should not change national goal");
        for(int i=1;i<3;i++)state=GrandStrategyPlanning.choose(military,state.challenger(),state.evidence(),
            scores(330,160,160),(i+1)*36000L,true,0);
        require(state.changed()&&state.selected()==economic,"persistent genuine economic emergency must allow pivot");
        state=GrandStrategyPlanning.choose(expansion,null,0,scores(300,150,0),20*36000L,false,60);
        for(int i=1;i<7;i++)state=GrandStrategyPlanning.choose(expansion,state.challenger(),state.evidence(),
            scores(300,150,0),(20+i)*36000L,false,60);
        require(!state.changed(),"high commitment personality must require more evidence");
        // Real 1.6.3 server traces exposed up to six posture changes inside
        // one strategic cycle despite the old 6,000-tick emergency lock.
        long sixThousand=6000L;
        long emergencyLock=GrandStrategyPlanning.operationalPostureCommitTicks(
            "DEFENSIVE WAR",sixThousand);
        require(emergencyLock>=GrandStrategyPlanning.REVIEW_TICKS,
            "emergency defence must persist for a full strategic review");
        require(GrandStrategyPlanning.operationalPostureCommitTicks(
            "OFFENSIVE WAR",sixThousand)==sixThousand,
            "ordinary operational postures keep existing doctrine commitment");
        require(GrandStrategyPlanning.operationalPostureAccepted(
            "OFFENSIVE WAR","DEFENSIVE WAR",100L,10000L),
            "immediate home-front defence cannot be blocked by a posture lock");
        require(GrandStrategyPlanning.operationalPostureAccepted(
            "DEFENSIVE WAR","DESPERATE DEFENSE",200L,10000L),
            "capital emergency must escalate immediately");
        require(!GrandStrategyPlanning.operationalPostureAccepted(
            "DESPERATE DEFENSE","DEFENSIVE WAR",200L,10000L),
            "capital emergency cannot downgrade while committed");
        require(!GrandStrategyPlanning.operationalPostureAccepted(
            "DEFENSIVE WAR","OFFENSIVE WAR",200L,10000L),
            "temporary threat flicker cannot undo emergency defence");
        require(GrandStrategyPlanning.operationalPostureAccepted(
            "DEFENSIVE WAR","OFFENSIVE WAR",10000L,10000L),
            "normal operations must resume once emergency commitment expires");
        require(GrandStrategyPlanning.operationalPostureAccepted(
            "DEFENSIVE WAR","DEFENSIVE WAR",200L,10000L),
            "incumbent emergency may refresh its explanation without switching");
        require(GrandStrategyPlanning.recoveryStandDownAllowed(
            "MUSTER",true,false,true,true,true,false,false),
            "uncommitted safe home muster must support proactive recovery");
        require(GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,false,true,true,true,true,true),
            "fully returned and recovered home withdrawal can stand down");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,false,true,true,true,false,true),
            "ongoing retreat can never be demobilized");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,false,true,true,true,true,false),
            "withdrawal ordered away from home must remain active");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,false,true,false,true,true,true),
            "distant withdrawal cannot stand down");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,false,true,true,false,true,true),
            "saved campaign or assist orders preserve the force");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",true,true,true,true,true,true,true),
            "wartime withdrawing forces remain protected");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "WITHDRAW",false,false,true,true,true,true,true),
            "ordinary peacetime cannot disband via withdrawal exception");
        require(!GrandStrategyPlanning.recoveryStandDownAllowed(
            "OFFENSIVE",true,false,true,true,true,true,true),
            "offensive orders are never candidates");
        System.out.println("Grand strategy audit passed: national commitment, defensive hysteresis and safe post-retreat stand-down");
    }
}
