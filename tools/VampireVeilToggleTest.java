import com.bannerclaim.ascendancy.ability.VampireVeilRules;

/** Pure-JDK regression for the persistent Veil area and free transformation toggle. */
public final class VampireVeilToggleTest {
    private static int checked;
    private static void test(boolean ok,String reason){
        checked++;
        if(!ok)throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        test(VampireVeilRules.within(0,64,0,0,64,0),"origin inside");
        test(VampireVeilRules.within(16,64,16,0,64,0),"horizontal edges inclusive");
        test(VampireVeilRules.within(-16,64,-16,0,64,0),"negative edges inclusive");
        test(!VampireVeilRules.within(16.01,64,0,0,64,0),"east edge exclusion");
        test(!VampireVeilRules.within(0,64,-16.01,0,64,0),"north edge exclusion");
        test(VampireVeilRules.within(8,74,8,0,64,0),"vertical ceiling inclusive");
        test(VampireVeilRules.within(8,54,8,0,64,0),"vertical floor inclusive");
        test(!VampireVeilRules.within(8,74.1,8,0,64,0),"above storm returns human");
        test(!VampireVeilRules.within(8,53.9,8,0,64,0),"below storm returns human");
        test(VampireVeilRules.within(130,71,-10,128,68,-13),"offset storm center");
        test(!VampireVeilRules.within(Double.NaN,64,0,0,64,0),"nonfinite player excluded");
        test(!VampireVeilRules.within(0,64,0,Double.NaN,64,0),"nonfinite center excluded");
        test(VampireVeilRules.toggleAllowed(true,true,600,true),"initial transform allowed");
        test(VampireVeilRules.toggleAllowed(true,true,1,true),"reenter on final tick");
        test(!VampireVeilRules.toggleAllowed(true,true,0,true),"expires at zero ticks");
        test(!VampireVeilRules.toggleAllowed(false,true,600,true),"dimension mismatch");
        test(!VampireVeilRules.toggleAllowed(true,false,600,true),"dead cannot transform");
        test(!VampireVeilRules.toggleAllowed(true,true,600,false),"outside cannot transform");
        // Human/bat toggling does not modify the current Veil's remaining time.
        int remaining=190;
        for(int toggles=0;toggles<10;toggles++)
            test(VampireVeilRules.toggleAllowed(true,true,remaining,true),"toggle remains free");
        System.out.println("Veil area and free transformation: "+checked+" assertions passed");
    }
}
