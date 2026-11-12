import com.bannerclaim.ascendancy.ability.BatFlightPhysics;
public final class BatFlightPhysicsTest {
    private static int assertions;
    private static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        double[] forward=BatFlightPhysics.step(0,0,0,1,0,0,0);
        check(forward[2]>0&&Math.abs(forward[0])<.001,"yaw zero faces south");
        double[] strafe=BatFlightPhysics.step(0,0,0,0,1,0,0);
        check(strafe[0]<0&&Math.abs(strafe[2])<.001,"D/right moves toward -X at yaw 0");
        double[] left=BatFlightPhysics.step(0,0,0,0,-1,0,0);
        check(left[0]>0&&Math.abs(left[2])<.001,"A/left moves toward +X at yaw 0");
        double[] rightAtEast=BatFlightPhysics.step(0,0,0,0,1,0,90);
        check(rightAtEast[2]<0&&Math.abs(rightAtEast[0])<.001,
                "D/right moves toward -Z at yaw 90");
        double[] leftAtEast=BatFlightPhysics.step(0,0,0,0,-1,0,90);
        check(leftAtEast[2]>0&&Math.abs(leftAtEast[0])<.001,
                "A/left moves toward +Z at yaw 90");
        double[] forwardAtEast=BatFlightPhysics.step(0,0,0,1,0,0,90);
        check(forwardAtEast[0]<0&&Math.abs(forwardAtEast[2])<.001,
                "W/forward keeps correct heading at yaw 90");
        double[] back=BatFlightPhysics.step(0,0,0,-1,0,0,0);
        check(back[2]<0,"S/back moves toward -Z at yaw 0");
        double[] ascend=BatFlightPhysics.step(0,0,0,0,0,1,0);
        check(ascend[1]>0,"ascends on jump");
        double[] descend=BatFlightPhysics.step(0,0,0,0,0,-1,0);
        check(descend[1]<0,"descends on sneak");
        double[] diagonal=BatFlightPhysics.step(0,0,0,1,1,0,0);
        check(Math.hypot(diagonal[0],diagonal[2])<=BatFlightPhysics.HORIZONTAL_SPEED,"diagonal speed bounded");
        double[] motion={0,0,0};
        for(int i=0;i<50;i++)motion=BatFlightPhysics.step(motion[0],motion[1],motion[2],1,0,0,0);
        check(motion[2]<=BatFlightPhysics.HORIZONTAL_SPEED+.00001,"maximum speed bounded");
        double speed=motion[2];
        for(int i=0;i<20;i++)motion=BatFlightPhysics.step(motion[0],motion[1],motion[2],0,0,0,0);
        check(motion[2]<speed*.01,"drift rapidly decays");
        check(BatFlightPhysics.step(0,0,0,1,0,0,Float.NaN)[0]==0,"invalid yaw rejected");
        System.out.println("Bat flight: "+assertions+" assertions passed");
    }
}
