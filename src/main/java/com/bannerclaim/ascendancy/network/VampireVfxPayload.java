package com.bannerclaim.ascendancy.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One-way, server-authored, transient Vampire visual instruction. No gameplay authority. */
public record VampireVfxPayload(int ownerId,int entityId,int kind,
                               double x,double y,double z,int ticks) implements CustomPacketPayload {
    public static final Type<VampireVfxPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","vampire_vfx"));
    public static final StreamCodec<RegistryFriendlyByteBuf,VampireVfxPayload> STREAM_CODEC=StreamCodec.of(
            (buf,msg)->{
                buf.writeVarInt(msg.ownerId());buf.writeVarInt(msg.entityId());
                buf.writeVarInt(msg.kind());
                buf.writeDouble(msg.x());buf.writeDouble(msg.y());buf.writeDouble(msg.z());
                buf.writeVarInt(msg.ticks());
            },
            buf->new VampireVfxPayload(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),
                    buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
