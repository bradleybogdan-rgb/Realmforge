package com.bannerclaim.ascendancy.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only the server declares whether a player is rendered as a flock. */
public record BatFormStatePayload(int playerId,boolean active) implements CustomPacketPayload {
    public static final Type<BatFormStatePayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","bat_form_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BatFormStatePayload> STREAM_CODEC=StreamCodec.of(
            (buf,msg)->{buf.writeVarInt(msg.playerId());buf.writeBoolean(msg.active());},
            buf->new BatFormStatePayload(buf.readVarInt(),buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
