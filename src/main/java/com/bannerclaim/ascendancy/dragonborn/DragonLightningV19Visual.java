package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

public final class DragonLightningV19Visual {
   private static final double TAU = Math.PI * 2;

   private DragonLightningV19Visual() {
   }

   private static double hash(long var0) {
      long var2 = var0 ^ var0 >>> 33;
      var2 *= -49064778989728563L;
      var2 ^= var2 >>> 33;
      var2 *= -4265267296055464877L;
      var2 ^= var2 >>> 33;
      return (double)(var2 >>> 11) / 9.007199E15F;
   }

   private static double signed(long var0) {
      return hash(var0) * 2.0 - 1.0;
   }

   private static Vec3 side(Vec3 var0) {
      Vec3 var1 = var0.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
      return var1.lengthSqr() < 0.001 ? var0.cross(new Vec3(1.0, 0.0, 0.0)).normalize() : var1;
   }

   static int segments(double var0) {
      return Math.max(5, Math.min(64, (int)Math.ceil(var0 / 1.65)));
   }

   static float coreWidth(double var0) {
      return (float)(0.043 + 0.055 * Math.max(0.0, Math.min(1.0, var0)));
   }

   public static void renderBolt(VertexConsumer var0, Camera var1, Vec3 var2, Vec3 var3, double var4, int var6, SpriteSet var7, long var8, long var10) {
      if (var0 != null && var1 != null && var2 != null && var3 != null && var7 != null) {
         Vec3 var12 = var3.subtract(var2);
         double var13 = Math.sqrt(var12.lengthSqr());
         if (!(var13 < 0.2)) {
            Vec3 var15 = var12.scale(1.0 / var13);
            Vec3 var16 = side(var15);
            Vec3 var17 = var15.cross(var16).normalize();
            Vec3 var18 = var1.getPosition();
            TextureAtlasSprite var19 = var7.get(19, 22);
            TextureAtlasSprite var20 = var7.get(20, 22);
            int var21 = segments(var13);
            long var22 = var10 / 2L;
            Vec3[] var24 = new Vec3[var21 + 1];
            var24[0] = var2;
            var24[var21] = var3;
            double var25 = 0.64 + 1.3 * Math.max(0.0, Math.min(1.0, var4));

            for (int var27 = 1; var27 < var21; var27++) {
               double var28 = (double)var27 / (double)var21;
               double var30 = Math.pow(Math.sin(var28 * Math.PI), 0.55);
               double var32 = signed(var8 + (long)var27 * 8011L + var22 * 359L);
               double var34 = signed(var8 + (long)var27 * 12983L + var22 * 991L);
               var24[var27] = var2.add(var15.scale(var13 * var28))
                  .add(var16.scale(var25 * var30 * var32 * (var27 % 4 == 2 ? 1.24 : 0.82)))
                  .add(var17.scale(var25 * 0.77 * var30 * var34));
            }

            float var44 = coreWidth(var4);
            float var45 = (float)(0.25 + 0.15 * var4);

            for (int var29 = 0; var29 < var21; var29++) {
               float var47 = (float)(0.77 + 0.23 * hash(var8 + var22 * 113L + (long)var29 * 77L));
               DragonBreathLightningV16.ribbon(
                  var0, var18, var24[var29], var24[var29 + 1], var45, var20, 0.26F, 0.31F, 1.0F, (float)(0.28 + 0.1 * var4) * var47
               );
               DragonBreathLightningV16.solidRibbon(var0, var18, var24[var29], var24[var29 + 1], var44, var19, 1.0F, 0.98F, 1.0F, var47);
            }

            int var46 = 5 + (int)Math.floor(var4 * 11.0);

            for (int var48 = 0; var48 < var46; var48++) {
               long var31 = var8 + (long)var48 * 121199L + var22 * 1597L;
               if (!(hash(var31 + 19L) < 0.11)) {
                  int var33 = 1 + (int)(hash(var31 + 47L) * (double)(var21 - 1));
                  Vec3 var49 = var24[var33];
                  double var35 = hash(var31 + 67L) * (Math.PI * 2);
                  Vec3 var37 = var16.scale(Math.cos(var35)).add(var17.scale(Math.sin(var35)));
                  double var38 = (1.35 + 6.3 * var4) * (0.67 + hash(var31 + 73L));
                  Vec3 var40 = var49.add(var37.scale(var38 * 0.48)).add(var15.scale(var38 * 0.35));
                  Vec3 var41 = var40.add(var37.scale(var38 * 0.62)).add(var17.scale(signed(var31 + 239L) * 0.55)).add(var15.scale(var38 * 0.25));
                  float var42 = (float)(0.021 + 0.015 * var4);
                  DragonBreathLightningV16.ribbon(var0, var18, var49, var40, var42 * 3.2F, var20, 0.27F, 0.33F, 1.0F, 0.26F);
                  DragonBreathLightningV16.solidRibbon(var0, var18, var49, var40, var42, var19, 0.87F, 0.94F, 1.0F, 0.88F);
                  DragonBreathLightningV16.solidRibbon(var0, var18, var40, var41, var42 * 0.56F, var19, 0.63F, 0.79F, 1.0F, 0.72F);
                  if (var48 % 2 == 0) {
                     Vec3 var43 = var40.add(var17.scale(signed(var31 + 302L) * var38 * 0.85));
                     DragonBreathLightningV16.solidRibbon(var0, var18, var40, var43, var42 * 0.4F, var19, 0.58F, 0.77F, 1.0F, 0.65F);
                  }
               }
            }
         }
      }
   }

   public static void renderGround(VertexConsumer var0, Camera var1, Vec3 var2, SpriteSet var3, float var4, float var5, int var6, int var7) {
      if (var0 != null && var1 != null && var2 != null && var3 != null) {
         Vec3 var8 = var1.getPosition();
         TextureAtlasSprite var9 = var3.get(19, 22);
         TextureAtlasSprite var10 = var3.get(20, 22);
         long var11 = (long)var6 / 3L;
         float var13 = (float)Math.max(0.22, 1.0 - (double)var6 / (double)Math.max(1, var7) * 0.72);
         int var14 = 5 + (int)(Math.min(1.0, (double)var4) * 4.0);

         for (int var15 = 0; var15 < var14; var15++) {
            long var16 = (long)var15 * 93001L + var11 * 6113L + (long)Math.floor(var2.x) * 397L + (long)Math.floor(var2.z) * 991L;
            if (!(hash(var16 + 18L) < 0.12)) {
               double var18 = ((double)var15 + 0.2 * signed(var16 + 7L)) / (double)var14 * (Math.PI * 2);
               double var20 = 1.1 + 2.5 * Math.min(1.0, (double)var4);
               Vec3 var22 = var2.add(0.0, 0.06, 0.0);
               int var23 = 3 + var15 % 2;

               for (int var24 = 1; var24 <= var23; var24++) {
                  double var25 = (double)var24 / (double)var23;
                  double var27 = var18 + (hash(var16 + (long)var24 * 197L) - 0.5) * 1.1;
                  Vec3 var29 = var2.add(Math.cos(var27) * var20 * var25, 0.06 + 0.015 * hash(var16 + (long)var24 * 13L), Math.sin(var27) * var20 * var25);
                  float var30 = (float)((0.048 + 0.055 * Math.min(1.0, (double)var4)) * (1.0 - var25 * 0.47));
                  DragonBreathLightningV16.ribbon(var0, var8, var22, var29, var30 * 3.6F, var10, 0.12F, 0.54F, 1.0F, 0.28F * var13);
                  DragonBreathLightningV16.solidRibbon(var0, var8, var22, var29, var30, var9, 0.7F, 0.92F, 1.0F, var13);
                  if (var24 == 2 && var15 % 2 == 0) {
                     Vec3 var31 = var29.add(Math.cos(var18 + 1.05) * var20 * 0.44, 0.0, Math.sin(var18 + 1.05) * var20 * 0.44);
                     DragonBreathLightningV16.solidRibbon(var0, var8, var29, var31, var30 * 0.6F, var9, 0.47F, 0.83F, 1.0F, var13 * 0.77F);
                  }

                  var22 = var29;
               }
            }
         }
      }
   }
}
