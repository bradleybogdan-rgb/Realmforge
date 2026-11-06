package com.bannerclaim;
/** Source-restored 1.6 injury likelihoods. Rolls are inclusive 1..100. */
final class HeroInjuries {
    private HeroInjuries() {}
    static int deathChance(int previousDefeats){
        return Math.min(75,3+Math.max(0,previousDefeats)*5);
    }
    static String outcome(int d100,int previousDefeats){
        if(d100<1||d100>100)throw new IllegalArgumentException("Hero injury roll must be 1..100");
        if(d100<=deathChance(previousDefeats))return "Death";
        if(d100<=25)return "Damaged arm";
        if(d100<=45)return "Crippled leg";
        if(d100<=60)return "Lost eye";
        if(d100<=70)return "Old wound";
        return "Recovered";
    }
}
