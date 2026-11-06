package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only the owner's currently deployed, actual vanilla mob identities. */
public record MobF4SyncPayload(List<UUID> ids) implements CustomPacketPayload {
    public static final Type<MobF4SyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"mob_f4_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MobF4SyncPayload> STREAM_CODEC = StreamCodec.of(
        (buf,p)->{
            buf.writeVarInt(Math.min(512,p.ids().size()));
            for (int i=0;i<Math.min(512,p.ids().size());i++)buf.writeUUID(p.ids().get(i));
        },
        buf->{int count=buf.readVarInt();if(count<0||count>512)throw new IllegalArgumentException("Invalid mob sync size");
            List<UUID> ids=new ArrayList<>(count);for(int i=0;i<count;i++)ids.add(buf.readUUID());
            return new MobF4SyncPayload(ids);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
