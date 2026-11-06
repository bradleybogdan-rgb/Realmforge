package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Five or fewer temporary Hundred Years War craftsmen per *loaded* active worksite.
 * Worker ids and home slots persist on the entities themselves; we scan only the
 * naturally loaded worksite and never create chunk tickets. Deaths do not change
 * completion speed or military balance. */
@EventBusSubscriber(modid=BannerClaim.MODID)
public final class ConstructionCrew {
    private static final String SITE_TAG="BannerClaimConstructionSite";
    private static final String SLOT_TAG="BannerClaimConstructionWorkerSlot";
    private static final ResourceLocation CRAFTSMAN=ResourceLocation.fromNamespaceAndPath("hundred_years_war","craftsman");
    private static final HashMap<String,HashSet<UUID>> liveWorkers=new HashMap<>();
    private ConstructionCrew(){}

    record Worksite(String id,String dimension,int x,int z,String kingdom,UUID playerOwner){}
    static int countFor(String id){return 1+Math.floorMod(id.hashCode(),5);}
    static boolean isActive(MinecraftServer server,String id){
        return NpcKingdomManager.activeConstructionSite(server,id)||PlayerHoldingConstruction.activeSite(server,id);
    }
    private static ServerLevel level(MinecraftServer server,String dim){
        ResourceLocation key=ResourceLocation.tryParse(dim);
        return key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
    }
    /** If the site was completed/destroyed while its chunk was unloaded, the
     * persisted entity is invalidated before being allowed back into the world. */
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        Entity entity=event.getEntity();String id=entity.getPersistentData().getString(SITE_TAG);
        if(id.isBlank())return;
        if(!isActive(level.getServer(),id)){
            entity.discard();return;
        }
        liveWorkers.computeIfAbsent(id,key->new HashSet<>()).add(entity.getUUID());
    }
    static void retire(MinecraftServer server,String siteId){
        HashSet<UUID> ids=liveWorkers.remove(siteId);
        if(ids==null)return;
        for(ServerLevel level:server.getAllLevels())for(UUID id:ids){
            Entity worker=level.getEntity(id);
            if(worker!=null&&siteId.equals(worker.getPersistentData().getString(SITE_TAG)))worker.discard();
        }
    }
    static void clearSession(){liveWorkers.clear();}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        MinecraftServer server=event.getServer();
        if(server.getTickCount()%100!=0)return;
        ArrayList<Worksite> sites=new ArrayList<>();
        NpcKingdomManager.addConstructionWorksites(server,sites);
        PlayerHoldingConstruction.addConstructionWorksites(server,sites);
        Set<String> active=new HashSet<>();for(Worksite site:sites)active.add(site.id());
        for(String tracked:List.copyOf(liveWorkers.keySet()))if(!active.contains(tracked))retire(server,tracked);
        if(sites.isEmpty())return;
        EntityType<?> type=BuiltInRegistries.ENTITY_TYPE.getOptional(CRAFTSMAN).orElse(null);
        if(type==null)return; // HYW is an optional dependency; don't crash without it.
        for(Worksite site:sites){
            ServerLevel level=level(server,site.dimension());
            if(level==null||!level.hasChunk(site.x()>>4,site.z()>>4))continue;
            int count=countFor(site.id());boolean[] occupied=new boolean[count];
            AABB area=new AABB(site.x()-32,level.getMinBuildHeight(),site.z()-32,
                site.x()+33,level.getMaxBuildHeight(),site.z()+33);
            for(Entity worker:level.getEntities((Entity)null,area,entity->site.id().equals(entity.getPersistentData().getString(SITE_TAG)))){
                int slot=worker.getPersistentData().getInt(SLOT_TAG);
                if(slot<0||slot>=count||occupied[slot]){
                    worker.discard();continue;
                }
                occupied[slot]=true;liveWorkers.computeIfAbsent(site.id(),key->new HashSet<>()).add(worker.getUUID());
            }
            for(int slot=0;slot<count;slot++)if(!occupied[slot]){
                Entity entity=type.create(level);if(!(entity instanceof Mob mob))continue;
                // Derive stable positions and counts from site/slot, not every tick.
                int shift=Math.floorMod(site.id().hashCode()+slot*7919,21);
                int x=site.x()-10+shift,z=site.z()-10+Math.floorMod(shift*13+slot*7,21);
                if(!level.hasChunk(x>>4,z>>4))continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                BlockPos pos=new BlockPos(x,y,z);
                if(!level.getFluidState(pos).isEmpty()||!level.getBlockState(pos.below()).isSolid())continue;
                entity.moveTo(x+.5,y,z+.5,(float)(slot*67),0);
                entity.getPersistentData().putString(SITE_TAG,site.id());
                entity.getPersistentData().putInt(SLOT_TAG,slot);
                entity.getPersistentData().putString("BannerClaimWorksiteKingdom",site.kingdom());
                if(site.playerOwner()!=null){
                    entity.getPersistentData().putUUID("BannerClaimWorkerOwner",site.playerOwner());
                    try{entity.getClass().getMethod("setOwnerUUID",UUID.class).invoke(entity,site.playerOwner());}
                    catch(ReflectiveOperationException ignored){}
                }
                if(mob instanceof net.minecraft.world.entity.PathfinderMob wanderer)
                    wanderer.restrictTo(new BlockPos(site.x(),y,site.z()),18);
                mob.setPersistenceRequired();
                if(level.addFreshEntity(entity))liveWorkers.computeIfAbsent(site.id(),key->new HashSet<>()).add(entity.getUUID());
            }
        }
    }
}
