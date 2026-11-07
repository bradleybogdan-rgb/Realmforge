package com.bannerclaim;

import java.util.List;

/** Deterministic strategic-choice scenarios; no Minecraft runtime dependency. */
public final class ConquestOutcomePolicyAudit {
    private static int assertions;
    private static void check(boolean condition, String detail) {
        assertions++;
        if (!condition) throw new AssertionError(detail);
    }
    private static ConquestOutcomePolicy.Outcome choice(ConquestOutcomePolicy.Facts f) {
        List<ConquestOutcomePolicy.Ranked> rankings=ConquestOutcomePolicy.rank(f);
        check(!rankings.isEmpty(), "Every real victory must have an achievable resolution");
        check(rankings.stream().anyMatch(r -> r.outcome()==ConquestOutcomePolicy.Outcome.ANNEX),
            "Safe annexation fallback missing");
        return rankings.get(0).outcome();
    }
    public static void main(String[] args) {
        var annex=new ConquestOutcomePolicy.Facts(15,30,1000,500,20,200,900,
            0,30,45,30,0,false,false,0,0,0,true,0);
        check(choice(annex)==ConquestOutcomePolicy.Outcome.ANNEX,
            "Solvent nearby profitable conquest should annex");
        var raid=new ConquestOutcomePolicy.Facts(-15,-15,120,5000,30,800,5100,
            20,15,25,40,320,false,false,0,20,0,true,0);
        check(choice(raid)==ConquestOutcomePolicy.Outcome.SACK,
            "Poor overextended challenger should seize real loot rather than expand");
        var raze=new ConquestOutcomePolicy.Facts(-25,20,1500,0,0,1800,6000,
            0,20,20,100,0,false,false,10,0,0,true,0);
        check(choice(raze)==ConquestOutcomePolicy.Outcome.RAZE,
            "Outmatched challenger should deny a major productive enemy position");
        var liberate=new ConquestOutcomePolicy.Facts(-5,10,1000,0,0,0,4500,
            0,20,50,25,0,false,true,0,0,0,true,0);
        check(choice(liberate)==ConquestOutcomePolicy.Outcome.LIBERATE,
            "Restoring an allied founding realm can outrank unsupported annexation");
        check(ConquestOutcomePolicy.rank(new ConquestOutcomePolicy.Facts(
            -5,10,1000,0,0,0,4500,0,20,50,25,0,false,false,0,0,0,false,0))
                .stream().noneMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.LIBERATE ||
                    r.outcome()==ConquestOutcomePolicy.Outcome.RAZE),
            "Unachievable choices must never be returned");
        check(ConquestOutcomePolicy.sackLoot(0,60,3,50)==0,
            "No free money from a bankrupt enemy");
        check(ConquestOutcomePolicy.sackLoot(10000,0,0,0)==0,
            "Repeated sack of a stripped hold must not farm national treasury");
        check(ConquestOutcomePolicy.sackLoot(10000,0,3,0)==0,
            "Military buildings without productive local income are not a treasury ATM");
        check(ConquestOutcomePolicy.sackLoot(10000,10,2,0)>0,
            "Legitimate productive holding may still pay for a real raid");
        check(ConquestOutcomePolicy.rank(new ConquestOutcomePolicy.Facts(
            -30,-20,100,10000,0,0,5000,0,10,10,100,0,false,false,
            0,0,0,true,0)).stream().anyMatch(r->
                r.outcome()==ConquestOutcomePolicy.Outcome.RAZE),
            "A weaker kingdom must be able to deny an enemy's empty strategic base");
        check(ConquestOutcomePolicy.sackLoot(100,60,3,500)<=100,
            "Loot may never exceed victim's actual treasury");
        check(ConquestOutcomePolicy.sackLoot(800,10,2,0)<=200,
            "Local raid may not drain unlimited national treasury");
        check(ConquestOutcomePolicy.sackLoot(800,10,2,-80)>=0,
            "Low-loot cultural modifiers cannot make negative wealth transfers");
        check(ConquestOutcomePolicy.sackCooldownActive(10L*36000,9L*36000),
            "A recently plundered hold must not be farmable immediately");
        check(!ConquestOutcomePolicy.sackCooldownActive(16L*36000,9L*36000),
            "After recovery a new real siege is possible");
        check(!ConquestOutcomePolicy.sackCooldownActive(10L*36000,-1),
            "A never-sacked hold should be available");
        check(!ConquestOutcomePolicy.sackCooldownActive(1,99999),
            "Old saves or rewound clocks must not create future-based lockouts");
        check(!ConquestOutcomePolicy.fortDamageKeepsClaimValid(12,3),
            "Level III fort at size 12 cannot be downgraded without destroying its legal claim footprint");
        check(ConquestOutcomePolicy.fortDamageKeepsClaimValid(9,3),
            "Level III fort at size 9 may be downgraded to II");
        check(!ConquestOutcomePolicy.fortDamageKeepsClaimValid(6,1),
            "Level I fort at size 6 cannot be removed while retaining size 6");
        check(ConquestOutcomePolicy.fortDamageKeepsClaimValid(3,1),
            "Level I fort at size 3 can be removed safely");
        var opportunity=new ConquestOutcomePolicy.Facts(-7,38,1800,300,25,400,
            5600,0,30,50,36,110,false,false,0,12,0,true,3);
        check(choice(opportunity)==ConquestOutcomePolicy.Outcome.ANNEX,
            "Funded distant productive forward base with new accessible targets should remain a viable annex");
        check(ConquestOutcomePolicy.rank(raid,false).stream()
                .noneMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.SACK),
            "A hold in global raid recovery cannot offer sacking to a different attacker");
        check(ConquestOutcomePolicy.rank(raid,false).stream()
                .anyMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.ANNEX),
            "Raid recovery must not block normal territorial conquest");
        check(ConquestOutcomePolicy.rank(raid,false).stream()
                .anyMatch(r->r.outcome()==ConquestOutcomePolicy.Outcome.RAZE),
            "Raid recovery must not make strategic denial inaccessible");
        var equal=ConquestOutcomePolicy.rank(annex);
        check(equal.equals(ConquestOutcomePolicy.rank(annex)),
            "Same state should not invent an arbitrary roll or global option quota");
        System.out.println("Conquest outcomes audit passed: "+assertions+
            " strategic and resource-conservation assertions");
    }
}
