package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A journal request has no target parameters: the server returns only the player's learned facts. */
public record ChronicleRequestPayload() implements CustomPacketPayload {
    public static final Type<ChronicleRequestPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "chronicle_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChronicleRequestPayload> STREAM_CODEC =
        StreamCodec.of((buf, payload) -> {}, buf -> new ChronicleRequestPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
