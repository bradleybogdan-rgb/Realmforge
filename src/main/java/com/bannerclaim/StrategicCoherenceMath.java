package com.bannerclaim;

import java.util.WeakHashMap;

/** Independent, allocation-free-on-review version of the 1.6 coherence target
 * hysteresis. No soldier is created, deleted, or moved by this planner. */
public final class StrategicCoherenceMath {
    private StrategicCoherenceMath() {}
    public static final long CYCLE_TICKS=36000L;
    private static final WeakHashMap<Object,FieldPlan> fieldPlans=new WeakHashMap<>();
    private static final WeakHashMap<Object,GarrisonPlan> garrisonPlans=new WeakHashMap<>();
    private static final class FieldPlan {
        int held,lower;
        long lastSeen,lastLower=Long.MIN_VALUE;
    }
    private static final class GarrisonPlan {
        int held,lower,higher;
        long lastSeen,lastLower=Long.MIN_VALUE,lastHigher=Long.MIN_VALUE,lastStress=Long.MIN_VALUE;
    }
    /** A policy is not affordable just because the setup payment is in cash.
     * Require six actual economic reviews of new upkeep plus the real reserve. */
    public static boolean canFundPolicy(int treasury,int setup,int reserve,int upkeep){
        return treasury>=0&&setup>=0&&reserve>=0&&upkeep>=0
            &&(long)treasury>=(long)setup+reserve+6L*upkeep;
    }
    /** 1.6 coherence: an alliance that fails alliance-strength or commitment
     * limits may still qualify as a real non-aggression agreement. */
    public static NpcKingdomManager.TreatyKind chooseEligibleTreaty(
            NpcKingdomManager.TreatyKind proposed,int aScore,int bScore,
            boolean allianceCapacity,int relations,boolean favor,boolean neighbour,
            boolean trading,boolean commonThreat,boolean borderRisk,
            boolean profitableTrade) {
        if(proposed!=NpcKingdomManager.TreatyKind.DEFENSIVE_ALLIANCE
            ||(allianceCapacity&&aScore>=80&&bScore>=80))return proposed;
        boolean standing=relations>=25||(favor&&relations>=10);
        boolean contact=neighbour||trading;
        boolean motive=commonThreat||borderRisk||(profitableTrade&&relations<45);
        return standing&&contact&&motive
            ?NpcKingdomManager.TreatyKind.NON_AGGRESSION:null;
    }
    public static int treatyScoreRequired(NpcKingdomManager.TreatyKind kind){
        return kind==NpcKingdomManager.TreatyKind.DEFENSIVE_ALLIANCE?80:38;
    }
    public static boolean treatyCapacitySatisfied(NpcKingdomManager.TreatyKind kind,boolean allianceCapacity){
        return kind!=NpcKingdomManager.TreatyKind.DEFENSIVE_ALLIANCE||allianceCapacity;
    }
    /** Army increases happen immediately; ordinary peaceful downsizing requires
     * three distinct 30-minute reviews to avoid oscillation. Near-bankruptcy
     * reductions are immediate. During hostile operations the caller's actual
     * demand supersedes the peaceful hysteresis. */
    public static synchronized int stableFieldTarget(int requested,Object key,long now,
                                                       boolean atWar,int treasury,int cap){
        int proposed=Math.max(0,Math.min(cap,requested));
        if(key==null||cap<=0||proposed==0){if(key!=null)fieldPlans.remove(key);return proposed;}
        FieldPlan p=fieldPlans.get(key);
        if(p==null||now<p.lastSeen){p=new FieldPlan();p.held=proposed;p.lastSeen=now;
            fieldPlans.put(key,p);return proposed;}
        p.lastSeen=now;
        if(proposed>=p.held||atWar||treasury<80){
            p.held=proposed;p.lower=0;p.lastLower=Long.MIN_VALUE;return proposed;
        }
        if(p.lastLower==Long.MIN_VALUE||now-p.lastLower>=CYCLE_TICKS){
            p.lower++;p.lastLower=now;
        }
        if(p.lower>=3){p.held=proposed;p.lower=0;p.lastLower=Long.MIN_VALUE;}
        p.held=Math.min(cap,p.held);
        return p.held;
    }
    /** Demand increases are immediate under attack; otherwise require two
     * cycles. Solvency reductions occur immediately; harmless reductions after
     * three distinct reviews. Recently stressed holds wait four cycles before
     * discretionary expansion. */
    public static synchronized int stableGarrisonTarget(int requested,Object key,long now,
                                    boolean threatened,boolean strained,int attackers,int cap){
        if(key==null||cap<=0){if(key!=null)garrisonPlans.remove(key);return 0;}
        int proposed=Math.max(0,Math.min(cap,requested));
        GarrisonPlan p=garrisonPlans.get(key);
        if(p==null||now<p.lastSeen){p=new GarrisonPlan();p.held=proposed;p.lastSeen=now;
            if(strained)p.lastStress=now;garrisonPlans.put(key,p);return proposed;}
        p.lastSeen=now;
        if(threatened||attackers>0){p.held=Math.max(proposed,p.held);
            p.lower=0;p.higher=0;return p.held;}
        if(strained){p.held=Math.min(proposed,p.held);p.lastStress=now;
            p.lower=0;p.higher=0;return p.held;}
        if(proposed>p.held){
            if(p.lastStress!=Long.MIN_VALUE&&now-p.lastStress<4*CYCLE_TICKS)return p.held;
            if(p.lastHigher==Long.MIN_VALUE||now-p.lastHigher>=CYCLE_TICKS){
                p.higher++;p.lastHigher=now;
            }
            if(p.higher>=2){p.held=proposed;p.higher=0;p.lastHigher=Long.MIN_VALUE;}
            p.lower=0;return p.held;
        }
        p.higher=0;
        if(proposed==p.held){p.lower=0;return proposed;}
        if(p.lastLower==Long.MIN_VALUE||now-p.lastLower>=CYCLE_TICKS){
            p.lower++;p.lastLower=now;
        }
        if(p.lower>=3){p.held=proposed;p.lower=0;p.lastLower=Long.MIN_VALUE;}
        return p.held;
    }
}
