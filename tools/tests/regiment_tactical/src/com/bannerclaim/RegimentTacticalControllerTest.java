package com.bannerclaim;
import java.util.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
public final class RegimentTacticalControllerTest {
    static int tests;
    static void check(boolean cond,String msg){tests++;if(!cond)throw new AssertionError(msg);}
    public static void main(String[] args){
        Object world=new Object();Object otherWorld=new Object();
        Mob ally=new Mob(world,0,65,0);
        Mob enemy=new Mob(world,2,65,0);
        Mob unauthorized=new Mob(world,1,65,1);
        RegimentTacticalController.Frame lab=RegimentTacticalController.Frame.lab(List.of(enemy),10);
        var result=lab.decide(ally,unauthorized,0);
        check(result.target()==enemy,"prior target not in permitted enemy roster must be rejected");
        check(result.posture()==RegimentTacticalController.Posture.CONTACT,"Lab valid enemy in contact");
        check(result.refreshNavigation(),"slot zero refresh on tick ten");
        check(lab.hostileBodiesNear(List.of(ally),12),"morale near true");
        check(!lab.hostileBodiesNear(List.of(new Mob(world,100,65,0)),12),"morale near false");
        var higher=new Mob(world,1,71,0);
        check(RegimentTacticalController.Frame.lab(List.of(higher),0).decide(ally,null,0).posture()
            ==RegimentTacticalController.Posture.FORMATION,"lab vertical barrier");
        Mob nativeMob=new Mob(world,0,65,0);
        nativeMob.target=new LivingEntity(world,15,65,0); // targets can be players
        var nativeFrame=RegimentTacticalController.Frame.deployed(1);
        check(nativeFrame.decide(nativeMob,null,1).posture()==RegimentTacticalController.Posture.NATIVE_PURSUIT,"native nonmob pursuit preserved");
        nativeMob.target=new LivingEntity(world,2,65,0);
        check(nativeFrame.decide(nativeMob,null,2).posture()==RegimentTacticalController.Posture.CONTACT,"native nonmob contact preserved");
        nativeMob.target=new LivingEntity(otherWorld,2,65,0);
        check(nativeFrame.decide(nativeMob,null,3).posture()==RegimentTacticalController.Posture.FORMATION,"different world disallowed");
        nativeMob.target=null;
        check(nativeFrame.decide(nativeMob,null,4).posture()==RegimentTacticalController.Posture.FORMATION,"no target = formation");
        // No native target is ever invented solely because an enemy stands close.
        nativeMob.target=null;
        check(nativeFrame.decide(nativeMob,enemy,0).target()==null,"native cannot invent targets");
        // Native distance guard and contact 4.0 blocks.
        nativeMob.target=new LivingEntity(world,4.01,65,0);
        check(nativeFrame.decide(nativeMob,null,0).posture()==RegimentTacticalController.Posture.NATIVE_PURSUIT,"contact radius guard");
        // Index across grid cell boundaries.
        Mob edge=new Mob(world,4.2,65,4.2);Mob foe=new Mob(world,5.3,65,4.3);
        check(RegimentTacticalController.Frame.lab(List.of(foe),0).decide(edge,null,0).target()==foe,"grid adjacent cells");
        // Staggered refresh remains deterministic.
        check(!RegimentMeleeContacts.refreshNavigation(10,1),"staggered native refresh false");
        check(RegimentMeleeContacts.refreshNavigation(11,1),"staggered native refresh true");
        check(RegimentTacticalController.flankPressure(0,1,0,5)==0,"front pressure");
        check(RegimentTacticalController.flankPressure(0,1,5,0)==1,"flank pressure");
        check(RegimentTacticalController.flankPressure(0,1,0,-5)==2,"rear pressure");
        System.out.println("PASS: "+tests+" tactical parity cases");
    }
}
