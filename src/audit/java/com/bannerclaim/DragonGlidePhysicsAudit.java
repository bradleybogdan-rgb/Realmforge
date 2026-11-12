package com.bannerclaim;
import com.bannerclaim.ascendancy.ability.DragonGlidePhysics;

/** Deterministic, dependency-free gameplay and safety gate. */
public final class DragonGlidePhysicsAudit {
    private static int checks;
    private static void ok(boolean pass,String message){checks++;if(!pass)throw new AssertionError(message);}
    private static void near(double value,double target,double error,String message){ok(Math.abs(value-target)<=error,message);}
    public static void main(String[] args){
        ok(!DragonGlidePhysics.eligible(false,true,true,true,false,false,false,false),"not other Ascensions");
        ok(!DragonGlidePhysics.eligible(true,false,true,true,false,false,false,false),"locked wings");
        ok(!DragonGlidePhysics.eligible(true,true,false,true,false,false,false,false),"needs wing deployment");
        ok(!DragonGlidePhysics.eligible(true,true,true,false,false,false,false,false),"not grounded");
        ok(!DragonGlidePhysics.eligible(true,true,true,true,true,false,false,false),"passenger");
        ok(!DragonGlidePhysics.eligible(true,true,true,true,false,true,false,false),"water");
        ok(!DragonGlidePhysics.eligible(true,true,true,true,false,false,true,false),"elytra");
        ok(!DragonGlidePhysics.eligible(true,true,true,true,false,false,false,true),"creative flying");
        ok(DragonGlidePhysics.eligible(true,true,true,true,false,false,false,false),"valid glide");
        var basic=DragonGlidePhysics.step(0,-0.7,0,0,0,1,false,false);
        ok(basic.active()&&!basic.gripping(),"basic wings active");
        ok(basic.y()>=-0.19&&basic.y()<=-0.07,"basic descent bounded");
        ok(Math.hypot(basic.x(),basic.z())<=0.39,"basic speed bounded");
        var master=DragonGlidePhysics.step(.2,-.7,0,0,0,1,true,false);
        ok(master.y()>=-0.30&&master.y()<=0.055,"master descent bounded");
        var dive=DragonGlidePhysics.step(.34,-.08,0,1,-.8,0,true,false);
        var level=DragonGlidePhysics.step(.34,-.08,0,1,0,0,true,false);
        ok(dive.y()<level.y(),"diving trades altitude");
        ok(dive.x()>level.x(),"diving gains speed");
        var rise=DragonGlidePhysics.step(.72,-.09,0,1,.8,0,true,false);
        var noRise=DragonGlidePhysics.step(.08,-.09,0,1,.8,0,true,false);
        ok(rise.y()>noRise.y(),"climb consumes stored momentum");
        ok(rise.x()<.72,"pull-up loses horizontal speed");
        ok(noRise.y()<0,"slow glide cannot gain free altitude");
        var grip=DragonGlidePhysics.step(.3,-.8,.2,1,.3,.1,true,true);
        ok(grip.gripping(),"talons grip");
        near(grip.y(),-.075,.000001,"talons bounded slide");
        for(int i=0;i<1000;i++){
            var s=DragonGlidePhysics.step(10,-100,10,1,-1,1,true,false);
            ok(Double.isFinite(s.x())&&Double.isFinite(s.y())&&Double.isFinite(s.z()),"finite");
            ok(Math.hypot(s.x(),s.z())<=.830001,"speed cap");
        }
        // Sustained upward pitch cannot manufacture unlimited climb height.
        double accumulatedHeight=0;
        var frame=DragonGlidePhysics.step(.72,-.09,0,1,.8,0,true,false);
        for(int tick=0;tick<140;tick++){
            frame=DragonGlidePhysics.step(frame.x(),frame.y(),frame.z(),1,.8,0,true,false);
            accumulatedHeight+=frame.y();
            ok(Double.isFinite(accumulatedHeight),"finite cumulative position");
        }
        ok(accumulatedHeight<0,"sustained pull-up cannot create perpetual ascent");
        ok(!DragonGlidePhysics.step(Double.NaN,0,0,0,0,1,true,false).active(),"invalid motion rejected");
        ok(DragonGlidePhysics.safeLanding(-.18),"ordinary glide safe");
        ok(!DragonGlidePhysics.safeLanding(-.28),"fast dive not automatically safe");
        System.out.println("Dragon glide physics audit passed: "+checks+" assertions");
    }
}
