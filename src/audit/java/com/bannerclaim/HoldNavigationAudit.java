package com.bannerclaim;

import java.nio.file.*;
import java.util.*;

public final class HoldNavigationAudit {
    private static int checks;
    private static void require(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    private static int at(int x,int y,int z,int w,int d){return (y*d+z)*w+x;}
    private static void synthetic(){
        int w=12,h=10,d=7,p=w*d;byte[] a=new byte[w*h*d];Arrays.fill(a,(byte)HoldNavigationPlan.OPEN);
        for(int z=0;z<d;z++)for(int x=0;x<w;x++)a[at(x,0,z,w,d)]=HoldNavigationPlan.SUPPORT;
        // Barrier with one manually openable door, accessible to the climbing/player model only.
        for(int y=1;y<h;y++)for(int z=0;z<d;z++)a[at(5,y,z,w,d)]=HoldNavigationPlan.SUPPORT;
        for(int y=1;y<=2;y++)a[at(5,y,3,w,d)]=HoldNavigationPlan.MANUAL|HoldNavigationPlan.DOOR;
        int sx=2,sy=1,sz=3;
        var walk=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,false);
        var player=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,true);
        require(!walk.reached().get(at(8,1,3,w,d)),"closed door blocks infantry");
        require(player.reached().get(at(8,1,3,w,d)),"manual door connects player");
        // Stair chain and adjacent upper floor.
        a[at(2,1,1,w,d)]=HoldNavigationPlan.SUPPORT|HoldNavigationPlan.STEP;
        a[at(3,2,1,w,d)]=HoldNavigationPlan.SUPPORT|HoldNavigationPlan.STEP;
        a[at(4,2,1,w,d)]=HoldNavigationPlan.SUPPORT;
        walk=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,false);
        require(walk.reached().get(at(3,3,1,w,d)),"stair access");
        require(walk.reached().get(at(4,3,1,w,d)),"upper landing");
        // A disconnected floating roof cannot become a garrison candidate.
        a[at(1,6,5,w,d)]=HoldNavigationPlan.SUPPORT;
        walk=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,false);
        require(!walk.reached().get(at(1,7,5,w,d)),"floating roof excluded");
        for(int y=1;y<=6;y++)a[at(1,y,4,w,d)]=HoldNavigationPlan.OPEN|HoldNavigationPlan.LADDER;
        a[at(1,5,5,w,d)]=HoldNavigationPlan.SUPPORT;
        player=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,true);
        require(player.reached().get(at(1,6,4,w,d)),"ladder access");
        var noClimb=HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,false);
        require(!noClimb.reached().get(at(1,6,4,w,d)),"infantry cannot climb");
        // Closing the route must fail a previously reachable door/landing preservation test.
        a[at(5,1,3,w,d)]=HoldNavigationPlan.SUPPORT;
        require(!HoldNavigationPlan.scan(a,w,h,d,sx,sy,sz,0,true).preserves(player),"lost door rejected");
        require(HoldNavigationPlan.scan(a,w,h,d,5,1,2,0,true).total()==0,"blocked root");
        require(!walk.reached().get(at(0,1,6,w,d)+p*(h-1)),"no wrap through bounds");
    }
    public static void main(String[] args)throws Exception{
        synthetic();System.out.println("Hold navigation synthetic audit passed: "+checks+" checks");
        // Optional extracted occupancy samples: width,height,depth,root x/y/z,ground in filename.
        if(args.length>0)try(var paths=Files.list(Path.of(args[0]))){
            for(Path p:paths.filter(x->x.toString().endsWith(".nav")).sorted().toList()){
                String[] f=p.getFileName().toString().replace(".nav","").split("_");int[] v=Arrays.stream(Arrays.copyOfRange(f,1,8)).mapToInt(Integer::parseInt).toArray();
                byte[] grid=Files.readAllBytes(p);var walk=HoldNavigationPlan.scan(grid,v[0],v[1],v[2],v[3],v[4],v[5],v[6],false);
                var player=HoldNavigationPlan.scan(grid,v[0],v[1],v[2],v[3],v[4],v[5],v[6],true);
                require(walk.total()>0&&player.total()>=walk.total(),"layout root or mode error");
                System.out.println(f[0]+" infantry="+walk.total()+" upper="+walk.upperReached()+" player="+player.total()+" doors="+player.doorsReached()+"/"+player.doors()+" upper="+player.upperReached()+"/"+player.upper());
            }
        }
    }
}
