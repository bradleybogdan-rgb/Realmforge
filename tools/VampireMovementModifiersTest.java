import com.bannerclaim.ascendancy.ability.BatSlamPhysics;
import com.bannerclaim.ascendancy.ability.VampireLeapBalance;
import com.bannerclaim.ascendancy.ability.WallLatchPhysics;

/** Dependency-free movement and modifier regressions, run as part of Gradle check. */
public final class VampireMovementModifiersTest {
    private static int assertions;
    private static void check(boolean actual,String detail) {
        assertions++;
        if(!actual)throw new AssertionError(detail);
    }
    public static void main(String[] args) {
        check(WallLatchPhysics.eligible(true,true,true,false,false,true),"can grip wall");
        check(!WallLatchPhysics.eligible(false,true,true,false,false,true),"letting go releases");
        check(!WallLatchPhysics.eligible(true,false,true,false,false,true),"must be airborne");
        check(!WallLatchPhysics.eligible(true,true,false,false,false,true),"must contact wall");
        check(!WallLatchPhysics.eligible(true,true,true,true,false,true),"cannot grip while riding");
        check(!WallLatchPhysics.eligible(true,true,true,false,true,true),"cannot grip in water");
        check(!WallLatchPhysics.eligible(true,true,true,false,false,false),"must own modifier");
        check(WallLatchPhysics.verticalSpeed(0,0,-1)==0,"holds at start");
        check(WallLatchPhysics.verticalSpeed(1000000,4,-2)==0,"holds indefinitely");
        check(!VampireLeapBalance.contactWindow(1,0,60),"no instant cast overlap");
        check(VampireLeapBalance.contactWindow(2,0,60),"contact begins after launch");
        check(VampireLeapBalance.contactWindow(60,0,60),"base contact end");
        check(!VampireLeapBalance.contactWindow(61,0,60),"base contact expires");
        check(VampireLeapBalance.contactWindow(80,0,84),"duration tertiary expands window");
        check(VampireLeapBalance.readyToLand(5,0,true,60),"landing impact after launch");
        check(!VampireLeapBalance.readyToLand(5,0,false,60),"no airborne landing");
        check(VampireLeapBalance.pinTicks(0)==20,"base pounce pins for 1 second");
        check(VampireLeapBalance.pinTicks(1)==22,"control tier adds two ticks");
        check(VampireLeapBalance.pinTicks(4)==28,"max control tier adds 40 percent");
        check(VampireLeapBalance.pinTicks(50)==28,"pin tiers capped");
        check(BatSlamPhysics.boostTicks(0)==60,"Slam base boost 3 seconds");
        check(BatSlamPhysics.boostTicks(1)==80,"Duration rank +1 second");
        check(BatSlamPhysics.boostTicks(4)==140,"Slam max duration 7 seconds");
        check(BatSlamPhysics.swarmCount(0)==1,"base one tame flock");
        check(BatSlamPhysics.swarmCount(4)==5,"Reach rank increases flocks");
        check(BatSlamPhysics.veilTicks(0)==600,"Veil base duration 30 seconds");
        check(BatSlamPhysics.veilTicks(1)==800,"Veil rank adds ten seconds");
        check(BatSlamPhysics.veilTicks(4)==1400,"Veil max duration 70 seconds");
        check(BatSlamPhysics.carryMultiplier(1)<.4,"one captive severely slows Slam");
        check(BatSlamPhysics.carryMultiplier(3)<BatSlamPhysics.carryMultiplier(1),
                "additional captives impede motion further");
        double[] first=BatSlamPhysics.step(0,0,0,0,0,0,0,true);
        check(BatSlamPhysics.speed(first[0],first[1],first[2])>=.8,"initial speed boost");
        double[] next=first;
        for(int i=1;i<70;i++)next=BatSlamPhysics.step(next[0],next[1],next[2],0,0,i,0,true);
        double speed=BatSlamPhysics.speed(next[0],next[1],next[2]);
        check(speed>1.8,"gathers considerable speed");
        check(speed<=BatSlamPhysics.TOP_SPEED+.0001,"terminal speed bounded");
        double[] turn=BatSlamPhysics.step(next[0],next[1],next[2],90,0,71,0,true);
        check(turn[2]>.70,"high inertia makes a hard turn slow");
        double[] steerBase=BatSlamPhysics.step(0,0,1,90,0,12,0,true,0);
        double[] steerUpgraded=BatSlamPhysics.step(0,0,1,90,0,12,0,true,4);
        check(steerUpgraded[0]<steerBase[0],"Wing Steering improves slow turning");
        check(steerUpgraded[2]>0.7,"max Wing Steering still retains inertia");
        double[] carried=BatSlamPhysics.step(next[0],next[1],next[2],0,0,70,2,true);
        check(BatSlamPhysics.speed(carried[0],carried[1],carried[2])<speed*.5,
                "captives immediately reduce movement speed");
        check(BatSlamPhysics.shock(.83,0,0)>0,"slower impacts still have force");
        check(BatSlamPhysics.shock(2.0,0,0)>BatSlamPhysics.shock(.83,0,0),
                "stored speed translates to more force");
        check(BatSlamPhysics.shock(2.0,6.1,0)==0,"no blast outside radius");
        check(BatSlamPhysics.shock(2.0,0,4)>BatSlamPhysics.shock(2.0,0,0),
                "force tertiary improves shockwave");
        check(BatSlamPhysics.trailDensity(2.0)>BatSlamPhysics.trailDensity(.8),
                "faster flight generates denser speed lines");
        double[] up=BatSlamPhysics.forward(0,-90);
        check(up[1]>.999,"aiming skyward launches skyward, not straight down");
        check(BatSlamPhysics.shock(Double.NaN,1,0)==0,"nonfinite shock ignored");
        System.out.println("Vampire movement modifiers: "+assertions+" assertions passed");
    }
}
