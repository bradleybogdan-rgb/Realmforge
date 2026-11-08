package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Small bounded roster of deployed companies in the player's current dimension. */
public record RegimentSyncPayload(List<Entry> companies) implements CustomPacketPayload {
    public record Entry(UUID id,String name,double x,double y,double z,int soldiers,boolean shared,double heading,int columns,int rows,String role,String formation,String heraldry) {}
    public static final Type<RegimentSyncPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentSyncPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{b.writeVarInt(p.companies().size());for(Entry e:p.companies()){
            b.writeUUID(e.id());b.writeUtf(e.name(),48);b.writeDouble(e.x());b.writeDouble(e.y());b.writeDouble(e.z());b.writeVarInt(e.soldiers());b.writeBoolean(e.shared());b.writeDouble(e.heading());b.writeVarInt(e.columns());b.writeVarInt(e.rows());b.writeUtf(e.role(),24);b.writeUtf(e.formation(),32);b.writeUtf(e.heraldry(),128);
        }},
        b->{int n=b.readVarInt();if(n<0||n>128)throw new IllegalArgumentException("Too many regiment markers");
            List<Entry> entries=new ArrayList<>(n);for(int i=0;i<n;i++)entries.add(new Entry(b.readUUID(),b.readUtf(48),b.readDouble(),b.readDouble(),b.readDouble(),b.readVarInt(),b.readBoolean(),b.readDouble(),b.readVarInt(),b.readVarInt(),b.readUtf(24),b.readUtf(32),b.readUtf(128)));
            return new RegimentSyncPayload(entries);});
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
