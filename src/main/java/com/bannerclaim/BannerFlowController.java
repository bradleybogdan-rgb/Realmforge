package com.bannerclaim;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Single shared pathfinding brain with fluid, terrain-colliding followers.
 * BannerAI owns the one A* route and virtual center. No soldier performs
 * individual A* searches or is teleported to a formation slot.
 */
final class BannerFlowController {
    private BannerFlowController() {}

    private static final WeakHashMap<Mob, State> MEMBERS = new WeakHashMap<>();
    private static final class State {
        double targetX,targetZ,checkX,checkZ;
        long nextSample=-1,lastCheck,turnAgain;
        int side,stalled;
    }
    private static boolean visible(ServerLevel level,double x,double z,double y,
                                   double targetX,double targetZ) {
        return Math.hypot(targetX-x,targetZ-z)<=11.75
            && RegimentSharedTerrainPlanner.clearCenterSegment(
                level,x,z,y,targetX,targetZ);
    }
    private static boolean move(ServerLevel level,Mob soldier,double x,double y,double z,
                                double tx,double tz) {
        double dx=tx-x,dz=tz-z, distance=Math.hypot(dx,dz);
        if(distance<.08)return true;
        double stride=Math.min(distance,Math.min(.58,.25+distance*.045));
        double vx=dx/distance*stride,vz=dz/distance*stride;
        int bx=(int)Math.floor(x+vx),bz=(int)Math.floor(z+vz);
        int nextY=RegimentGroundHeight.near(level,bx,bz,y);
        if(nextY==Integer.MIN_VALUE)return false;
        double rise=nextY-y;
        if(rise>3.05||rise< -3.25)return false;
        if(rise>1.35 && !RegimentSharedTerrainPlanner.assistedSlope(
            level,(int)Math.floor(x),(int)Math.floor(z),bx,bz,
            (int)Math.floor(y),nextY))return false;
        return RegimentFormationKernel.moveWithTerrainStep(level,soldier,vx,vz,nextY);
    }
    /** Called only for ordinary ground units, after the combat/flying/large/
     * passenger movement branches have already been selected by BannerAI. */
    static boolean follow(BannerAI.Company company,Mob soldier,
                          double slotX,double slotZ,int slot,long now) {
        if(company==null||company.center==null)return false;
        ServerLevel level=company.level;
        Vec3 center=company.center;
        double x=soldier.getX(),y=soldier.getY(),z=soldier.getZ();
        State state=MEMBERS.computeIfAbsent(soldier,unused->new State());
        if(state.nextSample<0){
            state.side=(slot&1)==0?1:-1;
            state.checkX=x;state.checkZ=z;state.lastCheck=now;
        }
        if(now-state.lastCheck>=16){
            double traveled=Math.hypot(x-state.checkX,z-state.checkZ);
            double error=Math.hypot(state.targetX-x,state.targetZ-z);
            state.stalled=(traveled<.34 && error>1.5)
                ?Math.min(12,state.stalled+1):0;
            state.checkX=x;state.checkZ=z;state.lastCheck=now;
        }
        // Bounded collision probes on a 7-tick cadence normally; obstructed
        // units probe every 3 ticks. No independent mob pathfinder ever runs.
        if(state.nextSample<0||now>=state.nextSample){
            state.nextSample=now+(state.stalled>0?3:7);
            double slotDistance=Math.hypot(slotX-x,slotZ-z);
            double centerDistance=Math.hypot(center.x-x,center.z-z);
            boolean slotVisible=visible(level,x,z,y,slotX,slotZ);
            state.targetX=slotX;state.targetZ=slotZ;
            if(!slotVisible||(slotDistance>=3.4&&centerDistance>=5)){
                boolean routed=false;
                RegimentTravelCorridor history=company.corridor;
                if(history!=null && history.recordedPoints()>1){
                    double behind=history.nearestDistanceBehind(x,z,520);
                    for(double advance:new double[]{5.0,3.2,1.8,.65,0,-1.5,-3.0,-5.5,-8}){
                        double d=Math.max(0,behind-advance);
                        RegimentTravelCorridor.Pose pose=history.behind(d);
                        if(Math.hypot(pose.x()-x,pose.z()-z)<.45)continue;
                        if(visible(level,x,z,y,pose.x(),pose.z())){
                            state.targetX=pose.x();state.targetZ=pose.z();
                            routed=true;break;
                        }
                    }
                }
                if(!routed&&!slotVisible){
                    // Maintain an edge choice and slide around geometry,
                    // instead of oscillating into the same blocked slot.
                    double dx=slotX-x,dz=slotZ-z;
                    double norm=Math.hypot(dx,dz);
                    if(norm<.001){dx=center.x-x;dz=center.z-z;norm=Math.hypot(dx,dz);}
                    if(norm<.001){dx=1;dz=0;norm=1;}
                    dx/=norm;dz/=norm;
                    boolean found=false;
                    for(double turn:new double[]{.55,1.10,1.55,2.10,2.65,3.14}){
                        double sin=Math.sin(turn)*state.side,cos=Math.cos(turn);
                        double vx=dx*cos-dz*sin,vz=dx*sin+dz*cos;
                        double tx=x+vx*2.4,tz=z+vz*2.4;
                        if(visible(level,x,z,y,tx,tz)){
                            state.targetX=tx;state.targetZ=tz;
                            found=true;break;
                        }
                    }
                    if(!found){
                        state.side=-state.side;state.targetX=x;state.targetZ=z;
                    }
                }
            }
        }
        if(!soldier.getNavigation().isDone())soldier.getNavigation().stop();
        boolean ok=move(level,soldier,x,y,z,state.targetX,state.targetZ);
        if(!ok){
            state.nextSample=now+1;
            state.stalled=Math.min(12,state.stalled+1);
        }
        if(state.stalled>=3&&now>=state.turnAgain){
            state.side=-state.side;
            state.nextSample=now+1;state.turnAgain=now+24;
        }
        return true;
    }
}
