package com.bannerclaim.ascendancy.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authored positions for cosmetic bat groups and the stationary Veil vortex.
 * kind 1 = tame swarm, kind 2 = Veil, kind 3 = Slam carry count.
 * life 0 removes the effect on clients. Index is 0..4 for swarm, 0 otherwise.
 */
public record BatArtsVisualPayload(int ownerId,byte kind,byte index,double x,double y,double z,
                                   byte flags,int life) implements CustomPacketPayload {
    public static final Type<BatArtsVisualPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","bat_arts_visual"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BatArtsVisualPayload> STREAM_CODEC=StreamCodec.of(
            (buf,m)->{
                buf.writeVarInt(m.ownerId());buf.writeByte(m.kind());buf.writeByte(m.index());
                buf.writeDouble(m.x());buf.writeDouble(m.y());buf.writeDouble(m.z());
                buf.writeByte(m.flags());buf.writeVarInt(m.life());
            },
            buf->new BatArtsVisualPayload(buf.readVarInt(),buf.readByte(),buf.readByte(),
                    buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readByte(),buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
