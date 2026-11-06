package com.bannerclaim;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record IntrigueActionPayload(String operation, String dimension, int x, int y, int z) implements CustomPacketPayload {
 public static final Type<IntrigueActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"intrigue_action"));
 public static final StreamCodec<RegistryFriendlyByteBuf,IntrigueActionPayload> STREAM_CODEC = StreamCodec.of(
 (buf,p)->{buf.writeUtf(p.operation(),16);buf.writeUtf(p.dimension(),128);buf.writeInt(p.x());buf.writeInt(p.y());buf.writeInt(p.z());},
 buf->new IntrigueActionPayload(buf.readUtf(16),buf.readUtf(128),buf.readInt(),buf.readInt(),buf.readInt()));
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
