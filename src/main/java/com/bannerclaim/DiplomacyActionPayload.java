package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DiplomacyActionPayload(String action, String value) implements CustomPacketPayload {
    public static final Type<DiplomacyActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "diplomacy_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DiplomacyActionPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> { buf.writeUtf(p.action, 32); buf.writeUtf(p.value, 128); },
        buf -> new DiplomacyActionPayload(buf.readUtf(32), buf.readUtf(128)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
