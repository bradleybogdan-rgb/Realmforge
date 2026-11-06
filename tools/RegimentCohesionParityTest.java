package com.bannerclaim;

import java.util.Random;

/** Pure Java tests of the cohesion and routing formula reused by production and Lab. */
public final class RegimentCohesionParityTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RegimentCohesion.target(100,100,100,0,false)==100,"full formation");
        check(RegimentCohesion.target(100,100,100,2,false)==78,"rear penalty");
        check(RegimentCohesion.target(50,50,100,0,false)==89,"loss penalty");
        check(RegimentCohesion.target(0,100,100,0,true)==60,"formation-change grace");
        check(RegimentCohesion.shouldRoute(19.99,true,false),"break under pressure");
        check(!RegimentCohesion.shouldRoute(19.99,false,false),"no empty-field rout");
        check(!RegimentCohesion.shouldRoute(19.99,true,true),"formation-change grace prevents rout");
        check(!RegimentCohesion.hasRallied(54.9)&&RegimentCohesion.hasRallied(55),"rally hysteresis");
        check(RegimentCohesion.approach(60,0,false)==53,"drop limit");
        check(RegimentCohesion.approach(60,100,false)==63,"recovery limit");
        check(RegimentCohesion.approach(20,100,true)==20,"rout recovers separately");
        Random r=new Random(12671);
        for(int i=0;i<10000;i++){
            int initial=1+r.nextInt(1000),alive=r.nextInt(initial+1),inRanks=r.nextInt(alive+1);
            int side=r.nextInt(3);boolean changing=r.nextBoolean();
            double target=RegimentCohesion.target(inRanks,alive,initial,side,changing);
            check(Double.isFinite(target)&&target>=0&&target<=100,"bounded cohesion");
            double integrity=r.nextDouble()*100,next=RegimentCohesion.approach(integrity,target,false);
            check(next-integrity<=3.0000001&&integrity-next<=7.0000001,"bounded 10-tick change");
        }
        System.out.println("PASS: regiment cohesion parity / routing thresholds / 10000 randomized cases");
    }
}
