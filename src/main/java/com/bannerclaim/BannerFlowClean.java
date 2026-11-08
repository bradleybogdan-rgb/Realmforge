package com.bannerclaim;

import dev.bannerpath.core.Grid.Pos;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Clean-slate BannerFlow.
 *
 * BannerAI supplies orders, the roster and combat authorization. NOTHING in
 * BannerAI's historical rigid wheel, compressed slots, or straggler-recovery
 * chain is consulted here. This class alone plans and moves a marching
 * regiment: one incremental center route, path-relative columns/rows, normal
 * Minecraft terrain collision. No teleportation and no per-entity A*.
 *
 * First milestone deliberately does not include artificial pushing, old
 * avoidance cooldowns, or a second turn solver. A genuine blockage pauses
 * the affected body; the entire unit does not chase a displaced fixed slot.
 */
final class BannerFlowClean {
    private BannerFlowClean() {}
    // Runtime branch, rather than a compile-time constant, keeps the dormant
    // legacy block compilable while we remove it in a separate cleanup pass.
    static boolean enabled(){return true;}
    static boolean readyForQueuedOrder(BannerAI.Company c,List<Mob> soldiers,long now){
        State s=STATES.get(c);
        if(s==null || s.arrivedAt==0)return false;
        // A dragged 12-column line naturally spans more than twelve blocks:
        // many perfectly placed members will be >6 blocks from its center.
        // Check their actual formation slots instead of center proximity.
        int quorum=(soldiers.size()*2+2)/3;
        return s.lastInRanks>=Math.max(1,quorum)
            || now-s.arrivedAt>=160;
    }
    private static final double NORMAL_SPEED=.29, CAMPAIGN_SPEED=.24;
    private static final WeakHashMap<BannerAI.Company, State> STATES=new WeakHashMap<>();

    private static final class Walker {
        double targetX,targetZ;
        long retryAt,nextOpenProbe,progressAt,nudgeUntil,nextNudgeAt;
        boolean obstructed,openClear;
        int ordinal=-1,stalledWindows,nudgeSide=1;
        double sampleX,sampleZ,sampleDistance,nudgeX,nudgeZ;
        // Continuous facing survives new orders: no last-step snap to final yaw.
        double facingAngle=Double.NaN;
        BannerFlowLayout.Offset slot;
        void assign(int member,BannerFlowLayout layout){
            if(slot==null || ordinal!=member){
                ordinal=member;
            }
            slot=layout.at(member);
        }
    }
    static final class State {
        boolean initialized,active;
        int destinationX,destinationZ,waypoint,failedSearches;
        boolean manual;
        double headX,headY,headZ,headingX,headingZ,arrivalBlend;
        List<Pos> route=List.of();
        RegimentSharedTerrainPlanner.Search search;
        RegimentTravelCorridor traveled=new RegimentTravelCorridor();
        long retryAt,arrivedAt,nextPrefixProbe,orderReceivedAt,
             firstHeadMoveAt,firstPhysicalMoveAt;
        double quickStartDistance;
        boolean routeProvisional;
        final Map<UUID,Walker> walkers=new HashMap<>();
        BannerFlowLayout layout;
        long obstacleChecks,successfulSteps,blockedSteps,earlyMoves,
             recoveryStarts,recoveryMoves;
        int lastInRanks,lastTightInRanks;
        double lastMaxDeploymentError;
    }
    /** Read-only access for the existing *global*, four-search scheduler. */
    static RegimentSharedTerrainPlanner.Search pending(BannerAI.Company c){
        State state=STATES.get(c);
        return state==null?null:state.search;
    }
    static void forget(BannerAI.Company c){STATES.remove(c);}
    private static double goalX(BannerAI.Company c){return c.manualOverride?c.targetX+.5:c.targetX;}
    private static double goalZ(BannerAI.Company c){return c.manualOverride?c.targetZ+.5:c.targetZ;}

    private static void init(BannerAI.Company c,State s){
        Vec3 center=c.center;
        s.headX=center.x;s.headY=center.y;s.headZ=center.z;
        s.headingX=Math.sin(c.heading);s.headingZ=Math.cos(c.heading);
        double norm=Math.max(.0001,Math.hypot(s.headingX,s.headingZ));
        s.headingX/=norm;s.headingZ/=norm;
        s.traveled.reset(s.headX,s.headZ,s.headingX,s.headingZ);
        s.initialized=true;
        s.destinationX=c.targetX;s.destinationZ=c.targetZ;s.manual=c.manualOverride;
        s.orderReceivedAt=c.level.getGameTime();
        s.firstHeadMoveAt=0;s.firstPhysicalMoveAt=0;
    }
    private static void newOrder(BannerAI.Company c,State s){
        s.destinationX=c.targetX;s.destinationZ=c.targetZ;s.manual=c.manualOverride;
        s.arrivalBlend=0;
        // Preserve the ACTUAL traveled path on turns and queued orders.
        // Never manufacture a rigid rotation or teleport a soldier.
        s.route=List.of();s.search=null;s.waypoint=0;s.retryAt=0;
        s.routeProvisional=false;s.nextPrefixProbe=0;
        s.failedSearches=0;s.arrivedAt=0;s.quickStartDistance=0;
        s.orderReceivedAt=c.level.getGameTime();
        s.firstHeadMoveAt=0;s.firstPhysicalMoveAt=0;
        for(Walker walker:s.walkers.values()){
            walker.nudgeUntil=0;walker.stalledWindows=0;
            walker.progressAt=0;walker.nextOpenProbe=0;
        }
    }
    private static void requestRoute(BannerAI.Company c,State s,long now){
        if(now<s.retryAt||s.search!=null)return;
        s.search=RegimentSharedTerrainPlanner.begin(c.level,
            s.headX,s.headZ,s.headY,goalX(c),goalZ(c),s.failedSearches>0);
        s.retryAt=now+20;
        if(s.search==null){
            s.failedSearches++;
            s.retryAt=now+30;
        }
    }
    /** Join the closest terrain-clear waypoint after walking an A* prefix.
     * Only the first 24 nodes can match; we must not jump through obstacles.
     */
    private static int nearestForwardWaypoint(BannerAI.Company c,State s,List<Pos> route){
        int result=-1;double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<Math.min(route.size(),24);i++){
            Pos p=route.get(i);
            double px=p.x()+.5,pz=p.z()+.5;
            double d=Math.hypot(px-s.headX,pz-s.headZ);
            if(d>5 || d>=best)continue;
            if(RegimentSharedTerrainPlanner.clearCenterSegment(
                c.level,s.headX,s.headZ,s.headY,px,pz)){
                best=d;result=i;
            }
        }
        return result;
    }
    /**
     * A new order must react on its FIRST simulation tick, even if A* has
     * thousands of cells left to examine. The short bootstrapping step is
     * independently terrain-checked, never a guessed path through unvisited
     * chunks. Limit this to the initial ~2.5 blocks while the incremental
     * shared A* search supplies the real route.
     */
    private static void quickStart(BannerAI.Company c,State s,long now,
                                   double gx,double gz){
        if(s.search==null || s.search.complete || s.quickStartDistance>=2.5)return;
        double dx=gx-s.headX,dz=gz-s.headZ,remaining=Math.hypot(dx,dz);
        if(remaining<.65)return;
        double step=Math.min(remaining,Math.min(2.5-s.quickStartDistance,
            (c.campaignRegiment?CAMPAIGN_SPEED:NORMAL_SPEED)
                *RegimentFormationRules.speed(c.formation)));
        if(step<.001)return;
        double nx=s.headX+dx/remaining*step,nz=s.headZ+dz/remaining*step;
        // Inspect more than a single sub-block step so we don't lead the
        // entire regiment up to the edge of an unseen cliff or wall.
        double probe=Math.min(1.8,remaining);
        double aheadX=s.headX+dx/remaining*probe;
        double aheadZ=s.headZ+dz/remaining*probe;
        if(!RegimentSharedTerrainPlanner.clearCenterSegment(c.level,
            s.headX,s.headZ,s.headY,aheadX,aheadZ))return;
        int bx=(int)Math.floor(nx),bz=(int)Math.floor(nz);
        int ground=RegimentGroundHeight.near(c.level,bx,bz,s.headY);
        if(ground==Integer.MIN_VALUE || ground-s.headY>3.05
            || s.headY-ground>3.1 ||
            (ground-s.headY>1.25 && !RegimentSharedTerrainPlanner.assistedSlope(
                c.level,(int)Math.floor(s.headX),(int)Math.floor(s.headZ),
                bx,bz,(int)Math.floor(s.headY),ground)))return;
        s.headX=nx;s.headZ=nz;s.headY=ground;
        s.headingX=dx/remaining;s.headingZ=dz/remaining;
        s.quickStartDistance+=step;
        s.traveled.record(nx,nz);
        if(s.firstHeadMoveAt==0)s.firstHeadMoveAt=now;
        s.earlyMoves++;
    }

    private static void advanceHead(BannerAI.Company c,State s,long now,boolean contact){
        double gx=goalX(c),gz=goalZ(c);
        if(!c.marching || (contact && !c.broken)){
            s.search=null;s.route=List.of();
            return;
        }
        double remaining=Math.hypot(gx-s.headX,gz-s.headZ);
        if(remaining<.65){
            if(s.arrivedAt==0)s.arrivedAt=now;
            s.search=null;s.route=List.of();
            return;
        }
        s.arrivedAt=0;
        if(s.search!=null && s.search.complete){
            var finished=s.search;
            s.search=null;
            s.routeProvisional=false;
            if(finished.route.isEmpty()){
                s.route=List.of();
                s.failedSearches++;
                s.retryAt=now+Math.min(50,10+s.failedSearches*5);
            }else{
                // Earlier search slices may already have moved the company
                // along its validated prefix. Join the completed route at
                // the nearest accessible forward cell, never walk back
                // through the original search's first waypoint.
                s.route=finished.route;
                s.waypoint=nearestForwardWaypoint(c,s,s.route);
                if(s.waypoint<0){
                    // The best A* route genuinely diverged while the leader
                    // was moving. Replan at the leader's REAL current position.
                    s.route=List.of();s.waypoint=0;s.retryAt=now+1;
                }
                s.failedSearches=finished.goalReached?0:1;
            }
        }
        if(s.search!=null && !s.search.complete && now>=s.nextPrefixProbe
            && (s.route.isEmpty() || s.waypoint>=s.route.size()-1)){
            s.nextPrefixProbe=now+5;
            // First 10 known-safe grid steps from the expanding A* tree.
            // No greedy straight-line guess and no additional search.
            List<Pos> preview=s.search.provisionalPrefix(10);
            if(!preview.isEmpty()){
                int resume=nearestForwardWaypoint(c,s,preview);
                if(resume>=0){
                    s.route=preview;s.waypoint=resume;
                    s.routeProvisional=true;
                }
            }
        }
        if(s.route.isEmpty()){
            requestRoute(c,s,now);
            // No 5-tick prefix polling delay for the very first movement.
            // The search begins now; walk only the immediately verified
            // local ground, then let the shared A* take over.
            quickStart(c,s,now,gx,gz);
            return;
        }
        while(s.waypoint<s.route.size()-1){
            Pos node=s.route.get(s.waypoint);
            if(Math.hypot(node.x()+.5-s.headX,node.z()+.5-s.headZ)>.62)break;
            Pos next=s.route.get(s.waypoint+1);
            if(!RegimentSharedTerrainPlanner.clearCenterSegment(c.level,
                s.headX,s.headZ,s.headY,next.x()+.5,next.z()+.5))break;
            s.waypoint++;
        }
        Pos node=s.route.get(Math.min(s.waypoint,s.route.size()-1));
        double tx=node.x()+.5,tz=node.z()+.5;
        double dx=tx-s.headX,dz=tz-s.headZ,dist=Math.hypot(dx,dz);
        if(s.waypoint==s.route.size()-1 && remaining<4.0 &&
            RegimentSharedTerrainPlanner.clearCenterSegment(c.level,
                s.headX,s.headZ,s.headY,gx,gz)){
            dx=gx-s.headX;dz=gz-s.headZ;dist=Math.hypot(dx,dz);
        }
        if(dist<.08){
            if(s.waypoint==s.route.size()-1){
                s.route=List.of();s.waypoint=0;
                if(!s.routeProvisional)s.retryAt=now+1;
            }else s.waypoint++;
            return;
        }
        double stride=Math.min(dist,(c.campaignRegiment?CAMPAIGN_SPEED:NORMAL_SPEED)
            *RegimentFormationRules.speed(c.formation));
        double nx=s.headX+dx/dist*stride,nz=s.headZ+dz/dist*stride;
        if(!RegimentSharedTerrainPlanner.clearCenterSegment(c.level,
            s.headX,s.headZ,s.headY,nx,nz)){
            s.route=List.of();s.waypoint=0;s.failedSearches++;s.retryAt=now+3;
            return;
        }
        int bx=(int)Math.floor(nx),bz=(int)Math.floor(nz);
        int floor=RegimentGroundHeight.near(c.level,bx,bz,s.headY);
        if(floor==Integer.MIN_VALUE || floor-s.headY>3.05 ||
            s.headY-floor>3.10 ||
            (floor-s.headY>1.25 && !RegimentSharedTerrainPlanner.assistedSlope(
                c.level,(int)Math.floor(s.headX),(int)Math.floor(s.headZ),bx,bz,
                (int)Math.floor(s.headY),floor))){
            s.route=List.of();s.waypoint=0;s.failedSearches++;s.retryAt=now+3;
            return;
        }
        s.headX=nx;s.headZ=nz;s.headY=floor;
        s.headingX=dx/dist;s.headingZ=dz/dist;
        if(s.firstHeadMoveAt==0)s.firstHeadMoveAt=now;
        s.traveled.record(nx,nz);
        if(s.routeProvisional)s.earlyMoves++;
        if(s.waypoint==s.route.size()-1 && Math.hypot(tx-nx,tz-nz)<.55){
            s.route=List.of();s.waypoint=0;
            if(!s.routeProvisional)s.retryAt=now+1;
        }
    }
    private static boolean shortClear(ServerLevel level,Mob soldier,
                                      double x,double z,double tx,double tz){
        double dist=Math.hypot(tx-x,tz-z);
        if(dist<.1)return true;
        double d=Math.min(dist,8.0);
        return RegimentSharedTerrainPlanner.clearCenterSegment(level,x,z,soldier.getY(),
            x+(tx-x)*d/dist,z+(tz-z)*d/dist);
    }
    private static boolean step(ServerLevel level,Mob mob,double tx,double tz){
        double dx=tx-mob.getX(),dz=tz-mob.getZ(),distance=Math.hypot(dx,dz);
        if(distance<.1)return true;
        double stride=Math.min(distance,Math.min(.56,.30+distance*.045));
        double vx=dx/distance*stride,vz=dz/distance*stride;
        int bx=(int)Math.floor(mob.getX()+vx),bz=(int)Math.floor(mob.getZ()+vz);
        int floor=RegimentGroundHeight.near(level,bx,bz,mob.getY());
        if(floor==Integer.MIN_VALUE || floor-mob.getY()>3.05 ||
            mob.getY()-floor>3.25)return false;
        if(floor-mob.getY()>1.35 && !RegimentSharedTerrainPlanner.assistedSlope(
            level,(int)Math.floor(mob.getX()),(int)Math.floor(mob.getZ()),
            bx,bz,(int)Math.floor(mob.getY()),floor))return false;
        return RegimentFormationKernel.moveWithTerrainStep(level,mob,vx,vz,floor);
    }
    /**
     * Normal terrain: each soldier retains a distinct column on their own
     * row of the shared path, including through turns. Only a genuine block
     * obstruction may narrow that individual lane. There are NO per-soldier
     * route searches, no rigid turning and no recovery-to-moving-slot loops.
     */
    private static void target(BannerAI.Company c,State s,Mob mob,
                               int ordinal,int width,Walker walker,long now){
        walker.assign(ordinal,s.layout);
        double behind=walker.slot.pathBehind(),side=walker.slot.side();
        RegimentTravelCorridor.Pose pose=s.traveled.behind(behind);
        BannerFlowSlots.Target open=BannerFlowSlots.target(pose,side,1.0);
        // Deployment is a STABLE world-space assignment, not a constantly
        // rotating/blended waypoint. Once the head reaches its destination,
        // every member walks physically into its unique slot at the requested
        // drag heading. The previous interpolation repeatedly moved their
        // targets for ~60 ticks while the virtual heading turned, causing
        // soldiers to orbit, crowd and never line up with the client ghost.
        double x=open.x(),z=open.z();
        if(s.arrivalBlend>0){
            double heading=(c.finalHeading!=null
                && Double.isFinite(c.finalHeading))
                ?c.finalHeading:Math.atan2(s.headingX,s.headingZ);
            BannerFlowSlots.Target finished=BannerFlowLayout.atHeading(
                goalX(c),goalZ(c),heading,side,walker.slot.depth());
            x=finished.x();z=finished.z();
        }
        // In open fields the sample is valid for several ticks. The next
        // physical stride is still collision checked every tick; no soldier
        // can walk through a newly placed block because of this cache.
        if(now>=walker.nextOpenProbe){
            walker.openClear=shortClear(c.level,mob,mob.getX(),mob.getZ(),x,z);
            walker.nextOpenProbe=now+(walker.openClear?7:3);
        }
        if(walker.openClear){
            walker.obstructed=false;walker.targetX=x;walker.targetZ=z;
            return;
        }
        s.obstacleChecks++;
        // Find a short, locally reachable point on the SAME history, not
        // another pathfinder, and never silently walk through a wall.
        if(now>=walker.retryAt){
            for(double distance:new double[]{behind+2,behind+4,behind+7,behind+10,behind+15,behind+22}){
                RegimentTravelCorridor.Pose old=s.traveled.behind(distance);
                for(double squeeze:new double[]{1.0,.5,0.0}){
                    BannerFlowSlots.Target candidate=BannerFlowSlots.target(old,side,squeeze);
                    if(Math.hypot(candidate.x()-mob.getX(),
                        candidate.z()-mob.getZ())<.4)continue;
                    if(shortClear(c.level,mob,mob.getX(),mob.getZ(),
                        candidate.x(),candidate.z())){
                        walker.targetX=candidate.x();walker.targetZ=candidate.z();
                        walker.obstructed=true;walker.retryAt=now+8;
                        return;
                    }
                }
            }
            walker.retryAt=now+8;
        }
        walker.obstructed=true;
    }
    /**
     * Short, physical recovery only for soldiers that have stopped making
     * progress for two 20-tick windows. Nothing repositions the entity.
     * A soldier may slip around a tree, use the shared traveled corridor,
     * or simply wait for the terrain to clear. No individual A*.
     */
    private static BannerFlowNudge.Point recover(BannerAI.Company c,State state,
            Mob mob,Walker walker,double desiredX,double desiredZ,long now){
        double x=mob.getX(),z=mob.getZ();
        double error=Math.hypot(desiredX-x,desiredZ-z);
        if(walker.progressAt==0){
            walker.progressAt=now;
            walker.sampleX=x;walker.sampleZ=z;walker.sampleDistance=error;
            walker.nudgeSide=(walker.ordinal&1)==0?1:-1;
            return null;
        }
        if(now-walker.progressAt>=20){
            double moved=Math.hypot(x-walker.sampleX,z-walker.sampleZ);
            boolean stuck=BannerFlowNudge.stalled(moved,walker.sampleDistance,error);
            walker.stalledWindows=stuck
                ?Math.min(8,walker.stalledWindows+1)
                :Math.max(0,walker.stalledWindows-2);
            walker.progressAt=now;
            walker.sampleX=x;walker.sampleZ=z;walker.sampleDistance=error;
            if(walker.stalledWindows==0 && shortClear(
                    c.level,mob,x,z,desiredX,desiredZ)){
                walker.nudgeUntil=0;
            }
        }
        if(walker.nudgeUntil>now){
            if(Math.hypot(walker.nudgeX-x,walker.nudgeZ-z)>.7)
                return new BannerFlowNudge.Point(walker.nudgeX,walker.nudgeZ);
            walker.nudgeUntil=0;
        }
        if(walker.stalledWindows<2 || now<walker.nextNudgeAt)return null;
        walker.nextNudgeAt=now+20;
        if(walker.stalledWindows>=3)walker.nudgeSide=-walker.nudgeSide;
        // Try shallow bypass first; a tree or fence post generally needs
        // only 2-3 blocks of lateral freedom. The opposite side follows
        // on the next recovery attempt if the chosen side doesn't progress.
        for(double angle:new double[]{.48,.88,1.25,1.60,2.05}){
            var candidate=BannerFlowNudge.around(
                x,z,desiredX,desiredZ,walker.nudgeSide,angle,2.8);
            if(shortClear(c.level,mob,x,z,candidate.x(),candidate.z())){
                walker.nudgeX=candidate.x();walker.nudgeZ=candidate.z();
                walker.nudgeUntil=now+18;state.recoveryStarts++;
                return candidate;
            }
        }
        // For an actual separated straggler, rejoin a nearby *known*
        // traversed centerline segment. Reproject only after repeated
        // stalls; do not scan history every marching tick.
        double along=state.traveled.nearestDistanceBehind(x,z,520);
        double side=walker.slot==null?0:walker.slot.side();
        for(double advance:new double[]{3.5,1.8,.0,-2.0,-4.0,-7.0}){
            var pose=state.traveled.behind(Math.max(0,along-advance));
            for(double scale:new double[]{1.0,.5,0.0}){
                var target=BannerFlowSlots.target(pose,side,scale);
                double distance=Math.hypot(target.x()-x,target.z()-z);
                if(distance<.8||distance>8.5)continue;
                if(shortClear(c.level,mob,x,z,target.x(),target.z())){
                    walker.nudgeX=target.x();walker.nudgeZ=target.z();
                    walker.nudgeUntil=now+28;state.recoveryStarts++;
                    return new BannerFlowNudge.Point(target.x(),target.z());
                }
            }
        }
        return null; // Do not teleport, force through a wall or walk off a cliff.
    }

    static final class Result {
        final boolean arrived;
        final int inRanks;
        Result(boolean arrived,int inRanks){this.arrived=arrived;this.inRanks=inRanks;}
    }
    static Result tick(BannerAI.Company c,List<Mob> soldiers,boolean contact,long now){
        State s=STATES.computeIfAbsent(c,ignored->new State());
        if(!s.initialized)init(c,s);
        if(s.destinationX!=c.targetX||s.destinationZ!=c.targetZ||s.manual!=c.manualOverride)
            newOrder(c,s);
        if(s.layout==null || s.layout.columns!=c.columns
            || s.layout.size()!=c.originalCount
            || !s.layout.formation.equals(c.formation)){
            s.layout=BannerFlowLayout.build(c.formation,c.columns,c.originalCount);
        }
        advanceHead(c,s,now,contact);
        double centerRemaining=Math.hypot(goalX(c)-s.headX,goalZ(c)-s.headZ);
        boolean arrived=centerRemaining<.65;
        // Once a dragged company is on its final short approach, lock its
        // destination slots EARLY so nobody has to stop, wait for the center
        // marker, then begin a sequence of last-second tiny corrections.
        // This is a one-way latch per order: the goal and target heading are
        // exact and STABLE, not interpolated and not recomputed every tick.
        if(s.arrivalBlend==0 && (arrived ||
            (c.manualOverride && c.finalHeading!=null
            && Double.isFinite(c.finalHeading) && !contact
            && centerRemaining<3.5))){
            s.arrivalBlend=1.0;
            for(Walker walker:s.walkers.values())walker.nextOpenProbe=0;
        }
        if(arrived && c.finalHeading!=null && Double.isFinite(c.finalHeading)){
            s.headingX=Math.sin(c.finalHeading);
            s.headingZ=Math.cos(c.finalHeading);
        }
        c.center=new Vec3(s.headX,s.headY,s.headZ);
        c.heading=Math.atan2(s.headingX,s.headingZ);
        c.angularStep=0;
        int inRanks=0,tightInRanks=0,width=Math.max(1,c.columns);
        double maxDeploymentError=0;
        Set<UUID> alive=new HashSet<>();
        for(int i=0;i<c.orderedSlots.length;i++){
            UUID id=c.orderedSlots[i];
            if(id==null||c.confirmedCasualties.contains(id))continue;
            var entity=c.level.getEntity(id);
            if(!(entity instanceof Mob mob)||!mob.isAlive())continue;
            alive.add(id);
            if(mob.isPassenger()||c.nativeCombatants.contains(id))continue;
            Walker walker=s.walkers.computeIfAbsent(id,ignored->new Walker());
            target(c,s,mob,i,width,walker,now);
            double ax=walker.targetX,az=walker.targetZ;
            double errorSq=mob.distanceToSqr(ax,mob.getY(),az);
            if(errorSq<9.0)inRanks++;
            if(s.arrivalBlend>0){
                if(errorSq<1.0)tightInRanks++;
                maxDeploymentError=Math.max(maxDeploymentError,Math.sqrt(errorSq));
            }
            if(!mob.isPassenger() && !c.nativeCombatants.contains(id)
                && !MobUnitBridge.hasFlightController(mob)){
                BannerFlowNudge.Point nudge=recover(c,s,mob,walker,ax,az,now);
                if(nudge!=null){
                    ax=nudge.x();az=nudge.z();s.recoveryMoves++;
                }
            }
            if(MobUnitBridge.hasFlightController(mob)){
                RegimentMobMovement.followFlying(c.level,mob,ax,az);
            }else if(mob.getBbWidth()>1.6||mob.getBbHeight()>3.2){
                RegimentMobMovement.followLarge(c.level,mob,ax,az,(now+i)%20==0);
            }else{
                BannerAI.markFlowControlled(id);
                if(!mob.getNavigation().isDone())mob.getNavigation().stop();
                double towardX=ax-mob.getX(),towardZ=az-mob.getZ();
                if(step(c.level,mob,ax,az)){
                    s.successfulSteps++;
                    if(s.firstPhysicalMoveAt==0 &&
                        Math.hypot(towardX,towardZ)>.15)
                        s.firstPhysicalMoveAt=now;
                    // Facing is handled below, even when this tick is a
                    // stationary or collision-blocked step. Do not snap yaw.
                }else{
                    s.blockedSteps++;
                    walker.openClear=false;
                    walker.nextOpenProbe=now+1;
                    walker.retryAt=now+1;
                }
                // Begin turning while closing the last few blocks of a
                // deployment. Do NOT interpolate slot positions: they remain
                // precisely where the blue ghost put them.
                double travelFacing=Math.hypot(towardX,towardZ)>.12
                    ?Math.atan2(towardX,towardZ)
                    :Math.atan2(s.headingX,s.headingZ);
                double finalFacing=c.finalHeading!=null
                    && Double.isFinite(c.finalHeading)
                    ?c.finalHeading:Math.atan2(s.headingX,s.headingZ);
                double desiredFacing=s.arrivalBlend>0
                    ?BannerFlowLayout.arrivalFacing(travelFacing,finalFacing,
                        Math.hypot(ax-mob.getX(),az-mob.getZ()))
                    :travelFacing;
                if(!Double.isFinite(walker.facingAngle))
                    walker.facingAngle=travelFacing;
                walker.facingAngle=BannerFlowLayout.approachHeading(
                    walker.facingAngle,desiredFacing,Math.toRadians(9));
                BannerAI.faceFlowSoldier(mob,
                    Math.sin(walker.facingAngle),Math.cos(walker.facingAngle));
                mob.fallDistance=0;
            }
            c.formationIndividualTicks++;
        }
        s.walkers.keySet().retainAll(alive);
        s.lastInRanks=inRanks;s.lastTightInRanks=tightInRanks;
        s.lastMaxDeploymentError=maxDeploymentError;
        c.inRanksThisTick=inRanks;
        return new Result(arrived,inRanks);
    }
    static String debug(BannerAI.Company c){
        State s=STATES.get(c);
        if(s==null)return "flow=uninitialized";
        return "flow=head("+s.headX+","+s.headZ+")"
            +",routeNodes="+s.route.size()+",waypoint="+s.waypoint
            +",earlyPrefix="+s.routeProvisional
            +",earlyMoves="+s.earlyMoves
            +",orderToHeadTicks="+(s.firstHeadMoveAt==0?-1:
                s.firstHeadMoveAt-s.orderReceivedAt)
            +",orderToPhysicalTicks="+(s.firstPhysicalMoveAt==0?-1:
                s.firstPhysicalMoveAt-s.orderReceivedAt)
            +",pending="+(s.search!=null)+",members="+s.walkers.size()
            +",formation="+(s.layout==null?"none":s.layout.formation)
            +",frontage="+(s.layout==null?0:s.layout.columns)
            +",deploying="+(s.arrivalBlend>0)
            +",finalHeading="+(c.finalHeading==null?"route":c.finalHeading)
            +",finalExactSlots="+s.lastTightInRanks+"/"+s.walkers.size()
            +",maxSlotError="+s.lastMaxDeploymentError
            +",inRanks="+s.lastInRanks+",obstacleChecks="+s.obstacleChecks
            +",moves="+s.successfulSteps+",blocked="+s.blockedSteps
            +",recoveryStarts="+s.recoveryStarts
            +",recoveryMoves="+s.recoveryMoves;
    }
}
