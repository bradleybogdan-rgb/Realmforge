package dev.bannerpath.core;

import java.util.List;
import static dev.bannerpath.core.Grid.Pos;

/**
 * Pure test of Realmforge's actual production BannerPath A* over immutable terrain snapshots.
 * It DOES NOT simulate real Minecraft entity collision or HYW gunshots.
 */
public final class BannerPathSiegeRouteAudit {
    private static final int SX=21, SY=4, SZ=21;
    private static final Pos FROM=new Pos(10,1,18), GOAL=new Pos(10,1,2);
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }
    private static int index(int x,int y,int z){return (y*SZ+z)*SX+x;}
    private static byte[] field(){
        byte[] cells=new byte[SX*SY*SZ];
        for(int z=0;z<SZ;z++)for(int x=0;x<SX;x++){
            cells[index(x,1,z)]=1;
            cells[index(x,2,z)]=1;
        }
        return cells;
    }
    private static Grid grid(byte[] cells){return new Grid(0,0,0,SX,SY,SZ,cells);}
    private static void wall(byte[] c,int z){
        for(int x=0;x<SX;x++){c[index(x,1,z)]=0;c[index(x,2,z)]=0;}
    }
    private static void passage(byte[] c,int z,int left,int right){
        for(int x=left;x<=right;x++){c[index(x,1,z)]=1;c[index(x,2,z)]=1;}
    }
    private static RouteFinder.Route run(byte[] cells){
        return RouteFinder.find(grid(cells),FROM,GOAL,5000,1,1);
    }
    public static void main(String[] args){
        byte[] field=field();
        check(run(field).reached(),"flat ground must be reachable");
        wall(field,10);
        check(!run(field).reached(),"complete wall must block route");
        passage(field,10,9,11);
        RouteFinder.Route breached=run(field);
        check(breached.reached(),"cleared 3-wide wall gap must enable path");
        check(breached.points().stream().anyMatch(p->p.z()==10&&p.x()>=9&&p.x()<=11),
            "route must really traverse the opened wall location");
        check(breached.points().equals(run(field).points()),"path result should be deterministic");

        byte[] pit=field();
        wall(pit,10);
        check(!run(pit).reached(),"unbridged full-width pit must block");
        passage(pit,10,10,12);
        RouteFinder.Route bridged=run(pit);
        check(bridged.reached(),"bridge positions exposed as walkable should permit routing");
        check(bridged.points().stream().anyMatch(p->p.z()==10),"route must cross bridged area");

        byte[] blocked=field();
        blocked[index(10,1,18)]=0;
        check(!run(blocked).reached(),"solid starting feet position must be rejected");
        byte[] blockedGoal=field();
        blockedGoal[index(10,1,2)]=0;
        check(!run(blockedGoal).reached(),"blocked goal must be rejected");

        byte[] sealed=field();
        for(int z=0;z<SZ;z++)for(int x=0;x<SX;x++)if(z==10||z==11) {
            sealed[index(x,1,z)]=0;sealed[index(x,2,z)]=0;
        }
        passage(sealed,10,10,10);
        check(!run(sealed).reached(),"a one-row opening does not bypass a two-row wall");
        passage(sealed,11,10,10);
        check(run(sealed).reached(),"connected two-row opening must be navigable");

        System.out.println("BannerPath real-route siege audit passed: open ground, intact wall, wall gap, pit bridge, invalid standing cells and connected passage.");
    }
}
