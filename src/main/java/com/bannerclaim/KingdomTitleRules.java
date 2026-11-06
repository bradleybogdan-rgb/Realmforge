package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Pure title rules. Titles describe real standings and recorded outcomes;
 * they NEVER add a second combat, diplomacy, or economic bonus. */
final class KingdomTitleRules {
    private KingdomTitleRules() {}
    record Strength(String id, String name, int holdings, int army, long treasury, boolean npc) {}
    record Event(String kind, long day) {}
    record Title(String name, String detail) {}
    static long value(Strength kingdom,String category){return switch(category){
        case "LAND" -> kingdom.holdings();
        case "ARMY" -> kingdom.army();
        case "WEALTH" -> kingdom.treasury();
        default -> 0;
    };}
    static String display(String category){return switch(category){
        case "LAND" -> "The Vast Dominion";
        case "ARMY" -> "The Great Host";
        case "WEALTH" -> "The Golden Crown";
        default -> "Unranked";
    };}
    static String description(String category){return switch(category){
        case "LAND" -> "Most recorded holdings";
        case "ARMY" -> "Largest standing army by living roster strength";
        case "WEALTH" -> "Largest recorded treasury (NPC treasury or player holding reserves; excludes inventories)";
        default -> "";
    };}
    static Strength leader(List<Strength> kingdoms,String category){
        if(kingdoms.size()<2)return null;
        List<Strength> sorted=new ArrayList<>(kingdoms);
        sorted.sort(Comparator.comparingLong((Strength a)->value(a,category)).reversed().thenComparing(Strength::id));
        if(value(sorted.get(0),category)<=0||value(sorted.get(0),category)==value(sorted.get(1),category))return null;
        return sorted.get(0);
    }
    /** A 10% lead deters leadership bouncing after tiny gains or losses. */
    static boolean convincingLead(long challenger,long incumbent){
        return challenger>incumbent && challenger-incumbent>=Math.max(1,incumbent/10);
    }
    static List<Title> behavioral(List<Event> events,long today){
        int captured=0,lost=0,victories=0,defeats=0,vassals=0,treaties=0,subterfuge=0,spies=0;
        long lastGain=-1,lastLoss=-1;
        int victoryStreak=0,defeatStreak=0;
        for(Event event:events){
            if(event.day()>today||today-event.day()>30)continue;
            switch(event.kind()){
                case "HOLD_GAIN" -> {captured++;lastGain=Math.max(lastGain,event.day());}
                case "HOLD_LOSS" -> {lost++;lastLoss=Math.max(lastLoss,event.day());}
                case "VASSAL_GAIN" -> vassals++;
                case "TREATY_SIGNED" -> treaties++;
                case "FOREIGN_SUBTERFUGE" -> subterfuge++;
                case "SPY_REPORT" -> spies++;
                case "BATTLE_WIN" -> victories++;
                case "ARMY_LOSS" -> defeats++;
                default -> {}
            }
        }
        // Use chronological recent outcomes for the streak, not lifetime totals.
        for(int i=events.size()-1;i>=0;i--){
            Event event=events.get(i);
            if(event.day()>today||today-event.day()>30)continue;
            if(event.kind().equals("BATTLE_WIN")){if(defeatStreak>0)break;victoryStreak++;}
            else if(event.kind().equals("ARMY_LOSS")){if(victoryStreak>0)break;defeatStreak++;}
        }
        List<Title> titles=new ArrayList<>();
        if(captured>=3)titles.add(new Title("The Relentless Conqueror",captured+" holdings captured in the last 30 Minecraft days"));
        if(vassals>=3)titles.add(new Title("The High Overlord",vassals+" holdings vassalized through successful raids in 30 Minecraft days"));
        if(lost>=3)titles.add(new Title("The Crumbling Crown",lost+" holdings lost in the last 30 Minecraft days"));
        if(lost>=2 && captured>=2 && lastGain>lastLoss)titles.add(new Title("The Resurgent Crown","Lost ground and subsequently recaptured holdings within 30 days"));
        if(treaties>=4)titles.add(new Title("The Silver Tongue",treaties+" bilateral treaties concluded in 30 days"));
        if(subterfuge>=3)titles.add(new Title("The Webspinner",subterfuge+" embargo or isolation policies funded in 30 days"));
        if(spies>=5)titles.add(new Title("The Far-Seer",spies+" successful intelligence reports in 30 days"));
        if(victoryStreak>=4)titles.add(new Title("The Victorious Standard",victoryStreak+" consecutive recorded battlefield victories"));
        if(defeatStreak>=4)titles.add(new Title("The Broken Spear",defeatStreak+" consecutive recorded regiment losses"));
        if(victories>=5 && defeats>=5)titles.add(new Title("The Bloodied Banner",victories+" victories and "+defeats+" regiment losses in 30 days"));
        return List.copyOf(titles);
    }
}
