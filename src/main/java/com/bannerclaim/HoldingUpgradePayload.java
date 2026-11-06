package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HoldingUpgradePayload(String dimension, int x, int y, int z, String upgrade) implements CustomPacketPayload {
    public static final Type<HoldingUpgradePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "holding_upgrade"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoldingUpgradePayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> { buf.writeUtf(p.dimension); buf.writeInt(p.x); buf.writeInt(p.y); buf.writeInt(p.z); buf.writeUtf(p.upgrade); },
        buf -> new HoldingUpgradePayload(buf.readUtf(256), buf.readInt(), buf.readInt(), buf.readInt(),buf.readUtf(32)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
