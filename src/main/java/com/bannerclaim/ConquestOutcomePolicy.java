package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Grounded alternatives after a successful non-capital siege. No victory
 * percentages or mandated distribution: the same circumstances rank the same
 * options. Capitals are a separate future vassalization transaction.
 */
public final class ConquestOutcomePolicy {
    private ConquestOutcomePolicy() {}
    public enum Outcome { ANNEX, SACK, RAZE }
    public static final long SACK_RECOVERY_TICKS=6L*36000L;

    public record Facts(int annexNetPerCycle,int ownNetPerCycle,int ownTreasury,
                        int localIncome,int buildingInvestment,int nearestFriendlyBlocks,
                        int defenderNearbySoldiers,int victoriousSoldiers,
                        int ownFieldSoldiers,int defenderFieldSoldiers,int availableSackLoot,
                        boolean ancestralHolding,int personalityRisk,int personalityOpportunity,
                        int personalityReclaim,boolean razeClaimPermitted,
                        int improvedFrontierTargets,int friendlySupportMinutes,
                        int enemyResponseMinutes,boolean projectedWithdrawal,
                        boolean continuingOffensive,int deniedCompanySlots,int deniedGrowthMilli) {}

    public record Ranked(Outcome outcome,int value,String why) {}

    static int cap(int v,int low,int high){return Math.max(low,Math.min(high,v));}

    /**
     * NPCs currently hold a single shared national treasury, not stored
     * per-holding cash. Attribute a conservative share to this site's actual
     * revenue, with higher exposure for real productive financial buildings.
     * The national balance is debited once and the attacker credited once.
     */
    public static int sackLoot(int treasury,int siteIncome,int realmIncome,int buildings,
                               int premiumPercent,int lootModifier){
        int funds=Math.max(0,treasury);
        if(funds==0||siteIncome<=0)return 0; // Stripped sites are not cash machines.
        int income=Math.max(0,siteIncome);
        long siteShare=(long)funds*income/Math.max(income,Math.max(1,realmIncome));
        long capNational=funds/3L;
        long localValue=Math.min(20000L,income*7L+Math.max(0,buildings)*30L);
        long cultural=(long)cap(100+lootModifier,25,200);
        long premium=cap(100+premiumPercent,100,220);
        long value=localValue*cultural*premium/10000L;
        return (int)Math.max(0L,Math.min(750L,Math.min(capNational,Math.min(siteShare,value))));
    }

    /** Downgrading a fort must not make its still-claimed footprint illegal. */
    public static boolean fortDamageKeepsClaimValid(int sizeChunks,int currentFortTier){
        if(currentFortTier<=0)return false;
        return sizeChunks<=HoldingFootprintPolicy.maxForFort(currentFortTier-1);
    }

    /** All would-be raiders share the same hold's recovery window. */
    public static boolean sackCooldownActive(long now,long lastSackAt){
        return lastSackAt>=0&&now>=lastSackAt&&now-lastSackAt<SACK_RECOVERY_TICKS;
    }

    public static List<Ranked> rank(Facts f){return rank(f,true);}

    public static List<Ranked> rank(Facts f,boolean sackAllowed){
        boolean isolated=f.nearestFriendlyBlocks()>=2400;
        boolean underfunded=f.ownNetPerCycle()<0||f.ownTreasury()<250;
        boolean rivalStrong=f.defenderFieldSoldiers()>f.ownFieldSoldiers()*3/2;
        int occupationRisk=cap(f.defenderNearbySoldiers()-Math.max(0,f.victoriousSoldiers()),0,40);
        int postAnnexNet=f.ownNetPerCycle()+f.annexNetPerCycle();
        int runway=postAnnexNet>=0?1000:Math.max(0,f.ownTreasury())/Math.max(1,-postAnnexNet);
        int affordable=postAnnexNet>=0?22:runway>=24?15:runway>=10?7:runway>=4?0:-24;
        int opportunity=cap(f.personalityOpportunity(),-40,40);
        int risk=cap(f.personalityRisk(),-40,40);
        int reclaim=cap(f.personalityReclaim(),-40,40);
        int responseGap=f.friendlySupportMinutes()-f.enemyResponseMinutes();
        boolean unsupported=isolated&&responseGap>=6&&
            f.defenderNearbySoldiers()+5>=f.victoriousSoldiers();
        boolean exposed=occupationRisk>=8||unsupported;
        boolean withdrawal=f.projectedWithdrawal()&&!f.continuingOffensive();
        int staging=f.continuingOffensive()?cap(f.improvedFrontierTargets(),0,3)*11:0;
        int cashflow=cap(f.annexNetPerCycle(),-30,30);

        List<Ranked> choices=new ArrayList<>();
        int annex=42+cashflow+affordable+cap(f.localIncome(),0,25)+staging+
            (f.ancestralHolding()?30+reclaim/3:0)+opportunity/6+
            (f.continuingOffensive()&&f.victoriousSoldiers()>f.defenderNearbySoldiers()?13:0)
            -occupationRisk-(underfunded?10:0)
            -(withdrawal&&isolated?52:withdrawal?18:0)
            -(unsupported?32:0)
            -(isolated&&!f.continuingOffensive()?10:0)
            -(rivalStrong&&exposed?9:0);
        choices.add(new Ranked(Outcome.ANNEX,annex,
            "incremental net "+f.annexNetPerCycle()+", affordable runway "+runway+
            " cycles, distance "+f.nearestFriendlyBlocks()+
            ", reinforcement ETA "+f.friendlySupportMinutes()+
            "m vs enemy "+f.enemyResponseMinutes()+"m, returning "+withdrawal+
            ", ongoing offensive "+f.continuingOffensive()+
            ", forward targets "+f.improvedFrontierTargets()));

        if(sackAllowed&&(f.availableSackLoot()>0||f.buildingInvestment()>0)){
            int sack=24+cap(f.availableSackLoot()/8,0,45)
                +cap(f.buildingInvestment()/75,0,23)
                +(underfunded?13:0)+(isolated?7:0)
                +(withdrawal?23:0)+(exposed?12:0)
                +opportunity/4-(f.ancestralHolding()?30:0);
            choices.add(new Ranked(Outcome.SACK,sack,
                "real treasury loot "+f.availableSackLoot()+
                ", dismantlable infrastructure "+f.buildingInvestment()+
                ", postwar withdrawal "+withdrawal));
        }

        if(f.razeClaimPermitted()){
            int denial=cap(f.deniedCompanySlots(),0,12)*5
                +cap(f.localIncome()*2/3,0,28)
                +cap(f.deniedGrowthMilli()/200,0,16)
                +cap(f.buildingInvestment()/65,0,32);
            int raze=9+denial+(rivalStrong?13:0)
                +(isolated&&exposed?14:0)+(withdrawal&&isolated?18:0)
                +(f.annexNetPerCycle()<0?8:0)+risk/5
                -(f.availableSackLoot()>150?15:0)
                -(f.ancestralHolding()?55:0);
            choices.add(new Ranked(Outcome.RAZE,raze,
                "deny "+f.deniedCompanySlots()+" deployment slots, "+
                f.localIncome()+" income, "+f.deniedGrowthMilli()+
                " growth milli and "+f.buildingInvestment()+
                " infrastructure; cannot hold "+(withdrawal||exposed)));
        }

        choices.sort(Comparator.comparingInt(Ranked::value).reversed()
            .thenComparingInt(r->r.outcome().ordinal()));
        return List.copyOf(choices);
    }
}
