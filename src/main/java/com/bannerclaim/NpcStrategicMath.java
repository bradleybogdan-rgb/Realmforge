package com.bannerclaim;

import java.util.List;
import java.util.Set;

/** Pure, deterministic strategic calculations; no world/entity access.
 *  The NPC AI invokes these only from its existing scheduled assessments. */
public final class NpcStrategicMath {
    private NpcStrategicMath() {}
    private static final Set<String> SIEGE_WEAPONS=Set.of(
        "cannon", "culverin", "bombard", "great_bombard", "mangonels",
        "trebuchets", "springald", "ribauldequin", "nest_of_bees");

    public static int localDeploymentCap(int holdSize) {
        return Math.max(3,Math.min(12,holdSize));
    }
    public static int fortificationBonus(int holdSize) {
        return 2*(localDeploymentCap(holdSize)-3);
    }
    public static int incomeUpgradeDelta(int nextSize) {
        if(nextSize<4||nextSize>20)throw new IllegalArgumentException("Next holding size must be 4..20");
        return 0; // Claim expansion creates no recurring production.
    }
    public static int upgradeBasePrice(int nextSize) {
        if(nextSize<4||nextSize>20)throw new IllegalArgumentException("Next holding size must be 4..20");
        int rank=Math.min(12,nextSize);
        return 40+10*rank+5*rank*rank;
    }
    public static boolean siegeWeapon(String item) {
        if(item==null||!item.startsWith("hundred_years_war:"))return false;
        return SIEGE_WEAPONS.contains(item.substring("hundred_years_war:".length()));
    }
    public static boolean siegeEngineer(String item) {
        return item!=null&&item.startsWith("hundred_years_war:scroll_")
            &&item.substring("hundred_years_war:scroll_".length()).contains("siege_engineer");
    }
    public static int operationalArtillery(List<String> roster) {
        int weapons=0,engineers=0;
        for(String item:roster){
            if(siegeWeapon(item))weapons++;
            else if(siegeEngineer(item))engineers++;
        }
        return Math.min(weapons,engineers);
    }
    /** Tactical scoring used only during the existing strategic assessment.
     * A nearby undefended former holding can outscore the national campaign's
     * alternative without automatically triggering an attack. */
    public static double localOpportunityScore(long distanceSq,int defenders,int responding,
            int fortification,boolean ancestral,int reclaimPreference,
            int opportunityPreference,int riskPreference,boolean existingCommitment){
        return 47-Math.sqrt(Math.max(0,distanceSq))/26.0-defenders*1.6
            -responding*0.7-fortification*0.8
            +(ancestral?22+reclaimPreference/3.0:0)
            +opportunityPreference/3.0-riskPreference/4.0
            +(existingCommitment?12:0);
    }
    /** Never reduce the underlying 1d20 or any unrelated combat modifier. */
    public static int remainingFortification(int holdSize,int crewedArtillery) {
        return Math.max(0,fortificationBonus(holdSize)-Math.max(0,crewedArtillery));
    }
}
