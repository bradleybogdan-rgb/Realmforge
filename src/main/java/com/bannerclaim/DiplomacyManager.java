package com.bannerclaim;

import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;

/** Server-owned diplomacy data; scoreboard teams are the membership compatibility layer. */
public final class DiplomacyManager {
    static List<String> spyKingdomTeams(MinecraftServer server) {
        return state(server).leaders.keySet().stream().filter(name->server.getScoreboard().getPlayerTeam(name)!=null).sorted().toList();
    }
    private static final String[] COLORS = {"white","gray","dark_gray","black","red","dark_red","gold","yellow","green","dark_green","aqua","dark_aqua","blue","dark_blue","light_purple","dark_purple"};
    private static final SavedData.Factory<State> FACTORY = new SavedData.Factory<>(State::new, State::load, null);
    private static State state(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "bannerclaim_diplomacy"); }
    private static final class State extends SavedData {
        final Map<String,UUID> leaders = new HashMap<>();
        final Map<String,UUID> kingdomIds = new HashMap<>();
        final Map<String,String> kingdomNames = new HashMap<>();
        // Saved player-team doctrine plans; not physical items or free recruitment.
        final Map<String,String> companyPlans = new HashMap<>();
        final Map<String,String> primary = new HashMap<>(), secondary = new HashMap<>(), personality = new HashMap<>(), heraldry = new HashMap<>();
        final Map<String,Integer> identityImpressions = new HashMap<>();
        final Map<UUID,String> membership = new HashMap<>();
        final Map<UUID,String> invites = new HashMap<>();
        final Map<String,String> relations = new HashMap<>();
        final Map<String,Integer> scores = new HashMap<>();
        final Map<String,Integer> crimeTenths = new HashMap<>();
        final Set<String> civilDisputes = new HashSet<>();
        // A negotiated peace does not erase the underlying (possibly -100) relations.
        final Map<String,Long> peaceTreaties = new HashMap<>(); // pair -> no-new-war-before game tick
        // Phase 16.3: opinion is independent of a formally declared war.
        final Set<String> declaredWars = new HashSet<>();
        final Map<String,String> warInitiators = new HashMap<>(); // pair -> realm that explicitly declared
        // Player-participating treaties use actual saved commitments, never +26 friendship.
        final Map<String,Long> playerAlliances = new HashMap<>();
        final Map<String,Long> playerPacts = new HashMap<>();
        final Map<String,String> treatyOffers = new HashMap<>();
        Map<String,String> identityMap(String group){return switch(group){case "primary"->primary;case "secondary"->secondary;case "personality"->personality;default->heraldry;};}
        static State load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
            State s = new State();
            for(Tag dispute:tag.getList("civilDisputes",Tag.TAG_STRING))s.civilDisputes.add(dispute.getAsString());
            CompoundTag fractions=tag.getCompound("crimeTenths");for(String key:fractions.getAllKeys())s.crimeTenths.put(key,Math.floorMod(fractions.getInt(key),10));
            for(String group:new String[]{"primary","secondary","personality","heraldry"}){
                CompoundTag choices=tag.getCompound("identity_"+group);
                Map<String,String> dest=s.identityMap(group);
                for(String k:choices.getAllKeys())dest.put(k,choices.getString(k));
            }
            CompoundTag impressions=tag.getCompound("identityImpressions");for(String k:impressions.getAllKeys())s.identityImpressions.put(k,impressions.getInt(k));
            CompoundTag names=tag.getCompound("kingdomNames");for(String key:names.getAllKeys())s.kingdomNames.put(key,names.getString(key));
            CompoundTag plans=tag.getCompound("companyPlans");for(String key:plans.getAllKeys())s.companyPlans.put(key,plans.getString(key));
            ListTag ids = tag.getList("kingdomIds", Tag.TAG_COMPOUND);
            for(int i=0;i<ids.size();i++){CompoundTag t=ids.getCompound(i);if(t.hasUUID("id"))s.kingdomIds.put(t.getString("team"),t.getUUID("id"));}
            ListTag list = tag.getList("leaders", Tag.TAG_COMPOUND);
            for (int i=0;i<list.size();i++) { CompoundTag t=list.getCompound(i); if(t.hasUUID("id"))s.leaders.put(t.getString("team"),t.getUUID("id")); }
            list=tag.getList("membership",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){CompoundTag t=list.getCompound(i);if(t.hasUUID("id"))s.membership.put(t.getUUID("id"),t.getString("team"));}
            list=tag.getList("invites",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){CompoundTag t=list.getCompound(i);if(t.hasUUID("id"))s.invites.put(t.getUUID("id"),t.getString("team"));}
            list=tag.getList("relations",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){CompoundTag t=list.getCompound(i);s.relations.put(t.getString("key"),t.getString("value"));}
            list=tag.getList("scores",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){CompoundTag t=list.getCompound(i);s.scores.put(t.getString("key"),t.getInt("score"));}
            list=tag.getList("peaceTreaties",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){
                CompoundTag t=list.getCompound(i);s.peaceTreaties.put(t.getString("key"),t.getLong("until"));
            }
            // Legacy migration: freeze the old score-based combat state exactly once.
            // A saved peace marker (even expired) previously suppressed automatic war.
            if(tag.contains("declaredWars",Tag.TAG_LIST)){
                for(Tag war:tag.getList("declaredWars",Tag.TAG_STRING))s.declaredWars.add(war.getAsString());
            }else{
                for(var entry:s.scores.entrySet())if(entry.getValue()<=-26
                    &&!s.peaceTreaties.containsKey(entry.getKey())
                    &&!s.civilDisputes.contains(entry.getKey()))s.declaredWars.add(entry.getKey());
            }
            CompoundTag initiators=tag.getCompound("warInitiators");
            for(String pair:initiators.getAllKeys())s.warInitiators.put(pair,initiators.getString(pair));
            CompoundTag allies=tag.getCompound("playerAlliances");
            for(String pair:allies.getAllKeys())s.playerAlliances.put(pair,allies.getLong(pair));
            CompoundTag pacts=tag.getCompound("playerPacts");
            for(String pair:pacts.getAllKeys())s.playerPacts.put(pair,pacts.getLong(pair));
            CompoundTag offers=tag.getCompound("treatyOffers");
            for(String pair:offers.getAllKeys())s.treatyOffers.put(pair,offers.getString(pair));
            return s;
        }
        @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
            for(String group:new String[]{"primary","secondary","personality","heraldry"}){
                CompoundTag values=new CompoundTag();identityMap(group).forEach(values::putString);tag.put("identity_"+group,values);
            }
            CompoundTag impressions=new CompoundTag();identityImpressions.forEach(impressions::putInt);tag.put("identityImpressions",impressions);
            ListTag disputes=new ListTag();civilDisputes.forEach(pair->disputes.add(net.minecraft.nbt.StringTag.valueOf(pair)));tag.put("civilDisputes",disputes);
            CompoundTag fractions=new CompoundTag();crimeTenths.forEach(fractions::putInt);tag.put("crimeTenths",fractions);
            CompoundTag names=new CompoundTag();kingdomNames.forEach(names::putString);tag.put("kingdomNames",names);
            CompoundTag plans=new CompoundTag();companyPlans.forEach(plans::putString);tag.put("companyPlans",plans);
            final ListTag idList = new ListTag();
            kingdomIds.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putString("team",k);t.putUUID("id",v);idList.add(t);});
            tag.put("kingdomIds",idList);
            final ListTag leaderList = new ListTag();
            leaders.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putString("team",k);t.putUUID("id",v);leaderList.add(t);});
            tag.put("leaders",leaderList);
            final ListTag membershipList = new ListTag();
            membership.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putUUID("id",k);t.putString("team",v);membershipList.add(t);});
            tag.put("membership",membershipList);
            final ListTag inviteList = new ListTag();
            invites.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putUUID("id",k);t.putString("team",v);inviteList.add(t);});
            tag.put("invites",inviteList);
            final ListTag relationList = new ListTag();
            relations.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putString("key",k);t.putString("value",v);relationList.add(t);});
            tag.put("relations",relationList);
            ListTag scoreList=new ListTag();scores.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putString("key",k);t.putInt("score",v);scoreList.add(t);});tag.put("scores",scoreList);
            ListTag peaceList=new ListTag();peaceTreaties.forEach((k,v)->{
                CompoundTag t=new CompoundTag();t.putString("key",k);t.putLong("until",v);peaceList.add(t);
            });tag.put("peaceTreaties",peaceList);
            ListTag wars=new ListTag();declaredWars.forEach(w->wars.add(net.minecraft.nbt.StringTag.valueOf(w)));
            tag.put("declaredWars",wars);
            CompoundTag initiators=new CompoundTag();warInitiators.forEach(initiators::putString);
            tag.put("warInitiators",initiators);
            CompoundTag allies=new CompoundTag();playerAlliances.forEach(allies::putLong);tag.put("playerAlliances",allies);
            CompoundTag pacts=new CompoundTag();playerPacts.forEach(pacts::putLong);tag.put("playerPacts",pacts);
            CompoundTag offers=new CompoundTag();treatyOffers.forEach(offers::putString);tag.put("treatyOffers",offers);
            return tag;
        }
    }
    static String identity(MinecraftServer server,UUID owner,String group){return identityForTeam(server,team(server,owner),group);}
    static String identityForTeam(MinecraftServer server,String team,String group){
        if(team==null||team.isBlank())return "";
        return state(server).identityMap(group).getOrDefault(team,group.equals("heraldry")?Heraldry.defaultFor(team):PlayerKingdomIdentity.pool(group)[0].id());
    }
    static int playerCost(ServerPlayer player,String category,int base){
        MinecraftServer server=player.getServer();
        if(!hasKingdom(server,player.getUUID()))return base;
        return PlayerKingdomIdentity.finalCost(
            identity(server,player.getUUID(),"primary"),identity(server,player.getUUID(),"secondary"),
            identity(server,player.getUUID(),"personality"),category,base);
    }
    static long playerRevenue(MinecraftServer server,UUID owner,long base){
        if(!hasKingdom(server,owner))return base;
        return PlayerKingdomIdentity.income(identity(server,owner,"primary"),
            identity(server,owner,"secondary"),identity(server,owner,"personality"),base);
    }
    static String heraldryForTeam(MinecraftServer server,String team){
        if(team!=null&&team.startsWith("npc:"))return Heraldry.defaultFor(team);
        return team==null||team.isBlank()?"":identityForTeam(server,team,"heraldry");
    }
    static String heraldryForDisplay(MinecraftServer server,String display){
        if(display==null||display.isBlank())return "";
        String normalized=display.startsWith("NPC Kingdom: ")?display.substring(13):display;
        State state=state(server);
        if(state.leaders.containsKey(display))return heraldryForTeam(server,display);
        if(display.startsWith("npc:"))return heraldryForTeam(server,display);
        for(String t:state.leaders.keySet())if(displayName(server,t).equalsIgnoreCase(normalized))return heraldryForTeam(server,t);
        for(NpcKingdomManager.Kingdom npc:NpcKingdomManager.state(server).kingdoms.values())
            if(npc.name.equalsIgnoreCase(normalized))return heraldryForTeam(server,npcKey(npc.name));
        return "";
    }
    private static void updateIdentityImpressions(MinecraftServer server,String team){
        if(team==null||team.isBlank())return;
        State st=state(server);
        for(NpcKingdomManager.Kingdom npc:NpcKingdomManager.state(server).kingdoms.values()){
            String target=npcKey(npc.name), pair=key(team,target);
            int next=PlayerKingdomIdentity.disposition(identityForTeam(server,team,"primary"),
                identityForTeam(server,team,"secondary"),identityForTeam(server,team,"personality"),npc);
            int old=st.identityImpressions.getOrDefault(pair,0);
            if(next!=old){st.identityImpressions.put(pair,next);changeScore(server,team,target,next-old);}
        }
        st.setDirty();
    }
    /** Stable kingdom identity independent of scoreboard name and player UUID. */
    public static UUID kingdomId(MinecraftServer server, String scoreboardTeam) {
        if(scoreboardTeam == null || scoreboardTeam.isEmpty() || server.getScoreboard().getPlayerTeam(scoreboardTeam)==null)return null;
        State s=state(server);
        UUID id=s.kingdomIds.get(scoreboardTeam);
        if(id==null){id=UUID.randomUUID();s.kingdomIds.put(scoreboardTeam,id);s.setDirty();}
        return id;
    }
    public static UUID kingdomId(MinecraftServer server, UUID playerId) {
        return kingdomId(server,team(server,playerId));
    }
    public static boolean hasKingdom(MinecraftServer server, UUID id) { return !team(server,id).isEmpty(); }
    public static boolean sameKingdom(MinecraftServer server, UUID a, UUID b) {
        if (a == null || b == null) return false;
        String ta = team(server,a); return !ta.isEmpty() && ta.equals(team(server,b));
    }
    public static boolean ownsHolding(MinecraftServer server, UUID player, UUID owner) {
        return player.equals(owner) || sameKingdom(server,player,owner);
    }
    public static String kingdomName(MinecraftServer server, UUID owner) {
        String id = team(server,owner);
        PlayerTeam t = id.isEmpty()?null:server.getScoreboard().getPlayerTeam(id);
        return t == null ? "" : t.getDisplayName().getString();
    }
    static String team(MinecraftServer server, UUID id) { return state(server).membership.getOrDefault(id, ""); }
    static String displayName(MinecraftServer server,String key){
        if(key==null||key.isBlank())return "Independent";
        if(server==null)return key;
        State saved=state(server);String previous=saved.kingdomNames.get(key);
        String name=KingdomNames.playerName(id->{
            PlayerTeam team=server.getScoreboard().getPlayerTeam(id);
            return team==null?null:team.getDisplayName().getString();
        },key,saved.kingdomNames);
        if(name!=null){
            if(!name.equals(previous))saved.setDirty();
            return name;
        }
        if(key.startsWith("npc:")){
            var npc=NpcKingdomManager.state(server).kingdoms.get(key.substring(4).toLowerCase(Locale.ROOT));
            return npc==null?key.substring(4):npc.name;
        }
        return key.matches("bc_[0-9a-fA-F]{12}")?"Former kingdom":key;
    }
    static String presentText(MinecraftServer server,String text){return KingdomNames.rewrite(text,key->displayName(server,key));}
    static List<String> presentLines(MinecraftServer server,List<String> lines){return lines.stream().map(line->presentText(server,line)).toList();}
    private static String key(String a,String b) {return a.compareTo(b)<0?a+"|"+b:b+"|"+a;}
    private static int clamp(int n){return Math.max(-100,Math.min(100,n));}
    private static String status(int n){return n<=-26?"HOSTILE":n>=26?"ALLY":"NEUTRAL";}
    private static String npcKey(String npc){return "npc:"+npc.toLowerCase(Locale.ROOT);}
    public static int score(MinecraftServer server,String first,String second){
        State s=state(server);String k=key(first,second);
        if(s.scores.containsKey(k))return s.scores.get(k);
        // Preserve existing scoreboard alliance/hostility settings when migrating worlds.
        return switch(s.relations.getOrDefault(k,"NEUTRAL")){case "ALLY"->26;case "HOSTILE"->-26;default->0;};
    }
    /** Explicit treaty status overrides hostility without modifying historical relations. */
    public static boolean hasPeaceTreaty(MinecraftServer server,String first,String second){
        return truceRemaining(server,first,second)>0;
    }
    public static long truceRemaining(MinecraftServer server,String first,String second){
        long until=state(server).peaceTreaties.getOrDefault(key(first,second),0L);
        long now=first.startsWith("npc:")&&second.startsWith("npc:")
            ?NpcKingdomManager.simulationNow(server):server.overworld().getGameTime();
        return Math.max(0L,until-now);
    }
    public static void makePeace(MinecraftServer server,String first,String second,long truceTicks){
        if(first.equals(second))return;
        boolean wasAtWar=isAtWar(server,first,second);
        State s=state(server);s.declaredWars.remove(key(first,second));s.warInitiators.remove(key(first,second));s.peaceTreaties.put(key(first,second),
            (first.startsWith("npc:")&&second.startsWith("npc:")
                ?NpcKingdomManager.simulationNow(server):server.overworld().getGameTime())
                +Math.max(0L,truceTicks));s.setDirty();
        syncHywRelations(server,first,second,score(server,first,second));
        if(wasAtWar && truceTicks>0) WorldChronicle.diplomacy(server,first,second,false);
    }
    /** Only an explicit declaration can break a treaty; ordinary hostility does not. */
    public static boolean declareWar(MinecraftServer server,String first,String second,boolean adminOverride){
        if(first.equals(second))return false;
        // A subject cannot declare an ordinary war on its own liege. A later
        // independence-war transaction will have a distinct validated path.
        if(NpcKingdomManager.feudalLinked(server,first,second))return false;
        if(!adminOverride&&(truceRemaining(server,first,second)>0
            ||hasFormalAlliance(server,first,second)||hasNonAggressionPact(server,first,second)))return false;
        boolean wasAtWar=isAtWar(server,first,second);
        State s=state(server);s.peaceTreaties.remove(key(first,second));s.civilDisputes.remove(key(first,second));
        s.declaredWars.add(key(first,second));
        if(!wasAtWar)s.warInitiators.put(key(first,second),first);
        // An explicit administrative betrayal ends personal treaty protections.
        s.playerAlliances.remove(key(first,second));s.playerPacts.remove(key(first,second));s.setDirty();
        setScore(server,first,second,Math.min(-26,score(server,first,second)));
        if(!wasAtWar) WorldChronicle.diplomacy(server,first,second,true);
        return true;
    }
    public static boolean isAtWar(MinecraftServer server,String first,String second){
        return first!=null&&second!=null&&!first.equals(second)
            &&state(server).declaredWars.contains(key(first,second));
    }
    static boolean initiatedWar(MinecraftServer server,String aggressor,String victim){
        if(aggressor==null||victim==null)return false;
        State s=state(server);
        return s.declaredWars.contains(key(aggressor,victim))&&
            aggressor.equals(s.warInitiators.get(key(aggressor,victim)));
    }
    private static long treatyClock(MinecraftServer server,String a,String b){
        return a.startsWith("npc:")&&b.startsWith("npc:")
            ?NpcKingdomManager.simulationNow(server):server.overworld().getGameTime();
    }
    /** A real signed alliance, independent of diplomatic opinion. NPC-only treaties
     * remain owned by the NPC treaty economy; player treaties are persisted here. */
    public static boolean hasFormalAlliance(MinecraftServer server,String a,String b){
        if(a==null||b==null||a.equals(b)||a.isBlank()||b.isBlank())return false;
        // A declared war takes precedence even if an old NPC treaty awaits its next expiration review.
        if(state(server).declaredWars.contains(key(a,b)))return false;
        if(state(server).playerAlliances.getOrDefault(key(a,b),0L)>treatyClock(server,a,b))return true;
        if(a.startsWith("npc:")&&b.startsWith("npc:")){
            NpcKingdomManager.ForeignTreaty t=NpcKingdomManager.state(server).foreignTreaties.get(
                key(a.substring(4),b.substring(4)));
            return t!=null&&t.kind==NpcKingdomManager.TreatyKind.DEFENSIVE_ALLIANCE
                &&t.until>NpcKingdomManager.simulationNow(server);
        }
        return false;
    }
    public static boolean hasNonAggressionPact(MinecraftServer server,String a,String b){
        if(a==null||b==null||a.equals(b)||a.isBlank()||b.isBlank())return false;
        return state(server).playerPacts.getOrDefault(key(a,b),0L)>treatyClock(server,a,b);
    }
    /** The NPC grand-strategy war check tracks NPC rivals. Recovery must also
     * recognize wars against player kingdoms, without changing NPC targeting. */
    /** Player kingdoms that have real registered leaders; for NPC treaty obligations. */
    static Set<String> activePlayerKingdomKeys(MinecraftServer server){
        return new HashSet<>(state(server).leaders.keySet());
    }
    public static boolean npcAtWarWithPlayerKingdom(MinecraftServer server,String npcName){
        String npc=npcKey(npcName);
        for(String playerKingdom:state(server).leaders.keySet())
            if(isAtWar(server,npc,playerKingdom))return true;
        return false;
    }
    public static void setScore(MinecraftServer server,String first,String second,int amount){
        if(first.equals(second))return;
        State s=state(server);int n=clamp(amount);String k=key(first,second);
        if(n>-26)s.civilDisputes.remove(k);
        int previous=score(server,first,second);
        s.scores.put(k,n);s.relations.put(k,status(n));s.setDirty();
        // Keep legacy NPC relationship data in step for existing NPC AI logic.
        NpcKingdomManager.State ns=NpcKingdomManager.state(server);
        NpcKingdomManager.Kingdom a=ns.kingdoms.get(first.startsWith("npc:")?first.substring(4):first);
        NpcKingdomManager.Kingdom b=ns.kingdoms.get(second.startsWith("npc:")?second.substring(4):second);
        String aKey=first.startsWith("npc:")?first.substring(4):first;
        String bKey=second.startsWith("npc:")?second.substring(4):second;
        if(a!=null){
            a.relations.put(bKey,n);
            if(previous!=n)a.recentRelationChanges.merge(bKey,n-previous,Integer::sum);
        }
        if(b!=null){
            b.relations.put(aKey,n);
            if(previous!=n)b.recentRelationChanges.merge(aKey,n-previous,Integer::sum);
        }
        if(a!=null||b!=null)ns.setDirty();
        syncHywRelations(server,first,second,n);
    }
    /** A company owner can be a player UUID or the deterministic NPC holding owner. */
    /** Resolve an explicitly tagged kingdom UUID for any custom mob, even
     * without a player owner or a HYW-specific commander class. */
    static String playerKingdomForId(MinecraftServer server,UUID kingdomId){
        if(kingdomId==null)return "";
        for(var entry:state(server).kingdomIds.entrySet())
            if(kingdomId.equals(entry.getValue())
                &&server.getScoreboard().getPlayerTeam(entry.getKey())!=null)
                return entry.getKey();
        return "";
    }
    public static String kingdomForOwner(MinecraftServer server,UUID owner){
        if(owner==null)return "";
        String playerTeam=team(server,owner);
        if(!playerTeam.isEmpty())return playerTeam;
        for(var entry:NpcKingdomManager.state(server).kingdoms.entrySet())
            if(ClaimEvents.npcOwnerId(entry.getValue().name).equals(owner)
                || entry.getValue().kingdomId.equals(owner))return "npc:"+entry.getKey();
        return "";
    }
    /** Social identity includes unaffiliated players. This does NOT change the
     * military owner/kingdom resolution used by patrol combat and targeting. */
    static String socialIdentity(MinecraftServer server,UUID owner){
        if(owner==null)return "";
        String kingdom=kingdomForOwner(server,owner);
        return kingdom.isEmpty()?"player:"+owner:kingdom;
    }
    static boolean isKingdomLeader(MinecraftServer server,UUID player){return state(server).leaders.containsValue(player);}
    /** Grievances alter diplomatic scores without bypassing the strategic
     * declaration AI. A new hostile score alone must not start a war. */
    static void recordGrievance(MinecraftServer server,String source,String target,int delta){
        if(source==null||target==null||source.isBlank()||target.isBlank()
            ||source.equals(target)||delta>=0)return;
        // Opinion cannot create a war; real hostile acts still lower relations.
        changeScore(server,source,target,delta);
    }
    /** One verified hostile act, charged to the player's kingdom or solo identity. */
    static void recordHostileAction(MinecraftServer server,UUID actor,String victimKingdom,int penalty){
        if(actor==null||victimKingdom==null||victimKingdom.isBlank()||penalty>=0)return;
        String source=socialIdentity(server,actor);
        if(!source.isBlank()&&!source.equals(victimKingdom))
            recordGrievance(server,source,victimKingdom,penalty);
    }
    /** Local crimes accumulate exactly without turning a threshold crossing into a declaration of war. */
    static int recordCrime(MinecraftServer server,UUID actor,String victim,long tenths){
        if(victim==null||victim.isBlank()||tenths<=0)return 0;
        String own=socialIdentity(server,actor);if(own.equals(victim))return 0;
        State s=state(server);String pair=key(own,victim);long total=s.crimeTenths.getOrDefault(pair,0)+tenths;
        int points=ConductRules.whole(total);s.crimeTenths.put(pair,(int)(total%10));
        int before=score(server,own,victim);
        if(points>0){
            if(!isAtWar(server,own,victim)&&(long)before-points<=-26)s.civilDisputes.add(pair);
            setScore(server,own,victim,(int)Math.max(-100,(long)before-points));
        }
        s.setDirty();return score(server,own,victim)-before;
    }
    /** A destroyed enemy company hurts relations more when fought close to its
     * own holdings. The loss is charged once per company, never per soldier. */
    static int companyLossPenalty(NpcKingdomManager.Kingdom victim,String dimension,int x,int z){
        if(victim==null)return -5;
        for(NpcKingdomManager.Territory holding:victim.territories){
            if(!holding.dimension.equals(dimension))continue;
            long dx=(long)holding.x-x,dz=(long)holding.z-z;
            if(dx*dx+dz*dz<=256L*256L)return -10;
        }
        return -5;
    }
    /** Founding a claim near a rival's holding generates one border grievance,
     * never a penalty for every block placed. No world/chunk scan is required. */
    static void recordBorderClaim(MinecraftServer server,UUID actor,String dimension,int x,int z){
        String source=socialIdentity(server,actor);
        if(source.isBlank())return;
        for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values()){
            String target="npc:"+kingdom.name.toLowerCase(Locale.ROOT);
            if(source.equals(target))continue;
            long nearest=Long.MAX_VALUE;
            for(NpcKingdomManager.Territory holding:kingdom.territories){
                if(!holding.dimension.equals(dimension))continue;
                long dx=(long)holding.x-x,dz=(long)holding.z-z;
                nearest=Math.min(nearest,dx*dx+dz*dz);
            }
            int penalty=nearest<=256L*256L?-10:
                nearest<=512L*512L?-6:nearest<=1024L*1024L?-3:0;
            if(penalty!=0)recordGrievance(server,source,target,penalty);
        }
    }
    public static boolean hostileOwners(MinecraftServer server,UUID first,UUID second){
        if(first==null||second==null||first.equals(second))return false;
        String a=kingdomForOwner(server,first),b=kingdomForOwner(server,second);
        return !a.isEmpty()&&!b.isEmpty()&&!a.equals(b)
            &&!NpcKingdomManager.feudalLinked(server,a,b)&&isAtWar(server,a,b);
    }
    public static boolean alliedOwners(MinecraftServer server,UUID first,UUID second){
        if(first==null||second==null)return false;
        if(first.equals(second))return true;
        String a=kingdomForOwner(server,first),b=kingdomForOwner(server,second);
        return !a.isEmpty()&&a.equals(b)||(!a.isEmpty()&&!b.isEmpty()
            &&(hasFormalAlliance(server,a,b)||NpcKingdomManager.feudalLinked(server,a,b)));
    }
    private static java.util.List<UUID> hywOwners(MinecraftServer server,String kingdom){
        java.util.List<UUID> result=new java.util.ArrayList<>();
        if(kingdom.startsWith("npc:")){
            var npc=NpcKingdomManager.state(server).kingdoms.get(kingdom.substring(4));
            if(npc!=null){result.add(ClaimEvents.npcOwnerId(npc.name));result.add(npc.kingdomId);}
        }else{
            state(server).membership.forEach((player,team)->{if(team.equals(kingdom))result.add(player);});
        }
        return result;
    }
    private static boolean hywRelationUnavailableLogged=false;
    /** HYW's own relationship-aware targeting consumes owner-to-owner relationships. */
    private static void syncHywRelations(MinecraftServer server,String a,String b,int score){
        try{
            Class<?> system=Class.forName("ydmsama.hundred_years_war.main.utils.RelationSystem");
            @SuppressWarnings({"rawtypes","unchecked"})
            Class<? extends Enum> kind=(Class<? extends Enum>)Class.forName("ydmsama.hundred_years_war.main.utils.RelationSystem$RelationType").asSubclass(Enum.class);
            @SuppressWarnings({"rawtypes","unchecked"}) Object relation=Enum.valueOf(kind,NpcKingdomManager.feudalLinked(server,a,b)
                ||hasFormalAlliance(server,a,b)?"FRIENDLY":isAtWar(server,a,b)?"HOSTILE":"NEUTRAL");
            var setter=system.getMethod("setRelation",UUID.class,UUID.class,kind);
            for(UUID x:hywOwners(server,a))for(UUID y:hywOwners(server,b))if(!x.equals(y)){
                setter.invoke(null,x,y,relation);setter.invoke(null,y,x,relation);
            }
        }catch(ReflectiveOperationException | LinkageError error){
            // Headless CI intentionally omits the optional HYW jar. Avoid
            // flooding server logs once per pair per minute when it is absent.
            if(!hywRelationUnavailableLogged){
                System.err.println("[Realmforge] HYW relation synchronization unavailable: "+error);
                hywRelationUnavailableLogged=true;
            }
        }
    }
    public static void refreshHywRelations(MinecraftServer server){
        State s=state(server);
        s.scores.forEach((pair,value)->{
            int separator=pair.indexOf('|');
            if(separator>0)syncHywRelations(server,pair.substring(0,separator),pair.substring(separator+1),value);
        });
    }
    /** Feudal submission, inheritance and autonomy are rare *structural*
     * changes. Refresh all current NPC pairs immediately, including pairs
     * with no prior stored opinion, rather than waiting for the minute timer.
     * This keeps native HYW target/friendly metadata current across rebellion. */
    static void refreshFeudalRelations(MinecraftServer server){
        var realms=new java.util.ArrayList<>(NpcKingdomManager.state(server).kingdoms.values());
        for(int i=0;i<realms.size();i++)for(int j=i+1;j<realms.size();j++){
            String a="npc:"+realms.get(i).name.toLowerCase(Locale.ROOT);
            String b="npc:"+realms.get(j).name.toLowerCase(Locale.ROOT);
            syncHywRelations(server,a,b,score(server,a,b));
        }
    }
    public static void changeScore(MinecraftServer server,String first,String second,int delta){setScore(server,first,second,score(server,first,second)+delta);}
    public static String kingdomStatus(MinecraftServer server,String a,String b){
        int value=score(server,a,b);
        return NpcKingdomManager.feudalLinked(server,a,b)
            ||hasFormalAlliance(server,a,b)?"ALLY":isAtWar(server,a,b)?"HOSTILE":
            hasNonAggressionPact(server,a,b)||truceRemaining(server,a,b)>0?"PACT":"NEUTRAL";
    }
    public static String relation(MinecraftServer server, UUID first, UUID second) {
        if (first == null || second == null) return "NEUTRAL";
        if (first.equals(second)) return "ALLY";
        String a=kingdomForOwner(server,first), b=kingdomForOwner(server,second);
        if(a.isEmpty() || b.isEmpty())return "NEUTRAL";
        if(a.equals(b))return "ALLY";
        return kingdomStatus(server,a,b);
    }
    public static boolean allied(MinecraftServer server, UUID player, UUID owner) {return alliedOwners(server,player,owner);}
    /** Actual damage may come from a recruited mob, a native HYW soldier,
     * a tamed animal or an owned modded follower. Resolve all through the same
     * ownership path used by real AI target acquisition. */
    private static UUID owner(Entity entity) {
        return MobUnitBridge.affiliation(entity);
    }
    // Reapply saved relations after server startup / HYW data reload and when
    // kingdom membership changes. Once per minute is sufficient for recovery;
    // setScore synchronizes immediately on diplomatic actions.
    @SubscribeEvent public void onDiplomacyTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        if(event.getServer().getTickCount()%1200==0){
            for(String faction:List.copyOf(state(event.getServer()).leaders.keySet()))updateIdentityImpressions(event.getServer(),faction);
            refreshHywRelations(event.getServer());
        }
    }
    @SubscribeEvent public void onDamage(LivingIncomingDamageEvent event) {
        Entity attacker=event.getSource().getEntity();
        if(attacker==null && event.getSource().getDirectEntity()!=null)attacker=event.getSource().getDirectEntity();
        if(attacker==null || event.getEntity().level().isClientSide())return;
        MinecraftServer server=event.getEntity().getServer();
        // A single kingdom-level rule covers ANY registered mob type:
        // enlisted monsters, native HYW soldiers, NPC garrisons, custom
        // kingdom-ID-tagged entities, tames, summoned followers and projectiles
        // whose source resolves to an owner. Only actual declared enemies can
        // harm a different kingdom's members; neutral and allied are protected.
        if(server!=null && KingdomMobAllegiance.affiliated(server,attacker)
            && KingdomMobAllegiance.affiliated(server,event.getEntity())
            && !KingdomMobAllegiance.hostile(server,attacker,event.getEntity())){
            event.setCanceled(true);
            // An army that was already aiming at a former enemy must release
            // its target when a peace or feudal alliance takes effect. This
            // covers native mod soldiers and tames outside regiment updates.
            if(attacker instanceof net.minecraft.world.entity.Mob mob
                &&mob.getTarget()==event.getEntity())mob.setTarget(null);
        }
    }
    @SubscribeEvent public void onCommands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("kingdomrelation").requires(source->source.hasPermission(2))
            .then(Commands.literal("set")
                .then(Commands.argument("first",StringArgumentType.word())
                    .then(Commands.argument("second",StringArgumentType.word())
                        .then(Commands.argument("score",IntegerArgumentType.integer(-100,100))
                            .executes(c->{String a=StringArgumentType.getString(c,"first"),b=StringArgumentType.getString(c,"second");
                                int v=IntegerArgumentType.getInteger(c,"score");setScore(c.getSource().getServer(),a,b,v);
                                c.getSource().sendSuccess(()->Component.literal("Relations "+a+" / "+b+" = "+v),false);return 1;})))))
            .then(Commands.literal("add")
                .then(Commands.argument("first",StringArgumentType.word())
                    .then(Commands.argument("second",StringArgumentType.word())
                        .then(Commands.argument("delta",IntegerArgumentType.integer(-200,200))
                            .executes(c->{String a=StringArgumentType.getString(c,"first"),b=StringArgumentType.getString(c,"second");
                                changeScore(c.getSource().getServer(),a,b,IntegerArgumentType.getInteger(c,"delta"));
                                int v=score(c.getSource().getServer(),a,b);
                                c.getSource().sendSuccess(()->Component.literal("Relations "+a+" / "+b+" = "+v),false);return 1;}))))));
    }
    private static void cmd(MinecraftServer server,String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withPermission(4),command);
    }
    private static void notify(ServerPlayer p,String msg) {p.sendSystemMessage(Component.literal(msg));}
    /** Save one complete versioned studio recipe, never arbitrary paths or
     * client-supplied kingdom IDs. Existing worlds keep legacy IDs unchanged. */
    public static boolean saveHeraldryStudio(ServerPlayer player,String encoded){
        HeraldryStudioRecipe.Recipe recipe=HeraldryStudioRecipe.decode(encoded);
        if(recipe==null){notify(player,"The heraldry design is invalid or too large.");return false;}
        if(!HeraldryStudioRecipe.approvedDesign(recipe)){notify(player,"Replace legacy heraldry layers with premium artwork before applying.");return false;}
        MinecraftServer server=player.getServer();State s=state(server);
        String mine=team(server,player.getUUID());
        if(mine.isBlank()||!player.getUUID().equals(s.leaders.get(mine))){
            notify(player,"Only the kingdom leader can apply a royal standard.");return false;
        }
        s.heraldry.put(mine,encoded);
        s.setDirty();
        PacketDistributor.sendToPlayer(player,snapshotForWeb(player));
        notify(player,"Your kingdom's layered heraldry has been saved.");
        return true;
    }
    public static void act(ServerPlayer player, DiplomacyActionPayload payload) {
        MinecraftServer server=player.getServer(); State s=state(server);
        String action=payload.action(), value=payload.value().trim();
        String mine=team(server,player.getUUID());
        boolean leader=!mine.isEmpty() && player.getUUID().equals(s.leaders.get(mine));
        switch(action) {
            case "create" -> {
                if(!mine.isEmpty()){notify(player,"Leave your current kingdom first.");break;}
                if(!value.matches("[A-Za-z0-9_]{3,24}")){notify(player,"Kingdom name: 3-24 letters, numbers or underscores.");break;}
                String id="bc_"+player.getUUID().toString().replace("-","").substring(0,12);
                if(server.getScoreboard().getPlayerTeam(id)!=null){notify(player,"Kingdom already exists.");break;}
                PlayerTeam created = server.getScoreboard().addPlayerTeam(id);
                if (created == null) { notify(player,"Could not create scoreboard team."); break; }
                created.setDisplayName(Component.literal(value));
                s.kingdomNames.put(id,value);
                created.setColor(ChatFormatting.WHITE);
                server.getScoreboard().addPlayerToTeam(player.getScoreboardName(), created);
                s.leaders.put(id,player.getUUID());s.membership.put(player.getUUID(),id);
                s.kingdomIds.put(id,UUID.randomUUID());
                s.primary.put(id,PlayerKingdomIdentity.PRIMARY[0].id());s.secondary.put(id,PlayerKingdomIdentity.SECONDARY[0].id());
                s.personality.put(id,PlayerKingdomIdentity.PERSONALITY[0].id());s.heraldry.put(id,Heraldry.defaultFor(id));
                updateIdentityImpressions(server,id);
                notify(player,"Created kingdom "+value+".");
            }
            case "primary", "secondary", "personality" -> {
                if(!leader)break;
                boolean valid=false;
                for(var choice:PlayerKingdomIdentity.pool(action))if(choice.id().equals(value)){valid=true;break;}
                if(!valid)break;
                // No repeated diplomatic windfall: impressions replace their own prior contribution.
                s.identityMap(action).put(mine,value);
                updateIdentityImpressions(server,mine);
                notify(player,"Kingdom "+action+" is now "+PlayerKingdomIdentity.name(action,value)+".");
            }
            case "heraldry" -> {
                if(!leader||!Heraldry.valid(value))break;
                s.heraldry.put(mine,value);
                notify(player,"The kingdom has adopted the "+Heraldry.name(value)+" sigil.");
            }
            case "color" -> {
                if(!leader || !Arrays.asList(COLORS).contains(value))break;
                PlayerTeam existing = server.getScoreboard().getPlayerTeam(mine);
                ChatFormatting format = ChatFormatting.getByName(value);
                if (existing != null && format != null) existing.setColor(format);
            }
            case "rename" -> {
                if(!leader){notify(player,"Only your kingdom leader may rename the kingdom.");break;}
                if(!value.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{2,31}")){
                    notify(player,"Kingdom name must be 3-32 letters, numbers, spaces, underscores, apostrophes or hyphens.");break;
                }
                PlayerTeam existing=server.getScoreboard().getPlayerTeam(mine);
                if(existing==null)break;
                existing.setDisplayName(Component.literal(value));s.kingdomNames.put(mine,value);
                notify(player,"Your kingdom is now named "+value+".");
            }
            case "invite" -> {
                if(!leader || !value.matches("[A-Za-z0-9_]{3,16}"))break;
                ServerPlayer target=server.getPlayerList().getPlayerByName(value);
                if(target==null){notify(player,"Player must be online to invite.");break;}
                if(!team(server,target.getUUID()).isEmpty()){notify(player,"Player is already in a kingdom.");break;}
                s.invites.put(target.getUUID(),mine);
                notify(target,"You were invited to "+server.getScoreboard().getPlayerTeam(mine).getDisplayName().getString()+". Open Kingdom Ledger > Diplomacy to accept.");
                notify(player,"Invitation sent to "+value+".");
            }
            case "accept" -> {
                if(!mine.isEmpty())break;
                String invited=s.invites.remove(player.getUUID());
                if(invited==null || !s.leaders.containsKey(invited) || server.getScoreboard().getPlayerTeam(invited)==null)break;
                server.getScoreboard().addPlayerToTeam(player.getScoreboardName(), server.getScoreboard().getPlayerTeam(invited));
                s.membership.put(player.getUUID(),invited);
            }
            case "decline" -> s.invites.remove(player.getUUID());
            case "leave" -> {
                if(mine.isEmpty())break;
                if(leader){notify(player,"Leaders cannot leave while leading a kingdom.");break;}
                if(ClaimEvents.playerHasHoldings(server,player.getUUID())){notify(player,"You founded Holdings. Claim ownership migration is required before leaving this kingdom.");break;}
                server.getScoreboard().removePlayerFromTeam(player.getScoreboardName());
                s.membership.remove(player.getUUID());
            }
            case "disband" -> {
                if (!leader) { notify(player, "Only the kingdom leader can disband the kingdom."); break; }
                if (ClaimEvents.kingdomHasHoldings(server, player.getUUID())) { notify(player, "Remove or transfer your kingdom holdings before disbanding."); break; }
                PlayerTeam existing = server.getScoreboard().getPlayerTeam(mine);
                displayName(server,mine);
                if (existing != null) {
                    for (String name : new ArrayList<>(existing.getPlayers())) {
                        server.getScoreboard().removePlayerFromTeam(name);
                    }
                    server.getScoreboard().removePlayerTeam(existing);
                }
                s.membership.entrySet().removeIf(entry -> mine.equals(entry.getValue()));
                s.invites.entrySet().removeIf(entry -> mine.equals(entry.getValue()));
                s.scores.keySet().removeIf(k -> k.startsWith(mine+"|") || k.endsWith("|"+mine));
                s.relations.keySet().removeIf(k -> k.startsWith(mine+"|") || k.endsWith("|"+mine)
                    || k.startsWith("request:"+mine+":") || k.endsWith(":"+mine));
                // Doctrine plans belong to the dissolved realm, not to future kingdoms
                // that happen to reuse this player's deterministic scoreboard team ID.
                s.companyPlans.keySet().removeIf(key -> key.startsWith(mine+"|"));
                s.declaredWars.removeIf(k->k.startsWith(mine+"|")||k.endsWith("|"+mine));
                s.playerAlliances.keySet().removeIf(k->k.startsWith(mine+"|")||k.endsWith("|"+mine));
                s.playerPacts.keySet().removeIf(k->k.startsWith(mine+"|")||k.endsWith("|"+mine));
                s.treatyOffers.keySet().removeIf(k->k.startsWith(mine+"|")||k.endsWith("|"+mine));
                s.leaders.remove(mine);
                s.kingdomIds.remove(mine);
                s.primary.remove(mine);s.secondary.remove(mine);s.personality.remove(mine);s.heraldry.remove(mine);
                s.identityImpressions.keySet().removeIf(k->k.startsWith(mine+"|")||k.endsWith("|"+mine));
                notify(player, "Your kingdom has been disbanded.");
            }
            case "kick" -> {
                if(!leader || !value.matches("[A-Za-z0-9_]{3,16}"))break;
                ServerPlayer target=server.getPlayerList().getPlayerByName(value);
                if(target==null || target.getUUID().equals(player.getUUID()) || !mine.equals(team(server,target.getUUID())))break;
                server.getScoreboard().removePlayerFromTeam(target.getScoreboardName());s.membership.remove(target.getUUID());
            }
            case "war", "peace", "tribute", "alliance", "pact", "end_treaty" -> {
                if(!leader){notify(player,"Only your kingdom leader can negotiate.");break;}
                // NPC kingdom identifiers are namespaced (npc:kingdomId).
                // Never split on the first colon: that truncates every NPC target
                // to "npc" and silently rejects War, Peace and Tribute.
                String other=value;
                int points=1;
                if(action.equals("tribute")){
                    int separator=value.lastIndexOf(':');
                    if(separator<0){notify(player,"Invalid tribute request.");break;}
                    other=value.substring(0,separator);
                    try{points=Integer.parseInt(value.substring(separator+1));}
                    catch(NumberFormatException e){notify(player,"Invalid tribute amount.");break;}
                }
                boolean npc=other.startsWith("npc:");
                if(other.equals(mine) || (!npc && !s.leaders.containsKey(other)) ||
                    (npc && !NpcKingdomManager.state(server).kingdoms.containsKey(other.substring(4)))){
                    notify(player,"Target kingdom not found: "+other);break;
                }
                if(action.equals("war")){
                    if(!declareWar(server,mine,other,true)){notify(player,"Could not declare war.");break;}
                    setScore(server,mine,other,-100);notify(player,"War declared. Relations: -100.");
                } else if(action.equals("peace")){
                    if(!isAtWar(server,mine,other)){notify(player,"These kingdoms are not at war.");break;}
                    String pair=key(mine,other);
                    if(npc){
                        NpcKingdomManager.Kingdom court=NpcKingdomManager.state(server).kingdoms.get(other.substring(4));
                        if(court==null){notify(player,"No court is available to negotiate peace.");break;}
                        int army=court.patrols.stream().mapToInt(p->Math.max(0,p.strength)).sum();
                        if(court.warWeariness<25&&court.treasury>=300&&army>=10){
                            notify(player,"Peace declined: the rival court still expects a sustainable campaign.");
                            break;
                        }
                    }else{
                        UUID otherLeader=s.leaders.get(other);
                        ServerPlayer counterpart=otherLeader==null?null:server.getPlayerList().getPlayer(otherLeader);
                        if(counterpart==null){notify(player,"The other leader must be online to approve peace.");break;}
                        if(!(other+"|PEACE").equals(s.treatyOffers.get(pair))){
                            s.treatyOffers.put(pair,mine+"|PEACE");s.setDirty();
                            notify(counterpart,displayName(server,mine)+" proposes peace. Select Peace in Diplomacy to accept.");
                            notify(player,"Peace proposal sent to the other kingdom's leader.");break;
                        }
                    }
                    makePeace(server,mine,other,72000L);
                    s.treatyOffers.remove(pair);
                    notify(player,"Peace agreed. One-hour truce; old relations remain unchanged.");
                } else if(action.equals("fund")){
                    // Player parity: fund an NPC court with actual carried emeralds.
                    // No goodwill is conjured, and no war is declared by the donation.
                    if(!npc){notify(player,"War funding currently requires an NPC court recipient.");break;}
                    NpcKingdomManager.Kingdom recipient=NpcKingdomManager.state(server).kingdoms.get(other.substring(4));
                    if(recipient==null||recipient.territories.isEmpty()){
                        notify(player,"That court cannot receive military funding.");break;
                    }
                    int amount=playerCost(player,"treaty",300);
                    if(amount<=0||ClaimEvents.countEmeralds(player)<amount){
                        notify(player,"Requires "+Math.max(1,amount)+" emeralds.");break;
                    }
                    // Make the funded amount equal to the actual payment to avoid
                    // economy-minting discounts or conversions.
                    if(recipient.treasury>1_000_000-amount){
                        notify(player,"That kingdom's treasury is full.");break;
                    }
                    ClaimEvents.consumeEmeralds(player,amount);
                    recipient.treasury=KingdomSimulationDebugger.emeraldChange(recipient,
                        recipient.treasury+amount,"PLAYER_FUNDED_NPC_TREASURY");
                    NpcKingdomManager.state(server).setDirty();
                    notify(player,"Funded "+displayName(server,other)+" with "+amount+
                        " emeralds. Its court retains control of war declarations and spending.");
                    KingdomSimulationDebugger.note(server,"PLAYER_MILITARY_FUNDING",
                        "patron="+mine+" recipient="+other+" emeralds="+amount);
                } else if(action.equals("alliance")||action.equals("pact")){
                    offerTreaty(player,mine,other,action.equals("alliance"));
                } else if(action.equals("end_treaty")){
                    String pair=key(mine,other);
                    if(s.playerAlliances.remove(pair)!=null||s.playerPacts.remove(pair)!=null){
                        changeScore(server,mine,other,-12);
                        syncHywRelations(server,mine,other,score(server,mine,other));
                        notify(player,"Treaty terminated; diplomatic trust reduced.");
                    }else notify(player,"No player treaty exists to terminate.");
                } else {
                    if(points<1||points>100){notify(player,"Tribute amount must be 1-100 points.");break;}
                    int current=score(server,mine,other);
                    if(current>=26){notify(player,"Already Friendly (+26 or higher). Tribute cannot improve relations further.");break;}
                    int applied=Math.min(points,26-current);
                    if(DeedTitleManager.goodwillRate(player,other,null)==0){notify(player,"Your public titles currently prevent goodwill gains here.");break;}
                    int cost=playerCost(player,"tribute",applied*100);
                    if(ClaimEvents.countEmeralds(player)<cost){notify(player,"Requires "+cost+" emeralds.");break;}
                    ClaimEvents.consumeEmeralds(player,cost);
                    int gained=DeedTitleManager.awardDiplomaticGoodwill(player,other,applied,26);
                    if(npc){NpcKingdomManager.Kingdom k=NpcKingdomManager.state(server).kingdoms.get(other.substring(4));k.treasury=KingdomSimulationDebugger.emeraldChange(k,(k.treasury + (cost)),"DiplomacyManager.java:651");NpcKingdomManager.state(server).setDirty();}
                    notify(player,"Tribute delivered: "+cost+" emeralds, +"+gained+
                        " whole relations (fractional goodwill saved; now "+score(server,mine,other)+"; tribute cap +26). Title gain rate "+String.format(java.util.Locale.ROOT,"%.0f%%",DeedTitleManager.goodwillRate(player,other,null)/100.0)+".");
                }
            }
        }
        s.setDirty();send(player);
    }
    /** A treaty is a genuine bilateral commitment. NPC courts evaluate an
     * actual score and financial cost. Player realms must have both leaders
     * online at acceptance; no consent is inferred from positive relations. */
    private static void offerTreaty(ServerPlayer proposer,String mine,String other,boolean alliance){
        MinecraftServer server=proposer.server;
        State s=state(server);
        String pair=key(mine,other), kind=alliance?"ALLIANCE":"PACT";
        int duration=alliance?16:12, cost=alliance?250+20*duration:150;
        if(isAtWar(server,mine,other)){notify(proposer,"Make peace before proposing a treaty.");return;}
        if(hasFormalAlliance(server,mine,other)||hasNonAggressionPact(server,mine,other)){
            notify(proposer,"An active treaty already exists.");return;
        }
        ServerPlayer recipient=null;
        NpcKingdomManager.Kingdom npc=null;
        if(other.startsWith("npc:")){
            npc=NpcKingdomManager.state(server).kingdoms.get(other.substring(4));
            if(npc==null||!npc.ai||npc.territories.isEmpty()){
                notify(proposer,"That court is not accepting treaties.");return;
            }
            int rel=score(server,mine,other);
            int strength=npc.patrols.stream().mapToInt(p->Math.max(0,p.strength)).sum();
            boolean sharedEnemy=false;
            for(NpcKingdomManager.Kingdom possible:NpcKingdomManager.state(server).kingdoms.values()){
                String foe="npc:"+possible.name.toLowerCase(Locale.ROOT);
                if(!foe.equals(other)&&isAtWar(server,mine,foe)&&isAtWar(server,other,foe)){
                    sharedEnemy=true;break;
                }
            }
            int confidence=KingdomPersonality163.treatyScore(npc.personality,sharedEnemy,false,rel,strength);
            int threshold=alliance?60:32;
            if(rel<(alliance?45:15)||confidence<threshold||npc.treasury<cost+200){
                notify(proposer,"Treaty declined: opinion, strategic interest or the court's treasury is insufficient.");
                return;
            }
        }else{
            UUID recipientId=s.leaders.get(other);
            if(recipientId!=null)recipient=server.getPlayerList().getPlayer(recipientId);
            if(recipient==null){notify(proposer,"The other leader must be online to approve this agreement.");return;}
            String prior=s.treatyOffers.get(pair);
            if(!(other+"|"+kind).equals(prior)){
                s.treatyOffers.put(pair,mine+"|"+kind);s.setDirty();
                notify(recipient,displayName(server,mine)+" proposes a "+kind+
                    ". Open Diplomacy and select "+(alliance?"Ally":"Pact")+" by their kingdom.");
                notify(proposer,"Formal treaty proposal sent. Await the other leader's approval.");
                return;
            }
        }
        int minePrice=playerCost(proposer,"treaty",cost);
        if(ClaimEvents.countEmeralds(proposer)<minePrice){
            notify(proposer,"Requires "+minePrice+" emeralds to fund the full treaty term.");return;
        }
        int otherPrice=recipient==null?cost:playerCost(recipient,"treaty",cost);
        if(recipient!=null&&ClaimEvents.countEmeralds(recipient)<otherPrice){
            notify(proposer,"The other kingdom cannot fund its treaty commitment.");return;
        }
        ClaimEvents.consumeEmeralds(proposer,minePrice);
        if(recipient!=null)ClaimEvents.consumeEmeralds(recipient,otherPrice);
        if(npc!=null){
            npc.treasury=KingdomSimulationDebugger.emeraldChange(npc,
                npc.treasury-cost,"PLAYER_TREATY_PREPAID_NPC_CONTRIBUTION");
            NpcKingdomManager.state(server).setDirty();
        }
        long until=server.overworld().getGameTime()+36_000L*duration;
        if(alliance)s.playerAlliances.put(pair,until);
        else{s.playerPacts.put(pair,until);makePeace(server,mine,other,36_000L*duration);}
        s.treatyOffers.remove(pair);s.setDirty();
        syncHywRelations(server,mine,other,score(server,mine,other));
        notify(proposer,kind+" signed for "+duration+" economic cycles. Charged "+minePrice+
            " emeralds (entire term funded upfront, including alliance maintenance).");
        if(recipient!=null)notify(recipient,kind+" signed. Charged "+otherPrice+" emeralds.");
        KingdomSimulationDebugger.note(server,"PLAYER_DIPLOMACY_TREATY",
            "parties="+mine+","+other+" kind="+kind+" term="+duration+" playerCost="+minePrice);
    }

    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, snapshotForWeb(player));
    }

    private static boolean validDoctrineRecruit(net.minecraft.resources.ResourceLocation id){
        if(id==null)return false;
        if("minecraft".equals(id.getNamespace()))return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id);
        return "hundred_years_war".equals(id.getNamespace()) &&
            net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id) &&
            HywTroopItems.isUnit(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id)));
    }
    /** Filtered exactly like the existing per-player diplomacy packet. */
    /** Server-persisted 10-slot plans; these never spawn soldiers or alter inventories. */
    static com.google.gson.JsonObject companyPlansForWeb(ServerPlayer player){
        State s=state(player.server);String id=team(player.server,player.getUUID());
        com.google.gson.JsonObject plans=new com.google.gson.JsonObject();
        if(id.isEmpty())return plans;
        for(var entry:s.companyPlans.entrySet())if(entry.getKey().startsWith(id+"|")){
            try{plans.add(entry.getKey().substring(id.length()+1),
                    com.google.gson.JsonParser.parseString(entry.getValue()));}
            catch(com.google.gson.JsonParseException ignored){}
        }
        return plans;
    }
    /** Empty unit slots represent intentional doctrine vacancies; all nonempty units are fully validated. */
    private static String doctrineItem(com.google.gson.JsonObject slot){
        if(!slot.has("item")||!slot.get("item").isJsonPrimitive())
            throw new IllegalArgumentException("Doctrine slot is missing its unit item");
        if(slot.get("item").getAsString().isEmpty())return "";
        return FactionBlueprints.validateUnit(slot).item;
    }
    /** Validate the actual saved plan at muster time; never trust browser-supplied scrolls. */
    static com.google.gson.JsonArray companyPlanForMuster(ServerPlayer player, String name) {
        State s=state(player.server);
        String id=team(player.server,player.getUUID());
        if(id.isEmpty() || !player.getUUID().equals(s.leaders.get(id)))
            throw new IllegalArgumentException("Only your kingdom leader can muster a doctrine regiment");
        String saved=s.companyPlans.get(id+"|"+name);
        if(saved==null)throw new IllegalArgumentException("Choose a saved doctrine before mustering");
        com.google.gson.JsonArray roster;
        try {roster=com.google.gson.JsonParser.parseString(saved).getAsJsonArray();}
        catch(RuntimeException e){throw new IllegalArgumentException("Saved doctrine is corrupt");}
        if(roster.size()!=10&&roster.size()!=50)throw new IllegalArgumentException("Doctrine must contain 10 or 50 slots (only ten-slot doctrines can muster new regiments)");
        for(var slot:roster){
            String itemId = slot.isJsonObject() ? doctrineItem(slot.getAsJsonObject())
                    : slot.isJsonPrimitive() ? slot.getAsString() : "";
            var idKey=net.minecraft.resources.ResourceLocation.tryParse(itemId);
            if(itemId.isEmpty())continue;
            if(!validDoctrineRecruit(idKey))
                throw new IllegalArgumentException("Doctrine references unavailable HYW unit: "+itemId);
        }
        return roster;
    }
    static String companyPlanActionForWeb(ServerPlayer player,String operation,String name,com.google.gson.JsonArray roster){
        State s=state(player.server);String id=team(player.server,player.getUUID());
        if(id.isEmpty()||!player.getUUID().equals(s.leaders.get(id)))
            throw new IllegalArgumentException("Only a registered kingdom's leader can edit doctrine plans");
        if(!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{1,31}"))
            throw new IllegalArgumentException("Plan name must be 2-32 valid characters");
        String key=id+"|"+name;
        if(operation.equals("delete")){
            if(s.companyPlans.remove(key)==null)throw new IllegalArgumentException("Plan not found");
            s.setDirty();return "Deleted regiment plan "+name;
        }
        if(!operation.equals("save"))throw new IllegalArgumentException("Unknown plan operation");
        if(roster==null||roster.size()!=10)throw new IllegalArgumentException("New regimental doctrines have exactly ten slots; historical 50-slot doctrines remain readable");
        for(var slot:roster){
            String itemId = slot.isJsonObject() ? doctrineItem(slot.getAsJsonObject())
                    : slot.isJsonPrimitive() ? slot.getAsString() : "";
            var itemKey=net.minecraft.resources.ResourceLocation.tryParse(itemId);
            if(itemId.isEmpty())continue;
            if(!validDoctrineRecruit(itemKey))
                throw new IllegalArgumentException("Not a valid HYW unit: "+itemId);
        }
        if(!s.companyPlans.containsKey(key)&&s.companyPlans.keySet().stream().filter(k->k.startsWith(id+"|")).count()>=16)
            throw new IllegalArgumentException("Maximum sixteen doctrine plans per kingdom");
        s.companyPlans.put(key,new com.google.gson.Gson().toJson(roster));s.setDirty();
        return "Saved doctrine "+name+" with its equipment and unit composition.";
    }
    static DiplomacySnapshotPayload snapshotForWeb(ServerPlayer player) {
        MinecraftServer server=player.getServer(); State s=state(server);
        String mine=team(server,player.getUUID()); boolean leader=player.getUUID().equals(s.leaders.get(mine));
        PlayerTeam current=mine.isEmpty()?null:server.getScoreboard().getPlayerTeam(mine);
        List<String> members=new ArrayList<>();if(current!=null)members.addAll(current.getPlayers());
        List<String> invites=new ArrayList<>();if(s.invites.containsKey(player.getUUID()))invites.add(displayName(server,s.invites.get(player.getUUID())));
        List<DiplomacySnapshotPayload.Kingdom> kingdoms=new ArrayList<>();
        Map<String,List<String>> distinctions=KingdomDistinctions.titles(server);
        for(String id:s.leaders.keySet()){
            if(id.equals(mine))continue;
            PlayerTeam t=server.getScoreboard().getPlayerTeam(id);
            if(t!=null)kingdoms.add(new DiplomacySnapshotPayload.Kingdom(id,t.getDisplayName().getString(),t.getColor().getName(),kingdomStatus(server,mine,id)+" ("+score(server,mine,id)+")",heraldryForTeam(server,id),KingdomDistinctions.forKingdom(distinctions,id)));
        }
        for(NpcKingdomManager.Kingdom npc:NpcKingdomManager.state(server).kingdoms.values()){
            String id=npcKey(npc.name);
            kingdoms.add(new DiplomacySnapshotPayload.Kingdom(id,npc.name+" ("+npc.patrols.stream().mapToInt(p->Math.max(0,p.strength)).sum()+" troops)","gold",kingdomStatus(server,mine,id)+" ("+score(server,mine,id)+")",heraldryForTeam(server,id),KingdomDistinctions.forKingdom(distinctions,id)));
        }
        kingdoms.sort(Comparator.comparing(DiplomacySnapshotPayload.Kingdom::name));
        return new DiplomacySnapshotPayload(mine,current==null?"":current.getDisplayName().getString(),leader,current==null?"white":current.getColor().getName(),members,invites,kingdoms,identityForTeam(server,mine,"primary"),identityForTeam(server,mine,"secondary"),identityForTeam(server,mine,"personality"),heraldryForTeam(server,mine),KingdomDistinctions.forKingdom(distinctions,mine));
    }
}
