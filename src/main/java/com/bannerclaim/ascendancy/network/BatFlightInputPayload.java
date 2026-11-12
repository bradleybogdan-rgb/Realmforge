package com.bannerclaim.ascendancy.network;

import com.bannerclaim.ascendancy.ability.VampireAdvanced;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Server validates bounded movement input, never client positions or damage. */
public record BatFlightInputPayload(byte forward,byte strafe,byte climb,float yaw)
        implements CustomPacketPayload {
    public static final Type<BatFlightInputPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","bat_flight_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BatFlightInputPayload> STREAM_CODEC=StreamCodec.of(
            (buf,msg)->{
                buf.writeByte(msg.forward());buf.writeByte(msg.strafe());
                buf.writeByte(msg.climb());buf.writeFloat(msg.yaw());
            },
            buf->new BatFlightInputPayload(buf.readByte(),buf.readByte(),buf.readByte(),buf.readFloat()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer player,BatFlightInputPayload msg){
        if(!Float.isFinite(msg.yaw())||msg.forward()<-1||msg.forward()>1
                ||msg.strafe()<-1||msg.strafe()>1||msg.climb()<-1||msg.climb()>1)return;
        VampireAdvanced.steerBat(player,msg.forward(),msg.strafe(),msg.climb(),msg.yaw());
    }
}
