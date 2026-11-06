package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PatrolPacket(String action, String name, String dimension, int x, int y, int z) implements CustomPacketPayload {
    public static final Type<PatrolPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "patrol_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatrolPacket> STREAM_CODEC = StreamCodec.of(
        (b,p) -> { b.writeUtf(p.action(), 24); b.writeUtf(p.name(), 160); b.writeUtf(p.dimension(), 128); b.writeInt(p.x()); b.writeInt(p.y()); b.writeInt(p.z()); },
        b -> new PatrolPacket(b.readUtf(24), b.readUtf(160), b.readUtf(128), b.readInt(), b.readInt(), b.readInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
