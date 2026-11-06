package com.bannerclaim;

import java.util.Random;

public final class RegimentLODTransitionPolicyTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        int transitions=0,prevChanges=0;
        boolean proxy=false;
        // 100k samples around the 28-block cutoff must not thrash the mode.
        Random random=new Random(20261102);
        for(int t=0;t<100_000;t++){
            double d=27.0+random.nextDouble()*2.0;
            boolean next=RegimentLODTransitionPolicy.useProxy(proxy,d*d,28,6);
            if(next!=proxy)transitions++;
            proxy=next;
        }
        check(transitions==0,"camera jitter at cutoff changed model mode");
        check(!RegimentLODTransitionPolicy.useProxy(false,33*33,28,6),"premature proxy entry");
        check(RegimentLODTransitionPolicy.useProxy(false,35*35,28,6),"failed to enter proxy mode");
        check(RegimentLODTransitionPolicy.useProxy(true,23*23,28,6),"premature proxy exit");
        check(!RegimentLODTransitionPolicy.useProxy(true,21*21,28,6),"failed to exit proxy mode");
        check(RegimentLODTransitionPolicy.useProxy(false,28*28,28,0),"zero-margin restores sharp cutoff");
        check(!RegimentLODTransitionPolicy.useProxy(false,27*27,28,0),"zero-margin lower bound incorrect");
        int angle=0;
        for(int t=0;t<100_000;t++){
            double bearing=45.0+random.nextDouble()*10.0-5.0;
            int next=RegimentLODTransitionPolicy.stableAngle(angle,bearing,12);
            if(next!=angle)prevChanges++;
            angle=next;
        }
        check(prevChanges==0,"view angle jitter changed direction");
        check(RegimentLODTransitionPolicy.stableAngle(0,60,12)==1,"angle must turn after buffer");
        check(RegimentLODTransitionPolicy.stableAngle(1,38,12)==1,"angle must retain view until buffer exited");
        check(RegimentLODTransitionPolicy.stableAngle(1,31,12)==0,"angle must return to view zero");
        check(RegimentLODTransitionPolicy.stableAngle(0,358,12)==0,"angle wrap-around failed");
        check(RegimentLODTransitionPolicy.capturedAngle(1,0,1)==0,"existing texture should prevent native flicker");
        check(RegimentLODTransitionPolicy.capturedAngle(1,-1,1)==0,"nearest texture fallback failed");
        check(RegimentLODTransitionPolicy.capturedAngle(1,0,3)==1,"desired texture must take precedence");
        check(RegimentLODTransitionPolicy.capturedAngle(1,0,0)==-1,"must allow native fallback if nothing captured");
        for(int desired=0;desired<4;desired++)for(int mask=1;mask<16;mask++){
            int chosen=RegimentLODTransitionPolicy.capturedAngle(desired,-1,mask);
            check(chosen>=0&&chosen<4&&(mask&(1<<chosen))!=0,"selected an uncached direction");
        }
        System.out.println("PASS: 200000 jitter samples, no cutoff thrashing, angular hysteresis, wrap-around and capture fallback");
    }
}
