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
public record ProgressSync(String primary, String archetype, int points, int blood, boolean feeding, boolean bonded, boolean rushing, boolean carrying, List<String> unlocked, List<String> dragonDiscoveries) implements CustomPacketPayload {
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
            buf.writeVarInt(msg.dragonDiscoveries.size());
            for (String clue : msg.dragonDiscoveries) buf.writeUtf(clue, 64);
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
            int clues = buf.readVarInt();
            if (clues < 0 || clues > 16) throw new IllegalArgumentException("Invalid Codex discovery count: " + clues);
            List<String> discovered = new ArrayList<>(clues);
            for (int i = 0; i < clues; i++) discovered.add(buf.readUtf(64));
            return new ProgressSync(primary, archetype, points, blood, feeding, bonded, rushing,
                carrying, List.copyOf(unlocked), List.copyOf(discovered));
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("4");
        registrar.playToClient(TYPE, STREAM_CODEC, (payload, context) ->
            context.enqueueWork(() -> com.bannerclaim.ascendancy.client.ClientProgress.receive(payload)));
        registrar.playToServer(DragonBreathInputPayload.TYPE, DragonBreathInputPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if(context.player() instanceof ServerPlayer player)
                    DragonBreathInputPayload.handle(player,payload);
            }));
        registrar.playToServer(PossessionInputPayload.TYPE, PossessionInputPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if(context.player() instanceof ServerPlayer player) PossessionInputPayload.handle(player,payload);
            }));
    }
    public static void send(ServerPlayer player) {
        Progress p = Progress.load(player);
        PacketDistributor.sendToPlayer(player, new ProgressSync(p.primary, p.archetype, p.points, p.blood, VampireAbilities.isFeeding(player), VampireAbilities.isBonded(player), VampireForce.rushing(player), VampireForce.carrying(player), List.copyOf(p.unlocked), List.copyOf(p.dragonDiscoveries)));
    }
}
