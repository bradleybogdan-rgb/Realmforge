package com.bannerclaim;
import com.bannerclaim.ascendancy.ability.DragonBreathRules;
public final class DragonBreathRulesAudit {
    private static int n;
    private static void check(boolean ok,String name){n++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        var r=DragonBreathRules.class;
        check(!DragonBreathRules.validRelease(-1),"negative charge");
        check(!DragonBreathRules.validRelease(11),"short inhale");
        check(DragonBreathRules.validRelease(12),"minimum release");
        check(DragonBreathRules.validRelease(65),"maximum release");
        check(!DragonBreathRules.validRelease(66),"overheat");
        check(DragonBreathRules.boundedTicks(-1)==0,"negative clamp");
        check(DragonBreathRules.boundedTicks(Long.MAX_VALUE)==65,"upper clamp");
        check(DragonBreathRules.normalizedPressure(0)==0.0,"zero bar");
        check(DragonBreathRules.normalizedPressure(65)==1.0,"full bar");
        check(DragonBreathRules.normalizedPressure(500)==1.0,"bounded bar");
        check(DragonBreathRules.stage(0)==DragonBreathRules.Stage.INHALING,"inhaling");
        check(DragonBreathRules.stage(12)==DragonBreathRules.Stage.READY,"ready");
        check(DragonBreathRules.stage(45)==DragonBreathRules.Stage.PRESSURIZED,"pressure");
        check(DragonBreathRules.stage(66)==DragonBreathRules.Stage.OVERHEATED,"overheat stage");
        check(DragonBreathRules.reach(65)<=12.0,"bounded reach");
        check(DragonBreathRules.reach(45)>DragonBreathRules.reach(12),"charge increases reach");
        check(DragonBreathRules.damage(65)>DragonBreathRules.damage(12),"charge increases damage");
        check(DragonBreathRules.damage(500)==DragonBreathRules.damage(65),"bounded damage");
        check(DragonBreathRules.aimDotThreshold(45)<DragonBreathRules.aimDotThreshold(44),"cone expands at pressure");
        check(DragonBreathRules.coolingDown(200,101),"cooldown active");
        check(!DragonBreathRules.coolingDown(201,101),"cooldown expires");
        check(!DragonBreathRules.coolingDown(50,100),"time reset safe");
        check(!DragonBreathRules.coolingDown(0,-1000000),"fresh account");
        System.out.println("Dragonborn Breathcraft rules audit passed: "+n+" assertions");
    }
}
