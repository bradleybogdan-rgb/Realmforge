package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client requests only. The server revalidates ownership, affordability,
 * capacities, charters, building levels and Great Work global uniqueness. */
public record InfrastructureActionPayload(String dimension,int x,int y,int z,
                                          String category,String action,String charter)
    implements CustomPacketPayload {
    public static final Type<InfrastructureActionPayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"infrastructure_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf,InfrastructureActionPayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{buf.writeUtf(p.dimension,256);buf.writeInt(p.x);buf.writeInt(p.y);buf.writeInt(p.z);
            buf.writeUtf(p.category,48);buf.writeUtf(p.action,24);buf.writeUtf(p.charter,48);},
        buf->new InfrastructureActionPayload(buf.readUtf(256),buf.readInt(),buf.readInt(),buf.readInt(),
            buf.readUtf(48),buf.readUtf(24),buf.readUtf(48)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
