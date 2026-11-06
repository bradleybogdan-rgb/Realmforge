package com.bannerclaim;

/** Save-safe, cash-conserving response to repeated peaceful economic stagnation.
 * This policy grants no emeralds, growth, soldiers or construction.
 */
public final class EconomicRecoveryPolicy {
    public static final int STALLED_CYCLES = 12;
    public static final int PRODUCTIVE_RESERVE = 20;
    public static final int RECOVERY_NET_TARGET = 6;
    private static final int FIRST_PRODUCTIVE_BUILD = 200;
    private EconomicRecoveryPolicy() {}

    /** Only count consecutive safe cycles with no money available for a normal
     * productive starter building AND its ordinary reserve. A positive net
     * naturally restores spending power; a war interrupts the austerity plan. */
    public static int nextStalledCycles(int previous,boolean safe,int net,
                                        int treasury,int ordinaryReserve) {
        if (!safe || net >= RECOVERY_NET_TARGET || treasury >= Math.max(0,ordinaryReserve)+FIRST_PRODUCTIVE_BUILD)
            return 0;
        return Math.min(STALLED_CYCLES,Math.max(0,previous)+1);
    }
    public static boolean recoveryActive(int cycles,boolean safe,int net,
                                         int treasury,int ordinaryReserve) {
        return safe&&cycles>=STALLED_CYCLES&&net<RECOVERY_NET_TARGET
            &&treasury<Math.max(0,ordinaryReserve)+FIRST_PRODUCTIVE_BUILD;
    }
    /** Reduce the reserve ONLY for a real positive-net, affordable productive
     * infrastructure project during a prolonged peaceful deadlock. The
     * construction price itself remains due in full. */
    public static int investmentReserve(int ordinaryReserve,boolean recovery,
                                        int marginalNet,int projectPrice,
                                        boolean producesIncome) {
        if(recovery&&producesIncome&&marginalNet>0&&projectPrice<=880)
            return Math.min(Math.max(0,ordinaryReserve),PRODUCTIVE_RESERVE);
        return Math.max(0,ordinaryReserve);
    }
}
