package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Public notices contain verified public accounts, never trusted/spy text. */
final class PublicNoticeRules {
    static final int DAILY_LIMIT=8;
    private static final Set<String> CATEGORIES=Set.of("Trade","Economy","Diplomacy","Military","Conquest","Expansion","Founding","Aid");
    record Fact(long id,long day,String category,String title,String text,String dimension,int x,int z,int priority) {}
    static boolean publicCategory(String category){return CATEGORIES.contains(category);}
    static boolean loreAllowed(String category,String theme){
        return !publicCategory(category)&&!category.equals("War")&&!category.equals("Territory")
            &&!theme.startsWith("realm_")&&!theme.startsWith("wealth_")&&!theme.startsWith("forces_");
    }
    private static String section(String category){
        return switch(category){case "Trade","Economy"->"economy";case "Diplomacy","Founding"->"politics";default->"military";};
    }
    static List<Fact> select(List<Fact> facts,String dimension,int x,int z,long today){
        record Ranked(Fact fact,double score) {}
        List<Ranked> ranked=new ArrayList<>();
        for(Fact f:facts){
            if(!publicCategory(f.category)||f.text.isBlank())continue;
            boolean global=f.dimension.equals("*");
            if(!global&&!f.dimension.equals(dimension))continue;
            long age=today-f.day;if(age<0||age>(f.priority>=3?30:10))continue;
            double distance=global?0:Math.hypot((double)x-f.x,(double)z-f.z);
            if(!global&&distance>4096)continue;
            long travel=global?2:Math.max(0L,(long)(distance/768)-(f.priority-1));
            if(age<travel)continue;
            ranked.add(new Ranked(f,f.priority*120-age*12-distance/96));
        }
        ranked.sort(Comparator.comparingDouble(Ranked::score).reversed().thenComparing((a,b)->Long.compare(b.fact.id,a.fact.id)));
        // A current notice board is small. Reserve one eligible item per broad
        // public-affairs section before filling the remaining spaces by relevance;
        // otherwise a run of military events could hide every trade or treaty.
        Map<Long,Fact> chosen=new LinkedHashMap<>();
        // For repeated openings and closures of the same route, only the most
        // recent public state can appear. Do not select an older, high-priority
        // opening simply because it happens to have a higher relevance score.
        Map<String,Fact> latestRoutes=new LinkedHashMap<>();
        for(Ranked r:ranked){
            Fact f=r.fact;
            String pair=tradePair(f);
            if(pair==null)continue;
            Fact existing=latestRoutes.get(pair);
            if(existing==null||f.day>existing.day||(f.day==existing.day&&f.id>existing.id)){
                latestRoutes.put(pair,f);
            }
        }
        List<Ranked> eligible=new ArrayList<>();
        for(Ranked r:ranked){
            String pair=tradePair(r.fact);
            if(pair!=null&&latestRoutes.get(pair).id!=r.fact.id)continue;
            eligible.add(r);
        }
        for(String group:List.of("military","economy","politics")){
            for(Ranked r:eligible){
                Fact f=r.fact;
                if(section(f.category).equals(group)){
                    chosen.putIfAbsent(f.id,f);
                    break;
                }
            }
        }
        for(Ranked r:eligible){
            if(chosen.size()>=DAILY_LIMIT)break;
            chosen.putIfAbsent(r.fact.id,r.fact);
        }
        return List.copyOf(chosen.values());
    }
    private static String tradePair(Fact fact){
        if(!fact.category.equals("Trade"))return null;
        String title=fact.title;
        if(title.startsWith("Trade ends between "))return title.substring("Trade ends between ".length());
        if(title.startsWith("New trade between "))return title.substring("New trade between ".length());
        return null;
    }
    static String opinion(String category,long seed){
        String[] feelings=switch(section(category)){
            case "economy"->new String[]{"I hope ordinary households see some benefit.","Keeping a household fed matters more to me than a grand announcement.","I'll be listening to what the merchants think.","I hope this brings steadier days for working people."};
            case "military"->new String[]{"I hope our families can stay out of the fighting.","I'd rather see neighbours return safely than hear boasts from a court.","My wish is for quieter roads and fewer reasons to fear them.","I hope the people making these decisions remember the villages."};
            default->new String[]{"I hope the rulers keep the promises they make in public.","I care most about whether the villages are treated fairly.","Courts have their priorities; ordinary people have to live with them.","I'll judge it by what follows, rather than by a fine announcement."};
        };
        return feelings[Math.floorMod(seed,feelings.length)];
    }
    private PublicNoticeRules() {}
}
