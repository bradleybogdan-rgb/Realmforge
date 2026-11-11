package com.bannerclaim.ascendancy.ability;

/** Pure JVM regression checks for predictable, bounded blood and survival costs. */
public final class VampireBalanceTest {
    private static int assertions = 0;
    private static void check(boolean yes,String why){assertions++;if(!yes)throw new AssertionError(why);}
    public static void main(String[] args){
        check(VampireBalance.clamp(-300)==0,"blood minimum");
        check(VampireBalance.clamp(999)==100,"blood maximum");
        check(VampireBalance.clamp(45)==45,"blood interior");
        check(VampireBalance.INITIAL_BLOOD>=30 && VampireBalance.INITIAL_BLOOD<100,"fair starting reserve");
        check("Starving".equals(VampireBalance.state(0)),"zero starving");
        check("Starving".equals(VampireBalance.state(9)),"starving boundary");
        check("Famished".equals(VampireBalance.state(10)),"famished boundary");
        check("Famished".equals(VampireBalance.state(29)),"famished upper boundary");
        check("Hunting".equals(VampireBalance.state(30)),"hunting boundary");
        check("Hunting".equals(VampireBalance.state(74)),"hunting upper boundary");
        check("Sated".equals(VampireBalance.state(75)),"sated boundary");
        check(!VampireBalance.canRecover(100,true,true),"sun blocks passive healing");
        check(!VampireBalance.canRecover(49,false,true),"reserve gates healing");
        check(!VampireBalance.canRecover(100,false,false),"full health not charged");
        check(VampireBalance.canRecover(50,false,true),"blood can heal in shelter");
        check(VampireBalance.recoveryCost(false,false)==2,"normal healing cost");
        check(VampireBalance.recoveryCost(true,false)==1,"node discount");
        check(VampireBalance.recoveryCost(false,true)==1,"sovereign discount");
        check(VampireBalance.feedGain(false,false)==7,"normal feeding");
        check(VampireBalance.feedGain(true,true)==10,"stacked feeding talents bounded");
        System.out.println("Vampire blood economy: "+assertions+" assertions passed");
    }
}
