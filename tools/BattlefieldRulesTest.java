import com.bannerclaim.BattlefieldMath;
public class BattlefieldRulesTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] ignored){
        check(BattlefieldMath.ENTRY_RADIUS==128,"8-chunk entry");
        check(BattlefieldMath.DEPARTURE_RADIUS==192,"12-chunk disengagement");
        check(BattlefieldMath.inside(0,0,127,0,128),"entry");
        check(!BattlefieldMath.inside(0,0,193,0,192),"departure");
        check(BattlefieldMath.recoveryTicks(1,100)==12000,"10 minute light contact");
        check(BattlefieldMath.recoveryTicks(100,100)==54000,"45 minute equal-strength withdrawal");
        check(BattlefieldMath.recoveryTicks(200,100)==72000,"one hour overwhelming withdrawal");
        check(BattlefieldMath.recoveryRate(true,0)==2,"friendly recovery");
        check(BattlefieldMath.recoveryRate(false,10)==.1,"support fraction");
        check(BattlefieldMath.recoveryRate(false,1000)==1,"support cap");
        check(!BattlefieldMath.shouldWithdraw(100,95,900,1.0),"no panic before losses");
        check(BattlefieldMath.shouldWithdraw(100,70,300,1.0),"severe defeat triggers retreat");
        check(!BattlefieldMath.shouldWithdraw(100,85,100,1.0),"normal losses hold");
        check(Math.abs(BattlefieldMath.ease(0,100,24)-20)<1e-9,"easing");
        System.out.println("Battlefield rules audit passed");
    }
}
