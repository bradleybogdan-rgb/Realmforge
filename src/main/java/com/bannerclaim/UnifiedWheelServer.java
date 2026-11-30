package com.bannerclaim;

import com.bannerclaim.RegimentSyncPayload.Entry;
import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import com.bannerclaim.ascendancy.dragonborn.DragonGameplayV21;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

public final class UnifiedWheelServer {
   private static final Map<UUID, UnifiedWheelServer.Order> TAMES = new HashMap<UUID, UnifiedWheelServer.Order>();
   private static final Map<UUID, UnifiedWheelServer.Order> REGIMENTS = new HashMap<UUID, UnifiedWheelServer.Order>();
   private static int ticks;
   private static final Random RAND = new Random();

   private UnifiedWheelServer() {
   }

   public static boolean dragonNeutral(DragonCompanion var0) {
      CompoundTag var1 = var0.getPersistentData();
      return var1.getBoolean("rf_wheel_target_override") ? var1.getBoolean("rf_wheel_neutral") : var0.rfTargetNeutral();
   }

   public static boolean dragonAggressionAllowed(DragonCompanion var0) {
      return !"passive".equals(var0.getPersistentData().getString("rf_wheel_behavior"));
   }

   public static boolean handle(ServerPlayer var0, RegimentCommandPayload var1) {
      String var2 = var1.action();
      if (var2.equals("dragon_stay")) {
         if (var0.serverLevel().getEntity(var1.company()) instanceof DragonCompanion var11 && var11.belongsTo(var0.getUUID())) {
            DragonGameplayV21.issueSelected(var0, var11, "STAY");
         }

         return true;
      } else if (!var2.startsWith("unit_") && !var2.startsWith("rf_")) {
         return false;
      } else if (var2.startsWith("rf_")) {
         if (!PatrolManager.regimentOwnedBy(var0, var1.company())) {
            return true;
         } else {
            String var8 = var2.substring(3);
            if (!Set.<String>of("follow", "guard", "stay", "hunt").contains(var8)) {
               return true;
            } else if (var8.equals("stay")) {
               RegimentCommandBridge.command(var0, new RegimentCommandPayload(var1.company(), "hold", var1.destination()));
               REGIMENTS.remove(var1.company());
               return true;
            } else {
               if (var8.equals("guard")) {
                  RegimentCommandBridge.command(var0, new RegimentCommandPayload(var1.company(), "behavior_defensive", var1.destination()));
                  RegimentCommandBridge.command(var0, new RegimentCommandPayload(var1.company(), "hold", var1.destination()));
               } else if (var8.equals("hunt")) {
                  RegimentCommandBridge.command(var0, new RegimentCommandPayload(var1.company(), "behavior_offensive", var1.destination()));
               }

               REGIMENTS.put(var1.company(), new UnifiedWheelServer.Order(var0.getUUID(), var1.company(), var8, var1.destination()));
               return true;
            }
         }
      } else {
         Entity var3 = var0.serverLevel().getEntity(var1.company());
         if (var3 == null || var3.distanceToSqr(var0) > 16384.0) {
            return true;
         } else if (var3 instanceof DragonCompanion var10) {
            if (!var10.belongsTo(var0.getUUID())) {
               return true;
            } else if (var2.equals("unit_targets")) {
               CompoundTag var12 = var10.getPersistentData();
               var12.putBoolean("rf_wheel_neutral", !var12.getBoolean("rf_wheel_neutral"));
               var12.putBoolean("rf_wheel_target_override", true);
               return true;
            } else if (var2.equals("unit_guard")) {
               if (!DragonGameplayV21.issueSelected(var0, var10, "HUNT_NEUTRAL")) {
                  var0.sendSystemMessage(Component.literal("Guard order failed: dragon must be alive and within 32 blocks."));
               }
               return true;
            } else {
               if (var2.startsWith("unit_behavior_")) {
                  var10.getPersistentData().putString("rf_wheel_behavior", var2.substring("unit_behavior_".length()));
               }

               return true;
            }
         } else {
            if (var3 instanceof Mob var4 && var3 instanceof OwnableEntity var5 && var0.getUUID().equals(var5.getOwnerUUID())) {
               String var6 = var2.substring("unit_".length());
               if (var6.equals("targets")) {
                  CompoundTag var13 = var4.getPersistentData();
                  var13.putBoolean("rf_wheel_neutral", !var13.getBoolean("rf_wheel_neutral"));
                  return true;
               }

               if (var6.startsWith("behavior_")) {
                  var4.getPersistentData().putString("rf_wheel_behavior", var6.substring(9));
                  TAMES.putIfAbsent(var4.getUUID(), new UnifiedWheelServer.Order(var0.getUUID(), var4.getUUID(), "guard", var4.blockPosition()));
                  return true;
               }

               if (!Set.<String>of("stay", "follow", "guard", "hunt", "move", "attack_move", "patrol").contains(var6)) {
                  return true;
               }

               if (var4 instanceof TamableAnimal var7) {
                  var7.setOrderedToSit(false);
               }

               var4.getPersistentData().putString("rf_wheel_order", var6);
               if (var6.equals("stay")) {
                  var4.getNavigation().stop();
                  TAMES.put(var4.getUUID(), new UnifiedWheelServer.Order(var0.getUUID(), var4.getUUID(), var6, var4.blockPosition()));
               } else {
                  TAMES.put(var4.getUUID(), new UnifiedWheelServer.Order(var0.getUUID(), var4.getUUID(), var6, var1.destination()));
               }

               return true;
            }

            return true;
         }
      }
   }

   @SubscribeEvent
   public static void tick(Post var0) {
      V254TargetRules.tick(var0);
      if (++ticks % 20 == 0) {
         Iterator var1 = TAMES.values().iterator();

         while (var1.hasNext()) {
            UnifiedWheelServer.Order var2 = (UnifiedWheelServer.Order)var1.next();
            ServerPlayer var3 = var0.getServer().getPlayerList().getPlayer(var2.owner());
            if (var3 == null) {
               var1.remove();
            } else {
               Entity var4 = var3.serverLevel().getEntity(var2.unit());
               if (var4 instanceof Mob var5 && var5.isAlive() && var4 instanceof OwnableEntity var6 && var3.getUUID().equals(var6.getOwnerUUID())) {
                  CompoundTag var7 = var5.getPersistentData();
                  String var8 = var7.getString("rf_wheel_behavior");
                  if (var8.equals("passive")) {
                     var5.setTarget(null);
                  } else if (var2.mode.equals("follow") || var2.mode.equals("guard")) {
                     LivingEntity var9 = var3.getLastHurtByMob();
                     if (var9 != null && var9.isAlive() && var9.distanceToSqr(var5) < 1024.0 && !var9.isAlliedTo(var3)) {
                        var5.setTarget(var9);
                     }
                  }

                  if (!var8.equals("passive") && (!var2.mode.equals("follow") && !var2.mode.equals("move") || var2.mode.equals("attack_move"))) {
                     LivingEntity var21 = var5.getTarget();
                     if (var21 == null || !var21.isAlive() || var21.distanceToSqr(var5) > 324.0) {
                        for (Monster var12 : var3.serverLevel().<Monster>getEntitiesOfClass(Monster.class, var5.getBoundingBox().inflate(17.0))) {
                           if (var12.isAlive() && !var12.isAlliedTo(var3) && var12.distanceToSqr(var5) < 256.0) {
                              var5.setTarget(var12);
                              break;
                           }
                        }

                        if (var5.getTarget() == null && var7.getBoolean("rf_wheel_neutral") && var2.mode.equals("hunt")) {
                           for (Animal var13 : var3.serverLevel().<Animal>getEntitiesOfClass(Animal.class, var5.getBoundingBox().inflate(15.0))) {
                              if (var13 != var5 && var13.isAlive() && !(var13 instanceof OwnableEntity) && var13.distanceToSqr(var5) < 196.0) {
                                 var5.setTarget(var13);
                                 break;
                              }
                           }
                        }
                     }
                  }

                  if (var2.mode.equals("stay")) {
                     if (var5.position().distanceToSqr(var2.anchor().getCenter()) > 2.5) {
                        var5.getNavigation().moveTo((double)var2.anchor().getX() + 0.5, (double)var2.anchor().getY(), (double)var2.anchor().getZ() + 0.5, 1.15);
                     } else {
                        var5.getNavigation().stop();
                     }
                     continue;
                  }

                  if (var2.mode.equals("follow")) {
                     if (var5.distanceToSqr(var3) > 256.0) {
                        var5.getNavigation().moveTo(var3, 1.17);
                     } else {
                        var5.getNavigation().stop();
                     }
                     continue;
                  }

                  if (var2.mode.equals("guard")) {
                     if (var5.getTarget() == null && var5.position().distanceToSqr(var2.anchor().getCenter()) > 64.0) {
                        var5.getNavigation().moveTo((double)var2.anchor().getX() + 0.5, (double)var2.anchor().getY(), (double)var2.anchor().getZ() + 0.5, 1.1);
                     }
                     continue;
                  }

                  if (var2.mode.equals("hunt")) {
                     if (var5.getTarget() == null && RAND.nextInt(5) == 0) {
                        var5.getNavigation()
                           .moveTo(
                              (double)(var2.anchor().getX() + RAND.nextInt(33) - 16),
                              (double)var2.anchor().getY(),
                              (double)(var2.anchor().getZ() + RAND.nextInt(33) - 16),
                              1.1
                           );
                     }
                     continue;
                  }

                  if ((var2.mode.equals("move") || var2.mode.equals("attack_move") || var2.mode.equals("patrol"))
                     && var5.position().distanceToSqr(var2.anchor().getCenter()) > 9.0
                     && (var5.getTarget() == null || var2.mode.equals("move"))) {
                     var5.getNavigation().moveTo((double)var2.anchor().getX() + 0.5, (double)var2.anchor().getY(), (double)var2.anchor().getZ() + 0.5, 1.2);
                  }
                  continue;
               }

               var1.remove();
            }
         }

         if (ticks % 60 == 0) {
            Iterator var14 = REGIMENTS.values().iterator();

            while (var14.hasNext()) {
               UnifiedWheelServer.Order var15 = (UnifiedWheelServer.Order)var14.next();
               ServerPlayer var16 = var0.getServer().getPlayerList().getPlayer(var15.owner());
               if (var16 == null || !PatrolManager.regimentOwnedBy(var16, var15.unit())) {
                  var14.remove();
               } else if (var15.mode.equals("follow")) {
                  for (Entry var19 : RegimentCommandBridge.roster(var16)) {
                     if (var19.id().equals(var15.unit())) {
                        double var20 = Math.pow(var19.x() - var16.getX(), 2.0) + Math.pow(var19.z() - var16.getZ(), 2.0);
                        if (var20 > 256.0) {
                           RegimentCommandBridge.command(var16, new RegimentCommandPayload(var15.unit(), "move", var16.blockPosition()));
                        }
                        break;
                     }
                  }
               } else if (var15.mode.equals("hunt") && ticks % 240 == 0) {
                  BlockPos var17 = var15.anchor().offset(RAND.nextInt(65) - 32, 0, RAND.nextInt(65) - 32);
                  RegimentCommandBridge.command(var16, new RegimentCommandPayload(var15.unit(), "attack_move", var17));
               }
            }
         }
      }
   }

   private static record Order(UUID owner, UUID unit, String mode, BlockPos anchor) {
   }
}
