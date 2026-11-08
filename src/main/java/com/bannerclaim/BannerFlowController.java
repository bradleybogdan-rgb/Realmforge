package com.bannerclaim;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** One shared A* brain; physical followers preserve corridor progress rather
 * than repeatedly chasing changing formation slots through obstacles. */
final class BannerFlowController {
    private BannerFlowController() {}
    private static final WeakHashMap<Mob,State> MEMBERS=new WeakHashMap<>();
    private static final class State {
        boolean initialized,followingRoute,hasRouteTarget,edgeSteering,slotApproachClear;
        double targetX,targetZ,routeBehind,targetBehind,leaderX,leaderZ;
        double sampleX,sampleZ;
        int side,stalled;
        long lastSample,expiry,nextReattach,changeSideAt,nextSlotProbe;
    }
    private static boolean clear(ServerLevel level,double x,double z,double y,double tx,double tz){
        double distance=Math.hypot(tx-x,tz-z);
        return distance<11.8 && RegimentSharedTerrainPlanner.clearCenterSegment(
            level,x,z,y,tx,tz);
    }
    /**
     * An unobstructed soldier must NOT be forced into a one-lane funnel just
     * because its moving formation slot is more than twelve blocks away.
     * Sample a short, collision-safe approach in that direction; recheck as
     * it travels, so distant walls still cause a real corridor detour.
     */
    private static boolean slotApproachClear(ServerLevel level,
                                             double x,double z,double y,
                                             double slotX,double slotZ){
        double dx=slotX-x,dz=slotZ-z,distance=Math.hypot(dx,dz);
        if(distance<.08)return true;
        double probe=BannerFlowRegroupPolicy.directProbeReach(distance);
        return clear(level,x,z,y,x+dx/distance*probe,z+dz/distance*probe);
    }

    private static boolean walk(ServerLevel level,Mob mob,double x,double y,double z,
                                double tx,double tz){
        double dx=tx-x,dz=tz-z,distance=Math.hypot(dx,dz);
        if(distance<.075)return true;
        // Followers can catch the center, but native collision/gravity and the
        // existing three-block assisted step rules remain authoritative.
        double stride=Math.min(distance,Math.min(.59,.36+distance*.030));
        double vx=dx/distance*stride,vz=dz/distance*stride;
        int bx=(int)Math.floor(x+vx),bz=(int)Math.floor(z+vz);
        int nextY=RegimentGroundHeight.near(level,bx,bz,y);
        if(nextY==Integer.MIN_VALUE)return false;
        double rise=nextY-y;
        if(rise>3.05 || rise< -3.25)return false;
        if(rise>1.35 && !RegimentSharedTerrainPlanner.assistedSlope(
            level,(int)Math.floor(x),(int)Math.floor(z),bx,bz,
            (int)Math.floor(y),nextY))return false;
        return RegimentFormationKernel.moveWithTerrainStep(level,mob,vx,vz,nextY);
    }
    private static void setRouteTarget(State s,double x,double z,double behind,long tick){
        s.targetX=x;s.targetZ=z;s.targetBehind=behind;
        s.hasRouteTarget=true;s.edgeSteering=false;s.expiry=tick+40;
    }
    /** Lock a waypoint until reached or physically blocked; never re-project
     * toward an unrelated part of a curved route on a seven-tick timer. */
    private static void chooseRouteTarget(ServerLevel level,RegimentTravelCorridor path,
                                          State s,double x,double y,double z,
                                          double lane,long tick){
        // Parallel lanes are valid only while they make forward progress.
        // Choosing a same-distance lateral point caused troops to circle or
        // pile up against a wall beside a narrow gate indefinitely.
        for(double advance:new double[]{3.4,2.2,1.2,.65}){
            double behind=Math.max(0,s.routeBehind-advance);
            RegimentTravelCorridor.Pose p=path.behind(behind);
            for(double laneScale:new double[]{1.0,.55,0.0}){
                double tx=p.x()+p.forwardZ()*lane*laneScale;
                double tz=p.z()-p.forwardX()*lane*laneScale;
                double distance=Math.hypot(tx-x,tz-z);
                if(distance<.5)continue;
                if(clear(level,x,z,y,tx,tz)){
                    setRouteTarget(s,tx,tz,behind,tick);
                    return;
                }
            }
        }
        // If the forward route is obstructed, rejoin at a reachable center
        // point BEFORE the bottleneck; don't keep a blocked parallel lane.
        for(double retreat:new double[]{1.8,3.4,5.5,8,11,16,22}){
            double behind=Math.min(520,s.routeBehind+retreat);
            RegimentTravelCorridor.Pose p=path.behind(behind);
            double distance=Math.hypot(p.x()-x,p.z()-z);
            if(distance<.55)continue;
            if(clear(level,x,z,y,p.x(),p.z())){
                setRouteTarget(s,p.x(),p.z(),behind,tick);
                return;
            }
        }
        // Shared path is temporarily occluded: slide along the wall rather
        // than stepping through stone or teleporting to the formation slot.
        RegimentTravelCorridor.Pose p=path.behind(Math.max(0,s.routeBehind-3.0));
        double dx=p.x()-x,dz=p.z()-z,norm=Math.hypot(dx,dz);
        if(norm<.001){dx=1;dz=0;norm=1;}
        dx/=norm;dz/=norm;
        for(double angle:new double[]{.48,.95,1.42,1.80,2.30,2.80,3.10}){
            double cos=Math.cos(angle),sin=Math.sin(angle)*s.side;
            double vx=dx*cos-dz*sin,vz=dx*sin+dz*cos;
            double tx=x+vx*2.6,tz=z+vz*2.6;
            if(clear(level,x,z,y,tx,tz)){
                s.targetX=tx;s.targetZ=tz;
                s.hasRouteTarget=true;s.edgeSteering=true;s.expiry=tick+10;
                return;
            }
        }
        s.targetX=x;s.targetZ=z;
        s.hasRouteTarget=false;s.edgeSteering=true;s.expiry=tick+4;
    }
    /** Called only for ordinary physical ground soldiers. Combat-controlled,
     * flying, oversized and riding entities use their existing locomotion. */
    static boolean follow(BannerAI.Company company,Mob mob,
                          double slotX,double slotZ,int slot,
                          double formationSide,long tick){
        if(company==null || company.center==null)return false;
        ServerLevel level=company.level;
        RegimentTravelCorridor path=company.corridor;
        Vec3 leader=company.center;
        double x=mob.getX(),y=mob.getY(),z=mob.getZ();
        State s=MEMBERS.computeIfAbsent(mob,unused->new State());
        if(!s.initialized){
            s.initialized=true;s.leaderX=leader.x;s.leaderZ=leader.z;
            s.routeBehind=path.nearestDistanceBehind(x,z,520);
            s.targetX=x;s.targetZ=z;s.sampleX=x;s.sampleZ=z;
            s.side=(slot&1)==0?1:-1;s.lastSample=tick;
        }
        double centerStep=Math.hypot(leader.x-s.leaderX,leader.z-s.leaderZ);
        if(centerStep>3.5){
            s.routeBehind=path.nearestDistanceBehind(x,z,520);
            s.hasRouteTarget=false;
        }else if(centerStep>.001){
            s.routeBehind=Math.min(520,s.routeBehind+centerStep);
        }
        s.leaderX=leader.x;s.leaderZ=leader.z;
        if(tick-s.lastSample>=16){
            double moved=Math.hypot(x-s.sampleX,z-s.sampleZ);
            double targetDist=Math.hypot(s.targetX-x,s.targetZ-z);
            s.stalled=(moved<.40 && targetDist>1.4)
                ?Math.min(12,s.stalled+1):Math.max(0,s.stalled-1);
            s.lastSample=tick;s.sampleX=x;s.sampleZ=z;
            if(s.stalled>=3 && tick>=s.changeSideAt){
                s.side=-s.side;s.changeSideAt=tick+55;
                s.expiry=0;s.hasRouteTarget=false;
            }
        }
        if(s.stalled>=3 && tick>=s.nextReattach){
            double measured=path.nearestDistanceBehind(x,z,520);
            if(Math.abs(measured-s.routeBehind)<14.0)
                s.routeBehind=Math.min(s.routeBehind,measured);
            s.nextReattach=tick+56;
        }
        double slotDist=Math.hypot(slotX-x,slotZ-z);
        double leaderDist=Math.hypot(leader.x-x,leader.z-z);
        // Physical separation is not a terrain blockage. A soldier a long
        // way behind on open ground must keep running toward THEIR OWN SLOT,
        // not collapse into a single-file line on the virtual center.
        if(tick>=s.nextSlotProbe || s.stalled>=3){
            s.slotApproachClear=slotApproachClear(
                level,x,z,y,slotX,slotZ);
            s.nextSlotProbe=tick+(s.followingRoute?5:8);
        }
        boolean canReform=BannerFlowRegroupPolicy.followFormation(
            s.slotApproachClear,s.stalled);
        if(canReform){
            s.followingRoute=false;s.hasRouteTarget=false;
            s.targetX=slotX;s.targetZ=slotZ;
            // Do not accumulate fictitious route lag for hours of straight
            // open-ground marching while following a reachable formation slot.
            s.routeBehind=Math.min(s.routeBehind,Math.max(0,leaderDist+2.0));
        }else{
            if(!s.followingRoute){
                // Re-project ONCE upon entering a bottleneck, not every seven
                // ticks while negotiating corners and gaps.
                s.routeBehind=path.nearestDistanceBehind(x,z,520);
                s.hasRouteTarget=false;
            }
            s.followingRoute=true;
            double targetDist=Math.hypot(s.targetX-x,s.targetZ-z);
            if(s.hasRouteTarget && !s.edgeSteering && targetDist<.85){
                s.routeBehind=Math.min(s.routeBehind,s.targetBehind);
                s.hasRouteTarget=false;
            }
            if(!s.hasRouteTarget || tick>=s.expiry || (s.edgeSteering && targetDist<.7))
                chooseRouteTarget(level,path,s,x,y,z,
                    BannerFlowRegroupPolicy.corridorSide(
                        formationSide,company.compressionBlend),tick);
        }
        if(!mob.getNavigation().isDone())mob.getNavigation().stop();
        boolean ok=walk(level,mob,x,y,z,s.targetX,s.targetZ);
        if(!ok){
            // Physical block collision is authoritative. Force a new local
            // clearance sample immediately; never keep chasing a blocked
            // formation slot using a cached open-ground decision.
            s.hasRouteTarget=false;s.expiry=tick+1;s.nextSlotProbe=tick;
            s.stalled=Math.min(12,s.stalled+1);
        }
        return true;
    }
}
