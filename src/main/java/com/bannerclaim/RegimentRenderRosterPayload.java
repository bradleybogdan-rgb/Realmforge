package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client rendering metadata only. Never changes entity ownership or simulation. */
public record RegimentRenderRosterPayload(List<UUID> soldierIds) implements CustomPacketPayload {
    public static final int MAX = 4096;
    public static final Type<RegimentRenderRosterPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "render_regiment_roster"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentRenderRosterPayload> STREAM_CODEC = StreamCodec.of(
        (b,p)->{
            int count=Math.min(MAX,p.soldierIds().size());
            b.writeVarInt(count);
            for(int i=0;i<count;i++)b.writeUUID(p.soldierIds().get(i));
        },
        b->{
            int n=b.readVarInt();
            if(n<0 || n>MAX)throw new IllegalArgumentException("Invalid render roster size "+n);
            List<UUID> ids=new ArrayList<>(n);
            for(int i=0;i<n;i++)ids.add(b.readUUID());
            return new RegimentRenderRosterPayload(ids);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
