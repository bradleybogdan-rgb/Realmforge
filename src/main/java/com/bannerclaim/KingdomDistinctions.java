package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Lightweight, save-persistent kingdom distinctions. Read on demand from
 * the politics ledger, not from each AI tick. Event labels are observational:
 * the existing strategic AI already calculates army/territory/treasury strength. */
final class KingdomDistinctions {
    private KingdomDistinctions() {}
    private static final String KEY="bannerclaim_kingdom_distinctions_v1";
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load,null);
    private static final int MAX_EVENTS=96,MAX_REALMS=128;
    private static final long HOLD_DAYS=3;
    static final class History {
        final List<KingdomTitleRules.Event> events=new ArrayList<>();
        final Map<String,Integer> total=new HashMap<>();
        CompoundTag save(String id){
            CompoundTag n=new CompoundTag();n.putString("id",id);
            CompoundTag totals=new CompoundTag();total.forEach(totals::putInt);n.put("totals",totals);
            ListTag eventsTag=new ListTag();for(var e:events){CompoundTag item=new CompoundTag();item.putString("kind",e.kind());item.putLong("day",e.day());eventsTag.add(item);}n.put("events",eventsTag);return n;
        }
        static History load(CompoundTag n){
            History h=new History();CompoundTag totals=n.getCompound("totals");for(String name:totals.getAllKeys())h.total.put(name,Math.max(0,totals.getInt(name)));
            for(Tag tag:n.getList("events",Tag.TAG_COMPOUND)){
                CompoundTag item=(CompoundTag)tag;
                if(h.events.size()<MAX_EVENTS)h.events.add(new KingdomTitleRules.Event(item.getString("kind"),item.getLong("day")));
            }
            return h;
        }
    }
    static final class Rank {
        String holder="",candidate="";long since=0;
        CompoundTag save(String category){CompoundTag n=new CompoundTag();n.putString("category",category);n.putString("holder",holder);n.putString("candidate",candidate);n.putLong("since",since);return n;}
        static Rank load(CompoundTag n){Rank r=new Rank();r.holder=n.getString("holder");r.candidate=n.getString("candidate");r.since=n.getLong("since");return r;}
    }
    static final class State extends SavedData {
        final Map<String,History> histories=new LinkedHashMap<>();
        final Map<String,Rank> ranks=new HashMap<>();
        static State load(CompoundTag n,net.minecraft.core.HolderLookup.Provider lookup){
            State s=new State();for(Tag tag:n.getList("histories",Tag.TAG_COMPOUND)){
                CompoundTag entry=(CompoundTag)tag;if(s.histories.size()<MAX_REALMS)s.histories.put(entry.getString("id"),History.load(entry));
            }
            for(Tag tag:n.getList("ranks",Tag.TAG_COMPOUND)){
                CompoundTag entry=(CompoundTag)tag;s.ranks.put(entry.getString("category"),Rank.load(entry));
            }return s;
        }
        @Override public CompoundTag save(CompoundTag n,net.minecraft.core.HolderLookup.Provider lookup){
            ListTag historiesTag=new ListTag();histories.forEach((id,history)->historiesTag.add(history.save(id)));n.put("histories",historiesTag);
            ListTag ranksTag=new ListTag();ranks.forEach((category,rank)->ranksTag.add(rank.save(category)));n.put("ranks",ranksTag);return n;
        }
    }
    private static State state(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(FACTORY,KEY);}
    private static long day(MinecraftServer server){return Math.max(0,NpcKingdomManager.simulationNow(server)/24000L);}
    static void record(MinecraftServer server,String id,String kind){
        if(server==null||id==null||id.isBlank()||!List.of("HOLD_GAIN","HOLD_LOSS","BATTLE_WIN","ARMY_LOSS","VASSAL_GAIN","TREATY_SIGNED","FOREIGN_SUBTERFUGE","SPY_REPORT").contains(kind))return;
        State state=state(server);
        History history=state.histories.get(id);
        if(history==null){if(state.histories.size()>=MAX_REALMS)return;history=new History();state.histories.put(id,history);}
        long today=day(server);
        history.events.removeIf(e->today-e.day()>60);
        history.events.add(new KingdomTitleRules.Event(kind,today));
        while(history.events.size()>MAX_EVENTS)history.events.remove(0);
        history.total.merge(kind,1,(a,b)->Math.min(1000000,a+b));state.setDirty();
    }
    static List<KingdomTitleRules.Strength> standings(MinecraftServer server){
        List<KingdomTitleRules.Strength> rows=new ArrayList<>();
        for(var k:NpcKingdomManager.state(server).kingdoms.values()){
            int army=k.patrols.stream().mapToInt(p->Math.max(0,p.strength)).sum();
            rows.add(new KingdomTitleRules.Strength("npc:"+k.name.toLowerCase(java.util.Locale.ROOT),k.name,k.territories.size(),army,k.treasury,true));
        }
        for(String id:DiplomacyManager.spyKingdomTeams(server)){
            rows.add(new KingdomTitleRules.Strength(id,DiplomacyManager.displayName(server,id),
                ClaimEvents.countKingdomHoldings(server,id),PatrolManager.kingdomStandingArmy(server,id),
                ClaimEvents.storedKingdomTreasury(server,id),false));
        }
        rows.sort(Comparator.comparing(KingdomTitleRules.Strength::name));return rows;
    }
    static Map<String,List<String>> titles(MinecraftServer server){
        List<KingdomTitleRules.Strength> entries=standings(server);
        State saved=state(server);
        long today=day(server);
        Map<String,List<String>> result=new LinkedHashMap<>();
        for(var e:entries)result.put(e.id(),new ArrayList<>());
        for(String category:List.of("LAND","ARMY","WEALTH")){
            var leading=KingdomTitleRules.leader(entries,category);
            Rank rank=saved.ranks.computeIfAbsent(category,k->new Rank());
            KingdomTitleRules.Strength previous=null;
            for(var e:entries)if(e.id().equals(rank.holder)){previous=e;break;}
            if(previous==null){
                String replacement=leading==null?"":leading.id();
                if(!rank.holder.equals(replacement)){rank.holder=replacement;rank.candidate="";rank.since=today;saved.setDirty();}
            }else if(leading!=null&&!leading.id().equals(rank.holder)
                    &&KingdomTitleRules.convincingLead(KingdomTitleRules.value(leading,category),KingdomTitleRules.value(previous,category))){
                if(!rank.candidate.equals(leading.id())){rank.candidate=leading.id();rank.since=today;saved.setDirty();}
                else if(today-rank.since>=HOLD_DAYS){rank.holder=leading.id();rank.candidate="";saved.setDirty();}
            }else if(!rank.candidate.isBlank()){
                rank.candidate="";saved.setDirty();
            }
            if(!rank.holder.isBlank()&&result.containsKey(rank.holder)){
                KingdomTitleRules.Strength holder=entries.stream().filter(e->e.id().equals(rank.holder)).findFirst().orElse(null);
                if(holder!=null){result.get(holder.id()).add(KingdomTitleRules.display(category)+" — "+KingdomTitleRules.description(category)+" ("+KingdomTitleRules.value(holder,category)+")");}
            }
        }
        for(var e:entries){
            History history=saved.histories.get(e.id());
            if(history!=null){
                for(var title:KingdomTitleRules.behavioral(history.events,today))result.get(e.id()).add(title.name()+" — "+title.detail());
                if(history.total.getOrDefault("HOLD_GAIN",0)>=10)result.get(e.id()).add("The Storied Conquerors — "+history.total.get("HOLD_GAIN")+" recorded captured holdings (historical)");
            }
            if(result.get(e.id()).isEmpty())result.get(e.id()).add("No current distinction — holdings "+e.holdings()+", army "+e.army()+", treasury "+e.treasury());
        }
        return result;
    }
    static List<String> forKingdom(Map<String,List<String>> all,String id){
        return all.getOrDefault(id,List.of("No current distinction"));
    }
}
