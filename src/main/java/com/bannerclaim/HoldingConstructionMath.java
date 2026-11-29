package com.bannerclaim;

final class HoldingConstructionMath {
    static final long CYCLE_TICKS = 36000L;
    static final int BUILD_CYCLES = 3;
    static final int VISUAL_STAGES = 16;
    static long constructionDuration() { return CYCLE_TICKS * BUILD_CYCLES; }
    static double progress(long now,long startedAt,long readyAt){
        if(readyAt<=startedAt)return now>=readyAt?1.0:0.0;
        return Math.max(0.0,Math.min(1.0,(double)(now-startedAt)/(readyAt-startedAt)));
    }
    static int visualStage(long now,long startedAt,long readyAt){
        if(now<startedAt)return 0;
        return Math.max(1,Math.min(VISUAL_STAGES,(int)Math.floor(progress(now,startedAt,readyAt)*VISUAL_STAGES)));
    }
    static double requiredProgress(int x,int y,int z,int height,boolean detail){
        int hash=(x/4*73428767)^(z/4*912367)^(x*19937)^(z*11213);
        hash ^= (hash >>> 16);
        double stagger=(hash & 255)/255.0 * 0.16;
        double normalized=height<=1?0.0:(double)y/(height-1);
        double threshold=0.02+normalized*0.76+stagger+(detail?0.09:0.0);
        return Math.min(0.995,threshold);
    }
    static final int COMMITTED_INTENT = 7;
    private HoldingConstructionMath() {}

    static int intentScore(String order,String grandPosture,String personality,
            boolean aimingAtSite,boolean nearSite){
        if(order==null)return 0;
        if(order.equals("WITHDRAW")||order.equals("RETURN")||order.equals("HOLD")
            ||order.equals("RELIEF")||order.equals("SITE_GUARD")||order.equals("ASSIST"))return 0;
        if(order.equals("SITE_RAID"))return 10;
        int score=switch(order){
            case "OFFENSIVE","OPPORTUNITY" -> 5;
            case "MUSTER" -> 3;
            default -> 1;
        };
        if(aimingAtSite && (order.equals("OFFENSIVE")||order.equals("OPPORTUNITY")
            ||order.equals("MUSTER")))score+=3;
        if(grandPosture!=null&&grandPosture.contains("OFFENSIVE"))score+=2;
        if("aggressive".equals(personality)||"expansionist".equals(personality))score+=1;
        if(nearSite)score+=1;
        return Math.min(10,score);
    }

    static boolean raidersDestroy(int attackers,int defenders){
        return attackers>0 && defenders<=0;
    }
    static boolean cycleCompleted(long now,long readyAt){
        return now>=readyAt;
    }

    static int guardsRequested(int enemyIntent,boolean targeted,int alreadyAssigned,int localDefenders){
        if(enemyIntent<=1 || (localDefenders>0&&alreadyAssigned==0&&!targeted))return 0;
        return targeted&&enemyIntent>=COMMITTED_INTENT ? 2:1;
    }
}
