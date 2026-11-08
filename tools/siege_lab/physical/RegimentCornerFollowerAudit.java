package com.bannerclaim;

/** Pure deterministic audit of the production shared-corridor corner follower.
 * This does not claim to validate native entity collisions; use the physical
 * SiegeNavigationGameTests wall-corner fixture for that.
 */
public final class RegimentCornerFollowerAudit {
    private RegimentCornerFollowerAudit() {}
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
    }
    /** Solid wall across z=5, from x=-5 through x=5, with a clear end at x>5. */
    private static boolean clear(double sx,double sz,double gx,double gz){
        if((sz<5&&gz>5)||(sz>5&&gz<5)){
            double t=(5-sz)/(gz-sz);
            double x=sx+(gx-sx)*t;
            if(x>=-5.35&&x<=5.35)return false;
        }
        return true;
    }
    public static void main(String[] args){
        RegimentTravelCorridor path=new RegimentTravelCorridor();
        path.reset(0,0,1,0);
        for(int i=1;i<=24;i++)path.record(i*.25,0);
        for(int i=1;i<=28;i++)path.record(6,i*.25);
        for(int i=1;i<=24;i++)path.record(6-i*.25,7);
        for(int i=1;i<=12;i++)path.record(0,7+i*.25);
        var soldier=RegimentCornerFollower.next(path,5.3,3.5,0,10,40,
            RegimentCornerFollowerAudit::clear);
        check(soldier!=null,"trailing soldier should find an accessible centerline rendezvous");
        check(clear(5.3,3.5,soldier.x(),soldier.z()),
            "corner follower must never direct a soldier through the wall");
        check(Math.hypot(soldier.x()-5.3,soldier.z()-3.5)<9,
            "all recovery look-aheads must be short");
        java.util.List<dev.bannerpath.core.Grid.Pos> planned=java.util.List.of(
            new dev.bannerpath.core.Grid.Pos(5,1,3),
            new dev.bannerpath.core.Grid.Pos(6,1,3),
            new dev.bannerpath.core.Grid.Pos(6,1,4),
            new dev.bannerpath.core.Grid.Pos(6,1,5),
            new dev.bannerpath.core.Grid.Pos(6,1,6),
            new dev.bannerpath.core.Grid.Pos(6,1,7),
            new dev.bannerpath.core.Grid.Pos(5,1,7),
            new dev.bannerpath.core.Grid.Pos(4,1,7),
            new dev.bannerpath.core.Grid.Pos(3,1,7),
            new dev.bannerpath.core.Grid.Pos(2,1,7),
            new dev.bannerpath.core.Grid.Pos(1,1,7));
        var lead=RegimentCornerFollower.planned(planned,2,5.3,3.5,0,10,
            RegimentCornerFollowerAudit::clear);
        check(lead!=null,"soldier must follow future regiment route even before center rounds wall");
        check(clear(5.3,3.5,lead.x(),lead.z()),
            "future route follower must never cut through an intact wall");
        var sharedRescue=RegimentCornerFollower.rejoin(
            planned,5.3,3.5,0,10,RegimentCornerFollowerAudit::clear);
        check(sharedRescue!=null,
            "separated soldier must find a safe node on a shared rescue route");
        check(clear(5.3,3.5,sharedRescue.x(),sharedRescue.z()),
            "rescue path must not cut through a wall to shortcut a corner");
        check(RegimentCornerFollower.rejoin(planned,5.3,3.5,0,10,
            (sx,sz,gx,gz)->false)==null,
            "fully occluded rescue path must leave the soldier in safe avoidance mode");
        check(RegimentCornerFollower.next(path,5.3,3.5,5.4,3.6,40,
            RegimentCornerFollowerAudit::clear)==null,
            "in-rank soldiers should never be redirected");
        check(RegimentCornerFollower.next(path,5.3,3.5,0,10,40,
            (sx,sz,gx,gz)->false)==null,
            "fully occluded corridors must safely fall back to local collision recovery");
        // Three ~100-block legs make a long, real arc-length detour. With
        // the old 240-segment scan, a soldier left on leg one projected onto
        // leg three and could never find a useful catch-up point.
        RegimentTravelCorridor initial=new RegimentTravelCorridor();
        initial.reset(0,0,1,0);
        check(initial.recordedPoints()==33,
            "new formation must not invent 520 blocks of fake old travel history");
        check(initial.nearestDistanceBehind(-300,0,520)<=64.01,
            "initial straight-line seed must be bounded to real initial rank depth");
        RegimentTravelCorridor longPath=new RegimentTravelCorridor();
        longPath.reset(0,0,0,1);
        for(int i=1;i<=500;i++)longPath.record(0,i*.20);
        for(int i=1;i<=500;i++)longPath.record(i*.20,100);
        for(int i=1;i<=500;i++)longPath.record(100,100+i*.20);
        double leftBehind=longPath.nearestDistanceBehind(0,55,450);
        check(leftBehind>232 && leftBehind<257,
            "long-detour projection must locate the soldier 245 blocks back, got "+leftBehind);
        var longRecovery=RegimentCornerFollower.next(longPath,0,55,100,205,450,
            (sx,sz,gx,gz)->true);
        check(longRecovery!=null,
            "late soldier must find a reachable local rendezvous along the full recorded detour");
        check(Math.hypot(longRecovery.x(),longRecovery.z()-55)<11.8,
            "long-detour catch-up must be a short local stride, never teleport across a wall");
        System.out.println("Regiment wall-corner AND 300-block long-detour follower audits passed");
    }
}
