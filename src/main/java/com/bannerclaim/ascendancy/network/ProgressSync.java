package com.bannerclaim.ascendancy.network;

import com.bannerclaim.ascendancy.Ascendancy;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.ability.VampireAbilities;
import com.bannerclaim.ascendancy.ability.VampireForce;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.ArrayList;
import java.util.List;

/** Server-authoritative, bounded progression snapshot. The client never decides ownership. */
public record ProgressSync(String primary, String archetype, int points, int blood, boolean feeding, boolean bonded, boolean rushing, boolean carrying, List<String> unlocked) implements CustomPacketPayload {
    public static final Type<ProgressSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Ascendancy.MODID, "progress_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProgressSync> STREAM_CODEC = StreamCodec.of(
        (buf, msg) -> {
            buf.writeUtf(msg.primary, 64);
            buf.writeUtf(msg.archetype, 64);
            buf.writeVarInt(msg.points);
            buf.writeVarInt(msg.blood);
            buf.writeBoolean(msg.feeding);
            buf.writeBoolean(msg.bonded);
            buf.writeBoolean(msg.rushing);
            buf.writeBoolean(msg.carrying);
            buf.writeVarInt(msg.unlocked.size());
            for (String skill : msg.unlocked) buf.writeUtf(skill, 128);
        },
        buf -> {
            String primary = buf.readUtf(64);
            String archetype = buf.readUtf(64);
            int points = buf.readVarInt();
            int blood = buf.readVarInt();
            boolean feeding = buf.readBoolean();
            boolean bonded = buf.readBoolean();
            boolean rushing = buf.readBoolean();
            boolean carrying = buf.readBoolean();
            int count = buf.readVarInt();
            if (count < 0 || count > 2048) throw new IllegalArgumentException("Invalid Ascendancy skill count: " + count);
            List<String> unlocked = new ArrayList<>(count);
            for (int i = 0; i < count; i++) unlocked.add(buf.readUtf(128));
            return new ProgressSync(primary, archetype, points, blood, feeding, bonded, rushing, carrying, List.copyOf(unlocked));
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("12");
        com.bannerclaim.ascendancy.dragonborn.DragonPackets.register(registrar);
        com.bannerclaim.ascendancy.dragonborn.DragonCodexNetwork.register(registrar);
        registrar.playToClient(com.bannerclaim.ascendancy.lich.LichHudPayload.TYPE,com.bannerclaim.ascendancy.lich.LichHudPayload.CODEC,
            (payload,context)->context.enqueueWork(() -> com.bannerclaim.ascendancy.lich.LichClient.receive(payload)));
        registrar.playToClient(com.bannerclaim.ascendancy.lycanthrope.LycanthropeVisual.TYPE,com.bannerclaim.ascendancy.lycanthrope.LycanthropeVisual.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() -> com.bannerclaim.ascendancy.lycanthrope.LycanthropeClient.receive(payload)));
        registrar.playToClient(TYPE, STREAM_CODEC, (payload, context) ->
            context.enqueueWork(() -> com.bannerclaim.ascendancy.client.ClientProgress.receive(payload)));
        registrar.playToClient(VampireVfxPayload.TYPE,VampireVfxPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() ->
                com.bannerclaim.ascendancy.client.VampireEffectsClient.receive(payload)));
        registrar.playToClient(VampireAbilityHudPayload.TYPE,VampireAbilityHudPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() ->
                com.bannerclaim.ascendancy.client.VampireAbilityHudClient.receive(payload)));
        registrar.playToClient(BatArtsVisualPayload.TYPE,BatArtsVisualPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() ->
                com.bannerclaim.ascendancy.client.BatArtsClient.receive(payload)));
        registrar.playToClient(BatDiveBurstPayload.TYPE,BatDiveBurstPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() ->
                com.bannerclaim.ascendancy.client.BatSwarmClient.receive(payload)));
        registrar.playToClient(BatFormStatePayload.TYPE,BatFormStatePayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() ->
                com.bannerclaim.ascendancy.client.BatSwarmClient.receive(payload)));
        registrar.playToServer(BatFlightInputPayload.TYPE,BatFlightInputPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(() -> {
                if(context.player() instanceof ServerPlayer player)BatFlightInputPayload.handle(player,payload);
            }));
        registrar.playToServer(PossessionInputPayload.TYPE, PossessionInputPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if(context.player() instanceof ServerPlayer player) PossessionInputPayload.handle(player,payload);
            }));
    }
    public static void send(ServerPlayer player) {
        Progress p = Progress.load(player);
        PacketDistributor.sendToPlayer(player, new ProgressSync(p.primary, p.archetype, p.points, p.blood, VampireAbilities.isFeeding(player), VampireAbilities.isBonded(player), VampireForce.rushing(player), VampireForce.carrying(player), List.copyOf(p.unlocked)));
        // Successful casts immediately refresh the cooldown/action indicators.
        com.bannerclaim.ascendancy.ability.VampireAbilityHudServer.send(player);
    }
}
