package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Operator-only observation of real physicalized mobs and block states.
 * Never moves troops, mutates terrain, grants siege permissions or loads chunks.
 * Not a synthetic or strategic simulation. Use existing RegimentLab and real orders.
 */
final class SiegePhysicalProbe {
    private SiegePhysicalProbe() {}
    private static final Map<UUID, Probe> ACTIVE = new HashMap<>();
    private static final int SAMPLE_EVERY_TICKS = 5, MAX_ENTITY_SAMPLES = 40000;
    private record Progress(double bestDistance, long lastAdvance) {}

    private static final class Probe {
        final ServerLevel level;
        final UUID owner;
        final BlockPos center;
        final int radius;
        final long started, duration;
        final Map<Long, String> originalBlocks = new LinkedHashMap<>();
        final Map<UUID, Progress> progress = new HashMap<>();
        final JsonArray frames = new JsonArray();
        final Set<UUID> observed = new HashSet<>();
        BlockPos goal;
        int noProgressSamples, atGoalSamples, droppedSamples, storedSamples;

        Probe(ServerPlayer player, int radius, int seconds) {
            level = player.serverLevel();
            owner = player.getUUID();
            center = player.blockPosition();
            this.radius = radius;
            started = level.getGameTime();
            duration = seconds * 20L;
            // Bounded, loaded-only block snapshot, no block entity/inventory NBT.
            for (int y = center.getY() - 8; y <= center.getY() + 8; y++)
                for (int z = center.getZ() - 8; z <= center.getZ() + 8; z++)
                    for (int x = center.getX() - 8; x <= center.getX() + 8; x++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (level.hasChunkAt(pos)) originalBlocks.put(pos.asLong(), level.getBlockState(pos).toString());
                    }
        }

        void sample() {
            long now = level.getGameTime();
            if ((now - started) % SAMPLE_EVERY_TICKS != 0) return;
            if (storedSamples >= MAX_ENTITY_SAMPLES) { droppedSamples++; return; }
            JsonArray entities = new JsonArray();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(center).inflate(radius, 32, radius))) {
                if (storedSamples >= MAX_ENTITY_SAMPLES) { droppedSamples++; break; }
                UUID id = mob.getUUID();
                observed.add(id);
                double d = goal == null ? -1 : mob.blockPosition().distSqr(goal);
                Progress old = progress.get(id);
                long lastAdvance = old == null || (d >= 0 && d + 1 < old.bestDistance()) ? now : old.lastAdvance();
                if (goal != null && d > 9 && now - lastAdvance >= 100) noProgressSamples++;
                if (goal != null && d <= 9) atGoalSamples++;
                double best = old == null || d < 0 ? d : Math.min(d, old.bestDistance());
                progress.put(id, new Progress(best, lastAdvance));
                JsonObject e = new JsonObject();
                e.addProperty("uuid", id.toString());
                e.addProperty("entity_type", BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
                e.addProperty("x", mob.getX());
                e.addProperty("y", mob.getY());
                e.addProperty("z", mob.getZ());
                e.addProperty("health", mob.getHealth());
                e.addProperty("distance_sq_to_goal", d);
                entities.add(e);
                storedSamples++;
            }
            if (!entities.isEmpty()) {
                JsonObject frame = new JsonObject();
                frame.addProperty("tick", now - started);
                frame.add("entities", entities);
                frames.add(frame);
            }
        }

        String save() {
            JsonObject report = new JsonObject();
            report.addProperty("schema", "realmforge.siege.physical.observation.v1");
            report.addProperty("scope", "real-world observations only; no automated combat fixture or verified projectile attribution");
            report.addProperty("dimension", level.dimension().location().toString());
            report.addProperty("started_tick", started);
            report.addProperty("elapsed_ticks", level.getGameTime() - started);
            report.addProperty("entity_radius_blocks", radius);
            report.addProperty("sample_interval_ticks", SAMPLE_EVERY_TICKS);
            report.addProperty("unique_mobs", observed.size());
            report.addProperty("no_progress_to_goal_samples", noProgressSamples);
            report.addProperty("at_goal_samples", atGoalSamples);
            report.addProperty("stored_entity_samples", storedSamples);
            report.addProperty("dropped_samples", droppedSamples);
            if (goal != null) report.addProperty("goal", goal.toShortString());
            JsonArray changes = new JsonArray();
            for (Map.Entry<Long, String> entry : originalBlocks.entrySet()) {
                BlockPos pos = BlockPos.of(entry.getKey());
                if (!level.hasChunkAt(pos)) continue;
                String after = level.getBlockState(pos).toString();
                if (entry.getValue().equals(after)) continue;
                JsonObject block = new JsonObject();
                block.addProperty("pos", pos.toShortString());
                block.addProperty("before", entry.getValue());
                block.addProperty("after", after);
                changes.add(block);
            }
            report.addProperty("changed_blocks", changes.size());
            report.add("block_changes", changes);
            report.add("frames", frames);
            try {
                Path folder = level.getServer().getWorldPath(LevelResource.ROOT).resolve("realmforge-siege-probes");
                Files.createDirectories(folder);
                Path target = folder.resolve("siege-" + started + "-" + owner.toString().substring(0, 8) + ".json");
                Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(report), StandardCharsets.UTF_8);
                return "Siege probe: " + observed.size() + " mobs, " + changes.size() + " changed block states, "
                    + noProgressSamples + " no-progress samples. Report: " + target;
            } catch (IOException e) {
                BannerClaim.LOGGER.error("Siege probe report write failed", e);
                return "Siege probe could not save report: " + e.getMessage();
            }
        }
    }

    @SubscribeEvent public static void onCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("siegeprobe").requires(s -> s.hasPermission(2));
        root.then(Commands.literal("start")
            .then(Commands.argument("radius", IntegerArgumentType.integer(8, 128))
                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 1800))
                    .executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        UUID id = player.getUUID();
                        if (ACTIVE.containsKey(id)) {
                            ctx.getSource().sendFailure(Component.literal("Stop the existing probe first."));
                            return 0;
                        }
                        Probe probe = new Probe(player, IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "seconds"));
                        ACTIVE.put(id, probe);
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            "Recording real mobs and 17x17x17 block region; use existing regiment orders."), false);
                        return 1;
                    }))));
        root.then(Commands.literal("goal")
            .then(Commands.argument("target", BlockPosArgument.blockPos()).executes(ctx -> {
                ServerPlayer player = ctx.getSource().getPlayerOrException();
                Probe probe = ACTIVE.get(player.getUUID());
                if (probe == null) { ctx.getSource().sendFailure(Component.literal("Start a probe first.")); return 0; }
                probe.goal = BlockPosArgument.getBlockPos(ctx, "target");
                probe.progress.clear();
                ctx.getSource().sendSuccess(() -> Component.literal(
                    "Tracking progress to " + probe.goal.toShortString()), false);
                return 1;
            })));
        root.then(Commands.literal("stop").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            Probe probe = ACTIVE.remove(player.getUUID());
            if (probe == null) { ctx.getSource().sendFailure(Component.literal("No active probe.")); return 0; }
            String message = probe.save();
            ctx.getSource().sendSuccess(() -> Component.literal(message), false);
            return 1;
        }));
        root.then(Commands.literal("status").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            Probe probe = ACTIVE.get(player.getUUID());
            ctx.getSource().sendSuccess(() -> Component.literal(probe == null
                ? "No active siege probe" : "Probe active: " + probe.frames.size()
                    + " frames, " + probe.observed.size() + " real mobs"), false);
            return 1;
        }));
        event.getDispatcher().register(root);
    }

    @SubscribeEvent public static void onTick(ServerTickEvent.Post event) {
        List<UUID> finished = new ArrayList<>();
        for (var entry : ACTIVE.entrySet()) {
            Probe probe = entry.getValue();
            if (probe.level.getServer() != event.getServer()) continue;
            probe.sample();
            if (probe.level.getGameTime() - probe.started >= probe.duration) {
                String report = probe.save();
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
                if (player != null) player.sendSystemMessage(Component.literal(report));
                finished.add(entry.getKey());
            }
        }
        for (UUID id : finished) ACTIVE.remove(id);
    }
}
