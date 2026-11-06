package com.bannerclaim;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A player's own jurisdiction and locally observable village reception. */
public record TerritoryStatusPayload(String owner,String influence,String zone,boolean buildingAllowed,
                                     String villageName,String villageSentiment,int villageGoodwillHundredths,
                                     int villageFamiliarity) implements CustomPacketPayload {
    public static final Type<TerritoryStatusPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"territory_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf,TerritoryStatusPayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{
            buf.writeUtf(p.owner(),120);buf.writeUtf(p.influence(),120);buf.writeUtf(p.zone(),40);buf.writeBoolean(p.buildingAllowed());
            buf.writeUtf(p.villageName(),80);buf.writeUtf(p.villageSentiment(),60);
            buf.writeInt(p.villageGoodwillHundredths());buf.writeVarInt(p.villageFamiliarity());
        },
        buf->new TerritoryStatusPayload(buf.readUtf(120),buf.readUtf(120),buf.readUtf(40),buf.readBoolean(),
            buf.readUtf(80),buf.readUtf(60),Math.max(-10000,Math.min(10000,buf.readInt())),
            Math.max(0,Math.min(100,buf.readVarInt()))));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
