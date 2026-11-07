package com.bannerclaim;

/** Matching trade estimates, execution, and forecasts. A five-emerald small
 * route pays three emeralds in overhead; a mature route pays at most ten.
 * Setup remains a real 100-emerald investment per kingdom. */
public final class TradeRouteEconomics {
    private TradeRouteEconomics() {}
    public static int maintenance(int gross){
        return Math.max(3,Math.min(10,Math.max(0,gross)/2));
    }
    public static int net(int gross){return Math.max(0,gross-maintenance(gross));}
    public static boolean justifiesSetup(int gross,int setupPrice,int horizonCycles){
        return gross>maintenance(gross)&&setupPrice>0&&horizonCycles>0&&
            (long)net(gross)*horizonCycles>=setupPrice;
    }
}
