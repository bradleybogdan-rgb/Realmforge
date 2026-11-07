package com.bannerclaim;

/**
 * Pure, simulation-independent feudal rules. The production KingdomManager
 * controls actual saved holdings, war, and emerald transactions.
 */
public final class VassalagePolicy {
    private VassalagePolicy() {}

    public static final int BASE_TRIBUTE_PERCENT = 15;
    public static final int MIN_TREASURY_RESERVE = 150;
    public static final long TRIBUTE_CYCLE_TICKS = 36000L;
    /** Real recognition is not a one-cycle revolving door: a paid or legally
     * recognized independence settlement grants a 12-cycle bilateral truce.
     * This does not forbid other kingdoms' legitimate wars, create free cash,
     * or guarantee that the independent realm can survive after the truce. */
    public static final int RECOGNIZED_INDEPENDENCE_TRUCE_CYCLES = 12;

    /** Final capitals can be targeted only while a real war is active, by
     * an independent invader, against a still-independent last-hold kingdom. */
    public static boolean eligibleCapital(boolean atWar,int holdingCount,
            int targetIndex,boolean invaderSubject,boolean defenderSubject) {
        return atWar && holdingCount==1 && targetIndex==0
            && !invaderSubject && !defenderSubject;
    }

    public record Tribute(int calculated,int transferred,int unpaid,String reason) {}

    /** Deduct real currency once, from positive recurring surplus only. The
     * same amount must be credited to the liege, subject to treasury ceiling. */
    public static Tribute tribute(int realNetSurplus,int subjectTreasury,
            int liegeTreasury,int safetyReserve,int ratePercent) {
        int due=Math.max(0,realNetSurplus)*Math.max(0,Math.min(35,ratePercent))/100;
        int available=Math.max(0,subjectTreasury-Math.max(MIN_TREASURY_RESERVE,safetyReserve));
        int room=Math.max(0,1_000_000-liegeTreasury);
        int transferred=Math.min(due,Math.min(available,room));
        return new Tribute(due,transferred,due-transferred,
            due==0?"NO_SURPLUS":transferred==due?"PAID":
            available==0?"RESERVE_PROTECTED":room==0?"LIEGE_TREASURY_FULL":"PARTIAL");
    }

    /**
     * Independence is earned through actual political and military conditions;
     * never a per-cycle random escape roll or a guaranteed rebellion quota.
     * Pressure measures sustained dissatisfaction, not time since subjugation.
     */
    public record AutonomyFacts(int loyalty,int pressure,int relations,
            int subjectSoldiers,int liegeSoldiers,int subjectTreasury,int liegeTreasury,
            int subjectNetSurplus,int recentTributePaid,boolean liegeDefendedSubject,
            boolean liegeFailedToDefend,int cyclesSubjugated) {}
    public record AutonomyReview(int loyalty,int pressure,int loyaltyChange,
            boolean mayNegotiate,int proposedBuyout,boolean mayRebel,String cause) {}

    public static AutonomyReview reviewAutonomy(AutonomyFacts f) {
        int change=0;
        if(f.relations()<=-55)change-=2;
        else if(f.relations()<=-20)change--;
        else if(f.relations()>=40)change+=2;
        else if(f.relations()>=10)change++;
        if(f.liegeDefendedSubject())change+=2;
        if(f.liegeFailedToDefend())change-=3;
        if(f.subjectSoldiers()>=12
                &&f.subjectSoldiers()>=Math.max(1,f.liegeSoldiers())*2)change-=2;
        if(f.liegeTreasury()<150&&f.subjectSoldiers()>=8)change--;
        if(f.subjectTreasury()<150&&f.liegeTreasury()>=800
                &&f.subjectNetSurplus()<0)change--;
        // Actual tribute is evidence of a burden, but a solvent and protected
        // subject does not become disloyal just because a payment was made.
        if(f.recentTributePaid()>0&&f.subjectTreasury()<400
                &&!f.liegeDefendedSubject())change--;
        change=Math.max(-5,Math.min(3,change));
        int loyalty=Math.max(0,Math.min(100,f.loyalty()+change));
        int pressure=loyalty<=35
            ?Math.min(100,Math.max(0,f.pressure())+2+(35-loyalty)/10)
            :Math.max(0,Math.max(0,f.pressure())-3);
        boolean mature=f.cyclesSubjugated()>=12;
        int expectedTribute=Math.max(0,f.subjectNetSurplus())*
            BASE_TRIBUTE_PERCENT/100;
        // The buyout is paid from saved national treasury, not inventory.
        int buyout=Math.max(200,Math.min(10000,expectedTribute*8));
        boolean affordable=f.subjectTreasury()>=300+buyout
            &&f.liegeTreasury()<=1_000_000-buyout;
        boolean liegeCannotEnforce=f.subjectSoldiers()>=8 &&
            (f.subjectSoldiers()*3>=Math.max(1,f.liegeSoldiers())*4
                ||(f.liegeTreasury()<150&&f.subjectSoldiers()>=f.liegeSoldiers()));
        boolean petition=mature&&pressure>=24&&(affordable||liegeCannotEnforce);
        boolean rebel=mature&&pressure>=42&&f.subjectSoldiers()>=8
            &&f.subjectSoldiers()*3>=Math.max(1,f.liegeSoldiers())*2;
        return new AutonomyReview(loyalty,pressure,change,petition,
            affordable?buyout:0,rebel,
            f.liegeFailedToDefend()?"ABANDONED":
            f.relations()<=-20?"HOSTILE_RELATIONS":
            liegeCannotEnforce?"LIEGE_WEAK":"POLITICAL_FRICTION");
    }

    /** Deliberately one-hop feudal graph. A would-be overlord that is itself
     * subordinated may not establish a nested hierarchy. */
    public static boolean mayImpose(boolean self,boolean conquerorSubject,
            boolean defenderSubject,boolean defenderFinalCapital) {
        return !self && !conquerorSubject && !defenderSubject && defenderFinalCapital;
    }
}
