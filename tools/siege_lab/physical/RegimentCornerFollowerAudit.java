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
        check(RegimentCornerFollower.next(path,5.3,3.5,5.4,3.6,40,
            RegimentCornerFollowerAudit::clear)==null,
            "in-rank soldiers should never be redirected");
        check(RegimentCornerFollower.next(path,5.3,3.5,0,10,40,
            (sx,sz,gx,gz)->false)==null,
            "fully occluded corridors must safely fall back to local collision recovery");
        System.out.println("Regiment wall-corner shared centerline recovery audit passed");
    }
}
