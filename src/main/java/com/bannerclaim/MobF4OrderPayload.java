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

/** HYWs F4 command mirror, checked independently for ownership on the server. */
public record MobF4OrderPayload(String command,List<UUID> ids,BlockPos pos,int targetId,boolean queue) implements CustomPacketPayload {
    public static final Type<MobF4OrderPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"mob_f4_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MobF4OrderPayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{buf.writeUtf(p.command(),24);buf.writeVarInt(Math.min(p.ids().size(),40));
            for(int i=0;i<Math.min(p.ids().size(),40);i++)buf.writeUUID(p.ids().get(i));
            buf.writeBlockPos(p.pos());buf.writeVarInt(p.targetId());buf.writeBoolean(p.queue());},
        buf->{String cmd=buf.readUtf(24);int n=buf.readVarInt();if(n<0||n>40)throw new IllegalArgumentException("Invalid F4 unit selection");
            List<UUID> ids=new ArrayList<>(n);for(int i=0;i<n;i++)ids.add(buf.readUUID());
            return new MobF4OrderPayload(cmd,ids,buf.readBlockPos(),buf.readVarInt(),buf.readBoolean());});
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer sender,MobF4OrderPayload order){MobUnitBridge.applyF4(sender,order);}
}
