package com.bannerclaim;
public final class BattalionFormationMathTest {
    static void near(double actual,double expected,String msg){
        if(Math.abs(actual-expected)>1.0e-6)throw new AssertionError(msg+" expected="+expected+" actual="+actual);
    }
    public static void main(String[] ignored){
        double[] rotated=BattalionFormationMath.rotate(0,10,90);
        near(rotated[0],-10,"90-degree turn X");near(rotated[1],0,"90-degree turn Z");
        // Original formation center (100,100), player at (100,90):
        // player is ten blocks NORTH of the battalion center. After the
        // commander turns 90deg to face west, remain ahead in that direction.
        double[] anchor=BattalionFormationMath.anchorAtPlayer(400,500,0,-10,90);
        near(anchor[0],390,"player-relative anchor X");
        near(anchor[1],500,"player-relative anchor Z");
        double[] member=BattalionFormationMath.position(anchor[0],anchor[1],10,0,90);
        near(member[0],390,"regiment rotated X");
        near(member[1],510,"regiment rotated Z");
        double[] atOrigin=BattalionFormationMath.position(300,400,0,0,0);
        near(atOrigin[0],300,"regroup center X");near(atOrigin[1],400,"regroup center Z");
        System.out.println("Battalion formation geometry tests passed");
    }
}
