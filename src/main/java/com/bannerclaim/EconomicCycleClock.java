package com.bannerclaim;

/** Pure, deterministic scheduling policy for NPC economy and construction.
 *  Time is Realmforge virtual game ticks; chunk loads and wall clocks do
 *  not participate in deciding when a holding is complete. */
final class EconomicCycleClock {
    static final long CYCLE_TICKS=HoldingConstructionMath.CYCLE_TICKS;
    static final long MOVEMENT_TICKS=200L;
    private EconomicCycleClock(){}

    static long firstDue(long now){
        return Math.floorDiv(now,CYCLE_TICKS)*CYCLE_TICKS+CYCLE_TICKS;
    }
    static long advance(long now){return now+CYCLE_TICKS;}
    static long afterCycle(long processedAt){return processedAt+CYCLE_TICKS;}
    static boolean isDue(long now,long nextDue){return now>=nextDue;}
    static long ceilMovementTick(long now){
        long remainder=Math.floorMod(now,MOVEMENT_TICKS);
        return remainder==0?now:now+(MOVEMENT_TICKS-remainder);
    }
}
