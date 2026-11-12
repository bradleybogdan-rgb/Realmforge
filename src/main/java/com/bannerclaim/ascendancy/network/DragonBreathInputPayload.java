package com.bannerclaim.ascendancy.network;

import com.bannerclaim.ascendancy.ability.DragonbornRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Only key transitions travel over the wire. No client-authored duration or damage. */
public record DragonBreathInputPayload(boolean pressed) implements CustomPacketPayload {
    public static final Type<DragonBreathInputPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("bannerclaim","dragon_breath_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf,DragonBreathInputPayload> STREAM_CODEC =
        StreamCodec.of((buf,msg)->buf.writeBoolean(msg.pressed()),
                       buf->new DragonBreathInputPayload(buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer player,DragonBreathInputPayload input){
        DragonbornRuntime.breathInput(player,input.pressed());
    }
}
