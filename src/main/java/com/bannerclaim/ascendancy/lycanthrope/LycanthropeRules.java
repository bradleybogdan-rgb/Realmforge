package com.bannerclaim.ascendancy.lycanthrope;

/** Pure timing and movement rules used by the server's hunt and rite controllers. */
public final class LycanthropeRules {
    public enum Phase {
        FULL("Full Moon", 7.5, 11, 4), WANING("Waning Moon", 5.8, 8, 4),
        NEW("New Moon", 3.4, 5, 3), WAXING("Waxing Moon", 6.4, 9, 4);
        public final String title;
        public final double trailSpacing;
        public final double presence;
        public final int stations;
        Phase(String title, double trailSpacing, double presence, int stations) {
            this.title=title; this.trailSpacing=trailSpacing; this.presence=presence; this.stations=stations;
        }
    }
    public static Phase phase(int vanillaPhase) {
        int day=Math.floorMod(vanillaPhase,8);
        if(day==0)return Phase.FULL;
        if(day<4)return Phase.WANING;
        if(day==4)return Phase.NEW;
        return Phase.WAXING;
    }
    public static boolean night(long dayTime) {
        long time=Math.floorMod(dayTime,24000);
        return time>=12750 && time<23250;
    }
    public static boolean rankAvailable(int[] ranks,int family,int marks) {
        if(family<0||family>=6||ranks[family]>=4||marks<ranks[family]+1)return false;
        if(ranks[family]>0)return true;
        int count=0;
        for(int rank:ranks)if(rank>0)count++;
        return count<2;
    }
    public static boolean flank(double facingDot, int footwork) {
        return facingDot <= -.05 + Math.clamp(footwork,0,4)*.09;
    }
    public static double stride(double previous,double speed, double headingDot) {
        if(speed<.085)return Math.max(0,previous-.11);
        return Math.clamp(previous+(headingDot>.8?.085:-.19),0,1);
    }
    private LycanthropeRules() {}
}
