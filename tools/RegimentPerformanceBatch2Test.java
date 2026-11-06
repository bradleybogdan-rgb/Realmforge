package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Run without Minecraft: javac -d /tmp/test src/.../RegimentPerformanceMath.java
 * tools/RegimentPerformanceBatch2Test.java && java -cp /tmp/test com.bannerclaim.RegimentPerformanceBatch2Test */
public final class RegimentPerformanceBatch2Test {
    public static void main(String[] args) {
        List<String> army=List.of("a","b","c");
        check(RegimentPerformanceMath.shouldSendRoster(true,army,null,null,100),"first-send");
        check(!RegimentPerformanceMath.shouldSendRoster(true,army,army,100L,150),"unchanged");
        check(RegimentPerformanceMath.shouldSendRoster(true,army,army,100L,700),"heartbeat");
        check(RegimentPerformanceMath.shouldSendRoster(true,army,army,100L,50),"clock reset");
        check(RegimentPerformanceMath.shouldSendRoster(false,army,army,100L,150),"rollback");
        check(RegimentPerformanceMath.shouldSendRoster(true,army,List.of("a","b"),100L,150),"roster change");
        ArrayList<String> differentOrder=new ArrayList<>(army);
        java.util.Collections.reverse(differentOrder);
        check(RegimentPerformanceMath.shouldSendRoster(true,army,differentOrder,100L,150),"ordering");
        var rng=new Random(17012026L);
        for(int i=0;i<100000;i++){
            int ax=rng.nextInt(100000)-50000,az=rng.nextInt(100000)-50000;
            int bx=rng.nextInt(100000)-50000,bz=rng.nextInt(100000)-50000;
            double sight=1+rng.nextInt(8192);
            boolean expected=Math.hypot((double)ax-bx,(double)az-bz)<=sight;
            boolean actual=RegimentPerformanceMath.withinSight(ax,az,bx,bz,sight);
            check(expected==actual,"distance parity at "+i);
        }
        System.out.println("RegimentPerformanceBatch2Test passed: packet changes/heartbeat/rollback; 100000 sight comparisons");
    }
    private static void check(boolean passed,String label){if(!passed)throw new AssertionError(label);}
}
