package com.bannerclaim;

import java.util.List;

/** Independent pure-Java regression audit for real siege-choice policy. */
public final class ConquestOutcomePolicyAudit {
    private static int assertions;
    private static void check(boolean condition,String why){
        assertions++;
        if(!condition)throw new AssertionError(why);
    }
    private static ConquestOutcomePolicy.Outcome choose(ConquestOutcomePolicy.Facts f){
        List<ConquestOutcomePolicy.Ranked> options=ConquestOutcomePolicy.rank(f);
        check(options.size()>=2,"Real victory must have multiple feasible options");
        check(options.stream().anyMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.ANNEX),
            "Actual ownership transfer must remain a possible choice");
        check(options.stream().noneMatch(r->r.outcome()==null),
            "Unknown outcomes must never be suggested");
        return options.get(0).outcome();
    }
    public static void main(String[] args) {
        var hold=new ConquestOutcomePolicy.Facts(
            15,30,1000,20,200,900,0,30,45,30,0,
            false,0,0,0,true,0,3,14,false,true,3,0);
        check(choose(hold)==ConquestOutcomePolicy.Outcome.ANNEX,
            "Solvent local conquest with surviving defense should annex");

        var raid=new ConquestOutcomePolicy.Facts(
            -15,-15,120,30,800,5100,20,15,25,40,320,
            false,0,20,0,true,0,40,3,true,false,4,1000);
        check(choose(raid)==ConquestOutcomePolicy.Outcome.SACK,
            "Retreating exhausted remote force should prefer productive loot over futile annexation");

        var destroy=new ConquestOutcomePolicy.Facts(
            -25,20,1500,0,1800,6000,10,10,20,100,0,
            false,10,0,0,true,0,90,3,true,false,8,2000);
        check(choose(destroy)==ConquestOutcomePolicy.Outcome.RAZE,
            "A weak attacker should deny an enemy's materially valuable military outpost");

        var foothold=new ConquestOutcomePolicy.Facts(
            -7,38,1800,25,400,5600,0,30,50,36,110,
            false,0,12,0,true,3,10,20,false,true,4,500);
        check(choose(foothold)==ConquestOutcomePolicy.Outcome.ANNEX,
            "An affordable isolated forward base enabling continuing war can be strategically worthwhile");

        var abandoned=new ConquestOutcomePolicy.Facts(
            -7,38,1800,25,400,5600,35,20,50,80,110,
            false,0,12,0,true,0,80,2,true,false,4,500);
        check(choose(abandoned)!=ConquestOutcomePolicy.Outcome.ANNEX,
            "Deep enemy territory with no supporting offensive and immediate counterattack must not be annexed by habit");

        check(ConquestOutcomePolicy.rank(raid,false).stream()
            .noneMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.SACK),
            "Any kingdom's current raid recovery must block all other potential raiders");
        check(ConquestOutcomePolicy.rank(raid,false).stream()
            .anyMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.ANNEX),
            "Raid recovery cannot prevent genuine annexation");
        check(ConquestOutcomePolicy.rank(raid,false).stream()
            .anyMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.RAZE),
            "Raid recovery cannot force a land transfer instead of strategic razing");

        int basic=ConquestOutcomePolicy.sackLoot(10000,40,120,3,0,0);
        int treasuryOffice=ConquestOutcomePolicy.sackLoot(10000,40,120,3,75,0);
        int market=ConquestOutcomePolicy.sackLoot(10000,40,120,3,25,0);
        check(basic>0&&treasuryOffice>market&&market>basic,
            "A genuine high-tier treasury and market should meaningfully increase spoils");
        check(treasuryOffice<=750,
            "One conquest should not siphon unlimited pooled national wealth");
        check(ConquestOutcomePolicy.sackLoot(10000,0,100,3,75,0)==0,
            "Unproductive gutted holding cannot repeatedly farm national treasury");
        check(ConquestOutcomePolicy.sackLoot(0,40,120,3,75,0)==0,
            "Empty victim treasury means zero minted loot");
        check(ConquestOutcomePolicy.sackLoot(20,40,120,3,75,0)<=20,
            "Cannot plunder more real emeralds than the victim owns");
        check(ConquestOutcomePolicy.sackLoot(10000,20,200,2,0,0)
            <ConquestOutcomePolicy.sackLoot(10000,20,20,2,0,0),
            "Local share of real kingdom production must constrain national treasury plunder");
        check(ConquestOutcomePolicy.sackLoot(10000,40,120,3,0,100)
            >ConquestOutcomePolicy.sackLoot(10000,40,120,3,0,-50),
            "Actual cultural loot modifiers must retain meaningful effects");
        check(ConquestOutcomePolicy.sackCooldownActive(10L*36000,9L*36000),
            "Cannot sack the same hold again before six completed economic cycles");
        check(!ConquestOutcomePolicy.sackCooldownActive(16L*36000,9L*36000),
            "Raid recovery expires; no permanent dead-end");
        check(!ConquestOutcomePolicy.sackCooldownActive(1,99999),
            "Saved clock rewinds must not impose future-based lockouts");
        check(!ConquestOutcomePolicy.fortDamageKeepsClaimValid(12,3),
            "Sack cannot downgrade size 12 fort to an illegal footprint");
        check(ConquestOutcomePolicy.fortDamageKeepsClaimValid(9,3),
            "Sack can downgrade level III at size 9 to legal level II");
        check(!ConquestOutcomePolicy.fortDamageKeepsClaimValid(6,1),
            "Sack cannot demolish level I fort supporting size 6");
        check(ConquestOutcomePolicy.fortDamageKeepsClaimValid(3,1),
            "Size 3 holding has no tier-dependent fort footprint");
        check(ConquestOutcomePolicy.rank(foothold).equals(ConquestOutcomePolicy.rank(foothold)),
            "Same real circumstances must produce same ranked choice without quota or random roll");
        check(ConquestOutcomePolicy.rank(raid).stream()
            .allMatch(r->r.outcome()!=null&&r.why()!=null&&!r.why().isBlank()),
            "All available outcomes must provide reasons for simulation analytics");

        System.out.println("Conquest 3-outcome policy audit passed: "+assertions+
            " financial, distance, siege, recovery and strategic-value assertions");
    }
}
