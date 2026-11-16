package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

final class ElectricBreathVisual {
   private static final ThreadLocal<Boolean> ELECTRIC = ThreadLocal.<Boolean>withInitial(() -> Boolean.FALSE);
   private static final int ORIGINAL_LAST = 22;
   private static final int ELECTRIC_OFFSET = 23;
   private static final int ELECTRIC_LAST = 35;

   private ElectricBreathVisual() {
   }

   static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, boolean var4) {
      ELECTRIC.set(Boolean.TRUE);

      try {
         DragonBreathFlowV5.emit(var0, var1, var2, var3, var4, Kind.FIRE);
         DragonBreathV12Continuity.emit(var0, var1, var2, var3, var4, Kind.FIRE);
      } finally {
         ELECTRIC.remove();
      }
   }

   static boolean active() {
      return Boolean.TRUE.equals(ELECTRIC.get());
   }

   static int tint(int var0) {
      if (!active()) {
         return var0;
      } else {
         int var1 = var0 >>> 16 & 0xFF;
         int var2 = var0 >>> 8 & 0xFF;
         int var3 = var0 & 0xFF;
         int var4 = var1 * 54 + var2 * 174 + var3 * 28 >> 8;
         int var5 = Math.max(0, var4 - 175);
         int var6 = Math.min(255, 14 + var4 * 45 / 100 + var5 * 75 / 80);
         int var7 = Math.min(255, 50 + var4 * 72 / 100 + var5 * 30 / 80);
         int var8 = Math.min(255, 104 + var4 * 78 / 100);
         return var6 << 16 | var7 << 8 | var8;
      }
   }

   static TextureAtlasSprite chooseSprite(
      SpriteSet var0, int var1, int var2, Vec3 var3, float var4, int var5, int var6, boolean var7, boolean var8, boolean var9
   ) {
      if (!var9) {
         return DragonBreathV10Sprites.select(var0, var1, var2, var3, var4, var5, var6, var7, var8);
      } else {
         int var10 = Float.floatToRawIntBits(var4) ^ var6 >>> 4 ^ var1 * 311 ^ var5 * 17;
         int var11 = DragonBreathV10Sprites.choose(var1, var3, var4, var5, var6, var7, var8, var10);
         return get(var0, var11, 22, true);
      }
   }

   static TextureAtlasSprite get(SpriteSet var0, int var1, int var2, boolean var3) {
      return var3 && var1 >= 0 && var1 <= 12 ? var0.get(var1 + 23, 35) : var0.get(var1, 35);
   }
}
