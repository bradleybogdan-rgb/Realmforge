package com.bannerclaim.ascendancy.network;

import com.bannerclaim.ascendancy.ability.VampireAdvanced;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Small, bounded movement request. Never accepts a mob UUID, damage, or position. */
public record PossessionInputPayload(float yaw, byte forward, byte strafe, boolean attack) implements CustomPacketPayload {
    public static final Type<PossessionInputPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("bannerclaim","possession_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PossessionInputPayload> STREAM_CODEC = StreamCodec.of(
        (buf,msg)-> {buf.writeFloat(msg.yaw());buf.writeByte(msg.forward());buf.writeByte(msg.strafe());buf.writeBoolean(msg.attack());},
        buf -> new PossessionInputPayload(buf.readFloat(),buf.readByte(),buf.readByte(),buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer player, PossessionInputPayload input) {
        if(!Float.isFinite(input.yaw()) || input.forward() < -1 || input.forward() > 1 ||
                input.strafe() < -1 || input.strafe() > 1)return;
        VampireAdvanced.steerPossessed(player,input.yaw(),input.forward(),input.strafe(),input.attack());
    }
}
