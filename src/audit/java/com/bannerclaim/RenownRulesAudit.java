package com.bannerclaim;
public final class RenownRulesAudit {
    private static void check(boolean b, String s) { if (!b) throw new AssertionError(s); }
    public static void main(String[] args) {
        check(RenownRules.tier(14).equals("Unknown"), "unknown tier");
        check(RenownRules.tier(90).equals("Living Legend"), "top tier");
        check(RenownRules.liveContribution(30, 0, 3) > RenownRules.liveContribution(30, 400, 3), "decay");
        check(RenownRules.liveContribution(30, 400, 3) > RenownRules.liveContribution(30, 800, 3), "ongoing decay");
        check(RenownRules.constrainedScore(300, 0, 0, 1, 1) == 49, "one feat cannot cause worship");
        check(RenownRules.constrainedScore(300, 0, 0, 3, 1) == 89 || RenownRules.constrainedScore(300, 0, 0, 3, 1) == 69, "two epic feats needed for highest level");
        check(RenownRules.constrainedScore(300, 0, 0, 4, 2) == 100, "truly exceptional achievements can reach max");
        check(RenownRules.constrainedScore(0, 300, 0, 4, 2) <= RenownRules.MAX_FOREIGN_RENOWN, "rumors alone cannot max every region");
        check(RenownRules.constrainedScore(0, 0, 300, 4, 2) <= RenownRules.MAX_LEGACY_ECHO, "historical fame is a trace");
        check(RenownRules.repeatedFeatPoints(30, 2) < RenownRules.repeatedFeatPoints(30, 1), "repeats diminish");
        check(RenownRules.title("Frost Titan", 3, 2).contains("Frost Titan"), "modded entity name preserved");
        check(RenownRules.delay("dragon", "eastfold", 3) < 20, "epic news travels faster");
        System.out.println("RenownRulesAudit passed");
    }
}
