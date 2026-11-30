package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Read-only server-authoritative Dragonborn Codex snapshots for the native multiplayer screen. */
public final class DragonCodexNetwork {
    private static final Map<UUID, Long> LAST_REQUEST = new HashMap<>();
    private static final int REQUEST_COOLDOWN_TICKS = 10;
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragon_codex_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
                StreamCodec.of((buf, value) -> {}, buf -> new Request());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(String primary, String archetype, boolean hasDesk, String deskDimension,
            int deskX, int deskY, int deskZ, boolean deskNearby, int chapter, int[] evidence,
            int completed, int[] modulation, int[] refinements, int[] merit, int stage, int care,
            boolean hasCompanion, boolean companionNearby, boolean staying, int memory, int memoryStep,
            int trial, int trialMod, boolean transformed, java.util.List<String> prophecy,
            boolean survivalInstalled) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragon_codex_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
            (buf, value) -> {
                buf.writeUtf(value.primary, 64); buf.writeUtf(value.archetype, 64);
                buf.writeBoolean(value.hasDesk); buf.writeUtf(value.deskDimension, 128);
                buf.writeVarInt(value.deskX); buf.writeVarInt(value.deskY); buf.writeVarInt(value.deskZ);
                buf.writeBoolean(value.deskNearby); buf.writeVarInt(value.chapter); buf.writeVarInt(value.completed);
                writeArray(buf, value.evidence); writeArray(buf, value.modulation);
                writeArray(buf, value.refinements); writeArray(buf, value.merit);
                buf.writeVarInt(value.stage); buf.writeVarInt(value.care);
                buf.writeBoolean(value.hasCompanion); buf.writeBoolean(value.companionNearby);
                buf.writeBoolean(value.staying); buf.writeVarInt(value.memory); buf.writeVarInt(value.memoryStep);
                buf.writeVarInt(value.trial); buf.writeVarInt(value.trialMod); buf.writeBoolean(value.transformed);
                buf.writeVarInt(value.prophecy.size());
                for (String text : value.prophecy) buf.writeUtf(text, 256);
                buf.writeBoolean(value.survivalInstalled);
            },
            buf -> {
                String primary = buf.readUtf(64), archetype = buf.readUtf(64);
                boolean hasDesk = buf.readBoolean(); String dimension = buf.readUtf(128);
                int dx = buf.readVarInt(), dy = buf.readVarInt(), dz = buf.readVarInt();
                boolean nearby = buf.readBoolean(); int chapter = clamp(buf.readVarInt(), 0, 4);
                int completed = buf.readVarInt() & 31;
                int[] evidence = readArray(buf, 7), modulation = readArray(buf, 3);
                int[] refinements = readArray(buf, 0x3FFFF), merit = readArray(buf, 12);
                int stage = clamp(buf.readVarInt(), 0, 3), care = clamp(buf.readVarInt(), 0, 3);
                boolean companion = buf.readBoolean(), companionNearby = buf.readBoolean(), staying = buf.readBoolean();
                int memory = clamp(buf.readVarInt(), -1, 4), memoryStep = clamp(buf.readVarInt(), 0, 3);
                int trial = clamp(buf.readVarInt(), -1, 4), trialMod = clamp(buf.readVarInt(), 0, 3);
                boolean transformed = buf.readBoolean();
                int count = buf.readVarInt();
                if (count < 0 || count > 5) throw new IllegalArgumentException("Invalid Codex prophecy count");
                java.util.List<String> prophecy = new java.util.ArrayList<>(count);
                for (int i = 0; i < count; i++) prophecy.add(buf.readUtf(256));
                boolean survival = buf.readBoolean();
                return new Snapshot(primary, archetype, hasDesk, dimension, dx, dy, dz, nearby, chapter,
                    evidence, completed, modulation, refinements, merit, stage, care, companion,
                    companionNearby, staying, memory, memoryStep, trial, trialMod, transformed,
                    java.util.List.copyOf(prophecy), survival);
            });
        public Snapshot {
            primary = boundedText(primary, 64); archetype = boundedText(archetype, 64);
            deskDimension = boundedText(deskDimension, 128);
            chapter = clamp(chapter, 0, 4); completed &= 31;
            evidence = bounded(evidence, 7); modulation = bounded(modulation, 3);
            refinements = bounded(refinements, 0x3FFFF); merit = bounded(merit, 12);
            stage = clamp(stage, 0, 3); care = clamp(care, 0, 3);
            memory = clamp(memory, -1, 4); memoryStep = clamp(memoryStep, 0, 3);
            trial = clamp(trial, -1, 4); trialMod = clamp(trialMod, 0, 3);
            prophecy = java.util.List.copyOf((prophecy == null ? java.util.List.<String>of() : prophecy).stream().limit(5).map(s -> boundedText(s, 256)).toList());
        }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
        @Override public int[] evidence() { return evidence.clone(); }
        @Override public int[] modulation() { return modulation.clone(); }
        @Override public int[] refinements() { return refinements.clone(); }
        @Override public int[] merit() { return merit.clone(); }
        static Snapshot from(Dragonborn.View view) {
            Dragonborn.Desk desk = view.desk();
            return new Snapshot(view.primary(), view.ascendancy(), desk != null,
                desk == null ? "" : desk.dimension(), desk == null ? 0 : desk.x(),
                desk == null ? 0 : desk.y(), desk == null ? 0 : desk.z(), desk != null && desk.nearby(),
                view.chapter(), view.evidence(), view.completed(), view.modulation(), view.refinements(),
                view.merit(), view.stage(), view.care(), view.hasCompanion(), view.companionNearby(),
                view.staying(), view.memory(), view.memoryStep(), view.trial(), view.trialMod(),
                view.transformed(), view.prophecy(), view.survivalInstalled());
        }
        private static void writeArray(RegistryFriendlyByteBuf buf, int[] values) {
            for (int i = 0; i < 5; i++) buf.writeVarInt(i < values.length ? values[i] : 0);
        }
        private static int[] readArray(RegistryFriendlyByteBuf buf, int max) {
            int[] result = new int[5];
            for (int i = 0; i < result.length; i++) result[i] = clamp(buf.readVarInt(), 0, max);
            return result;
        }
        private static String boundedText(String value, int max) {
            if (value == null || max <= 0) return "";
            int end = 0;
            while (end < value.length()) {
                char current = value.charAt(end);
                if (Character.isHighSurrogate(current)) {
                    if (end + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(end + 1))) break;
                } else if (Character.isLowSurrogate(current)) {
                    break;
                }
                int codePoint = value.codePointAt(end);
                int chars = Character.charCount(codePoint);
                if (end + chars > max) break;
                end += chars;
            }
            return end == value.length() ? value : value.substring(0, end);
        }
        private static int[] bounded(int[] values, int max) {
            int[] result = new int[5];
            if (values != null) for (int i = 0; i < Math.min(5, values.length); i++) result[i] = clamp(values[i], 0, max);
            return result;
        }
        private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) ->
            context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player) requestSnapshot(player); }));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) -> LAST_REQUEST.remove(event.getEntity().getUUID()));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) ->
            context.enqueueWork(() -> receive(payload)));
    }
    private static void requestSnapshot(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        long previous = LAST_REQUEST.getOrDefault(player.getUUID(), -1000L);
        if (DragonCodexRequestCooldownRules.isCoolingDown(now, previous, REQUEST_COOLDOWN_TICKS)) return;
        LAST_REQUEST.put(player.getUUID(), now);
        send(player);
    }
    public static boolean send(ServerPlayer player) {
        Progress progress = Progress.load(player);
        if (!Dragonborn.CLASS.equals(progress.primary) || !player.isAlive() || player.isSpectator()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Awaken as Dragonborn to use the Codex."));
            return false;
        }
        PacketDistributor.sendToPlayer(player, Snapshot.from(Dragonborn.view(player, progress)));
        return true;
    }
    public static void request() {
        PacketDistributor.sendToServer(new Request());
    }
    private static void receive(Snapshot payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof DragonCodexScreen screen) screen.update(payload);
        else mc.setScreen(new DragonCodexScreen(payload));
    }
    private DragonCodexNetwork() {}
}
