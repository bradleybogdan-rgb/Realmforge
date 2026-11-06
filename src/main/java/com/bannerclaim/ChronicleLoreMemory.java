package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Retells short sequences of REAL Chronicle events. This is a bounded, pure
 * calculation performed only when a village's daily news is refreshed. It has
 * no per-villager memories, simulated witnesses or invented historical events.
 */
final class ChronicleLoreMemory {
    private ChronicleLoreMemory() {}

    record Event(long id, long day, String theme, String actor, String other,
                 String subject, String dimension, int x, int z) {}
    record Tale(String theme, String actor, String other, String subject,
                String dimension, int x, int z, String title,
                String publicText, String trustedText, long firstDay, long lastDay) {}

    static List<Tale> recount(List<Event> arrived, long today) {
        Map<String, List<Event>> holds = new LinkedHashMap<>();
        Map<String, List<Event>> losses = new HashMap<>();
        Map<String, List<Event>> feuds = new HashMap<>();
        Map<String, List<Event>> trade = new HashMap<>();
        Map<String, List<Event>> distress = new HashMap<>();
        Map<String, List<Event>> assistance = new HashMap<>();
        for (Event e : arrived) {
            long age = today - e.day();
            if (age < 0 || age > 30) continue;
            if (e.theme().equals("conquest") && !e.subject().isBlank()) {
                // Same name at different coordinates must not merge histories.
                String key=e.dimension()+":"+e.x()+":"+e.z()+":"+e.subject().toLowerCase(Locale.ROOT);
                holds.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
            } else if (e.theme().equals("company_lost") && age <= 12 && !e.actor().isBlank()) {
                losses.computeIfAbsent(e.actor().toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(e);
            } else if (e.theme().equals("war_declared") && !e.actor().isBlank() && !e.other().isBlank()) {
                String a=e.actor().toLowerCase(Locale.ROOT), b=e.other().toLowerCase(Locale.ROOT);
                String pair=a.compareTo(b)<0?a+"/"+b:b+"/"+a;
                feuds.computeIfAbsent(pair, k -> new ArrayList<>()).add(e);
            } else if ((e.theme().equals("trade_opened") || e.theme().equals("trade_ended"))
                    && !e.actor().isBlank() && !e.other().isBlank()) {
                String a=e.actor().toLowerCase(Locale.ROOT), b=e.other().toLowerCase(Locale.ROOT);
                String pair=a.compareTo(b)<0?a+"/"+b:b+"/"+a;
                trade.computeIfAbsent(pair,k -> new ArrayList<>()).add(e);
            } else if ((e.theme().equals("allied_treasury_aid") || e.theme().equals("allied_company_aid"))
                    && !e.actor().isBlank() && !e.other().isBlank()) {
                String pair=e.actor().toLowerCase(Locale.ROOT)+"/"+e.other().toLowerCase(Locale.ROOT);
                assistance.computeIfAbsent(pair,k -> new ArrayList<>()).add(e);
            } else if (e.theme().equals("economic_distress") && !e.actor().isBlank()) {
                distress.computeIfAbsent(e.actor().toLowerCase(Locale.ROOT),k -> new ArrayList<>()).add(e);
            }
        }
        List<Tale> tales = new ArrayList<>();
        for (List<Event> chain : holds.values()) {
            if (chain.size() < 2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            Event first=chain.get(0), last=chain.get(chain.size()-1);
            String hold=last.subject();
            String publicText=hold+" has changed banners "+chain.size()+" times in the reports kept here. "
                +first.actor()+" took it from "+first.other()+", and later "
                +last.actor()+" took it from "+last.other()+". Those walls have seen their share of quarrels.";
            StringBuilder record=new StringBuilder("The recorded changes at ").append(hold).append(": ");
            int from=Math.max(0,chain.size()-4);
            for (int i=from;i<chain.size();i++) {
                Event e=chain.get(i);
                if (i>from) record.append("; ");
                record.append("Day ").append(e.day()).append(": ").append(e.actor())
                    .append(" captured it from ").append(e.other());
            }
            record.append('.');
            tales.add(new Tale("history_contested_hold",last.actor(),last.other(),hold,
                last.dimension(),last.x(),last.z(),"The changing banners of "+hold,
                publicText,record.toString(),first.day(),last.day()));
        }
        for (List<Event> chain : losses.values()) {
            if (chain.size()<2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            Event first=chain.get(0), last=chain.get(chain.size()-1);
            String publicText=last.actor()+" has lost "+chain.size()+" whole fighting regiments "
                +"in battle in the last twelve Minecraft days. That's a hard run of losses for any banner.";
            String trusted="The Chronicle records "+chain.size()+" destroyed regiments for "
                +last.actor()+" between Days "+first.day()+" and "+last.day()
                +". These are complete regiment losses, not individual soldiers.";
            tales.add(new Tale("history_hard_campaign",last.actor(),"","",
                last.dimension(),last.x(),last.z(),"A hard campaign for "+last.actor(),
                publicText,trusted,first.day(),last.day()));
        }
        for (List<Event> chain : feuds.values()) {
            if (chain.size()<2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            Event first=chain.get(0),last=chain.get(chain.size()-1);
            String publicText=first.actor()+" and "+first.other()+" have gone to war "
                +chain.size()+" times in the history heard here. Peace hasn't kept their quarrel buried.";
            String trusted="Recorded declarations of war between "+first.actor()+" and "
                +first.other()+": "+chain.size()+", from Day "+first.day()
                +" through Day "+last.day()+". Only events preserved in the Chronicle are counted.";
            tales.add(new Tale("history_old_feud",first.actor(),first.other(),"",
                last.dimension(),last.x(),last.z(),"The old quarrel of "+first.actor()+" and "+first.other(),
                publicText,trusted,first.day(),last.day()));
        }
        for (List<Event> chain:trade.values()) {
            if (chain.size()<2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            boolean opened=false,ended=false;
            for (Event e:chain) {opened |= e.theme().equals("trade_opened");ended |= e.theme().equals("trade_ended");}
            if (!opened || !ended) continue;
            Event first=chain.get(0),last=chain.get(chain.size()-1);
            String outcome=last.theme().equals("trade_opened")?"trade was opened again":"trade was broken off";
            String publicText="The merchants of "+first.actor()+" and "+first.other()
                +" have seen their bargains made and unmade. The latest report says "
                +outcome+". A trading road has a history of its own.";
            String trusted="The Chronicle records "+chain.size()+" trade changes between "
                +first.actor()+" and "+first.other()+" from Day "+first.day()
                +" through Day "+last.day()+". The latest recorded change: "
                +(last.theme().equals("trade_opened")?"agreement opened":"agreement ended")+".";
            tales.add(new Tale("history_trade_turns",first.actor(),first.other(),"",
                last.dimension(),last.x(),last.z(),"The merchants' changing fortunes",
                publicText,trusted,first.day(),last.day()));
        }
        for (List<Event> chain:distress.values()) {
            if (chain.size()<2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            Event first=chain.get(0),last=chain.get(chain.size()-1);
            String publicText="The counting-houses of "+last.actor()+" have sent word of hard finances "
                +"more than once. Those troubles have been spoken of on "+chain.size()
                +" different occasions in the recent Chronicle.";
            String trusted="Financial-distress reports for "+last.actor()+": "+chain.size()
                +" between Days "+first.day()+" and "+last.day()
                +". These are recorded reports, not a claim about its treasury today.";
            tales.add(new Tale("history_long_hard_times",last.actor(),"","",
                last.dimension(),last.x(),last.z(),"Lean seasons in "+last.actor(),
                publicText,trusted,first.day(),last.day()));
        }
        for (List<Event> chain:assistance.values()) {
            if (chain.size()<2) continue;
            chain.sort(Comparator.comparingLong(Event::id));
            Event first=chain.get(0),last=chain.get(chain.size()-1);
            int money=0,companies=0;
            for(Event e:chain)if(e.theme().equals("allied_treasury_aid"))money++;else companies++;
            String publicText=first.actor()+" has helped "+first.other()+" on "+chain.size()
                +" recorded occasions. Word of "+money+" treasury grants and "+companies
                +" regiment transfers has reached this village.";
            String trusted="These are "+chain.size()+" verified aid transactions from Day "
                +first.day()+" through Day "+last.day()+", not promises or pending requests.";
            tales.add(new Tale("history_allied_support",first.actor(),first.other(),"",
                last.dimension(),last.x(),last.z,"A record of help between allies",
                publicText,trusted,first.day(),last.day()));
        }
        tales.sort(Comparator.comparingLong(Tale::lastDay).reversed());
        return tales.size()<=6 ? tales : new ArrayList<>(tales.subList(0,6));
    }
}
