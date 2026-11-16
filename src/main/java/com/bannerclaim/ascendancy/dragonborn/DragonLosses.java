package com.bannerclaim.ascendancy.dragonborn;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Reconciles companion deaths while the keeper is offline. An unloaded dragon is still owned. */
final class DragonLosses extends SavedData {
    private static final Factory<DragonLosses> FACTORY = new Factory<>(DragonLosses::new, DragonLosses::read, null);
    private final Map<UUID, UUID> pending = new HashMap<>();

    static DragonLosses get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "realmforge_dragon_losses");
    }

    void record(UUID keeper, UUID dragon) {
        pending.put(keeper, dragon);
        setDirty();
    }

    UUID take(UUID keeper) {
        UUID dragon = pending.remove(keeper);
        if (dragon != null) setDirty();
        return dragon;
    }

    @Override public CompoundTag save(CompoundTag data, HolderLookup.Provider lookup) {
        pending.forEach((keeper, dragon) -> data.putUUID(keeper.toString(), dragon));
        return data;
    }

    private static DragonLosses read(CompoundTag data, HolderLookup.Provider lookup) {
        DragonLosses losses = new DragonLosses();
        for (String keeper : data.getAllKeys()) if (data.hasUUID(keeper)) {
            try { losses.pending.put(UUID.fromString(keeper), data.getUUID(keeper)); }
            catch (IllegalArgumentException ignored) { }
        }
        return losses;
    }
}
