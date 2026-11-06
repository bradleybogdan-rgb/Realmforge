package com.bannerclaim;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record LocalReputationActionPayload(String action,String village,int expectedCost) implements CustomPacketPayload {
    public static final Type<LocalReputationActionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"local_reputation_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf,LocalReputationActionPayload> STREAM_CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.action,16);b.writeUtf(p.village,36);b.writeVarInt(p.expectedCost);},b->new LocalReputationActionPayload(b.readUtf(16),b.readUtf(36),b.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}


