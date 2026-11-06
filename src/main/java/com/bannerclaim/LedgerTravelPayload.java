package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LedgerTravelPayload(String dimension, int x, int y, int z) implements CustomPacketPayload {
    public static final Type<LedgerTravelPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ledger_travel"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LedgerTravelPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> { buf.writeUtf(p.dimension); buf.writeInt(p.x); buf.writeInt(p.y); buf.writeInt(p.z); },
        buf -> new LedgerTravelPayload(buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
