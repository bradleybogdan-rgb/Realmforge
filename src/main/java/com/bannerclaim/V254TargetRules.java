package com.bannerclaim;

import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

public final class V254TargetRules {
   private static final String MODE = "rf_v254_targets";
   private static final String RULES = "rf_v254_target_rules";
   public static final Set<String> NEUTRAL = Set.<String>of(
      "minecraft:bee",
      "minecraft:wolf",
      "minecraft:polar_bear",
      "minecraft:goat",
      "minecraft:llama",
      "minecraft:trader_llama",
      "minecraft:panda",
      "minecraft:dolphin",
      "minecraft:enderman",
      "minecraft:piglin",
      "minecraft:zombified_piglin",
      "minecraft:iron_golem",
      "minecraft:spider",
      "minecraft:cave_spider",
      "minecraft:fox"
   );
   private static int tickCounter;

   private V254TargetRules() {
   }

   public static String classify(String var0, MobCategory var1) {
      if (NEUTRAL.contains(var0)) {
         return "neutral";
      } else {
         return var1 == MobCategory.MONSTER ? "hostile" : "peaceful";
      }
   }

   public static String classify(Entity var0) {
      ResourceLocation var1 = BuiltInRegistries.ENTITY_TYPE.getKey(var0.getType());
      return classify(var1.toString(), var0.getType().getCategory());
   }

   public static String defaultRule(String var0) {
      return switch (var0) {
         case "hostile" -> "offensive";
         case "neutral" -> "defensive";
         default -> "ignore";
      };
   }

   private static PatrolManager.Patrol find(ServerPlayer var0, UUID var1) {
      PatrolManager.State var2 = PatrolManager.state(var0.serverLevel().getServer());

      for (PatrolManager.Patrol var4 : var2.patrols) {
         if (var1.equals(var4.id) && var0.getUUID().equals(var4.owner)) {
            return var4;
         }
      }

      return null;
   }

   public static boolean handle(ServerPlayer var0, RegimentCommandPayload var1) {
      String var2 = var1.action();
      if (!var2.startsWith("tg:")) {
         return false;
      } else if (var2.length() > 180) {
         return true;
      } else {
         UUID var3 = var1.company();
         PatrolManager.Patrol var4 = find(var0, var3);
         Entity var5 = var0.serverLevel().getEntity(var3);
         boolean var6 = var4 != null;
         if (!var6 && var5 instanceof DragonCompanion var7) {
            var6 = var7.belongsTo(var0.getUUID());
         } else if (!var6 && var5 instanceof OwnableEntity var8) {
            var6 = var0.getUUID().equals(var8.getOwnerUUID());
         }

         if (!var6) {
            return true;
         } else {
            String var14 = "";
            if (var2.startsWith("tg:set:")) {
               var14 = var2.substring(7);
               if (!Set.<String>of("hostile", "neutral", "mixed", "custom").contains(var14)) {
                  return true;
               }

               if (var4 != null) {
                  var4.v254TargetMode = var14;
                  var4.v254TargetRules = new CompoundTag();
               } else if (var5 != null) {
                  var5.getPersistentData().putString("rf_v254_targets", var14);
                  var5.getPersistentData().put("rf_v254_target_rules", new CompoundTag());
               }

               if (var5 instanceof DragonCompanion var9) {
                  var5.getPersistentData().putBoolean("rf_wheel_target_override", true);
                  var5.getPersistentData().putBoolean("rf_wheel_neutral", !var14.equals("hostile"));
               }
            } else {
               if (!var2.startsWith("tg:rule|")) {
                  return true;
               }

               String[] var16 = var2.split("\\|", 3);
               if (var16.length != 3) {
                  return true;
               }

               String var10 = var16[1];
               String var11 = var16[2];
               ResourceLocation var12 = ResourceLocation.tryParse(var10);
               if (var12 == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(var12) || !Set.<String>of("o", "d", "i").contains(var11)) {
                  return true;
               }

               CompoundTag var13;
               if (var4 != null) {
                  if (!"custom".equals(var4.v254TargetMode)) {
                     return true;
                  }

                  if (var4.v254TargetRules == null) {
                     var4.v254TargetRules = new CompoundTag();
                  }

                  var13 = var4.v254TargetRules;
               } else {
                  if (var5 == null || !"custom".equals(var5.getPersistentData().getString("rf_v254_targets"))) {
                     return true;
                  }

                  var13 = var5.getPersistentData().getCompound("rf_v254_target_rules");
               }

               if (var13.getAllKeys().size() < 2048 || var13.contains(var10)) {
                  var13.putString(var10, var11);
               }

               if (var4 == null && var5 != null) {
                  var5.getPersistentData().put("rf_v254_target_rules", var13);
               }
            }

            if (var4 != null) {
               PatrolManager.state(var0.serverLevel().getServer()).setDirty();
            }

            return true;
         }
      }
   }

   public static void save(PatrolManager.Patrol var0, CompoundTag var1) {
      if (var0.v254TargetMode != null && !var0.v254TargetMode.isBlank()) {
         var1.putString("rfTargetMode", var0.v254TargetMode);
      }

      if (var0.v254TargetRules != null) {
         var1.put("rfTargetRules", var0.v254TargetRules.copy());
      }
   }

   public static void load(PatrolManager.Patrol var0, CompoundTag var1) {
      var0.v254TargetMode = var1.getString("rfTargetMode");
      var0.v254TargetRules = var1.contains("rfTargetRules") ? var1.getCompound("rfTargetRules").copy() : new CompoundTag();
   }

   private static String mode(Entity var0) {
      if (var0.getPersistentData().hasUUID("BannerClaimPatrolId") && var0.level() instanceof ServerLevel var1) {
         UUID var5 = var0.getPersistentData().getUUID("BannerClaimPatrolId");

         for (PatrolManager.Patrol var4 : PatrolManager.state(var1.getServer()).patrols) {
            if (var5.equals(var4.id)) {
               return var4.v254TargetMode == null ? "" : var4.v254TargetMode;
            }
         }
      }

      return var0.getPersistentData().getString("rf_v254_targets");
   }

   private static CompoundTag rules(Entity var0) {
      if (var0.getPersistentData().hasUUID("BannerClaimPatrolId") && var0.level() instanceof ServerLevel var1) {
         UUID var5 = var0.getPersistentData().getUUID("BannerClaimPatrolId");

         for (PatrolManager.Patrol var4 : PatrolManager.state(var1.getServer()).patrols) {
            if (var5.equals(var4.id)) {
               return var4.v254TargetRules == null ? new CompoundTag() : var4.v254TargetRules;
            }
         }
      }

      return var0.getPersistentData().getCompound("rf_v254_target_rules");
   }

   private static boolean defense(Entity var0, LivingEntity var1) {
      return !(var0 instanceof LivingEntity var2) ? false : var1 == var2.getLastHurtByMob() || var1 == var2.getLastHurtMob();
   }

   public static boolean permits(Entity var0, LivingEntity var1) {
      if (var1 == null) {
         return false;
      } else {
         String var2 = mode(var0);
         if (var2.isEmpty()) {
            return true;
         } else if (var1 instanceof Player) {
            return false;
         } else {
            if (var1 instanceof OwnableEntity var3 && var3.getOwnerUUID() != null) {
               return false;
            }

            String var9 = classify(var1);
            if (var2.equals("hostile")) {
               return var9.equals("hostile") || defense(var0, var1);
            } else if (var2.equals("neutral")) {
               return var9.equals("neutral") || defense(var0, var1);
            } else if (var2.equals("mixed")) {
               return !var9.equals("peaceful") || defense(var0, var1);
            } else if (!var2.equals("custom")) {
               return true;
            } else {
               ResourceLocation var4 = BuiltInRegistries.ENTITY_TYPE.getKey(var1.getType());
               String var5 = rules(var0).getString(var4.toString());
               String var10000;
               if (var5.isEmpty()) {
                  var10000 = defaultRule(var9);
               } else {
                  switch (var5) {
                     case "o":
                        var10000 = "offensive";
                        break;
                     case "d":
                        var10000 = "defensive";
                        break;
                     default:
                        var10000 = "ignore";
                  }
               }

               String var6 = var10000;
               return var6.equals("offensive") || var6.equals("defensive") && defense(var0, var1);
            }
         }
      }
   }

   public static void tick(Post var0) {
      if (++tickCounter % 10 == 0) {
         for (ServerPlayer var2 : var0.getServer().getPlayerList().getPlayers()) {
            List<Mob> var3 = var2.serverLevel().getEntitiesOfClass(Mob.class, var2.getBoundingBox().inflate(48.0));
            int var4 = 0;

            for (Mob var6 : var3) {
               if (++var4 > 256) {
                  break;
               }

               if (var6 instanceof OwnableEntity var7 && var2.getUUID().equals(var7.getOwnerUUID())) {
                  LivingEntity var8 = var6.getTarget();
                  if (var8 != null && !permits(var6, var8)) {
                     var6.setTarget(null);
                  }
               }
            }
         }
      }
   }

   public static boolean dragonGate(boolean var0, DragonCompanion var1, LivingEntity var2) {
      return var0 && permits(var1, var2);
   }

   public static boolean regimentGate(boolean var0, Mob var1, LivingEntity var2) {
      return mode(var1).isEmpty() ? var0 : permits(var1, var2);
   }
}
