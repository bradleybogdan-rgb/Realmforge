package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class DragonBreathV10Sprites {
   private static final int LAST = 22;

   private DragonBreathV10Sprites() {
   }

   static int choose(int var0, Vec3 var1, float var2, int var3, int var4, boolean var5, boolean var6, int var7) {
      int var8 = Math.max(0, Math.min(5, var0));
      double var9 = var1.lengthSqr();
      if (!var6) {
         if (var3 == 61) {
            return 13;
         } else if (var3 == 62) {
            return 14;
         } else if (var3 == 63) {
            return 15;
         } else if (var3 == 71) {
            return 16;
         } else if (var3 == 72) {
            return 17;
         } else if (var3 == 73) {
            return 18;
         } else if (var5 && var2 <= 0.28F && var3 >= 50) {
            return 11;
         } else {
            return !var5 && var3 >= 24 && var3 <= 45 && var2 >= 0.3F && (float)red(var4) > (float)green(var4) * 1.07F ? 12 : var8;
         }
      } else if (var6 && var3 == 33 && var9 >= 1.96) {
         return 3 + Math.floorMod(var7, 3);
      } else if (var9 >= 1.96) {
         return green(var4) >= 159 ? 6 : 7;
      } else if (var9 >= 0.45) {
         return (var7 & 3) != 0 ? 8 : var8;
      } else if (var2 >= 1.18F && var9 <= 0.085) {
         return 9;
      } else if ((var7 & 3) == 0) {
         return 10;
      } else {
         return (var7 & 7) == 3 ? 8 : var8;
      }
   }

   private static int green(int var0) {
      return var0 >>> 8 & 0xFF;
   }

   private static int red(int var0) {
      return var0 >>> 16 & 0xFF;
   }

   public static TextureAtlasSprite select(SpriteSet var0, int var1, int var2, Vec3 var3, float var4, int var5, int var6, boolean var7, boolean var8) {
      int var9 = Float.floatToRawIntBits(var4) ^ var6 >>> 4 ^ var1 * 311 ^ var5 * 17;
      int var10 = choose(var1, var3, var4, var5, var6, var7, var8, var9);
      return var0.get(var10, 35);
   }

   public static float projectedRoll(double var0, double var2, double var4, Camera var6, float var7) {
      if (var6 == null) {
         return var7;
      } else {
         Vector3f var8 = var6.getLeftVector();
         Vector3f var9 = var6.getUpVector();
         double var10 = -(var0 * (double)var8.x() + var2 * (double)var8.y() + var4 * (double)var8.z());
         double var12 = var0 * (double)var9.x() + var2 * (double)var9.y() + var4 * (double)var9.z();
         return var10 * var10 + var12 * var12 < 0.005 ? var7 : (float)(Math.atan2(var12, var10) + (Math.PI / 2));
      }
   }
}
