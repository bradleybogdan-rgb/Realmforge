package com.bannerclaim;

/**
 * Pure, simulation-independent feudal rules. The production KingdomManager
 * controls actual saved holdings, war, and emerald transactions.
 */
public final class VassalagePolicy {
    private VassalagePolicy() {}

    public static final int BASE_TRIBUTE_PERCENT = 15;
    public static final int MIN_TREASURY_RESERVE = 150;
    public static final long TRIBUTE_CYCLE_TICKS = 36000L;

    /** Final capitals can be targeted only while a real war is active, by
     * an independent invader, against a still-independent last-hold kingdom. */
    public static boolean eligibleCapital(boolean atWar,int holdingCount,
            int targetIndex,boolean invaderSubject,boolean defenderSubject) {
        return atWar && holdingCount==1 && targetIndex==0
            && !invaderSubject && !defenderSubject;
    }

    public record Tribute(int calculated,int transferred,int unpaid,String reason) {}

    /** Deduct real currency once, from positive recurring surplus only. The
     * same amount must be credited to the liege, subject to treasury ceiling. */
    public static Tribute tribute(int realNetSurplus,int subjectTreasury,
            int liegeTreasury,int safetyReserve,int ratePercent) {
        int due=Math.max(0,realNetSurplus)*Math.max(0,Math.min(35,ratePercent))/100;
        int available=Math.max(0,subjectTreasury-Math.max(MIN_TREASURY_RESERVE,safetyReserve));
        int room=Math.max(0,1_000_000-liegeTreasury);
        int transferred=Math.min(due,Math.min(available,room));
        return new Tribute(due,transferred,due-transferred,
            due==0?"NO_SURPLUS":transferred==due?"PAID":
            available==0?"RESERVE_PROTECTED":room==0?"LIEGE_TREASURY_FULL":"PARTIAL");
    }

    /** Deliberately one-hop feudal graph. A would-be overlord that is itself
     * subordinated may not establish a nested hierarchy. */
    public static boolean mayImpose(boolean self,boolean conquerorSubject,
            boolean defenderSubject,boolean defenderFinalCapital) {
        return !self && !conquerorSubject && !defenderSubject && defenderFinalCapital;
    }
}
