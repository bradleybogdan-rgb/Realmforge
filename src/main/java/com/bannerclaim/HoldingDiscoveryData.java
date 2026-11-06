package com.bannerclaim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-player known locations, persisted independently of claim ownership.
 * An operator's temporary Reveal All override never writes discovery data. */
final class HoldingDiscoveryData extends SavedData {
    private static final String DATA_NAME = "bannerclaim_known_holding_locations";
    private static final SavedData.Factory<HoldingDiscoveryData> FACTORY =
        new SavedData.Factory<>(HoldingDiscoveryData::new, HoldingDiscoveryData::load, null);

    private final Map<UUID, Set<String>> known = new HashMap<>();

    static HoldingDiscoveryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static String key(String dimension, int x, int z) {
        return dimension + "|" + x + "|" + z;
    }

    boolean knowsOrDetects(UUID viewer, String dimension, int x, int z, boolean currentlyDetected) {
        String key = key(dimension, x, z);
        Set<String> locations = known.get(viewer);
        if (locations != null && locations.contains(key)) return true;
        if (!currentlyDetected) return false;
        if (known.computeIfAbsent(viewer, ignored -> new HashSet<>()).add(key)) setDirty();
        return true;
    }

    private static HoldingDiscoveryData load(CompoundTag tag, HolderLookup.Provider registries) {
        HoldingDiscoveryData data = new HoldingDiscoveryData();
        ListTag players = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag player = players.getCompound(i);
            if (!player.hasUUID("uuid")) continue;
            Set<String> locations = new HashSet<>();
            for (Tag value : player.getList("locations", Tag.TAG_STRING))
                locations.add(value.getAsString());
            if (!locations.isEmpty()) data.known.put(player.getUUID("uuid"), locations);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag players = new ListTag();
        known.forEach((viewer, locations) -> {
            CompoundTag player = new CompoundTag();
            player.putUUID("uuid", viewer);
            ListTag entries = new ListTag();
            for (String location : locations) entries.add(StringTag.valueOf(location));
            player.put("locations", entries);
            players.add(player);
        });
        tag.put("players", players);
        return tag;
    }
}
