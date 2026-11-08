package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Small summary of the player's persistent battalion slots, no soldier roster. */
public record BattalionSnapshotPayload(List<Slot> slots) implements CustomPacketPayload {
    public record Slot(int number,int members,String dimension){}
    public static final Type<BattalionSnapshotPayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"battalion_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BattalionSnapshotPayload> STREAM_CODEC=
        StreamCodec.of((buf,p)->{
            buf.writeVarInt(p.slots().size());
            for(Slot s:p.slots()){
                buf.writeVarInt(s.number());buf.writeVarInt(s.members());
                buf.writeUtf(s.dimension(),128);
            }
        },buf->{
            int n=buf.readVarInt();
            if(n<0||n>6)throw new IllegalArgumentException("Invalid battalion slots");
            List<Slot> slots=new ArrayList<>(n);
            for(int i=0;i<n;i++)slots.add(new Slot(buf.readVarInt(),buf.readVarInt(),buf.readUtf(128)));
            return new BattalionSnapshotPayload(slots);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
