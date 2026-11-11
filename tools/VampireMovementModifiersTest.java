import com.bannerclaim.ascendancy.ability.BatDivePhysics;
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
        double[] first=BatDivePhysics.step(.8,0,-.4);
        check(first[1]<=-1.45&&Math.abs(first[0])<.8,"night dive begins fast");
        double[] next=first;
        for(int i=0;i<30;i++)next=BatDivePhysics.step(next[0],next[1],next[2]);
        check(next[1]==-BatDivePhysics.MAX_FALL_SPEED,"terminal descent speed bounded");
        check(next[0]<.00001,"horizontal drift falls away");
        check(BatDivePhysics.decoyTicks(0)==20,"base decoy is 1 second");
        check(BatDivePhysics.decoyTicks(4)==28,"max control tier extends decoy");
        check(BatDivePhysics.decoyTicks(-2)==20,"negative rank safe");
        check(BatDivePhysics.knockback(0,0)>1.8,"central shockwave is powerful");
        check(BatDivePhysics.knockback(5.4,0)>.9,"near-edge shockwave remains powerful");
        check(BatDivePhysics.knockback(6,0)==0,"outside radius no effect");
        check(BatDivePhysics.knockback(1,4)>BatDivePhysics.knockback(1,0),
                "force tertiary scales push");
        check(BatDivePhysics.knockback(Double.NaN,0)==0,"rejects invalid distance");
        System.out.println("Vampire movement modifiers: "+assertions+" assertions passed");
    }
}
