package com.bannerclaim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server-authoritative, player-saved battalion formations. This is a movement
 * grouping above regiments, never a replacement for BannerAI or kingdom AI.
 *
 * Set Battalion captures live/virtual regiment positions and the commander's
 * own offset relative to their centroid. Regroup restores spacing at the
 * battalion's current centroid. Form Up moves the saved formation around the
 * player's CURRENT position and rotates it with the player's change in yaw.
 * No teleports, chunk tickets, or per-troop route calculations.
 */
final class BattalionManager {
    private BattalionManager(){}
    static final int MAX_SLOTS=6,MAX_MEMBERS=64;
    // Active Form Up follows a player's movement, not their camera yaw.
    // A fixed yaw for the current follow session prevents troops repeatedly
    // repositioning every time the commander glances left or right.
    private static MinecraftServer followServer;
    private static final Map<UUID,Map<Integer,Float>> FOLLOWING=new HashMap<>();
    private static void ensureServer(MinecraftServer server){
        if(followServer!=server){FOLLOWING.clear();followServer=server;}
    }
    private record Member(UUID id,double dx,double dz){}
    private static final class Battalion {
        int slot;
        String dimension="";
        float savedPlayerYaw;
        double playerOffsetX,playerOffsetZ;
        final List<Member> members=new ArrayList<>();
    }
    private static final class State extends SavedData {
        final Map<UUID,Map<Integer,Battalion>> owners=new HashMap<>();
        static State load(CompoundTag nbt,HolderLookup.Provider registries){
            State state=new State();
            for(Tag tag:nbt.getList("battalions",Tag.TAG_COMPOUND)){
                CompoundTag info=(CompoundTag)tag;
                if(!info.hasUUID("owner"))continue;
                UUID owner=info.getUUID("owner");
                int slot=info.getInt("slot");
                if(slot<1||slot>MAX_SLOTS)continue;
                Battalion b=new Battalion();b.slot=slot;
                b.dimension=info.getString("dimension");
                b.savedPlayerYaw=info.getFloat("playerYaw");
                b.playerOffsetX=info.getDouble("playerOffsetX");
                b.playerOffsetZ=info.getDouble("playerOffsetZ");
                for(Tag raw:info.getList("members",Tag.TAG_COMPOUND)){
                    if(b.members.size()>=MAX_MEMBERS)break;
                    CompoundTag m=(CompoundTag)raw;
                    if(m.hasUUID("id"))b.members.add(new Member(m.getUUID("id"),
                        m.getDouble("dx"),m.getDouble("dz")));
                }
                if(b.members.size()>=2)
                    state.owners.computeIfAbsent(owner,unused->new LinkedHashMap<>()).put(slot,b);
            }
            return state;
        }
        @Override public CompoundTag save(CompoundTag nbt,HolderLookup.Provider registries){
            ListTag all=new ListTag();
            for(var owner:owners.entrySet())for(Battalion b:owner.getValue().values()){
                CompoundTag info=new CompoundTag();
                info.putUUID("owner",owner.getKey());
                info.putInt("slot",b.slot);
                info.putString("dimension",b.dimension);
                info.putFloat("playerYaw",b.savedPlayerYaw);
                info.putDouble("playerOffsetX",b.playerOffsetX);
                info.putDouble("playerOffsetZ",b.playerOffsetZ);
                ListTag members=new ListTag();
                for(Member member:b.members){
                    CompoundTag m=new CompoundTag();
                    m.putUUID("id",member.id());
                    m.putDouble("dx",member.dx());
                    m.putDouble("dz",member.dz());
                    members.add(m);
                }
                info.put("members",members);all.add(info);
            }
            nbt.put("battalions",all);
            return nbt;
        }
    }
    private static final SavedData.Factory<State> FACTORY=
        new SavedData.Factory<>(State::new,State::load,null);
    private static State state(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,"bannerclaim_battalions");
    }
    private static Map<Integer,Battalion> owned(State state,UUID player){
        return state.owners.computeIfAbsent(player,ignored->new LinkedHashMap<>());
    }
    private static void snapshot(ServerPlayer player,State state){
        List<BattalionSnapshotPayload.Slot> list=new ArrayList<>();
        for(Battalion b:owned(state,player.getUUID()).values())
            list.add(new BattalionSnapshotPayload.Slot(b.slot,b.members.size(),b.dimension));
        PacketDistributor.sendToPlayer(player,new BattalionSnapshotPayload(list));
    }
    static void handle(ServerPlayer player,BattalionOrderPayload packet){
        ensureServer(player.server);
        String action=packet.action();
        if(!Set.of("list","set","regroup","form_up","regroup_all","form_up_all").contains(action))return;
        State state=state(player.server);
        if(action.equals("list")){snapshot(player,state);return;}
        int slot=packet.slot();
        if(!action.endsWith("_all") && (slot<1||slot>MAX_SLOTS))return;
        Map<Integer,Battalion> saved=owned(state,player.getUUID());
        if(action.equals("set")){
            List<PatrolManager.BattalionRegiment> available=
                PatrolManager.battalionSelection(player,packet.regiments());
            if(available.size()<2){
                player.sendSystemMessage(Component.literal(
                    "Select at least two of your regiments in the same dimension to Set Battalion."));
                return;
            }
            if(available.size()>MAX_MEMBERS)return;
            String dimension=available.get(0).dimension();
            String playerDimension=player.serverLevel().dimension().location().toString();
            if(!dimension.equals(playerDimension)||
                available.stream().anyMatch(p->!p.dimension().equals(dimension))){
                player.sendSystemMessage(Component.literal(
                    "All selected regiments must be in your current dimension."));
                return;
            }
            double cx=0,cz=0;
            for(var member:available){cx+=member.x();cz+=member.z();}
            cx/=available.size();cz/=available.size();
            Battalion battalion=new Battalion();
            battalion.slot=slot;battalion.dimension=dimension;
            battalion.savedPlayerYaw=player.getYRot();
            battalion.playerOffsetX=player.getX()-cx;
            battalion.playerOffsetZ=player.getZ()-cz;
            for(var member:available)
                battalion.members.add(new Member(member.id(),member.x()-cx,member.z()-cz));
            // A regiment belongs to only one saved battalion. This prevents two
            // overlapping battalions from issuing conflicting route orders.
            Set<UUID> selectedIds=new HashSet<>();
            for(Member m:battalion.members)selectedIds.add(m.id());
            var iterator=saved.entrySet().iterator();
            while(iterator.hasNext()){
                var previous=iterator.next();
                if(previous.getKey()==slot)continue;
                previous.getValue().members.removeIf(m->selectedIds.contains(m.id()));
                if(previous.getValue().members.size()<2)iterator.remove();
            }
            saved.put(slot,battalion);
            Map<Integer,Float> follow=FOLLOWING.get(player.getUUID());
            if(follow!=null){
                follow.remove(slot);
                follow.keySet().retainAll(saved.keySet());
            }
            state.setDirty();snapshot(player,state);
            player.sendSystemMessage(Component.literal(
                "Battalion "+slot+" saved: "+available.size()+" regiments, their spacing, and your position within the formation."));
            return;
        }
        List<Battalion> targets=new ArrayList<>();
        if(action.endsWith("_all"))targets.addAll(saved.values());
        else if(saved.containsKey(slot))targets.add(saved.get(slot));
        if(targets.isEmpty()){
            player.sendSystemMessage(Component.literal("No saved battalion in that slot. Select regiments and use Set Battalion."));
            return;
        }
        boolean followPlayer=action.startsWith("form_up");
        Map<Integer,Float> follow=FOLLOWING.computeIfAbsent(player.getUUID(),id->new HashMap<>());
        int ordered=0,unavailable=0;
        for(Battalion b:targets){
            if(!followPlayer)follow.remove(b.slot);
            int groupOrdered=0;
            String dimension=player.serverLevel().dimension().location().toString();
            if(followPlayer&&!b.dimension.equals(dimension)){unavailable+=b.members.size();continue;}
            Map<UUID,PatrolManager.BattalionRegiment> known=new LinkedHashMap<>();
            for(var member:PatrolManager.battalionPositions(player,b.members.stream().map(Member::id).toList()))
                if(member.dimension().equals(b.dimension))known.put(member.id(),member);
            if(known.isEmpty()){unavailable+=b.members.size();continue;}
            double centerX=0,centerZ=0;
            for(var pos:known.values()){centerX+=pos.x();centerZ+=pos.z();}
            centerX/=known.size();centerZ/=known.size();
            double turn=0;
            if(followPlayer){
                turn=player.getYRot()-b.savedPlayerYaw;
                double[] anchor=BattalionFormationMath.anchorAtPlayer(player.getX(),player.getZ(),
                    b.playerOffsetX,b.playerOffsetZ,turn);
                centerX=anchor[0];centerZ=anchor[1];
            }
            for(Member m:b.members){
                var current=known.get(m.id());
                if(current==null){unavailable++;continue;}
                double[] target=BattalionFormationMath.position(centerX,centerZ,
                    m.dx(),m.dz(),turn);
                int x=(int)Math.round(target[0]),z=(int)Math.round(target[1]);
                if(Math.abs(x)>29999983||Math.abs(z)>29999983){unavailable++;continue;}
                if(PatrolManager.orderBattalionRegiment(player,m.id(),
                    new BlockPos(x,current.y(),z))){ordered++;groupOrdered++;}
                else unavailable++;
            }
            if(followPlayer&&groupOrdered>0)follow.put(b.slot,player.getYRot());
        }
        player.sendSystemMessage(Component.literal(
            (followPlayer?"Form Up":"Regroup")+": "+ordered+" regiment(s) ordered"
            +(followPlayer&&ordered>0?"; following your movement until a direct order or regroup.":"")
            +(unavailable>0?"; "+unavailable+" unavailable (missing, dimension or terrain).":"")+"."));
    }
    /** Direct orders to any member release their battalion's follow command.
     * Regroup and Set Battalion also release it, but changing formations doesn't. */
    static void stopFollowingRegiment(MinecraftServer server,UUID regiment){
        ensureServer(server);
        if(FOLLOWING.isEmpty())return;
        State state=state(server);
        for(var owner:FOLLOWING.entrySet()){
            Map<Integer,Battalion> saved=state.owners.get(owner.getKey());
            if(saved==null)continue;
            owner.getValue().keySet().removeIf(slot->{
                Battalion b=saved.get(slot);
                return b!=null&&b.members.stream().anyMatch(m->m.id().equals(regiment));
            });
        }
        FOLLOWING.values().removeIf(Map::isEmpty);
    }

    /** One update per 40 server ticks, only for online commanders who have
     * explicitly issued Form Up. Each company retains its own BannerPath and
     * uses a six-block deadband against its existing saved destination.
     * Nothing is ever teleported, physicalized or chunkloaded by this loop. */
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();
        ensureServer(server);
        if(FOLLOWING.isEmpty()||server.overworld().getGameTime()%40!=0)return;
        State state=state(server);
        var iterator=FOLLOWING.entrySet().iterator();
        while(iterator.hasNext()){
            var entry=iterator.next();
            ServerPlayer player=server.getPlayerList().getPlayer(entry.getKey());
            if(player==null){iterator.remove();continue;}
            Map<Integer,Battalion> saved=state.owners.get(entry.getKey());
            if(saved==null){iterator.remove();continue;}
            var slots=entry.getValue().entrySet().iterator();
            while(slots.hasNext()){
                var session=slots.next();
                Battalion b=saved.get(session.getKey());
                if(b==null){slots.remove();continue;}
                if(!b.dimension.equals(player.serverLevel().dimension().location().toString()))
                    continue; // Pause while the commander visits another dimension.
                double rotation=session.getValue()-b.savedPlayerYaw;
                double[] center=BattalionFormationMath.anchorAtPlayer(
                    player.getX(),player.getZ(),b.playerOffsetX,b.playerOffsetZ,rotation);
                Map<UUID,PatrolManager.BattalionRegiment> available=new HashMap<>();
                for(var position:PatrolManager.battalionPositions(player,
                        b.members.stream().map(Member::id).toList()))
                    if(position.dimension().equals(b.dimension))
                        available.put(position.id(),position);
                for(Member member:b.members){
                    var regiment=available.get(member.id());
                    if(regiment==null)continue;
                    double[] point=BattalionFormationMath.position(
                        center[0],center[1],member.dx(),member.dz(),rotation);
                    int x=(int)Math.round(point[0]),z=(int)Math.round(point[1]);
                    double dx=x-regiment.targetX(),dz=z-regiment.targetZ();
                    if(dx*dx+dz*dz<=6.0*6.0)continue;
                    if(Math.abs(x)>29999983||Math.abs(z)>29999983)continue;
                    PatrolManager.orderBattalionRegiment(player,member.id(),
                        new BlockPos(x,regiment.y(),z));
                }
            }
            if(entry.getValue().isEmpty())iterator.remove();
        }
    }
}
