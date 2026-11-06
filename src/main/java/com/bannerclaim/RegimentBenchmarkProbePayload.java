package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client requests server tick statistics. Never changes world state. */
public record RegimentBenchmarkProbePayload(int requestId) implements CustomPacketPayload {
    public static final Type<RegimentBenchmarkProbePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"benchmark_probe"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentBenchmarkProbePayload> STREAM_CODEC = StreamCodec.of(
        (buf,p)->buf.writeVarInt(p.requestId()), buf->new RegimentBenchmarkProbePayload(buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
