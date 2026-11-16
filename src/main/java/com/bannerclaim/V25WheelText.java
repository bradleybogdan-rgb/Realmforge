package com.bannerclaim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class V25WheelText {
   private V25WheelText() {
   }

   private static void centered(GuiGraphics var0, Font var1, String var2, int var3, int var4, int var5, float var6) {
      if (var2 != null && !var2.isEmpty()) {
         int var7 = var1.width(var2);
         float var8 = (float)var7 > var6 && var7 > 0 ? var6 / (float)var7 : 1.0F;
         PoseStack var9 = var0.pose();
         var9.pushPose();
         var9.translate((double)var3, (double)var4, 0.0);
         var9.scale(var8, var8, 1.0F);
         var0.drawCenteredString(var1, var2, 0, -4, var5);
         var9.popPose();
      }
   }

   public static void entry(GuiGraphics var0, Font var1, String var2, int var3, int var4, int var5, int var6, int var7, float var8) {
      double var9 = (double)(var3 - var5);
      double var11 = (double)(var4 - var6);
      double var13 = Math.hypot(var9, var11);
      if (var13 > (double)(229.0F * var8)) {
         double var15 = Math.toDegrees(Math.atan2(var11, var9));
         float var17 = Math.max(30.0F, (float)(2.0 * var13 * Math.sin(Math.toRadians(18.0)) * 0.86));
         arc(var0, var1, var2, var5, var6, (float)var13, var15, var7, var17);
      } else {
         inner(var0, var1, var2, var3, var4, var7, Math.max(25.0F, 112.0F * var8));
      }
   }

   public static void heading(GuiGraphics var0, Font var1, String var2, int var3, int var4, int var5, int var6, int var7, float var8) {
      float var9 = (float)Math.abs(var4 - var6) < 64.0F * var8 ? 101.0F * var8 : Math.max(101.0F, 590.0F * var8);
      centered(var0, var1, var2, var3, var4, var7, var9);
   }

   public static void inner(GuiGraphics var0, Font var1, String var2, int var3, int var4, int var5, float var6) {
      if (var2 != null) {
         int var7 = var1.width(var2);
         if ((float)var7 <= var6) {
            centered(var0, var1, var2, var3, var4, var5, var6);
         } else {
            int var8 = balancedSplit(var1, var2);
            if (var8 <= 0) {
               centered(var0, var1, var2, var3, var4, var5, var6);
            } else {
               String var9 = var2.substring(0, var8);
               String var10 = var2.substring(var8 + 1);
               centered(var0, var1, var9, var3, var4 - 6, var5, var6);
               centered(var0, var1, var10, var3, var4 + 6, var5, var6);
            }
         }
      }
   }

   private static int balancedSplit(Font var0, String var1) {
      int var2 = -1;
      int var3 = Integer.MAX_VALUE;

      for (int var4 = 1; var4 < var1.length() - 1; var4++) {
         if (var1.charAt(var4) == ' ') {
            int var5 = Math.abs(var0.width(var1.substring(0, var4)) - var0.width(var1.substring(var4 + 1)));
            if (var5 < var3) {
               var3 = var5;
               var2 = var4;
            }
         }
      }

      return var2;
   }

   public static void arc(GuiGraphics var0, Font var1, String var2, int var3, int var4, float var5, double var6, int var8, float var9) {
      if (var2 != null && !var2.isEmpty() && !(var5 < 8.0F)) {
         int var10 = var1.width(var2);
         if (var10 > 0) {
            float var11 = (float)var10 > var9 ? var9 / (float)var10 : 1.0F;
            double var12 = Math.toRadians(var6);
            double var14 = var6 + 90.0;
            var14 = ((var14 + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
            boolean var16 = var14 > 90.0 || var14 < -90.0;
            double var17 = var16 ? var14 + (double)(var14 > 90.0 ? -180 : 180) : var14;
            double var19 = var16 ? -1.0 : 1.0;
            int var21 = 0;

            for (int var22 = 0; var22 < var2.length(); var22++) {
               String var23 = var2.substring(var22, var22 + 1);
               int var24 = var1.width(var23);
               if (var24 > 0) {
                  double var25 = ((double)var21 + (double)var24 * 0.5 - (double)var10 * 0.5) * (double)var11 / (double)var5;
                  double var27 = var12 + var19 * var25;
                  int var29 = (int)Math.round((double)var3 + (double)var5 * Math.cos(var27));
                  int var30 = (int)Math.round((double)var4 + (double)var5 * Math.sin(var27));
                  double var31 = var17 + Math.toDegrees(var19 * var25);
                  PoseStack var33 = var0.pose();
                  var33.pushPose();
                  var33.translate((double)var29, (double)var30, 0.0);
                  var33.mulPose(Axis.ZP.rotationDegrees((float)var31));
                  var33.scale(var11, var11, 1.0F);
                  var0.drawCenteredString(var1, var23, 0, -4, var8);
                  var33.popPose();
                  var21 += var24;
               }
            }
         }
      }
   }
}
