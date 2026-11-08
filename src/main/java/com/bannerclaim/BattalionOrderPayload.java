package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server validates all selected regiment names and all battalion orders. */
public record BattalionOrderPayload(String action,int slot,List<String> regiments)
        implements CustomPacketPayload {
    public static final Type<BattalionOrderPayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"battalion_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BattalionOrderPayload> STREAM_CODEC=
        StreamCodec.of((buf,p)->{
            buf.writeUtf(p.action(),24);buf.writeVarInt(p.slot());
            buf.writeVarInt(p.regiments().size());
            for(String name:p.regiments())buf.writeUtf(name,64);
        },buf->{
            String actionName=buf.readUtf(24);
            int slot=buf.readVarInt(),size=buf.readVarInt();
            if(size<0||size>64)throw new IllegalArgumentException("Invalid battalion selection");
            List<String> names=new ArrayList<>(size);
            for(int i=0;i<size;i++)names.add(buf.readUtf(64));
            return new BattalionOrderPayload(actionName,slot,List.copyOf(names));
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
