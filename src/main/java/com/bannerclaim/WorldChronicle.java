package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-only history and information network. Villagers have no per-entity conversation history, pathfinding, messenger entities,
 * or periodic knowledge simulation. Only generated personal names are persisted per entity.
 * Facts are published by actual game actions and cached by village region.
 * Public descriptions are truthful but less specific than trusted reports.
 */
public final class WorldChronicle {
    static void clearSession() { AMBIENT_COOLDOWN.clear(); }
    private static void say(ServerPlayer player,String text){
        player.sendSystemMessage(Component.literal(DiplomacyManager.presentText(player.server,text)));
    }
    private static void sayVillager(ServerPlayer player,Villager villager,String text){
        boolean ambient=text.startsWith("You overhear a villager: ");
        String cleaned=text.replaceFirst("^(?:You overhear a villager: |Villager: )","");
        String speaker=VillagerIdentity.displayName(villager);
        String profession=VillagerIdentity.profession(villager);
        PacketDistributor.sendToPlayer(player,new VillagerDialoguePayload(
            speaker.length()>100?speaker.substring(0,100):speaker,
            profession.length()>80?profession.substring(0,80):profession,
            cleaned.length()>900?cleaned.substring(0,900):cleaned,ambient));
    }
    private static void sendChronicle(ServerPlayer player,ChronicleSnapshotPayload packet){
        PacketDistributor.sendToPlayer(player, filteredSnapshot(player, packet));
    }
    /** Preserve the same player-specific information filter for the web Ledger. */
    private static ChronicleSnapshotPayload filteredSnapshot(ServerPlayer player,ChronicleSnapshotPayload packet){
        List<ChronicleSnapshotPayload.Entry> entries=packet.entries().stream().map(e->new ChronicleSnapshotPayload.Entry(
            e.category(),limited(DiplomacyManager.presentText(player.server,e.title()),180),
            limited(DiplomacyManager.presentText(player.server,e.detail()),900),
            limited(DiplomacyManager.presentText(player.server,e.source()),120),e.day(),
            limited(DiplomacyManager.presentText(player.server,e.heardIn()),140),
            limited(DiplomacyManager.presentText(player.server,e.region()),120))).toList();
        return new ChronicleSnapshotPayload(packet.mode(),
            limited(DiplomacyManager.presentText(player.server,packet.heading()),120),
            limited(DiplomacyManager.presentText(player.server,packet.footer()),240),entries,packet.renownRegions(),packet.totalRenown(),packet.totalNotoriety());
    }
    private static final String DATA_KEY = "bannerclaim_world_chronicle_v01";
    private static final int MAX_EVENTS = 640, MAX_VILLAGES = 512, MAX_KNOWN = 160, MAX_STANDINGS = 2048;
    private static final int VILLAGE_GRID = 7; // 128-block village knowledge regions
    private static final int DAILY_RUMORS = 10, LOCAL_DAILY_RUMORS = 7, MAX_POSTED_NOTICES = 96;
    private static final Map<UUID, Long> AMBIENT_COOLDOWN = new HashMap<>();
    private static final SavedData.Factory<State> FACTORY =
        new SavedData.Factory<>(State::new, State::load, null);

    private record News(long id, long day, String category, String actor, String other,
                        String dimension, int x, int z, String title,
                        String publicText, String trustedText, int priority,
                        String theme, String subject, String culture,
                        String primary, String secondary, String personality) {
        CompoundTag save() {
            CompoundTag n = new CompoundTag();
            n.putLong("id", id); n.putLong("day", day);
            n.putString("category", category); n.putString("actor", actor);
            n.putString("other", other); n.putString("dimension", dimension);
            n.putInt("x", x); n.putInt("z", z);
            n.putString("title", title); n.putString("public", publicText);
            n.putString("trusted", trustedText); n.putInt("priority", priority);
            n.putString("theme", theme); n.putString("subject", subject);
            n.putString("culture", culture); n.putString("primary", primary);
            n.putString("secondary", secondary); n.putString("personality", personality);
            return n;
        }
        static News load(CompoundTag n) {
            String category=n.getString("category"), title=n.getString("title");
            String actor=n.getString("actor"), other=n.getString("other");
            // Older war reports could contain internal npc: identifiers.
            if (actor.startsWith("npc:")) actor=actor.substring(4);
            if (other.startsWith("npc:")) other=other.substring(4);
            if (title.contains("npc:")) title=title.replace("npc:", "");
            return new News(n.getLong("id"), n.getLong("day"), category,
                actor, other, n.getString("dimension"),
                n.getInt("x"), n.getInt("z"), title, n.getString("public"),
                n.getString("trusted"), n.getInt("priority"),
                n.contains("theme") ? n.getString("theme") : eventTheme(category,title),
                n.contains("subject") ? n.getString("subject") : eventSubject(category,actor,title),
                n.getString("culture"), n.getString("primary"),
                n.getString("secondary"), n.getString("personality"));
        }
    }
    /** One bounded village-wide notice for a fact actually spoken or overheard.
     *  The timestamp is when the notice was first posted, not an invented event time. */
    private record BoardNotice(long id, long postedTick, long eventDay, String category,
                               String title, String text, boolean official) {
        CompoundTag save() {
            CompoundTag n=new CompoundTag();
            n.putLong("id",id);n.putLong("posted",postedTick);n.putLong("eventDay",eventDay);
            n.putString("category",category);n.putString("title",title);n.putString("text",text);
            n.putBoolean("official",official);
            return n;
        }
        static BoardNotice load(CompoundTag n) {
            return new BoardNotice(n.getLong("id"),n.getLong("posted"),n.getLong("eventDay"),
                n.getString("category"),n.getString("title"),n.getString("text"),n.getBoolean("official"));
        }
    }
    private static final String[] VILLAGE_PREFIX = {
        "Ashen","Oak","Willow","Stone","River","High","Green","Briar","Silver","Red",
        "Black","White","Frost","Amber","Elm","Pine","Thorn","Moss","Hollow","Bright",
        "Dun","West","East","North","South","Iron","Gold","Raven","Fox","Hart",
        "Alder","Birch","Cedar","Mist","Rose","Brook","Wind","Long","Fair","Fern",
        "Heather","Wolf","Hawthorn","Maple","Sable","Wheat","Old","New"
    };
    private static final String[] VILLAGE_SUFFIX = {
        "ford","mere","wick","stead","bridge","brook","field","haven","cross","well",
        "dale","hollow","gate","wood","hill","bury","croft","ham","watch","ton",
        "water","meadow","crest","fall","ridge","vale","marsh","glen","grove","port",
        "heath","rest","mill","den","moor","cliff","stone","hold","fen","march"
    };
    private static String generatedVillageName(String key) {
        long hash=0x9E3779B97F4A7C15L;
        for(int i=0;i<key.length();i++)hash=(hash^key.charAt(i))*0x100000001B3L;
        int first=(int)Math.floorMod(hash,VILLAGE_PREFIX.length);
        int second=(int)Math.floorMod(hash>>>24,VILLAGE_SUFFIX.length);
        return VILLAGE_PREFIX[first]+VILLAGE_SUFFIX[second];
    }
    private static int[] villageCenter(String key) {
        try {
            int last=key.lastIndexOf(':'),before=key.lastIndexOf(':',last-1);
            if(before<0||last<0)return new int[]{0,0};
            return new int[]{(Integer.parseInt(key.substring(before+1,last))<<VILLAGE_GRID)+64,
                (Integer.parseInt(key.substring(last+1))<<VILLAGE_GRID)+64};
        } catch(NumberFormatException ex) { return new int[]{0,0}; }
    }
    private static final class VillagePool {
        long day = Long.MIN_VALUE, breakingId;
        long noticeDay=Long.MIN_VALUE,noticeSerial=Long.MIN_VALUE;
        final List<Long> publicIds=new ArrayList<>();
        String name="";
        int anchorX, anchorZ;
        final List<BoardNotice> posted=new ArrayList<>();
        final List<Long> eventIds = new ArrayList<>();
        // Snapshot gossip is cached once per village/day, never attached to villagers.
        final List<News> localNews = new ArrayList<>();
        // Four lightweight, day-cached observations of local geography and life.
        // No gossip state is attached to individual villagers (only personal names).
        final List<News> lifeNews = new ArrayList<>();
        CompoundTag save(String key) {
            CompoundTag n = new CompoundTag(); n.putString("key", key);
            n.putLong("day", day); n.putLong("breakingId", breakingId);
            n.putLong("noticeDay",noticeDay);n.putLong("noticeSerial",noticeSerial);
            n.putLongArray("publicIds",publicIds.stream().mapToLong(Long::longValue).toArray());
            n.putString("name",name);n.putInt("anchorX",anchorX);n.putInt("anchorZ",anchorZ);
            ListTag notices=new ListTag();for(BoardNotice notice:posted)notices.add(notice.save());
            n.put("posted",notices);
            long[] ids = new long[eventIds.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = eventIds.get(i);
            n.putLongArray("events", ids);
            ListTag local = new ListTag(); for (News news : localNews) local.add(news.save());
            n.put("local", local);
            ListTag life = new ListTag(); for (News news : lifeNews) life.add(news.save());
            n.put("life", life);
            return n;
        }
        static VillagePool load(CompoundTag n) {
            VillagePool p = new VillagePool(); p.day = n.getLong("day");
            p.breakingId = n.getLong("breakingId");
            p.noticeDay=n.contains("noticeDay")?n.getLong("noticeDay"):Long.MIN_VALUE;
            p.noticeSerial=n.contains("noticeSerial")?n.getLong("noticeSerial"):Long.MIN_VALUE;
            for(long id:n.getLongArray("publicIds"))if(p.publicIds.size()<PublicNoticeRules.DAILY_LIMIT)p.publicIds.add(id);
            p.name=n.getString("name");p.anchorX=n.getInt("anchorX");p.anchorZ=n.getInt("anchorZ");
            for(Tag item:n.getList("posted",Tag.TAG_COMPOUND))
                if(p.posted.size()<MAX_POSTED_NOTICES)p.posted.add(BoardNotice.load((CompoundTag)item));
            for (long id : n.getLongArray("events")) p.eventIds.add(id);
            for (Tag item : n.getList("local", Tag.TAG_COMPOUND)) p.localNews.add(News.load((CompoundTag)item));
            for (Tag item : n.getList("life", Tag.TAG_COMPOUND)) p.lifeNews.add(News.load((CompoundTag)item));
            return p;
        }
    }
    private static final class Learned {
        int detail; String source, category, title, text, heardIn; long day, discoveredDay;
        Learned(int detail, String source, News news, String rendered, long discoveredDay, String heardIn) {
            this.detail = detail; this.source = source;
            category = news.category(); title = news.title();
            text = rendered; this.heardIn=heardIn;
            day = news.day(); this.discoveredDay = discoveredDay;
        }
        Learned(int detail, String source, String category, String title, String text,
                long day, long discoveredDay, String heardIn) {
            this.detail = detail; this.source = source; this.category = category;
            this.title = title; this.text = text; this.day = day;
            this.discoveredDay = discoveredDay; this.heardIn=heardIn;
        }
    }
    /** Exactly one persistent record per player AND village region, never per villager. */
    private static final class VillageStanding {
        int reputation, lastDelta;
        int localStanding;
        int goodwillFraction;
        long lastConversationDay=Long.MIN_VALUE, lastVisitDay;
        long lastVisitTick=-1L, dailyChanceDay=Long.MIN_VALUE;
        int dailyChanceAllowance, dailyDetail;
        long defenseDay=Long.MIN_VALUE;
        int defenseAwards;
        String allegiance="", lastReason="First visit";
        CompoundTag save(String key) {
            CompoundTag n=new CompoundTag();n.putString("key",key);
            n.putInt("reputation",reputation);n.putInt("lastDelta",lastDelta);
            n.putInt("localStanding",localStanding);
            n.putInt("goodwillFraction",goodwillFraction);
            n.putLong("lastConversationDay",lastConversationDay);
            n.putLong("lastVisitDay",lastVisitDay);
            n.putLong("lastVisitTick",lastVisitTick);
            n.putLong("dailyChanceDay",dailyChanceDay);
            n.putInt("dailyChanceAllowance",dailyChanceAllowance);
            n.putInt("dailyDetail",dailyDetail);
            n.putLong("defenseDay",defenseDay);n.putInt("defenseAwards",defenseAwards);
            n.putString("allegiance",allegiance);n.putString("lastReason",lastReason);
            // Old saves may contain heardToday/lastNewsDay. They are no longer
            // needed: learning a fact never exhausts the chance to hear it again.
            return n;
        }
        static VillageStanding load(CompoundTag n) {
            VillageStanding v=new VillageStanding();
            v.reputation=VillageSocialRules.clamp(n.getInt("reputation"));
            v.localStanding=ConductRules.standing(n.getInt("localStanding"));
            v.goodwillFraction=Math.floorMod(n.getInt("goodwillFraction"),GoodwillRules.SCALE);
            v.lastDelta=n.getInt("lastDelta");
            v.lastConversationDay=n.contains("lastConversationDay")?n.getLong("lastConversationDay"):Long.MIN_VALUE;
            v.lastVisitDay=n.getLong("lastVisitDay");
            v.lastVisitTick=n.contains("lastVisitTick")?n.getLong("lastVisitTick"):-1L;
            v.dailyChanceDay=n.contains("dailyChanceDay")?n.getLong("dailyChanceDay"):Long.MIN_VALUE;
            v.dailyChanceAllowance=n.getInt("dailyChanceAllowance");
            v.dailyDetail=n.getInt("dailyDetail");
            v.defenseDay=n.contains("defenseDay")?n.getLong("defenseDay"):Long.MIN_VALUE;
            v.defenseAwards=n.getInt("defenseAwards");
            v.allegiance=n.getString("allegiance");v.lastReason=n.getString("lastReason");
            // Legacy heardToday is intentionally ignored. Existing reputation
            // and village allegiances migrate unchanged.
            return v;
        }
    }
    private record VillageContext(String key, String allegiance, int standing,
                                  boolean own, boolean unclaimed, boolean atWar) {
        int allowance(ServerPlayer player,VillageStanding v) {
            // War is a hard access denial, even for a respected village hero.
            if(atWar)return 0;
            return VillageSocialRules.newsAllowance(v.reputation,
                player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE),standing,own,unclaimed);
        }
        int detail(ServerPlayer player,VillageStanding v) {
            int effective=VillageSocialRules.clamp(v.reputation+
                (player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE)?20:0));
            return own?2:Math.min(unclaimed||standing>=26?2:1,effective>=80?2:effective>=40?1:0);
        }
    }
    private static final class State extends SavedData {
        long serial, breakingId;
        boolean seeded;
        final LinkedHashMap<Long, News> events = new LinkedHashMap<>();
        final LinkedHashMap<String, VillagePool> villages = new LinkedHashMap<>();
        final Map<UUID, LinkedHashMap<Long, Learned>> learned = new HashMap<>();
        final LinkedHashMap<String, VillageStanding> standings = new LinkedHashMap<>();
        static State load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            State s = new State(); s.serial = tag.getLong("serial");
            s.breakingId = tag.getLong("breakingId");
            s.seeded = tag.getBoolean("seeded");
            for (Tag item : tag.getList("events", Tag.TAG_COMPOUND)) {
                News e = News.load((CompoundTag)item); s.events.put(e.id(), e);
            }
            for (Tag item : tag.getList("villages", Tag.TAG_COMPOUND)) {
                CompoundTag n = (CompoundTag)item;
                s.villages.put(n.getString("key"), VillagePool.load(n));
            }
            for (Tag item : tag.getList("learned", Tag.TAG_COMPOUND)) {
                CompoundTag p = (CompoundTag)item;
                if (!p.hasUUID("player")) continue;
                LinkedHashMap<Long, Learned> known = new LinkedHashMap<>();
                for (Tag entry : p.getList("facts", Tag.TAG_COMPOUND)) {
                    CompoundTag n = (CompoundTag)entry;
                    known.put(n.getLong("id"), new Learned(n.getInt("detail"), n.getString("source"),
                        n.getString("category"), n.getString("title"), n.getString("text"), n.getLong("day"),
                        n.contains("discoveredDay") ? n.getLong("discoveredDay") : n.getLong("day"),
                        n.getString("heardIn")));
                }
                s.learned.put(p.getUUID("player"), known);
            }
            // Migrate the original 0-12 days-of-conversation rapport into 0-100.
            CompoundTag old=tag.getCompound("rapport"), oldDays=tag.getCompound("rapportDay");
            for(String key:old.getAllKeys()){
                VillageStanding v=new VillageStanding();
                v.reputation=VillageSocialRules.clamp((old.getInt(key)*100+6)/12);
                v.lastConversationDay=oldDays.contains(key)?oldDays.getLong(key):Long.MIN_VALUE;
                s.standings.put(key,v);
            }
            for(Tag item:tag.getList("standings",Tag.TAG_COMPOUND)){
                CompoundTag n=(CompoundTag)item;
                s.standings.put(n.getString("key"),VillageStanding.load(n));
            }
            return s;
        }
        @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            tag.putLong("serial", serial); tag.putLong("breakingId", breakingId);
            tag.putBoolean("seeded", seeded);
            ListTag ev = new ListTag(); for (News e : events.values()) ev.add(e.save());
            tag.put("events", ev);
            ListTag vs = new ListTag();
            for (var entry : villages.entrySet()) vs.add(entry.getValue().save(entry.getKey()));
            tag.put("villages", vs);
            ListTag ps = new ListTag();
            for (var entry : learned.entrySet()) {
                CompoundTag p = new CompoundTag(); p.putUUID("player", entry.getKey());
                ListTag facts = new ListTag();
                for (var fact : entry.getValue().entrySet()) {
                    CompoundTag n = new CompoundTag(); n.putLong("id", fact.getKey());
                    n.putInt("detail", fact.getValue().detail);
                    n.putString("source", fact.getValue().source);
                    n.putString("category", fact.getValue().category);
                    n.putString("title", fact.getValue().title);
                    n.putString("text", fact.getValue().text);
                    n.putString("heardIn", fact.getValue().heardIn);
                    n.putLong("day", fact.getValue().day);
                    n.putLong("discoveredDay", fact.getValue().discoveredDay);
                    facts.add(n);
                }
                p.put("facts", facts); ps.add(p);
            }
            tag.put("learned", ps);
            ListTag social=new ListTag();
            for(var entry:standings.entrySet())social.add(entry.getValue().save(entry.getKey()));
            tag.put("standings",social);
            return tag;
        }
    }
    private static State state(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_KEY);
    }
    private static long day(MinecraftServer server) {
        // Monotonic server day: /time set cannot invalidate existing reports or rapport.
        return server.overworld().getGameTime() / 24000L;
    }
    private static String limited(String text, int max) {
        return text == null ? "" : text.substring(0, Math.min(max, text.length()));
    }

    private static String eventTheme(String category, String title) {
        String t=title.toLowerCase(Locale.ROOT);
        return switch (category) {
            case "Conquest" -> "conquest";
            case "Expansion" -> t.contains("distant refuge") ? "migration_refuge" : "holding_founded";
            case "Founding" -> "kingdom_founded";
            case "Military" -> t.contains("intervenes to defend") ? "foreign_intervention"
                : t.startsWith("a hero emerges")?"hero_emerged":t.endsWith("wins a battle")?"hero_victory":t.contains("loses a regiment") ? "company_lost" : "mobilization";
            case "Trade" -> t.startsWith("trade ends") ? "trade_ended" : "trade_opened";
            case "Economy" -> "economic_distress";
            case "Aid" -> t.contains("company") ? "allied_company_aid" : "allied_treasury_aid";
            case "Kingdom" -> "realm_profile";
            case "Diplomacy" -> t.contains("at war") ? "war_declared"
                : t.contains("made peace") ? "peace_made"
                : t.contains("tribute") ? "tribute"
                : t.contains("appeal") ? "political_appeal"
                : t.contains("defensive alliance") ? "defensive_alliance"
                : t.contains("non-aggression pact") ? "non_aggression_pact"
                : t.contains(" sells ") ? "holding_sale"
                : t.contains(" cedes ") ? "holding_cession" : "";
            default -> "";
        };
    }
    private static String eventSubject(String category, String actor, String title) {
        String prefix = category.equals("Conquest") ? actor + " captures "
            : category.equals("Expansion") ? actor + " founds " : "";
        return !prefix.isEmpty() && title.startsWith(prefix)
            ? title.substring(prefix.length()) : "";
    }
    private static NpcKingdomManager.Kingdom actorKingdom(MinecraftServer server, String actor) {
        return NpcKingdomManager.state(server).kingdoms.get(actor.toLowerCase(Locale.ROOT));
    }
    private static String identity(NpcKingdomManager.Kingdom k, String part) {
        if (k == null) return "";
        return switch (part) {
            case "culture" -> k.culture;
            case "primary" -> k.primaryType;
            case "secondary" -> k.secondaryType;
            case "personality" -> k.personality;
            default -> "";
        };
    }

    /** Call ONLY from verified state changes, never from a speculative AI plan. */
    static void publish(MinecraftServer server, String category, String actor, String other,
                        String dimension, int x, int z, String title,
                        String publicText, String trustedText, int priority) {
        if (server == null) return;
        State s = state(server);
        NpcKingdomManager.Kingdom kingdom = actorKingdom(server, actor);
        News news = new News(++s.serial, day(server), limited(category, 32),
            limited(actor, 64), limited(other, 64), limited(dimension, 128), x, z,
            limited(title, 180), limited(publicText, 360), limited(trustedText, 360),
            Math.max(1, Math.min(3, priority)), eventTheme(category,title),
            eventSubject(category,actor,title), identity(kingdom,"culture"),
            identity(kingdom,"primary"), identity(kingdom,"secondary"),
            identity(kingdom,"personality"));
        s.events.put(news.id(), news);
        while (s.events.size() > MAX_EVENTS) {
            Long oldestRoutine = null;
            for (var entry : s.events.entrySet()) if (entry.getValue().priority() < 3) {
                oldestRoutine = entry.getKey(); break;
            }
            s.events.remove(oldestRoutine == null ? s.events.keySet().iterator().next() : oldestRoutine);
        }
        if (priority >= 3) s.breakingId = news.id();
        s.setDirty();
    }

    /** Real kingdom names in stories, never internal npc: identifiers. */
    private static String displayKingdom(MinecraftServer server, String key) {
        return DiplomacyManager.displayName(server,key);
    }
    /** Record diplomacy at an actual NPC holding when possible; player wars use global news. */
    static void diplomacy(MinecraftServer server, String first, String second, boolean war) {
        String firstName=displayKingdom(server,first), secondName=displayKingdom(server,second);
        NpcKingdomManager.State kingdoms = NpcKingdomManager.state(server);
        NpcKingdomManager.Kingdom owner = kingdoms.kingdoms.get(firstName.toLowerCase(Locale.ROOT));
        if (owner == null) owner = kingdoms.kingdoms.get(secondName.toLowerCase(Locale.ROOT));
        String dimension = "*"; int x = 0, z = 0;
        if (owner != null && !owner.territories.isEmpty()) {
            NpcKingdomManager.Territory h = owner.territories.get(0);
            dimension = h.dimension; x = h.x; z = h.z;
        }
        String headline = war ? firstName + " and " + secondName + " are at war"
            : firstName + " and " + secondName + " have made peace";
        publish(server, "Diplomacy", firstName, secondName, dimension, x, z,
            headline, headline + ".", war
                ? "Hostilities have formally begun between " + firstName + " and " + secondName + "."
                : "A peace agreement has ended the fighting between " + firstName + " and " + secondName + ".",
            3);
    }

    /** One-time migration snapshot: never pretend an existing holding was founded today. */
    private static void ensureSeeded(MinecraftServer server) {
        State s = state(server);
        if (s.seeded) return;
        s.seeded = true; s.setDirty();
        for (NpcKingdomManager.Kingdom k : NpcKingdomManager.state(server).kingdoms.values()) {
            if (k.territories.isEmpty()) continue;
            NpcKingdomManager.Territory capital = k.territories.get(0);
            String primary = KingdomIdentity.get(KingdomIdentity.PRIMARY, k.primaryType).name();
            String personality = KingdomIdentity.get(KingdomIdentity.PERSONALITY, k.personality).name();
            publish(server, "Kingdom", k.name, "", capital.dimension, capital.x, capital.z,
                "The realm of " + k.name,
                k.name + " maintains an established kingdom in this region.",
                k.name + " governs " + k.territories.size() + " holdings; culture " +
                    k.culture.replace('_', ' ') + ", government " + primary +
                    ", ruler personality " + personality + ".", 1);
        }
    }

    private static BlockPos villageAnchor(ServerLevel level, Villager villager) {
        // Vanilla villager brain already remembers its meeting point (usually a bell).
        // Reading this existing memory requires no POI search or villager simulation.
        return villager.getBrain().getMemory(MemoryModuleType.MEETING_POINT)
            .filter(point -> point.dimension().equals(level.dimension()))
            .map(point -> point.pos()).orElse(villager.blockPosition());
    }
    private static String villageKey(ServerLevel level, BlockPos pos) {
        // A shared region is intentionally used instead of attaching state to villagers.
        return level.dimension().location() + ":" + (pos.getX() >> VILLAGE_GRID)
            + ":" + (pos.getZ() >> VILLAGE_GRID);
    }
    /** The existing meeting-point identity is shared by all villagers in a settlement. */
    static String villageIdForVillager(ServerLevel level,Villager villager) {
        return villageKey(level,villageAnchor(level,villager));
    }
    /** A factual snapshot, unique to this village and day. No global event spam. */
    private static News snapshot(String key, long currentDay, NpcKingdomManager.Kingdom k,
                                 NpcKingdomManager.Territory home, String theme, String other,
                                 String subject, String publicText, String trustedText) {
        // The same unchanged kingdom fact keeps the same identity across days.
        // This prevents the player's Chronicle filling with identical profile
        // stories just because a village refreshed its daily gossip. Changes
        // to real state (including trusted figures) create a new fact ID.
        String idKey = key + ":" + k.name + ":" + theme + ":" + other + ":" + subject
            + ":" + publicText + ":" + trustedText;
        long id = UUID.nameUUIDFromBytes(idKey.getBytes(StandardCharsets.UTF_8))
            .getLeastSignificantBits() | Long.MIN_VALUE;
        String title = switch (theme) {
            case "culture_profile" -> "People and customs of " + k.name;
            case "ruler_profile" -> "At the court of " + k.name;
            case "government_profile" -> "The rulers of " + k.name;
            case "secondary_profile" -> "The factions of " + k.name;
            case "wealth_rich", "wealth_steady", "wealth_low" -> "The coffers of " + k.name;
            case "weariness_war", "weariness_war_high", "weariness_peace", "weariness_peace_high" -> "The cost of war in " + k.name;
            case "homeland_occupied" -> "The old claim to " + subject;
            case "relations_hostile", "relations_wary", "relations_friendly" -> "Relations between " + k.name + " and " + other;
            case "realm_character" -> "The people and temper of " + k.name;
            case "realm_court" -> "The court and customs of " + k.name;
            case "realm_factions" -> "The great factions of " + k.name;
            case "realm_cash_surplus", "realm_cash_deficit", "realm_cash_balanced" -> "The price of keeping " + k.name;
            case "realm_growth_rising", "realm_growth_stalled", "realm_border_pressure" -> "The next banner of " + k.name;
            case "realm_holdings_many", "realm_holdings_few" -> "The lands beneath " + k.name + "'s banner";
            case "realm_garrisons_stout", "realm_garrisons_thin" -> "The watch on " + k.name + "'s walls";
            case "realm_trade_many", "realm_trade_one", "realm_trade_none" -> "Merchants and roads of " + k.name;
            case "realm_forces_growing", "realm_forces_shrinking" -> "The muster rolls of " + k.name;
            case "realm_purse_growing", "realm_purse_shrinking" -> "The counting-house of " + k.name;
            case "realm_posture_defensive", "realm_posture_offensive", "realm_posture_recovery", "realm_posture_buildup", "realm_posture_peace" -> "The council of " + k.name;
            case "realm_old_claims_many" -> "The lands " + k.name + " remembers";
            case "realm_holding_stronghold" -> "The walls of " + subject;
            case "realm_relations_warming", "realm_relations_cooling" -> "The changing fortunes of " + k.name + " and " + other;
            case "realm_income_rising", "realm_income_falling" -> "The stewards of " + k.name;
            case "realm_upkeep_rising", "realm_upkeep_falling" -> "The price of " + k.name + "'s army";
            case "realm_garrisons_rising", "realm_garrisons_falling" -> "The changing watch of " + k.name;
            case "realm_recovery_clock" -> "The long peace of " + k.name;
            case "village_sentiment_exhausted", "village_sentiment_warweary",
                 "village_sentiment_recovering", "village_sentiment_lean",
                 "village_sentiment_wartime", "village_sentiment_content",
                 "village_sentiment_steady" -> "Life beneath the shadow of " + k.name;
            case "village_opinion_enemy", "village_opinion_hostile",
                 "village_opinion_wary", "village_opinion_friend",
                 "village_opinion_warm" -> "What the roads say of " + k.name + " and " + other;
            default -> theme.startsWith("realm_customs_") ? "The ways of " + k.name
                : theme.startsWith("realm_military_") ? "Soldiers of " + k.name : "The regiments of " + k.name;
        };
        String category = switch (theme) {
            case "culture_profile", "secondary_profile" -> "Culture";
            case "ruler_profile", "government_profile" -> "Court";
            case "wealth_rich", "wealth_steady", "wealth_low" -> "Economy";
            case "forces_many", "forces_few", "forces_some" -> "Military";
            case "weariness_war", "weariness_war_high", "weariness_peace", "weariness_peace_high" -> "War";
            case "homeland_occupied" -> "History";
            case "relations_hostile", "relations_wary", "relations_friendly" -> "Diplomacy";
            case "realm_character", "realm_court", "realm_factions" -> "Culture";
            case "realm_cash_surplus", "realm_cash_deficit", "realm_cash_balanced",
                 "realm_purse_growing", "realm_purse_shrinking", "realm_growth_rising",
                 "realm_growth_stalled", "realm_trade_many", "realm_trade_one", "realm_trade_none" -> "Economy";
            case "realm_holdings_many", "realm_holdings_few", "realm_border_pressure",
                 "realm_holding_stronghold", "realm_old_claims_many" -> "Territory";
            case "realm_garrisons_stout", "realm_garrisons_thin", "realm_forces_growing",
                 "realm_forces_shrinking", "realm_garrisons_rising", "realm_garrisons_falling",
                 "realm_posture_defensive", "realm_posture_offensive",
                 "realm_posture_recovery", "realm_posture_buildup", "realm_posture_peace" -> "Military";
            case "realm_relations_warming", "realm_relations_cooling" -> "Diplomacy";
            case "realm_income_rising", "realm_income_falling", "realm_upkeep_rising",
                 "realm_upkeep_falling" -> "Economy";
            case "realm_recovery_clock" -> "War";
            case "village_sentiment_exhausted", "village_sentiment_warweary",
                 "village_sentiment_recovering", "village_sentiment_lean",
                 "village_sentiment_wartime", "village_sentiment_content",
                 "village_sentiment_steady" -> "Society";
            case "village_opinion_enemy", "village_opinion_hostile",
                 "village_opinion_wary", "village_opinion_friend",
                 "village_opinion_warm" -> "Diplomacy";
            default -> theme.startsWith("realm_customs_") ? "Culture" :
                theme.startsWith("realm_military_") ? "Military" : "Local Lore";
        };
        return new News(id, currentDay, category, k.name, other, home.dimension,
            home.x, home.z, title, publicText, trustedText, 1, theme, subject,
            k.culture, k.primaryType, k.secondaryType, k.personality);
    }
    /** Every story below has a verified snapshot behind it. The prose renderer
     * never invents numbers, events, military plans, or a kingdom's identity. */
    private static void kingdomObservation(List<News> list, String key, long currentDay,
                                           NpcKingdomManager.Kingdom k,
                                           NpcKingdomManager.Territory home,
                                           String theme, String subject,
                                           String publicText, String trustedText) {
        list.add(snapshot(key, currentDay, k, home, theme, "", subject, publicText, trustedText));
    }

    /** A lightweight reading of the local kingdom's fortunes, not simulated
     * villager happiness or an extra economy. One snapshot per village/day. */
    private static List<News> villageVoices(State s, ServerLevel level, String key,
                                            long currentDay, NpcKingdomManager.Kingdom k,
                                            NpcKingdomManager.Territory home,
                                            NpcKingdomManager.State kingdoms) {
        List<News> voices=new ArrayList<>();
        MinecraftServer server=level.getServer();
        boolean atWar=DiplomacyManager.npcAtWarWithPlayerKingdom(server,k.name);
        for (NpcKingdomManager.Kingdom other:kingdoms.kingdoms.values())
            if(other!=k && DiplomacyManager.isAtWar(server,
                "npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT))) { atWar=true; break; }
        int losses=0, lostHoldings=0, conquests=0;
        for (News n:s.events.values()) {
            if (currentDay-n.day()<0 || currentDay-n.day()>6) continue;
            if (n.theme().equals("company_lost") && n.actor().equalsIgnoreCase(k.name)) losses++;
            if (n.theme().equals("conquest")) {
                if (n.other().equalsIgnoreCase(k.name)) lostHoldings++;
                if (n.actor().equalsIgnoreCase(k.name)) conquests++;
            }
        }
        int net=NpcKingdomManager.chronicleHoldingIncome(k)
            +NpcKingdomManager.chronicleTradeIncome(kingdoms,k)
            -NpcKingdomManager.chronicleUpkeep(k);
        VillageSentiment.Mood mood=VillageSentiment.mood(new VillageSentiment.State(
            k.treasury,net,k.warWeariness,atWar,losses,lostHoldings,conquests));
        String trusted="At the last assessment, "+k.name+" had "+k.treasury
            +" emeralds, a projected operating "+(net>=0?"surplus of ":"shortfall of ")
            +Math.abs(net)+" emeralds per 30-minute cycle, and "+k.warWeariness
            +"/100 war weariness. At war: "+(atWar?"yes":"no")
            +". In the past six days: "+losses+" regiments and "+lostHoldings
            +" holdings lost, "+conquests+" holdings captured.";
        voices.add(snapshot(key,currentDay,k,home,mood.theme(),"","",
            "Life near "+k.name+" reflects its recent fortunes.",trusted));
        NpcKingdomManager.Kingdom partner=null;
        int best=0;
        for (NpcKingdomManager.Kingdom other:kingdoms.kingdoms.values()) {
            if (other==k) continue;
            int standing=k.relations.getOrDefault(other.name.toLowerCase(Locale.ROOT),0);
            boolean war=DiplomacyManager.isAtWar(server,
                "npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+other.name.toLowerCase(Locale.ROOT));
            int interest=Math.abs(standing)+(war?100:0);
            if (interest>best) {best=interest;partner=other;}
        }
        if (partner!=null) {
            int standing=k.relations.getOrDefault(partner.name.toLowerCase(Locale.ROOT),0);
            boolean war=DiplomacyManager.isAtWar(server,
                "npc:"+k.name.toLowerCase(Locale.ROOT),
                "npc:"+partner.name.toLowerCase(Locale.ROOT));
            String opinion=VillageSentiment.opinion(standing,war);
            if (!opinion.isEmpty()) voices.add(snapshot(key,currentDay,k,home,
                opinion,partner.name,"",
                "The court of "+k.name+" has a known diplomatic position toward "+partner.name+".",
                "The latest diplomatic standing of "+k.name+" toward "+partner.name
                    +" is "+standing+". Formal war: "+(war?"yes":"no")+"."));
        }
        return voices;
    }

    /** History is composed only from reports that have actually reached this
     * village. The 640-event Chronicle is the sole historical memory. */
    private static List<News> rememberedStories(State s, ServerLevel level, BlockPos pos,
                                                String key, long currentDay) {
        String dimension=level.dimension().location().toString();
        List<ChronicleLoreMemory.Event> arrived=new ArrayList<>();
        for (News n:s.events.values()) {
            long age=currentDay-n.day();
            if (age<0 || age>30) continue;
            boolean global=n.dimension().equals("*");
            if (!global && !n.dimension().equals(dimension)) continue;
            double distance=global?0:Math.hypot((double)pos.getX()-n.x(),(double)pos.getZ()-n.z());
            if (!global && distance>4096) continue;
            long travelDays=global?2L:Math.max(0L,(long)(distance/768.0)-(n.priority()-1));
            if (age<travelDays) continue;
            if (!n.theme().equals("conquest") && !n.theme().equals("company_lost")
                    && !n.theme().equals("war_declared")
                    && !n.theme().equals("trade_opened") && !n.theme().equals("trade_ended")
                    && !n.theme().equals("economic_distress")
                    && !n.theme().equals("allied_treasury_aid")
                    && !n.theme().equals("allied_company_aid")) continue;
            arrived.add(new ChronicleLoreMemory.Event(n.id(),n.day(),n.theme(),n.actor(),
                n.other(),n.subject(),n.dimension(),n.x(),n.z()));
        }
        List<News> result=new ArrayList<>();
        for (ChronicleLoreMemory.Tale t:ChronicleLoreMemory.recount(arrived,currentDay)) {
            String idKey=key+":"+t.theme()+":"+t.actor()+":"+t.other()+":"+t.subject()
                +":"+t.publicText()+":"+t.trustedText();
            long id=UUID.nameUUIDFromBytes(idKey.getBytes(StandardCharsets.UTF_8))
                .getLeastSignificantBits() | Long.MIN_VALUE;
            result.add(new News(id,t.lastDay(),"History",t.actor(),t.other(),
                t.dimension(),t.x(),t.z(),limited(t.title(),180),
                limited(t.publicText(),360),limited(t.trustedText(),360),2,
                t.theme(),t.subject(),"","","",""));
        }
        return result;
    }

    private static void ensureFeatured(List<News> chosen, List<News> candidates) {
        if (candidates.isEmpty()) return;
        News feature=candidates.get(0);
        if (chosen.contains(feature)) return;
        if (chosen.size()>=LOCAL_DAILY_RUMORS) chosen.remove(chosen.size()-1);
        chosen.add(0,feature);
    }

    private static List<News> dailyObservations(State s, ServerLevel level,
                                                  BlockPos pos, long currentDay, String key) {
        record Nearby(NpcKingdomManager.Kingdom kingdom, NpcKingdomManager.Territory home, double distance) {}
        List<Nearby> near = new ArrayList<>();
        NpcKingdomManager.State kingdoms = NpcKingdomManager.state(level.getServer());
        String dimension = level.dimension().location().toString();
        for (NpcKingdomManager.Kingdom k : kingdoms.kingdoms.values()) {
            NpcKingdomManager.Territory nearest = null;
            double distance = Double.MAX_VALUE;
            for (NpcKingdomManager.Territory h : k.territories) {
                if (!h.dimension.equals(dimension)) continue;
                double d = Math.hypot((double)pos.getX()-h.x, (double)pos.getZ()-h.z);
                if (d < distance) { distance = d; nearest = h; }
            }
            if (nearest != null && distance <= 4096) near.add(new Nearby(k, nearest, distance));
        }
        near.sort(Comparator.comparingDouble(Nearby::distance));
        List<News> possibilities = new ArrayList<>();
        List<News> social = new ArrayList<>();
        List<News> history = rememberedStories(s,level,pos,key,currentDay);
        possibilities.addAll(history);
        if (!near.isEmpty() && near.get(0).distance()<=768) {
            Nearby closest=near.get(0);
            social.addAll(villageVoices(s,level,key,currentDay,
                closest.kingdom(),closest.home(),kingdoms));
            possibilities.addAll(social);
        }
        for (int index=0; index<Math.min(3, near.size()); index++) {
            Nearby nearby=near.get(index);
            NpcKingdomManager.Kingdom k=nearby.kingdom();
            NpcKingdomManager.Territory home=nearby.home();
            String primary=KingdomIdentity.get(KingdomIdentity.PRIMARY,k.primaryType).name();
            String secondary=KingdomIdentity.get(KingdomIdentity.SECONDARY,k.secondaryType).name();
            String personality=KingdomIdentity.get(KingdomIdentity.PERSONALITY,k.personality).name();
            possibilities.add(snapshot(key,currentDay,k,home,"culture_profile","","",
                k.name+" follows "+k.culture.replace('_',' ')+" customs.",
                k.name+" follows "+k.culture.replace('_',' ')+" customs; its government is "+primary+
                    " and its secondary identity is "+secondary+"."));
            possibilities.add(snapshot(key,currentDay,k,home,"ruler_profile","","",
                "The ruler of "+k.name+" is known for a "+personality.toLowerCase(Locale.ROOT)+" temperament.",
                "The ruler of "+k.name+" has the "+personality+" personality; government "+primary+
                    ", secondary type "+secondary+"."));
            possibilities.add(snapshot(key,currentDay,k,home,"government_profile","","",
                k.name+" is governed as a "+primary+".",
                k.name+" has a "+primary+" government and a "+secondary+" secondary type."));
            possibilities.add(snapshot(key,currentDay,k,home,"secondary_profile","","",
                k.name+" has the "+secondary+" faction identity.",
                k.name+" has the "+secondary+" secondary type; primary government "+primary+"."));
            // Cultural identity, court structure and temperament are different
            // factual dimensions. The combination is a genuine lore reveal:
            // e.g. an Orc realm with a Cautious ruler, not a fabricated event.
            kingdomObservation(possibilities,key,currentDay,k,home,"realm_character","",
                k.name+" is a "+k.culture.replace('_',' ')+" realm with a "+personality+" ruler.",
                "The court records call "+k.name+" a "+k.culture.replace('_',' ')+
                    " realm, whose rulers are known as "+personality.toLowerCase(Locale.ROOT)+".");
            kingdomObservation(possibilities,key,currentDay,k,home,"realm_court","",
                k.name+" is a "+primary+" ruled by a "+personality+" court.",
                "Those who keep the records describe "+k.name+" as a "+primary+
                    ", with a "+personality.toLowerCase(Locale.ROOT)+" temperament in its leadership.");
            kingdomObservation(possibilities,key,currentDay,k,home,"realm_factions","",
                k.name+" has "+secondary+" among its powers.",
                "The "+secondary+" hold a place among the "+k.culture.replace('_',' ')+
                    " houses of "+k.name+".");
            int holdings=k.territories.size();
            if (holdings>=8) kingdomObservation(possibilities,key,currentDay,k,home,"realm_holdings_many","",
                k.name+" maintains many holdings.",
                "The mapmakers count "+holdings+" holdings beneath "+k.name+"'s banners.");
            else if (holdings<=3) kingdomObservation(possibilities,key,currentDay,k,home,"realm_holdings_few","",
                k.name+" maintains a small number of holdings.",
                "The mapmakers count "+holdings+" holdings beneath "+k.name+"'s banners.");
            int garrison=0, minGuard=Integer.MAX_VALUE;
            for (NpcKingdomManager.Territory h : k.territories) {
                garrison+=Math.max(0,h.garrisonSoldiers);
                minGuard=Math.min(minGuard,Math.max(0,h.garrisonSoldiers));
            }
            if (holdings>0 && minGuard>=8) kingdomObservation(possibilities,key,currentDay,k,home,
                "realm_garrisons_stout","",k.name+" has well-manned holdings.",
                "The garrison rolls count "+garrison+" defenders across "+holdings+" holdings of "+k.name+".");
            else if (holdings>0 && minGuard<=3) kingdomObservation(possibilities,key,currentDay,k,home,
                "realm_garrisons_thin","",k.name+" has at least one thinly defended holding.",
                "The garrison rolls count "+garrison+" defenders across "+holdings+
                    " holdings of "+k.name+"; the least-manned has "+minGuard+".");
            for (NpcKingdomManager.Territory h : k.territories) if (h.garrisonLevel>=3) {
                kingdomObservation(possibilities,key,currentDay,k,home,"realm_holding_stronghold",h.name,
                    h.name+" is a fortified holding of "+k.name+".",
                    "The builders have raised "+h.name+" to garrison tier "+h.garrisonLevel+".");
                break;
            }
            int income=NpcKingdomManager.chronicleHoldingIncome(k);
            int upkeep=NpcKingdomManager.chronicleUpkeep(k);
            int trade=NpcKingdomManager.chronicleTradeIncome(kingdoms,k);
            int flow=income+trade-upkeep;
            String cashTheme=flow>10?"realm_cash_surplus":flow< -10?"realm_cash_deficit":"realm_cash_balanced";
            kingdomObservation(possibilities,key,currentDay,k,home,cashTheme,"",
                k.name+" has a "+(flow>10?"positive":flow< -10?"negative":"near-balanced")+" operating cash flow.",
                "At the last reckoning, "+k.name+" earned "+income+" emeralds from holdings and "+
                    trade+" from trade, while its forces cost "+upkeep+" per thirty-minute cycle. " +
                    "That leaves "+(flow>=0?"a surplus of ":"a shortfall of ")+Math.abs(flow)+" emeralds before other spending.");
            int routes=0;
            for (NpcKingdomManager.TradeRoute route : kingdoms.tradeRoutes.values())
                if (route.first.equalsIgnoreCase(k.name)||route.second.equalsIgnoreCase(k.name)) routes++;
            String tradeTheme=routes>=2?"realm_trade_many":routes==1?"realm_trade_one":"realm_trade_none";
            kingdomObservation(possibilities,key,currentDay,k,home,tradeTheme,"",
                k.name+" has "+routes+" active foreign trade agreements.",
                "The merchants count "+routes+" formal foreign trading route"+(routes==1?"":"s")+
                    " for "+k.name+", bringing in "+trade+" emeralds at the last reckoning.");
            if (k.cycleTrends.available()) {
                int growthChange=k.cycleTrends.growth();
                String growthTheme=growthChange>0?"realm_growth_rising":"realm_growth_stalled";
                kingdomObservation(possibilities,key,currentDay,k,home,growthTheme,"",
                    k.name+"'s expansion growth changed by "+growthChange+" in the last cycle.",
                    "The surveyors recorded "+(growthChange>=0?"a gain of ":"a loss of ")+
                        Math.abs(growthChange)+" growth points in "+k.name+"'s last accounting.");
                if (k.cycleTrends.income()!=0) {
                    int delta=k.cycleTrends.income();
                    kingdomObservation(possibilities,key,currentDay,k,home,
                        delta>0?"realm_income_rising":"realm_income_falling","",
                        k.name+"'s holdings income has "+(delta>0?"risen":"fallen")+".",
                        "The stewards of "+k.name+" counted "+Math.abs(delta)+" emeralds "+
                            (delta>0?"more":"less")+" income per cycle from the holdings than before.");
                }
                if (k.cycleTrends.upkeep()!=0) {
                    int delta=k.cycleTrends.upkeep();
                    kingdomObservation(possibilities,key,currentDay,k,home,
                        delta>0?"realm_upkeep_rising":"realm_upkeep_falling","",
                        k.name+"'s military upkeep has "+(delta>0?"risen":"fallen")+".",
                        "The accountants of "+k.name+" found "+Math.abs(delta)+" emeralds "+
                            (delta>0?"more":"less")+" upkeep per cycle than before.");
                }
                if (k.cycleTrends.garrison()!=0) {
                    int delta=k.cycleTrends.garrison();
                    kingdomObservation(possibilities,key,currentDay,k,home,
                        delta>0?"realm_garrisons_rising":"realm_garrisons_falling","",
                        k.name+" has "+(delta>0?"more":"fewer")+" garrison soldiers than before.",
                        "The watch rolls show "+Math.abs(delta)+" "+(delta>0?"more":"fewer")+
                            " garrison soldiers in "+k.name+" since the last reckoning.");
                }
                if (k.cycleTrends.companies()!=0) {
                    int delta=k.cycleTrends.companies();
                    kingdomObservation(possibilities,key,currentDay,k,home,
                        delta>0?"realm_forces_growing":"realm_forces_shrinking","",
                        k.name+" has "+(delta>0?"more":"fewer")+" regiments than at the last reckoning.",
                        "The latest muster counted "+Math.abs(delta)+" "+(delta>0?"more":"fewer")+
                            " field regiments in "+k.name+" than at the previous assessment.");
                }
                if (k.cycleTrends.treasury()!=0) {
                    int delta=k.cycleTrends.treasury();
                    kingdomObservation(possibilities,key,currentDay,k,home,
                        delta>0?"realm_purse_growing":"realm_purse_shrinking","",
                        k.name+"'s treasury has "+(delta>0?"grown":"shrunk")+" since the last accounting.",
                        "The last accounting found "+Math.abs(delta)+" emeralds "+
                            (delta>0?"added to":"gone from")+" "+k.name+"'s treasury.");
                }
            }
            if (k.blockedExpansionCycles>0 && k.expansionPressure>0)
                kingdomObservation(possibilities,key,currentDay,k,home,"realm_border_pressure","",
                    k.name+" has faced obstacles establishing another holding.",
                    "The surveyors of "+k.name+" have been held back for "+k.blockedExpansionCycles+
                        " economic assessments, with frontier pressure at "+k.expansionPressure+".");
            String posture=switch(k.grandPosture) {
                case "DESPERATE DEFENSE", "DEFENSIVE WAR" -> "realm_posture_defensive";
                case "OFFENSIVE WAR" -> "realm_posture_offensive";
                case "STRATEGIC RECOVERY" -> "realm_posture_recovery";
                case "MILITARY BUILDUP" -> "realm_posture_buildup";
                case "PEACEFUL EXPANSION" -> "realm_posture_peace";
                default -> "";
            };
            if (!posture.isEmpty()) kingdomObservation(possibilities,key,currentDay,k,home,posture,"",
                k.name+"'s current military posture is "+k.grandPosture.toLowerCase(Locale.ROOT)+".",
                "The court of "+k.name+" currently describes its military posture as "+
                    k.grandPosture.toLowerCase(Locale.ROOT)+".");
            // A company composition is read from an existing virtual roster,
            // not imagined from its culture or an unverified war rumour.
            java.util.List<NpcKingdomManager.NpcPatrol> activeRoster=new ArrayList<>();
            for (NpcKingdomManager.NpcPatrol patrol : k.patrols)
                if (patrol.strength>0 && !patrol.reliefSortie) activeRoster.add(patrol);
            if (!activeRoster.isEmpty()) {
                NpcKingdomManager.NpcPatrol sample=activeRoster.get((int)Math.floorMod(currentDay+index,activeRoster.size()));
                String troop=switch(sample.composition) {
                    case "ARCHERS" -> "archers";
                    case "CAVALRY" -> "cavalry";
                    case "HEAVY" -> "heavy";
                    case "MILITIA" -> "militia";
                    case "ARTILLERY" -> "artillery";
                    case "ELITE" -> "elite";
                    case "INFANTRY" -> "infantry";
                    case "MIXED" -> "mixed";
                    default -> "";
                };
                if (!troop.isEmpty()) kingdomObservation(possibilities,key,currentDay,k,home,
                    "realm_military_"+troop,"",
                    k.name+" has a field regiment of "+troop+".",
                    "The latest roster includes the "+sample.id+" regiment of "+k.name+
                        ", mustered as "+sample.composition.toLowerCase(Locale.ROOT)+
                        " with "+sample.strength+" troops.");
            }
            int ancestral=0;
            for (NpcKingdomManager.Kingdom owner : kingdoms.kingdoms.values()) if (owner!=k)
                for (NpcKingdomManager.Territory holding : owner.territories)
                    if (!holding.founderInferred && holding.founderName.equalsIgnoreCase(k.name)) ancestral++;
            if (ancestral>=2) kingdomObservation(possibilities,key,currentDay,k,home,
                "realm_old_claims_many","",
                k.name+" founded several holdings now held by foreign powers.",
                "The old maps show "+ancestral+" holdings founded by "+k.name+
                    " that are now held by other kingdoms.");

            String wealth = k.treasury >= 1600 ? "wealth_rich" : k.treasury >= 500 ? "wealth_steady" : "wealth_low";
            possibilities.add(snapshot(key,currentDay,k,home,wealth,"","",
                "The treasury of "+k.name+" holds "+(wealth.equals("wealth_rich")?"substantial":wealth.equals("wealth_low")?"limited":"moderate")+" reserves.",
                "At the last report, "+k.name+" held "+k.treasury+" emeralds in its treasury."));
            int companies=0;
            for (NpcKingdomManager.NpcPatrol p : k.patrols) if (p.strength>0 && !p.reliefSortie) companies++;
            String force = companies >= 16 ? "forces_many" : companies <= 4 ? "forces_few" : "forces_some";
            possibilities.add(snapshot(key,currentDay,k,home,force,"","",
                k.name+" maintains "+(companies >= 16 ? "many" : companies <= 4 ? "few" : "several")+" fighting regiments.",
                k.name+" currently maintains "+companies+" active field regiments."));
            // Culture itself is cosmetic. Only REAL active primary/secondary
            // rules (and the real ruler preference for reclamation) produce
            // these descriptions. No decorative or nonexistent buff is added.
            String[] effectKeys={"fatigue","trade","recruit","garrison","reclaim","speed","attack"};
            for (String effect : effectKeys) {
                int value=KingdomIdentity.modifier(k.primaryType,k.secondaryType,effect);
                if (effect.equals("reclaim"))
                    value+=KingdomIdentity.personality(k.personality,"reclaim");
                if (value==0) continue;
                String theme=switch(effect) {
                    case "fatigue" -> value<0?"realm_customs_fatigue_steadfast":"realm_customs_fatigue_fragile";
                    case "trade" -> value>0?"realm_customs_trade_good":"realm_customs_trade_poor";
                    case "recruit" -> value<0?"realm_customs_recruit_cheap":"realm_customs_recruit_dear";
                    case "garrison" -> value>0?"realm_customs_garrison_stout":"realm_customs_garrison_weak";
                    case "reclaim" -> value>0?"realm_customs_reclaim_eager":"realm_customs_reclaim_reluctant";
                    case "speed" -> value>0?"realm_customs_speed_fast":"realm_customs_speed_slow";
                    case "attack" -> value>0?"realm_customs_attack_strong":"realm_customs_attack_weak";
                    default -> "";
                };
                if (!theme.isEmpty()) {
                    String effectDescription=switch(effect) {
                        case "fatigue" -> "proportional war weariness from lost regiments and holdings";
                        case "trade" -> "foreign trade-route emerald income";
                        case "recruit" -> "recruitment emerald cost";
                        case "garrison" -> "garrison defence dice rolls";
                        case "reclaim" -> "ancestral reclamation opportunity priority";
                        case "speed" -> "virtual regiment marching speed";
                        case "attack" -> "offensive regiment dice rolls";
                        default -> effect;
                    };
                    String unit=(effect.equals("garrison")||effect.equals("attack"))?" roll points":"%";
                    kingdomObservation(possibilities,key,currentDay,k,home,theme,"",
                        k.name+" has a "+(value>0?"positive":"negative")+" "+effectDescription+" modifier.",
                        "The old records give "+k.name+" a "+(value>0?"+":"")+value+unit+
                            " effect on "+effectDescription+". Its government, factions and ruler's preferences shape the total.");
                }
            }
            if (k.warWeariness >= 20) {
                boolean atWar=DiplomacyManager.npcAtWarWithPlayerKingdom(level.getServer(),k.name);
                for (NpcKingdomManager.Kingdom other : kingdoms.kingdoms.values())
                    if (other != k && DiplomacyManager.isAtWar(level.getServer(),
                            "npc:"+k.name.toLowerCase(Locale.ROOT),
                            "npc:"+other.name.toLowerCase(Locale.ROOT))) { atWar=true; break; }
                String weariness = "weariness_"+(atWar?"war":"peace")+(k.warWeariness>=65?"_high":"");
                possibilities.add(snapshot(key,currentDay,k,home,weariness,"","",
                    k.name+" has suffered significant war weariness.",
                    k.name+" has "+k.warWeariness+"/100 war weariness and is "+
                        (atWar?"currently at war":"currently at peace")+"."));
                if (!atWar) {
                    int cycles=(k.warWeariness+3)/4;
                    kingdomObservation(possibilities,key,currentDay,k,home,"realm_recovery_clock","",
                        k.name+" is recovering from war in peacetime.",
                        "If peace holds, the old wounds of "+k.name+" should ease in roughly "+
                            (cycles*30)+" minutes of server time at the current four-point recovery per cycle.");
                }
            }
            for (NpcKingdomManager.Kingdom owner : kingdoms.kingdoms.values()) {
                if (owner==k) continue;
                for (NpcKingdomManager.Territory h : owner.territories) {
                    if (h.founderInferred || !h.founderName.equalsIgnoreCase(k.name)
                            || !h.dimension.equals(dimension)) continue;
                    possibilities.add(snapshot(key,currentDay,k,home,"homeland_occupied",owner.name,h.name,
                        k.name+" founded "+h.name+", which is now held by "+owner.name+".",
                        h.name+" was founded by "+k.name+" at "+h.x+", "+h.z+
                            "; its current owner is "+owner.name+"."));
                    break; // A representative verified holding, not a full costly catalogue.
                }
            }
            String rival=""; int strongest=0;
            for (NpcKingdomManager.Kingdom other : kingdoms.kingdoms.values()) {
                if (other==k) continue;
                int relation=k.relations.getOrDefault(other.name.toLowerCase(Locale.ROOT),0);
                if (Math.abs(relation)>Math.abs(strongest)) { strongest=relation; rival=other.name; }
            }
            // An actual last-cycle diplomatic delta is a different fact from
            // the current relationship: the trend is a story in its own right.
            String changedPartner=""; int change=0;
            for (var entry : k.recentRelationChanges.entrySet()) {
                if (Math.abs(entry.getValue())>Math.abs(change)) {
                    NpcKingdomManager.Kingdom other=kingdoms.kingdoms.get(entry.getKey().toLowerCase(Locale.ROOT));
                    if (other!=null && other!=k) {
                        changedPartner=other.name; change=entry.getValue();
                    }
                }
            }
            if (!changedPartner.isBlank() && change!=0)
                possibilities.add(snapshot(key,currentDay,k,home,
                    change>0?"realm_relations_warming":"realm_relations_cooling",changedPartner,"",
                    "Relations between "+k.name+" and "+changedPartner+
                        (change>0?" improved":" worsened")+" in the last assessment.",
                    "The envoys recorded a change of "+(change>0?"+":"")+change+
                        " standing between "+k.name+" and "+changedPartner+" in the last cycle."));
            if (!rival.isEmpty() && Math.abs(strongest)>=20) {
                String rel=strongest<=-55?"relations_hostile":strongest<0?"relations_wary":"relations_friendly";
                possibilities.add(snapshot(key,currentDay,k,home,rel,rival,"",
                    "Relations between "+k.name+" and "+rival+" are "+(strongest<0?"strained":"friendly")+".",
                    k.name+" currently regards "+rival+" at "+strongest+" diplomatic standing."));
            }
        }
        // Daily variety is intentional: the old 3-topic selection repeated
        // government/war stories while hiding the rest of the Admin's world.
        // Seven different themes are drawn from REAL nearby kingdom snapshots.
        possibilities.sort(Comparator.comparingLong(n ->
            Long.rotateLeft(n.id() ^ currentDay*0x9E3779B97F4A7C15L, 17)));
        List<News> chosen=new ArrayList<>();
        java.util.Set<String> themes=new java.util.HashSet<>();
        java.util.Set<String> actors=new java.util.HashSet<>();
        int military=0,economy=0,identityCount=0;
        for (News n : possibilities) {
            String t=n.theme();
            String group=t.startsWith("wealth_")||t.startsWith("realm_purse_")?"treasury":
                t.startsWith("forces_")||t.startsWith("realm_forces_")?"forces":
                t.startsWith("relations_")?"relations":
                t.startsWith("weariness_")?"weariness":
                t.startsWith("realm_cash_")?"cashflow":
                t.startsWith("realm_income_")?"income":
                t.startsWith("realm_upkeep_")?"upkeep":
                t.startsWith("realm_relations_")?"relations":
                t.startsWith("realm_customs_")?"identity":
                t.startsWith("realm_garrisons_")?"garrisons":
                t.startsWith("realm_recovery_")?"weariness":
                t.startsWith("realm_growth_")?"growth":
                t.startsWith("realm_trade_")?"trade":
                t.startsWith("realm_military_")?"roster":
                t.startsWith("realm_posture_")?"strategy":
                t.startsWith("village_sentiment_")?"local_mood":
                t.startsWith("village_opinion_")?"local_opinion":
                t.startsWith("history_")?"remembered_history":
                t.startsWith("realm_garrisons_")?"garrisons":
                t.equals("realm_character")||t.equals("realm_court")||t.equals("realm_factions")
                    ||t.endsWith("_profile")?"identity":t;
            boolean militaryTopic=group.equals("forces")||group.equals("weariness")||group.equals("roster")
                ||group.equals("strategy")||group.equals("garrisons");
            boolean economicTopic=group.equals("treasury")||group.equals("cashflow")
                ||group.equals("growth")||group.equals("trade")
                ||group.equals("income")||group.equals("upkeep");
            boolean identityTopic=group.equals("identity");
            if (!themes.contains(group) && (!actors.contains(n.actor()) || chosen.size()>=near.size())
                    && (!militaryTopic || military<2) && (!economicTopic || economy<2)
                    && (!identityTopic || identityCount<1)) {
                themes.add(group); actors.add(n.actor()); chosen.add(n);
                if (militaryTopic) military++;
                if (economicTopic) economy++;
                if (identityTopic) identityCount++;
            }
            if (chosen.size()>=LOCAL_DAILY_RUMORS) break;
        }
        // Ensure that a player can actually learn a culture AND its ruler's
        // temperament together, rather than waiting forever for a lucky draw.
        // On other days, identity is still mixed freely with economic, military
        // and historical lore. No additional villagers or per-tick simulation.
        if (identityCount==0 || Math.floorMod(currentDay,3L)==0L)
            for (News n : possibilities) if (n.theme().equals("realm_character")) {
                if (!chosen.contains(n)) {
                    if (chosen.size()>=LOCAL_DAILY_RUMORS) {
                        int replace=chosen.size()-1;
                        for (int i=0;i<chosen.size();i++)
                            if (chosen.get(i).theme().endsWith("_profile") ||
                                    chosen.get(i).theme().startsWith("realm_customs_") ||
                                    chosen.get(i).theme().equals("realm_court") ||
                                    chosen.get(i).theme().equals("realm_factions")) { replace=i; break; }
                        chosen.remove(replace);
                    }
                    chosen.add(0,n);
                }
                break;
            }
        // One nearby kingdom can still tell several DIFFERENT stories.
        if (chosen.size()<LOCAL_DAILY_RUMORS) for (News n : possibilities) {
            if (!chosen.contains(n) && !themes.contains(n.theme())) {
                chosen.add(n); themes.add(n.theme());
            }
            if (chosen.size()>=LOCAL_DAILY_RUMORS) break;
        }
        // Let the local people and remembered history be heard amid the daily
        // reports. This is a deterministic rotation, not an NPC simulation.
        if (Math.floorMod(currentDay,2L)==0L) ensureFeatured(chosen,social);
        else ensureFeatured(chosen,history);
        return chosen;
    }
    /** Stable IDs for permanent landmarks; day-specific IDs for harmless small talk. */
    private static News villageLifeSnapshot(String key, long currentDay, ServerLevel level,
                                            BlockPos pos, VillageLifeLore.Observation o) {
        boolean ephemeral = o.theme().startsWith("village_social_") || o.theme().startsWith("village_weather_");
        String idKey = key + ":" + o.theme() + ":" + o.actor() + ":" + o.subject()
            + (o.theme().startsWith("nature_") ? ":" + o.other() : "")
            + (ephemeral ? ":" + currentDay : "");
        long id = UUID.nameUUIDFromBytes(idKey.getBytes(StandardCharsets.UTF_8))
            .getLeastSignificantBits() | Long.MIN_VALUE;
        String title = o.theme().startsWith("nature_mob_") ? "Creatures of the countryside"
            : o.theme().startsWith("nature_craft_") ? "Materials and old crafts"
            : o.theme().startsWith("nature_wood") || o.theme().startsWith("nature_flower")
                || o.theme().startsWith("nature_greenery") || o.theme().startsWith("nature_vines")
                || o.theme().startsWith("nature_crop") || o.theme().startsWith("nature_mushroom")
                ? "Plants of the countryside"
            : o.theme().startsWith("nature_") ? "Wonders of the local land"
            : o.theme().startsWith("landmark_") ? "Tales of an old place"
            : o.theme().equals("village_holding") ? "A holding near the village"
            : o.theme().equals("village_nearby") ? "Lands beyond the village"
            : o.theme().startsWith("village_biome_") ? "Life in the local countryside"
            : o.theme().startsWith("village_weather_") ? "Today's weather"
            : "Life in the village";
        return new News(id, currentDay, o.category(), o.actor(), o.other(),
            level.dimension().location().toString(), pos.getX(), pos.getZ(),
            title, o.publicText(), o.trustedText(), 1, o.theme(), o.subject(),
            "", "", "", "");
    }

    private static boolean lastingLore(News n) {
        return !n.theme().startsWith("village_social_")
            && !n.theme().startsWith("village_weather_");
    }

    private static VillagePool identifyVillage(State s, String key, BlockPos pos) {
        VillagePool p=s.villages.get(key);
        if(p==null){
            if(s.villages.size()>=MAX_VILLAGES)s.villages.remove(s.villages.keySet().iterator().next());
            p=new VillagePool();s.villages.put(key,p);
        }
        if(p.name.isBlank()){
            p.name=generatedVillageName(key);
            // First observed meeting point/bell becomes the stable settlement locator.
            p.anchorX=pos.getX();p.anchorZ=pos.getZ();
            s.setDirty();
        }
        return p;
    }
    private static VillagePool pool(State s, ServerLevel level, BlockPos pos, long currentDay) {
        String key = villageKey(level, pos);
        VillagePool p = identifyVillage(s,key,pos);
        // Existing saves created before local-life gossip was added need a
        // one-time refresh even if their kingdom-news cache is still current.
        if (p.day == currentDay) return p;
        int cx = ((pos.getX() >> VILLAGE_GRID) << VILLAGE_GRID) + 64;
        int cz = ((pos.getZ() >> VILLAGE_GRID) << VILLAGE_GRID) + 64;
        p.eventIds.clear(); // Legacy gossip cache; public affairs now use the independent board.
        if (p.day != currentDay) {
            p.localNews.clear();
            p.localNews.addAll(dailyObservations(s,level,pos,currentDay,key));
            p.lifeNews.clear();
            for (VillageLifeLore.Observation observation : VillageLifeLore.daily(level,pos,currentDay,key))
                p.lifeNews.add(villageLifeSnapshot(key,currentDay,level,pos,observation));
        }
        p.day = currentDay; p.breakingId = s.breakingId;
        s.setDirty();
        return p;
    }
    /** Local lore is conversational; public affairs are published independently on the board. */
    private static List<News> dailyReports(State s,VillagePool p,ServerLevel level,
                                           BlockPos pos,long currentDay,String village){
        LinkedHashMap<Long,News> chosen=new LinkedHashMap<>();
        if(!p.localNews.isEmpty()){
            int start=(int)Math.floorMod(currentDay+(long)village.hashCode(),p.localNews.size());
            for(int i=0;i<p.localNews.size()&&chosen.size()<DAILY_RUMORS;i++){
                News n=p.localNews.get((start+i)%p.localNews.size());
                if(PublicNoticeRules.loreAllowed(n.category(),n.theme()))chosen.putIfAbsent(n.id(),n);
            }
        }
        if(!p.lifeNews.isEmpty()){
            int start=(int)Math.floorMod(currentDay+(long)village.hashCode(),p.lifeNews.size());
            for(int i=0;i<p.lifeNews.size()&&chosen.size()<DAILY_RUMORS;i++){
                News n=p.lifeNews.get((start+i)%p.lifeNews.size());
                if(PublicNoticeRules.loreAllowed(n.category(),n.theme()))chosen.putIfAbsent(n.id(),n);
            }
        }
        return new ArrayList<>(chosen.values());
    }
    private static String villageLabel(State s,String key){
        VillagePool p=s.villages.get(key);
        int[] center=villageCenter(key);
        String name=p!=null&&!p.name.isBlank()?p.name:generatedVillageName(key);
        int x=p!=null&&!p.name.isBlank()?p.anchorX:center[0];
        int z=p!=null&&!p.name.isBlank()?p.anchorZ:center[1];
        return name+" (X "+x+", Z "+z+")";
    }
    private static void addPublicBulletin(List<PublicNoticeRules.Fact> facts,String key,long today,
            ServerLevel level,BlockPos pos,String kingdom,String category,String text){
        long id=UUID.nameUUIDFromBytes(("public-board:"+key+":"+kingdom+":"+category+":"+text)
            .getBytes(StandardCharsets.UTF_8)).getLeastSignificantBits()|Long.MIN_VALUE;
        facts.add(new PublicNoticeRules.Fact(id,today,category,limited(category+" bulletin — "+kingdom,180),
            limited(text,700),level.dimension().location().toString(),pos.getX(),pos.getZ(),1));
    }
    private static PublicNoticeRules.Fact publicFact(News n){
        return new PublicNoticeRules.Fact(n.id(),n.day(),n.category(),n.title(),n.publicText(),n.dimension(),n.x(),n.z(),n.priority());
    }
    private static void refreshPublicNotices(State s,ServerLevel level,BlockPos pos,String key,VillagePool p){
        long today=day(level.getServer());
        if(p.noticeDay==today&&p.noticeSerial==s.serial)return;
        List<PublicNoticeRules.Fact> facts=new ArrayList<>();
        for(News n:s.events.values())facts.add(publicFact(n));
        // Do not generate daily "nothing changed" bulletins or publish garrison
        // status from private kingdom state. The board uses witnessed/public
        // announcements recorded as events, and can be quiet on quiet days.
        List<PublicNoticeRules.Fact> selected=PublicNoticeRules.select(facts,level.dimension().location().toString(),pos.getX(),pos.getZ(),today);
        p.publicIds.clear();
        for(var f:selected){
            p.publicIds.add(f.id());
            if(p.posted.stream().noneMatch(n->n.id()==f.id()&&n.official())){
                p.posted.removeIf(n->n.id()==f.id());
                p.posted.add(new BoardNotice(f.id(),level.getGameTime(),f.day(),f.category(),limited(f.title(),180),limited(f.text(),700),true));
            }
        }
        while(p.posted.size()>MAX_POSTED_NOTICES){
            int remove=0;while(remove<p.posted.size()&&p.publicIds.contains(p.posted.get(remove).id()))remove++;
            p.posted.remove(remove<p.posted.size()?remove:0);
        }
        p.noticeDay=today;p.noticeSerial=s.serial;s.setDirty();
    }
    private static News noticeNews(BoardNotice n){
        return new News(n.id(),n.eventDay(),n.category(),"","","*",0,0,n.title(),n.text(),n.text(),1,"public_notice","","","","","");
    }
    private static String postedTime(long tick) {
        long clock=Math.floorMod(tick,24000L);
        long hours=((clock+6000L)/1000L)%24L;
        long minutes=(clock%1000L)*60L/1000L;
        return "Day "+(tick/24000L)+" "+String.format(Locale.ROOT,"%02d:%02d",hours,minutes);
    }
    /** Snapshot the day's social chance once per player/village, not per villager.
     *  A reputation gain during the day cannot flip the same villager's answer. */
    private static int conversationAllowance(State s,ServerPlayer player,VillageContext ctx,VillageStanding v,long today){
        if(v.dailyChanceDay!=today){
            v.dailyChanceDay=today;
            v.dailyChanceAllowance=ctx.allowance(player,v);
            v.dailyDetail=ctx.detail(player,v);
            s.setDirty();
        }
        return Math.min(v.dailyChanceAllowance,ctx.allowance(player,v));
    }

    private static String rapportKey(ServerPlayer player, String village) {
        return player.getUUID() + "@" + village;
    }
    private static VillageStanding standing(State s,ServerPlayer player,String key) {
        String id=rapportKey(player,key);
        VillageStanding v=s.standings.get(id);
        if(v==null){
            if(s.standings.size()>=MAX_STANDINGS)
                s.standings.remove(s.standings.keySet().iterator().next());
            v=new VillageStanding();s.standings.put(id,v);s.setDirty();
        }
        return v;
    }
    private static VillageContext villageContext(ServerPlayer player,ServerLevel level,BlockPos pos){
        String key=villageKey(level,pos);
        String allegiance=ClaimEvents.villageAllegianceNear(level,pos);
        String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        boolean own=!allegiance.isBlank() && allegiance.equals(mine);
        boolean unclaimed=allegiance.isBlank();
        boolean atWar=!own&&!unclaimed&&DiplomacyManager.isAtWar(player.server,mine,allegiance);
        int standing=own?100:unclaimed?0:DiplomacyManager.score(player.server,mine,allegiance);
        // A peace treaty may suspend fighting while relations remain hostile.
        // Both an active war and hostile diplomatic score block intelligence.
        if(atWar)standing=Math.min(-26,standing);
        VillageStanding personal=state(player.server).standings.get(player.getUUID()+"@"+key);
        if(personal!=null&&personal.localStanding<0)standing=Math.min(standing,personal.localStanding);
        return new VillageContext(key,allegiance,standing,own,unclaimed,atWar);
    }
    private static void visit(State s,ServerPlayer player,VillageContext ctx,VillageStanding v){
        long currentDay=day(player.server);
        long now=player.server.overworld().getGameTime();
        if(v.lastVisitTick!=now){v.lastVisitTick=now;s.setDirty();}
        v.lastVisitDay=currentDay;
        if(!v.allegiance.equals(ctx.allegiance())){
            v.allegiance=ctx.allegiance();s.setDirty();
        }
    }
    private static void changeVillageReputation(State s,ServerPlayer player,String key,int delta,String reason){
        VillageStanding v=standing(s,player,key);
        int before=v.reputation;
        v.reputation=VillageSocialRules.clamp(v.reputation+delta);
        v.lastDelta=v.reputation-before;
        v.lastReason=reason;
        v.lastVisitDay=day(player.server);
        s.setDirty();
        if(v.lastDelta!=0)ConductFeedback.show(player,reason,"Familiarity "+(v.lastDelta>0?"+":"")+v.lastDelta+" ("+v.reputation+"/100)",false);
    }
    record LocalEffect(int delta,int score,String village) {}
    static LocalEffect localOffense(ServerPlayer player,ServerLevel level,BlockPos pos,int amount,String reason){
        State s=state(player.server);String key=nearestVillageKey(s,level,pos);
        if(key.isBlank()){
            var villagers=level.getEntitiesOfClass(Villager.class,new net.minecraft.world.phys.AABB(pos).inflate(48),Villager::isAlive);
            if(villagers.isEmpty())return new LocalEffect(0,0,"");
            BlockPos anchor=villageAnchor(level,villagers.get(0));key=villageKey(level,anchor);identifyVillage(s,key,anchor);
        }
        VillageStanding v=standing(s,player,key);int before=v.localStanding;
        if(v.allegiance.isBlank())v.allegiance=ClaimEvents.villageAllegianceNear(level,pos);
        long candidate=(long)v.localStanding-amount;v.localStanding=ConductRules.standing((int)Math.max(-100,candidate));if(candidate< -100)v.goodwillFraction=0;
        v.reputation=Math.min(100,v.reputation+1);v.lastReason=reason;v.lastDelta=v.localStanding-before;
        v.lastVisitDay=day(player.server);s.setDirty();
        return new LocalEffect(v.localStanding-before,v.localStanding,villageLabel(s,key));
    }
    private static String nearestVillageKey(State s,ServerLevel level,BlockPos pos){
        String prefix=level.dimension().location()+":";long best=96L*96;String result="";
        for(var e:s.villages.entrySet())if(e.getKey().startsWith(prefix)){
            long dx=(long)e.getValue().anchorX-pos.getX(),dz=(long)e.getValue().anchorZ-pos.getZ(),distance=dx*dx+dz*dz;
            if(distance<best){best=distance;result=e.getKey();}
        }return result;
    }
    static int localStandingAt(ServerPlayer player,ServerLevel level,BlockPos pos){
        State s=state(player.server);String key=nearestVillageKey(s,level,pos);VillageStanding v=s.standings.get(player.getUUID()+"@"+key);
        return v==null?0:v.localStanding;
    }
    static double localGoodwill(ServerPlayer player,String key){VillageStanding v=standing(state(player.server),player,key);return v.localStanding+v.goodwillFraction/(double)GoodwillRules.SCALE;}
    static String localVillageName(ServerPlayer player,String key){return villageLabel(state(player.server),key);}
    static void awardLocalGoodwill(ServerPlayer player,String realm,String key,int base,String reason){
        State s=state(player.server);VillageStanding v=standing(s,player,key);double before=localGoodwill(player,key);
        int rate=DeedTitleManager.goodwillRate(player,realm,key);var award=GoodwillRules.award(base,rate,v.goodwillFraction);
        v.localStanding=ConductRules.standing(v.localStanding+award.whole());v.goodwillFraction=v.localStanding>=100?0:award.remainder();
        v.lastReason=reason;v.lastDelta=v.localStanding-(int)Math.floor(before);s.setDirty();
        ConductFeedback.show(player,reason,String.format(Locale.ROOT,"Goodwill +%.2f; title gain rate %.0f%% (standing %.2f)",localGoodwill(player,key)-before,rate/100.0,localGoodwill(player,key)),false);
    }
    /** Read-only village summary for the Xaero region card. A nearby known
     * meeting point also counts when the player stands just outside vanilla's
     * POI-based village radius. Never creates a village or standing record. */
    record VillageCard(String name,String allegiance,String sentiment,int goodwillHundredths,int familiarity) {}
    static VillageCard villageCardAt(ServerPlayer player,ServerLevel level,BlockPos pos,boolean npcVillageZone){
        State s=state(player.server);
        String nearest=nearestVillageKey(s,level,pos);
        VillagePool known=nearest.isBlank()?null:s.villages.get(nearest);
        boolean nearKnown=false;
        if(known!=null){
            long dx=(long)known.anchorX-pos.getX(),dz=(long)known.anchorZ-pos.getZ();
            nearKnown=dx*dx+dz*dz<=64L*64L;
        }
        if(!npcVillageZone&&!nearKnown&&!level.isVillage(pos))return null;
        String key=known!=null&&(nearKnown||npcVillageZone)?nearest:villageKey(level,pos);
        VillagePool village=s.villages.get(key);
        String name=village!=null&&!village.name.isBlank()?village.name:generatedVillageName(key);
        VillageStanding personal=s.standings.get(player.getUUID()+"@"+key);
        int goodwill=personal==null?0:personal.localStanding;
        int fraction=personal==null?0:personal.goodwillFraction;
        int familiarity=personal==null?0:personal.reputation;
        String realm=ClaimEvents.villageAllegianceNear(level,pos);
        String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        boolean own=!realm.isBlank()&&realm.equals(mine),independent=realm.isBlank();
        boolean war=!own&&!independent&&DiplomacyManager.isAtWar(player.server,mine,realm);
        int relation=own?100:independent?0:DiplomacyManager.score(player.server,mine,realm);
        return new VillageCard(name,independent?"Independent":displayKingdom(player.server,realm),
            VillageSocialRules.sentiment(goodwill,relation,war,own,independent),
            Math.max(-10000,Math.min(10000,goodwill*100+(int)Math.round(fraction/100.0))),familiarity);
    }
    static String standingVillageKey(ServerLevel level,BlockPos pos){
        String nearest=nearestVillageKey(state(level.getServer()),level,pos);
        return nearest.isBlank()?villageKey(level,pos):nearest;
    }
    static void registerCrimeScene(ServerLevel level,BlockPos pos){
        State s=state(level.getServer());if(!nearestVillageKey(s,level,pos).isBlank())return;
        var villagers=level.getEntitiesOfClass(Villager.class,new net.minecraft.world.phys.AABB(pos).inflate(48),Villager::isAlive);
        if(villagers.isEmpty()&&!level.isVillage(pos))return;
        BlockPos anchor=villagers.isEmpty()?pos:villageAnchor(level,villagers.get(0));identifyVillage(s,villageKey(level,anchor),anchor);s.setDirty();
    }
    static BlockPos registerResidentCrime(ServerLevel level,Villager villager){
        BlockPos anchor=villageAnchor(level,villager);State s=state(level.getServer());identifyVillage(s,villageKey(level,anchor),anchor);s.setDirty();return anchor;
    }
    /** Return the allegiance of a previously encountered village near this
     * position. Reads at most 512 tiny village records; never loads chunks. */
    static String knownVillageNear(ServerLevel level,BlockPos pos){
        State s=state(level.getServer());
        String prefix=level.dimension().location()+":";
        long best=96L*96L;String nearest="";
        for(var entry:s.villages.entrySet()){
            if(!entry.getKey().startsWith(prefix))continue;
            VillagePool p=entry.getValue();
            long dx=(long)p.anchorX-pos.getX(),dz=(long)p.anchorZ-pos.getZ();
            long dist=dx*dx+dz*dz;
            if(dist<best){best=dist;nearest=entry.getKey();}
        }
        if(nearest.isBlank())return "";
        int[] center=villageCenter(nearest);
        return ClaimEvents.villageAllegianceNear(level,new BlockPos(center[0],pos.getY(),center[1]));
    }
    /** Five qualifying hostile kills near a previously discovered village can
     * earn +1 village familiarity, up to five awards per day. Kingdom diplomacy
     * is handled separately at only +1 per 500 credited kills, so farms cannot
     * quickly turn a kingdom friendly. No POI search, villager scan or ticking. */
    static String rewardVillageDefense(ServerPlayer player,ServerLevel level,BlockPos pos){
        State s=state(player.server);
        String prefix=level.dimension().location()+":";
        String nearest="";long best=96L*96L;
        for(var entry:s.villages.entrySet()){
            if(!entry.getKey().startsWith(prefix))continue;
            VillagePool p=entry.getValue();
            long dx=(long)p.anchorX-pos.getX(),dz=(long)p.anchorZ-pos.getZ();
            long dist=dx*dx+dz*dz;
            if(dist<best){best=dist;nearest=entry.getKey();}
        }
        if(nearest.isBlank())return "";
        VillageStanding v=standing(s,player,nearest);
        long today=day(player.server);
        if(v.defenseDay!=today){v.defenseDay=today;v.defenseAwards=0;}
        if(v.defenseAwards>=5)return "";
        v.defenseAwards++;
        changeVillageReputation(s,player,nearest,1,"Defended the village from hostile creatures");
        String allegiance=ClaimEvents.villageAllegianceNear(level,pos);
        awardLocalGoodwill(player,allegiance,nearest,1,"Village defense service");
        DeedTitleManager.villageService(player,allegiance,nearest);
        v.allegiance=allegiance;s.setDirty();
        return allegiance;
    }
    private static void buildRapport(State s,ServerPlayer player,String key,long currentDay){
        VillageStanding v=standing(s,player,key);
        if(v.lastConversationDay==currentDay)return;
        v.lastConversationDay=currentDay;
        changeVillageReputation(s,player,key,5,"Conversation on a new day");
    }
    private static String refusal(ServerPlayer player,VillageContext ctx,VillageStanding v,
                                  int allowance,boolean noNews,long salt){
        // A villager's refusal remains stable for the current day.
        long seed=player.getUUID().getLeastSignificantBits()
            ^Long.rotateLeft(player.getUUID().getMostSignificantBits(),23)
            ^((long)ctx.key().hashCode()<<32)
            ^day(player.server)*0x9E3779B97F4A7C15L
            ^salt*0xD1B54A32D192ED03L;
        return VillageSocialRules.dismissal(allowance,v.reputation,ctx.standing(),
            ctx.own(),ctx.unclaimed(),noNews,seed);
    }
    private static void learn(State s, ServerPlayer player, News news, int detail,
                              String source, String rendered, String village) {
        LinkedHashMap<Long, Learned> known = s.learned.computeIfAbsent(player.getUUID(), id -> new LinkedHashMap<>());
        Learned existing = known.get(news.id());
        // Record first discovery town, not the last village that repeated the story.
        // Legacy entries without a town gain provenance on the next encounter.
        if (existing != null && existing.detail >= detail) {
            if(existing.heardIn.isBlank()&&!village.isBlank()){
                existing.heardIn=village;s.setDirty();
            }
            return;
        }
        String heardIn=existing!=null&&!existing.heardIn.isBlank()?existing.heardIn:village;
        long discovered=existing==null?day(player.server):existing.discoveredDay;
        known.put(news.id(), new Learned(detail, source, news, rendered, discovered, heardIn));
        while (known.size() > MAX_KNOWN) known.remove(known.keySet().iterator().next());
        s.setDirty();
    }
    private static String direction(News n, BlockPos origin, String dimension) {
        if (n.dimension().equals("*") || !n.dimension().equals(dimension)) return "";
        int dx=n.x()-origin.getX(), dz=n.z()-origin.getZ();
        if (Math.abs(dx)<128 && Math.abs(dz)<128) return "nearby";
        String northSouth=dz < -128 ? "north" : dz > 128 ? "south" : "";
        String eastWest=dx < -128 ? "west" : dx > 128 ? "east" : "";
        return "the " + northSouth + eastWest;
    }
    private static String description(News n, int detail, long seed, String direction,
                                      boolean notice) {
        return ChronicleDialogue.tell(new ChronicleDialogue.Fact(n.theme(),n.actor(),n.other(),
            n.subject(),n.publicText(),n.trustedText(),n.culture(),n.primary(),
            n.secondary(),n.personality(),detail,seed,direction,notice));
    }
    /** Where the player FIRST learned a rumor, not necessarily where the event happened. */
    private static String rumorRegion(State s,ServerPlayer player,String villageKey) {
        if(villageKey==null||villageKey.isBlank())return "Unattributed";
        VillageStanding standing=s.standings.get(player.getUUID()+"@"+villageKey);
        if(standing==null||standing.allegiance.isBlank())return "Independent";
        return displayKingdom(player.server,standing.allegiance);
    }
    static void openJournal(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, journalSnapshotForWeb(player));
    }

    static ChronicleSnapshotPayload journalSnapshotForWeb(ServerPlayer player) {
        ensureSeeded(player.server);
        State s = state(player.server);
        List<ChronicleSnapshotPayload.Entry> entries = new ArrayList<>();
        // Renown is a live regional assessment plus permanent personal feat
        // records. Reserve a bounded section without dropping older Chronicle
        // discoveries or existing village standing cards.
        List<ChronicleSnapshotPayload.Entry> fame=RenownManager.journalEntries(player);
        // Regional summary cards are transmitted separately as structured data.
        // The Renown section shows actual deeds, not duplicate textual region cards.
        for(ChronicleSnapshotPayload.Entry entry:fame) {
            if(entry.source().startsWith("Recorded ")||entry.source().equals("Archived deed")) {
                if(entries.size()>=32)break;
                entries.add(entry);
            }
        }
        int learnedCount=0;
        var known = s.learned.get(player.getUUID());
        if (known != null) {
            List<Map.Entry<Long, Learned>> learned = new ArrayList<>(known.entrySet());
            // Stable tie order: most recently discovered on the same day first.
            java.util.Collections.reverse(learned);
            learned.sort((a, b) -> {
                int discovered=Long.compare(b.getValue().discoveredDay,a.getValue().discoveredDay);
                return discovered!=0 ? discovered : Long.compare(b.getValue().day,a.getValue().day);
            });
            for (var e : learned) {
                Learned fact = e.getValue();
                entries.add(new ChronicleSnapshotPayload.Entry(
                    fact.category.equals("Renown")?"Local":fact.category, fact.title,
                    limited(fact.text,900), fact.source, fact.day,
                    fact.heardIn.isBlank()?"Earlier discoveries":villageLabel(s,fact.heardIn),
                    rumorRegion(s,player,fact.heardIn)));
                if (++learnedCount >= 64) break;
            }
        }
        // Live village standing cards are separate from historical news: no
        // fabricated journal entries and no need to revisit to read your rapport.
        String prefix=player.getUUID()+"@";
        List<Map.Entry<String,VillageStanding>> standings=new ArrayList<>();
        for(var e:s.standings.entrySet())if(e.getKey().startsWith(prefix))standings.add(e);
        standings.sort((a,b)->Long.compare(b.getValue().lastVisitDay,a.getValue().lastVisitDay));
        for(var e:standings){
            if(entries.size()>=128)break;
            String village=e.getKey().substring(prefix.length());
            VillageStanding v=e.getValue();
            String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
            boolean own=!v.allegiance.isBlank() && v.allegiance.equals(mine);
            boolean unclaimed=v.allegiance.isBlank();
            int relation=own?100:unclaimed?0:DiplomacyManager.score(player.server,mine,v.allegiance);
            boolean atWar=!own&&!unclaimed&&DiplomacyManager.isAtWar(player.server,mine,v.allegiance);
            int allowance=atWar?0:VillageSocialRules.newsAllowance(v.reputation,
                player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE),relation,own,unclaimed);
            String title=villageLabel(s,village);
            String detail="Village familiarity: "+v.reputation+"/100 ("+
                VillageSocialRules.tier(v.reputation)+").\n"+
                "Local standing: "+String.format(Locale.ROOT,"%.2f",v.localStanding+v.goodwillFraction/(double)GoodwillRules.SCALE)+"/100 (separate from familiarity).\n"+
                "Goodwill gain rate: "+String.format(Locale.ROOT,"%.0f%%",DeedTitleManager.goodwillRate(player,v.allegiance,village)/100.0)+".\n"+
                "Last change: "+(v.lastDelta>=0?"+":"")+v.lastDelta+" ("+v.lastReason+").\n"+
                "Last observed allegiance: "+(unclaimed?"Independent":displayKingdom(player.server,v.allegiance))+".\n"+
                "Diplomatic reception: "+(atWar?"At war":VillageSocialRules.diplomacy(relation,own,unclaimed))+
                (unclaimed?"":" ("+relation+")")+".\n"+
                "Conversation: familiarity affects willingness to share local lore.\n"+
                "Public affairs: villagers can comment on the board's announcements.\n"+
                "Noticeboard: public economic, military and political announcements.\n"+
                "Last visited: day "+v.lastVisitDay+".\n"+
                "Village familiarity is shared by the settlement, not tracked per villager.";
            entries.add(new ChronicleSnapshotPayload.Entry("Village",title,detail,
                "Village standing",v.lastVisitDay,title,
                unclaimed?"Independent":displayKingdom(player.server,v.allegiance)));
        }
        return filteredSnapshot(player, new ChronicleSnapshotPayload("journal", "WORLD CHRONICLE",
            "Discovered reports, village standing, and your evolving regional renown.",
            entries,RenownManager.regionalSnapshots(player),RenownManager.totalRenown(player),DeedTitleManager.totalNotoriety(player)));
    }
    static void openNoticeBoard(ServerPlayer player, ServerLevel level, BlockPos pos) {
        // The board may be a few blocks from the bell, across a village grid edge.
        // Keep all its public notices attached to the same village as local villagers.
        BlockPos nearestBell = null;
        int closest = Integer.MAX_VALUE;
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++)
            for (int dy = -3; dy <= 3; dy++) {
                BlockPos nearby = pos.offset(dx, dy, dz);
                if (!level.hasChunkAt(nearby) || !level.getBlockState(nearby).is(Blocks.BELL)) continue;
                int dist = (int)nearby.distSqr(pos);
                if (dist < closest) { closest = dist; nearestBell = nearby; }
            }
        openNotices(player, level, nearestBell == null ? pos : nearestBell);
    }

    private static void openNotices(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ensureSeeded(player.server);
        State s=state(player.server);
        VillageContext ctx=villageContext(player,level,pos);
        VillageStanding v=standing(s,player,ctx.key());
        VillagePool p=identifyVillage(s,ctx.key(),pos);
        long previousVisit=v.lastVisitTick;
        visit(s,player,ctx,v);
        String allegiance=ctx.allegiance().isBlank()?"Independent":displayKingdom(player.server,ctx.allegiance());
        String diplomacy=ctx.atWar()?"At war":
            VillageSocialRules.diplomacy(ctx.standing(),ctx.own(),ctx.unclaimed());
        RenownManager.Assessment localRenown=RenownManager.regional(player,ctx.allegiance());
        String profile="Village: "+p.name+"\n"+
            "Location: X "+p.anchorX+", Z "+p.anchorZ+"\n"+
            "Allegiance: "+allegiance+"\n"+
            "Diplomacy: "+diplomacy+(ctx.unclaimed()?"":" ("+ctx.standing()+")")+"\n"+
            "Public board: open to all readers; no familiarity requirement.\n"+
            "Villagers: local knowledge and opinions on posted affairs.\n"+
            "Previously visited: "+(previousVisit<0?"No previous visit":postedTime(previousVisit));
        List<DeedTitles.Title> titles=DeedTitleManager.titlesHere(player,ctx.allegiance(),ctx.key());
        String recognized=titles.isEmpty()?"None recognized here.":String.join("\n",
            titles.stream().map(t->"  - "+t.name()+" (rank "+t.rank()+")").toList());
        // ctx.standing() also incorporates local grievances. Sentiment needs
        // the raw kingdom score to avoid mislabelling a local offense as war.
        String mine=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        int kingdomRelation=ctx.own()?100:ctx.unclaimed()?0:
            DiplomacyManager.score(player.server,mine,ctx.allegiance());
        String standingText="Sentiment toward you: "+VillageSocialRules.sentiment(v.localStanding,
                kingdomRelation,ctx.atWar(),ctx.own(),ctx.unclaimed())+"\n"+
            "Local goodwill: "+String.format(Locale.ROOT,"%+.2f",v.localStanding+
                v.goodwillFraction/(double)GoodwillRules.SCALE)+"/100 (separate from familiarity).\n"+
            "Villager familiarity: "+v.reputation+"/100 ("+VillageSocialRules.tier(v.reputation)+")\n"+
            "Titles recognized in this village:\n"+recognized+"\n"+
            "Regional renown: "+localRenown.score()+"/100 ("+localRenown.tier()+")"+
            (localRenown.title().isBlank()?"":"\nKnown as: "+localRenown.title());
        List<ChronicleSnapshotPayload.Entry> entries=new ArrayList<>();
        String label=villageLabel(s,ctx.key());
        entries.add(new ChronicleSnapshotPayload.Entry("Profile","VILLAGE INFORMATION",
            profile,"Village identity",day(player.server),label));
        entries.add(new ChronicleSnapshotPayload.Entry("Profile","YOUR STANDING HERE",
            standingText,"Village recognition",day(player.server),label));
        refreshPublicNotices(s,level,pos,ctx.key(),p);
        // Public proclamations require no personal familiarity. Preserve earlier gossip
        // posts as labelled history rather than making them today's official news.
        for(boolean current:new boolean[]{true,false})for(int i=p.posted.size()-1;i>=0;i--){
            BoardNotice n=p.posted.get(i);
            boolean featured=n.official()&&p.publicIds.contains(n.id());
            if(featured!=current)continue;
            String section=featured?"Current notice":"Historical notice";
            entries.add(new ChronicleSnapshotPayload.Entry(n.category(),n.title(),n.text(),
                section+" | "+(n.official()?"Public bulletin":"Legacy village report")+" | Posted "+postedTime(n.postedTick()),
                n.eventDay(),label,ctx.allegiance().isBlank()?"Independent":displayKingdom(player.server,ctx.allegiance())));
            if(n.official())learn(s,player,noticeNews(n),0,"Public noticeboard",n.text(),ctx.key());
        }
        String footer="Public notices • "+p.publicIds.size()+" current • Refreshed daily and when new events arrive. Important notices are recorded in your Chronicle.";
        sendChronicle(player,new ChronicleSnapshotPayload(
            "village",label,footer,entries));
    }
    private static boolean tellPlayerKingdomOpinion(State s,ServerPlayer player,
                                                     VillageContext ctx,VillageStanding v,long conversation){
        String mine=DiplomacyManager.kingdomForOwner(player.server,player.getUUID());
        if(mine.isBlank()||mine.startsWith("npc:"))return false;
        String name=DiplomacyManager.kingdomName(player.server,player.getUUID());
        if(name.isBlank())name="your kingdom";
        int holdings=ClaimEvents.countKingdomHoldings(player.server,mine);
        int companies=PatrolManager.countKingdomCompanies(player.server,mine);
        long currentDay=day(player.server);
        String title="What the village says of "+name;
        long voiceSeed=Objects.hash(ctx.key(),currentDay,name,holdings,companies)
            ^conversation*0x9E3779B97F4A7C15L;
        String line=ctx.own()
            ?VillageSocialRules.ownKingdomOpinion(name,holdings,companies,voiceSeed)
            :VillageSocialRules.standingOpinion(name,
                ctx.allegiance().startsWith("npc:")?ctx.allegiance().substring(4):"these parts",
                ctx.standing(),holdings,companies,voiceSeed);
        String trusted="The kingdom of "+name+" has "+holdings+" recorded holdings and "+
            companies+" active patrol regiments. Diplomatic standing here: "+ctx.standing()+".";
        long id=UUID.nameUUIDFromBytes((ctx.key()+":"+mine+":"+holdings+":"+
            companies+":"+ctx.standing()+":"+currentDay).getBytes(StandardCharsets.UTF_8))
            .getLeastSignificantBits()|Long.MIN_VALUE;
        News n=new News(id,currentDay,"Kingdom",name,ctx.allegiance(),"*",0,0,
            title,line,trusted,1,"player_kingdom_opinion","","","","","");
        String spoken=line;
        // Same factual opinion may be expressed differently on later visits.
        // An opinion belongs to the conversation, not the public proclamation board.
        learn(s,player,n,0,"Village opinion",spoken,ctx.key());
        say(player,"Villager: "+spoken);
        return true;
    }
    /**
     * Everyday conversation is deliberately NOT a rumor request. Neutral
     * strangers can discuss local weather, plants, creatures and belongings
     * without being entrusted with military or kingdom intelligence.
     * Actual observed activity is transient and never creates a Chronicle fact.
     */
    private static String everydayLine(State s,ServerPlayer player,ServerLevel level,
                                       BlockPos pos,String village,boolean hostile,boolean unauthorized,long seed) {
        int topic=(int)Math.floorMod(seed^(seed>>>31),100L);
        if(topic<20){
            String observed=VillageMomentTracker.recentLine(player,village,hostile,unauthorized,seed);
            if(!observed.isBlank())return observed;
            topic=68; // No witnessed event: discuss the surroundings instead.
        }
        if(topic<38){
            String inventory=VillageMomentTracker.inventoryLine(player,seed,hostile);
            if(!inventory.isBlank())return inventory;
            topic=38; // Nothing notable in the inventory: ordinary local talk.
        }
        if(topic<68){
            // Nature and village-life reports are sampled and cached once per
            // village/day from loaded terrain; no fresh world search here.
            VillagePool p=pool(s,level,pos,day(player.server));
            List<News> casual=new ArrayList<>();
            for(News n:p.lifeNews){
                String theme=n.theme();
                if(theme.startsWith("nature_")||theme.startsWith("village_weather_")
                    ||theme.startsWith("village_biome_")||theme.startsWith("village_social_")
                    ||theme.startsWith("landmark_"))casual.add(n);
            }
            if(!casual.isEmpty()){
                News n=casual.get((int)Math.floorMod(seed>>>17,casual.size()));
                return description(n,0,n.id()^seed,
                    direction(n,pos,level.dimension().location().toString()),false);
            }
        }
        if(topic<88){
            if(level.isThundering()&&level.isRainingAt(pos))
                return VillageMomentPhrases.environment("storm","",seed);
            if(level.isRainingAt(pos))
                return VillageMomentPhrases.environment("rain","",seed);
            // Don't claim clear skies or dry ground when it may be snowing.
            if(!level.isRaining()){
                float temperature=level.getBiome(pos).value().getBaseTemperature();
                if(temperature<0.2f)
                    return VillageMomentPhrases.environment("cold","",seed);
                if(temperature>1.3f)
                    return VillageMomentPhrases.environment("hot","",seed);
                if(Math.floorMod(seed>>>11,3L)==0L)
                    return VillageMomentPhrases.environment("dry","",seed);
            }
            String biome=level.getBiome(pos).unwrapKey()
                .map(key->VillageNatureLore.readable(key.location().getPath()))
                .orElse("countryside");
            return VillageMomentPhrases.environment("biome",biome,seed);
        }
        return VillageSocialRules.ambientChatter(0,0,0,false,true,seed);
    }

    private static void villagerGossip(ServerPlayer player, ServerLevel level, Villager villager, boolean ambient) {
        ensureSeeded(player.server);
        State s=state(player.server);
        BlockPos pos=villageAnchor(level,villager);
        VillageContext ctx=villageContext(player,level,pos);
        VillageStanding v=standing(s,player,ctx.key());
        visit(s,player,ctx,v);
        long today=day(player.server);
        int allowance=conversationAllowance(s,player,ctx,v,today);
        // Conversations discuss public affairs and local lore, not trusted dossier text.
        int detail=0;
        // This roll is a pure function of player, villager, village and day.
        // No per-villager saved data, entity tick, or mutable conversation counter.
        long turn=VillageSocialRules.villagerDailySeed(villager.getUUID(),
            player.getUUID(),ctx.key(),today);
        // Direct questions stay daily-stable; ambient talk changes with each
        // actual conversation and does not repeatedly reuse the first villager.
        if(ambient)turn ^= (player.server.getTickCount()/1200L)*0x9E3779B97F4A7C15L;
        // Rapport earned now affects tomorrow's daily assignment, not today's.
        if(!ambient){
            buildRapport(s,player,ctx.key(),today);
            // A boss killed in another dimension is not instantly world-famous.
            // A conversation can introduce at most one feat per kingdom/day.
            RenownManager.onVillageConversation(player,ctx.allegiance());
        }
        VillagePool publicBoard=identifyVillage(s,ctx.key(),pos);
        refreshPublicNotices(s,level,pos,ctx.key(),publicBoard);
        if((ambient||(!ctx.atWar()&&ctx.standing()>-26))
            &&Math.floorMod(turn^(turn>>>21),5L)<(ambient?1:3)){
            List<BoardNotice> current=publicBoard.posted.stream()
                .filter(n->n.official()&&publicBoard.publicIds.contains(n.id())).toList();
            if(!current.isEmpty()){
                BoardNotice notice=current.get((int)Math.floorMod(turn>>>12,current.size()));
                String line=notice.text()+" "+PublicNoticeRules.opinion(notice.category(),turn);
                learn(s,player,noticeNews(notice),0,"Village comment on public notice",notice.text(),ctx.key());
                sayVillager(player,villager,(ambient?"You overhear a villager: ":"Villager: ")+line);
                return;
            }
        }
        String reputation=DeedTitleManager.reaction(player,ctx.allegiance(),ctx.key(),ctx.standing(),ctx.atWar(),turn);
        if(!reputation.isBlank()&&Math.floorMod(turn>>>17,ambient?10L:3L)==0){
            sayVillager(player,villager,(ambient?"You overhear a villager: ":"Villager: ")+reputation);return;
        }
        RenownManager.Speech renown=reputation.isBlank()?RenownManager.villagerSpeech(player,ctx.allegiance(),
            ctx.standing(),ctx.atWar(),turn):null;
        if(renown!=null&&Math.floorMod(turn>>>19,ambient?10L:4L)==0L){
            long storyId=UUID.nameUUIDFromBytes((player.getUUID()+":"+ctx.key()+":"+renown.id())
                .getBytes(StandardCharsets.UTF_8)).getLeastSignificantBits();
            News story=new News(storyId,renown.featDay(),"Renown",player.getName().getString(),
                ctx.allegiance(),"*",pos.getX(),pos.getZ(),renown.title(),
                renown.line(),renown.line(),2,"player_renown",renown.title(),"","","","");
            learn(s,player,story,0,ambient?"Overheard villager":"Village conversation",
                renown.line(),ctx.key());
            sayVillager(player,villager,(ambient?"You overhear a villager: ":"Villager: ")+
                renown.line());
            return;
        }
        if(ambient){
            // Ambient conversations are not requests for news. Most are normal
            // village life; some are real discovered rumors. Low familiarity
            // never forces the player-centric rejection dialogue every minute.
            if(allowance>=3&&Math.floorMod(turn ^ (turn>>>25),10L)<3L){
                VillagePool ambientPool=pool(s,level,pos,today);
                List<News> reports=dailyReports(s,ambientPool,level,pos,today,ctx.key());
                int eligible=Math.min(VillageSocialRules.newsSlots(allowance),reports.size());
                if(eligible>0){
                    News n=reports.get((int)Math.floorMod(turn ^ (turn>>>32),eligible));
                    String line=description(n,0,n.id()^turn,
                        direction(n,pos,level.dimension().location().toString()),false);
                    if(lastingLore(n))learn(s,player,n,0,"Overheard villager",line,ctx.key());
                    sayVillager(player,villager,"You overhear a villager: "+line);
                    return;
                }
            }
            sayVillager(player,villager,"You overhear a villager: "+
                everydayLine(s,player,level,pos,ctx.key(),ctx.atWar()||ctx.standing()<=-26,
                    !ctx.own()&&!ctx.unclaimed()&&ctx.standing()<26,turn));
            return;
        }
        // Enemies may still remark on what they witnessed, but they don't
        // become cheerful small-talk companions merely because the player
        // clicked them. Ambient villagers can talk among themselves freely.
        if(ctx.atWar()||ctx.standing()<=-26){
            String witnessed=VillageMomentTracker.recentLine(player,ctx.key(),true,true,turn);
            String response=!witnessed.isBlank()?witnessed:
                VillageSocialRules.dismissal(0,v.reputation,ctx.standing(),
                    ctx.own(),ctx.unclaimed(),false,turn);
            sayVillager(player,villager,"Villager: "+response);
            return;
        }
        // Direct interaction means "talk to this villager", not always
        // "demand state secrets". Low familiarity still allows ordinary
        // conversations; political and military reports need real trust.
        if(allowance<3 || Math.floorMod(turn ^ (turn>>>23),10L)<4L){
            sayVillager(player,villager,"Villager: "+
                everydayLine(s,player,level,pos,ctx.key(),ctx.atWar()||ctx.standing()<=-26,
                    !ctx.own()&&!ctx.unclaimed()&&ctx.standing()<26,turn));
            return;
        }
        if(!VillageSocialRules.shouldShare(allowance,turn)){
            if(ambient)sayVillager(player,villager,"You overhear a villager: "+
                VillageSocialRules.ambientRefusal(allowance,v.reputation,ctx.standing(),
                    ctx.own(),ctx.unclaimed(),turn));
            else sayVillager(player,villager,"Villager: "+
                refusal(player,ctx,v,allowance,false,turn));
            return;
        }
        VillagePool p=pool(s,level,pos,today);
        List<News> daily=dailyReports(s,p,level,pos,today,ctx.key());
        int eligible=Math.min(VillageSocialRules.newsSlots(allowance),daily.size());
        if(eligible<=0){
            if(!ambient)sayVillager(player,villager,"Villager: "+
                refusal(player,ctx,v,allowance,true,turn));
            return;
        }
        // A given villager either consistently knows this story today or
        // consistently declines. Different villagers can know different facts.
        if(!ambient && Math.floorMod(turn ^ (turn>>>29),6L)==0L &&
                tellPlayerKingdomOpinion(s,player,ctx,v,turn))return;
        int offset=(int)Math.floorMod(turn ^ (turn>>>32),eligible);
        News selected=daily.get(offset);
        String source=ambient?"Overheard villager":"Village conversation";
        long seed=selected.id()^turn;
        String line=description(selected,detail,seed,
            direction(selected,pos,level.dimension().location().toString()),false);
        if(lastingLore(selected))learn(s,player,selected,detail,source,line,ctx.key());
        sayVillager(player,villager,(ambient?"You overhear a villager: ":"Villager: ")+line);
    }

    /** A villager's death changes village standing and, if the village belongs
     * to a kingdom, its diplomatic relationship with the killer. Event-driven. */
    @SubscribeEvent public void onVillagerKilled(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Villager villager)
            ||!(villager.level() instanceof ServerLevel level))return;
        if(TerritoryConduct.military(villager))return;
        UUID actor=EnvironmentalResponsibility.responsible(villager,event.getSource());
        if(actor==null)return;
        ServerPlayer player=level.getServer().getPlayerList().getPlayer(actor);
        if(player==null)return;
        BlockPos pos=villageAnchor(level,villager);
        State s=state(level.getServer());
        String key=villageKey(level,pos);
        String victimKingdom=ClaimEvents.villageAllegianceNear(level,pos);
        identifyVillage(s,key,pos);
        standing(s,player,key).allegiance=victimKingdom;
        s.setDirty();
        boolean personal=actor.equals(PersonalCombatDeeds.directKiller(event.getSource()));
        TerritoryConduct.crime(player,level,pos,victimKingdom,"civilian","Killed a villager",1,60,80,personal?1:0);
    }
    @SubscribeEvent public void onBell(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof ServerPlayer player)
            || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
            || !event.getItemStack().isEmpty()
            || !level.getBlockState(event.getPos()).is(Blocks.BELL)) return;
        if (NoticeBoardVillagePlacement.boardNear(level, event.getPos(), 9)) return;
        // Legacy fallback for villages without space for a noticeboard.
        openNotices(player, level, event.getPos());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    @SubscribeEvent public void onVillager(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof ServerPlayer player)
            || !(event.getTarget() instanceof Villager villager)
            || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
            || !event.getItemStack().isEmpty()) return;
        villagerGossip(player, level, villager, false);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    @SubscribeEvent public void onAmbientTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // Only scan loaded villagers near online players once a minute; never tick villagers.
        if (server.getTickCount() % 1200 != 0) return;
        long now = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)
                || now < AMBIENT_COOLDOWN.getOrDefault(player.getUUID(), 0L)
                || level.getRandom().nextInt(3) != 0) continue;
            List<Villager> nearby = level.getEntitiesOfClass(Villager.class,
                player.getBoundingBox().inflate(12.0), Villager::isAlive);
            if (nearby.isEmpty()) continue;
            ensureSeeded(server);
            villagerGossip(player, level, nearby.get(level.getRandom().nextInt(nearby.size())), true);
            AMBIENT_COOLDOWN.put(player.getUUID(), now + 3600L);
        }
        AMBIENT_COOLDOWN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }
}
