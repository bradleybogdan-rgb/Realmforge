package com.bannerclaim;

import java.util.*;

/** Bounded deterministic repairs. No perimeter wall cuts; no edits to reserved columns. */
final class HoldAccessRepair {
    static final int CUT=1, AIR=2, BACK=4, ARCH=8, SHAFT=16;
    enum Kind { CLEAR, LADDER_N, LADDER_E, LADDER_S, LADDER_W, STAIR_N, STAIR_E, STAIR_S, STAIR_W }
    record Edit(int index,Kind kind) {}
    record Report(int doorsBefore,int doorsAfter,int upperBefore,int upperAfter,int arches,int stairs,int ladders,List<Edit> edits) {}
    private final byte[] flags,allowed;
    private final int w,h,d,p,cx,cy,cz,ground;
    private final List<Edit> edits=new ArrayList<>();
    private HoldNavigationPlan.Result route,infantry;
    private int arches,stairs,ladders;
    private HoldAccessRepair(byte[] flags,byte[] allowed,int w,int h,int d,int cx,int cy,int cz,int ground){
        if(flags.length!=allowed.length||(long)w*h*d!=flags.length)throw new IllegalArgumentException("Bad repair grid");
        this.flags=flags;this.allowed=allowed;this.w=w;this.h=h;this.d=d;this.p=w*d;
        this.cx=cx;this.cy=cy;this.cz=cz;this.ground=ground;route=scan();infantry=HoldNavigationPlan.scan(flags,w,h,d,cx,cy,cz,ground,false);
    }
    static Report repair(byte[] flags,byte[] allowed,int w,int h,int d,int cx,int cy,int cz,int ground){
        HoldAccessRepair r=new HoldAccessRepair(flags,allowed,w,h,d,cx,cy,cz,ground);
        int before=r.route.doorsReached(),upper=r.route.upperReached();
        if(r.route.total()>0)for(int pass=0;pass<8;pass++){
            // Search each type separately, and retry after a successful connection.
            if(r.route.doorsReached()==r.route.doors())break;
            if(r.arch())r.arches++;
            else if(r.recessedLanding()||r.stepRepair()||r.stair())r.stairs++;
            else if(r.ladder())r.ladders++;
            else break;
        }
        return new Report(before,r.route.doorsReached(),upper,r.route.upperReached(),r.arches,r.stairs,r.ladders,List.copyOf(r.edits));
    }
    private HoldNavigationPlan.Result scan(){return HoldNavigationPlan.scan(flags,w,h,d,cx,cy,cz,ground,true);}
    private int at(int x,int y,int z){return (y*d+z)*w+x;}
    private boolean in(int x,int y,int z){return x>=3&&x<w-3&&z>=3&&z<d-3&&y>0&&y<h-1;}
    private boolean bit(int i,int b){return i>=0&&i<flags.length&&(flags[i]&b)!=0;}
    private boolean permit(int i,int b){return i>=0&&i<allowed.length&&(allowed[i]&b)!=0;}
    private boolean open(int i){return bit(i,HoldNavigationPlan.OPEN|HoldNavigationPlan.MANUAL);}
    private boolean stand(int i){return i>=p&&i<flags.length-p&&open(i)&&open(i+p)&&bit(i-p,HoldNavigationPlan.SUPPORT);}
    private boolean roof(int i){for(int k=2;k<=8&&i+k*p<flags.length;k++)if(bit(i+k*p,HoldNavigationPlan.SUPPORT))return true;return false;}
    private boolean nearDoor(int i){
        // Only target actual disconnected door positions, not arbitrary decorative roof surfaces.
        int x=i%w,z=i/w%d,y=i/p;
        for(int zz=Math.max(0,z-9);zz<=Math.min(d-1,z+9);zz++)for(int xx=Math.max(0,x-9);xx<=Math.min(w-1,x+9);xx++){
            int t=at(xx,y,zz);if(bit(t,HoldNavigationPlan.DOOR)&&stand(t)&&!route.reached().get(t))return true;
        }
        return false;
    }
    private static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    private Kind facing(int dx,int dz,boolean ladder){return ladder?dx==1?Kind.LADDER_E:dx==-1?Kind.LADDER_W:dz==1?Kind.LADDER_S:Kind.LADDER_N:dx==1?Kind.STAIR_E:dx==-1?Kind.STAIR_W:dz==1?Kind.STAIR_S:Kind.STAIR_N;}
    private boolean accept(List<Edit> trial){
        byte[] old=new byte[trial.size()];int k=0;
        for(Edit e:trial){old[k++]=flags[e.index];flags[e.index]=(byte)(e.kind==Kind.CLEAR?HoldNavigationPlan.OPEN:e.kind.name().startsWith("LADDER")?HoldNavigationPlan.OPEN|HoldNavigationPlan.LADDER:HoldNavigationPlan.SUPPORT|HoldNavigationPlan.STEP);}
        var next=scan();
        // Require an actual gain, not just more decorative walkable cells. Existing
        // reachable doors/landings may not be sacrificed, and upper access must not decline.
        if(next.doorsReached()>route.doorsReached()&&next.upperReached()>=route.upperReached()&&next.preserves(route)){
            var foot=HoldNavigationPlan.scan(flags,w,h,d,cx,cy,cz,ground,false);
            if(foot.preserves(infantry)){
            route=next;infantry=foot;edits.addAll(trial);for(Edit e:trial)allowed[e.index]=0;return true;
            }
        }
        k=0;for(Edit e:trial)flags[e.index]=old[k++];return false;
    }
    private boolean arch(){
        int attempts=0;
        for(int i=route.reached().nextSetBit(0);i>=0;i=route.reached().nextSetBit(i+1)){
            int x=i%w,z=i/w%d,y=i/p;
            if(y<ground+2||!stand(i)||!roof(i))continue; // above-ground internal partitions only
            for(int[] dir:DIR){int dx=dir[0],dz=dir[1];
                if(!in(x+2*dx,y,z+2*dz))continue;
                int wall=at(x+dx,y,z+dz),dest=at(x+2*dx,y,z+2*dz);
                if(route.reached().get(dest)||!stand(dest)||!roof(dest)||!nearDoor(dest))continue;
                // The adapter separately limits wall cutting to interior zones.
                int side=dz-dx*w;
                if(!permit(wall,ARCH)||!permit(wall+p,ARCH)||!bit(wall-p,HoldNavigationPlan.SUPPORT)||!bit(wall+2*p,HoldNavigationPlan.SUPPORT)||!bit(wall+side,HoldNavigationPlan.SUPPORT)||!bit(wall-side,HoldNavigationPlan.SUPPORT))continue;
                if(++attempts>12)return false;
                if(accept(List.of(new Edit(wall,Kind.CLEAR),new Edit(wall+p,Kind.CLEAR))))return true;
            }
        }
        return false;
    }
    private boolean recessedLanding(){
        int attempts=0;
        // A doorway one block below the adjacent deck needs a recessed threshold,
        // not a hole through the wall. Retain a complete solid floor under the landing.
        for(int door=p;door<flags.length-p;door++){
            if(!bit(door,HoldNavigationPlan.DOOR)||!stand(door)||route.reached().get(door))continue;
            int x=door%w,z=door/w%d,y=door/p;
            if(y<ground+2||y>=h-2)continue;
            for(int[] approach:DIR){int dx=approach[0],dz=approach[1];
                if(!in(x+dx,y,z+dz))continue;
                int landing=at(x+dx,y,z+dz),high=landing+p;
                if(!route.reached().get(high)||!stand(high)||!permit(landing,CUT)||!bit(landing-p,HoldNavigationPlan.SUPPORT)||!permit(high,AIR)||!open(high+p))continue;
                for(int[] direction:DIR){int sx=direction[0],sz=direction[1];
                    if(!in(x+dx+sx,y,z+dz+sz))continue;
                    int riser=at(x+dx+sx,y,z+dz+sz),top=riser+p;
                    if(!route.reached().get(top)||!stand(top)||!permit(riser,CUT)||!permit(top,AIR)||!bit(riser-p,HoldNavigationPlan.SUPPORT))continue;
                    if(++attempts>24)return false;
                    if(accept(List.of(new Edit(landing,Kind.CLEAR),new Edit(riser,facing(sx,sz,false)))))return true;
                }
            }
        }
        return false;
    }
    private boolean stepRepair(){
        int attempts=0;
        for(int i=route.reached().nextSetBit(0);i>=0;i=route.reached().nextSetBit(i+1)){
            int x=i%w,z=i/w%d,y=i/p;
            if(y<ground+1||!stand(i))continue;
            for(int[] dir:DIR)for(int rise:new int[]{1,-1}){
                int dx=dir[0],dz=dir[1];
                if(!in(x+dx,y+rise,z+dz))continue;
                int dest=at(x+dx,y+rise,z+dz);if(route.reached().get(dest)||!stand(dest)||!nearDoor(dest))continue;
                int high=rise==1?dest:i,low=rise==1?i:dest;
                if(!open(low+2*p)||!permit(high-p,CUT)||bit(high,HoldNavigationPlan.DOOR|HoldNavigationPlan.LADDER)||!permit(high,AIR))continue;
                if(++attempts>32)return false;
                if(accept(List.of(new Edit(high-p,facing(dx*rise,dz*rise,false)))))return true;
            }
        }
        return false;
    }
    private boolean stair(){
        int attempts=0;
        for(int i=route.reached().nextSetBit(0);i>=0;i=route.reached().nextSetBit(i+1)){
            int x=i%w,z=i/w%d,y=i/p;
            if(y<ground+1||!stand(i)||!roof(i))continue;
            for(int[] dir:DIR){int dx=dir[0],dz=dir[1];
                if(!in(x+2*dx,y+1,z+2*dz))continue;
                int mid=at(x+dx,y,z+dz),dest=at(x+2*dx,y+1,z+2*dz);
                if(route.reached().get(dest)||!stand(dest)||!roof(dest)||!nearDoor(dest))continue;
                if(!permit(mid,AIR)||!bit(mid-p,HoldNavigationPlan.SUPPORT)||!open(mid+p)||!open(mid+2*p)||!open(i+2*p))continue;
                if(++attempts>12)return false;
                if(accept(List.of(new Edit(mid,facing(dx,dz,false)))))return true;
            }
        }
        return false;
    }
    private boolean ladder(){
        int attempts=0;
        // Find supported, walkable high landings near missing doors, then seek a lower
        // reachable floor immediately beside a continuous existing solid backing wall.
        for(int i=p*(ground+3);i<flags.length-p;i++){
            if(route.reached().get(i)||!stand(i))continue;
            int x=i%w,z=i/w%d,y=i/p;
            if(!nearDoor(i))continue;
            for(int[] dir:DIR){int dx=dir[0],dz=dir[1];
                int xx=x+dx,zz=z+dz;if(!in(xx,y,zz)||!in(xx+dx,y,zz+dz))continue;
                int shaft=at(xx,y,zz);
                for(int[] backing:DIR){int bx=backing[0],bz=backing[1];
                if(bx==-dx&&bz==-dz||!in(xx+bx,y,zz+bz))continue;
                int back=at(xx+bx,y,zz+bz);
                if(!permit(shaft,SHAFT)||!permit(shaft,AIR)||!open(shaft+p)||!permit(back,BACK))continue;
                List<Edit> trial=new ArrayList<>();int cuts=0;
                for(int dy=0;dy<=Math.min(24,y-ground-1);dy++){
                    int k=shaft-dy*p;
                    if(!permit(back-dy*p,BACK)||!permit(k,SHAFT))break;
                    if(!permit(k,AIR)){
                        // A single hatch through the upper landing floor only. No drilling
                        // through intermediate storeys, roof lines, or arbitrary masonry.
                        if(dy!=1||!permit(k,CUT)||++cuts>1)break;
                    }
                    trial.add(new Edit(k,facing(-bx,-bz,true)));
                    if(dy<2)continue;
                    boolean entry=route.reached().get(k);
                    for(int[] approach:DIR){int ax=xx+approach[0],az=zz+approach[1];
                        if(in(ax,y-dy,az)){int v=at(ax,y-dy,az);if(route.reached().get(v)&&stand(v))entry=true;}
                    }
                    if(!entry||!(bit(k-p,HoldNavigationPlan.SUPPORT)||bit(k-p,HoldNavigationPlan.LADDER))||trial.isEmpty())continue;
                    if(++attempts>24)return false;
                    if(accept(trial))return true;
                }
                }
            }
        }
        return false;
    }
}
