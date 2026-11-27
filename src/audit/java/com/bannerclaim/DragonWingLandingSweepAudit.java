package com.bannerclaim;

import com.bannerclaim.ascendancy.ability.DragonWingPhysics;

/**
 * Reproducible, simplified landing-timing model for the controlled-glide integration.
 * This is NOT Minecraft collision, gravity, fall-damage or in-world validation.
 * The model applies helper-returned motion on helper ticks and a fixed -0.08 gravity
 * step only on ticks where the runtime gate would skip the helper.
 */
public final class DragonWingLandingSweepAudit {
    private static long assertions;
    private static int landings, stabilizingTicks, modeledOverThreeBlocks;
    private static double maximumFallBeforeReset;
    private static int maximumCaseHeight;
    private static double maximumCaseInitialVelocity;
    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message + " (#" + assertions + ")");
    }
    public static void main(String[] args) {
        double[] initialSpeeds = {-.16,-.25,-.35,-.5,-.7,-.9,-1.1,-1.4};
        double[] pitches = {0,-.5,-1};
        for (int height=1;height<=12;height++) for (double initialVy:initialSpeeds)
                for (double pitch:pitches) for (int direction=0;direction<2;direction++) {
            double y=height, vy=initialVy, vx=direction==0?.15:-.15, vz=0, fall=0;
            int opened=0,tick=0; boolean reset=false;
            while(y>0 && tick<200) {
                tick++;
                if(vy<-.14) {
                    opened=Math.min(8,opened+1);
                    var result=DragonWingPhysics.advanceDeployed(true,true,false,opened,
                        vx,vy,vz,direction==0?1:0,pitch,direction==1?1:0);
                    vx=result.motion().x();vy=result.motion().y();vz=result.motion().z();
                    if(result.stabilized()){fall=0;reset=true;stabilizingTicks++;}
                } else {vy-=.08;vx*=.98;vz*=.98;}
                y+=vy;
                if(y<=0) {
                    landings++;
                    if(!reset && fall>3) {
                        modeledOverThreeBlocks++;
                        if(fall>maximumFallBeforeReset) {
                            maximumFallBeforeReset=fall;maximumCaseHeight=height;maximumCaseInitialVelocity=initialVy;
                        }
                    }
                } else fall+=Math.max(0,-vy);
            }
            check(tick<200,"scenario terminates");
        }
        check(landings==576,"all 576 modeled scenarios land");
        // Expected model baseline; this finding is not a safety assertion.
        check(modeledOverThreeBlocks==48,"baseline reproduces 48 modeled >3-block falls before reset");
        check(Math.abs(maximumFallBeforeReset-7.79953146438457)<1e-9,
            "baseline maximum pre-reset fall-distance metric");
        check(maximumCaseHeight==8 && maximumCaseInitialVelocity==-1.4,
            "baseline maximum-case coordinates");
        System.out.println("Simplified landing sweep: "+assertions+" assertions, "+landings+" landings, "+
            stabilizingTicks+" modeled stabilization ticks, "+modeledOverThreeBlocks+
            " cases >3 blocks before reset; max "+maximumFallBeforeReset+" at height "+
            maximumCaseHeight+", initial vy "+maximumCaseInitialVelocity);
    }
}
