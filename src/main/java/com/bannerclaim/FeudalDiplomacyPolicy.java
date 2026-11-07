package com.bannerclaim;

/**
 * Shared, deterministic strategic policy for feudal bargaining and independence.
 * No Minecraft classes, world mutations, random rolls, free currencies or troops.
 * NPC strategy calls these rules today; future player proposals may invoke the
 * same appraisal before presenting an explicit accept/counter/decline decision.
 */
public final class FeudalDiplomacyPolicy {
    private FeudalDiplomacyPolicy() {}

    public static final int PETITION_COOLDOWN_CYCLES=4;
    public static final int COUNTER_VALID_CYCLES=3;
    public static final int SETTLEMENT_RESERVE=300;
    public enum Action { REMAIN, PETITION, REBEL, PREPARE }
    public enum Answer { ACCEPT, COUNTER, REJECT }
    public record Situation(
        int subjectTreasury,int overlordTreasury,
        int subjectSoldiers,int overlordSoldiers,int overlordNearbySoldiers,
        int subjectHoldings,int subjectNetSurplus,int recentTribute,
        int loyalty,int pressure,int overlordOtherWars,
        boolean subjectAtExternalWar,String personality,String nationalFocus) {}
    public record Strategy(Action action,int rebellionOpportunity,int rebellionThreshold,
                           int requestedPrice,String reason) {}
    public record Bargain(Answer answer,int requestedPrice,int counterPrice,
                          int subjectAffordableLimit,String reason) {}

    public static int affordable(Situation s){
        int deficit=Math.max(0,-s.subjectNetSurplus());
        // A ransom cannot strip a nation of money needed for real recurring bills.
        return Math.max(0,s.subjectTreasury()-
            Math.max(SETTLEMENT_RESERVE,SETTLEMENT_RESERVE+Math.min(1500,deficit*3)));
    }
    /** Opportunity, not grievances alone, decides whether to gamble on war.
     * Front commitments and physically nearby home-defense forces matter.
     * Personality changes willingness to risk the same actual circumstances. */
    public static int rebellionOpportunity(Situation s){
        int own=Math.max(0,s.subjectSoldiers()),liege=Math.max(1,s.overlordSoldiers());
        int score=25;
        if(own*3>=liege*5)score+=27;
        else if(own>=liege)score+=18;
        else if(own*3>=liege*2)score+=5;
        else score-=25;
        score+=Math.min(36,Math.max(0,s.overlordOtherWars())*12);
        if(s.overlordNearbySoldiers()>=own&&own>0)score-=12;
        else if(s.overlordNearbySoldiers()*2<own)score+=8;
        if(s.pressure()>=65)score+=15;
        else if(s.pressure()>=50)score+=8;
        if(s.subjectTreasury()<150)score-=10;
        else if(s.subjectTreasury()>=600&&s.subjectNetSurplus()>=0)score+=9;
        if(s.subjectAtExternalWar())score-=26;
        score+=switch(s.personality()){
            case "aggressive","opportunistic","ambitious","expansionist" -> 9;
            case "cautious","patient","diplomatic","mercantile" -> -9;
            default -> 0;
        };
        score+=switch(s.nationalFocus()){
            case "MILITARY_PREPARATION","TERRITORIAL_EXPANSION" -> 5;
            case "DIPLOMATIC_OUTREACH","ECONOMIC_DEVELOPMENT" -> -5;
            default -> 0;
        };
        return score;
    }
    public static Strategy strategy(Situation s,VassalagePolicy.AutonomyReview review,
            boolean petitionCoolingDown,boolean activeCounter) {
        int opportunity=rebellionOpportunity(s);
        // Desperate, long-oppressed subjects may revolt at a genuinely risky
        // moment; an ordinary dissatisfied subject demands better odds.
        // The existing strict army/age/pressure gate still applies first.
        int threshold=s.pressure()>=70?23:36;
        boolean ready=review.mayRebel()&&opportunity>=threshold;
        boolean mayPetition=review.mayNegotiate()&&!petitionCoolingDown;
        // An imminent revolt is not always rational when an affordable,
        // enforceable settlement can produce recognized peace instead.
        if(ready&&(opportunity>=threshold+15
            ||(!mayPetition&&!activeCounter)
            ||(s.pressure()>=75&&s.subjectTreasury()<SETTLEMENT_RESERVE)))
            return new Strategy(Action.REBEL,opportunity,threshold,0,
                "strong revolutionary opportunity relative to peaceful options");
        if(activeCounter||mayPetition)
            return new Strategy(Action.PETITION,opportunity,threshold,
                review.proposedBuyout(),"negotiation preferred to risky rebellion");
        if(ready)
            return new Strategy(Action.REBEL,opportunity,threshold,0,
                "no affordable diplomatic avenue and viable military opening");
        return new Strategy(review.mayNegotiate()||review.mayRebel()
            ?Action.PREPARE:Action.REMAIN,opportunity,threshold,0,
            "prepare real treasury, local forces, allies or political leverage");
    }

    /** Overlord decides independently; its bargaining position is not an
     * entitlement to imprison a militarily ungovernable subject. */
    public static Bargain assessOffer(Situation s,int requestedPrice){
        int offer=Math.max(0,requestedPrice);
        int affordable=affordable(s);
        if(offer>affordable)
            return new Bargain(Answer.REJECT,offer,0,affordable,
                "subject cannot meet protected treasury reserve");
        int strategicValue=Math.max(0,s.subjectHoldings()-1)*140
            +Math.max(0,s.subjectNetSurplus())*3
            +Math.max(0,s.recentTribute())*6;
        int normalDemand=Math.min(10000,Math.max(200,350+strategicValue));
        boolean overextended=s.overlordOtherWars()>=2
            ||s.overlordTreasury()<150
            ||s.subjectSoldiers()*3>=Math.max(1,s.overlordSoldiers())*4;
        // Very hostile, powerful subjects can force recognition at a reduced
        // price. An overlord still has to knowingly choose that concession.
        boolean untenable=s.pressure()>=55
            &&(overextended||s.subjectSoldiers()>=s.overlordSoldiers()*2);
        if(offer==0){
            if(untenable)return new Bargain(Answer.ACCEPT,0,0,affordable,
                "overlord concedes to avoid an unwinnable independence war");
            return new Bargain(Answer.REJECT,0,0,affordable,
                "overlord can still enforce tribute without compensation");
        }
        int demand=overextended?Math.max(200,normalDemand*2/3):normalDemand;
        if(untenable || offer>=demand)
            return new Bargain(Answer.ACCEPT,offer,0,affordable,
                untenable?"overlord recognizes untenable subjugation":"real buyout offsets expected loss");
        if(affordable>=demand)
            return new Bargain(Answer.COUNTER,offer,demand,affordable,
                "overlord requests compensation proportional to lost income and holdings");
        return new Bargain(Answer.REJECT,offer,0,affordable,
            "offer below overlord reservation value; no funded counteroffer");
    }

    /** An NPC subject has a real right to decline an unaffordable
     * counteroffer. No money moves before an accepted transaction. */
    public static boolean acceptCounter(Situation s,int price) {
        return price>0&&price<=affordable(s)
            &&(s.pressure()>=36||s.overlordOtherWars()>=1
                ||s.loyalty()<=25);
    }
}
