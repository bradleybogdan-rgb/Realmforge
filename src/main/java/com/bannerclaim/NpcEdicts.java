package com.bannerclaim;

import java.util.*;

/** Incremental emerald-equivalent value over ordinary actions; no spending quota. */
final class NpcEdicts {
    enum Policy {
        MARTIAL_LAW("Martial Law",6,1,.15,"war"),
        VETERANS_RELIEF("Veterans Relief",8,.5,.2,"recovery"),
        GARRISON_ROTATION("Garrison Rotation",6,.35,.1,"recovery"),
        DECISIVE_CAMPAIGN("Decisive Campaign",3,.6,.1,"war"),
        EMERGENCY_REINFORCEMENT("Emergency Reinforcement",3,.25,0,"recruitment"),
        ARTILLERY_COMMISSION("Artillery Commission",6,.3,0,"recruitment"),
        FRONTIER_DEFENSE("Frontier Defense Priority",8,.25,0,"investment"),
        ROYAL_BUILDING("Royal Building Programme",10,.4,.1,"investment"),
        LAND_SETTLEMENT_GRANTS("Land Settlement Grants",12,0,0,"investment"),
        PUBLIC_GRANARIES("Public Granaries",12,0,0,"investment"),
        FRONTIER_RESETTLEMENT("Frontier Resettlement",24,0,0,"investment"),
        RECONSTRUCTION("Reconstruction Priority",8,.3,.15,"investment"),
        MERCHANT_COMPACT("Merchant Compact",10,.15,.03,"trade"),
        SUPPLY_CONTRACTS("Campaign Supply Contracts",6,0,0,"supply"),
        PAID_DEMOBILIZATION("Paid Demobilization",4,.2,0,"recovery");
        final String title,group; final int cycles; final double upfront,fee;
        Policy(String title,int cycles,double upfront,double fee,String group){
            this.title=title;this.cycles=cycles;this.upfront=upfront;this.fee=fee;this.group=group;
        }
        int fee(int base){return switch(this){
            case ROYAL_BUILDING -> Math.max(350,(int)Math.ceil(base*fee));
            case LAND_SETTLEMENT_GRANTS -> 200;
            case PUBLIC_GRANARIES -> 150;
            case FRONTIER_RESETTLEMENT -> 400;
            default -> Math.max(25,(int)Math.ceil(base*fee*2));
        };}
        int activation(int base){return switch(this){
            case ROYAL_BUILDING -> Math.max(10000,(int)Math.ceil(base*upfront));
            case LAND_SETTLEMENT_GRANTS -> 5000;
            case PUBLIC_GRANARIES -> 4000;
            case FRONTIER_RESETTLEMENT -> 12000;
            default -> Math.max(300,(int)Math.ceil(base*upfront*2));
        };}
        /** First-cycle affordability only; subsequent cycles pay upkeep, not an
         * invented prepaid multi-cycle commitment. */
        int price(int base,int military){return activation(base)+
            (this==SUPPLY_CONTRACTS?(int)Math.ceil(military*.80):fee(base));}
    }
    record Facts(int base,int cash,int military,int fatigue,int fieldMissing,int remoteMissing,
                 int garrisonMissing,int threat,int surplus,int siegeNeed,int development,
                 int trade,int opportunityValue,int opportunityCycles,int risk,int reserve,int growthShortfall,int holdings){}
    static boolean reviewDue(long now,long previous){return now>=previous&&now-previous>=36000L;}
    static double value(Policy p,Facts f){return value(p,f,false);}
    /** Existing edicts are valued at their continuing cost, avoiding needless
     * repeal caused by counting their already-paid enactment fee again. */
    static double value(Policy p,Facts f,boolean alreadyActive){
        int h=1; // Evaluate the next strategic cycle, not a prepaid multi-cycle package.
        double gross=switch(p){
            case MARTIAL_LAW -> f.fatigue>=20&&f.opportunityValue>0?
                Math.min(25,f.fatigue)*12-f.base*.15*h:0;
            case DECISIVE_CAMPAIGN -> f.opportunityValue>0?
                f.opportunityValue*Math.min(1,3.0/Math.max(1,f.opportunityCycles)):0;
            case VETERANS_RELIEF -> veteranRecoveryValue(f);
            case GARRISON_ROTATION -> f.surplus>0?Math.min(f.fatigue,6*h)*9-f.threat*12:0;
            case EMERGENCY_REINFORCEMENT -> f.remoteMissing*(18+Math.min(15,f.threat)-7);
            case ARTILLERY_COMMISSION -> f.siegeNeed*90+Math.min(f.opportunityValue,150)*Math.min(1,f.siegeNeed)-144*Math.min(1,f.siegeNeed);
            case FRONTIER_DEFENSE -> Math.min(f.threat,60)*12+Math.min(f.garrisonMissing,30)*4;
            case ROYAL_BUILDING -> growthValue(f,0.60);
            case LAND_SETTLEMENT_GRANTS -> growthValue(f,0.35);
            case PUBLIC_GRANARIES -> growthValue(f,0.25);
            case FRONTIER_RESETTLEMENT -> growthValue(f,0.85);
            case RECONSTRUCTION -> f.garrisonMissing*(f.threat>0?9:4)-f.opportunityValue*.3;
            case MERCHANT_COMPACT -> f.trade*.25*h-f.opportunityValue*.5;
            case SUPPLY_CONTRACTS -> f.military>0?f.military*h:0;
            case PAID_DEMOBILIZATION -> f.threat==0?f.surplus*2*h-f.surplus-f.opportunityValue*.3:0;
        };
        double preference=1+Math.max(-30,Math.min(30,
            p.group.equals("war")?f.risk:-f.risk/2))/100.0;
        int price=(alreadyActive?0:p.activation(f.base))+
            (p==Policy.SUPPLY_CONTRACTS?(int)Math.ceil(f.military*.80):p.fee(f.base))*
            (isGrowthPolicy(p)?36:p==Policy.VETERANS_RELIEF?12:1);
        double liquidity=1+Math.max(0,2.0*f.base/Math.max(1,f.cash-price));
        return (isGrowthPolicy(p)?gross*36:gross)*preference-price*liquidity;
    }
    /** Recovery is paid for every economic cycle, so value the actual fatigue
     * removed over a limited 12-cycle horizon, rather than charging enactment
     * against only four points of immediate recovery. Fatigue cannot drop below 0. */
    private static double veteranRecoveryValue(Facts f){
        int remaining=Math.max(0,f.fatigue);
        double total=0;
        for(int cycle=0;cycle<12&&remaining>0;cycle++){
            int recovered=Math.min(4,remaining);
            total+=recovered*(f.threat>0?16:12);
            if(f.opportunityValue>0)total+=recovered*f.opportunityValue/100.0;
            remaining-=recovered;
        }
        return total;
    }
    static boolean isGrowthPolicy(Policy p){return p==Policy.ROYAL_BUILDING ||
        p==Policy.LAND_SETTLEMENT_GRANTS || p==Policy.PUBLIC_GRANARIES ||
        p==Policy.FRONTIER_RESETTLEMENT;}
    private static double growthValue(Facts f,double rate){
        // Evaluate a 36-cycle development programme, not only the current project's
        // instantaneous shortage. That shortage frequently hits zero just BEFORE
        // a purchase, previously causing an expensive repeal-and-reenact loop.
        // Development demand and the relative scarcity of growth both matter:
        // +0.25 growth is materially useful in a one-holding realm, but only a
        // small marginal improvement for a mature twelve-holding kingdom.
        // A kingdom with fully improved holdings may still need growth to
        // establish its next territory; do not mistake that for idle growth.
        if(f.development<=0&&f.growthShortfall<=0)return 0;
        double projectDemand=f.development>0?Math.min(1.0,f.development/6.0):0.7;
        double shortage=0.65+0.35*Math.min(1.0,Math.max(0,f.growthShortfall)/8.0);
        double scarcity=1.0/(1.0+0.15*Math.max(0,f.holdings-1));
        return rate*1600*projectDemand*shortage*scarcity;
    }
    static Policy choose(Facts f,Set<Policy> active){
        return choose(f,active,EnumSet.allOf(Policy.class));
    }
    static Policy choose(Facts f,Set<Policy> active,Set<Policy> eligible){
        if(active.size()>=1)return null;
        Policy best=null;double bestValue=0;
        for(Policy p:Policy.values()){
            if(!eligible.contains(p))continue;
            if(active.stream().anyMatch(a->a==p||a.group.equals(p.group)))continue;
            if(f.cash-p.price(f.base,f.military)<Math.max(f.reserve,f.base*2))continue;
            double value=value(p,f);
            if(value>bestValue){bestValue=value;best=p;}
        }
        return best;
    }
}
