package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPOutputStream;

public final class LedgerV94Ext {
    private static final String STYLE_DATA = "bannerclaim_player_kingdom_style";
    private static final SavedData.Factory<StyleState> FACTORY = new SavedData.Factory<>(StyleState::new, StyleState::load, null);
    private static final ConcurrentHashMap<String, byte[]> STATIC_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, byte[]> GZIP_CACHE = new ConcurrentHashMap<>();
    private static volatile long foreignCachedAt = 0L;
    private static volatile int foreignRealmCount = -1;
    private static volatile JsonArray foreignCache = null;

    private LedgerV94Ext() {}

    static final class StyleState extends SavedData {
        final Map<String, String> cultures = new HashMap<>();
        final Map<String, String> rgbColors = new HashMap<>();

        StyleState() {}

        static StyleState load(CompoundTag tag, HolderLookup.Provider registries) {
            StyleState s = new StyleState();
            CompoundTag c = tag.getCompound("cultures");
            for (String k : c.getAllKeys()) s.cultures.put(k, c.getString(k));
            CompoundTag r = tag.getCompound("rgbColors");
            for (String k : r.getAllKeys()) s.rgbColors.put(k, r.getString(k));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag c = new CompoundTag();
            cultures.forEach(c::putString);
            tag.put("cultures", c);
            CompoundTag r = new CompoundTag();
            rgbColors.forEach(r::putString);
            tag.put("rgbColors", r);
            return tag;
        }
    }

    private static StyleState state(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, STYLE_DATA);
    }

    public static String cultureForOwner(MinecraftServer server, UUID owner) {
        String team = DiplomacyManager.kingdomForOwner(server, owner);
        if (team == null || team.isBlank()) return "crownward";
        String c = state(server).cultures.get(team);
        return (c != null && HoldingCatalogue.isCulture(c)) ? c : "crownward";
    }

    public static String playerCulture(ServerPlayer player) {
        return cultureForOwner(player.server, player.getUUID());
    }

    public static String playerRgbColor(ServerPlayer player) {
        String team = DiplomacyManager.kingdomForOwner(player.server, player.getUUID());
        if (team == null || team.isBlank()) return "#C8A24A";
        String hex = state(player.server).rgbColors.get(team);
        return (hex != null && hex.matches("^#[0-9A-Fa-f]{6}$")) ? hex.toUpperCase(Locale.ROOT) : "#C8A24A";
    }

    public static void setPlayerRgbColor(ServerPlayer player, String colorVal) {
        if (!DiplomacyManager.isKingdomLeader(player.server, player.getUUID()))
            throw new IllegalArgumentException("Only your kingdom leader can change the faction color");
        String team = DiplomacyManager.kingdomForOwner(player.server, player.getUUID());
        if (team == null || team.isBlank()) throw new IllegalArgumentException("You do not belong to a kingdom");
        String hex = normalizeHex(colorVal);
        if (hex != null) {
            StyleState s = state(player.server);
            s.rgbColors.put(team, hex);
            s.setDirty();
            DiplomacyManager.act(player, new DiplomacyActionPayload("color", nearestMinecraftColor(hex)));
        } else {
            DiplomacyManager.act(player, new DiplomacyActionPayload("color", colorVal));
        }
    }

    public static String establishKingdom(ServerPlayer player, String name, String colorHex, String culture,
                                          String primary, String secondary, String heraldryEncoded) {
        if (DiplomacyManager.hasKingdom(player.server, player.getUUID()))
            throw new IllegalArgumentException("You already belong to a kingdom");
        if (name == null || !name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{2,31}"))
            throw new IllegalArgumentException("Kingdom names must be 3-32 valid characters");
        if (culture == null || !HoldingCatalogue.isCulture(culture))
            throw new IllegalArgumentException("Choose a valid architectural culture style");
        String hex = normalizeHex(colorHex);
        if (hex == null) hex = "#C8A24A";

        DiplomacyManager.act(player, new DiplomacyActionPayload("create", name));
        if (!DiplomacyManager.hasKingdom(player.server, player.getUUID()))
            throw new IllegalArgumentException("Could not create kingdom '" + name + "' (name may already be taken)");

        String team = DiplomacyManager.kingdomForOwner(player.server, player.getUUID());
        StyleState s = state(player.server);
        s.cultures.put(team, culture);
        s.rgbColors.put(team, hex);
        s.setDirty();

        try { DiplomacyManager.act(player, new DiplomacyActionPayload("color", nearestMinecraftColor(hex))); } catch (Exception ignored) {}
        if (primary != null && !primary.isBlank()) {
            try { DiplomacyManager.act(player, new DiplomacyActionPayload("primary", primary)); } catch (Exception ignored) {}
        }
        if (secondary != null && !secondary.isBlank()) {
            try { DiplomacyManager.act(player, new DiplomacyActionPayload("secondary", secondary)); } catch (Exception ignored) {}
        }
        if (heraldryEncoded != null && !heraldryEncoded.isBlank()) {
            try { DiplomacyManager.saveHeraldryStudio(player, heraldryEncoded); } catch (Exception ignored) {}
        }
        return "Established kingdom " + name + " (" + culture + ", " + hex + ").";
    }

    private static String normalizeHex(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.matches("^#[0-9A-Fa-f]{6}$")) return s.toUpperCase(Locale.ROOT);
        if (s.matches("^[0-9A-Fa-f]{6}$")) return "#" + s.toUpperCase(Locale.ROOT);
        return null;
    }

    private static final String[] MC_COLOR_NAMES = {
        "black","dark_blue","dark_green","dark_aqua","dark_red","dark_purple","gold","gray",
        "dark_gray","blue","green","aqua","red","light_purple","yellow","white"
    };
    private static final int[][] MC_COLOR_RGB = {
        {0,0,0},{0,0,170},{0,170,0},{0,170,170},{170,0,0},{170,0,170},{255,170,0},{170,170,170},
        {85,85,85},{85,85,255},{85,255,85},{85,255,255},{255,85,85},{255,85,255},{255,255,85},{255,255,255}
    };

    private static String nearestMinecraftColor(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        int best = 6, bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < MC_COLOR_RGB.length; i++) {
            int dr = r - MC_COLOR_RGB[i][0], dg = g - MC_COLOR_RGB[i][1], db = b - MC_COLOR_RGB[i][2];
            int dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) { bestDist = dist; best = i; }
        }
        return MC_COLOR_NAMES[best];
    }

    public static byte[] loadCachedResource(Class<?> anchor, String resourcePath) throws IOException {
        byte[] cached = STATIC_CACHE.get(resourcePath);
        if (cached != null) return cached;
        try (InputStream stream = anchor.getResourceAsStream(resourcePath)) {
            if (stream == null) return null;
            byte[] bytes = stream.readAllBytes();
            STATIC_CACHE.put(resourcePath, bytes);
            return bytes;
        }
    }

    public static boolean sendStatic(HttpExchange exchange, Class<?> anchor, String resourcePath, String mime, boolean compressible) throws IOException {
        byte[] raw = loadCachedResource(anchor, resourcePath);
        if (raw == null) return false;
        exchange.getResponseHeaders().set("Cache-Control", "public, max-age=3600, immutable");
        String acceptEnc = exchange.getRequestHeaders().getFirst("Accept-Encoding");
        byte[] out = raw;
        if (compressible && raw.length >= 1024 && acceptEnc != null && acceptEnc.contains("gzip")) {
            byte[] gz = GZIP_CACHE.get(resourcePath);
            if (gz == null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.max(256, raw.length / 4));
                try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) { gzos.write(raw); }
                gz = baos.toByteArray();
                GZIP_CACHE.put(resourcePath, gz);
            }
            exchange.getResponseHeaders().set("Content-Encoding", "gzip");
            out = gz;
        }
        exchange.getResponseHeaders().set("Content-Type", mime);
        exchange.sendResponseHeaders(200, out.length);
        try (var os = exchange.getResponseBody()) { os.write(out); }
        return true;
    }

    public static JsonArray foreignRelationsCached(MinecraftServer server, DiplomacySnapshotPayload diplomacy) {
        var realms = diplomacy.kingdoms();
        long now = System.currentTimeMillis();
        JsonArray cached = foreignCache;
        if (cached != null && realms.size() == foreignRealmCount && (now - foreignCachedAt) < 5000L) {
            return cached;
        }
        JsonArray relations = new JsonArray();
        for (int i = 0; i < realms.size(); i++) {
            String first = realms.get(i).id();
            for (int j = i + 1; j < realms.size(); j++) {
                String second = realms.get(j).id();
                String status = DiplomacyManager.kingdomStatus(server, first, second);
                int score = DiplomacyManager.score(server, first, second);
                if ("NEUTRAL".equals(status) && score == 0) continue;
                JsonObject relation = new JsonObject();
                relation.addProperty("first", first);
                relation.addProperty("second", second);
                relation.addProperty("status", status);
                relation.addProperty("score", score);
                relations.add(relation);
            }
        }
        foreignCache = relations;
        foreignRealmCount = realms.size();
        foreignCachedAt = now;
        return relations;
    }

    public static void openHoldNamePopup(Screen mapScreen, String dimension, int x, int y, int z) {
        Minecraft.getInstance().setScreen(new HoldNamePopupScreen(mapScreen, dimension, x, y, z));
    }

    // ---- Player Hold Landscaping (Phase 1) + Guaranteed Completion (Phase 3) ----
    private static final Map<String, FinishJob> FINISH_JOBS = new HashMap<>();

    private static final class FinishJob {
        final int w, h, d, cx, cy, cz, baseY;
        final net.minecraft.world.level.block.state.BlockState[] cells;
        final boolean[] occupied;
        int phase; // 0 = solid blocks, 1 = attachments
        int cursor;

        FinishJob(int w, int h, int d, int cx, int cy, int cz, int baseY,
                  net.minecraft.world.level.block.state.BlockState[] cells, boolean[] occupied) {
            this.w = w; this.h = h; this.d = d;
            this.cx = cx; this.cy = cy; this.cz = cz; this.baseY = baseY;
            this.cells = cells; this.occupied = occupied;
        }
    }

    private static boolean isAttachment(net.minecraft.world.level.block.state.BlockState state) {
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return name.contains("banner") || name.contains("torch") || name.contains("lantern") || name.contains("ladder")
            || name.contains("button") || name.contains("pressure_plate") || name.contains("wall_sign")
            || name.contains("hanging_sign") || name.contains("vine") || name.contains("rail")
            || name.contains("carpet") || name.contains("flower_pot") || name.contains("bed");
    }

    private static net.minecraft.world.level.block.state.BlockState resolveCatalogueBlock(String id) {
        try { return ArchitectureLab.resolve(id); } catch (IllegalArgumentException e) {
            String rep = switch (id) {
                case "bf_blockpack:andesite_large_bricks" -> "minecraft:polished_andesite";
                case "bf_blockpack:dark_oak_mosaic" -> "minecraft:dark_oak_planks";
                case "bf_blockpack:spruce_mosaic" -> "minecraft:spruce_planks";
                default -> null;
            };
            if (rep == null) throw e;
            return ArchitectureLab.resolve(rep);
        }
    }

    /** Phase 1: Clear trees/foliage and apply HoldingTerrain earthwork + blending BEFORE structure blocks are placed. */
    public static boolean preparePlayerSite(net.minecraft.server.level.ServerLevel level,
                                            NpcKingdomManager.Territory tower,
                                            NpcKingdomManager.ConstructionSite site) {
        if (site.baseY != 0) return true;
        HoldingCatalogue.Fixture fixture = HoldingCatalogue.get(site.template);
        if (fixture == null) return true;
        if (!HoldingTerrain.loaded(level, site.x, site.z, fixture.width(), fixture.depth())) return false;
        try {
            ArchitectureLabPlan p = HoldingCatalogue.read(fixture);
            int w = p.w, d = p.d, h = p.h + 2, plane = w * d;
            net.minecraft.world.level.block.state.BlockState[] pal = new net.minecraft.world.level.block.state.BlockState[p.palette.size()];
            for (int i = 0; i < pal.length; i++) pal[i] = resolveCatalogueBlock(p.palette.get(i));
            net.minecraft.world.level.block.state.BlockState[] groundLayer = new net.minecraft.world.level.block.state.BlockState[plane];
            boolean[] occupied = new boolean[plane];
            for (int i = 0; i < plane; i++) groundLayer[i] = pal[p.cells[i]];
            for (int i = 0; i < p.cells.length; i++) {
                if (p.cells[i] != 0) occupied[i % plane] = true;
            }
            HoldingTerrain.Shape shape = new HoldingTerrain.Shape(w, d, h, p.ax, groundLayer, occupied);
            HoldingTerrain.Plan earthwork = null;
            try {
                earthwork = HoldingTerrain.plan(level, site.x, site.z, tower.sizeChunks, shape, null, tower.towerSupports);
            } catch (IllegalArgumentException ex) {
                BannerClaim.LOGGER.warn("Player hold {} earthwork fallback ({}); using median height", site.name, ex.getMessage());
            }
            if (earthwork != null) {
                if (HoldingTerrain.apply(level, earthwork)) {
                    site.baseY = earthwork.baseY();
                    tower.towerBaseY = earthwork.baseY();
                    tower.towerSnapshot.put("terrainJournal", HoldingTerrain.journal(earthwork));
                    return true;
                }
            }
            // Fallback: median ground height
            java.util.List<Integer> heights = new java.util.ArrayList<>();
            for (int x = 0; x < w; x += Math.max(1, w / 4))
                for (int z = 0; z < d; z += Math.max(1, d / 4))
                    heights.add(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        site.x - w / 2 + x, site.z - d / 2 + z) - 1);
            heights.sort(Integer::compareTo);
            site.baseY = heights.get(heights.size() / 2);
            tower.towerBaseY = site.baseY;
            return true;
        } catch (Exception e) {
            BannerClaim.LOGGER.error("Failed to prepare player hold site {}", site.name, e);
            return false;
        }
    }

    /** Phase 3: Guarantee 100% schematic completion + banner core in smooth 512-block ticks. */
    public static boolean finishPlayerHold(net.minecraft.server.level.ServerLevel level,
                                           NpcKingdomManager.Territory tower,
                                           NpcKingdomManager.ConstructionSite site) {
        if (tower.towerPlaced) return true;
        if (!preparePlayerSite(level, tower, site)) return false;
        HoldingCatalogue.Fixture fixture = HoldingCatalogue.get(tower.towerTemplate);
        if (fixture == null) {
            return NpcHoldTower.build(level, tower, "", site);
        }
        String key = level.dimension().location() + ":" + tower.x + ":" + tower.z + ":" + tower.towerTemplate;
        FinishJob job = FINISH_JOBS.get(key);
        if (job == null) {
            try {
                ArchitectureLabPlan p = HoldingCatalogue.read(fixture);
                int w = p.w, d = p.d, h = p.h + 2, plane = w * d;
                net.minecraft.world.level.block.state.BlockState[] pal = new net.minecraft.world.level.block.state.BlockState[p.palette.size()];
                for (int i = 0; i < pal.length; i++) pal[i] = resolveCatalogueBlock(p.palette.get(i));
                net.minecraft.world.level.block.state.BlockState[] cells = new net.minecraft.world.level.block.state.BlockState[w * h * d];
                java.util.Arrays.fill(cells, net.minecraft.world.level.block.Blocks.STRUCTURE_VOID.defaultBlockState());
                boolean[] occupied = new boolean[plane];
                for (int i = 0; i < p.cells.length; i++) {
                    cells[i] = pal[p.cells[i]];
                    if (p.cells[i] != 0) occupied[i % plane] = true;
                }
                int cx = w / 2, cz = d / 2;
                int top = -1;
                for (int y = p.h - 1; y >= 0; y--) {
                    if (!cells[y * plane + cz * w + cx].isAir()) { top = y; break; }
                }
                int cy = (top >= 0 && cells[top * plane + cz * w + cx].isSolid()) ? top + 1 : Math.max(0, top + 1) + 1;
                int baseY = site.baseY != 0 ? site.baseY : tower.towerBaseY;
                tower.towerBaseY = baseY;
                job = new FinishJob(w, h, d, cx, cy, cz, baseY, cells, occupied);
                FINISH_JOBS.put(key, job);
            } catch (Exception e) {
                BannerClaim.LOGGER.error("Failed to load fixture {} for player hold completion", tower.towerTemplate, e);
                return false;
            }
        }
        int total = job.w * job.h * job.d;
        int writes = 0;
        int lx = tower.x - job.w / 2, lz = tower.z - job.d / 2;
        while (writes < 512 && job.phase < 2) {
            if (job.cursor >= total) { job.phase++; job.cursor = 0; continue; }
            int idx = job.cursor++;
            net.minecraft.world.level.block.state.BlockState target = job.cells[idx];
            if (target.is(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID)) continue;
            int x = idx % job.w, z = (idx / job.w) % job.d, y = idx / (job.w * job.d);
            if (!job.occupied[z * job.w + x]) continue;
            net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(lx + x, job.baseY + y, lz + z);
            if (job.phase == 0) {
                if (target.isAir()) {
                    if (!level.getBlockState(at).isAir()) { level.setBlock(at, target, 2); writes++; }
                } else if (!isAttachment(target)) {
                    if (!level.getBlockState(at).equals(target)) { level.setBlock(at, target, 2); writes++; }
                }
            } else {
                if (!target.isAir() && isAttachment(target)) {
                    if (!level.getBlockState(at).equals(target)) { level.setBlock(at, target, 2); writes++; }
                }
            }
        }
        if (job.phase < 2) return false;
        FINISH_JOBS.remove(key);
        net.minecraft.core.BlockPos core = new net.minecraft.core.BlockPos(lx + job.cx, job.baseY + job.cy, lz + job.cz);
        if (!level.getBlockState(core.below()).isSolid())
            level.setBlock(core.below(), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 2);
        level.setBlock(core, net.minecraft.world.level.block.Blocks.WHITE_BANNER.defaultBlockState(), 3);
        tower.towerPlaced = true;
        tower.towerBuildRevision = NpcHoldTower.revisionFor(tower);
        site.writtenIndices.clear();
        site.originalIds.clear();
        site.writtenLookup.clear();
        return true;
    }
}
