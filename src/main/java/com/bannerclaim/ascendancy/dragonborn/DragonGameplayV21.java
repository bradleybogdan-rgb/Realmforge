package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.UnifiedWheelServer;
import com.bannerclaim.V254TargetRules;
import com.bannerclaim.ascendancy.dragonborn.DragonPackets.CompanionAction;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class DragonGameplayV21 {
   private static final WeakHashMap<DragonCompanion, Boolean> BREATH_ACTIVE = new WeakHashMap<DragonCompanion, Boolean>();
   private static final WeakHashMap<DragonCompanion, Integer> IDLE_DUE = new WeakHashMap<DragonCompanion, Integer>();
   private static final WeakHashMap<DragonCompanion, Vec3> AIR_PATROL = new WeakHashMap<DragonCompanion, Vec3>();
   private static final WeakHashMap<DragonCompanion, UUID> DEFENSE_TARGET = new WeakHashMap<DragonCompanion, UUID>();
   private static final WeakHashMap<DragonCompanion, Integer> DEFENSE_UNTIL = new WeakHashMap<DragonCompanion, Integer>();

   private DragonGameplayV21() {
   }

   private static boolean owned(DragonCompanion var0, Player var1) {
      return var0.getOwnerUUID() != null && var0.getOwnerUUID().equals(var1.getUUID());
   }

   public static InteractionResult interact(DragonCompanion var0, Player var1, InteractionHand var2) {
      if (owned(var0, var1) && var0.stage() == 3 && !var0.isVehicle()) {
         ItemStack var3 = var1.getItemInHand(var2);
         if (var3.is(Items.SADDLE)) {
            if (!var0.level().isClientSide()) {
               if (!var0.rfSaddled) {
                  var0.rfSaddled = true;
                  if (!var1.getAbilities().instabuild) {
                     var3.shrink(1);
                  }

                  ((ServerPlayer)var1).sendSystemMessage(Component.literal("Your dragon is now saddled. Right-click with an empty hand to ride."));
               } else {
                  ((ServerPlayer)var1).sendSystemMessage(Component.literal("This dragon already has a saddle."));
               }
            }

            return InteractionResult.sidedSuccess(var0.level().isClientSide());
         } else if (var3.isEmpty() && !var1.isShiftKeyDown()) {
            if (!var0.level().isClientSide()) {
               if (!var0.rfSaddled) {
                  ((ServerPlayer)var1).sendSystemMessage(Component.literal("Your stage 3 dragon needs a saddle before it can be ridden."));
               } else if (!var0.orders.airborne && var0.onGround()) {
                  var0.orders.command(var0, "follow", var0.blockPosition(), "off");
                  var1.startRiding(var0);
               } else {
                  ((ServerPlayer)var1).sendSystemMessage(Component.literal("Wait until your dragon lands before mounting."));
               }
            }

            return InteractionResult.sidedSuccess(var0.level().isClientSide());
         } else {
            return InteractionResult.PASS;
         }
      } else {
         return InteractionResult.PASS;
      }
   }

   public static boolean order(ServerPlayer var0, int var1, CompanionAction var2) {
      DragonCompanion var3 = null;
      if (var0.level() instanceof ServerLevel var4 && var4.getEntity(var1) instanceof DragonCompanion var6) {
         var3 = var6;
      }

      if (var3 == null || !owned(var3, var0) || !var3.isAlive() || var3.distanceToSqr(var0) > 1024.0) {
         return false;
      } else if (var2 == CompanionAction.MOUNT && !var3.rfSaddled) {
         var0.sendSystemMessage(Component.literal("Equip a saddle on your stage 3 dragon before riding."));
         return true;
      } else if (var2 == CompanionAction.HUNT_ENEMIES) {
         boolean var10 = !var3.rfTargetNeutral();
         var3.rfTargetNeutral(var10);
         var0.sendSystemMessage(
            Component.literal(
               var10 ? "Dragon targets: hostile enemies AND unowned neutral creatures." : "Dragon targets: hostile monsters and enemy kingdoms only."
            )
         );
         return true;
      } else if (var2 != CompanionAction.HUNT_BOTH && var2 != CompanionAction.HUNT_NEUTRAL && var2 != CompanionAction.STAY && var2 != CompanionAction.FOLLOW) {
         return false;
      } else {
         boolean var9 = var2 == CompanionAction.FOLLOW;
         String var12 = var9 ? "follow" : (var2 == CompanionAction.STAY ? "stay" : (var2 == CompanionAction.HUNT_NEUTRAL ? "guard" : "hunt"));
         var3.orders.command(var3, var9 ? "follow" : "hold", var3.blockPosition(), "off");
         var3.orders.mode = var12;
         var3.orders.anchor = var3.blockPosition();
         DragonResearch var13 = DragonResearch.load(var0);
         var13.staying = !var9;
         var13.save(var0);

         var0.sendSystemMessage(Component.literal(switch (var12) {
            case "follow" -> "Dragon following: maintaining about 16 blocks' distance and defending you.";
            case "stay" -> "Dragon staying: it will hold its exact position and attack threats within range.";
            case "guard" -> "Dragon guarding: it may leave its post to protect nearby allies.";
            default -> "Dragon hunting: roaming to find targets allowed by its target policy.";
         }));
         return true;
      }
   }

   public static String label(DragonCompanion var0, CompanionAction var1) {
      if (var1 == CompanionAction.HUNT_ENEMIES) {
         return var0.rfTargetNeutral() ? "Targets: Neutral" : "Targets: Enemy";
      } else if (var1 == CompanionAction.HUNT_BOTH) {
         return "Hunt / Roam";
      } else {
         return var1 == CompanionAction.HUNT_NEUTRAL ? "Guard" : var1.label;
      }
   }

   private static boolean allies(DragonCompanion var0, LivingEntity var1, ServerLevel var2) {
      if (var1 != var0 && var1.isAlive()) {
         if (var1.getUUID().equals(var0.getOwnerUUID())) {
            return true;
         } else {
            if (var1 instanceof DragonCompanion var3 && Objects.equals(var3.getOwnerUUID(), var0.getOwnerUUID())) {
               return true;
            }

            if (var1 instanceof OwnableEntity var4 && Objects.equals(var4.getOwnerUUID(), var0.getOwnerUUID())) {
               return true;
            }

            return var0.isAlliedTo(var1) ? true : KingdomMobAllegiance.allied(var2.getServer(), var0, var1);
         }
      } else {
         return true;
      }
   }

   public static boolean targetAllowed(DragonCompanion var0, LivingEntity var1, ServerLevel var2) {
      if (!UnifiedWheelServer.dragonAggressionAllowed(var0)) {
         return V254TargetRules.dragonGate(false, var0, var1);
      } else if (allies(var0, var1, var2)) {
         return V254TargetRules.dragonGate(false, var0, var1);
      } else {
         boolean var3 = var1 == var0.getLastHurtByMob();
         ServerPlayer var4 = var0.getOwnerUUID() == null ? null : var2.getServer().getPlayerList().getPlayer(var0.getOwnerUUID());
         if (var4 != null && var4.level() == var2) {
            var3 |= var1 == var4.getLastHurtByMob() || var1 == var4.getLastHurtMob();
         }

         if (var1 instanceof Player) {
            return V254TargetRules.dragonGate(false, var0, var1);
         } else {
            if (var1 instanceof OwnableEntity var5 && var5.getOwnerUUID() != null) {
               return V254TargetRules.dragonGate(false, var0, var1);
            }

            if (var3) {
               return V254TargetRules.dragonGate(true, var0, var1);
            } else {
               UUID var9 = DEFENSE_TARGET.get(var0);
               if (var9 != null && var9.equals(var1.getUUID()) && var0.tickCount <= DEFENSE_UNTIL.getOrDefault(var0, Integer.valueOf(-1))) {
                  return V254TargetRules.dragonGate(true, var0, var1);
               } else {
                  String var6 = KingdomMobAllegiance.kingdom(var2.getServer(), var0);
                  String var7 = KingdomMobAllegiance.kingdom(var2.getServer(), var1);
                  boolean var8 = !var6.isBlank()
                     && !var7.isBlank()
                     && !var6.equals(var7)
                     && "HOSTILE".equals(DiplomacyManager.kingdomStatus(var2.getServer(), var6, var7));
                  if (var8 || var1 instanceof Enemy) {
                     return V254TargetRules.dragonGate(true, var0, var1);
                  } else if (!UnifiedWheelServer.dragonNeutral(var0)) {
                     return V254TargetRules.dragonGate(false, var0, var1);
                  } else {
                     return !var7.isBlank() ? V254TargetRules.dragonGate(false, var0, var1) : V254TargetRules.dragonGate(var1 instanceof Animal, var0, var1);
                  }
               }
            }
         }
      }
   }

   private static LivingEntity defensiveTarget(DragonCompanion var0, ServerLevel var1, int var2) {
      ServerPlayer var3 = var0.getOwnerUUID() == null ? null : var1.getServer().getPlayerList().getPlayer(var0.getOwnerUUID());
      ArrayList<LivingEntity> var4 = new ArrayList<>();
      var4.add(var0);
      if (var3 != null) {
         var4.add(var3);
      }

      if ("guard".equals(var0.orders.mode)) {
         for (LivingEntity var6 : var1.<LivingEntity>getEntitiesOfClass(
            LivingEntity.class, var0.getBoundingBox().inflate((double)var2), var3x -> var3x != var0 && var3x != var3 && allies(var0, var3x, var1)
         )) {
            var4.add(var6);
         }
      }

      for (LivingEntity var10 : var4) {
         if (var10 != null && var10.level() == var1 && !(var10.distanceToSqr(var0) > (double)(var2 * var2))) {
            LivingEntity var7 = var10.getLastHurtByMob();
            if (var7 != null && var7.isAlive() && !(var7 instanceof Player) && !allies(var0, var7, var1) && var0.distanceToSqr(var7) <= (double)(var2 * var2)) {
               DEFENSE_TARGET.put(var0, var7.getUUID());
               DEFENSE_UNTIL.put(var0, var0.tickCount + 200);
               return var7;
            }

            if (var10 == var3) {
               LivingEntity var8 = var3.getLastHurtMob();
               if (var8 != null && var8.isAlive() && targetAllowed(var0, var8, var1) && var0.distanceToSqr(var8) <= (double)(var2 * var2)) {
                  return var8;
               }
            }
         }
      }

      return null;
   }

   private static double distanceSquared(BlockPos var0, BlockPos var1) {
      double var2 = (double)(var0.getX() - var1.getX());
      double var4 = (double)(var0.getY() - var1.getY());
      double var6 = (double)(var0.getZ() - var1.getZ());
      return var2 * var2 + var4 * var4 + var6 * var6;
   }

   private static LivingEntity nearbyTarget(DragonCompanion var0, ServerLevel var1, int var2, BlockPos var3) {
      LivingEntity var4 = null;
      double var5 = Double.POSITIVE_INFINITY;

      for (LivingEntity var8 : var1.<LivingEntity>getEntitiesOfClass(
         LivingEntity.class, var0.getBoundingBox().inflate((double)var2), var2x -> targetAllowed(var0, var2x, var1)
      )) {
         double var9 = var0.distanceToSqr(var8);
         if (!(var9 > (double)(var2 * var2)) && (var3 == null || !(distanceSquared(var8.blockPosition(), var3) > (double)(var2 * var2))) && var9 < var5) {
            var5 = var9;
            var4 = var8;
         }
      }

      return var4;
   }

   public static boolean specialTick(DragonWarOrders var0, DragonCompanion var1, ServerLevel var2) {
      String var3 = var0.mode;
      if (!"stay".equals(var3) && !"guard".equals(var3) && !"hunt".equals(var3)) {
         return false;
      } else {
         if (var0.anchor == null) {
            var0.anchor = var1.blockPosition();
         }

         if (var1.isVehicle()) {
            return false;
         } else if ("stay".equals(var3)) {
            var1.getNavigation().stop();
            Vec3 var9 = var1.getDeltaMovement();
            var1.setDeltaMovement(new Vec3(0.0, var0.airborne ? 0.0 : var9.y, 0.0));
            if (var1.tickCount % 10 == 0) {
               LivingEntity var11 = defensiveTarget(var1, var2, 26);
               if (var11 == null) {
                  var11 = nearbyTarget(var1, var2, 26, var0.anchor);
               }

               var1.setTarget(var11);
            }

            return true;
         } else {
            int var4 = "guard".equals(var3) ? 40 : 80;
            if (var1.tickCount % 10 == 0) {
               LivingEntity var5 = defensiveTarget(var1, var2, var4);
               if (var5 == null) {
                  var5 = nearbyTarget(var1, var2, var4, var0.anchor);
               }

               var1.setTarget(var5);
            }

            LivingEntity var10 = var1.getTarget();
            if (var0.airborne) {
               Vec3 var6;
               if (var10 != null && var10.isAlive() && targetAllowed(var1, var10, var2)) {
                  var6 = var10.position().add(new Vec3(0.0, 9.0, 0.0));
               } else if ("guard".equals(var3)) {
                  var6 = new Vec3((double)var0.anchor.getX() + 0.5, (double)(var0.anchor.getY() + 12), (double)var0.anchor.getZ() + 0.5);
               } else {
                  var6 = AIR_PATROL.get(var1);
                  if (var6 == null || var1.tickCount % 210 == 0 || var1.position().distanceToSqr(var6) < 36.0) {
                     var6 = new Vec3(
                        (double)(var0.anchor.getX() + var1.getRandom().nextInt(81) - 40),
                        (double)(var0.anchor.getY() + 12 + var1.getRandom().nextInt(12)),
                        (double)(var0.anchor.getZ() + var1.getRandom().nextInt(81) - 40)
                     );
                     AIR_PATROL.put(var1, var6);
                  }
               }

               Vec3 var7 = var6.subtract(var1.position());
               if (var7.length() > 3.0) {
                  Vec3 var8 = var7.normalize().scale(var10 == null ? 0.42 : 0.6);
                  var1.setDeltaMovement(var1.getDeltaMovement().lerp(var8, 0.18));
               } else {
                  var1.setDeltaMovement(var1.getDeltaMovement().scale(0.78));
               }
            } else if (var10 != null && var10.isAlive() && targetAllowed(var1, var10, var2)) {
               if (var1.distanceToSqr(var10) > 64.0 && var1.tickCount % 10 == 0) {
                  var1.getNavigation().moveTo(var10, 1.18);
               }
            } else if ("guard".equals(var3)) {
               if (distanceSquared(var1.blockPosition(), var0.anchor) > 100.0) {
                  BlockPos var12 = var0.anchor;
                  if (var1.tickCount % 10 == 0) {
                     var1.getNavigation().moveTo((double)var12.getX() + 0.5, (double)var12.getY(), (double)var12.getZ() + 0.5, 1.1);
                  }
               } else {
                  var1.getNavigation().stop();
               }
            } else if (var1.tickCount % 100 == 0 || var1.getNavigation().isDone()) {
               int var13 = var0.anchor.getX() + var1.getRandom().nextInt(101) - 50;
               int var14 = var0.anchor.getZ() + var1.getRandom().nextInt(101) - 50;
               var1.getNavigation().moveTo((double)var13, (double)var0.anchor.getY(), (double)var14, 1.0);
            }

            return true;
         }
      }
   }

   public static void tick(DragonCompanion var0) {
      if (var0.level() instanceof ServerLevel var1 && var0.stage() != 0 && var0.isAlive()) {
         if (var0.tickCount % 10 == 0 && "follow".equals(var0.orders.mode) && !var0.isVehicle()) {
            LivingEntity var7 = defensiveTarget(var0, var1, 40);
            if (var7 == null) {
               var7 = nearbyTarget(var0, var1, 32, null);
            }

            var0.setTarget(var7);
         }

         if ("follow".equals(var0.orders.mode) && !var0.isVehicle() && !var0.orders.airborne && var0.tickCount % 10 == 0) {
            ServerPlayer var8 = var0.getOwnerUUID() == null ? null : var1.getServer().getPlayerList().getPlayer(var0.getOwnerUUID());
            if (var8 != null && var8.level() == var1 && var0.getTarget() == null) {
               double var3 = Math.toRadians((double)var8.getYRot());
               Vec3 var5 = new Vec3(16.0 * Math.sin(var3), 0.0, -16.0 * Math.cos(var3));
               Vec3 var6 = var8.position().add(var5);
               if (var0.position().distanceToSqr(var6) <= 16.0) {
                  var0.getNavigation().stop();
               } else {
                  var0.getNavigation().moveTo(var6.x, var6.y, var6.z, 1.15);
               }
            }
         }

         if ("stay".equals(var0.orders.mode)) {
            var0.getNavigation().stop();
            Vec3 var9 = var0.getDeltaMovement();
            var0.setDeltaMovement(new Vec3(0.0, var0.orders.airborne ? 0.0 : var9.y, 0.0));
         }

         audio(var0);
         return;
      }
   }

   private static void audio(DragonCompanion var0) {
      boolean var1 = CompanionBreath.kind(var0.combatAnimation()) != null;
      boolean var2 = Boolean.TRUE.equals(BREATH_ACTIVE.put(var0, var1));
      if (var1 && !var2) {
         String var3 = var0.survivalSpecies().toLowerCase(Locale.ROOT);
         SoundEvent var4 = var3.contains("sea") ? DragonSounds.SEA_BREATH : (var3.contains("cave") ? DragonSounds.CAVE_BREATH : DragonSounds.FOREST_BREATH);
         var0.playSound(var4, 2.35F, 0.94F + var0.getRandom().nextFloat() * 0.12F);
      }

      int var5 = IDLE_DUE.computeIfAbsent(var0, var1x -> var0.tickCount + 140 + var0.getRandom().nextInt(220));
      if (var0.tickCount >= var5 && !var1 && var0.getTarget() == null && !var0.isVehicle()) {
         boolean var6 = var0.getRandom().nextInt(9) == 0;
         var0.playSound(var6 ? DragonSounds.IDLE_ROAR : DragonSounds.IDLE_GROWL, var6 ? 1.55F : 0.94F, 0.85F + var0.getRandom().nextFloat() * 0.28F);
         IDLE_DUE.put(var0, var0.tickCount + 200 + var0.getRandom().nextInt(360));
      }

      if (var0.orders.airborne && !var0.onGround() && var0.getDeltaMovement().horizontalDistanceSqr() > 0.014 && var0.tickCount % 22 == 5) {
         var0.playSound(DragonSounds.WING_FLAP, 1.35F, 0.85F + var0.getRandom().nextFloat() * 0.15F);
      }
   }

   public static boolean issueSelected(ServerPlayer var0, DragonCompanion var1, String var2) {
      return order(var0, var1.getId(), CompanionAction.valueOf(var2));
   }
}
