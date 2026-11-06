package com.bannerclaim;

/** Checks the noticeboard/map's shared player-facing sentiment vocabulary. */
public final class VillageRecognitionAudit {
    private static void expect(String expected,String actual){
        if(!expected.equals(actual))throw new AssertionError("Expected '"+expected+"' but got '"+actual+"'");
    }
    public static void main(String[] args){
        expect("Neutral",VillageSocialRules.sentiment(0,0,false,false,true));
        expect("Uneasy",VillageSocialRules.sentiment(-1,0,false,false,true));
        expect("Resentful",VillageSocialRules.sentiment(-20,0,false,false,true));
        expect("Hostile",VillageSocialRules.sentiment(-60,0,false,false,true));
        expect("Friendly",VillageSocialRules.sentiment(20,0,false,false,true));
        expect("Welcoming",VillageSocialRules.sentiment(60,0,false,false,true));
        expect("Neutral",VillageSocialRules.sentiment(0,80,false,false,false));
        expect("Neutral",VillageSocialRules.sentiment(0,100,false,true,false));
        expect("Wary (kingdom relations)",VillageSocialRules.sentiment(70,-26,false,false,false));
        expect("Hostile (kingdom relations)",VillageSocialRules.sentiment(70,-55,false,false,false));
        expect("Hostile (at war)",VillageSocialRules.sentiment(100,90,true,false,false));
        expect("Stranger",VillageSocialRules.tier(0));
        expect("Village Hero",VillageSocialRules.tier(100));
        System.out.println("Village recognition audit passed: local sentiment, diplomatic hostility, war override, familiarity tiers");
    }
}
