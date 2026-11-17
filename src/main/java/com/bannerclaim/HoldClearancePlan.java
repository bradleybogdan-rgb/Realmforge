package com.bannerclaim;

import java.util.*;

/** V4 authored-layout correction. Coordinates are local and unrotated. */
final class HoldClearancePlan {
    static final int GAP=3;
    enum Kind { AIR, PAVING, STONE, POST, WALL, TRIM, EAST, WEST, ROOF, WINDOW, BENCH, WORKBENCH, BEDROLL }
    interface Grid {
        int w(); int h(); int d();
        boolean empty(int x,int y,int z);
        boolean walkThrough(int x,int y,int z);
        boolean floor(int x,int y,int z);
        boolean door(int x,int y,int z);
        void clear(int x,int y,int z);
        void put(int x,int y,int z,Kind kind);
        void move(int x0,int x1,int z0,int z1,int firstY,int dx,int dz);
        void moveOutpostTower();
    }
    record Paths(boolean core,boolean gate,boolean cottages,int doors,int reached,int reachable) {
        boolean ok(){return core&&gate&&cottages&&doors==reached;}
    }
    private HoldClearancePlan(){}
    static int tier(int width){return switch(width){case 41->1;case 129->2;case 149->3;case 209->4;default->0;};}
    static int ground(int tier){return tier==3?24:0;}
    static void rework(Grid a,int tier,long seed){
        int g=ground(tier);
        if(tier==1){
            // The rear tower shares its original roof projection with the back curtain.
            // Its upper roof is moved independently; the curtain masonry remains.
            a.moveOutpostTower();
            // Old courtyard lamps occupy the new optional southern roof envelopes.
            for(int x:new int[]{13,27})for(int y=1;y<=2;y++)a.clear(x,y,31);
            cottage(a,7,21+(int)(seed&1L),true,seed);
            cottage(a,25,21+(int)((seed>>>1)&1L),false,seed>>>2);
        }else if(tier==3){
            // These four buildings are independently authored volumes; side wall stairs stay put.
            a.move(18,40,21,51,g+1,2,0);
            a.move(108,130,21,51,g+1,-2,0);
            a.move(18,40,101,127,g+1,3,0);
            a.move(108,130,101,127,g+1,-3,0);
        }else if(tier==4){
            a.move(20,59,151,182,g+1,2,0);
            a.move(149,188,151,182,g+1,-2,0);
            // Three-wide internal archways at two partitions connect the rear rooms
            // to the central corridor. Never cut the curtain wall or its gate.
            for(int z:new int[]{64,70})for(int x=103;x<=105;x++)
                for(int y=1;y<=3;y++)a.clear(x,y,z);
        }
    }
    private static void cottage(Grid a,int x0,int z0,boolean left,long seed){
        int x1=x0+8,z1=z0+9;
        // Roof overhang is included in the plot, not treated as free space.
        for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
            a.put(x,0,z,Kind.PAVING);
            for(int y=1;y<=10;y++)if(!a.empty(x,y,z))throw new IllegalStateException("Outpost cottage envelope occupied");
        }
        int doorX=left?x1-1:x0+1,doorZ=z0+5;
        int height=4+(int)(seed&1L);
        for(int z=z0+1;z<z1;z++)for(int x=x0+1;x<x1;x++){
            boolean edge=x==x0+1||x==x1-1||z==z0+1||z==z1-1;
            if(!edge)continue;
            boolean post=(x==x0+1||x==x1-1)&&(z==z0+1||z==z1-1);
            for(int y=1;y<=height;y++){
                if(x==doorX&&Math.abs(z-doorZ)<=1&&y<=2)continue;
                Kind k=post?Kind.POST:y==1?Kind.STONE:y==height?Kind.TRIM:
                    y==3&&((x+z)%3==0)?Kind.WINDOW:Kind.WALL;
                a.put(x,y,z,k);
            }
        }
        int eave=height+1;
        for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
            int rise=Math.min(x-x0,x1-x);
            if(z==z0+1||z==z1-1)for(int y=eave;y<eave+rise;y++)a.put(x,y,z,Kind.WALL);
            a.put(x,eave+rise,z,x==x0+4?Kind.ROOF:x<x0+4?Kind.EAST:Kind.WEST);
        }
        int back=left?x0+2:x1-2;
        a.put(back,1,z0+2,left?Kind.WORKBENCH:Kind.BEDROLL);
        a.put(back,1,z0+7,Kind.BENCH);
    }
    static Paths paths(Grid a,int g,int cx,int cz){
        int w=a.w(),d=a.d();boolean[] walk=new boolean[w*d],seen=new boolean[w*d];int doors=0;
        for(int z=0;z<d;z++)for(int x=0;x<w;x++){
            walk[z*w+x]=a.floor(x,g,z)&&a.walkThrough(x,g+1,z)&&a.walkThrough(x,g+2,z);
            if(a.door(x,g+1,z))doors++;
        }
        int start=cz*w+cx;if(!walk[start])return new Paths(false,false,false,doors,0,0);
        int[] queue=new int[w*d];int head=0,tail=0;queue[tail++]=start;seen[start]=true;
        while(head<tail){
            int i=queue[head++],x=i%w,z=i/w;
            for(int n:new int[]{x>0?i-1:-1,x<w-1?i+1:-1,z>0?i-w:-1,z<d-1?i+w:-1})
                if(n>=0&&walk[n]&&!seen[n]){seen[n]=true;queue[tail++]=n;}
        }
        int reached=0;for(int z=0;z<d;z++)for(int x=0;x<w;x++)
            if(seen[z*w+x]&&a.door(x,g+1,z))reached++;
        // The authored gate faces south. Demand a three-wide entry at the inner threshold.
        int gate=(d-2)*w+w/2;
        boolean cottages=w!=41||(seen[26*w+11]&&seen[26*w+29]);
        return new Paths(true,seen[gate-1]&&seen[gate]&&seen[gate+1],cottages,doors,reached,tail);
    }

    /** Projection of actual roofs AND walls, not only ground occupancy. */
    static int[] components(Grid a,int ground){
        int w=a.w(),d=a.d();boolean[] solid=new boolean[w*d];int[] ids=new int[w*d],queue=new int[w*d];
        for(int z=0;z<d;z++)for(int x=0;x<w;x++)for(int y=ground+3;y<a.h();y++)
            if(!a.empty(x,y,z)){solid[z*w+x]=true;break;}
        int next=0;
        for(int i=0;i<ids.length;i++)if(solid[i]&&ids[i]==0){
            int head=0,tail=0;ids[i]=++next;queue[tail++]=i;
            while(head<tail){
                int j=queue[head++],x=j%w,z=j/w;
                for(int n:new int[]{x>0?j-1:-1,x<w-1?j+1:-1,z>0?j-w:-1,z<d-1?j+w:-1})
                    if(n>=0&&solid[n]&&ids[n]==0){ids[n]=next;queue[tail++]=n;}
            }
        }
        return ids;
    }
    /** Check authored detached building masses. Narrow L3 wall access stairs
     * (59 projected cells each) are intentional defensive infrastructure. */
    static boolean baselineClear(Grid a,int tier){
        int w=a.w(),d=a.d();int[] ids=components(a,ground(tier)),counts=new int[w*d+1];
        for(int id:ids)if(id!=0)counts[id]++;
        int masses=0;
        for(int n:counts)if(n>=60)masses++;
        if(masses!=new int[]{0,4,8,8,9}[tier])return false;
        for(int z=0;z<d;z++)for(int x=0;x<w;x++){
            int id=ids[z*w+x];if(id==0||counts[id]<60)continue;
            for(int zz=Math.max(0,z-GAP);zz<=Math.min(d-1,z+GAP);zz++)
                for(int xx=Math.max(0,x-GAP);xx<=Math.min(w-1,x+GAP);xx++){
                    int other=ids[zz*w+xx];if(other!=0&&other!=id&&counts[other]>=60)return false;
                }
        }
        return true;
    }
    /** Detached structures must leave GAP blocks between all neighboring roof projections.
     * A crown can touch its own single wall/tower component, not a second component. */
    static boolean featureClear(List<HoldArchitecturePlan.Cell> cells,int[] ids,int w,int d,boolean crown){
        int attached=0;
        Set<Integer> visited=new HashSet<>();
        for(var c:cells){
            int x=c.x(),z=c.z();
            if(x<0||x>=w||z<0||z>=d)return false;
            if(!visited.add(z*w+x))continue;
            for(int zz=Math.max(0,z-GAP);zz<=Math.min(d-1,z+GAP);zz++)
                for(int xx=Math.max(0,x-GAP);xx<=Math.min(w-1,x+GAP);xx++){
                    int id=ids[zz*w+xx];if(id==0)continue;
                    if(!crown)return false;
                    if(attached==0)attached=id;else if(attached!=id)return false;
                }
        }
        return !crown||attached!=0;
    }
}
