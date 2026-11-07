package com.bannerclaim;

/** Pure economic authorization. NPC claims need not load their physical towers to
 * develop; however, an idle peacetime regiment must have a real upkeep budget. */
public final class KingdomBootstrapPolicy {
    private KingdomBootstrapPolicy() {}
    public static final int STARTER_INFRASTRUCTURE_COST = 200;
    public static final int CAUTIOUS_DEFICIT_RUNWAY_CYCLES = 12;
    /** The treasury is measured AFTER the proposed regiment's paid purchase. */
    public static boolean canRecruitInPeace(int income, int existingCosts,
            int projectedCosts, int treasuryAfterPurchase, int reserve) {
        if (income < 0 || existingCosts < 0 || projectedCosts < 0
                || treasuryAfterPurchase < 0 || reserve < 0) return false;
        if (income >= projectedCosts) return treasuryAfterPurchase >= reserve;
        // No military budget at all: preserve investment capital, regardless
        // of whether a personality would like more soldiers immediately.
        if (income <= existingCosts) return false;
        long deficit = Math.max(0L, (long)projectedCosts - income);
        long safety = (long)reserve + STARTER_INFRASTRUCTURE_COST
            + deficit * CAUTIOUS_DEFICIT_RUNWAY_CYCLES;
        return treasuryAfterPurchase >= safety;
    }
    /** Physical construction of a registered holding is deferred until loaded.
     * Economic authority is granted by real claim ownership alone. */
    public static boolean canDevelopVirtualHolding(boolean claimed, boolean pendingTower,
                                                     boolean underSiege) {
        return claimed && !underSiege;
    }
    public static boolean canSpawnPhysicalHoldingUnits(boolean claimed, boolean pendingTower) {
        return claimed && !pendingTower;
    }
}
