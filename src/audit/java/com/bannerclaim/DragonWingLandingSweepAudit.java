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
        // Second sweep models the actual airborne mode-1 activation impulse (+0.16),
        // the counter's eight-tick precharge, and a range of already-accumulated fallDistance.
        int launchLandings=0, launchResetsBeforeLanding=0, launchLandingsWithoutReset=0;
        double maxLaunchFallBeforeReset=0, maxLaunchResetHeight=0;
        int maxLaunchHeight=0, maxLaunchTick=0, maxLaunchDirection=-1;
        double maxLaunchInitialFall=0, maxLaunchPitch=0, maxLaunchVelocity=0;
        double[] priorFall={0,1,2,3,4,5,6,8};
        for (int height=1;height<=12;height++) for (double initialFall:priorFall)
                for (double pitch:pitches) for (int direction=0;direction<2;direction++) {
            double y=height, vy=.16, vx=direction==0?.15:-.15, vz=0, fall=initialFall;
            int opened=0,tick=0; boolean reset=false;
            while(y>0 && tick<200) {
                tick++;
                opened=Math.min(8,opened+1);
                if(vy<-.14) {
                    var result=DragonWingPhysics.advanceDeployed(true,true,false,opened,
                        vx,vy,vz,direction==0?1:0,pitch,direction==1?1:0);
                    vx=result.motion().x();vy=result.motion().y();vz=result.motion().z();
                    if(result.stabilized()) {
                        if(!reset) {
                            reset=true; launchResetsBeforeLanding++;
                            if(fall>maxLaunchFallBeforeReset) {
                                maxLaunchFallBeforeReset=fall;maxLaunchHeight=height;
                                maxLaunchInitialFall=initialFall;maxLaunchPitch=pitch;
                                maxLaunchDirection=direction;maxLaunchTick=tick;
                                maxLaunchResetHeight=y;maxLaunchVelocity=vy;
                            }
                        }
                        fall=0;
                    }
                } else {vy-=.08;vx*=.98;vz*=.98;}
                y+=vy;
                if(y<=0) {
                    launchLandings++;
                    if(!reset) launchLandingsWithoutReset++;
                } else fall+=Math.max(0,-vy);
            }
            check(tick<200,"launch scenario terminates");
        }
        check(launchLandings==576,"all 576 activation-impulse scenarios land");
        check(launchResetsBeforeLanding==576,"all activation-impulse scenarios reset before modeled landing");
        check(launchLandingsWithoutReset==0,"no activation-impulse scenario lands before modeled reset");
        check(Math.abs(maxLaunchFallBeforeReset-8.763500061035158)<1e-9,
            "launch-sweep maximum pre-reset fallDistance metric");
        check(maxLaunchHeight==1 && maxLaunchInitialFall==8 && maxLaunchPitch==-1
                && maxLaunchDirection==0 && maxLaunchTick==8,
            "launch-sweep maximum-case coordinates");
        check(Math.abs(maxLaunchResetHeight-.31649993896484374)<1e-9
                && Math.abs(maxLaunchVelocity-(-.18590638732910159))<1e-9,
            "launch-sweep maximum case height/velocity at reset");
        // Expected model baselines; neither is a Minecraft safety assertion.
        check(landings==576,"all 576 modeled scenarios land");
        // Expected model baseline; this finding is not a safety assertion.
        check(modeledOverThreeBlocks==48,"baseline reproduces 48 modeled >3-block falls before reset");
        check(Math.abs(maximumFallBeforeReset-7.79953146438457)<1e-9,
            "baseline maximum pre-reset fall-distance metric");
        check(maximumCaseHeight==8 && maximumCaseInitialVelocity==-1.4,
            "baseline maximum-case coordinates");
        activationWindowSweep();
        System.out.println("Simplified landing sweep: "+assertions+" assertions, "+landings+" fall-only landings, "+
            stabilizingTicks+" fall-only stabilization ticks, "+modeledOverThreeBlocks+
            " fall-only cases >3 blocks before reset; max "+maximumFallBeforeReset+" at height "+
            maximumCaseHeight+", initial vy "+maximumCaseInitialVelocity+"; activation-impulse sweep "+
            launchLandings+" landings, "+launchResetsBeforeLanding+" resets before landing, "+
            launchLandingsWithoutReset+" without reset, max pre-reset metric "+maxLaunchFallBeforeReset+
            " at height "+maxLaunchHeight+", prior fallDistance "+maxLaunchInitialFall+", pitch "+
            maxLaunchPitch+", tick "+maxLaunchTick+", reset height "+maxLaunchResetHeight+", velocity "+
            maxLaunchVelocity);
    }
    /**
     * Adversarial activation-window model: mode-1 activation overwrites vertical
     * motion with the grounded/airborne impulse, then models the eight-tick open
     * counter, shift-dive branch, look/pitch variants and fall-distance reset.
     * This is a bounded mathematical model, not Minecraft movement/collision.
     */
    private static void activationWindowSweep() {
        int scenarios=0, landings=0, resetsBeforeLanding=0, landingsWithoutReset=0;
        double maximumFallAtLanding=0;
        double[] priorFall={0,1,2,3,4,5,6,8,16,32,64};
        double[] pitches={-1,-.5,0,1};
        double[] horizontalLook={-1,0,1};
        for(int height=0;height<=12;height++) for(double initialFall:height==0?new double[]{0}:priorFall)
                for(boolean shiftDive:new boolean[]{false,true}) for(double pitch:pitches)
                for(double lookX:horizontalLook) {
            double y=height,vy=height==0?.40:.16,vx=.15,vz=0,fall=initialFall;
            int openTicks=0,tick=0,resetTick=0; boolean reset=false,landed=false;
            while(tick<200) {
                tick++;
                openTicks=Math.min(8,openTicks+1);
                if(vy<-.14) {
                    var result=DragonWingPhysics.advanceDeployed(true,!shiftDive,false,openTicks,
                        vx,vy,vz,lookX,pitch,0);
                    vx=result.motion().x();vy=result.motion().y();vz=result.motion().z();
                    if(result.stabilized()) {
                        fall=0;
                        if(!reset){reset=true;resetTick=tick;resetsBeforeLanding++;}
                    }
                } else {vy-=.08;vx*=.98;vz*=.98;}
                y+=vy;
                if(y<=0) {
                    landed=true;landings++;
                    if(!reset)landingsWithoutReset++;
                    maximumFallAtLanding=Math.max(maximumFallAtLanding,fall);
                    break;
                }
                fall+=Math.max(0,-vy);
            }
            scenarios++;
            check(tick<200,"activation-window stress scenario terminates");
            check(landed,"activation-window stress scenario lands");
            check(reset&&resetTick>0&&resetTick<tick,"reset precedes modeled landing");
            check(fall<=3,"modeled fallDistance remains below three at landing");
        }
        check(scenarios==3192,"all activation-window stress cases executed");
        check(landings==scenarios,"all activation-window cases land");
        check(resetsBeforeLanding==scenarios,"all cases reset before modeled landing");
        check(landingsWithoutReset==0,"no activation-window case lands without reset");
        System.out.println("Mode-1 activation-window stress sweep: "+scenarios+" cases, "+resetsBeforeLanding+
            " modeled resets before landing, "+landingsWithoutReset+" without reset; maximum modeled fallDistance at landing="+
            maximumFallAtLanding);
    }


}
