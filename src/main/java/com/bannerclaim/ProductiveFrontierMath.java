package com.bannerclaim;

/** A proposed frontier's commercial buildings are NOT immediately built.
 * Require the kingdom to afford the whole planned package and amortize its
 * actual construction + infrastructure cost within a finite horizon.
 */
public final class ProductiveFrontierMath {
    private ProductiveFrontierMath() {}
    public static int paybackCycles(int fullPrice,int recurringNetGain,int growthDelay){
        if(fullPrice<=0||recurringNetGain<=0)return -1;
        return 5+Math.max(0,growthDelay)+(fullPrice+recurringNetGain-1)/recurringNetGain;
    }
    /** Staged construction: finance founding and the first real business now;
     * later specializations are purchased in their own normal development cycles.
     * Full long-term payback still counts ALL planned infrastructure prices. */
    public static boolean stagedJustified(int treasury,int reserve,int openingPrice,
                                          int immediateExtraUpkeep,int operatingNet,
                                          int futureRecurringNet,int fullPayback,int horizon){
        if(openingPrice<=0||operatingNet<immediateExtraUpkeep||futureRecurringNet<=0
            ||fullPayback<0||fullPayback>horizon)return false;
        return (long)treasury>=(long)Math.max(0,reserve)+openingPrice
            +Math.max(0,immediateExtraUpkeep)*6L;
    }
    public static boolean justified(int treasury,int reserve,int fullPrice,
                                    int initialDeficitRunway,int operatingNet,
                                    int recurringNetGain,int paybackCycles,
                                    int horizon){
        return fullPrice>0&&operatingNet>=0&&recurringNetGain>0&&
            (long)treasury>=(long)reserve+fullPrice+Math.max(0,initialDeficitRunway)&&
            paybackCycles>=0&&paybackCycles<=horizon;
    }
}
