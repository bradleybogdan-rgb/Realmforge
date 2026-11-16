package com.bannerclaim;

import com.bannerclaim.RegimentSyncPayload.Entry;
import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import com.bannerclaim.ascendancy.dragonborn.DragonOrderWheel;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class WheelV22Quick {
   private static int held;
   private static boolean opened;

   private WheelV22Quick() {
   }

   public static void tick() {
      Minecraft var0 = Minecraft.getInstance();
      if (var0 != null && var0.player != null && var0.screen == null && var0.getWindow() != null && var0.isWindowActive()) {
         if (GLFW.glfwGetMouseButton(var0.getWindow().getWindow(), 2) != 1) {
            reset();
         } else if (++held >= 9 && !opened) {
            if (!RegimentLabClient.enabled() || RegimentLabClient.selectedRegimentCount() <= 0) {
               DragonCompanion var1 = DragonOrderWheel.aimedDragon(var0);
               if (var1 != null && var1.stage() > 0 && var1.belongsTo(var0.player.getUUID())) {
                  opened = true;
                  var0.setScreen(new DragonOrderWheel(var1));
               } else {
                  Entry var2 = RegimentLabClient.lookAtBanner(var0);
                  if (var2 != null) {
                     opened = true;
                     RegimentLabClient.selectRosterEntry(var2.id(), false);
                     var0.setScreen(new RegimentWheelScreen());
                  }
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
