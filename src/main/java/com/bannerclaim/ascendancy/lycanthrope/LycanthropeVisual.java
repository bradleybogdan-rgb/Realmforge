package com.bannerclaim.ascendancy.lycanthrope;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-sent form and HUD state. Never accepted as input. */
public record LycanthropeVisual(int entityId, byte form, byte mode, byte coat,
                              byte stamina, byte moon, boolean night) implements CustomPacketPayload {
    public static final Type<LycanthropeVisual> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","lycanthrope_visual"));
    public static final StreamCodec<RegistryFriendlyByteBuf,LycanthropeVisual> STREAM_CODEC = StreamCodec.of(
            (buf,p)->{
                buf.writeVarInt(p.entityId());buf.writeByte(p.form());buf.writeByte(p.mode());buf.writeByte(p.coat());
                buf.writeByte(p.stamina());buf.writeByte(p.moon());buf.writeBoolean(p.night());
            },buf->new LycanthropeVisual(buf.readVarInt(),buf.readByte(),buf.readByte(),
                    buf.readByte(),buf.readByte(),buf.readByte(),buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
