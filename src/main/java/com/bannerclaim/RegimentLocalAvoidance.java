package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lightweight, collision-checked local steering for the minority of regiment
 * members blocked by trees, buildings, fences, boulders, rock faces, etc.
 *
 * No per-soldier A*, no chunk tickets, no teleports. A persistent side choice
 * lets a soldier follow an obstacle's edge instead of oscillating into it.
 * A clear direct approach returns control to the existing formation follower.
 */
final class RegimentLocalAvoidance {
    private RegimentLocalAvoidance(){}
    static final class State {
        int side,age,failedSteps,cachedTicks;
        boolean finished;
        double headingX,headingZ;
        State(int initialSide){side=initialSide;}
    }

    static State start(Mob mob){
        return new State((mob.getUUID().getLeastSignificantBits()&1L)==0L?1:-1);
    }

    /** Returns an alternate horizontal step or null to resume direct slot motion.
     * Collision probes run only for already obstructed soldiers, and a successful
     * heading is reused for several ticks to avoid repeated fan scans.
     */
    static Vec3 step(ServerLevel level,Mob mob,double targetX,double targetZ,double speed,State state){
        double dx=targetX-mob.getX(),dz=targetZ-mob.getZ();
        double distance=Math.hypot(dx,dz);
        if(distance<1.1){state.finished=true;return null;}
        state.age++;
        double directX=dx/distance,directZ=dz/distance;
        // Test a little farther than a single walking step: otherwise the
        // soldier re-enters the wall as soon as its immediate step looks clear.
        if(state.age>=6 && state.age%8==0
            && canProbe(level,mob,directX,directZ,1.55)){
            state.finished=true;return null;
        }
        if(state.cachedTicks>0){
            state.cachedTicks--;
            // Entity.move/MoveControl still resolves actual block collisions.
            // Cached steering only skips repeated expensive probe fans.
            if(state.headingX!=0||state.headingZ!=0)
                return new Vec3(state.headingX*speed,0,state.headingZ*speed);
            return null;
        }
        state.cachedTicks=0;
        RegimentAvoidanceMath.Choice choice=RegimentAvoidanceMath.choose(dx,dz,state.side,
            (x,z)->canProbe(level,mob,x,z,1.05));
        if(choice==null){
            state.headingX=0;state.headingZ=0;state.cachedTicks=5;
            return null;
        }
        state.side=choice.side();
        state.headingX=choice.directionX();state.headingZ=choice.directionZ();
        state.cachedTicks=5;
        return new Vec3(state.headingX*speed,0,state.headingZ*speed);
    }

    static void recordStep(State state,double moved){
        if(moved>.045){state.failedSteps=0;return;}
        if(++state.failedSteps>=7){
            // A concave corner or dead end may require the opposite side.
            state.side=-state.side;
            state.failedSteps=0;state.cachedTicks=0;
        }
    }

    /** Block collision + terrain safety, never a world-spanning path query.
     * The height bound prevents shortcuts across roofs, cliffs and deep holes.
     * getBlockCollisions intentionally ignores fellow soldiers' entity hitboxes;
     * existing formation/other-regiment collision rules remain authoritative.
     */
    private static boolean canProbe(ServerLevel level,Mob mob,double directionX,double directionZ,double reach){
        double x=mob.getX()+directionX*reach,z=mob.getZ()+directionZ*reach;
        int bx=Mth.floor(x),bz=Mth.floor(z);
        if(!level.hasChunk(bx>>4,bz>>4))return false;
        int ground=RegimentGroundHeight.near(level,bx,bz,mob.getY());
        if(ground==Integer.MIN_VALUE)return false;
        double rise=ground-mob.getY();
        // Regiment infantry can physically climb three-block battlements,
        // so their bounded local recovery must ALSO allow stepping off such
        // battlements onto solid ground. The old -2.4 check rejected every
        // escape direction from a three-high wall and trapped soldiers on
        // top indefinitely. Never allow an unchecked deep cliff drop.
        if(rise>1.25 || rise< -3.35)return false;
        BlockPos feet=BlockPos.containing(x,mob.getY(),z);
        if(!level.getFluidState(feet).isEmpty()
            || !level.getFluidState(feet.below()).isEmpty())return false;
        double lift=rise>.35?Math.min(1.2,rise):0;
        AABB swept=mob.getBoundingBox().move(0,lift,0)
            .expandTowards(directionX*reach,0,directionZ*reach);
        return !level.getBlockCollisions(mob,swept).iterator().hasNext();
    }
}
