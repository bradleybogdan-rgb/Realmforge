package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Arms one Xaero map click after the player elects to establish a Ledger holding. */
public record HoldSelectionPayload(String name,String dimension) implements CustomPacketPayload {
    public static final Type<HoldSelectionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"holding_map_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf,HoldSelectionPayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{buf.writeUtf(p.name(),32);buf.writeUtf(p.dimension(),128);},
        buf->new HoldSelectionPayload(buf.readUtf(32),buf.readUtf(128)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
