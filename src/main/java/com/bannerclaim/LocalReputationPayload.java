package com.bannerclaim;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record LocalReputationPayload(String id,String village,String status,double goodwill,int rate,int service,int required,int bribeCost,boolean canServe,List<String> titles) implements CustomPacketPayload {
    public static final Type<LocalReputationPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"local_reputation"));
    public static final StreamCodec<RegistryFriendlyByteBuf,LocalReputationPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeUtf(p.id,36);b.writeUtf(p.village,140);b.writeUtf(p.status,300);b.writeDouble(p.goodwill);b.writeVarInt(p.rate);b.writeVarInt(p.service);b.writeVarInt(p.required);b.writeVarInt(p.bribeCost);b.writeBoolean(p.canServe);b.writeVarInt(p.titles.size());for(String title:p.titles)b.writeUtf(title,180);
    },b->{String id=b.readUtf(36),village=b.readUtf(140),status=b.readUtf(300);double goodwill=b.readDouble();int rate=b.readVarInt(),service=b.readVarInt(),required=b.readVarInt(),cost=b.readVarInt();boolean canServe=b.readBoolean();int count=b.readVarInt();if(count<0||count>3)throw new IllegalArgumentException("Invalid local-title count");List<String> titles=new ArrayList<>();for(int i=0;i<count;i++)titles.add(b.readUtf(180));return new LocalReputationPayload(id,village,status,goodwill,rate,service,required,cost,canServe,List.copyOf(titles));});
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}


