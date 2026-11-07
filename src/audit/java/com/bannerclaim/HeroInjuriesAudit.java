package com.bannerclaim;
/** Pure injury table can be tested without Minecraft or any NeoForge dependency. */
public final class HeroInjuriesAudit {
    private static int count;
    private static void check(boolean value,String message){
        count++;if(!value)throw new AssertionError(message);
    }
    public static void main(String[] args){
        check(HeroInjuries.deathChance(0)==3,"initial death chance");
        check(HeroInjuries.deathChance(1)==8,"injury escalation");
        check(HeroInjuries.deathChance(100)==75,"death chance maximum");
        check(HeroInjuries.deathChance(-10)==3,"negative defeat guard");
        check(HeroInjuries.outcome(1,0).equals("Death"),"deadly roll");
        check(HeroInjuries.outcome(4,0).equals("Damaged arm"),"arm injury");
        check(HeroInjuries.outcome(25,0).equals("Damaged arm"),"arm boundary");
        check(HeroInjuries.outcome(26,0).equals("Crippled leg"),"leg injury");
        check(HeroInjuries.outcome(45,0).equals("Crippled leg"),"leg boundary");
        check(HeroInjuries.outcome(46,0).equals("Lost eye"),"eye injury");
        check(HeroInjuries.outcome(60,0).equals("Lost eye"),"eye boundary");
        check(HeroInjuries.outcome(61,0).equals("Old wound"),"old injury");
        check(HeroInjuries.outcome(70,0).equals("Old wound"),"old injury boundary");
        check(HeroInjuries.outcome(71,0).equals("Recovered"),"uninjured recovery");
        check(HeroInjuries.outcome(74,100).equals("Death"),"high defeat fatality");
        check(HeroInjuries.outcome(76,100).equals("Recovered"),"fatality bounded");
        boolean rejected=false;
        try{HeroInjuries.outcome(101,0);}catch(IllegalArgumentException expected){rejected=true;}
        check(rejected,"invalid dice rejected");
        System.out.println("Recovered hero injury audit passed: "+count+" assertions");
    }
}
