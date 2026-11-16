package com.bannerclaim;

import com.bannerclaim.RegimentSyncPayload.Entry;
import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import com.bannerclaim.ascendancy.dragonborn.DragonOrderWheel;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public final class V24SingleSelect {
   private static final long DOUBLE_WINDOW_MS = 275L;
   private static boolean previous;
   private static long pressedAt;
   private static long releasedAt;
   private static boolean pending;
   private static boolean secondTap;
   private static UUID pendingRegiment;
   private static Entity pendingFollower;
   private static Entity selectedFollower;

   private V24SingleSelect() {
   }

   public static Entity selectedFollower() {
      if (RegimentLabClient.enabled() && selectedFollower != null && selectedFollower.isAlive()) {
         return selectedFollower;
      } else {
         selectedFollower = null;
         return null;
      }
   }

   public static void tick() {
      Minecraft var0 = Minecraft.getInstance();
      if (var0.player != null && var0.level != null && var0.getWindow() != null && var0.isWindowActive()) {
         boolean var1 = GLFW.glfwGetMouseButton(var0.getWindow().getWindow(), 2) == 1;
         long var2 = System.currentTimeMillis();
         if (var0.screen != null) {
            previous = var1;
            pending = false;
            secondTap = false;
         } else {
            if (var1 && !previous) {
               pressedAt = var2;
               if (pending && var2 - releasedAt <= 275L) {
                  pending = false;
                  pendingRegiment = null;
                  pendingFollower = null;
                  secondTap = true;
               }
            } else if (!var1 && previous) {
               long var4 = var2 - pressedAt;
               if (var4 < 250L && !secondTap) {
                  captureTarget(var0, var2);
               }

               secondTap = false;
            }

            previous = var1;
            if (pending && !var1 && var2 - releasedAt >= 275L) {
               pending = false;
               if (pendingRegiment != null) {
                  RegimentLabClient.selectRosterEntry(pendingRegiment, false);
                  selectedFollower = null;
                  RegimentLabClient.setCommandView(true);
               } else if (pendingFollower != null && pendingFollower.isAlive()) {
                  selectedFollower = pendingFollower;
                  RegimentLabClient.setCommandView(true);
               }

               pendingRegiment = null;
               pendingFollower = null;
            }
         }
      } else {
         previous = false;
         pending = false;
         selectedFollower = null;
      }
   }

   private static void captureTarget(Minecraft var0, long var1) {
      Entity var3 = null;
      if (var0.hitResult instanceof EntityHitResult var4) {
         var3 = var4.getEntity();
      }

      if (var3 == null) {
         var3 = DragonOrderWheel.aimedDragon(var0);
      }

      if (var3 != null && isOwned(var3, var0.player.getUUID())) {
         pendingFollower = var3;
         pendingRegiment = null;
         if (var3 instanceof DragonCompanion) {
            for (Entry var8 : RegimentLabClient.nearbyCommandable()) {
               if (var3.getUUID().equals(var8.id())) {
                  pendingRegiment = var8.id();
                  pendingFollower = null;
                  break;
               }
            }
         }
      } else {
         Entry var6 = RegimentLabClient.lookAtBanner(var0);
         if (var6 == null) {
            return;
         }

         pendingRegiment = var6.id();
         pendingFollower = null;
      }

      pending = true;
      releasedAt = var1;
   }

   private static boolean isOwned(Entity var0, UUID var1) {
      if (var0 instanceof DragonCompanion var3) {
         return var3.belongsTo(var1);
      } else {
         if (var0 instanceof OwnableEntity var2 && var1.equals(var2.getOwnerUUID())) {
            return true;
         }

         return false;
      }
   }
}
