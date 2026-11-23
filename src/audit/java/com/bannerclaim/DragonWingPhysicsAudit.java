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
        check(DragonWingPhysics.deployment(-1)==0,"negative deployment");
        check(DragonWingPhysics.deployment(0)==0,"wings begin folded");
        check(DragonWingPhysics.deployment(4)==.5,"wings halfway unfolded");
        check(DragonWingPhysics.deployment(8)==1,"wings fully unfolded");
        check(DragonWingPhysics.deployment(80)==1,"wings never overdeploy");
        var early=DragonWingPhysics.advanceDeployed(true,true,false,1,.3,-.7,0,1,0,0);
        var fully=DragonWingPhysics.advanceDeployed(true,true,false,8,.3,-.7,0,1,0,0);
        check(early.motion().y()<fully.motion().y(),"early wing deployment is weaker");
        check(!early.stabilized(),"one last-second tap cannot prevent fall damage");
        // A fully unfolded membrane is NOT a magical one-tick fall cancel.
        // Even at deployment tick eight, a sudden initial -0.7 velocity
        // takes multiple simulation steps to reach a controlled descent.
        check(!fully.stabilized(),"instant full deployment cannot erase a fast fall");
        double fallingVelocity=-.7;
        boolean everStableEarly=false;
        boolean stableAfterRecovery=false;
        int controlledTicks=0;
        for(int tick=1;tick<=18;tick++){
            var frame=DragonWingPhysics.advanceDeployed(true,true,false,tick,
                .3,fallingVelocity,0,1,0,0);
            fallingVelocity=frame.motion().y();
            if(tick<8 && frame.stabilized())everStableEarly=true;
            if(frame.stabilized())controlledTicks++;
            if(tick==18)stableAfterRecovery=frame.stabilized();
        }
        check(!everStableEarly,"deploying wings cannot confer premature landing safety");
        check(stableAfterRecovery,"sustained deployment converges to controlled descent");
        check(controlledTicks>=6,"controlled descent can satisfy six-tick landing gate");
        var invalid=DragonWingPhysics.advanceDeployed(true,true,false,8,Double.NaN,-.6,0,1,0,0);
        check(!invalid.stabilized(),"nonfinite motion rejected");
        var folded=DragonWingPhysics.advance(false,false,false,0.1,-0.5,0.2,1,0,0);
        check(folded.mode()==Mode.FOLDED&&!folded.stabilized(),"folded unchanged");
        check(folded.motion().y()==-0.5,"folded fall untouched");
        var foldedGrip=DragonWingPhysics.advance(false,false,true,0.3,-0.7,0.2,1,0,0);
        check(foldedGrip.mode()==Mode.FOLDED&&!foldedGrip.stabilized(),"folded talons cannot brake descent");
        check(foldedGrip.motion().y()==-0.7,"folded grip preserves fall velocity");
        var foldedGripTimed=DragonWingPhysics.advanceDeployed(false,false,true,8,0.3,-0.7,0.2,1,0,0);
        check(foldedGripTimed.mode()==Mode.FOLDED&&!foldedGripTimed.stabilized(),"timed folded grip cannot stabilize");
        var directInvalid=DragonWingPhysics.advance(true,true,true,Double.NaN,-0.7,0,1,0,0);
        check(directInvalid.mode()==Mode.FOLDED&&!directInvalid.stabilized(),"direct nonfinite motion rejected");
        check(Double.isFinite(directInvalid.motion().x()),"direct nonfinite output sanitized");
        var gripEarly=DragonWingPhysics.advanceDeployed(true,false,true,0,0.3,-0.7,0.2,1,0,0);
        check(gripEarly.mode()==Mode.GRIPPING&&!gripEarly.stabilized(),"grip before unfurling cannot stabilize");
        var gripFast=DragonWingPhysics.advanceDeployed(true,false,true,8,0.3,-0.7,0.2,1,0,0);
        check(gripFast.mode()==Mode.GRIPPING&&!gripFast.stabilized(),"fresh fast grip cannot erase fall damage");
        var gripControlled=DragonWingPhysics.advanceDeployed(true,false,true,8,0.3,-0.15,0.2,1,0,0);
        check(gripControlled.mode()==Mode.GRIPPING&&!gripControlled.stabilized(),
            "stateless grip cannot independently certify prior controlled descent");
        var gripWithEvidence=DragonWingPhysics.advanceDeployed(true,false,true,8,
            0.3,-0.15,0.2,1,0,0,true);
        check(gripWithEvidence.mode()==Mode.GRIPPING&&gripWithEvidence.stabilized(),
            "caller-proven controlled grip can stabilize");
        var fastWithEvidence=DragonWingPhysics.advanceDeployed(true,false,true,8,
            0.3,-0.7,0.2,1,0,0,true);
        check(!fastWithEvidence.stabilized(),"fast grip denied even with stale caller evidence");
        var earlyWithEvidence=DragonWingPhysics.advanceDeployed(true,false,true,7,
            0.3,-0.15,0.2,1,0,0,true);
        check(!earlyWithEvidence.stabilized(),"incomplete deployment denied even with evidence");
        var gripAlmost=DragonWingPhysics.advanceDeployed(true,false,true,7,0.3,-0.15,0.2,1,0,0);
        check(!gripAlmost.stabilized(),"seven ticks cannot grant grip landing safety");
        // Regression: gripping brakes a dangerous fall on the first frame. A later
        // frame must not mistake that brake for an independently safe descent.
        var gripFirst=DragonWingPhysics.advanceDeployed(true,false,true,7,.3,-.7,.2,1,0,0);
        check(!gripFirst.stabilized(),"dangerous initial grip is not safe");
        var gripSecond=DragonWingPhysics.advanceDeployed(true,false,true,8,
            gripFirst.motion().x(),gripFirst.motion().y(),gripFirst.motion().z(),1,0,0);
        check(!gripSecond.stabilized(),
            "grip braking must not certify a dangerous fall on the following frame");
        var membranes=DragonWingPhysics.advance(true,false,false,0.1,-0.5,0.0,1,0,0);
        check(membranes.mode()==Mode.DEPLOYED,"manual membranes");
        check(membranes.motion().y()<0&&membranes.motion().y()>-0.5,
            "membranes reduce descent progressively, not instantly");
        var gliding=DragonWingPhysics.advance(true,true,false,0.1,-0.5,0.0,1,0,0);
        check(gliding.mode()==Mode.GLIDING,"glide engaged");
        check(gliding.motion().y()<0&&gliding.motion().y()>-0.5,
            "wing lift approaches steady glide over multiple frames");
        check(gliding.motion().x()>0.1,"forward momentum from glide");
        // Diving from an already stable glide must steepen the descent,
        // not merely increase horizontal speed.
        var levelGlide=DragonWingPhysics.advance(true,true,false,.4,-.09,0,1,0,0);
        var activeDive=DragonWingPhysics.advance(true,true,false,.4,-.09,0,1,-.8,0);
        check(activeDive.motion().y()<levelGlide.motion().y(),"dive increases descent from steady glide");
        check(activeDive.motion().x()>levelGlide.motion().x(),"dive builds horizontal momentum");
        var pullOut=DragonWingPhysics.advance(true,true,false,.4,-.2,0,1,0,0);
        check(pullOut.motion().y()>-.2,"leveling out recovers some lift");
        double transition=-.5;
        for(int tick=0;tick<24;tick++)
            transition=DragonWingPhysics.advance(true,true,false,.4,transition,0,1,0,0).motion().y();
        check(transition<0&&transition>=DragonWingPhysics.MIN_DESCENT-.001,
            "controlled descent converges without hovering");
        var gripping=DragonWingPhysics.advance(true,false,true,0.3,-0.7,0.2,1,0,0);
        check(gripping.mode()==Mode.GRIPPING,"talons grip");
        check(!gripping.stabilized(),"low-level grip brake cannot independently certify landing safety");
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
