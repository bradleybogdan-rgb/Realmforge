package com.bannerclaim.ascendancy.dragonborn;

import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

final class DragonResearch {
    private static final String KEY = "RealmforgeDragonResearch";
    final int[] evidence = new int[5];
    final int[] modulation = new int[5];
    final int[] refinements = new int[5];
    final int[] merit = new int[5];
    int completed;
    int chapter;
    int stage;
    int care;
    UUID companion;
    BlockPos desk;
    String dimension = "";
    String companionDimension = "";
    boolean staying;
    long nextCare;

    static DragonResearch load(Player player) {
        CompoundTag data = player.getPersistentData().getCompound(KEY);
        DragonResearch state = new DragonResearch();
        read(data, "evidence", state.evidence, 7);
        read(data, "modulation", state.modulation, 3);
        read(data, "refinements", state.refinements, 0x3FFFF);
        read(data, "merit", state.merit, 12);
        state.completed = data.getInt("completed") & 31;
        state.chapter = Math.clamp(data.getInt("chapter"), 0, 4);
        state.stage = Math.clamp(data.getInt("stage"), 0, 3);
        state.care = Math.clamp(data.getInt("care"), 0, 3);
        if (data.hasUUID("companion")) state.companion = data.getUUID("companion");
        if (data.contains("desk", Tag.TAG_LONG)) state.desk = BlockPos.of(data.getLong("desk"));
        state.dimension = data.getString("dimension");
        state.companionDimension = data.getString("companionDimension");
        state.staying = data.getBoolean("staying");
        state.nextCare = data.getLong("nextCare");
        return state;
    }

    private static void read(CompoundTag data, String key, int[] into, int max) {
        int[] entries = data.getIntArray(key);
        for (int i = 0; i < Math.min(into.length, entries.length); i++) into[i] = Math.clamp(entries[i], 0, max);
    }

    boolean completed(int id) { return (completed & 1 << id) != 0; }
    int refinement(int chapter, int bit) {
        return modulation[chapter] == 0 ? 0 : (refinements[chapter] >>> refinementBit(chapter, bit)) & 1;
    }
    int refinementBit(int chapter, int bit) { return (modulation[chapter] - 1) * 6 + bit; }

    void save(Player player) {
        CompoundTag data = new CompoundTag();
        data.putIntArray("evidence", Arrays.copyOf(evidence, evidence.length));
        data.putIntArray("modulation", Arrays.copyOf(modulation, modulation.length));
        data.putIntArray("refinements", Arrays.copyOf(refinements, refinements.length));
        data.putIntArray("merit", Arrays.copyOf(merit, merit.length));
        data.putInt("completed", completed);
        data.putInt("chapter", chapter);
        data.putInt("stage", stage);
        data.putInt("care", care);
        if (companion != null) data.putUUID("companion", companion);
        if (desk != null) data.putLong("desk", desk.asLong());
        data.putString("dimension", dimension);
        data.putString("companionDimension", companionDimension);
        data.putBoolean("staying", staying);
        data.putLong("nextCare", nextCare);
        player.getPersistentData().put(KEY, data);
    }
}
