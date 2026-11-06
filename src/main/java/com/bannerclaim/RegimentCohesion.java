package com.bannerclaim;

/** Identical cohesion/route thresholds for production and laboratory regiments.
 * One aggregate sample every ten ticks; no soldier-level morale AI.
 */
final class RegimentCohesion {
    private RegimentCohesion(){}
    static double target(int inRanks,int alive,int initial,int flank,boolean formationChange){
        double cohesive=alive==0?0:inRanks*100.0/alive;
        double loss=1.0-alive/(double)Math.max(1,initial);
        double target=Math.max(0,Math.min(100,cohesive-22.0*loss));
        if(formationChange)target=Math.max(60,target);
        return Math.max(0,Math.min(100,target-(flank==2?22:flank==1?12:0)));
    }
    static double approach(double integrity,double target,boolean routed){
        if(routed)return integrity;
        return Math.max(0,Math.min(100,integrity+
            Math.max(-7.0,Math.min(3.0,target-integrity))));
    }
    static boolean shouldRoute(double integrity,boolean enemiesInContact,boolean grace){
        return enemiesInContact && !grace && integrity<20.0;
    }
    static boolean hasRallied(double integrity){return integrity>=55.0;}
}
