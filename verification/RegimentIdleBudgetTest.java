package com.bannerclaim;

public final class RegimentIdleBudgetTest {
    private static void check(boolean cond,String reason){if(!cond)throw new AssertionError(reason);}
    public static void main(String[] args){
        final int period=10, soldiers=50;
        int total=0,checks=0;
        for(int phase=0;phase<period;phase++){
            int polled=0;
            for(long tick=0;tick<10000;tick++){
                if(RegimentIdleBudget.shouldPoll(tick,period,phase)){
                    polled++;checks++;
                }
                total++;
            }
            check(polled==1000,"poll interval not 2 Hz for phase "+phase);
        }
        check(total==100000 && checks==10000,"incorrect stationary budget");
        check(RegimentIdleBudget.settled(true,.20,.45,3,3),"correctly settled regiment must qualify");
        check(!RegimentIdleBudget.settled(true,.50,.45,3,3),"drift not detected");
        check(!RegimentIdleBudget.settled(false,.02,.45,3,3),"native threat/unloaded condition ignored");
        check(!RegimentIdleBudget.settled(true,.02,.45,2,3),"premature sleep");
        System.out.println("PASS: 10 phases, 100000 stationary tick samples, 90% skipped, 0.45-block alignment and three-frame gate; 50 soldiers save 45 checks per tick on average");
    }
}
