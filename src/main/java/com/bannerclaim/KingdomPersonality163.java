package com.bannerclaim;

/** Personality effects are applied to actual action thresholds, never as a
 * predetermined build order. Kept pure for standalone simulation audits. */
final class KingdomPersonality163 {
    private KingdomPersonality163() {}
    static int amplify(String personality,String decision,int original){
        // Existing personality identities and direction are preserved. The
        // stronger swing creates different risk, force, reserve and diplomacy
        // decisions from the first economic cycles rather than late only.
        int result=(int)Math.round(original*1.65);
        return Math.max(-75,Math.min(80,result));
    }
    static double developmentThreshold(String personality){
        return switch(personality){
            case "mercantile" -> -2.0;
            case "expansionist" -> -2.1;
            case "ambitious" -> -1.4;
            case "opportunistic" -> -0.7;
            case "pragmatic" -> -0.4;
            case "cautious","patient","frugal" -> 0.8;
            case "militarist","aggressive" -> 0.7;
            case "isolationist" -> 1.4;
            default -> 0.0;
        };
    }
    static int treatyScore(String personality,boolean commonThreat,boolean sharesBorder,
                           int relations,int otherSoldiers){
        int score=relations/2+(commonThreat?35:0)+(sharesBorder?8:0)
            +Math.min(15,otherSoldiers/10);
        score+=switch(personality){
            case "diplomatic" -> 24;
            case "mercantile","protective" -> 13;
            case "pragmatic","patient" -> 5;
            case "isolationist","expansionist" -> -25;
            case "aggressive","treacherous" -> -18;
            case "vengeful" -> -12;
            default -> 0;
        };
        return score;
    }
    static int treatyLimit(String personality){
        return switch(personality){
            case "diplomatic" -> 3;
            case "mercantile","protective" -> 2;
            case "isolationist","expansionist","aggressive","treacherous" -> 1;
            default -> 2;
        };
    }
}
