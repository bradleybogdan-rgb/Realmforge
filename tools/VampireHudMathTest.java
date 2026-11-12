import com.bannerclaim.ascendancy.ability.VampireHudMath;

/** Pure JDK HUD and Veil cadence rules. */
public final class VampireHudMathTest {
    private static int checks;
    private static void check(boolean value,String reason) {
        checks++;if(!value)throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        check(VampireHudMath.remaining(100,50,80)==30,"remaining cooldown");
        check(VampireHudMath.remaining(130,50,80)==0,"cooldown expires precisely");
        check(VampireHudMath.remaining(131,50,80)==0,"expired remains ready");
        check(VampireHudMath.remaining(100,-1000000L,80)==0,"uncast ability ready");
        check(VampireHudMath.remaining(15,50,80)==0,"clock rewind safe");
        check(VampireHudMath.remaining(100,50,0)==0,"zero cooldown safe");
        check(VampireHudMath.remaining(105,100,20)==15,"fresh cast reflects immediately");
        check(VampireHudMath.width(180,60,60)==180,"full action bar");
        check(VampireHudMath.width(180,30,60)==90,"half action bar");
        check(VampireHudMath.width(180,0,60)==0,"empty action bar");
        check(VampireHudMath.width(180,999,60)==180,"bar clamps excess");
        check(VampireHudMath.width(0,30,60)==0,"zero width safe");
        check(VampireHudMath.width(180,30,0)==0,"unknown duration safe");
        check(VampireHudMath.secondsTenths(20)==10,"one second");
        check(VampireHudMath.secondsTenths(60)==30,"three seconds");
        check(VampireHudMath.secondsTenths(1)==1,"one tick displays 0.1 sec");
        check(VampireHudMath.secondsTenths(0)==0,"zero seconds");
        check(VampireHudMath.segments(3,5)==3,"three living flocks");
        check(VampireHudMath.segments(0,5)==0,"empty swarms");
        check(VampireHudMath.segments(7,5)==5,"bat segments bounded");
        check(VampireHudMath.segments(-1,5)==0,"negative swarms safe");
        check(VampireHudMath.segments(5,0)==0,"zero capacity safe");
        check(VampireHudMath.veilPulse(0),"Veil fires on initial tick");
        check(VampireHudMath.veilPulse(5),"Veil fires after five ticks");
        check(VampireHudMath.veilPulse(10),"Veil fires after ten ticks");
        check(!VampireHudMath.veilPulse(1),"no adjacent-tick buffets");
        check(!VampireHudMath.veilPulse(4),"no premature buffets");
        check(!VampireHudMath.veilPulse(6),"no extra buffets");
        check(!VampireHudMath.veilPulse(-5),"negative ticks ignored");
        int impulses=0;
        for(int tick=0;tick<20;tick++)if(VampireHudMath.veilPulse(tick))impulses++;
        check(impulses==4,"exactly 4 physics bursts per second, not 20");
        System.out.println("Vampire HUD timing and Veil cadence audit: "+checks+" checks passed");
    }
}
