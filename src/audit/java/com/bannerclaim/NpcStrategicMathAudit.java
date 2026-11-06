package com.bannerclaim;

import java.util.List;

/** Standalone assertions: javac NpcStrategicMath.java NpcStrategicMathAudit.java && java ...
 *  No Minecraft/Gradle dependencies; never runs on the game server. */
public final class NpcStrategicMathAudit {
    private static void equal(int expected,int actual,String message){
        if(expected!=actual)throw new AssertionError(message+": expected "+expected+", got "+actual);
    }
    public static void main(String[] args){
        int previousPrice=0,previousIncome=0;
        for(int size=3;size<=12;size++){
            equal(size,NpcStrategicMath.localDeploymentCap(size),"deployment/cap tier "+size);
            equal(2*(size-3),NpcStrategicMath.fortificationBonus(size),"fortification tier "+size);
            if(size>=4){
                int price=NpcStrategicMath.upgradeBasePrice(size);
                int income=NpcStrategicMath.incomeUpgradeDelta(size);
                if(price<=previousPrice||income<=previousIncome)
                    throw new AssertionError("Upgrade must increase cost and income");
                previousPrice=price;previousIncome=income;
            }
        }
        equal(2,NpcStrategicMath.operationalArtillery(List.of(
            "hundred_years_war:cannon","hundred_years_war:scroll_siege_engineer_2",
            "hundred_years_war:trebuchets","hundred_years_war:scroll_siege_engineer")),"crewed artillery");
        equal(1,NpcStrategicMath.operationalArtillery(List.of(
            "hundred_years_war:cannon","hundred_years_war:cannon",
            "hundred_years_war:scroll_siege_engineer")),"uncrewed cannon inert");
        equal(0,NpcStrategicMath.operationalArtillery(List.of(
            "hundred_years_war:siege_tower","hundred_years_war:scroll_siege_engineer")),"siege tower excluded");
        equal(13,NpcStrategicMath.remainingFortification(12,5),"12x12 artillery suppression");
        equal(0,NpcStrategicMath.remainingFortification(12,50),"suppression never below zero");
        equal(0,NpcStrategicMath.remainingFortification(3,2),"3x3 has no fortification");
        if(NpcStrategicMath.localOpportunityScore(200L*200,0,0,0,true,0,0,0,false)<=25)
            throw new AssertionError("Nearby undefended ancestral holding should be a viable opportunity");
        if(NpcStrategicMath.localOpportunityScore(640L*640,30,30,18,false,0,0,0,false)>=25)
            throw new AssertionError("Strong defended fortress should not be an easy opportunity");
        System.out.println("NPC strategy math audit passed: 10 holding tiers, pricing, income, artillery crews, fortification floor and tactical scoring");
    }
}
