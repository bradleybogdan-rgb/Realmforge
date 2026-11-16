package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

public final class WheelV22Visual {
   private WheelV22Visual() {
   }

   public static void drawBackground(GuiGraphics var0, int var1, int var2) {
      for (short var3 = -139; var3 <= 139; var3 += 2) {
         double var4 = (double)var3 / 139.0;
         int var6 = (int)Math.round(192.0 * Math.sqrt(Math.max(0.0, 1.0 - var4 * var4)));
         if (var6 > 0) {
            var0.fill(var1 - var6, var2 + var3, var1 + var6, var2 + var3 + 2, -1106239458);
         }
      }

      for (byte var10 = 0; var10 < 360; var10 += 2) {
         double var11 = Math.toRadians((double)var10);
         int var12 = (int)Math.round(190.0 * Math.cos(var11));
         int var7 = (int)Math.round(137.0 * Math.sin(var11));
         var0.fill(var1 + var12 - 1, var2 + var7 - 1, var1 + var12 + 1, var2 + var7 + 1, -1179741603);
         int var8 = (int)Math.round(158.0 * Math.cos(var11));
         int var9 = (int)Math.round(119.0 * Math.sin(var11));
         var0.fill(var1 + var8, var2 + var9, var1 + var8 + 1, var2 + var9 + 1, -1520006265);
      }
   }

   public static void paintSpecialBorders(GuiGraphics var0, List<?> var1) {
      if (var1 != null) {
         for (Object var3 : var1) {
            if (var3 instanceof AbstractWidget) {
               AbstractWidget var4 = (AbstractWidget)var3;
               if (var4.getMessage() != null) {
                  String var5 = var4.getMessage().getString().toLowerCase(Locale.ROOT);
                  if (var5.contains("fly") || var5.contains("land") || var5.contains("breath") || var5.contains("dragon orders") || var5.contains("targets")) {
                     int var6 = var4.getX();
                     int var7 = var4.getY();
                     int var8 = var6 + var4.getWidth();
                     int var9 = var7 + var4.getHeight();
                     int var10 = -2574475;
                     int var11 = -1722338019;
                     var0.fill(var6 - 2, var7 - 2, var8 + 2, var7, var11);
                     var0.fill(var6 - 2, var9, var8 + 2, var9 + 2, var11);
                     var0.fill(var6 - 2, var7 - 2, var6, var7 + 2, var11);
                     var0.fill(var8, var7 - 2, var8 + 2, var9 + 2, var11);
                     var0.fill(var6 - 1, var7 - 1, var8 + 1, var7, var10);
                     var0.fill(var6 - 1, var9, var8 + 1, var9 + 1, var10);
                     var0.fill(var6 - 1, var7 - 1, var6, var9 + 1, var10);
                     var0.fill(var8, var7 - 1, var8 + 1, var9 + 1, var10);
                  }
               }
            }
         }
      }
   }

   public static String[][] adaptCommands(String[][] var0, String var1) {
      if ("main".equals(var1)) {
         ArrayList<String[]> var7 = new ArrayList<>();

         for (String[] var11 : var0) {
            if (var11 != null && var11.length == 2 && !"form_up_all".equals(var11[1]) && !"regroup_all".equals(var11[1])) {
               var7.add(var11);
            }
         }

         return var7.<String[]>toArray(new String[0][]);
      } else if ("battalions".equals(var1)) {
         ArrayList<String[]> var2 = new ArrayList<>();

         for (String[] var6 : var0) {
            if (var6 != null && var6.length == 2 && !"back".equals(var6[1])) {
               var2.add(var6);
            }
         }

         var2.add(new String[]{"Form Up All", "form_up_all"});
         var2.add(new String[]{"Regroup All", "regroup_all"});
         var2.add(new String[]{"Back", "back"});
         return var2.<String[]>toArray(new String[0][]);
      } else {
         return var0;
      }
   }
}
