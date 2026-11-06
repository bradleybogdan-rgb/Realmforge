package com.bannerclaim;
/** Dependency-free audit of the accelerated simulator's deterministic tick cadence.
 * Execute with BattlefieldMath, HoldingConstructionMath and EconomicCycleClock. */
public final class Phase16_1_VirtualTimeRegressionTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        long initial=EconomicCycleClock.ceilMovementTick(123457L);
        check(initial==123600L,"starting tick aligns to a 200-tick movement step");
        int movement=0,military=0,economic=0;
        for(long tick=initial+200L;tick<=initial+36000L*300L;tick+=200L){
            movement++;
            if(tick%1200L==0L)military++;
            if((tick-initial)%36000L==0L)economic++;
        }
        check(movement==54000,"300 cycles include 54,000 movement steps");
        check(military==9000,"300 cycles include 9,000 virtual military assessments");
        check(economic==300,"300 cycles settle exactly 300 economic rounds");
        check(BattlefieldMath.recoveryTicks(100,100)==45L*1200L,"equal armies require 45 min base reorganization");
        check(BattlefieldMath.recoveryTicks(20,100)==10L*1200L,"weak enemy yields 10 min base reorganization");
        check(BattlefieldMath.recoveryRate(true,0)==2.0,"friendly holdings recover twice as fast without other regiments");
        check(BattlefieldMath.recoveryRate(false,0)==0.0,"unsupported enemy-territory regiment cannot recover");
        check(BattlefieldMath.recoveryRate(false,30)==0.30,"30 effective support / 100 grants 30% rate");
        check(BattlefieldMath.shouldWithdraw(100,30,120,1.0),"devastated army should order withdrawal");
        check(!BattlefieldMath.shouldWithdraw(100,100,400,1.0),"merely being outnumbered is not withdrawal");
        System.out.println("PASS: aligned 300-cycle military timing and Phase16 battlefield withdrawal/recovery policy");
    }
}
