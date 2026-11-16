package com.bannerclaim;

import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import com.bannerclaim.ascendancy.dragonborn.DragonOrderWheel;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class UnifiedWheelActions {
   private static String pending;
   private static UUID specificId;
   private static Entity specificTarget;
   private static boolean pendingRegiment;
   private static boolean prevRight;
   private static int expires;

   private UnifiedWheelActions() {
   }

   private static void send(UUID var0, String var1, BlockPos var2) {
      if (var0 != null) {
         PacketDistributor.sendToServer(new RegimentCommandPayload(var0, var1, var2));
      }
   }

   private static BlockPos playerPos() {
      Minecraft var0 = Minecraft.getInstance();
      return var0.player == null ? BlockPos.ZERO : var0.player.blockPosition();
   }

   private static void say(String var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null) {
         var1.player.displayClientMessage(Component.literal(var0), true);
      }
   }

   private static void sendSelected(String var0, BlockPos var1) {
      for (UUID var3 : RegimentLabClient.selectedIds()) {
         send(var3, var0, var1);
      }
   }

   static void battalion(String var0, int var1, List<String> var2) {
      PacketDistributor.sendToServer(new BattalionOrderPayload(var0, var1, var2));
   }

   private static void arm(Entity var0, String var1, boolean var2) {
      pending = var1;
      specificId = var0 == null ? null : var0.getUUID();
      specificTarget = var0;
      pendingRegiment = var2;
      expires = 200;
      prevRight = false;
      say("Realmforge: right-click the destination for " + var1.replace('_', ' ') + ". ESC to cancel.");
   }

   public static void command(Entity var0, String var1, boolean var2) {
      if (var0 instanceof DragonCompanion var3 && var1.startsWith("behavior_")) {
         send(var3.getUUID(), "unit_" + var1, playerPos());
         return;
      }

      if (var1.equals("targets") && var0 instanceof DragonCompanion var9) {
         send(var9.getUUID(), "unit_targets", playerPos());
      } else if (var1.equals("targets") && var0 == null && RegimentLabClient.hasSelectedDragon()) {
         sendSelected("unit_targets", playerPos());
      } else if (var1.startsWith("behavior_") && var0 == null && RegimentLabClient.hasSelectedDragon()) {
         sendSelected("unit_" + var1, playerPos());
      } else if (var1.equals("move") || var1.equals("attack_move") || var1.equals("patrol") || var1.equals("attack_position")) {
         String var8 = var1.equals("attack_position") ? "attack_move" : var1;
         arm(var0, var8, var2);
      } else if (var0 instanceof DragonCompanion var7) {
         String var11 = switch (var1) {
            case "follow" -> "FOLLOW";
            case "stay" -> "STAY";
            case "guard" -> null;
            case "hunt" -> "HUNT_BOTH";
            case "targets" -> "HUNT_ENEMIES";
            case "fly" -> "FLY";
            case "land" -> "LAND";
            case "mount" -> "MOUNT";
            default -> null;
         };
         if (var11 != null) {
            DragonOrderWheel.issue(var7, var11);
         } else if (var1.equals("guard")) {
            send(var7.getUUID(), "unit_guard", playerPos());
         } else {
            say("This dragon does not support " + var1);
         }
      } else if (var2 && var0 == null && RegimentLabClient.hasSelectedDragon()) {
         switch (var1) {
            case "follow":
               RegimentLabClient.order("dragon_follow");
               break;
            case "stay":
               RegimentLabClient.order("dragon_stay");
               break;
            case "hunt":
               RegimentLabClient.order("dragon_hunt_both");
               break;
            case "guard":
               sendSelected("unit_guard", playerPos());
               break;
            case "fly":
               RegimentLabClient.order("dragon_fly");
               break;
            case "land":
               RegimentLabClient.order("dragon_land");
               break;
            default:
               say("Unsupported selected-dragon order: " + var1);
         }
      } else if (var2) {
         switch (var1) {
            case "stay":
               RegimentLabClient.order("hold");
               break;
            case "guard":
            case "follow":
            case "hunt":
               sendSelected("rf_" + var1, playerPos());
               break;
            case "behavior_passive":
               RegimentLabClient.order("behavior_hold");
               break;
            case "behavior_defensive":
               RegimentLabClient.order("behavior_defensive");
               break;
            case "behavior_aggressive":
               RegimentLabClient.order("behavior_offensive");
               break;
            case "targets":
               say("Regiment targets follow diplomatic hostility; neutral targeting is not supported.");
               break;
            default:
               say("Unavailable regiment order: " + var1);
         }
      } else if (var0 != null) {
         send(var0.getUUID(), "unit_" + var1, playerPos());
      }
   }

   public static void tick() {
      if (pending != null) {
         Minecraft var0 = Minecraft.getInstance();
         if (var0.player == null || var0.level == null || var0.getWindow() == null) {
            clear();
         } else if (var0.screen == null) {
            if (--expires <= 0) {
               clear();
            } else {
               long var1 = var0.getWindow().getWindow();
               if (GLFW.glfwGetKey(var1, 256) == 1) {
                  clear();
                  say("Command cancelled");
               } else {
                  boolean var3 = GLFW.glfwGetMouseButton(var1, 1) == 1;
                  if (var3 && !prevRight) {
                     prevRight = true;
                     if (var0.hitResult instanceof BlockHitResult var4) {
                        BlockPos var8 = var4.getBlockPos();
                        if (pendingRegiment) {
                           if (RegimentLabClient.hasSelectedDragon()) {
                              sendSelected("dragon_stay", var8);
                           }

                           sendSelected(pending.equals("patrol") ? "queue" : pending, var8);
                        } else if (specificId != null) {
                           String var6 = pending;
                           Entity var7 = specificTarget;
                           if (var7 instanceof DragonCompanion) {
                              send(specificId, "dragon_stay", var8);
                              if (pending.equals("patrol")) {
                                 var6 = "queue";
                              }
                           } else if (var7 != null) {
                              var6 = "unit_" + pending;
                           }

                           send(specificId, var6, var8);
                        }

                        clear();
                     }
                  } else if (!var3) {
                     prevRight = false;
                  }
               }
            }
         }
      }
   }

   public static boolean awaitingPoint() {
      return pending != null;
   }

   public static void clear() {
      pending = null;
      specificId = null;
      specificTarget = null;
      pendingRegiment = false;
      prevRight = false;
      expires = 0;
   }
}
