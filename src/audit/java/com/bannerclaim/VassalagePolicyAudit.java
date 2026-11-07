package com.bannerclaim;

/** Test invariant gates without a running Minecraft server. */
public final class VassalagePolicyAudit {
    private static int count;
    private static void require(boolean ok,String reason) {
        count++;
        if(!ok)throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        require(!VassalagePolicy.eligibleCapital(true,3,0,false,false),
            "Capital must be protected while noncapitals remain");
        require(VassalagePolicy.eligibleCapital(true,1,0,false,false),
            "Last standalone capital must be siegable in real war");
        require(!VassalagePolicy.eligibleCapital(false,1,0,false,false),
            "No passive peacetime capital acquisition");
        require(!VassalagePolicy.eligibleCapital(true,1,0,true,false),
            "Subjects cannot become nested lieges");
        require(!VassalagePolicy.eligibleCapital(true,1,0,false,true),
            "Already subdued capitals must not be spam-vassalized");
        require(!VassalagePolicy.mayImpose(true,false,false,true),
            "A realm cannot vassalize itself");
        require(!VassalagePolicy.mayImpose(false,true,false,true),
            "Cannot create nested overlords");
        require(VassalagePolicy.mayImpose(false,false,false,true),
            "Defeated independent last capital should preserve identity as a vassal");
        var paid=VassalagePolicy.tribute(40,600,500,150,15);
        require(paid.calculated()==6 && paid.transferred()==6 && paid.unpaid()==0,
            "Tribute is 15 percent of positive recurring surplus: real debit and credit only");
        var insolvency=VassalagePolicy.tribute(-300,1000,300,150,15);
        require(insolvency.transferred()==0 && insolvency.calculated()==0,
            "Insolvent vassal must not pay tribute using borrowed or free money");
        var reserve=VassalagePolicy.tribute(100,155,1000,150,15);
        require(reserve.transferred()==5 && reserve.unpaid()==10,
            "Safety reserve must cap tribute but never mint the unpaid balance");
        var ceiling=VassalagePolicy.tribute(400,2000,999990,150,15);
        require(ceiling.transferred()==10 && ceiling.unpaid()==50,
            "Full overlord treasury cannot silently destroy or mint emeralds");
        var zero=VassalagePolicy.tribute(400,2000,1_000_000,150,15);
        require(zero.transferred()==0,"Full liege treasury must prevent charge");
        var safety=VassalagePolicy.tribute(100,300,100,320,15);
        require(safety.transferred()==0,"Real protected local reserves are respected");
        var conservative=VassalagePolicy.tribute(1000,100000,100,150,15);
        require(conservative.transferred()==150,"Tribute share remains proportional, no arbitrary percentage bonus");
        require(VassalagePolicy.tribute(100,500,100,150,500).calculated()<=35,
            "Corrupted rate cannot exceed a bounded rate");
        var loyal=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            80,0,75,8,60,2000,5000,60,9,true,false,80));
        require(loyal.loyalty()>80&&!loyal.mayNegotiate()&&!loyal.mayRebel(),
            "Protected loyal subjects do not inevitably rebel just because cycles pass");
        var fresh=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            5,90,-100,30,12,5000,100,40,6,false,true,1));
        require(!fresh.mayNegotiate()&&!fresh.mayRebel(),
            "Recent capital surrender cannot instantly reverse with a free independence exploit");
        var bought=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            17,40,-80,6,100,2500,9000,120,15,false,false,30));
        require(bought.mayNegotiate()&&bought.proposedBuyout()>=200
            &&!bought.mayRebel(),
            "Rich but militarily weak subject can buy independence from actual treasury");
        var rebellious=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            10,60,-90,20,25,100,4000,-12,0,false,true,40));
        require(rebellious.mayRebel()&&!rebellious.mayNegotiate()
                &&rebellious.proposedBuyout()==0,
            "Hostile credible army can fight independence but cannot buy it with phantom cash");
        var trapped=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            5,100,-100,2,100,0,4000,-80,0,false,true,120));
        require(!trapped.mayRebel()&&!trapped.mayNegotiate(),
            "A helpless bankrupt realm cannot mint a victory or acquire free soldiers");
        var weakened=VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            10,40,-80,30,12,0,40,-80,0,false,false,60));
        require(weakened.mayNegotiate()&&weakened.proposedBuyout()==0,
            "Liege too weak to enforce subjugation can peacefully release a strong subject");
        require(VassalagePolicy.reviewAutonomy(new VassalagePolicy.AutonomyFacts(
            30,20,-50,12,12,500,500,20,0,false,false,16)).pressure()>=20,
            "Sustained discontent increases rather than resetting independence pressure");
        System.out.println("Vassalage policy audit passed: "+count+
            " siege eligibility, feudal hierarchy and treasury-conservation assertions");
    }
}
