package com.bannerclaim;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Read-only overhead recording of ACTUAL NeoForge HYW GameTest positions and
 * block states. A standalone replay can be generated from its JSON.
 * No synthetic movement, simulated projectiles or scripted terrain changes.
 */
final class SiegePhysicalTrace {
    private static final int SAMPLE_EVERY_TICKS = 2;
    private static final int MAX_FRAMES = 2000;
    private final GameTestHelper helper;
    private final ServerLevel level;
    private final BlockPos origin;
    private final JsonObject document = new JsonObject();
    private final JsonArray frames = new JsonArray();
    private final JsonArray events = new JsonArray();
    private boolean finished;
    private final String scenario;
    private final int width;
    private final int depth;
    private final int surfaceOffset;
    private final java.util.Map<java.util.UUID, String> verifiedRegiments = new java.util.HashMap<>();
    private final java.util.Map<String, String> verifiedOrders = new java.util.HashMap<>();
    private int previousProjectiles;
    private int[] previousWideMasks;
    private boolean wideStarted;
    private long previousTick = -1;

    SiegePhysicalTrace(GameTestHelper helper) {
        this(helper, "native_hyw_cannon_breach_allows_real_warrior_to_cross", 15, 24, 64);
    }

    SiegePhysicalTrace(GameTestHelper helper, String scenario, int width, int depth, int surfaceOffset) {
        this(helper, scenario, width, depth, helper.absolutePos(BlockPos.ZERO).above(surfaceOffset));
    }

    SiegePhysicalTrace(GameTestHelper helper, String scenario, int width, int depth, BlockPos actualOrigin) {
        this.scenario = scenario;
        this.width = width;
        this.depth = depth;
        this.surfaceOffset = actualOrigin.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        this.helper = helper;
        this.level = helper.getLevel();
        this.origin = actualOrigin;
        document.addProperty("schema", "realmforge.siege.physical.replay.v1");
        document.addProperty("source", "real NeoForge GameTestServer with actual HYW entities");
        document.addProperty("fixture", scenario);
        document.addProperty("width", width);
        document.addProperty("depth", depth);
        document.addProperty("wall_z", 19);
        document.addProperty("wall_height", 4);
        document.addProperty("surface_offset", surfaceOffset);
        document.addProperty("sample_every_ticks", SAMPLE_EVERY_TICKS);
        document.addProperty("observed_only", true);
        document.addProperty("koth_arrival_verified", false);
        document.add("frames", frames);
        document.add("events", events);
        document.addProperty("chunk_origin_x", origin.getX() >> 4);
        document.addProperty("chunk_origin_z", origin.getZ() >> 4);
        document.addProperty("world_origin_x", origin.getX());
        document.addProperty("world_origin_z", origin.getZ());
        note(0, "test_started", "Actual physical HYW GameTest: " + scenario);
    }

    /** Only call after registering these exact UUIDs with BannerAI. */
    void assignVerifiedRegiment(String key, java.util.List<? extends Entity> members, String order) {
        for (Entity member : members) verifiedRegiments.put(member.getUUID(), key);
        verifiedOrders.put(key, order);
    }

    /** Mark KOTH arrival only after the GameTest observes an actual entity at the objective. */
    void observedKothArrival(Entity entity, BlockPos koth, double maxDistance) {
        if (entity == null || !entity.isAlive() || entity.distanceToSqr(Vec3.atCenterOf(koth)) > maxDistance * maxDistance)
            throw new IllegalStateException("Cannot record KOTH arrival without a living entity at the flag");
        document.addProperty("koth_arrival_verified", true);
        document.addProperty("koth_arrival_entity_uuid", entity.getUUID().toString());
        document.addProperty("koth_arrival_tick", helper.getTick());
        note(helper.getTick(), "koth_arrival", "Observed physical entity at flag KOTH: " + entity.getUUID());
    }

    void setGoal(int x, int z) {
        document.addProperty("objective_x", x);
        document.addProperty("objective_z", z);
    }

    void note(long tick, String type, String description) {
        if (finished) return;
        JsonObject event = new JsonObject();
        event.addProperty("tick", tick);
        event.addProperty("type", type);
        event.addProperty("description", description);
        events.add(event);
    }

    private JsonObject entity(Entity entity, String role) {
        JsonObject out = new JsonObject();
        out.addProperty("role", role);
        // Observed native HYW entity type and stable identity for overhead labels.
        String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        String shortType = typeId.substring(typeId.indexOf(':') + 1).replace('_', ' ');
        out.addProperty("display_name", entity.hasCustomName() ? entity.getCustomName().getString() : shortType);
        out.addProperty("regiment_label", role.equals("artillery") ? "Siege Battery - " + shortType
            : role.equals("crew") ? "Siege Crew - " + shortType
            : role.equals("attacker") ? "Assault Infantry - " + shortType
            : role.equals("defender") ? "Garrison - " + shortType : "Projectile - " + shortType);
        out.addProperty("id", entity.getUUID().toString());
        // These IDs identify observed capture-list groups, not inferred BannerAI regiment membership.
        // Native weapon type is always retained, including mixed artillery rosters.
        if (!role.equals("projectile")) {
            String group = role.equals("attacker") ? "observed-attackers"
                : role.equals("defender") ? "observed-defenders"
                : role.equals("artillery") ? "observed-artillery" : "observed-crew";
            out.addProperty("observed_group_id", group);
            out.addProperty("group_provenance", "capture-list role; not verified BannerAI regiment assignment");
        }
        String verifiedKey = verifiedRegiments.get(entity.getUUID());
        if (verifiedKey != null) {
            out.addProperty("observed_group_id", verifiedKey);
            out.addProperty("regiment_label", verifiedKey);
            out.addProperty("group_provenance", "verified explicit BannerAI.register UUID assignment");
            out.addProperty("order", verifiedOrders.getOrDefault(verifiedKey, "not recorded"));
        }
        out.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        out.addProperty("x", Math.round((entity.getX() - origin.getX()) * 100.0) / 100.0);
        out.addProperty("y", Math.round((entity.getY() - origin.getY()) * 100.0) / 100.0);
        out.addProperty("z", Math.round((entity.getZ() - origin.getZ()) * 100.0) / 100.0);
        return out;
    }

    void capture(Entity cannon, Entity engineer, Entity soldier) {
        if (finished || frames.size() >= MAX_FRAMES) return;
        long tick = helper.getTick();
        if (tick == previousTick || tick % SAMPLE_EVERY_TICKS != 0) return;
        previousTick = tick;
        JsonObject frame = new JsonObject();
        frame.addProperty("tick", tick);
        JsonArray entities = new JsonArray();
        if (cannon != null && cannon.isAlive()) entities.add(entity(cannon, "artillery"));
        if (engineer != null && engineer.isAlive()) entities.add(entity(engineer, "crew"));
        if (soldier != null && soldier.isAlive()) entities.add(entity(soldier, "attacker"));
        AABB view = new AABB(origin).inflate(30, 16, 30);
        int projectiles = 0;
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, view)) {
            if (!"hundred_years_war".equals(BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).getNamespace())) continue;
            if (projectiles < 12) entities.add(entity(projectile, "projectile"));
            projectiles++;
        }
        if (projectiles > 0 && previousProjectiles == 0)
            note(tick, "projectile_in_flight", "Native HYW projectile observed in Minecraft world");
        previousProjectiles = projectiles;
        frame.add("entities", entities);
        JsonArray wall = new JsonArray();
        int solids = 0;
        int clearColumns = 0;
        for (int x = 0; x < 15; x++) {
            int mask = 0;
            for (int y = 1; y <= 4; y++) {
                if (!level.getBlockState(origin.offset(x, y, 19)).isAir())
                    mask |= 1 << (y - 1);
            }
            wall.add(mask);
            solids += Integer.bitCount(mask);
            if ((mask & 3) == 0) clearColumns++;
        }
        frame.add("wall", wall);
        frame.addProperty("wall_blocks_remaining", solids);
        frame.addProperty("two_high_open_columns", clearColumns);
        frames.add(frame);
    }


    /** Snapshot all observed battalion entities and actual stone/flag geometry. */
    void captureBattle(java.util.List<? extends Entity> attackers, java.util.List<? extends Entity> defenders) {
        if (finished || frames.size() >= MAX_FRAMES) return;
        long tick = helper.getTick();
        if (tick == previousTick || tick % 4 != 0) return;
        previousTick = tick;
        JsonObject frame = new JsonObject();
        frame.addProperty("tick", tick);
        JsonArray entities = new JsonArray();
        for (Entity e : attackers) if (e.isAlive()) entities.add(entity(e, "attacker"));
        for (Entity e : defenders) if (e.isAlive()) entities.add(entity(e, "defender"));
        AABB bounds = new AABB(origin.getX(), origin.getY(), origin.getZ(),
            origin.getX() + width, origin.getY() + 16, origin.getZ() + depth);
        for (Projectile e : level.getEntitiesOfClass(Projectile.class, bounds))
            if ("hundred_years_war".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace()))
                entities.add(entity(e, "projectile"));
        frame.add("entities", entities);
        JsonArray terrain = new JsonArray();
        JsonArray flags = new JsonArray();
        for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
            int mask = 0;
            for (int y = 1; y <= 8; y++) {
                BlockPos p = origin.offset(x, y, z);
                var state = level.getBlockState(p);
                if (!state.isAir()) mask |= 1 << (y - 1);
                if (state.is(Blocks.RED_BANNER) || state.is(Blocks.WHITE_BANNER)) {
                    JsonObject flag = new JsonObject();
                    flag.addProperty("x", x);
                    flag.addProperty("y", y);
                    flag.addProperty("z", z);
                    flag.addProperty("color", state.is(Blocks.RED_BANNER) ? "red" : "white");
                    flags.add(flag);
                }
            }
            terrain.add(mask);
        }
        frame.add("terrain", terrain);
        frame.add("flags", flags);
        frames.add(frame);
    }


    /**
     * Chunk-aligned 384x384 battlefield: sample positions across all 576 chunks,
     * but record ACTUAL block state changes only in the 96x136 fortress and
     * artillery corridor. This avoids gigabytes of repeated per-frame terrain.
     * terrain_updates are [flat_column_index, actual_height_mask] differences.
     * Only observed native HYW projectile entities are recorded.
     */
    void captureWide(java.util.List<? extends Entity> attackers,
                     java.util.List<? extends Entity> defenders,
                     java.util.List<? extends Entity> artillery) {
        if (finished || frames.size() >= MAX_FRAMES) return;
        long tick = helper.getTick();
        if (tick == previousTick || tick % 10 != 0) return;
        previousTick = tick;
        final int scanX = 152, scanZ = 112, scanW = 96, scanD = 136;
        if (!wideStarted) {
            wideStarted = true;
            previousWideMasks = new int[scanW * scanD];
            java.util.Arrays.fill(previousWideMasks, -1);
            JsonObject region = new JsonObject();
            region.addProperty("x", scanX);
            region.addProperty("z", scanZ);
            region.addProperty("width", scanW);
            region.addProperty("depth", scanD);
            document.add("terrain_scan", region);
            document.addProperty("sample_every_ticks", 10);
            document.addProperty("terrain_recording",
                "actual voxel occupancy changes around fortress and artillery corridor; other chunks are flat");
        }
        JsonObject frame = new JsonObject();
        frame.addProperty("tick", tick);
        JsonArray entities = new JsonArray();
        for (Entity e : attackers) if (e.isAlive()) entities.add(entity(e, "attacker"));
        for (Entity e : defenders) if (e.isAlive()) entities.add(entity(e, "defender"));
        for (Entity e : artillery) if (e.isAlive())
            entities.add(entity(e, BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().contains("engineer") ? "crew" : "artillery"));
        AABB bounds = new AABB(origin.getX(), origin.getY(), origin.getZ(),
            origin.getX() + width, origin.getY() + 32, origin.getZ() + depth);
        int projectileCount = 0;
        for (Projectile e : level.getEntitiesOfClass(Projectile.class, bounds)) {
            if (!"hundred_years_war".equals(
                BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace())) continue;
            if (projectileCount++ < 32) entities.add(entity(e, "projectile"));
        }
        if (projectileCount > 0 && previousProjectiles == 0)
            note(tick, "projectile_in_flight", "Observed real native HYW artillery projectile");
        previousProjectiles = projectileCount;
        frame.add("entities", entities);

        JsonArray changes = new JsonArray();
        JsonArray flags = new JsonArray();
        int roofedClearanceColumns = 0;
        for (int z = scanZ; z < scanZ + scanD; z++)
            for (int x = scanX; x < scanX + scanW; x++) {
                int mask = 0;
                for (int y = 1; y <= 17; y++) {
                    var state = level.getBlockState(origin.offset(x, y, z));
                    if (!state.isAir()) mask |= 1 << (y - 1);
                    if (state.is(Blocks.RED_BANNER) || state.is(Blocks.WHITE_BANNER)) {
                        JsonObject flag = new JsonObject();
                        flag.addProperty("x", x);
                        flag.addProperty("y", y);
                        flag.addProperty("z", z);
                        flag.addProperty("color", state.is(Blocks.RED_BANNER) ? "red" : "white");
                        flags.add(flag);
                    }
                }
                // A roofed doorway looks solid from above. Explicitly count
                // cells with a real overhang but clear infantry feet + head.
                // The viewer uses the same first two height-mask bits.
                if (mask != 0 && (mask & 0b11) == 0) roofedClearanceColumns++;
                int i = (z - scanZ) * scanW + (x - scanX);
                if (mask != previousWideMasks[i]) {
                    JsonArray diff = new JsonArray();
                    diff.add(i);
                    diff.add(mask);
                    changes.add(diff);
                    previousWideMasks[i] = mask;
                }
            }
        frame.add("terrain_updates", changes);
        frame.addProperty("roofed_two_high_passage_columns", roofedClearanceColumns);
        frame.add("flags", flags);
        frame.addProperty("attacker_alive", attackers.stream().filter(Entity::isAlive).count());
        frame.addProperty("defender_alive", defenders.stream().filter(Entity::isAlive).count());
        frames.add(frame);
    }

    void finish(String outcome) {
        if (finished) return;
        note(helper.getTick(), "test_finished", outcome);
        finished = true;
        document.addProperty("outcome", outcome);
        document.addProperty("elapsed_ticks", helper.getTick());
        document.addProperty("recorded_frames", frames.size());
        try {
            Path target = level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("realmforge-siege-replays")
                .resolve(scenario.replaceAll("[^a-zA-Z0-9_-]", "_") + "-" + origin.getX() + "-" + origin.getZ() + ".json");
            Files.createDirectories(target.getParent());
            String json = new GsonBuilder().disableHtmlEscaping().create().toJson(document);
            Files.writeString(target, json, StandardCharsets.UTF_8);
            BannerClaim.LOGGER.info("PHYSICAL_REPLAY_FILE: {} frames={} outcome={}", target, frames.size(), outcome);
            // Gzip/base64 in logs is a resilient CI fallback when an upload
            // path varies by GameTest server working directory.
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
                gzip.write(json.getBytes(StandardCharsets.UTF_8));
            }
            BannerClaim.LOGGER.info("PHYSICAL_REPLAY_GZIP_BASE64: {}", Base64.getEncoder().encodeToString(bytes.toByteArray()));
        } catch (IOException ex) {
            BannerClaim.LOGGER.error("Failed to write real physical overhead trace", ex);
        }
    }
}
