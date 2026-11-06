package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Clients explicitly opt into expensive remote regiment snapshot streams. */
public record RegimentLODInterestPayload(int flags) implements CustomPacketPayload {
    public static final Type<RegimentLODInterestPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"lod_interest"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentLODInterestPayload> STREAM_CODEC = StreamCodec.of(
        (buf,p)->buf.writeVarInt(p.flags()&3),buf->new RegimentLODInterestPayload(buf.readVarInt()&3));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
