package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Paid, persistent, private intelligence. No spy mobs, forced chunks or world scans. */
final class SpyManager {
    private static final Map<UUID,Long> NEXT_REFRESH=new HashMap<>();
    static void clearSession(){NEXT_REFRESH.clear();}
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load,null);
    private static State state(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(FACTORY,"bannerclaim_spies_v1");}
    record Target(String id,String name,String realm,NpcKingdomManager.Kingdom npc) {}
    record Mission(UUID id,String target,String name,SpyRules.Topic topic,long due,int paid) {
        CompoundTag save(){
            CompoundTag n=new CompoundTag();n.putUUID("id",id);n.putString("target",target);n.putString("name",name);
            n.putString("topic",topic.name());n.putLong("due",due);n.putInt("paid",paid);return n;
        }
    }
    record Report(UUID id,String name,SpyRules.Topic topic,long observed,List<String> lines,List<SpyPosition> positions) {
        Report(UUID id,String name,SpyRules.Topic topic,long observed,List<String> lines){this(id,name,topic,observed,lines,List.of());}
        CompoundTag save(){
            CompoundTag n=new CompoundTag();n.putUUID("id",id);n.putString("name",name);n.putString("topic",topic.name());n.putLong("observed",observed);
            ListTag text=new ListTag();for(String line:lines)text.add(StringTag.valueOf(line));n.put("lines",text);
            ListTag points=new ListTag();for(var p:positions){CompoundTag t=new CompoundTag();t.putString("name",p.name());t.putString("dimension",p.dimension());t.putInt("x",p.x());t.putInt("y",p.y());t.putInt("z",p.z());points.add(t);}n.put("positions",points);return n;
        }
    }
    record Completion(Report report,int refund) {}
    static final class Account {
        final List<Mission> missions=new ArrayList<>();
        final List<Report> reports=new ArrayList<>();
        int refund;
        String rejection(String target,SpyRules.Topic topic,int emeralds,int price) {
            if(missions.size()>=SpyRules.MAX_ACTIVE)return "You already have three spies on assignment.";
            if(missions.stream().anyMatch(m->m.target.equals(target)&&m.topic==topic))return "A spy is already gathering that intelligence from this kingdom.";
            if(emeralds<price)return "This mission requires "+price+" emeralds.";
            return "";
        }
        void archive(Report report){reports.add(0,report);while(reports.size()>SpyRules.MAX_REPORTS)reports.remove(reports.size()-1);}
        Report selected(String id){return reports.stream().filter(r->r.id.toString().equals(id)).findFirst().orElse(reports.isEmpty()?null:reports.get(0));}
        List<Report> finishDue(long now,java.util.function.Function<Mission,Completion> gather){
            List<Report> completed=new ArrayList<>();
            for(var it=missions.iterator();it.hasNext();){
                Mission mission=it.next();if(now<mission.due)continue;
                Completion result=gather.apply(mission);
                archive(result.report);refund+=result.refund;completed.add(result.report);it.remove();
            }
            return completed;
        }
        CompoundTag save(){
            CompoundTag n=new CompoundTag();ListTag jobs=new ListTag(),archive=new ListTag();
            for(var m:missions)jobs.add(m.save());for(var r:reports)archive.add(r.save());
            n.put("missions",jobs);n.put("reports",archive);n.putInt("refund",refund);return n;
        }
        static Account load(CompoundTag n){
            Account a=new Account();a.refund=Math.max(0,Math.min(100000,n.getInt("refund")));
            for(Tag raw:n.getList("missions",Tag.TAG_COMPOUND)){
                if(a.missions.size()>=SpyRules.MAX_ACTIVE)break;
                CompoundTag m=(CompoundTag)raw;SpyRules.Topic topic=SpyRules.Topic.parse(m.getString("topic"));
                if(topic==null||!m.hasUUID("id"))continue;
                a.missions.add(new Mission(m.getUUID("id"),SpyRules.limited(m.getString("target"),80),
                    SpyRules.limited(m.getString("name"),120),topic,Math.max(0,m.getLong("due")),Math.max(0,Math.min(1000,m.getInt("paid")))));
            }
            for(Tag raw:n.getList("reports",Tag.TAG_COMPOUND)){
                if(a.reports.size()>=SpyRules.MAX_REPORTS)break;
                CompoundTag r=(CompoundTag)raw;SpyRules.Topic topic=SpyRules.Topic.parse(r.getString("topic"));
                if(topic==null||!r.hasUUID("id"))continue;
                List<String> lines=new ArrayList<>();
                for(Tag line:r.getList("lines",Tag.TAG_STRING)){
                    if(lines.size()>=SpyRules.MAX_LINES)break;lines.add(SpyRules.limited(line.getAsString(),512));
                }
                List<SpyPosition> positions=new ArrayList<>();
                if(topic==SpyRules.Topic.POSITIONS)for(Tag rawPoint:r.getList("positions",Tag.TAG_COMPOUND)){
                    if(positions.size()>=256)break;CompoundTag p=(CompoundTag)rawPoint;
                    if(net.minecraft.resources.ResourceLocation.tryParse(p.getString("dimension"))==null)continue;
                    positions.add(new SpyPosition(SpyRules.limited(p.getString("name"),120),SpyRules.limited(p.getString("dimension"),128),p.getInt("x"),p.getInt("y"),p.getInt("z")));
                }
                if(topic==SpyRules.Topic.POSITIONS&&!r.contains("positions",Tag.TAG_LIST))positions.addAll(SpyPosition.legacy(lines));
                a.reports.add(new Report(r.getUUID("id"),SpyRules.limited(r.getString("name"),120),topic,Math.max(0,r.getLong("observed")),List.copyOf(lines),List.copyOf(positions)));
            }
            return a;
        }
    }
    static final class State extends SavedData {
        final Map<UUID,Account> accounts=new LinkedHashMap<>();
        static State load(CompoundTag tag,HolderLookup.Provider lookup){
            State state=new State();for(Tag raw:tag.getList("accounts",Tag.TAG_COMPOUND)){
                if(state.accounts.size()>=2048)break;CompoundTag n=(CompoundTag)raw;
                if(n.hasUUID("owner"))state.accounts.put(n.getUUID("owner"),Account.load(n));
            }return state;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
            ListTag list=new ListTag();accounts.forEach((id,a)->{CompoundTag n=a.save();n.putUUID("owner",id);list.add(n);});tag.put("accounts",list);return tag;
        }
    }
    static List<Target> targets(MinecraftServer server){
        List<Target> result=new ArrayList<>();
        for(var k:NpcKingdomManager.state(server).kingdoms.values())
            result.add(new Target("npc:"+k.kingdomId,k.name,"npc:"+k.name.toLowerCase(java.util.Locale.ROOT),k));
        for(String team:DiplomacyManager.spyKingdomTeams(server)){
            var id=DiplomacyManager.kingdomId(server,team);var t=server.getScoreboard().getPlayerTeam(team);
            if(id!=null&&t!=null)result.add(new Target("team:"+id,t.getDisplayName().getString(),team,null));
        }
        result.sort(Comparator.comparing(Target::name,String.CASE_INSENSITIVE_ORDER));return result;
    }
    private static void refund(ServerPlayer player,Account a,State state){
        int count=a.refund;if(count<=0)return;a.refund=0;state.setDirty();
        while(count>0){int amount=Math.min(64,count);ItemStack stack=new ItemStack(Items.EMERALD,amount);
            if(!player.getInventory().add(stack))player.drop(stack,false);count-=amount;}
        player.sendSystemMessage(Component.literal("Your spymaster returned the fee for an assignment whose kingdom no longer exists."));
    }
    @SubscribeEvent public void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){NEXT_REFRESH.remove(event.getEntity().getUUID());}
    static void action(ServerPlayer player,SpyActionPayload request){
        long now=player.server.overworld().getGameTime();
        if(!request.action().equals("hire")&&!request.action().equals("open")&&!request.action().equals("refresh")&&!request.action().equals("read"))return;
        if(request.action().equals("refresh")&&now<NEXT_REFRESH.getOrDefault(player.getUUID(),0L))return;
        NEXT_REFRESH.put(player.getUUID(),now+5);
        State state=state(player.server);Account account=state.accounts.get(player.getUUID());
        if(account!=null)refund(player,account,state);
        String status="Choose a kingdom and an intelligence topic. Reports are guaranteed; positions can change after observation.";
        if(request.action().equals("hire")){
            SpyRules.Topic topic=SpyRules.Topic.parse(request.topic());
            Target target=targets(player.server).stream().filter(t->t.id.equals(request.target())).findFirst().orElse(null);
            if(topic==null||target==null||target.realm.equals(DiplomacyManager.socialIdentity(player.server,player.getUUID())))
                status="Choose a valid foreign kingdom and mission type. No emeralds were taken.";
            else if(account==null&&state.accounts.size()>=2048)status="The intelligence office has reached its record capacity. No emeralds were taken.";
            else {
                if(account==null)account=new Account();
                int price=HoldingInfrastructure.discounted(topic.cost,
                    ClaimEvents.playerKingdomInfrastructureBest(player.server,player.getUUID(),"spyDiscount"));
                String rejected=account.rejection(target.id,topic,ClaimEvents.countEmeralds(player),price);
                if(!rejected.isEmpty())status=rejected;
                else {
                    ClaimEvents.consumeEmeralds(player,price);
                    account.missions.add(new Mission(UUID.randomUUID(),target.id,SpyRules.limited(target.name,120),topic,now+topic.seconds*20L,price));
                    state.accounts.put(player.getUUID(),account);state.setDirty();
                    status="Spy dispatched to "+target.name+" for "+topic.label+". Paid "+price+" emeralds; return in "+topic.seconds+" seconds.";
                }
            }
        }
        snapshot(player,account==null?new Account():account,request.report(),status);
    }
    private static void snapshot(ServerPlayer player,Account account,String requested,String status){
        String own=DiplomacyManager.socialIdentity(player.server,player.getUUID());
        List<SpySnapshotPayload.Target> targets=targets(player.server).stream().filter(t->!t.realm.equals(own)).limit(1024)
            .map(t->new SpySnapshotPayload.Target(t.id,SpyRules.limited(t.name,120),t.npc==null?"Player kingdom":"NPC kingdom")).toList();
        var missions=account.missions.stream().map(m->new SpySnapshotPayload.Mission(m.id.toString(),m.name,m.topic.name(),m.due)).toList();
        var reports=account.reports.stream().map(r->new SpySnapshotPayload.Report(r.id.toString(),r.name,r.topic.name(),r.observed)).toList();
        Report selected=account.selected(requested);
        PacketDistributor.sendToPlayer(player,new SpySnapshotPayload(player.server.overworld().getGameTime(),SpyRules.limited(status,240),targets,missions,reports,
            selected==null?"":selected.id.toString(),selected==null?List.of():DiplomacyManager.presentLines(player.server,selected.lines).stream().map(line->SpyRules.limited(line,512)).toList(),selected==null?List.of():selected.positions));
    }
    @SubscribeEvent public void onTick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();if(server.getTickCount()%20!=0)return;
        State state=state(server);long now=server.overworld().getGameTime();
        Map<String,Target> live=new HashMap<>();
        boolean hasDue=state.accounts.values().stream().anyMatch(a->a.missions.stream().anyMatch(m->now>=m.due));
        if(!hasDue)return;for(Target target:targets(server))live.put(target.id,target);
        state.accounts.forEach((owner,account)->{
            List<Report> completed=account.finishDue(now,mission->{
                Target target=live.get(mission.target);List<String> lines;
                if(target==null){
                    lines=List.of("The target kingdom no longer exists. Its current affairs cannot be verified.",
                        "The full mission fee of "+mission.paid+" emeralds will be returned when you next access the spy office.");
                }else{
                    lines=SpyIntelligence.collect(server,owner,target,mission.topic,now);
                    KingdomDistinctions.record(server,DiplomacyManager.kingdomForOwner(server,owner),"SPY_REPORT");
                }
                List<SpyPosition> positions=target!=null&&mission.topic==SpyRules.Topic.POSITIONS?SpyIntelligence.positions(server,target):List.of();
                return new Completion(new Report(mission.id,target==null?mission.name:SpyRules.limited(target.name,120),mission.topic,now,lines,positions),target==null?mission.paid:0);
            });
            if(!completed.isEmpty())state.setDirty();
            ServerPlayer player=server.getPlayerList().getPlayer(owner);
            if(player!=null)for(Report report:completed)player.sendSystemMessage(Component.literal("Your spy report on "+report.name+" ("+report.topic.label+") is ready in Ledger > Politics > Intrigue > Spies."));
        });
        NEXT_REFRESH.keySet().removeIf(id->server.getPlayerList().getPlayer(id)==null);
    }
}
