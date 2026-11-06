package com.bannerclaim;

/**
 * A narrative lens over existing kingdom figures, NOT a new happiness resource.
 * The result is recalculated from a daily kingdom snapshot, never ticked on NPCs.
 */
final class VillageSentiment {
    private VillageSentiment() {}
    record State(int treasury, int netPerCycle, int weariness, boolean atWar,
                 int recentCompanyLosses, int recentHoldingLosses, int recentConquests) {}
    record Mood(String theme, int tone) {}

    static Mood mood(State s) {
        int tone=50 + Math.max(-18,Math.min(18,s.netPerCycle()/8))
            + (s.treasury()>=1600?10:s.treasury()<200?-12:0)
            - s.weariness()/3 - (s.atWar()?10:0)
            - Math.min(18,s.recentCompanyLosses()*4)
            - Math.min(18,s.recentHoldingLosses()*8)
            + Math.min(9,s.recentConquests()*3);
        tone=Math.max(0,Math.min(100,tone));
        String theme;
        if (s.atWar() && s.weariness()>=55) theme="village_sentiment_exhausted";
        else if (s.atWar() && s.weariness()>=20) theme="village_sentiment_warweary";
        else if (!s.atWar() && s.weariness()>=35) theme="village_sentiment_recovering";
        else if (s.netPerCycle()< -15 || s.treasury()<200) theme="village_sentiment_lean";
        else if (s.atWar()) theme="village_sentiment_wartime";
        else if (tone>=65 && s.netPerCycle()>0) theme="village_sentiment_content";
        else theme="village_sentiment_steady";
        return new Mood(theme,tone);
    }
    static String opinion(int relation, boolean atWar) {
        if (atWar) return "village_opinion_enemy";
        if (relation<=-55) return "village_opinion_hostile";
        if (relation<=-20) return "village_opinion_wary";
        if (relation>=55) return "village_opinion_friend";
        if (relation>=20) return "village_opinion_warm";
        return "";
    }
}
