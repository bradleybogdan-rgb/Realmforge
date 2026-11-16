package com.bannerclaim;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative order: the client supplies intent, never trusted membership. */
public record RegimentCommandPayload(UUID company, String action, BlockPos destination) implements CustomPacketPayload {
    public static final Type<RegimentCommandPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_command"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentCommandPayload> STREAM_CODEC = StreamCodec.of(
        (b,p)->{b.writeUUID(p.company());b.writeUtf(p.action(),192);b.writeBlockPos(p.destination());},
        b->new RegimentCommandPayload(b.readUUID(),b.readUtf(192),b.readBlockPos()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer player,RegimentCommandPayload p){
        if (!V254TargetRules.handle(player, p) && !UnifiedWheelServer.handle(player, p)) {
            RegimentCommandBridge.command(player, p);
        }
    }
}
