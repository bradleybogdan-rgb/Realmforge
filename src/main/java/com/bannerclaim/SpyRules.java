package com.bannerclaim;

/** Shared mission catalogue; the server validates every purchase against these rules. */
final class SpyRules {
    static final int MAX_ACTIVE=3, MAX_REPORTS=24, MAX_LINES=256;
    enum Topic {
        ECONOMY("Economy",150,60,"Treasury, income, upkeep, trade and development."),
        MILITARY("Military strength",200,90,"Regiments, soldiers, recruitment, garrisons and equipment."),
        POLITICS("Political standings",150,60,"Wars, alliances, relations, truces and war weariness."),
        INTENT("Intent & priorities",250,120,"Current objectives, pressure targets and intended campaigns."),
        CULTURE("Culture & personality",100,60,"Culture, personality, kingdom types and their effects."),
        STRATEGY("Strategy & doctrine",300,180,"Military plans, strategic posture and tactical assessments."),
        POSITIONS("Troop positions",350,120,"Regiment coordinates, destinations, orders and holding locations.");
        final String label,description;
        final int cost,seconds;
        Topic(String label,int cost,int seconds,String description) {
            this.label=label;this.cost=cost;this.seconds=seconds;this.description=description;
        }
        static Topic parse(String id) {
            try { return valueOf(id); } catch(IllegalArgumentException exception) { return null; }
        }
    }
    static String limited(String text,int max) {
        if(text.length()<=max)return text;
        int end=max;
        if(end>0&&Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end);
    }
    private SpyRules() {}
}
