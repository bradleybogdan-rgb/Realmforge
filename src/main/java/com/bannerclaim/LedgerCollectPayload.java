package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Empty dimension means collect all eligible holdings. */
public record LedgerCollectPayload(String dimension, int x, int y, int z) implements CustomPacketPayload {
    public static final Type<LedgerCollectPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ledger_collect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LedgerCollectPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> { buf.writeUtf(p.dimension); buf.writeInt(p.x); buf.writeInt(p.y); buf.writeInt(p.z); },
        buf -> new LedgerCollectPayload(buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt()));
    public static LedgerCollectPayload all() { return new LedgerCollectPayload("", 0, 0, 0); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
