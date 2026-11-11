import com.bannerclaim.ascendancy.ability.BatFlightPhysics;
public final class BatFlightPhysicsTest {
    private static int assertions;
    private static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        double[] forward=BatFlightPhysics.step(0,0,0,1,0,0,0);
        check(forward[2]>0&&Math.abs(forward[0])<.001,"yaw zero faces south");
        double[] strafe=BatFlightPhysics.step(0,0,0,0,1,0,0);
        check(strafe[0]>0&&Math.abs(strafe[2])<.001,"strafe faces right");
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
