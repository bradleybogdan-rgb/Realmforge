package com.bannerclaim;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record AdminActionPayload(String action,String kingdom,int index,String argument) implements CustomPacketPayload {
 public static final Type<AdminActionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"admin_action"));
 public static final StreamCodec<RegistryFriendlyByteBuf,AdminActionPayload> STREAM_CODEC=StreamCodec.of(
 (b,p)->{b.writeUtf(p.action(),64);b.writeUtf(p.kingdom(),128);b.writeVarInt(p.index());b.writeUtf(p.argument(),128);},
 b->new AdminActionPayload(b.readUtf(64),b.readUtf(128),b.readVarInt(),b.readUtf(128)));
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
