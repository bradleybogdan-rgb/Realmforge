package com.bannerclaim;

/** Standalone Java 21 test of inertial easing under the physical wheel cap. */
public final class RegimentTurnSmoothingTest {
    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    private static double[] wheel(double across,double depth,double soldierSpeed,double centerStep,double target){
        double fx=0,fz=1,angular=0;
        double[] steps=new double[200];
        double tx=Math.sin(target),tz=Math.cos(target);
        for(int i=0;i<steps.length;i++){
            double physical=RegimentTurnPhysics.limitedAngle(fx,fz,tx,tz,
                0,centerStep,soldierSpeed,-across,across,-depth,depth);
            double eased=RegimentTurnSmoothing.easeAngle(fx,fz,tx,tz,
                physical,angular,soldierSpeed,-across,across,-depth,depth);
            check(Math.abs(eased)<=Math.abs(physical)+1e-9,"Easing exceeded physical wheel cap");
            check(RegimentTurnPhysics.maxSlotStep(fx,fz,eased,0,centerStep,
                -across,across,-depth,depth)<=soldierSpeed+1e-4,
                "Outer soldier would have to move too fast");
            check(Math.signum(eased)==Math.signum(physical)||eased==0,"Wrong-way turn");
            steps[i]=Math.abs(eased);
            angular=eased;
            double c=Math.cos(eased),s=Math.sin(eased);
            double nx=fx*c-fz*s,nz=fx*s+fz*c;
            fx=nx;fz=nz;
        }
        double finalError=Math.atan2(fx*tz-fz*tx,fx*tx+fz*tz);
        check(Math.abs(finalError)<1e-4,"Turn did not settle on requested heading");
        return steps;
    }
    public static void main(String[] args){
        double[] steps=wheel(10,7,.58,.19,Math.PI/2);
        check(steps[0]>0 && steps[1]>steps[0],"Turn must ease in rather than jump to full rate");
        int peak=0;for(int i=0;i<steps.length;i++)if(steps[i]>steps[peak])peak=i;
        check(peak>=2,"No angular acceleration ramp");
        int last=0;for(int i=0;i<steps.length;i++)if(steps[i]>1e-7)last=i;
        check(last>peak+2 && steps[last]<steps[peak],"Turn must ease out before stopping");
        double[] small=wheel(2,2,.58,.19,Math.PI/2);
        double[] large=wheel(22,22,.58,.19,Math.PI/2);
        int smallLast=0,largeLast=0;
        for(int i=0;i<200;i++){
            if(small[i]>1e-7)smallLast=i;
            if(large[i]>1e-7)largeLast=i;
        }
        check(largeLast>smallLast,"Large formation should wheel more slowly");
        java.util.Random random=new java.util.Random(20261101);
        for(int n=0;n<3500;n++){
            double heading=random.nextDouble()*Math.PI*2;
            double wanted=random.nextDouble()*Math.PI*2;
            double fx=Math.sin(heading),fz=Math.cos(heading);
            double tx=Math.sin(wanted),tz=Math.cos(wanted);
            double across=random.nextDouble()*30,depth=random.nextDouble()*30;
            double budget=.25+random.nextDouble()*.55;
            double step=(random.nextDouble()*.18);
            double physical=RegimentTurnPhysics.limitedAngle(fx,fz,tx,tz,
                fx*step,fz*step,budget,-across,across,-depth,depth);
            double previous=(random.nextDouble()-.5)*.12;
            double angle=RegimentTurnSmoothing.easeAngle(fx,fz,tx,tz,
                physical,previous,budget,-across,across,-depth,depth);
            check(Math.abs(angle)<=Math.abs(physical)+1e-8,"Random physical limit failure "+n);
            check(RegimentTurnPhysics.maxSlotStep(fx,fz,angle,
                fx*step,fz*step,-across,across,-depth,depth)<=budget+1e-4,
                "Random soldier speed failure "+n);
        }
        // A new order on the opposite side should never rotate the wrong way.
        double flip=RegimentTurnSmoothing.easeAngle(0,1,-1,0,
            RegimentTurnPhysics.limitedAngle(0,1,-1,0,0,.19,.58,-10,10,-10,10),
            -.03,.58,-10,10,-10,10);
        check(flip>=0,"Opposite-direction command rotated away from target");
        System.out.printf("PASS: easing, wheel caps, 3500 randomized checks; 90-degree turn small=%d ticks, large=%d ticks%n",
            smallLast+1,largeLast+1);
    }
}
