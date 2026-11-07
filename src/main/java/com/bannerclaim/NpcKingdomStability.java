package com.bannerclaim;

/** Phase 16.2 economic and military safety policy. Pure Java so the policy can
 * be audited without loading NeoForge, Minecraft registries or a world. */
final class NpcKingdomStability {
    static final long ECONOMIC_CYCLE = 36_000L;
    private NpcKingdomStability() {}

    /** Administration is a real progressive cost, but cannot consume virtually
     * all production before the kingdom can support even a modest defense. */
    static int administration(int holdings, int development, int income) {
        if (holdings <= 1 && development <= 3) return 0;
        double footprint = Math.pow(Math.max(0, holdings - 1), 1.50) * 8.0
            + Math.pow(Math.max(0, development - 3), 1.33) * 3.3;
        return Math.max(0, Math.min((int)Math.floor(Math.max(0, income) * 0.60),
            (int)Math.round(footprint)));
    }

    /** An upgrade's gross production must exceed its marginal administration.
     * Evaluations use prospective inputs, never mutate the saved holding. */
    static int developmentNetGain(int oldIncome, int newIncome,
                                  int holdings, int oldDevelopment, int newDevelopment) {
        return newIncome - oldIncome
            - (administration(holdings, newDevelopment, newIncome)
                - administration(holdings, oldDevelopment, oldIncome));
    }

    static boolean financialStress(int income, int expenses, int treasury) {
        int deficit = Math.max(0, expenses - income);
        return deficit > 0 && treasury < Math.max(360, deficit * 8)
            || treasury < Math.max(180, Math.min(500, expenses * 2));
    }

    /** Threats and strategic geography drive the desired *number of soldiers*,
     * never the amount of capacity that happens to have been purchased. */
    static int garrisonTarget(int capacity, boolean capital, boolean frontier,
            boolean foreignBorder, boolean newlyCaptured, int incomingEnemies,
            int nearbyFieldDefenders, boolean strained, boolean war) {
        int cap = Math.max(0, capacity);
        int target = capital ? 12 : frontier ? 10 : foreignBorder ? 6 : 3;
        if (war && frontier) target += 4;
        if (newlyCaptured) target = Math.max(target, 5);
        if (incomingEnemies > 0) {
            target = Math.max(target, Math.min(50, incomingEnemies + 4
                - Math.max(0, nearbyFieldDefenders / 2)));
        } else if (strained && !newlyCaptured) {
            target = capital ? Math.max(7, target / 2)
                : frontier ? Math.max(5, target / 2)
                : foreignBorder ? 3 : 0;
        }
        if (strained && incomingEnemies > 0)
            target = Math.max(Math.min(target, 8), Math.min(50, incomingEnemies / 2 + 3));
        return Math.max(0, Math.min(cap, target));
    }

    /** A wartime conquest commits REAL surviving roster soldiers to occupation.
     * Do not immediately dismiss those soldiers just because the new fort is
     * slightly outside a static frontier-radius threshold. Genuine fiscal stress
     * still permits cuts; this grants no free soldiers or combat invulnerability.
     * Normal strategic garrison policies resume after the occupation window. */
    static int protectRecentOccupationGarrison(int desired, int capacity, int stationed,
            boolean recentlyCaptured, boolean atWar, boolean financialStress) {
        int cap=Math.max(0, capacity);
        int target=Math.max(0,Math.min(cap,desired));
        if (!recentlyCaptured || !atWar || financialStress) return target;
        return Math.max(target, Math.min(cap, Math.min(10, Math.max(0, stationed))));
    }

    /** Keep pre-existing wartime hysteresis for ordinary holdings, but an
     * occupation detachment must not be frozen forever at its initial target.
     * Once the existing three-cycle occupation expires, peaceful rear reviews
     * can resume even if a distant war is still ongoing. Genuine nearby threats
     * always override savings. Financial distress may review earlier. */
    static boolean occupationGarrisonHysteresisThreatened(boolean atWar,
            boolean hasBeenCaptured, boolean recentOccupation, boolean strained,
            int localAttackers, boolean imminent) {
        if(imminent||localAttackers>0)return true;
        if(hasBeenCaptured&&(!recentOccupation||strained))return false;
        return atWar;
    }

    /** No cyclical repurchase in structurally negative economies. A real siege
     * emergency may spend reserves only when several cycles remain affordable. */
    static int garrisonPurchaseAllowance(int treasury, int reserve, int income,
            int recurringExpenses, int unitPrice, boolean imminent, int availableNeed) {
        if (unitPrice <= 0 || availableNeed <= 0) return 0;
        int net = income - recurringExpenses;
        // Peaceful recruitment must be payable from the recurring surplus,
        // not by slowly emptying the productive-investment reserve.
        if (net < unitPrice && !imminent) return 0;
        int runwayReserve = Math.max(0, -net) * (imminent ? 3 : 6);
        int protectedCash = Math.max(reserve, Math.min(1500, recurringExpenses * (imminent ? 1 : 2)));
        int cash = Math.max(0, treasury - protectedCash - runwayReserve);
        int maximum = imminent ? 10 : 6;
        if (net > 0 && !imminent) maximum = Math.min(maximum, Math.max(1, net * 3 / unitPrice));
        return Math.min(availableNeed, Math.min(maximum, cash / unitPrice));
    }

    /** Fatigue-peace protects the same bilateral pair long after its base truce
     * expires; an actual immediate homeland threat can justify an exception. */
    static boolean warReadinessBlocked(long now, long recoveryUntil,
            int weariness, int treasury, int recurringNet, boolean immediateHomelandThreat) {
        if (now >= recoveryUntil) return false;
        if (immediateHomelandThreat && weariness < 75 && treasury >= 400 && recurringNet >= 0)
            return false;
        return true;
    }

    /** A failed siege must not be relaunched simply because a short truce ended.
     * Same-target reopening needs a genuine one-company improvement in BOTH
     * local siege margin and wider field balance. New objectives and fresh
     * homeland incursions remain actionable; no artificial force is granted. */
    static boolean repeatWarOpeningAllowed(boolean sameTarget, boolean newHomelandIncursion,
            int earlierLocalMargin, int newLocalMargin,
            int earlierFieldMargin, int newFieldMargin) {
        if (!sameTarget || newHomelandIncursion) return true;
        return (long)newLocalMargin - earlierLocalMargin >= 10L
            && (long)newFieldMargin - earlierFieldMargin >= 10L;
    }

    /** In peacetime the only simulated value of the 100-emerald report is
     * lowering campaign uncertainty. Buy it solely if it flips an actually
     * legal opening from blocked to launchable; information is not a buff. */
    static boolean reconPurchaseChangesWarReadiness(boolean readyWithoutRecon,
            boolean readyWithRecon) {
        return !readyWithoutRecon && readyWithRecon;
    }

    /** Newly occupied territory is not magically invulnerable. Only organized
     * defenders actually controlling the approach interrupt renewed sieges. */
    static boolean occupationBlocksSiege(long now, long capturedAt,
            int organizedDefenders, int attackingFieldStrength) {
        return capturedAt >= 0 && now >= capturedAt && now - capturedAt < ECONOMIC_CYCLE
            && organizedDefenders > 0 && organizedDefenders >= attackingFieldStrength;
    }

    /** Disorganization is authoritative until actual recovery, independent of
     * an ordinary short tactical withdrawal timer. */
    static boolean canResumeTerritory(int disorganizedStacks, boolean battlefieldRetreating) {
        return disorganizedStacks <= 0 && !battlefieldRetreating;
    }
}
