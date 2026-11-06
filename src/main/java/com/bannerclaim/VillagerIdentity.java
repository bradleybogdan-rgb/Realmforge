package com.bannerclaim;

import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.npc.Villager;

/** Conversation identity, never a replacement for a player's name-tag choice. */
public final class VillagerIdentity {
    private VillagerIdentity() {}
    private static final String NAME_TAG = "bannerclaim_generated_villager_name";

    public static String displayName(Villager villager) {
        Component custom = villager.getCustomName();
        if (custom != null && !custom.getString().isBlank()) return custom.getString();
        var data = villager.getPersistentData();
        String stored = data.getString(NAME_TAG);
        if (stored.length() < 2 || stored.length() > 40) {
            stored = VillagerNameGenerator.forUuid(villager.getUUID());
            data.putString(NAME_TAG, stored);
        }
        return stored;
    }

    public static String profession(Villager villager) {
        // Use the villager's actual profession holder, not the default entity name.
        var professionKey = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
        String key = professionKey == null ? "unemployed" : professionKey.getPath();
        if (key.equals("none")) key = "unemployed";
        StringBuilder title = new StringBuilder(key.length());
        boolean uppercase = true;
        for (char ch : key.replace('_', ' ').toCharArray()) {
            if (ch == ' ') { title.append(ch); uppercase = true; }
            else { title.append(uppercase ? Character.toUpperCase(ch) : ch); uppercase = false; }
        }
        return title.toString();
    }
}
