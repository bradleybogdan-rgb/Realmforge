package com.bannerclaim.ascendancy.lich;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LichHudPayload(int coherence,int finish,int reserve,int echoes,float debt,boolean tethered,boolean fractured)
        implements CustomPacketPayload {
    public static final Type<LichHudPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim","lich_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf,LichHudPayload> CODEC=StreamCodec.of((buf,data)->{
        buf.writeByte(data.coherence);buf.writeByte(data.finish);buf.writeByte(data.reserve);buf.writeByte(data.echoes);
        buf.writeFloat(data.debt);buf.writeBoolean(data.tethered);buf.writeBoolean(data.fractured);
    },buf->new LichHudPayload(buf.readUnsignedByte(),buf.readUnsignedByte(),buf.readUnsignedByte(),buf.readUnsignedByte(),
            buf.readFloat(),buf.readBoolean(),buf.readBoolean()));

    @Override public Type<LichHudPayload> type(){return TYPE;}
}
