package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;

public final class KingdomTitleRulesTest {
    private KingdomTitleRulesTest() {}
    public static void main(String[] args) {
        var a=new KingdomTitleRules.Strength("a","Aeloria",6,310,900,true);
        var k=new KingdomTitleRules.Strength("k","Khazrad",4,520,1200,true);
        var p=new KingdomTitleRules.Strength("p","Player Crown",8,200,1400,false);
        var all=List.of(a,k,p);
        check("p".equals(KingdomTitleRules.leader(all,"LAND").id()),"holdings leaderboard includes player");
        check("k".equals(KingdomTitleRules.leader(all,"ARMY").id()),"army leaderboard");
        check("p".equals(KingdomTitleRules.leader(all,"WEALTH").id()),"stored wealth leaderboard");
        check(KingdomTitleRules.leader(List.of(a),"ARMY")==null,"no unopposed leaderboard crown");
        check(KingdomTitleRules.leader(List.of(a,new KingdomTitleRules.Strength("t","Tie",6,310,900,true)),"ARMY")==null,"ties do not crown");
        check(!KingdomTitleRules.convincingLead(109,100),"9 percent is not enough to challenge");
        check(KingdomTitleRules.convincingLead(110,100),"10 percent is enough to challenge");
        var events=new ArrayList<KingdomTitleRules.Event>();
        for(int i=0;i<3;i++)events.add(new KingdomTitleRules.Event("HOLD_GAIN",20+i));
        for(int i=0;i<4;i++)events.add(new KingdomTitleRules.Event("BATTLE_WIN",24+i));
        var titles=KingdomTitleRules.behavioral(events,30);
        check(titles.stream().anyMatch(t->t.name().equals("The Relentless Conqueror")),"recent conquest reputation");
        check(titles.stream().anyMatch(t->t.name().equals("The Victorious Standard")),"recent victory streak reputation");
        check(KingdomTitleRules.behavioral(events,90).isEmpty(),"old incidents fade");
        List<KingdomTitleRules.Event> diplomacy=new ArrayList<>();
        for(int i=0;i<4;i++)diplomacy.add(new KingdomTitleRules.Event("TREATY_SIGNED",20+i));
        for(int i=0;i<3;i++)diplomacy.add(new KingdomTitleRules.Event("FOREIGN_SUBTERFUGE",24+i));
        for(int i=0;i<5;i++)diplomacy.add(new KingdomTitleRules.Event("SPY_REPORT",28));
        var diplomaticTitles=KingdomTitleRules.behavioral(diplomacy,30);
        check(diplomaticTitles.stream().anyMatch(t->t.name().equals("The Silver Tongue")),"treaty reputation");
        check(diplomaticTitles.stream().anyMatch(t->t.name().equals("The Webspinner")),"intrigue reputation");
        check(diplomaticTitles.stream().anyMatch(t->t.name().equals("The Far-Seer")),"intelligence reputation");
        events.add(new KingdomTitleRules.Event("ARMY_LOSS",29));
        check(KingdomTitleRules.behavioral(events,30).stream().noneMatch(t->t.name().equals("The Victorious Standard")),"a loss ends the win streak");
        System.out.println("Kingdom distinction rules passed: rankings, ties, stability margin, event thresholds, fading and streaks");
    }
    private static void check(boolean condition,String explanation){if(!condition)throw new AssertionError(explanation);}
}
