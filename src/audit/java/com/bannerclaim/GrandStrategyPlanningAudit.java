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
        System.out.println("Grand strategy audit passed: initial selection, small score noise, sustained pivot, crisis exception and identity commitment");
    }
}
