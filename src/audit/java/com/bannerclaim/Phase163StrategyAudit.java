package com.bannerclaim;

/** Standalone invariant audit without Minecraft or NeoForge bootstrap. */
public final class Phase163StrategyAudit {
    private static void check(boolean ok,String problem){if(!ok)throw new AssertionError(problem);}
    public static void main(String[] args){
        check(NpcKingdomStability.administration(1,0,80)==0,"founding hold is affordable");
        check(NpcKingdomStability.administration(8,18,600)>150,"mature admin is substantive");
        check(NpcKingdomStability.administration(20,150,600)<=360,"cap protects kingdom solvency");
        check(NpcKingdomStability.developmentNetGain(150,180,8,20,22)<=30,
              "development evaluates net revenue after admin");
        check(KingdomPersonality163.amplify("aggressive","risk",-15)<-15,
              "stronger aggression without overriding AI");
        check(KingdomPersonality163.developmentThreshold("expansionist")
            <KingdomPersonality163.developmentThreshold("isolationist"),
            "different investment appetite");
        check(KingdomPersonality163.treatyLimit("diplomatic")
            >KingdomPersonality163.treatyLimit("isolationist"),
            "selective formal alliance capacities");
        check(KingdomPersonality163.treatyScore("treacherous",false,true,65,50)
            <KingdomPersonality163.treatyScore("diplomatic",false,true,65,50),
            "treaty personality must influence real decisions");
        System.out.println("Phase 16.3 policy audit passed: admin cap, net development, personality and alliance selectivity");
    }
}
