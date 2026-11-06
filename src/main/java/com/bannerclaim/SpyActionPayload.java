package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SpyActionPayload(String action,String target,String topic,String report) implements CustomPacketPayload {
    public static final Type<SpyActionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"spy_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf,SpyActionPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{b.writeUtf(p.action,16);b.writeUtf(p.target,80);b.writeUtf(p.topic,24);b.writeUtf(p.report,36);},
        b->new SpyActionPayload(b.readUtf(16),b.readUtf(80),b.readUtf(24),b.readUtf(36)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
