package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Regional, slowly fading renown from exceptional RECENT feats, not lifetime
 * kill totals. Only death and village conversation events update state.
 * No per-villager state, entity ticks, map scans or loaded-chunk searches.
 * Modded bosses work via their registered entity names and monster health;
 * modpacks may also tag bosses with #bannerclaim:renown_bosses.
 */
final class RenownManager {
    RenownManager() {}
    private static final String DATA_KEY="bannerclaim_regional_renown_v01";
    private static final int MAX_PLAYERS=256, MAX_DAY_TYPES=48, MAX_CELLS=160;
    private static final net.minecraft.tags.TagKey<EntityType<?>> BOSS_TAG =
        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("bannerclaim", "renown_bosses"));
    private static final SavedData.Factory<State> FACTORY =
        new SavedData.Factory<>(State::new,State::load,null);

    private static final class Feat {
        long id, day, publicDay=-1L;
        int grade, points, count;
        String kind="",mobId="",mobName="",title="",detail="",origin="",announced="";
        CompoundTag save() {
            CompoundTag n=new CompoundTag();
            n.putLong("id",id);n.putLong("day",day);n.putLong("publicDay",publicDay);
            n.putInt("grade",grade);n.putInt("points",points);n.putInt("count",count);
            n.putString("kind",kind);n.putString("mobId",mobId);n.putString("mobName",mobName);
            n.putString("title",title);n.putString("detail",detail);
            n.putString("origin",origin);n.putString("announced",announced);
            return n;
        }
        static Feat load(CompoundTag n) {
            Feat f=new Feat();f.id=n.getLong("id");f.day=n.getLong("day");
            f.publicDay=n.contains("publicDay")?n.getLong("publicDay"):-1L;
            f.grade=n.getInt("grade");f.points=Math.max(0,Math.min(Math.max(1,f.grade),n.getInt("points")));f.count=n.getInt("count");
            f.kind=n.getString("kind");f.mobId=n.getString("mobId");f.mobName=n.getString("mobName");
            f.title=n.getString("title");f.detail=n.getString("detail");
            f.origin=n.getString("origin");f.announced=n.getString("announced");return f;
        }
    }
    private static final class PlayerFame {
        long serial, day=Long.MIN_VALUE;
        long legendTick=Long.MIN_VALUE;int cachedLegend;
        final Map<String,Integer> dailyKills=new LinkedHashMap<>();
        final Map<String,Integer> dailyCells=new LinkedHashMap<>();
        final Map<String,Integer> defenseCredits=new HashMap<>();
        final List<Feat> feats=new ArrayList<>();
        // Compact best-of-type archive: old deeds stay in personal history
        // without every old kill remaining in active regional fame scoring.
        final LinkedHashMap<String,Feat> archive=new LinkedHashMap<>();
        CompoundTag save(UUID player) {
            CompoundTag n=new CompoundTag();n.putUUID("player",player);
            n.putLong("serial",serial);n.putLong("day",day);
            CompoundTag kills=new CompoundTag();dailyKills.forEach(kills::putInt);n.put("dailyKills",kills);
            CompoundTag cells=new CompoundTag();dailyCells.forEach(cells::putInt);n.put("dailyCells",cells);
            CompoundTag defense=new CompoundTag();defenseCredits.forEach(defense::putInt);n.put("defenseCredits",defense);
            ListTag fs=new ListTag();for(Feat f:feats)fs.add(f.save());n.put("feats",fs);
            ListTag old=new ListTag();for(Feat f:archive.values())old.add(f.save());n.put("archive",old);
            return n;
        }
        static PlayerFame load(CompoundTag n) {
            PlayerFame p=new PlayerFame();p.serial=n.getLong("serial");p.day=n.getLong("day");
            CompoundTag kills=n.getCompound("dailyKills");for(String k:kills.getAllKeys())
                if(p.dailyKills.size()<MAX_DAY_TYPES)p.dailyKills.put(k,kills.getInt(k));
            CompoundTag cells=n.getCompound("dailyCells");for(String k:cells.getAllKeys())
                if(p.dailyCells.size()<MAX_CELLS)p.dailyCells.put(k,cells.getInt(k));
            CompoundTag defense=n.getCompound("defenseCredits");for(String k:defense.getAllKeys())
                if(p.defenseCredits.size()<64)p.defenseCredits.put(k,defense.getInt(k));
            for(Tag tag:n.getList("feats",Tag.TAG_COMPOUND))
                if(p.feats.size()<RenownRules.MAX_ACTIVE_FEATS)p.feats.add(Feat.load((CompoundTag)tag));
            for(Tag tag:n.getList("archive",Tag.TAG_COMPOUND)){
                Feat f=Feat.load((CompoundTag)tag);
                if(p.archive.size()<256)p.archive.put(f.kind+":"+f.mobId,f);
            }
            return p;
        }
        void newDay(long today) {
            if(day==today)return;
            day=today;dailyKills.clear();dailyCells.clear();
        }
    }
    private static final class State extends SavedData {
        final LinkedHashMap<UUID,PlayerFame> players=new LinkedHashMap<>();
        static State load(CompoundTag n,net.minecraft.core.HolderLookup.Provider registries) {
            State s=new State();for(Tag item:n.getList("players",Tag.TAG_COMPOUND)){
                CompoundTag p=(CompoundTag)item;
                if(p.hasUUID("player")&&s.players.size()<MAX_PLAYERS)
                    s.players.put(p.getUUID("player"),PlayerFame.load(p));
            }return s;
        }
        @Override public CompoundTag save(CompoundTag n,net.minecraft.core.HolderLookup.Provider registries) {
            ListTag playersTag=new ListTag();for(var e:players.entrySet())playersTag.add(e.getValue().save(e.getKey()));
            n.put("players",playersTag);return n;
        }
    }
    private static State state(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,DATA_KEY);
    }
    private static long day(MinecraftServer server){return server.overworld().getGameTime()/24000L;}
    private static PlayerFame player(State s,UUID id) {
        PlayerFame p=s.players.get(id);if(p!=null)return p;
        if(s.players.size()>=MAX_PLAYERS)s.players.remove(s.players.keySet().iterator().next());
        p=new PlayerFame();s.players.put(id,p);s.setDirty();return p;
    }
    private static String id(LivingEntity mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
    }
    private static String name(LivingEntity mob) {
        String n=mob.getType().getDescription().getString().replace('\n',' ').trim();
        return n.isBlank()?"Unknown Creature":n.substring(0,Math.min(52,n.length()));
    }
    private static boolean boss(LivingEntity mob) {
        return mob instanceof EnderDragon || mob instanceof WitherBoss || mob.getType().is(BOSS_TAG)
            || (mob.getType().getCategory()==MobCategory.MONSTER && mob.getMaxHealth()>=180f);
    }
    private static void trim(PlayerFame p) {
        while(p.feats.size()>RenownRules.MAX_ACTIVE_FEATS){
            Feat old=p.feats.remove(0);
            String key=old.kind+":"+old.mobId;
            Feat existing=p.archive.get(key);
            if(existing==null||old.grade>existing.grade||
                    (old.grade==existing.grade&&old.count>existing.count)){
                p.archive.put(key,old);
                if(p.archive.size()>256)p.archive.remove(p.archive.keySet().iterator().next());
            }
        }
    }
    private static int recentSame(PlayerFame p,String kind,String mobId,long today,long exceptId) {
        int same=0;
        for(Feat f:p.feats)if(f.id!=exceptId&&f.kind.equals(kind)&&f.mobId.equals(mobId)
            &&today-f.day<(kind.equals("boss")?150:70))same++;
        return same;
    }
    private static String region(ServerLevel level,LivingEntity mob) {
        // One saved-holding lookup per qualifying FEAT, not per mob kill.
        return ClaimEvents.villageAllegianceNear(level,mob.blockPosition());
    }
    private static void addBoss(State s,PlayerFame p,ServerLevel level,LivingEntity mob,long today) {
        String type=id(mob),display=name(mob);
        int grade=(mob instanceof EnderDragon || mob instanceof WitherBoss || mob.getMaxHealth()>=200f)?3:2;
        int base=grade;
        int points=RenownRules.repeatedFeatPoints(base,recentSame(p,"boss",type,today,-1));
        Feat f=new Feat();f.id=++p.serial;f.day=today;f.grade=grade;f.points=points;
        f.count=1;f.kind="boss";f.mobId=type;f.mobName=display;
        f.origin=region(level,mob);f.title=RenownRules.title(display,grade,f.id^type.hashCode());
        f.detail="Defeated "+display+" ("+type+") on Day "+today+". " +
            "Its fame depends on when and where people hear the story.";
        p.feats.add(f);trim(p);s.setDirty();
        ServerPlayer actor=level.getServer().getPlayerList().getPlayer(pOwner(s,p));
        if(actor!=null){
            DeedTitleManager.record(actor,"boss:"+type,display,1,f.origin,false);
            ConductFeedback.show(actor,"Boss defeated",display+" — deed recorded; tell villagers to spread your renown",true);
        }
    }
    private static UUID pOwner(State s,PlayerFame p){return s.players.entrySet().stream().filter(e->e.getValue()==p).map(Map.Entry::getKey).findFirst().orElse(new UUID(0,0));}
    private static void addHorde(State s,PlayerFame p,ServerLevel level,LivingEntity mob,
                                 String type,int kills,long today) {
        int grade=kills>=200?3:kills>=100?2:1;
        int base=grade;
        Feat existing=null;
        for(int i=p.feats.size()-1;i>=0;i--){
            Feat f=p.feats.get(i);
            if(f.day==today&&f.kind.equals("horde")&&f.mobId.equals(type)){existing=f;break;}
        }
        int points=RenownRules.repeatedFeatPoints(base,recentSame(p,"horde",type,today,
            existing==null?-1:existing.id));
        if(existing==null){existing=new Feat();existing.id=++p.serial;existing.day=today;
            existing.kind="horde";existing.mobId=type;existing.mobName=name(mob);
            existing.origin=region(level,mob);p.feats.add(existing);trim(p);}
        existing.count=kills;existing.grade=grade;existing.points=points;
        existing.title=RenownRules.title(existing.mobName,grade,existing.id^type.hashCode());
        existing.detail="Defeated "+kills+" "+existing.mobName+" creatures within one Minecraft day (Day "
            +today+"). This is a time-limited feat, not a lifetime kill count.";
        s.setDirty();
    }
    @SubscribeEvent public void onMobDeath(LivingDeathEvent event) {
        LivingEntity mob=event.getEntity();
        if(!(mob.level() instanceof ServerLevel level))return;
        UUID actor=PersonalCombatDeeds.directKiller(event.getSource());
        // Personal monster/boss feats never inherit pet, soldier or regiment ownership.
        if(actor==null||level.getServer().getPlayerList().getPlayer(actor)==null)return;
        boolean isBoss=boss(mob);
        if(!isBoss&&mob.getType().getCategory()!=MobCategory.MONSTER)return;
        State s=state(level.getServer());PlayerFame p=player(s,actor);
        long today=day(level.getServer());p.newDay(today);
        if(isBoss){addBoss(s,p,level,mob,today);return;}
        String type=id(mob);
        if(!p.dailyKills.containsKey(type)&&p.dailyKills.size()>=MAX_DAY_TYPES)return;
        // At most 24 qualifying kills of one species per chunk per day. This
        // prevents standing at a single spawner from producing a legendary feat.
        String cell=type+"@"+level.dimension().location()+":"+
            (mob.blockPosition().getX()>>4)+":"+(mob.blockPosition().getZ()>>4);
        int inCell=p.dailyCells.getOrDefault(cell,0);
        if(inCell>=24)return;
        if(inCell==0&&p.dailyCells.size()>=MAX_CELLS)return;
        p.dailyCells.put(cell,inCell+1);
        int kills=p.dailyKills.merge(type,1,Integer::sum);
        s.setDirty();
        ServerPlayer credited=level.getServer().getPlayerList().getPlayer(actor);
        DeedTitleManager.record(credited,"hunt:"+type,name(mob),1,"",false);
        // Village defense is meaningful locally but intentionally almost
        // negligible diplomatically: 500 qualifying kills, spread over at
        // least twenty days, for one kingdom relation point.
        if(kills%5==0){
            ServerPlayer defender=level.getServer().getPlayerList().getPlayer(actor);
            String kingdom=WorldChronicle.rewardVillageDefense(defender,level,mob.blockPosition());
            if(!kingdom.isBlank() && !kingdom.equals(DiplomacyManager.socialIdentity(level.getServer(),actor))){
                DeedTitleManager.record(defender,"defense","Village defense",5,kingdom,true);
                int credit=p.defenseCredits.merge(kingdom,1,Integer::sum);
                if(credit>=100){
                    p.defenseCredits.put(kingdom,credit-100);
                    String mine=DiplomacyManager.socialIdentity(level.getServer(),actor);
                    if(!DiplomacyManager.isAtWar(level.getServer(),mine,kingdom))
                        DeedTitleManager.awardDiplomaticGoodwill(defender,kingdom,1);
                }
                s.setDirty();
            }
        }
        if(kills==25||kills==100||kills==200)addHorde(s,p,level,mob,type,kills,today);
    }
    /** Publicity happens when the player actually speaks to civilization, not
     * when a boss dies in an empty dimension or a noticeboard is opened. At
     * only the strongest story per Minecraft day contributes to the meters. */
    static void onVillageConversation(ServerPlayer player,String kingdom) {
        if(kingdom==null||kingdom.isBlank())return;
        State s=state(player.server);PlayerFame p=s.players.get(player.getUUID());
        if(p==null)return;
        long today=day(player.server);
        Feat best=null;
        for(Feat f:p.feats)if(f.publicDay<0 && (best==null||f.points>best.points))best=f;
        if(best==null)return;
        int dailyBest=0;for(Feat f:p.feats)if(f.publicDay==today)dailyBest=Math.max(dailyBest,f.points);
        for(Feat f:p.archive.values())if(f.publicDay==today)dailyBest=Math.max(dailyBest,f.points);
        if(best.points<=dailyBest)return;
        int beforeScore=assess(p,"*",today).score();
        best.publicDay=today;best.announced=kingdom;
        p.legendTick=Long.MIN_VALUE;
        if(best.origin.isBlank())best.origin=kingdom;
        s.setDirty();
        DeedTitleManager.announce(player,(best.kind.equals("boss")?"boss:":"hunt:")+best.mobId,kingdom);
        ConductFeedback.show(player,"Your deed is becoming known","Renown +"+(assess(p,"*",today).score()-beforeScore)+"; today's strongest story +"+best.points+" — "+best.title,false);
    }
    record Assessment(int score,String tier,String title,Feat leading,int majorKinds,int epicKinds) {}
    private record DayContribution(double local,double foreign,double echo){
        double total(){return local+foreign+echo;}
    }
    private static Assessment assess(PlayerFame p,String kingdom,long today) {
        if(p==null||kingdom==null||kingdom.isBlank())
            return new Assessment(0,"Unknown","",null,0,0);
        double local=0,foreign=0,echo=0,best=-1;
        Feat leading=null;
        Set<String> majors=new HashSet<>(),epics=new HashSet<>();Map<Long,DayContribution> days=new HashMap<>();
        for(Feat f:p.feats){
            if(f.publicDay<0)continue;
            boolean nativeStory=kingdom.equals("*")||kingdom.equals(f.origin)||kingdom.equals(f.announced);
            if(!nativeStory){
                if(f.grade<2||today<f.publicDay+RenownRules.delay(f.mobId+f.id,kingdom,f.grade))continue;
            }
            double factor=nativeStory?(kingdom.equals("*")||kingdom.equals(f.origin)?1.0:0.85):
                f.grade>=3?0.42:0.22;
            double live=RenownRules.liveContribution(f.points,today-f.publicDay,f.grade)*factor;
            DayContribution contribution=new DayContribution(nativeStory?live:0,nativeStory?0:live,RenownRules.legacyContribution(f.points)*factor);
            days.merge(f.publicDay,contribution,(a,b)->a.total()>=b.total()?a:b);
            String unique=f.kind+":"+f.mobId;
            if(f.grade>=2)majors.add(unique);
            if(f.grade>=3)epics.add(unique);
            if(live>best){best=live;leading=f;}
        }
        // Archived deeds retain only a small historical echo. They cannot
        // sustain legendary fear or admiration once active stories fade.
        for(Feat f:p.archive.values()){
            if(f.publicDay<0)continue;
            boolean nativeStory=kingdom.equals("*")||kingdom.equals(f.origin)||kingdom.equals(f.announced);
            if(!nativeStory&&f.grade<2)continue;
            double factor=nativeStory?1.0:f.grade>=3?0.42:0.22;
            DayContribution contribution=new DayContribution(0,0,RenownRules.legacyContribution(f.points)*factor);
            days.merge(f.publicDay,contribution,(a,b)->a.total()>=b.total()?a:b);
            String unique=f.kind+":"+f.mobId;
            if(f.grade>=2)majors.add(unique);
            if(f.grade>=3)epics.add(unique);
        }
        for(DayContribution contribution:days.values()){local+=contribution.local;foreign+=contribution.foreign;echo+=contribution.echo;}
        int score=kingdom.equals("*")?RenownRules.clamp((int)Math.round(local+foreign+Math.min(RenownRules.MAX_LEGACY_ECHO,echo))):RenownRules.constrainedScore(local,foreign,echo,majors.size(),epics.size());
        return new Assessment(score,RenownRules.tier(score),leading==null?"":leading.title,
            leading,majors.size(),epics.size());
    }
    static Assessment regional(ServerPlayer player,String kingdom) {
        PlayerFame p=state(player.server).players.get(player.getUUID());
        return assess(p,kingdom,day(player.server));
    }
    static int totalRenown(ServerPlayer player){return assess(state(player.server).players.get(player.getUUID()),"*",day(player.server)).score();}
    /** Foreign listeners recognize a world legend only after actual heroic stories arrive. */
    static int recognizedRenown(ServerPlayer player,String realm){
        PlayerFame p=state(player.server).players.get(player.getUUID());long today=day(player.server);
        int local=assess(p,realm,today).score();if(local<15)return local;
        if(p==null)return local;
        long tick=player.server.overworld().getGameTime();if(p.legendTick==tick)return Math.max(local,p.cachedLegend);
        int legend=local;
        Assessment overall=assess(p,"*",today);legend=Math.max(legend,RenownRules.constrainedScore(overall.score(),0,0,overall.majorKinds(),overall.epicKinds()));
        p.legendTick=tick;p.cachedLegend=legend>=70?legend:0;return Math.max(local,p.cachedLegend);
    }
    static Set<String> publicDeedTypes(ServerPlayer player,String realm){
        PlayerFame p=state(player.server).players.get(player.getUUID());if(p==null)return Set.of();long today=day(player.server);
        Set<String> result=new HashSet<>();List<Feat> all=new ArrayList<>(p.feats);all.addAll(p.archive.values());
        for(Feat f:all){if(f.publicDay<0)continue;
            boolean nativeStory=realm.equals(f.origin)||realm.equals(f.announced);
            if(!nativeStory&&(f.grade<2||today<f.publicDay+RenownRules.delay(f.mobId+f.id,realm,f.grade)))continue;
            result.add((f.kind.equals("boss")?"boss:":"hunt:")+f.mobId);
        }return result;
    }
    record Speech(long id,long featDay,String title,String line) {}
    /** Deterministic village-wide sentiment, rendered with per-villager/day voice
     * variation. Moderate renown never produces worship or trembling. */
    static Speech villagerSpeech(ServerPlayer player,String kingdom,int diplomacy,boolean war,long seed) {
        Assessment a=regional(player,kingdom);
        if(a.score()<15||a.leading()==null)return null;
        boolean enemy=war||diplomacy<=-26,ally=!enemy&&diplomacy>=26;
        int level=a.score()>=90?6:a.score()>=70?5:a.score()>=50?4:a.score()>=30?3:2;
        String title=a.title();
        String[] lines;
        if(enemy){
            lines=switch(level){
                case 2 -> new String[]{"I've heard your name before. You're still not welcome here.",
                    "You're the traveler people mention? Our guards have heard of you."};
                case 3 -> new String[]{"So you're "+title+". Fighting monsters is one thing; fighting us is another.",
                    "I recognize you. Our soldiers know you've won battles before."};
                case 4 -> new String[]{"The guards have been warned about "+title+". Don't mistake that for fear.",
                    "Your victories are well known. We'll be watching you carefully."};
                case 5 -> new String[]{"I know what they say of "+title+". I hope you haven't come looking for a fight.",
                    "Our people are uneasy with you here. They've heard what you can do."};
                default -> new String[]{"Please, "+title+", leave our families in peace.",
                    "We've heard of your terrible victories. I beg you, do not turn on this village."};
            };
        }else if(ally){
            lines=switch(level){
                case 2 -> new String[]{"I think I've heard of your adventures. Good to have you among friends.",
                    "A few travelers mentioned your name. Welcome!"};
                case 3 -> new String[]{"You're "+title+"? We've heard good things of your courage.",
                    "People here admire the way you handle yourself in a fight."};
                case 4 -> new String[]{"The village is proud to count "+title+" among our friends.",
                    "They've been telling stories of your exploits by the fire."};
                case 5 -> new String[]{"You should hear the songs they sing of "+title+" around here.",
                    "Your great deeds give our people hope."};
                default -> new String[]{"Some parents here say they would name a child for you, "+title+". That is how much your deeds mean to them.",
                    "Our children ask for stories of your deeds every night. You're a legend to them.",
                    "They speak of "+title+" with such wonder that the old tales seem small."};
            };
        }else{
            lines=switch(level){
                case 2 -> new String[]{"I've heard your name from a traveler, I think.",
                    "Somebody mentioned your adventures. Were those stories true?"};
                case 3 -> new String[]{"You're "+title+"? That's a name I recognize.",
                    "I hear you've seen more battles than most travelers."};
                case 4 -> new String[]{"They tell impressive stories of "+title+" on the roads.",
                    "Your reputation precedes you. I hope the stories are true."};
                case 5 -> new String[]{"I've heard tales of your extraordinary deeds, "+title+".",
                    "There are people who speak of your exploits in awe."};
                default -> new String[]{"They say "+title+" has done things the bards scarcely believe.",
                    "Your name is spoken in distant lands now. What will you do next?"};
            };
        }
        int index=(int)Math.floorMod(seed^(seed>>>31),lines.length);
        Feat f=a.leading();
        return new Speech(f.id,f.day,"Stories of "+f.title,lines[index]);
    }
    /** Compact, current per-kingdom scores for the Chronicle's graphical renown dashboard. */
    static List<ChronicleSnapshotPayload.RenownRegion> regionalSnapshots(ServerPlayer player) {
        PlayerFame p=state(player.server).players.get(player.getUUID());
        long today=day(player.server);
        String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        List<ChronicleSnapshotPayload.RenownRegion> result=new ArrayList<>();
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(player.server).kingdoms.values()) {
            if(result.size()>=64)break;
            String region="npc:"+k.name.toLowerCase(Locale.ROOT);
            Assessment a=assess(p,region,today);
            int relation=DiplomacyManager.score(player.server,mine,region);
            var titles=DeedTitleManager.known(player,region);
            result.add(new ChronicleSnapshotPayload.RenownRegion(k.name,a.score(),a.tier(),
                String.join(" • ",titles.stream().map(DeedTitles.Title::name).toList()),relation,a.majorKinds(),a.epicKinds(),DeedTitleManager.notoriety(player,region),DeedTitleManager.titleDetails(player,region)));
        }
        result.sort(Comparator.comparing(ChronicleSnapshotPayload.RenownRegion::kingdom,
            String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    static List<ChronicleSnapshotPayload.Entry> journalEntries(ServerPlayer player) {
        State s=state(player.server);PlayerFame p=s.players.get(player.getUUID());
        long today=day(player.server);
        List<ChronicleSnapshotPayload.Entry> result=new ArrayList<>();
        result.addAll(DeedTitleManager.entries(player));
        int known=0;for(Feat f:p==null?List.<Feat>of():p.feats)if(f.publicDay>=0)known++;
        result.add(new ChronicleSnapshotPayload.Entry("Renown","Your living legend",
            "Renown is regional, based on exceptional feats and stories people have actually heard. " +
            "It slowly loses its edge, but a small historical echo remains. " +
            "Lifetime kill totals do not grant fame. Repeating the same feat gives diminishing returns.\n"+
            "Recent recorded feats: "+(p==null?0:p.feats.size())+"; archived deed types: "+
            (p==null?0:p.archive.size())+". Recent stories told to civilization: "+known+".\n"+
            "Major deeds and varied extraordinary feats are required for the highest levels. " +
            "Your Chronicle preserves deeds even after current fame fades.",
            "Renown overview",today,""));
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(player.server).kingdoms.values()){
            String region="npc:"+k.name.toLowerCase(Locale.ROOT);
            Assessment a=assess(p,region,today);
            String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
            int relation=DiplomacyManager.score(player.server,mine,region);
            String attitude=relation>=26?"Admiration":relation<=-26?"Recognition or fear":"Recognition or respect";
            String detail="Regional renown: "+a.score()+"/100 — "+a.tier()+".\n"+
                "Diplomacy: "+relation+". Villager response: "+attitude+" (scaled by renown).\n"+
                "Best-known title: "+(a.title().isBlank()?"None yet":a.title())+".\n"+
                "Distinct significant deed types: "+a.majorKinds()+"; exceptional types: "+a.epicKinds()+".\n"+
                "Local feats spread strongly; distant rumors arrive later and with less influence. " +
                "Old deeds remain in history but do not sustain permanent reverence or terror.";
            result.add(new ChronicleSnapshotPayload.Entry("Renown",k.name+" — "+a.tier(),
                detail,"Regional renown",today,k.name));
            if(result.size()>=24)break;
        }
        if(p!=null){
            List<Feat> recent=new ArrayList<>(p.feats);
            recent.sort(Comparator.comparingLong((Feat f)->f.day).reversed());
            for(Feat f:recent){
                if(result.size()>=34)break;
                String publicity=f.publicDay<0?"Not yet known to civilization. Speak with villagers to spread this story."
                    :"First told on Day "+f.publicDay+" in "+f.announced+". Other kingdoms may learn it gradually.";
                result.add(new ChronicleSnapshotPayload.Entry("Renown",f.title,
                    f.detail+"\n"+publicity+"\nThis accomplishment remains in your Chronicle even after its fame fades.",
                    "Recorded "+f.kind+" feat",f.day,f.announced));
            }
            if(result.size()<42){
                List<Feat> archived=new ArrayList<>(p.archive.values());
                archived.sort(Comparator.comparingLong((Feat f)->f.day).reversed());
                for(Feat f:archived){
                    if(result.size()>=42)break;
                    result.add(new ChronicleSnapshotPayload.Entry("Renown",f.title+" (legacy)",
                        f.detail+"\nAn old accomplishment, retained in your Chronicle. " +
                        "Its active fame has faded to a small historical echo.",
                        "Archived deed",f.day,f.announced));
                }
            }
        }
        return result;
    }
}
