package com.bannerclaim;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Lazy, bounded one-time deployment of the new village noticeboard next to vanilla bells.
 * Never changes the bell (villagers still need it as their meeting POI), never generates
 * chunks, and never destroys an existing block to make room for a new board.
 */
public final class NoticeBoardVillagePlacement {
    private static final String DATA_KEY = "bannerclaim_village_noticeboard_placement_v1";
    private static final SavedData.Factory<PlacedSites> FACTORY =
        new SavedData.Factory<>(PlacedSites::new, PlacedSites::load, null);

    private static final class PlacedSites extends SavedData {
        final Set<String> attempted = new HashSet<>();

        static PlacedSites load(CompoundTag tag, HolderLookup.Provider registries) {
            PlacedSites sites = new PlacedSites();
            for (Tag entry : tag.getList("sites", Tag.TAG_STRING))
                if (!entry.getAsString().isBlank()) sites.attempted.add(entry.getAsString());
            return sites;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag entries = new ListTag();
            for (String site : attempted) entries.add(StringTag.valueOf(site));
            tag.put("sites", entries);
            return tag;
        }
    }

    private static String key(ServerLevel level, BlockPos bell) {
        return level.dimension().location() + "|" + bell.getX() + "," + bell.getY() + "," + bell.getZ();
    }

    /** Search only loaded blocks, not chunk loading or terrain generation. */
    static boolean boardNear(ServerLevel level, BlockPos center, int radius) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++)
                for (int y = -3; y <= 3; y++) {
                    BlockPos at = center.offset(x, y, z);
                    if (level.hasChunkAt(at) && level.getBlockState(at).is(NoticeBoardBlocks.NOTICE_BOARD.get()))
                        return true;
                }
        return false;
    }

    private static Direction towardsBell(BlockPos root, BlockPos bell) {
        int dx = bell.getX() - root.getX(), dz = bell.getZ() - root.getZ();
        return Math.abs(dx) > Math.abs(dz)
            ? dx > 0 ? Direction.EAST : Direction.WEST
            : dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static boolean deploy(ServerLevel level, BlockPos bell) {
        if (boardNear(level, bell, 9)) return true;
        // Put the noticeboard within sight of the bell, preferably on a flat piece
        // of ground. The three columns must stand on sturdy blocks and the full 3x3
        // footprint must be unobstructed. A village path/crop/house is never removed.
        for (int radius = 3; radius <= 8; radius++)
            for (int dx = -radius; dx <= radius; dx++)
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy : new int[]{0, -1, 1, -2, 2}) {
                        BlockPos root = bell.offset(dx, dy, dz);
                        Direction facing = towardsBell(root, bell);
                        BlockPos far = root.relative(facing.getClockWise(), 2);
                        if (!level.hasChunkAt(root) || !level.hasChunkAt(far)
                            || !level.getWorldBorder().isWithinBounds(root)
                            || !level.getWorldBorder().isWithinBounds(far)) continue;
                        if (NoticeBoardBlock.placeVillageBoard(level, root, facing)) return true;
                    }
                }
        return false;
    }

    @SubscribeEvent public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // Once every 30 seconds; examine only villagers already loaded near online players.
        if (server.getTickCount() % 600 != 0) return;
        PlacedSites sites = server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_KEY);
        Set<String> visitedThisTick = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) continue;
            for (Villager villager : level.getEntitiesOfClass(Villager.class,
                     player.getBoundingBox().inflate(42), Villager::isAlive)) {
                BlockPos bell = villager.getBrain().getMemory(MemoryModuleType.MEETING_POINT)
                    .filter(point -> point.dimension().equals(level.dimension()))
                    .map(point -> point.pos()).orElse(null);
                if (bell == null || !level.hasChunkAt(bell)
                    || !level.getBlockState(bell).is(Blocks.BELL)) continue;
                String identity = key(level, bell);
                if (!visitedThisTick.add(identity) || sites.attempted.contains(identity)) continue;
                if (deploy(level, bell)) {
                    sites.attempted.add(identity);
                    sites.setDirty();
                }
            }
        }
    }
}
