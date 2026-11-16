package com.bannerclaim;

import com.bannerclaim.RegimentSyncPayload.Entry;
import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import com.bannerclaim.ascendancy.dragonborn.DragonOrderWheel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public final class UnifiedWheelQuick {
   private static int held = 0;
   private static boolean opened = false;

   private UnifiedWheelQuick() {
   }

   public static void tick() {
      UnifiedWheelActions.tick();
      Minecraft var0 = Minecraft.getInstance();
      if (var0.player != null && var0.level != null && var0.getWindow() != null && var0.isWindowActive() && var0.screen == null) {
         boolean var1 = GLFW.glfwGetMouseButton(var0.getWindow().getWindow(), 2) == 1;
         if (!var1) {
            reset();
         } else if (++held >= 9 && !opened) {
            if (!RegimentLabClient.enabled() || RegimentLabClient.selectedRegimentCount() <= 0) {
               Object var2 = null;
               if (var0.hitResult instanceof EntityHitResult var3) {
                  var2 = var3.getEntity();
               }

               if (var2 == null) {
                  var2 = DragonOrderWheel.aimedDragon(var0);
               }

               if (var2 == null) {
                  var2 = V24SingleSelect.selectedFollower();
               }

               if (var2 != null) {
                  boolean var10000;
                  label57: {
                     if (var2 instanceof DragonCompanion var7 && var7.belongsTo(var0.player.getUUID()) && var7.stage() > 0) {
                        var10000 = true;
                        break label57;
                     }

                     var10000 = false;
                  }

                  boolean var5 = var10000;
                  if (!var5 && var2 instanceof OwnableEntity var8) {
                     var5 = var0.player.getUUID().equals(var8.getOwnerUUID());
                  }

                  if (var5) {
                     opened = true;
                     var0.setScreen(new UnifiedWheelScreen((Entity)var2));
                     return;
                  }
               }

               Entry var6 = RegimentLabClient.lookAtBanner(var0);
               if (var6 != null) {
                  RegimentLabClient.selectRosterEntry(var6.id(), false);
                  opened = true;
                  var0.setScreen(new UnifiedWheelScreen());
               }
            }
         }
      } else {
         reset();
      }
   }

   private static void reset() {
      held = 0;
      opened = false;
   }
}
