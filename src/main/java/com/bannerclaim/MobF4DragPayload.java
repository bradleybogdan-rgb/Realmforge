package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Start/end coordinates of an actual HYW formation drag. */
public record MobF4DragPayload(List<UUID> ids,BlockPos start,BlockPos end,boolean queue,float facing)
    implements CustomPacketPayload {
    public static final Type<MobF4DragPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"mob_f4_drag"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MobF4DragPayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{
            buf.writeVarInt(Math.min(p.ids().size(),40));
            for(int i=0;i<Math.min(p.ids().size(),40);i++)buf.writeUUID(p.ids().get(i));
            buf.writeBlockPos(p.start());buf.writeBlockPos(p.end());buf.writeBoolean(p.queue());buf.writeFloat(p.facing());
        },
        buf->{
            int n=buf.readVarInt();if(n<0||n>40)throw new IllegalArgumentException("Invalid F4 formation selection");
            List<UUID> ids=new ArrayList<>(n);for(int i=0;i<n;i++)ids.add(buf.readUUID());
            return new MobF4DragPayload(ids,buf.readBlockPos(),buf.readBlockPos(),buf.readBoolean(),buf.readFloat());
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer sender,MobF4DragPayload payload){MobUnitBridge.applyDraggedFormation(sender,payload);}
}
