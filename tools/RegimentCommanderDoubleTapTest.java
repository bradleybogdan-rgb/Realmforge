package com.bannerclaim;

public final class RegimentCommanderDoubleTapTest {
    private static void check(boolean actual,boolean expected,String scenario){
        if(actual!=expected)throw new AssertionError(scenario+" expected="+expected+" got="+actual);
    }
    public static void main(String[] args){
        var tap=new RegimentCommanderDoubleTap();
        check(tap.update(true,1000),false,"first press");
        check(tap.update(false,1080),false,"first release");
        check(tap.update(true,1240),true,"double tap toggles on second press");
        check(tap.update(true,1260),false,"held key must not repeat");
        check(tap.update(false,1300),false,"second release");
        check(tap.update(true,1360),false,"third press is not a second double-tap");
        check(tap.update(false,1390),false,"third release");
        check(tap.update(true,1800),false,"gap expired");
        tap.reset();
        check(tap.update(true,1000),false,"hold starts");
        check(tap.shortPress(1100),true,"quick press hides tab list flicker");
        check(tap.shortPress(1400),false,"long hold permits vanilla tab list");
        check(tap.update(false,1450),false,"hold isn't a tap");
        check(tap.update(true,1580),false,"hold then tap isn't a double tap");
        tap.reset();
        check(tap.update(true,3000),false,"quick new press");
        check(tap.update(false,3080),false,"quick new release");
        check(tap.update(true,3460),false,"late press does not toggle");
        tap.reset();
        check(tap.update(true,5000),false,"reset starts new gesture");
        check(tap.update(false,5050),false,"reset release");
        check(tap.update(true,5190),true,"second quick press");
        System.out.println("Commander double-tap tests passed");
    }
}
