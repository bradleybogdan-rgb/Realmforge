package com.bannerclaim;

import com.bannerclaim.PatrolSnapshot.Marker;
import java.util.List;
import net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre;
import xaero.map.gui.GuiMap;

public final class V24MapInput {
   private static long pendingAt;
   private static int[] pendingPos;
   private static List<Marker> pendingSelection;
   private static double pendingX;
   private static double pendingY;

   private V24MapInput() {
   }

   public static boolean press(Pre var0) {
      if (!(var0.getScreen() instanceof GuiMap var1) || var0.getButton() != 1) {
         return false;
      }

      if (MapRegimentCommands.overWidget(var0.getScreen(), var0.getMouseX(), var0.getMouseY())) {
         return false;
      } else {
         var0.setCanceled(true);
         if (!MapRegimentCommands.commandMode() || MapRegimentCommands.selectedCount() == 0) {
            return true;
         } else if (!MapRegimentCommands.ctrl()) {
            return false;
         } else {
            int[] var5 = PatrolMapClick.mapCoordinates(var1);
            if (var5 == null) {
               return true;
            } else {
               long var3 = System.currentTimeMillis();
               if (pendingPos != null
                  && var3 - pendingAt <= 285L
                  && Math.hypot(var0.getMouseX() - pendingX, var0.getMouseY() - pendingY) <= 16.0
                  && pendingSelection.equals(MapRegimentCommands.selectedMarkers())) {
                  pendingPos = null;
                  pendingSelection = null;
                  PatrolMapClick.issueGroupAt(MapRegimentCommands.selectedMarkers(), "patrol_attack_waypoint", var5[0], var5[1], var5[2]);
               } else {
                  flush();
                  pendingPos = var5;
                  pendingAt = var3;
                  pendingX = var0.getMouseX();
                  pendingY = var0.getMouseY();
                  pendingSelection = List.<Marker>copyOf(MapRegimentCommands.selectedMarkers());
               }

               return true;
            }
         }
      }
   }

   public static void flush() {
      if (pendingPos != null) {
         int[] var0 = pendingPos;
         List var1 = pendingSelection;
         pendingPos = null;
         pendingSelection = null;
         if (var1 != null) {
            PatrolMapClick.issueGroupAt(var1, "patrol_waypoint", var0[0], var0[1], var0[2]);
         }
      }
   }

   public static void afterRender() {
      if (pendingPos != null && System.currentTimeMillis() - pendingAt > 285L) {
         flush();
      }
   }
}
