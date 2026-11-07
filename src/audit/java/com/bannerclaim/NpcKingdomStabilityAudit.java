package com.bannerclaim;

public final class NpcKingdomStabilityAudit {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        check(NpcKingdomStability.administration(1, 0, 80) == 0, "founding administration");
        check(NpcKingdomStability.administration(10, 50, 577) <= 346, "mature realm cap");
        check(NpcKingdomStability.administration(10, 50, 577) > 0, "administration still meaningful");
        check(NpcKingdomStability.developmentNetGain(100, 135, 5, 12, 13) <= 35,
            "net development must include added administration");
        check(NpcKingdomStability.financialStress(100, 140, 130), "budget forecast triggers early");
        check(!NpcKingdomStability.financialStress(200, 90, 1000), "solvent realm not strained");
        check(NpcKingdomStability.garrisonTarget(50, false, false, false, false,
            0, 0, true, false) == 0, "remote rear demobilizes during crisis");
        check(NpcKingdomStability.garrisonTarget(50, true, false, false, false,
            0, 0, true, false) >= 7, "capital remains protected");
        check(NpcKingdomStability.garrisonTarget(50, false, true, true, false,
            25, 0, true, true) >= 15, "actual threat overrides ordinary cuts");
        check(NpcKingdomStability.garrisonTarget(10, false, true, true, false,
            100, 0, false, true) == 10, "target never exceeds true tier");
        check(NpcKingdomStability.garrisonPurchaseAllowance(1000, 100, 100, 200,
            5, false, 30) == 0, "deficit cannot refill peaceful garrison");
        check(NpcKingdomStability.garrisonPurchaseAllowance(1000, 100, 200, 100,
            5, false, 30) <= 6, "bounded purchases");
        check(NpcKingdomStability.garrisonPurchaseAllowance(100, 100, 200, 100,
            5, false, 30) == 0, "treasury floor protected");
        check(NpcKingdomStability.warReadinessBlocked(100, 1000, 60, 20, -40, false),
            "fatigue peace is not immediately reversible");
        check(!NpcKingdomStability.warReadinessBlocked(1100, 1000, 60, 20, -40, false),
            "recovery eventually ends");
        check(!NpcKingdomStability.warReadinessBlocked(100, 1000, 20, 900, 20, true),
            "real funded homeland emergency exception");
        check(NpcKingdomStability.occupationBlocksSiege(101, 100, 30, 20),
            "organized defenders control recent capture");
        check(!NpcKingdomStability.occupationBlocksSiege(101, 100, 3, 20),
            "weak occupation not invulnerable");
        check(!NpcKingdomStability.occupationBlocksSiege(36101, 100, 30, 20),
            "occupation protection expires");
        check(!NpcKingdomStability.canResumeTerritory(1, false), "disorganized withdrawal ownership");
        check(!NpcKingdomStability.canResumeTerritory(0, true), "retreat ownership");
        check(NpcKingdomStability.canResumeTerritory(0, false), "recovered regiment resumes");
        check(!NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,0,-20,-20),
            "Identical no-objective war allowed on truce expiry");
        check(!NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,10,-20,-20),
            "Local military improvement alone treated as strategic progress");
        check(!NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,0,-20,-10),
            "Field strength improvement alone treated as siege progress");
        check(!NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,9,-20,-10),
            "Too-small siege advantage allowed repeated failed assault");
        check(!NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,10,-20,-11),
            "Too-small field advantage allowed repeated failed assault");
        check(NpcKingdomStability.repeatWarOpeningAllowed(true,false,0,10,-20,-10),
            "Genuine one-company local AND field improvement blocked");
        check(NpcKingdomStability.repeatWarOpeningAllowed(false,false,0,0,-20,-20),
            "Different target prevented by unrelated historic failure");
        check(NpcKingdomStability.repeatWarOpeningAllowed(true,true,0,0,-20,-20),
            "Real new homeland incursion incorrectly prevented defense");
        check(!NpcKingdomStability.reconPurchaseChangesWarReadiness(false,false),
            "Unavailable peacetime campaigns cannot justify paid scouting");
        check(!NpcKingdomStability.reconPurchaseChangesWarReadiness(true,true),
            "Already viable campaigns do not justify paid scouting");
        check(NpcKingdomStability.reconPurchaseChangesWarReadiness(false,true),
            "Scouting that actually unlocks an attack remains available");
        check(!NpcKingdomStability.reconPurchaseChangesWarReadiness(true,false),
            "An intelligence report cannot justify making a viable attack impossible");
        check(NpcKingdomStability.protectRecentOccupationGarrison(6,10,10,true,true,false)==10,
            "Recent wartime holding lost ten paid survivor soldiers to a distance-only rear cut");
        check(NpcKingdomStability.protectRecentOccupationGarrison(6,10,4,true,true,false)==6,
            "Occupation protection must not create missing soldiers");
        check(NpcKingdomStability.protectRecentOccupationGarrison(6,10,10,true,true,true)==6,
            "Real financial distress must allow necessary occupation cuts");
        check(NpcKingdomStability.protectRecentOccupationGarrison(6,10,10,true,false,false)==6,
            "Peacetime occupation cannot trap permanently unaffordable rear garrisons");
        check(NpcKingdomStability.protectRecentOccupationGarrison(6,10,10,false,true,false)==6,
            "Expired occupation must return to the normal strategic garrison target");
        check(NpcKingdomStability.protectRecentOccupationGarrison(14,10,10,true,true,false)==10,
            "Occupation target must honor real capacity");
        check(NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            true,true,true,false,0,false),
            "Solvent wartime occupation must honor the real surviving detachment");
        check(!NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            true,true,true,true,0,false),
            "Unthreatened recent holding cannot ignore genuine treasury stress");
        check(!NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            true,true,false,false,0,false),
            "Long-ended occupation cannot freeze peacetime garrison goals during distant wars");
        check(NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            true,true,false,false,10,true),
            "Actual nearby attackers override rear-policy savings after occupation");
        check(NpcKingdomStability.occupationGarrisonHysteresisThreatened(
            true,false,false,false,0,false),
            "Ordinary uncaptured holding preserves established wartime hysteresis");
        System.out.println("Phase 16.2 stability audit passed: proactive economics, strategic garrisons, failed-war hysteresis and emergency exceptions");
    }
}
