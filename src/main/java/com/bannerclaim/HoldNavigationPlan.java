package com.bannerclaim;

import java.util.BitSet;

/** Versioned schematic-space reachability. Conservative voxel model, not entity AI. */
final class HoldNavigationPlan {
    static final int OPEN=1, SUPPORT=2, STEP=4, LADDER=8, DOOR=16, MANUAL=32;
    record Result(BitSet reached,BitSet anchors,int total,int doors,int doorsReached,int upper,int upperReached) {
        boolean preserves(Result previous){
            BitSet lost=(BitSet)previous.anchors.clone();lost.andNot(reached);return lost.isEmpty();
        }
    }
    private final byte[] cells;
    private final int w,h,d,plane,ground;
    private final boolean climbing;
    private HoldNavigationPlan(byte[] cells,int w,int h,int d,int ground,boolean climbing){
        if(w<=0||h<3||d<=0||(long)w*h*d!=cells.length||ground<0||ground>=h-2)throw new IllegalArgumentException("Bad navigation grid");
        this.cells=cells;this.w=w;this.h=h;this.d=d;this.plane=w*d;this.ground=ground;this.climbing=climbing;
    }
    static Result scan(byte[] cells,int w,int h,int d,int sx,int sy,int sz,int ground,boolean climbing){
        return new HoldNavigationPlan(cells,w,h,d,ground,climbing).scan(sx,sy,sz);
    }
    private boolean has(int i,int mask){return i>=0&&i<cells.length&&(cells[i]&mask)!=0;}
    private boolean open(int i){return has(i,OPEN)||(climbing&&has(i,MANUAL));}
    private boolean stand(int i){
        return i>=plane&&i<cells.length-plane&&open(i)&&open(i+plane)
            &&(has(i-plane,SUPPORT)||(climbing&&has(i,LADDER)));
    }
    private boolean step(int a,int b){return has(a-plane,STEP)||has(b-plane,STEP)||has(a,STEP)||has(b,STEP);}
    private Result scan(int sx,int sy,int sz){
        BitSet visited=new BitSet(cells.length),anchors=new BitSet(cells.length);
        int[] queue=new int[cells.length];int head=0,tail=0;
        if(sx>=0&&sx<w&&sz>=0&&sz<d&&sy>0&&sy<h-1){
            int start=(sy*d+sz)*w+sx;
            if(stand(start)){visited.set(start);queue[tail++]=start;}
        }
        while(head<tail){
            int i=queue[head++],x=i%w,z=(i/w)%d,y=i/plane;
            for(int dir=0;dir<4;dir++){
                if((dir==0&&x==0)||(dir==1&&x==w-1)||(dir==2&&z==0)||(dir==3&&z==d-1))continue;
                int n=i+(dir==0?-1:dir==1?1:dir==2?-w:w);
                if(stand(n)&&!visited.get(n)){visited.set(n);queue[tail++]=n;}
                // Only stair/slab transitions; no arbitrary jump or drop through a floor.
                if(y<h-2&&open(i+2*plane)&&stand(n+plane)&&step(i,n+plane)&&!visited.get(n+plane)){
                    visited.set(n+plane);queue[tail++]=n+plane;
                }
                if(y>1&&open(n+plane)&&stand(n-plane)&&step(i,n-plane)&&!visited.get(n-plane)){
                    visited.set(n-plane);queue[tail++]=n-plane;
                }
            }
            if(climbing){
                // Continuous ladder or transition to/from a supported landing.
                if(y<h-2&&(has(i,LADDER)||has(i+plane,LADDER))&&stand(i+plane)&&!visited.get(i+plane)){
                    visited.set(i+plane);queue[tail++]=i+plane;
                }
                if(y>1&&(has(i,LADDER)||has(i-plane,LADDER))&&stand(i-plane)&&!visited.get(i-plane)){
                    visited.set(i-plane);queue[tail++]=i-plane;
                }
            }
        }
        int doors=0,doorsReached=0,upper=0,upperReached=0;
        for(int i=plane;i<cells.length-plane;i++)if(stand(i)){
            boolean door=has(i,DOOR),landing=has(i,LADDER)||has(i-plane,STEP);
            boolean high=i/plane>=ground+5;
            if(door){doors++;if(visited.get(i))doorsReached++;}
            if(high){upper++;if(visited.get(i))upperReached++;}
            if(visited.get(i)&&(door||landing))anchors.set(i);
        }
        return new Result(visited,anchors,tail,doors,doorsReached,upper,upperReached);
    }
}
