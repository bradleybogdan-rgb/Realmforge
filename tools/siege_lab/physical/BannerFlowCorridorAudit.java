package com.bannerclaim;

/** Pure shared-corridor audit. Does not substitute for Minecraft physics. */
public final class BannerFlowCorridorAudit {
    private BannerFlowCorridorAudit() {}
    private static void check(boolean value,String error){
        if(!value)throw new AssertionError(error);
    }
    public static void main(String[] args){
        RegimentTravelCorridor path=new RegimentTravelCorridor();
        path.reset(0,0,0,1);
        check(path.recordedPoints()==33,
            "start with a short formation footprint, not 520 blocks of phantom route");
        check(path.nearestDistanceBehind(0,-300,520)<=64.01,
            "no imaginary 300-block prehistory");
        // A ~300-block U-shaped route around a wall.
        for(int i=1;i<=500;i++)path.record(0,i*.2);
        for(int i=1;i<=500;i++)path.record(i*.2,100);
        for(int i=1;i<=500;i++)path.record(100,100+i*.2);
        double behind=path.nearestDistanceBehind(0,55,450);
        check(behind>242 && behind<248,"find a real straggler ~245 blocks behind the leader: "+behind);
        var at=path.behind(behind);
        check(Math.hypot(at.x(),at.z()-55)<.7,
            "indexed route projection must land beside the original troop");
        var ahead=path.behind(behind-4);
        check(Math.hypot(ahead.x()-at.x(),ahead.z()-at.z())<4.2,
            "forward-lookahead remains local and follows the shared centerline");
        // Repeated binary lookups must not mutate path history or progress.
        int original=path.recordedPoints();
        for(int i=0;i<1000;i++)path.behind((i%501)*.8);
        check(path.recordedPoints()==original,"read-only follower lookups");
        System.out.println("BannerFlow 300-block detour, indexed lookup, initial route footprint audit passed");
    }
}
