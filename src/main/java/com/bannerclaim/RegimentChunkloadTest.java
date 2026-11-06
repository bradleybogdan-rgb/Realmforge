package com.bannerclaim;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * OP-ONLY EXPERIMENT. Pins existing PHYSICAL regiments in server memory while
 * the player flies away. Never increases the client tracking/view distance:
 * that requires distant-render position snapshots, a different feature.
 *
 * Disabled at every server start. Tickets are owned by this controller and
 * rejected on world reload, so a crash cannot strand persistent forced chunks.
 * All updates occur on the server thread. No HYW classes or dependencies.
 */
final class RegimentChunkloadTest {
    private RegimentChunkloadTest(){}
    record Candidate(String key,String dimension,int x,int z,Collection<UUID> soldiers){}
    private record Chunk(String dimension,int x,int z){}
    private static final TicketController TICKETS=new TicketController(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_lod_test"),
        (level,helper)->{
            // Debug tickets must NEVER survive a restart (including a crash).
            for(UUID owner:new ArrayList<>(helper.getEntityTickets().keySet()))
                helper.removeAllTickets(owner);
        });
    private static final Map<String,Set<Chunk>> HELD=new LinkedHashMap<>();
    private static final Set<String> PINNED=new HashSet<>();
    private static boolean enabled;
    private static int radius=1,chunkBudget=96,regimentBudget=8;
    private static MinecraftServer session;
    private static int rejected;

    static void registerTickets(RegisterTicketControllersEvent event){event.register(TICKETS);}
    static boolean isPinned(String key){return enabled && PINNED.contains(key);}
    static boolean enabled(){return enabled;}
    static String status(){
        int chunks=0;for(Set<Chunk> set:HELD.values())chunks+=set.size();
        return "Regiment LOD chunk test: "+(enabled?"ON":"OFF")+
            " | pinned regiments "+PINNED.size()+"/"+regimentBudget+
            " | chunk tickets "+chunks+"/"+chunkBudget+
            " | radius "+radius+" ("+(radius*2+1)+"x"+(radius*2+1)+")"+
            " | skipped "+rejected+
            ". Server chunks only: vanilla client entity tracking/render distance is unchanged.";
    }
    static void toggle(MinecraftServer server,boolean on){
        if(!on){
            releaseAll(server);enabled=false;
            // Remote LOD snapshots are independent of this optional chunk test.
            // Disabling chunkloading must not make already-loaded armies disappear.
        }
        else{enabled=true;refresh(server);}
    }
    static void setRadius(MinecraftServer server,int value){radius=Math.max(0,Math.min(2,value));if(enabled)refresh(server);}
    static void setBudget(MinecraftServer server,int value){chunkBudget=Math.max(9,Math.min(256,value));if(enabled)refresh(server);}
    static void setRegimentBudget(MinecraftServer server,int value){regimentBudget=Math.max(1,Math.min(32,value));if(enabled)refresh(server);}
    private static UUID owner(String key){
        // Stable UUID per physical regiment; a ticket cannot interfere with an
        // unrelated mod or with NPC hold construction's chunk tickets.
        return UUID.nameUUIDFromBytes(("bannerclaim:lodtest:"+key).getBytes(StandardCharsets.UTF_8));
    }
    private static ServerLevel level(MinecraftServer server,String dimension){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        return id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
    }
    private static Set<Chunk> footprint(Candidate p){
        Set<Chunk> chunks=new LinkedHashSet<>();
        int cx=p.x()>>4,cz=p.z()>>4;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)
            chunks.add(new Chunk(p.dimension(),cx+dx,cz+dz));
        return chunks;
    }
    /** Acquire new tickets BEFORE releasing old ones, avoiding formation unloads
     * while an actively marching regiment crosses chunk boundaries. */
    static void refresh(MinecraftServer server){
        if(session!=null && session!=server){HELD.clear();PINNED.clear();}
        session=server;
        if(!enabled)return;
        List<Candidate> list=candidates(server);
        // Previously pinned units keep their limited allocation first.
        list.sort(Comparator.comparing((Candidate p)->!PINNED.contains(p.key()))
            .thenComparing(Candidate::key));
        Map<String,Set<Chunk>> desired=new LinkedHashMap<>();
        int used=0;rejected=0;
        for(Candidate p:list){
            if(desired.size()>=regimentBudget){rejected++;continue;}
            if(level(server,p.dimension())==null || p.soldiers().isEmpty())continue;
            Set<Chunk> next=footprint(p);
            // A limit is on actual ticket allocations, not a magic guarantee
            // that a 2-radius formation can fit into a smaller chunk budget.
            if(used+next.size()>chunkBudget){rejected++;continue;}
            desired.put(p.key(),next);used+=next.size();
        }
        // Add tickets before releasing old footprints. Tickets use distinct
        // per-regiment owners, including when two regiments share a chunk.
        for(var entry:desired.entrySet()){
            String key=entry.getKey();Set<Chunk> previous=HELD.getOrDefault(key,Set.of());
            for(Chunk chunk:entry.getValue())if(!previous.contains(chunk)){
                ServerLevel lvl=level(server,chunk.dimension());
                if(lvl!=null)TICKETS.forceChunk(lvl,owner(key),chunk.x(),chunk.z(),true,true);
            }
        }
        for(var entry:HELD.entrySet())for(Chunk chunk:entry.getValue())
            if(!desired.getOrDefault(entry.getKey(),Set.of()).contains(chunk)){
                ServerLevel lvl=level(server,chunk.dimension());
                if(lvl!=null)TICKETS.forceChunk(lvl,owner(entry.getKey()),chunk.x(),chunk.z(),false,true);
            }
        HELD.clear();HELD.putAll(desired);
        PINNED.clear();PINNED.addAll(desired.keySet());
    }
    /** Track every already-loaded physical regiment, not just the test-pinned
     * ones. This is position replication, NOT spawning, entity tracking, or
     * chunkloading. Players in the same dimension receive at most 512 entries
     * once per second, limited to 2048 blocks and nearest regiments first. */
    private static void sendDistantPositions(MinecraftServer server){
        // Idle-world optimization: no registry walk, sorting, or packets when
        // nobody has explicitly requested remote physical regiment sprites.
        boolean needed=false;
        for(ServerPlayer viewer:server.getPlayerList().getPlayers())
            if(RegimentLODInterest.wants(viewer,1)){needed=true;break;}
        if(!needed)return;
        List<Candidate> all=candidates(server); // One roster walk per tick, not per viewer.
        Map<UUID,String> unitAliases=new HashMap<>();
        PatrolManager.appendLODAliases(server,unitAliases);
        NpcKingdomManager.appendLODAliases(server,unitAliases);
        for(ServerPlayer viewer:server.getPlayerList().getPlayers()){
            if(!RegimentLODInterest.wants(viewer,1))continue;
            ServerLevel level=viewer.serverLevel();
            String dimension=level.dimension().location().toString();
            double x=viewer.getX(),z=viewer.getZ();
            List<Candidate> nearby=new ArrayList<>();
            for(Candidate c:all){
                if(!dimension.equals(c.dimension()) || c.soldiers().isEmpty())continue;
                double dx=c.x()-x,dz=c.z()-z;
                if(dx*dx+dz*dz<=2048.0*2048.0)nearby.add(c);
            }
            nearby.sort(Comparator.comparingDouble(c->{
                double dx=c.x()-x,dz=c.z()-z;return dx*dx+dz*dz;
            }));
            List<RegimentDistantRenderPayload.Entry> entries=new ArrayList<>();
            Set<UUID> sent=new HashSet<>();
            outer:for(Candidate candidate:nearby)for(UUID id:candidate.soldiers()){
                if(!sent.add(id))continue;
                Entity entity=level.getEntity(id);
                if(entity==null || entity.isRemoved() || !entity.isAlive())continue;
                double dx=entity.getX()-x,dz=entity.getZ()-z;
                if(dx*dx+dz*dz>2048.0*2048.0)continue;
                entries.add(new RegimentDistantRenderPayload.Entry(id,entity.getId(),
                    (float)entity.getX(),(float)entity.getY(),(float)entity.getZ(),entity.getYRot(),
                    RegimentDistantRenderPayload.classify(entity),unitAliases.getOrDefault(id,""),candidate.key()));
                if(entries.size()>=RegimentDistantRenderPayload.MAX)break outer;
            }
            // Send empty rosters as well, otherwise clients can retain vanished soldiers.
            PacketDistributor.sendToPlayer(viewer,new RegimentDistantRenderPayload(entries));
        }
    }
    private static List<Candidate> candidates(MinecraftServer server){
        List<Candidate> list=new ArrayList<>();
        list.addAll(PatrolManager.chunkloadTestCandidates(server));
        list.addAll(NpcKingdomManager.chunkloadTestCandidates(server));
        list.addAll(RegimentLab.chunkloadTestCandidates());
        return list;
    }
    private static void releaseAll(MinecraftServer server){
        for(var entry:HELD.entrySet())for(Chunk chunk:entry.getValue()){
            ServerLevel lvl=level(server,chunk.dimension());
            if(lvl!=null)TICKETS.forceChunk(lvl,owner(entry.getKey()),chunk.x(),chunk.z(),false,true);
        }
        HELD.clear();PINNED.clear();rejected=0;
    }
    static void clearSession(MinecraftServer server){
        RegimentLODInterest.clear();
        if(server!=null)releaseAll(server);
        else { HELD.clear();PINNED.clear();rejected=0; } // Headless audit: no world or ticket controller to release.
        enabled=false;radius=1;chunkBudget=96;regimentBudget=8;
        session=null;
    }
    private static void sendVirtualPositions(MinecraftServer server){
        for(ServerPlayer viewer:server.getPlayerList().getPlayers()){
            if(!RegimentLODInterest.wants(viewer,2))continue;
            List<RegimentVirtualLODTransfer.Company> companies=new ArrayList<>();
            PatrolManager.appendVirtualLOD(server,viewer,companies,2048);
            NpcKingdomManager.appendVirtualLOD(server,viewer,companies,2048);
            PacketDistributor.sendToPlayer(viewer,new RegimentVirtualLODTransfer(companies));
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        int now=event.getServer().getTickCount();
        if(now%20==0)sendVirtualPositions(event.getServer());
        if(now%20==0){
            if(enabled)refresh(event.getServer());
            sendDistantPositions(event.getServer());
        }
    }
}
