package com.bannerclaim;

/** Standalone pure-Java tests for manual, normal and accelerated construction time.
 * Run via javac -d build/tests src/.../HoldingConstructionMath.java
 * src/.../EconomicCycleClock.java tools/EconomicCycleClockTest.java
 * && java -cp build/tests com.bannerclaim.EconomicCycleClockTest */
public final class EconomicCycleClockTest {
    private static void check(boolean condition,String description){
        if(!condition)throw new AssertionError(description);
    }
    public static void main(String[] args){
        final long cycle=HoldingConstructionMath.CYCLE_TICKS;
        check(cycle==36000L,"Cycle duration unchanged");
        check(EconomicCycleClock.firstDue(0)==cycle,"First natural cycle");
        check(EconomicCycleClock.firstDue(36123)==2*cycle,"Old worlds scheduled to next boundary");
        check(EconomicCycleClock.firstDue(-1)==0,"Negative-offset migration schedule");
        check(EconomicCycleClock.ceilMovementTick(36001)==36200,"Fast-forward doesn't regress time");
        check(EconomicCycleClock.ceilMovementTick(36200)==36200,"Exact 200-tick boundary");

        // An admin step must actually advance virtual time. The previous code
        // ran economic actions only and left the construction stage unchanged.
        long started=12765L, now=started, ready=started+HoldingConstructionMath.constructionDuration();
        long scheduled=EconomicCycleClock.firstDue(now);
        for(int step=1;step<=3;step++){
            now=EconomicCycleClock.advance(now);
            scheduled=EconomicCycleClock.afterCycle(now);
            check(now==started+step*cycle,"Manual clock advances one full cycle");
            check(scheduled-now==cycle,"No immediate second automatic cycle");
            check(HoldingConstructionMath.visualStage(now,started,ready)==
                (step==3?16:(step==1?5:10)),"Correct visual stage after admin step "+step);
            check(HoldingConstructionMath.cycleCompleted(now,ready)==(step==3),
                "Completion exactly after three admin steps");
        }
        check(HoldingConstructionMath.progress(started+cycle/2,started,ready)>0,
            "Continuous virtual progress even before first economic boundary");
        check(!EconomicCycleClock.isDue(now+cycle-1,scheduled),"No premature natural economic cycle");
        check(EconomicCycleClock.isDue(now+cycle,scheduled),"Natural economy resumes in one cycle");

        // Fast-forward starts at a movement boundary, progresses virtual time,
        // and recognizes cycle due dates without touching real world chunks.
        long start=EconomicCycleClock.ceilMovementTick(78123);
        long due=EconomicCycleClock.firstDue(78123);
        int processed=0;
        for(long time=start+200;time<=start+3*cycle;time+=200){
            if(EconomicCycleClock.isDue(time,due)){
                processed++;
                due=EconomicCycleClock.afterCycle(due);
            }
        }
        check(processed==3,"Three scheduled economic events across three simulated cycles");
        check(HoldingConstructionMath.cycleCompleted(start+3*cycle,start+3*cycle),
            "Fast-forward completes an independent three-cycle project");
        long veryNearBoundary=EconomicCycleClock.ceilMovementTick(35999L);
        long acceleratedDue=EconomicCycleClock.afterCycle(veryNearBoundary);
        int exactCycles=0;
        for(long time=veryNearBoundary+200;time<=veryNearBoundary+3*cycle;time+=200){
            if(EconomicCycleClock.isDue(time,acceleratedDue)){
                exactCycles++;
                acceleratedDue=EconomicCycleClock.afterCycle(acceleratedDue);
            }
        }
        check(exactCycles==3,"Near-boundary fast-forward executes exactly requested economic cycles");
        check(acceleratedDue==veryNearBoundary+4*cycle,"Next natural review not duplicated");
        System.out.println("PASS: economic schedule, virtual construction progress, 3-cycle completion and no duplicate natural cycles");
    }
}
