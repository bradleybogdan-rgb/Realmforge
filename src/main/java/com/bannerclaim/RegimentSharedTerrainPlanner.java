package com.bannerclaim;

import dev.bannerpath.core.Grid.Pos;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

/** Cooperative, bounded terrain search using the same grid, slope rules and
 * incremental budget as Regiment Lab. One search per regiment, not per soldier.
 * All sampling occurs on the server thread and never loads new chunks. */
final class RegimentSharedTerrainPlanner {
    // One-block cells are important near trunks: sampling only every second
    // block can accept a center lane whose adjacent one-block cell is solid.
    private static final int GRID=1, RADIUS=48, BUDGET=1900, PER_TICK=80;
    // Escalate ONLY after a blocked or stalled center route. Ordinary marching
    // keeps the old small search footprint and the same per-tick CPU budget.
    private static final int DETOUR_RADIUS=96, DETOUR_BUDGET=12000;
    private static final int[][] DIRECTIONS={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private record Node(int x,int z,int h,double cost,double estimate,Node parent) {}
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    static final class Search {
        final ServerLevel level;
        final int startX,startZ,goalX,goalZ,radius,budget;
        final PriorityQueue<Node> open=new PriorityQueue<>(Comparator.comparingDouble(n->n.cost+n.estimate));
        final Map<Long,Double> best=new HashMap<>();
        final Map<Long,Integer> heights=new HashMap<>();
        Node closest;
        int expanded;
        boolean complete,goalReached;
        List<Pos> route=List.of();
        Search(ServerLevel level,int sx,int sz,int gx,int gz,int h,int radius,int budget){
            this.level=level;this.radius=radius;this.budget=budget;
            startX=sx;startZ=sz;goalX=gx;goalZ=gz;
            Node first=new Node(sx,sz,h,0,Math.hypot(gx-sx,gz-sz),null);
            closest=first;open.add(first);best.put(key(sx,sz),0.0);
        }
        int height(int x,int z,double reference){
            int band=(int)Math.floor(reference/4);
            long cacheKey=BlockPos.asLong(x,band,z);
            Integer value=heights.get(cacheKey);
            if(value!=null)return value;
            int h=RegimentGroundHeight.near(level,x,z,reference);
            heights.put(cacheKey,h);return h;
        }
        boolean slope(int x,int z,int nx,int nz,int low,int high){
            return RegimentSharedTerrainPlanner.assistedSlope(level,x,z,nx,nz,low,high);
        }
        boolean traverse(int x,int z,int nx,int nz,double reference){
            int steps=Math.max(Math.abs(nx-x),Math.abs(nz-z));
            int h=height(x,z,reference),lastX=x,lastZ=z;
            if(h==Integer.MIN_VALUE)return false;
            for(int i=1;i<=steps;i++){
                int px=x+(nx-x)*i/steps,pz=z+(nz-z)*i/steps;
                int next=height(px,pz,h);
                if(next==Integer.MIN_VALUE||!slope(lastX,lastZ,px,pz,h,next))return false;
                h=next;lastX=px;lastZ=pz;
            }
            return true;
        }
        private void finish(Node end){
            complete=true;
            if(end==null||end.parent==null)return;
            ArrayDeque<Pos> result=new ArrayDeque<>();
            for(Node node=end;node!=null&&node.parent!=null;node=node.parent)
                result.addFirst(new Pos(node.x*GRID,node.h,node.z*GRID));
            route=List.copyOf(result);
        }
        /**
         * Safe, speculative FIRST segment of the already expanding A* tree.
         * Nodes are connected by validated terrain transitions. This permits
         * the physical regiment to start moving before a distant goal search
         * finishes; it never guesses a straight line through unsearched land.
         * The caller may consume at most a short prefix until planning ends.
         */
        List<Pos> provisionalPrefix(int maxSteps){
            if(complete)return route;
            if(closest==null||closest.parent==null || maxSteps<1)return List.of();
            ArrayDeque<Pos> candidate=new ArrayDeque<>();
            for(Node node=closest;node!=null&&node.parent!=null;node=node.parent)
                candidate.addFirst(new Pos(node.x*GRID,node.h,node.z*GRID));
            if(candidate.isEmpty())return List.of();
            ArrayList<Pos> head=new ArrayList<>(Math.min(maxSteps,candidate.size()));
            for(Pos point:candidate){
                if(head.size()>=maxSteps)break;
                head.add(point);
            }
            return List.copyOf(head);
        }
        void tick(){
            if(complete)return;
            int work=0;
            while(work++<PER_TICK && !open.isEmpty() && expanded<budget){
                Node node=open.poll();
                if(node.cost>best.getOrDefault(key(node.x,node.z),Double.POSITIVE_INFINITY)+.001)continue;
                expanded++;
                if(node.estimate<closest.estimate)closest=node;
                if(Math.abs(node.x-goalX)<=1&&Math.abs(node.z-goalZ)<=1){goalReached=true;finish(node);return;}
                int wx=node.x*GRID,wz=node.z*GRID;
                for(int[] direction:DIRECTIONS){
                    int nx=node.x+direction[0],nz=node.z+direction[1];
                    if(Math.abs(nx-startX)>radius||Math.abs(nz-startZ)>radius)continue;
                    int px=nx*GRID,pz=nz*GRID;
                    if(!traverse(wx,wz,px,pz,node.h))continue;
                    if(direction[0]!=0&&direction[1]!=0&&
                        (!traverse(wx,wz,px,wz,node.h)||!traverse(wx,wz,wx,pz,node.h)))continue;
                    int h=height(px,pz,node.h);
                    if(h==Integer.MIN_VALUE)continue;
                    double cost=node.cost+Math.hypot(direction[0],direction[1])+Math.abs(h-node.h)*.20;
                    long k=key(nx,nz);
                    if(cost>=best.getOrDefault(k,Double.POSITIVE_INFINITY))continue;
                    best.put(k,cost);
                    open.add(new Node(nx,nz,h,cost,Math.hypot(goalX-nx,goalZ-nz),node));
                }
            }
            if(open.isEmpty()||expanded>=budget)finish(closest);
        }
    }
    /**
     * The center path must be physically clear between waypoints. Grid A*
     * checks its cells, but smoothed waypoint steering must not tunnel through
     * an unexamined tree trunk. Sample at <= 0.5-block intervals, using the
     * same feet+head clearance and step-height rules as the terrain search.
     * Bound checks to at most 24 samples (12 blocks) per call.
     */
    static boolean clearCenterSegment(ServerLevel level,double x,double z,double y,
                                      double nextX,double nextZ){
        double distance=Math.hypot(nextX-x,nextZ-z);
        if(distance>12.01)return false;
        int count=Math.max(1,(int)Math.ceil(distance*2));
        int lastX=(int)Math.floor(x),lastZ=(int)Math.floor(z);
        int lastY=RegimentGroundHeight.near(level,lastX,lastZ,y);
        // A roof/wall top several blocks above the actual virtual feet is
        // not a valid starting surface. Never steer from inside solid wall
        // geometry by silently switching to its walkable roof height.
        if(lastY==Integer.MIN_VALUE || Math.abs(lastY-y)>1.25)return false;
        for(int i=1;i<=count;i++){
            double t=i/(double)count;
            int px=(int)Math.floor(x+(nextX-x)*t);
            int pz=(int)Math.floor(z+(nextZ-z)*t);
            if(px==lastX&&pz==lastZ)continue;
            int py=RegimentGroundHeight.near(level,px,pz,lastY);
            if(py==Integer.MIN_VALUE||!assistedSlope(level,lastX,lastZ,px,pz,lastY,py))return false;
            if(px!=lastX&&pz!=lastZ){
                int hy=RegimentGroundHeight.near(level,px,lastZ,lastY);
                int hz=RegimentGroundHeight.near(level,lastX,pz,lastY);
                if(hy==Integer.MIN_VALUE||hz==Integer.MIN_VALUE
                    ||!assistedSlope(level,lastX,lastZ,px,lastZ,lastY,hy)
                    ||!assistedSlope(level,lastX,lastZ,lastX,pz,lastY,hz))return false;
            }
            lastX=px;lastZ=pz;lastY=py;
        }
        return true;
    }
    /** Exactly the same stepped-slope rule used in BannerAI center and
     * soldier locomotion. Never samples unloaded terrain. */
    static boolean assistedSlope(ServerLevel level,int x,int z,int nx,int nz,int low,int high){
        if(low==Integer.MIN_VALUE||high==Integer.MIN_VALUE)return false;
        int rise=high-low;
        if(rise<=1)return rise>=-3;
        if(rise>3)return false;
        for(int ox=-2;ox<=2;ox++)for(int oz=-2;oz<=2;oz++){
            if(Math.abs(ox)+Math.abs(oz)>3)continue;
            int foot=RegimentGroundHeight.near(level,nx+ox,nz+oz,low);
            if(foot>low && foot<high)return true;
        }
        return false;
    }
    static Search begin(ServerLevel level,double sx,double sz,double sy,double gx,double gz){
        return begin(level,sx,sz,sy,gx,gz,false);
    }
    static Search begin(ServerLevel level,double sx,double sz,double sy,double gx,double gz,
                        boolean cornerDetour){
        int radius=cornerDetour?DETOUR_RADIUS:RADIUS;
        int budget=cornerDetour?DETOUR_BUDGET:BUDGET;
        int startX=Math.floorDiv((int)Math.floor(sx),GRID),startZ=Math.floorDiv((int)Math.floor(sz),GRID);
        int goalX=Math.floorDiv((int)Math.floor(gx),GRID),goalZ=Math.floorDiv((int)Math.floor(gz),GRID);
        goalX=Math.max(startX-radius,Math.min(startX+radius,goalX));
        goalZ=Math.max(startZ-radius,Math.min(startZ+radius,goalZ));
        int h=RegimentGroundHeight.near(level,startX*GRID,startZ*GRID,sy);
        // Do not seed A* on an unreachable wall roof when the regiment is
        // physically below it. BannerAI must first re-anchor in valid space.
        return h==Integer.MIN_VALUE || Math.abs(h-sy)>1.25?null
            :new Search(level,startX,startZ,goalX,goalZ,h,radius,budget);
    }
}
