package com.bannerclaim;
import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
import com.bannerclaim.ascendancy.ability.DragonWingPhysics.Mode;

public final class DragonWingPhysicsAudit {
    private static int count;
    private static void check(boolean ok,String message){count++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(!DragonWingPhysics.canDeploy(false,true,false,false,false,false,false),"non-dragon excluded");
        check(!DragonWingPhysics.canDeploy(true,false,false,false,false,false,false),"no membranes excluded");
        check(!DragonWingPhysics.canDeploy(true,true,true,false,false,false,false),"ground excluded");
        check(!DragonWingPhysics.canDeploy(true,true,false,true,false,false,false),"liquid excluded");
        check(!DragonWingPhysics.canDeploy(true,true,false,false,true,false,false),"elytra excluded");
        check(!DragonWingPhysics.canDeploy(true,true,false,false,false,true,false),"vehicle excluded");
        check(!DragonWingPhysics.canDeploy(true,true,false,false,false,false,true),"spectator excluded");
        check(DragonWingPhysics.canDeploy(true,true,false,false,false,false,false),"ordinary falling allowed");
        var folded=DragonWingPhysics.advance(false,false,false,0.1,-0.5,0.2,1,0,0);
        check(folded.mode()==Mode.FOLDED&&!folded.stabilized(),"folded unchanged");
        check(folded.motion().y()==-0.5,"folded fall untouched");
        var membranes=DragonWingPhysics.advance(true,false,false,0.1,-0.5,0.0,1,0,0);
        check(membranes.mode()==Mode.DEPLOYED,"manual membranes");
        check(membranes.motion().y()<=0&&membranes.motion().y()>=-0.18,"safe controlled descent");
        var gliding=DragonWingPhysics.advance(true,true,false,0.1,-0.5,0.0,1,0,0);
        check(gliding.mode()==Mode.GLIDING,"glide engaged");
        check(gliding.motion().y()<=0&&gliding.motion().y()>=-0.075,"glide descent");
        check(gliding.motion().x()>0.1,"forward momentum from glide");
        var gripping=DragonWingPhysics.advance(true,false,true,0.3,-0.7,0.2,1,0,0);
        var gripWithoutWings=DragonWingPhysics.advance(false,false,true,0.3,-0.7,0.2,1,0,0);
        check(gripWithoutWings.mode()==Mode.GRIPPING&&gripWithoutWings.stabilized(),
            "talons do not depend on wing deployment");
        check(gripping.mode()==Mode.GRIPPING,"talons grip");
        check(gripping.motion().y()>=-0.105,"gripping brakes vertical motion");
        var rising=DragonWingPhysics.advance(true,true,false,0.2,0.2,0.0,1,-0.5,0);
        check(rising.motion().y()==0.2,"no unnatural acceleration while rising");
        var diving=DragonWingPhysics.advance(true,true,false,0.1,-0.6,0.0,1,-0.8,0);
        check(diving.motion().y()<gliding.motion().y(),"diving steeper than level glide");
        double vx=0.61,vz=0.2,vy=-0.3;
        for(int i=0;i<300;i++){
            var state=DragonWingPhysics.advance(true,true,false,vx,vy,vz,1,0,1);
            vx=state.motion().x();vy=state.motion().y();vz=state.motion().z();
            check(Double.isFinite(vx)&&Double.isFinite(vy)&&Double.isFinite(vz),"finite vector");
            check(Math.hypot(vx,vz)<=DragonWingPhysics.MAX_HORIZONTAL+0.000001,"horizontal bounded");
            check(vy<0,"no infinite hovering");
        }
        System.out.println("Dragon Wing Physics audit passed: "+count+" assertions");
    }
}
