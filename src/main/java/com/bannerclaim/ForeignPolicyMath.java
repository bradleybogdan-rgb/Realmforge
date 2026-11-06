package com.bannerclaim;

import java.util.*;

/** Pure, deterministic strategic valuation. No Minecraft dependencies, world scans or dice modifiers.
 * These are priorities only: an action still has to create measurable value and be affordable. */
final class ForeignPolicyMath {
    private ForeignPolicyMath(){}
    enum Focus { ECONOMIC_DEVELOPMENT, FRONTIER_SECURITY, MILITARY_PREPARATION,
        DIPLOMATIC_OUTREACH, FOREIGN_INTRIGUE, TERRITORIAL_EXPANSION }
    /** Actual tariff debit from the other partner's gross route payout.
     * Applying the same helper to charging and dashboard estimates avoids drift. */
    static int tariffTransfer(int grossPartnerProfit){return Math.max(1,grossPartnerProfit*2/5);}
    static boolean canFund(int treasury,int reserve,int setup,int firstUpkeep){
        return treasury>=reserve+setup+firstUpkeep;
    }
    record Situation(int treasury, int operatingNet, int army, int armyGoal,
                     int exposedBorders, int neighbors, int friendly, int hostile,
                     int viableTrade, int blockedExpansion, int expansionPressure) {}
    record Assessment(Focus chosen, Map<Focus,Integer> scores, String reason) {}
    static int preference(String personality,String primary,String secondary,Focus focus){
        int score=0;
        score+=switch(personality){
            case "mercantile" -> focus==Focus.ECONOMIC_DEVELOPMENT?110:focus==Focus.DIPLOMATIC_OUTREACH?65:0;
            case "diplomatic" -> focus==Focus.DIPLOMATIC_OUTREACH?125:focus==Focus.ECONOMIC_DEVELOPMENT?35:0;
            case "militarist" -> focus==Focus.MILITARY_PREPARATION?130:focus==Focus.FRONTIER_SECURITY?65:0;
            case "expansionist" -> focus==Focus.TERRITORIAL_EXPANSION?115:focus==Focus.MILITARY_PREPARATION?80:0;
            case "aggressive", "vengeful" -> focus==Focus.MILITARY_PREPARATION?95:focus==Focus.FOREIGN_INTRIGUE?60:0;
            case "opportunistic", "treacherous" -> focus==Focus.FOREIGN_INTRIGUE?125:focus==Focus.TERRITORIAL_EXPANSION?50:0;
            case "protective", "cautious" -> focus==Focus.FRONTIER_SECURITY?130:focus==Focus.DIPLOMATIC_OUTREACH?40:0;
            case "isolationist" -> focus==Focus.FRONTIER_SECURITY?100:focus==Focus.ECONOMIC_DEVELOPMENT?65:0;
            case "frugal", "patient" -> focus==Focus.ECONOMIC_DEVELOPMENT?135:focus==Focus.FRONTIER_SECURITY?30:0;
            case "ambitious" -> focus==Focus.TERRITORIAL_EXPANSION?90:focus==Focus.FOREIGN_INTRIGUE?55:0;
            case "stubborn" -> focus==Focus.FRONTIER_SECURITY?65:focus==Focus.MILITARY_PREPARATION?45:0;
            default -> 0;
        };
        score+=switch(primary){
            case "merchant_republic", "free_cities_league" -> focus==Focus.ECONOMIC_DEVELOPMENT?75:focus==Focus.DIPLOMATIC_OUTREACH?75:0;
            case "military_dictatorship", "militant_order", "warrior_confederacy" -> focus==Focus.MILITARY_PREPARATION?80:0;
            case "expansionist_empire", "imperial_dominion" -> focus==Focus.TERRITORIAL_EXPANSION?90:0;
            case "feudal_monarchy", "isolationist_realm" -> focus==Focus.FRONTIER_SECURITY?85:0;
            case "aristocratic_oligarchy" -> focus==Focus.ECONOMIC_DEVELOPMENT?55:0;
            case "theocracy" -> focus==Focus.DIPLOMATIC_OUTREACH?50:0;
            case "tribal_coalition" -> focus==Focus.MILITARY_PREPARATION?55:0;
            default -> 0;
        };
        score+=switch(secondary){
            case "merchant_princes", "free_traders", "imperial_bureaucrats" -> focus==Focus.ECONOMIC_DEVELOPMENT?65:focus==Focus.DIPLOMATIC_OUTREACH?35:0;
            case "diplomats" -> focus==Focus.DIPLOMATIC_OUTREACH?90:0;
            case "shadow_court", "marauders", "oathbreakers" -> focus==Focus.FOREIGN_INTRIGUE?85:0;
            case "stonewardens", "frontier_clans", "isolationists" -> focus==Focus.FRONTIER_SECURITY?90:0;
            case "conquerors", "warlords", "iron_legion", "zealots" -> focus==Focus.MILITARY_PREPARATION?75:0;
            case "nomads" -> focus==Focus.TERRITORIAL_EXPANSION?65:0;
            case "necromancers" -> focus==Focus.FOREIGN_INTRIGUE?50:0;
            default -> 0;
        };
        return score;
    }
    static Assessment assess(Situation s,String personality,String primary,String secondary,Focus current){
        EnumMap<Focus,Integer> scores=new EnumMap<>(Focus.class);
        for(Focus f:Focus.values()){
            int score=preference(personality,primary,secondary,f);
            score+=switch(f){
                case ECONOMIC_DEVELOPMENT -> Math.min(130,Math.max(0,-s.operatingNet)*2)
                    +(s.treasury<1200?65:0)+(s.treasury>7000?-30:0)
                    +(s.treasury<600&&s.operatingNet<0?150:0);
                case FRONTIER_SECURITY -> Math.min(120,s.exposedBorders*40)+Math.min(35,s.hostile*14);
                case MILITARY_PREPARATION -> Math.min(120,Math.max(0,s.armyGoal-s.army)*24)
                    +Math.min(55,s.hostile*24);
                case DIPLOMATIC_OUTREACH -> Math.min(110,s.viableTrade*40)
                    +Math.min(65,s.neighbors*12)+(s.friendly>0?15:0);
                case FOREIGN_INTRIGUE -> Math.min(120,s.hostile*55)
                    +(s.treasury>2000?35:0);
                case TERRITORIAL_EXPANSION -> Math.min(90,s.expansionPressure)
                    +(s.blockedExpansion>3?-120:s.blockedExpansion>0?-35:40);
            };
            // A focus is never a spending mandate. These soften priorities in poor conditions.
            if(s.treasury<600&&(f==Focus.FOREIGN_INTRIGUE||f==Focus.MILITARY_PREPARATION))score-=150;
            if(s.hostile==0&&f==Focus.FOREIGN_INTRIGUE)score-=300;
            if(s.neighbors==0&&s.viableTrade==0&&s.friendly==0&&s.hostile==0&&
                f==Focus.DIPLOMATIC_OUTREACH)score-=300;
            if(s.exposedBorders==0&&f==Focus.FRONTIER_SECURITY)score-=60;
            scores.put(f,score);
        }
        Focus best=Focus.ECONOMIC_DEVELOPMENT;
        for(Focus f:Focus.values())if(scores.get(f)>scores.get(best))best=f;
        if(current!=null&&scores.get(current)>=scores.get(best)-20)best=current; // no cheap policy thrashing
        return new Assessment(best,Collections.unmodifiableMap(scores),
            "valued at "+scores.get(best)+" priority points from treasury, military readiness, neighbours and identity preferences");
    }
}
