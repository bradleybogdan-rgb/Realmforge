package com.bannerclaim;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** A roster slot is one actual vanilla mob, not an HYW soldier wearing a disguise. */
public final class MobUnitCatalog {
    private static final String TYPE = "BannerClaimMobType";
    private static final String HEALTH = "BannerClaimMobHealth";
    private MobUnitCatalog() { }

    public static boolean isContract(ItemStack stack) {
        return !stack.isEmpty() && stack.is(LedgerItems.MOB_CONTRACT.get()) && type(stack) != null;
    }
    public static boolean canCustomize(ItemStack stack) {
        return !stack.isEmpty() && stack.is(LedgerItems.MOB_CONTRACT.get());
    }
    public static ResourceLocation type(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof SpawnEggItem egg) {
            ResourceLocation id=BuiltInRegistries.ENTITY_TYPE.getKey(egg.getType(stack));
            return id != null && "minecraft".equals(id.getNamespace()) ? id : null;
        }
        if (!canCustomize(stack)) return null;
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return ResourceLocation.tryParse(tag.getString(TYPE));
    }
    public static boolean isVanillaMob(ResourceLocation id, Level level) {
        if (id == null || !"minecraft".equals(id.getNamespace())) return false;
        EntityType<?> type=BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) return false;
        try {
            // EntityType#create does not spawn or initialize the mob in the world.
            return type.create(level) instanceof Mob;
        } catch (RuntimeException ex) { return false; }
    }
    public static boolean typeOfEntityIsHyw(Entity e) {
        return e.getType()!=null && "hundred_years_war".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
    }
    public static Mob create(ItemStack stack, Level level) {
        ResourceLocation id=type(stack);
        if (!isVanillaMob(id,level)) return null;
        Entity entity=BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        if (!(entity instanceof Mob mob)) return null;
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return mob;
    }
    /** Restore saved injuries only after customizer health modifiers were applied. */
    public static void restoreHealth(ItemStack stack,Mob mob) {
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(tag.contains(HEALTH))mob.setHealth(Math.max(0.5F,Math.min(mob.getMaxHealth(),tag.getFloat(HEALTH))));
    }
    public static void setType(ItemStack stack,ResourceLocation type) {
        if (!canCustomize(stack)) return;
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        tag.putString(TYPE,type.toString());
        tag.remove(HEALTH);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(
            type.getPath().replace('_',' ')+" regiment contract"));
    }
    public static void saveSurvivor(ItemStack stack,Mob mob) {
        if (!canCustomize(stack)) return;
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        tag.putFloat(HEALTH,Math.max(0.5F,mob.getHealth()));
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
    }
}
