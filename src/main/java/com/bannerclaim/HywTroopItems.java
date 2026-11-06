package com.bannerclaim;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** Accept any Hundred Years War unit item that exposes an entity type, including artillery. */
public final class HywTroopItems {
    private HywTroopItems() {}
    public static boolean isUnit(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !"hundred_years_war".equals(id.getNamespace())) return false;
        try {
            Object result = stack.getItem().getClass().getMethod("getEntityType").invoke(stack.getItem());
            return result instanceof EntityType<?>;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }
}
