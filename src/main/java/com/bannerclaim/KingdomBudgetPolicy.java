package com.bannerclaim;

/** Unified solvency guard for peacetime NPC investment, austerity and recruitment.
 * All numbers are actual emeralds per 30-minute strategic cycle. */
public final class KingdomBudgetPolicy {
    private KingdomBudgetPolicy() {}
    public static final long GARRISON_REHIRE_CYCLES=12L;
    public static final long DEMOLISHED_BUILDING_REBUILD_CYCLES=20L;
    /** Personalities can decide WHICH affordable capability is valuable, never
     * make a peacetime kingdom unable to finance its existing commitments. */
    public static boolean invest(boolean threatened,int netBefore,int netDelta,
                                 int treasury,int purchase,int reserve) {
        if(treasury<purchase||purchase<0)return false;
        if(threatened)return treasury-purchase>=Math.max(0,reserve);
        int netAfter=netBefore+netDelta;
        if(netDelta<=0){
            // No peacetime upkeep-only buildings before a proven, durable surplus;
            // preserve cash for a real productive building and six-cycle buffer.
            return netBefore>=12&&netAfter>=Math.max(8,
                netBefore-Math.max(4,netBefore/10))
                &&treasury-purchase>=Math.max(0,reserve)+200;
        }
        // Genuine improvement can be funded during recovery, but cannot
        // increase an existing deficit or silently consume its runway.
        int runway=Math.max(0,-netAfter)*6;
        return netAfter>=0||treasury-purchase>=Math.max(0,reserve)+runway;
    }
    /** Never pay to destroy operating cashflow in peace, regardless of the
     * personality score; a besieged realm may finance a specific defense. */
    public static boolean replace(boolean threatened,int netBefore,int netDelta,
                                  int treasury,int purchase,int reserve){
        return invest(threatened,netBefore,netDelta,treasury,purchase,reserve);
    }
    public static boolean garrisonRehire(long now,long lastCut,int net,int treasury,
                                         int reserve,boolean imminent){
        if(imminent)return true;
        return now>=lastCut&&now-lastCut>=GARRISON_REHIRE_CYCLES*36000L
            &&net>=8&&treasury>=Math.max(0,reserve)+200;
    }
    public static boolean rebuildAllowed(long now,long lastDemolition,String previous,String wanted){
        return !previous.equals(wanted)||now>=lastDemolition
            &&now-lastDemolition>=DEMOLISHED_BUILDING_REBUILD_CYCLES*36000L;
    }
    /** Poverty is not proof of a blocked border or reason for −15 relations. */
    public static boolean territorialGrievance(int failedSiteSearches,int fieldCompanies,
                                               int net,int treasury,boolean actualRivalBorder){
        return failedSiteSearches>=3&&actualRivalBorder&&fieldCompanies>=2
            &&net>=0&&treasury>=150;
    }
}
