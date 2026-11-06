package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bounded positions for currently loaded physical soldiers regardless of
 * their vanilla entity tracking/render range or the optional chunkloader. */
public record RegimentDistantRenderPayload(List<Entry> soldiers) implements CustomPacketPayload {
    static final int MAX=512;
    public record Entry(UUID id,int entityId,float x,float y,float z,float yaw,int kind,String unitId,String regimentId){}
    // Coarse silhouettes can be rendered on a client that has NEVER seen this entity.
    // A captured model is still preferred if that particular appearance is cached.
    static int classify(Entity entity){
        if(entity.isPassenger() || entity.getPassengers().stream().anyMatch(e->e instanceof LivingEntity))return 2;
        if(entity instanceof LivingEntity living){
            var stack=living.getMainHandItem();
            if(stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem)return 1;
        }
        String type=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        if(type.contains("horse")||type.contains("caval")||type.contains("mounted"))return 2;
        if(type.contains("cannon")||type.contains("artillery")||type.contains("trebuchet")||type.contains("ballista"))return 3;
        return 0;
    }
    public static final Type<RegimentDistantRenderPayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_distant_render_test"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentDistantRenderPayload> STREAM_CODEC=StreamCodec.of(
        (buf,payload)->{
            int count=Math.min(MAX,payload.soldiers().size());
            buf.writeVarInt(count);
            for(int i=0;i<count;i++){
                Entry e=payload.soldiers().get(i);
                buf.writeUUID(e.id());buf.writeVarInt(e.entityId());
                buf.writeFloat(e.x());buf.writeFloat(e.y());buf.writeFloat(e.z());buf.writeFloat(e.yaw());buf.writeByte(e.kind());buf.writeUtf(e.unitId(),128);buf.writeUtf(e.regimentId(),128);
            }
        },buf->{
            int count=buf.readVarInt();
            if(count<0 || count>MAX)throw new IllegalArgumentException("Invalid distant LOD soldier count "+count);
            List<Entry> entries=new ArrayList<>(count);
            for(int i=0;i<count;i++)entries.add(new Entry(buf.readUUID(),buf.readVarInt(),
                buf.readFloat(),buf.readFloat(),buf.readFloat(),buf.readFloat(),buf.readUnsignedByte(),buf.readUtf(128),buf.readUtf(128)));
            return new RegimentDistantRenderPayload(entries);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
