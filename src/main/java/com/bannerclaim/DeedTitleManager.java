package com.bannerclaim;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.saveddata.SavedData;

/** Deeds describe identity; fame controls recognition, never title severity. */
final class DeedTitleManager {
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load,null);
    static final class Profile {
        final Map<String,DeedTitles.Progress> progress=new LinkedHashMap<>();
        final Map<String,Set<String>> known=new HashMap<>(),villages=new HashMap<>();
        final Map<String,Integer> infamy=new HashMap<>();
        final Map<String,Long> legendarySince=new HashMap<>();
        LocalTitleHistory local=new LocalTitleHistory();
        final Map<String,Integer> goodwillFractions=new HashMap<>();
        long lastCrimeDay=Long.MIN_VALUE;
        long creditDay=Long.MIN_VALUE;int dailyCredits,grandInfamy;
        CompoundTag save(){
            CompoundTag tag=new CompoundTag();ListTag records=new ListTag();
            progress.forEach((key,p)->{CompoundTag n=new CompoundTag();n.putString("key",key);n.putInt("count",p.count());n.putString("subject",p.subject());
                n.put("known",strings(known.getOrDefault(key,Set.of())));n.put("villages",strings(villages.getOrDefault(key,Set.of())));records.add(n);});
            tag.put("records",records);CompoundTag scores=new CompoundTag();infamy.forEach(scores::putInt);tag.put("infamyV2",scores);
            CompoundTag dates=new CompoundTag();legendarySince.forEach(dates::putLong);tag.put("legendarySince",dates);
            tag.putLong("creditDay",creditDay);tag.putInt("dailyCredits",dailyCredits);tag.putInt("grandInfamy",grandInfamy);tag.putLong("lastCrimeDay",lastCrimeDay);tag.put("localCases",local.save());
            CompoundTag fractions=new CompoundTag();goodwillFractions.forEach(fractions::putInt);tag.put("goodwillFractions",fractions);return tag;
        }
        private static ListTag strings(Set<String> values){ListTag result=new ListTag();values.forEach(s->result.add(StringTag.valueOf(s)));return result;}
        private static Set<String> strings(ListTag list){Set<String> result=new HashSet<>();for(Tag raw:list)if(result.size()<64)result.add(raw.getAsString());return result;}
        static Profile load(CompoundTag tag){
            Profile p=new Profile();for(Tag raw:tag.getList("records",Tag.TAG_COMPOUND)){
                if(p.progress.size()>=192)break;CompoundTag n=(CompoundTag)raw;String key=n.getString("key");
                p.progress.put(key,new DeedTitles.Progress(Math.max(0,n.getInt("count")),n.getString("subject")));
                p.known.put(key,strings(n.getList("known",Tag.TAG_STRING)));
                var places=strings(n.getList("villages",Tag.TAG_STRING));if(!places.isEmpty())p.villages.put(key,places);
            }
            if(tag.contains("infamyV2")){
                CompoundTag scores=tag.getCompound("infamyV2");for(String key:scores.getAllKeys())if(p.infamy.size()<64)p.infamy.put(key,Math.max(0,Math.min(100,scores.getInt(key))));
            }else{
                // Old instant severity scores are retained only as modest local notoriety.
                Set<String> realms=new HashSet<>();p.known.values().forEach(realms::addAll);
                for(String realm:realms){Map<String,DeedTitles.Progress> deeds=new HashMap<>();p.progress.forEach((key,value)->{if(p.known.getOrDefault(key,Set.of()).contains(realm))deeds.put(key,value);});
                    if(p.infamy.size()<64)p.infamy.put(realm,Math.min(14,DeedTitles.notoriety(deeds)));}
            }
            CompoundTag dates=tag.getCompound("legendarySince");for(String key:dates.getAllKeys())if(p.legendarySince.size()<64)p.legendarySince.put(key,dates.getLong(key));
            p.creditDay=tag.contains("creditDay")?tag.getLong("creditDay"):Long.MIN_VALUE;p.dailyCredits=Math.max(0,Math.min(100,tag.getInt("dailyCredits")));
            p.grandInfamy=tag.contains("grandInfamy")?Math.max(0,Math.min(100,tag.getInt("grandInfamy"))):p.infamy.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            p.lastCrimeDay=tag.contains("lastCrimeDay")?tag.getLong("lastCrimeDay"):p.creditDay;
            p.local=LocalTitleHistory.load(tag.getCompound("localCases"));
            if(!tag.contains("localCases"))for(var record:p.progress.entrySet())for(String place:p.villages.getOrDefault(record.getKey(),Set.of())){
                int split=place.lastIndexOf('@');if(split>0)p.local.record(record.getKey(),place.substring(0,split),place.substring(split+1),record.getValue().subject(),record.getValue().count(),Math.max(0,p.creditDay));
            }
            CompoundTag fractions=tag.getCompound("goodwillFractions");for(String key:fractions.getAllKeys())if(p.goodwillFractions.size()<64)p.goodwillFractions.put(key,Math.floorMod(fractions.getInt(key),GoodwillRules.SCALE));
            return p;
        }
    }
    static final class State extends SavedData {
        final Map<UUID,Profile> players=new LinkedHashMap<>();
        static State load(CompoundTag tag,net.minecraft.core.HolderLookup.Provider ignored){
            State s=new State();for(Tag raw:tag.getList("players",Tag.TAG_COMPOUND)){
                if(s.players.size()>=256)break;CompoundTag n=(CompoundTag)raw;if(n.hasUUID("id"))s.players.put(n.getUUID("id"),Profile.load(n));
            }return s;
        }
        @Override public CompoundTag save(CompoundTag tag,net.minecraft.core.HolderLookup.Provider ignored){
            ListTag list=new ListTag();players.forEach((id,p)->{CompoundTag n=p.save();n.putUUID("id",id);list.add(n);});tag.put("players",list);return tag;
        }
    }
    private static State state(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(FACTORY,"bannerclaim_deed_titles_v1");}
    private static long day(ServerPlayer player){return player.server.overworld().getGameTime()/24000;}
    static void record(ServerPlayer player,String criterion,String subject,int amount,String realm,boolean publicNow){
        recordAt(player,criterion,subject,amount,realm,publicNow,player.serverLevel(),player.blockPosition());
    }
    static void recordAt(ServerPlayer player,String criterion,String subject,int amount,String realm,boolean publicNow,ServerLevel level,net.minecraft.core.BlockPos pos){
        if(amount<=0)return;State state=state(player.server);Profile p=state.players.get(player.getUUID());
        if(p==null){if(state.players.size()>=256)return;p=new Profile();state.players.put(player.getUUID(),p);}
        if(!p.progress.containsKey(criterion)&&p.progress.size()>=192)return;
        var previous=p.progress.getOrDefault(criterion,new DeedTitles.Progress(0,subject));var before=DeedTitles.earned(criterion,previous);
        var next=new DeedTitles.Progress((int)Math.min(Integer.MAX_VALUE,(long)previous.count()+amount),SpyRules.limited(subject,52));p.progress.put(criterion,next);
        if(publicNow){
            String village=WorldChronicle.standingVillageKey(level,pos);observe(p,criterion,realm,village);
            p.local.record(criterion,realm,village,subject,amount,day(player));
            if(DeedTitles.criminalCriterion(criterion)){settleDecay(p,day(player));p.lastCrimeDay=day(player);}
            int change=(int)Math.min(Integer.MAX_VALUE,DeedTitles.notorietyUnits(Map.of(criterion,next))-DeedTitles.notorietyUnits(Map.of(criterion,previous)));
            creditInfamy(p,realm,TitleReputationRules.incidentReward(criterion,amount,change),day(player));
        }
        var after=DeedTitles.earned(criterion,next);state.setDirty();
        if(after!=null&&(before==null||before.rank()!=after.rank()))player.sendSystemMessage(Component.literal(
            "Deed milestone: "+after.name()+". Severity rank "+after.rank()+"/6; this does not expand recognition. Public titles depend on renown and notoriety."));
    }
    static void creditInfamy(Profile p,String realm,int requested,long today){
        if(requested>0){settleDecay(p,today);p.lastCrimeDay=today;}
        if(p.creditDay!=today){p.creditDay=today;p.dailyCredits=0;}
        if(!p.infamy.containsKey(realm)&&p.infamy.size()>=64)return;
        int current=p.infamy.getOrDefault(realm,0);
        int award=Math.max(0,Math.min(RenownRules.dailyUpgrade(p.dailyCredits,requested),TitleReputationRules.severityCap(p.progress)-p.grandInfamy));
        p.infamy.put(realm,Math.min(100,current+award));p.dailyCredits+=award;p.grandInfamy+=award;
        if(current+award>=70)p.legendarySince.putIfAbsent(realm,today);
        if(p.grandInfamy>=70)p.legendarySince.putIfAbsent("*",today);
    }
    static void announce(ServerPlayer player,String criterion,String realm){
        State s=state(player.server);Profile p=s.players.get(player.getUUID());if(p==null||realm.isBlank()||!p.progress.containsKey(criterion))return;
        String village=WorldChronicle.standingVillageKey(player.serverLevel(),player.blockPosition());observe(p,criterion,realm,village);
        if(!criterion.startsWith("boss:")&&!p.local.marks.containsKey(LocalTitleHistory.key(criterion,realm,village))){var progress=p.progress.get(criterion);p.local.record(criterion,realm,village,progress.subject(),progress.count(),day(player));}s.setDirty();
    }
    private static void observe(Profile p,String key,String realm,String village){
        if(!realm.isBlank()){Set<String> realms=p.known.computeIfAbsent(key,k->new HashSet<>());if(realms.size()<64)realms.add(realm);}
        Set<String> places=p.villages.computeIfAbsent(key,k->new HashSet<>());if(places.size()<64)places.add(realm+"@"+village);
    }
    /** Local labels never propagate, regardless of rank, fame or elapsed time. */
    static Map<String,DeedTitles.Progress> eligible(Profile p,String realm,String village,long today){
        Map<String,DeedTitles.Progress> result=new HashMap<>();
        Map<String,DeedTitles.Progress> localBest=new HashMap<>();
        if(village==null)for(var mark:p.local.marks.values())if(mark.realm.equals(realm)){
            var candidate=p.local.effective(mark,today);var previous=localBest.get(mark.criterion);
            if(previous==null||candidate.count()>previous.count())localBest.put(mark.criterion,candidate);
        }
        p.progress.forEach((key,progress)->{
            if(key.startsWith("boss:"))return;
            boolean visible=village==null?p.known.getOrDefault(key,Set.of()).contains(realm):p.villages.getOrDefault(key,Set.of()).contains(realm+"@"+village);
            if(!visible)return;
            if(village!=null){var mark=p.local.marks.get(LocalTitleHistory.key(key,realm,village));if(mark!=null)progress=p.local.effective(mark,today);}
            else if(localBest.containsKey(key))progress=localBest.get(key);
            if(progress!=null&&DeedTitles.earned(key,progress)!=null)result.put(key,progress);
        });return result;
    }
    static int notoriety(Profile p,String realm,long today){
        int faded=decay(p,today);int score=Math.max(0,p.infamy.getOrDefault(realm,0)-faded);
        for(var origin:p.infamy.entrySet()){
            Long since=p.legendarySince.get(origin.getKey());
            int current=Math.max(0,origin.getValue()-faded);if(since!=null&&current>=70&&today>=since+RenownRules.delay("infamy:"+origin.getKey(),realm,3))score=Math.max(score,current);
        }
        Long worldwide=p.legendarySince.get("*");int overall=Math.max(0,p.grandInfamy-faded);if(worldwide!=null&&overall>=70&&today>=worldwide+RenownRules.delay("infamy:*",realm,3))score=Math.max(score,overall);
        return Math.min(score,TitleReputationRules.severityCap(p.progress));
    }
    private static int decay(Profile p,long today){if(p.lastCrimeDay==Long.MIN_VALUE)return 0;long quiet=Math.max(0,today-p.lastCrimeDay);return quiet<180?0:(int)Math.min(100,1+(quiet-180)/30);}
    private static void settleDecay(Profile p,long today){int faded=decay(p,today);if(faded>0){p.grandInfamy=Math.max(0,p.grandInfamy-faded);p.infamy.replaceAll((key,value)->Math.max(0,value-faded));if(p.grandInfamy<70)p.legendarySince.remove("*");}}
    static int totalNotoriety(ServerPlayer player){Profile p=state(player.server).players.get(player.getUUID());return p==null?0:Math.min(Math.max(0,p.grandInfamy-decay(p,day(player))),TitleReputationRules.severityCap(p.progress));}
    static int notoriety(ServerPlayer player,String realm){
        Profile p=state(player.server).players.get(player.getUUID());return p==null?0:notoriety(p,realm,day(player));
    }
    private static List<DeedTitles.Title> titles(ServerPlayer player,String realm,String village){
        Profile p=state(player.server).players.getOrDefault(player.getUUID(),new Profile());
        List<DeedTitles.Title> candidates=new ArrayList<>();
        eligible(p,realm,village,day(player)).forEach((key,progress)->{var title=DeedTitles.earned(key,progress);if(title!=null)candidates.add(title);});
        int renown=RenownManager.recognizedRenown(player,realm),notoriety=notoriety(p,realm,day(player));
        boolean cruel=p.progress.getOrDefault("civilian",new DeedTitles.Progress(0,"")).count()>0||p.progress.getOrDefault("pet",new DeedTitles.Progress(0,"")).count()>=5||p.progress.getOrDefault("assault",new DeedTitles.Progress(0,"")).count()>=250;
        var identity=TitleReputationRules.identity(renown,notoriety,DiplomacyManager.isKingdomLeader(player.server,player.getUUID()),cruel);
        if(identity!=null&&identity.name().equals("Crime Lord")&&p.progress.getOrDefault("vandalism",new DeedTitles.Progress(0,"")).count()>p.progress.getOrDefault("theft",new DeedTitles.Progress(0,"")).count())identity=new DeedTitles.Title(identity.criterion(),"Ruin Lord",identity.rank(),identity.weight(),true);
        if(identity!=null)candidates.add(identity);
        if(renown>=30){
            Set<String> published=RenownManager.publicDeedTypes(player,realm);
            p.progress.forEach((key,progress)->{if(key.startsWith("boss:")&&published.contains(key)){var title=DeedTitles.earned(key,progress);if(title!=null)candidates.add(title);}});
        }
        if(village!=null&&p.local.pardoned(realm,village,notoriety))candidates.removeIf(DeedTitles.Title::criminal);
        return DeedTitles.select(candidates);
    }
    private static String scope(DeedTitles.Title title){return title.criterion().startsWith("legend:")?(title.rank()>=3?"Global":"Kingdom"):title.criterion().startsWith("boss:")?"Kingdom":"Local";}
    static List<DeedTitles.Title> known(ServerPlayer player,String realm){return titles(player,realm,null);}
    static int goodwillRate(ServerPlayer player,String realm,String village){return GoodwillRules.rate(titles(player,realm,village).stream().filter(t->village!=null||!scope(t).equals("Local")).toList());}
    static String titleDetails(ServerPlayer player,String realm){
        Profile p=state(player.server).players.getOrDefault(player.getUUID(),new Profile());
        List<String> descriptions=new ArrayList<>();int renown=RenownManager.recognizedRenown(player,realm),infamy=notoriety(player,realm);
        for(var title:known(player,realm)){
            var progress=title.criterion().startsWith("boss:")?p.progress.get(title.criterion()):eligible(p,realm,null,day(player)).get(title.criterion());
            String cause=title.criterion().startsWith("legend:")?title.name()+"\nRecognized heroic fame "+renown+", notoriety "+infamy+". Current fame determines this public identity.\nGoodwill gains: "+(title.criminal()?"-":"+")+(title.rank()*10)+"% where recognized. Criminal penalties stack to a full lock at -100%.":DeedTitles.description(title,progress);
            descriptions.add(scope(title)+" title. Local severity fades one rank per 180 quiet days. Service or an official's bribe can clear your name locally.\n"+cause);
        }return SpyRules.limited(String.join("\n\n",descriptions),2000);
    }
    static String reaction(ServerPlayer player,String realm,String village,int diplomacy,boolean war,long seed){
        Profile p=state(player.server).players.getOrDefault(player.getUUID(),new Profile());
        boolean changed=false;for(String key:p.progress.keySet())if(p.known.getOrDefault(key,Set.of()).contains(realm)&&p.villages.getOrDefault(key,Set.of()).isEmpty()){
            observe(p,key,realm,village);changed=true;
        }if(changed)state(player.server).setDirty();
        var titles=titles(player,realm,village);if(titles.isEmpty())return "";
        var criminal=titles.stream().filter(DeedTitles.Title::criminal).findFirst().orElse(null);
        var chosen=criminal!=null&&Math.floorMod(seed,3)!=0?criminal:titles.get((int)Math.floorMod(seed,titles.size()));
        String stance=war||diplomacy<=-26?" Your reputation doesn't make us friends.":diplomacy>=26?(chosen.criminal()?" An alliance doesn't erase these things.":" We're glad to have you on our side."):chosen.criminal()?" People are wary of you.":" The travellers speak well of you.";
        return DeedTitles.comment(chosen,seed)+stance;
    }
    static List<ChronicleSnapshotPayload.Entry> entries(ServerPlayer player){
        Profile p=state(player.server).players.get(player.getUUID());if(p==null||p.progress.isEmpty())return List.of();
        String text="Deed records preserve what you have done. Local labels grow in severity but never spread. Current renown and notoriety determine wider recognition and public identities.\nEach meter credits only its strongest qualifying gain per Minecraft day. A +1 followed by +3 means +3 total, not +4. Lesser repeats do not stack. Local conduct penalties still apply to every offense.";
        return List.of(new ChronicleSnapshotPayload.Entry("Renown","Your deed identity",text,"Recorded title identity",day(player),""));
    }
    static List<DeedTitles.Title> titlesHere(ServerPlayer player,String realm,String village){return titles(player,realm,village);}
    static boolean hasLocalPardons(ServerPlayer player){Profile p=state(player.server).players.get(player.getUUID());return p!=null&&!p.local.pardons.isEmpty();}
    static boolean locallyPardoned(ServerPlayer player,String realm,String village){Profile p=state(player.server).players.get(player.getUUID());return p!=null&&p.local.pardoned(realm,village,notoriety(player,realm));}
    static int serviceRequired(ServerPlayer player,String realm,String village){return titles(player,realm,village).stream().filter(DeedTitles.Title::criminal).mapToInt(t->t.rank()*10).sum();}
    static int serviceDone(ServerPlayer player,String realm,String village){Profile p=state(player.server).players.get(player.getUUID());return p==null?0:p.local.service.getOrDefault(LocalTitleHistory.place(realm,village),0);}
    static boolean serviceAvailable(ServerPlayer player,String realm,String village){State s=state(player.server);Profile p=s.players.get(player.getUUID());if(p==null)return s.players.size()<256;String place=LocalTitleHistory.place(realm,village);if(!p.local.service.containsKey(place)&&p.local.service.size()>=512)return false;return p.local.serviceDay.getOrDefault(place,Long.MIN_VALUE)!=day(player)||p.local.serviceUsed.getOrDefault(place,0)<5;}
    static boolean villageService(ServerPlayer player,String realm,String village){
        State s=state(player.server);Profile p=s.players.get(player.getUUID());if(p==null){if(s.players.size()>=256)return false;p=new Profile();s.players.put(player.getUUID(),p);}int required=serviceRequired(player,realm,village);
        if(!p.local.serve(realm,village,day(player),required))return false;
        if(required>0&&serviceDone(player,realm,village)>=required){p.local.clear(realm,village,notoriety(player,realm));TerritoryConduct.clearPardonedDefenders(player);player.sendSystemMessage(Component.literal("Your village service has cleared your name here. Historical deeds and reputation elsewhere remain recorded."));}
        s.setDirty();return true;
    }
    static void clearLocalName(ServerPlayer player,String realm,String village){State s=state(player.server);Profile p=s.players.get(player.getUUID());if(p!=null){p.local.clear(realm,village,notoriety(player,realm));TerritoryConduct.clearPardonedDefenders(player);s.setDirty();}}
    static int awardDiplomaticGoodwill(ServerPlayer player,String realm,int base){
        return awardDiplomaticGoodwill(player,realm,base,100);
    }
    static int awardDiplomaticGoodwill(ServerPlayer player,String realm,int base,int ceiling){
        State s=state(player.server);Profile p=s.players.get(player.getUUID());if(p==null){if(s.players.size()>=256)return 0;p=new Profile();s.players.put(player.getUUID(),p);}
        var award=GoodwillRules.award(base,goodwillRate(player,realm,null),p.goodwillFractions.getOrDefault(realm,0));
        if(p.goodwillFractions.size()>=64&&!p.goodwillFractions.containsKey(realm))p.goodwillFractions.remove(p.goodwillFractions.keySet().iterator().next());
        p.goodwillFractions.put(realm,award.remainder());s.setDirty();String own=DiplomacyManager.socialIdentity(player.server,player.getUUID());int before=DiplomacyManager.score(player.server,own,realm);
        DiplomacyManager.setScore(player.server,own,realm,Math.max(before,Math.min(ceiling,before+award.whole())));if(DiplomacyManager.score(player.server,own,realm)>=ceiling)p.goodwillFractions.put(realm,0);return DiplomacyManager.score(player.server,own,realm)-before;
    }
    private DeedTitleManager() {}
}

