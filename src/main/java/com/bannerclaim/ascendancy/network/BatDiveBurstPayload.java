package com.bannerclaim.ascendancy.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authoritative single-shot cosmetic bat scatter at a confirmed ground impact. */
public record BatDiveBurstPayload(int playerId,double x,double y,double z)
        implements CustomPacketPayload {
    public static final Type<BatDiveBurstPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","bat_dive_burst"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BatDiveBurstPayload> STREAM_CODEC=
            StreamCodec.of(
                    (buf,msg)->{buf.writeVarInt(msg.playerId());buf.writeDouble(msg.x());
                        buf.writeDouble(msg.y());buf.writeDouble(msg.z());},
                    buf->new BatDiveBurstPayload(buf.readVarInt(),buf.readDouble(),
                            buf.readDouble(),buf.readDouble()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
