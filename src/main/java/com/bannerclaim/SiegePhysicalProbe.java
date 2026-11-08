package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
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
        final BlockPos blockSnapshotCenter;
        final int radius;
        final long started, duration;
        final Map<Long, String> originalBlocks = new LinkedHashMap<>();
        final Map<UUID, Progress> progress = new HashMap<>();
        final JsonArray frames = new JsonArray();
        final Set<UUID> observed = new HashSet<>();
        final Set<UUID> trialMembers = new HashSet<>();
        final Set<UUID> arrived = new HashSet<>();
        final Set<UUID> stalled = new HashSet<>();
        final Set<UUID> crossedPassage = new HashSet<>();
        // Passive observations only. Never infer successful firing from an
        // explosion that was not sourced to the native HYW entity.
        final JsonArray projectileEvents = new JsonArray();
        final JsonArray explosionEvents = new JsonArray();
        final Set<Long> hywExplosionCandidates = new HashSet<>();
        int nativeHywExplosions;
        final Map<UUID, Double> previousLongitudinal = new HashMap<>();
        UUID trialRegiment;
        BlockPos goal;
        int noProgressSamples, atGoalSamples, droppedSamples, storedSamples;

        Probe(ServerPlayer player, int radius, int seconds) {
            this(player, radius, seconds, player.blockPosition());
        }

        Probe(ServerPlayer player, int radius, int seconds, BlockPos snapshotCenter) {
            level = player.serverLevel();
            owner = player.getUUID();
            center = player.blockPosition();
            blockSnapshotCenter = snapshotCenter;
            this.radius = radius;
            started = level.getGameTime();
            duration = seconds * 20L;
            // Bounded, loaded-only block snapshot, no block entity/inventory NBT.
            for (int y = blockSnapshotCenter.getY() - 8; y <= blockSnapshotCenter.getY() + 8; y++)
                for (int z = blockSnapshotCenter.getZ() - 8; z <= blockSnapshotCenter.getZ() + 8; z++)
                    for (int x = blockSnapshotCenter.getX() - 8; x <= blockSnapshotCenter.getX() + 8; x++) {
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
                if (trialRegiment != null && !trialMembers.contains(id)) continue;
                observed.add(id);
                double d = goal == null ? -1 : mob.blockPosition().distSqr(goal);
                Progress old = progress.get(id);
                long lastAdvance = old == null || (d >= 0 && d + 1 < old.bestDistance()) ? now : old.lastAdvance();
                if (goal != null && d > 9 && now - lastAdvance >= 100) {
                    noProgressSamples++;
                    stalled.add(id);
                }
                if (goal != null && d <= 9) {
                    atGoalSamples++;
                    arrived.add(id);
                }
                if (trialRegiment != null && goal != null) {
                    double dx = goal.getX() - center.getX(), dz = goal.getZ() - center.getZ();
                    double length = Math.hypot(dx, dz);
                    if (length > 0.001) {
                        // A real crossing must move from one side of the midway
                        // wall plane to the other, within the 8-block passage window.
                        double longitudinal = ((mob.getX() - blockSnapshotCenter.getX()) * dx
                            + (mob.getZ() - blockSnapshotCenter.getZ()) * dz) / length;
                        double lateral = Math.abs((mob.getX() - blockSnapshotCenter.getX()) * dz
                            - (mob.getZ() - blockSnapshotCenter.getZ()) * dx) / length;
                        Double previous = previousLongitudinal.put(id, longitudinal);
                        if (previous != null && previous < 0 && longitudinal >= 0 && lateral <= 4)
                            crossedPassage.add(id);
                    }
                }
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
            if (entities.size() > 0) {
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
            report.addProperty("block_snapshot_center", blockSnapshotCenter.toShortString());
            report.addProperty("trial_regiment", trialRegiment == null ? "" : trialRegiment.toString());
            report.addProperty("trial_soldiers_spawned", trialMembers.size());
            report.addProperty("unique_soldiers_reached_goal", arrived.size());
            report.addProperty("unique_soldiers_stalled", stalled.size());
            report.addProperty("unique_soldiers_crossed_midpoint_passage", crossedPassage.size());
            report.addProperty("observed_projectile_spawns", projectileEvents.size());
            report.addProperty("native_hyw_source_explosions", nativeHywExplosions);
            report.addProperty("passage_half_width_blocks", 4);
            report.addProperty("trial_all_reached_goal", trialRegiment != null && !trialMembers.isEmpty() && arrived.size() == trialMembers.size());
            report.addProperty("no_progress_to_goal_samples", noProgressSamples);
            report.addProperty("at_goal_samples", atGoalSamples);
            report.addProperty("stored_entity_samples", storedSamples);
            report.addProperty("dropped_samples", droppedSamples);
            if (goal != null) report.addProperty("goal", goal.toShortString());
            JsonArray changes = new JsonArray();
            int nativeExplosionCorrelatedChanges = 0;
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
                if (hywExplosionCandidates.contains(entry.getKey())) nativeExplosionCorrelatedChanges++;
            }
            report.addProperty("changed_blocks", changes.size());
            report.addProperty("native_hyw_explosion_correlated_block_changes", nativeExplosionCorrelatedChanges);
            report.addProperty("damage_attribution_limit",
                "Candidate native explosion + observed block diff, NOT verified exclusive cannon provenance.");
            report.add("block_changes", changes);
            report.add("projectile_events", projectileEvents);
            report.add("explosion_events", explosionEvents);
            report.add("frames", frames);
            try {
                Path folder = level.getServer().getWorldPath(LevelResource.ROOT).resolve("realmforge-siege-probes");
                Files.createDirectories(folder);
                Path target = folder.resolve("siege-" + started + "-" + owner.toString().substring(0, 8) + ".json");
                Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(report), StandardCharsets.UTF_8);
                return "Siege probe: " + observed.size() + " mobs, " + changes.size() + " changed block states, "
                    + noProgressSamples + " no-progress samples, " + arrived.size() + "/" + trialMembers.size()
                    + " trial soldiers reached goal. Report: " + target;
            } catch (IOException e) {
                BannerClaim.LOGGER.error("Siege probe report write failed", e);
                return "Siege probe could not save report: " + e.getMessage();
            } finally {
                // Only the specifically spawned disposable company is removed.
                // Never remove an ordinary player regiment.
                if (trialRegiment != null) {
                    PatrolManager.cleanupSiegeTrialPreset(level.getServer(), owner, trialRegiment);
                }
            }
        }
    }

    private static boolean nativeHyw(Entity entity) {
        return entity != null && "hundred_years_war".equals(
            BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
    }

    /** Passive server-side projectile observation; always zero overhead when no probe runs. */
    @SubscribeEvent public static void onProjectileSpawn(EntityJoinLevelEvent event) {
        if (ACTIVE.isEmpty() || !(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof Projectile projectile)) return;
        Entity owner = projectile.getOwner();
        for (Probe probe : ACTIVE.values()) {
            if (probe.level != level || probe.projectileEvents.size() >= 128
                || projectile.position().distanceToSqr(
                    net.minecraft.world.phys.Vec3.atCenterOf(probe.blockSnapshotCenter))
                    > (double)probe.radius * probe.radius) continue;
            JsonObject shot = new JsonObject();
            shot.addProperty("tick", level.getGameTime() - probe.started);
            shot.addProperty("projectile_type",
                BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).toString());
            shot.addProperty("owner_type", owner == null ? "" :
                BuiltInRegistries.ENTITY_TYPE.getKey(owner.getType()).toString());
            shot.addProperty("native_hyw_projectile_or_owner", nativeHyw(projectile) || nativeHyw(owner));
            shot.addProperty("x", projectile.getX());
            shot.addProperty("y", projectile.getY());
            shot.addProperty("z", projectile.getZ());
            probe.projectileEvents.add(shot);
        }
    }

    /** Candidate explosion provenance; final permitted block edits must be corroborated at save. */
    @SubscribeEvent public static void onExplosion(ExplosionEvent.Detonate event) {
        if (ACTIVE.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Entity direct = event.getExplosion().getDirectSourceEntity();
        Entity indirect = event.getExplosion().getIndirectSourceEntity();
        boolean hyw = nativeHyw(direct) || nativeHyw(indirect);
        for (Probe probe : ACTIVE.values()) {
            if (probe.level != level || probe.explosionEvents.size() >= 128) continue;
            int withinSnapshot = 0;
            for (BlockPos pos : event.getAffectedBlocks()) {
                if (!probe.originalBlocks.containsKey(pos.asLong())) continue;
                withinSnapshot++;
                if (hyw) probe.hywExplosionCandidates.add(pos.asLong());
            }
            if (withinSnapshot == 0) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("tick", level.getGameTime() - probe.started);
            entry.addProperty("direct_entity_type", direct == null ? "" :
                BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).toString());
            entry.addProperty("indirect_entity_type", indirect == null ? "" :
                BuiltInRegistries.ENTITY_TYPE.getKey(indirect.getType()).toString());
            entry.addProperty("native_hyw_source", hyw);
            entry.addProperty("candidate_affected_snapshot_blocks", withinSnapshot);
            probe.explosionEvents.add(entry);
            if (hyw) probe.nativeHywExplosions++;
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
        root.then(Commands.literal("trial")
            .then(Commands.argument("composition", StringArgumentType.word())
                .then(Commands.argument("target", BlockPosArgument.blockPos())
                    .then(Commands.argument("seconds", IntegerArgumentType.integer(10, 1800))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            UUID owner = player.getUUID();
                            if (ACTIVE.containsKey(owner)) {
                                ctx.getSource().sendFailure(Component.literal("Stop the existing probe first."));
                                return 0;
                            }
                            String kind = StringArgumentType.getString(ctx, "composition").toUpperCase(java.util.Locale.ROOT);
                            if (!Set.of("INFANTRY", "SHIELD", "PIKE", "ARCHERS", "CROSSBOW",
                                "GUNNER", "MATCHLOCK", "RIFLE", "CAVALRY", "ARTILLERY", "SPECIAL").contains(kind)) {
                                ctx.getSource().sendFailure(Component.literal("Unknown HYW preset. Use infantry/shield/pike/archers/crossbow/gunner/matchlock/rifle/cavalry/artillery/special."));
                                return 0;
                            }
                            BlockPos dest = BlockPosArgument.getBlockPos(ctx, "target");
                            BlockPos from = player.blockPosition();
                            double dx = dest.getX() - from.getX(), dz = dest.getZ() - from.getZ();
                            double horizontal = Math.hypot(dx, dz);
                            var look = player.getLookAngle();
                            double lookLength = Math.hypot(look.x, look.z);
                            double alignment = horizontal > 0 && lookLength > 0
                                ? (dx * look.x + dz * look.z) / (horizontal * lookLength) : -1;
                            if (horizontal < 70 || horizontal > 120 || alignment < .85
                                || !player.serverLevel().hasChunkAt(dest)) {
                                ctx.getSource().sendFailure(Component.literal("Face the loaded target and choose a goal 70–120 blocks ahead. Test soldiers spawn 27 blocks in front of you."));
                                return 0;
                            }
                            BlockPos snapshotCenter = BlockPos.containing(
                                (from.getX() + dest.getX()) * 0.5,
                                (from.getY() + dest.getY()) * 0.5,
                                (from.getZ() + dest.getZ()) * 0.5);
                            Probe probe = new Probe(player, Math.min(128, (int)Math.ceil(Math.sqrt(from.distSqr(dest))) + 16),
                                IntegerArgumentType.getInteger(ctx, "seconds"), snapshotCenter);
                            UUID regiment;
                            try {
                                regiment = PatrolManager.spawnSiegeTrialPreset(player, kind);
                            } catch (RuntimeException ex) {
                                ctx.getSource().sendFailure(Component.literal("Could not spawn a real HYW regiment: " + ex.getMessage()));
                                return 0;
                            }
                            probe.trialRegiment = regiment;
                            List<Mob> soldiers = PatrolManager.regimentMembers(player.server, regiment);
                            for (Mob soldier : soldiers) probe.trialMembers.add(soldier.getUUID());
                            if (probe.trialMembers.isEmpty()) {
                                PatrolManager.cleanupSiegeTrialPreset(player.server, owner, regiment);
                                ctx.getSource().sendFailure(Component.literal("No physical HYW members spawned. Check loaded chunks and HYW installation."));
                                return 0;
                            }
                            if (!BannerAI.manages("player:" + regiment) || BannerAI.routed("player:" + regiment)) {
                                PatrolManager.cleanupSiegeTrialPreset(player.server, owner, regiment);
                                ctx.getSource().sendFailure(Component.literal("Trial soldiers were not registered with a working BannerAI controller."));
                                return 0;
                            }
                            probe.goal = dest;
                            ACTIVE.put(owner, probe);
                            BannerAI.order("player:" + regiment, dest, "move");
                            ctx.getSource().sendSuccess(() -> Component.literal("Real HYW " + kind + " trial running: "
                                + probe.trialMembers.size() + " physical soldiers ordered toward "
                                + dest.toShortString() + ". Capturing the middle 17x17x17 block region. "
                                + "Temporary test regiment will be removed on completion."), false);
                            return 1;
                        })))));
        root.then(Commands.literal("cleanup").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            // Avoid cleaning an active trial before its report is saved.
            if (ACTIVE.containsKey(player.getUUID())) {
                ctx.getSource().sendFailure(Component.literal("Stop your active probe first."));
                return 0;
            }
            int removed = PatrolManager.cleanupSiegeTrialPresets(player.server, player.getUUID());
            ctx.getSource().sendSuccess(() -> Component.literal("Removed " + removed + " abandoned siege-trial regiments."), false);
            return 1;
        }));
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
