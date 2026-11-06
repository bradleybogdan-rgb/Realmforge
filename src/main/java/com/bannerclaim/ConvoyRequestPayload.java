package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ConvoyRequestPayload() implements CustomPacketPayload {
    public static final Type<ConvoyRequestPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "convoy_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConvoyRequestPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {}, buf -> new ConvoyRequestPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
