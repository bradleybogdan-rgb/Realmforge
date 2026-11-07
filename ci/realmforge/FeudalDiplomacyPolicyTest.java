package com.bannerclaim;

/** Standalone policy contract; run by CI with plain javac and no Minecraft runtime. */
public final class FeudalDiplomacyPolicyTest {
    private static void require(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    private static FeudalDiplomacyPolicy.Situation situation(
        int subjectMoney,int overlordMoney,int subjectArmy,int liegeArmy,
        int nearby,int holdings,int net,int tribute,int loyalty,int pressure,
        int fronts,boolean subjectWar,String personality,String focus){
        return new FeudalDiplomacyPolicy.Situation(subjectMoney,overlordMoney,
            subjectArmy,liegeArmy,nearby,holdings,net,tribute,
            loyalty,pressure,fronts,subjectWar,personality,focus);
    }
    public static void main(String[] args){
        var normal=situation(4000,4000,16,16,16,1,0,0,30,45,0,false,"pragmatic","");
        var counter=FeudalDiplomacyPolicy.assessOffer(normal,200);
        require(counter.answer()==FeudalDiplomacyPolicy.Answer.COUNTER,
            "strong liege must counter 200 offer for valuable subject");
        require(counter.counterPrice()>200,"counter must be meaningful");
        require(FeudalDiplomacyPolicy.acceptCounter(normal,counter.counterPrice()),
            "solvent, dissatisfied subject can accept affordable counter");

        var insufficient=situation(600,4000,16,16,16,3,-150,10,15,50,0,false,"pragmatic","");
        var refused=FeudalDiplomacyPolicy.assessOffer(insufficient,200);
        require(refused.answer()==FeudalDiplomacyPolicy.Answer.REJECT,
            "overlord can deny unaffordable or inadequate ransom");
        require(refused.counterPrice()==0,"refusal cannot transfer/counter phantom money");
        require(!FeudalDiplomacyPolicy.acceptCounter(insufficient,900),
            "unaffordable price must never settle");

        var vulnerable=situation(4000,80,32,12,0,2,10,5,10,85,2,false,"opportunistic","");
        var release=FeudalDiplomacyPolicy.assessOffer(vulnerable,200);
        require(release.answer()==FeudalDiplomacyPolicy.Answer.ACCEPT,
            "outmatched liege should accept viable peaceful release");
        var free=FeudalDiplomacyPolicy.assessOffer(vulnerable,0);
        require(free.answer()==FeudalDiplomacyPolicy.Answer.ACCEPT,
            "outmatched lord may concede when enforcing rule is untenable");
        require(FeudalDiplomacyPolicy.assessOffer(normal,0).answer()
            ==FeudalDiplomacyPolicy.Answer.REJECT,
            "strong liege cannot grant free independence without pressure");

        var unrest=new VassalagePolicy.AutonomyReview(12,75,-2,false,0,true,"HOSTILE_RELATIONS");
        var desperate=situation(100,4000,16,16,16,1,-10,0,12,75,0,false,"pragmatic","");
        var act=FeudalDiplomacyPolicy.strategy(desperate,unrest,false,false);
        require(act.action()==FeudalDiplomacyPolicy.Action.REBEL,
            "desperate, sufficiently armed and mature subject must have rebellion option");
        var calm= new VassalagePolicy.AutonomyReview(75,15,1,false,0,false,"STABLE");
        require(FeudalDiplomacyPolicy.strategy(normal,calm,false,false).action()
            ==FeudalDiplomacyPolicy.Action.REMAIN,
            "loyal subject must not enter forced independence cycle");

        var occupied=situation(200,4000,16,16,16,1,-10,0,15,50,0,false,"pragmatic","");
        var distracted=situation(200,4000,16,16,0,1,-10,0,15,50,2,false,"pragmatic","");
        require(FeudalDiplomacyPolicy.rebellionOpportunity(distracted)
            >FeudalDiplomacyPolicy.rebellionOpportunity(occupied),
            "enemy fronts and remote overlord armies must produce safer rebel opportunity");
        var inWar=situation(200,4000,16,16,0,1,-10,0,15,50,2,true,"pragmatic","");
        require(FeudalDiplomacyPolicy.rebellionOpportunity(inWar)
            <FeudalDiplomacyPolicy.rebellionOpportunity(distracted),
            "existing foreign threat must discourage reckless uprising");

        var rich=new VassalagePolicy.AutonomyReview(20,46,-2,true,200,false,"POLITICAL_FRICTION");
        require(FeudalDiplomacyPolicy.strategy(normal,rich,false,false).action()
            ==FeudalDiplomacyPolicy.Action.PETITION,
            "negotiable subject must actually petition");
        require(FeudalDiplomacyPolicy.strategy(normal,rich,true,false).action()
            ==FeudalDiplomacyPolicy.Action.PREPARE,
            "petition cooldown must prevent repeated futile negotiations");
        require(FeudalDiplomacyPolicy.strategy(normal,rich,true,true).action()
            ==FeudalDiplomacyPolicy.Action.PETITION,
            "saved counteroffer may be processed during ordinary petition cooldown");

        System.out.println("FEUDAL_DIPLOMACY_POLICY PASS: accept counter reject, "+
            "affordability reserve, opportunity, peaceful loyalty, conditional rebellion, "+
            "and negotiation cooldown");
    }
}
