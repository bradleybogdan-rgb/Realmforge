package com.bannerclaim;

/** Pure arithmetic acceptance test for the new movement contract.
 * The live NeoForge fixture independently verifies bodies and collisions. */
public final class BannerFlowCleanGeometryAudit {
    private BannerFlowCleanGeometryAudit(){}
    private static void check(boolean b,String message){
        if(!b)throw new AssertionError(message);
    }
    private static void inspect(RegimentTravelCorridor route,int width,int count,
                                boolean east,String stage){
        double minAcross=Double.POSITIVE_INFINITY,maxAcross=Double.NEGATIVE_INFINITY;
        double minDepth=Double.POSITIVE_INFINITY,maxDepth=Double.NEGATIVE_INFINITY;
        double[][] positions=new double[count][2];
        for(int i=0;i<count;i++){
            var slot=BannerFlowSlots.slot(i,width);
            var pose=route.behind(slot.behind());
            var target=BannerFlowSlots.target(pose,slot.side(),1.0);
            positions[i][0]=target.x();positions[i][1]=target.z();
            double across=east?target.z():target.x();
            double depth=east?target.x():target.z();
            minAcross=Math.min(minAcross,across);
            maxAcross=Math.max(maxAcross,across);
            minDepth=Math.min(minDepth,depth);
            maxDepth=Math.max(maxDepth,depth);
        }
        check(maxAcross-minAcross>9.0,stage+" collapsed frontage "+
            (maxAcross-minAcross));
        check(maxDepth-minDepth>4.0,stage+" collapsed longitudinal ranks "+
            (maxDepth-minDepth));
        for(int a=0;a<count;a++)for(int b=a+1;b<count;b++){
            double dx=positions[a][0]-positions[b][0];
            double dz=positions[a][1]-positions[b][1];
            check(dx*dx+dz*dz>.50,stage+" pair "+
                a+" and "+b+" overlap on clear terrain");
        }
    }
    public static void main(String[] args){
        final int count=50,columns=9;
        RegimentTravelCorridor path=new RegimentTravelCorridor();
        path.reset(0,0,0,1);
        for(int i=1;i<=220;i++){
            path.record(0,i*.29);
            if(i>30 && i%25==0)
                inspect(path,columns,count,false,"straight march "+i);
        }
        // A square's columns become path-relative around the corner;
        // no giant global 90-degree rectangle rotation.
        for(int i=1;i<=150;i++){
            path.record(i*.29,220*.29);
            if(i>60 && i%25==0)
                inspect(path,columns,count,true,"90 degree turn "+i);
        }
        // A real 180-degree path reversal bends through a U, then straightens.
        for(int i=1;i<=150;i++){
            path.record(150*.29-i*.29,220*.29);
            if(i>65 && i<120 && i%25==0)
                inspect(path,columns,count,true,"180 degree return "+i);
        }
        check(BannerFlowSlots.slot(0,9).side()!=BannerFlowSlots.slot(8,9).side(),
            "front rank must not map all members to one centerline");
        System.out.println("BannerFlowClean 50-soldier flat marching and path-relative turns: PASS");
    }
}