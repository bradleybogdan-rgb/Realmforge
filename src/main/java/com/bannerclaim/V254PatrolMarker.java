package com.bannerclaim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;

public final class V254PatrolMarker {
   private V254PatrolMarker() {
   }

   public static void draw(BlockPos var0, PoseStack var1, VertexConsumer var2) {
      if (var0 != null) {
         float var3 = (float)var0.getX() + 0.5F;
         float var4 = (float)var0.getY() + 0.2F;
         float var5 = (float)var0.getZ() + 0.5F;

         for (int var6 = 0; var6 < 12; var6++) {
            double var7 = (double)var6 * Math.PI * 2.0 / 12.0;
            double var9 = (double)(var6 + 1) * Math.PI * 2.0 / 12.0;
            RegimentLabClient.line(
               var1,
               var2,
               var3 + (float)Math.cos(var7) * 0.9F,
               var4,
               var5 + (float)Math.sin(var7) * 0.9F,
               var3 + (float)Math.cos(var9) * 0.9F,
               var4,
               var5 + (float)Math.sin(var9) * 0.9F
            );
         }

         RegimentLabClient.line(var1, var2, var3 - 0.25F, var4, var5, var3 + 0.25F, var4, var5);
         RegimentLabClient.line(var1, var2, var3, var4, var5 - 0.25F, var3, var4, var5 + 0.25F);
      }
   }
}
