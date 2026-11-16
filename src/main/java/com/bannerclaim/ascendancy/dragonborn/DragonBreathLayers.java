package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathLayers {
   private DragonBreathLayers() {
   }

   public static Vec3 redirect(Vec3 var0, Vec3 var1, int var2, Kind var3) {
      if (var3 == Kind.FIRE && var2 != 0) {
         double var4 = var2 <= 2 ? 0.21 : (var2 <= 4 ? 0.69 : 1.07);
         return var1.scale(1.0 - var4).add(var0.scale(var4)).normalize();
      } else {
         return var0;
      }
   }

   public static void emitFlow(
      ClientLevel var0, Vec3 var1, Vec3 var2, float var3, int var4, int var5, int var6, float var7, boolean var8, boolean var9, int var10, Kind var11
   ) {
      if (var11 != Kind.FIRE) {
         if (var9 && var11 == Kind.FIRE) {
            ThreadLocalRandom var12 = ThreadLocalRandom.current();
            if (var10 <= 2) {
               int var13 = var10 == 0 ? 16775100 : (var12.nextInt(4) == 0 ? 16776146 : 16773267);
               int var14 = var10 == 0 ? 16768086 : 16764996;
               float var15 = var10 == 0 ? 0.93F : 0.75F;
               DragonBreathEffects.plume(var0, var1, var2, var3 * var15, var4, var13, var14, var7, var8, true);
               if (var10 == 0) {
                  Vec3 var16 = new Vec3((var12.nextDouble() - 0.5) * 0.16, (var12.nextDouble() - 0.5) * 0.16, (var12.nextDouble() - 0.5) * 0.16);
                  Vec3 var17 = var2.scale(0.94 + var12.nextDouble() * 0.1);
                  DragonBreathEffects.plume(
                     var0, var1.add(var16), var17, var3 * (0.55F + var12.nextFloat() * 0.13F), var4, 16776147, 16767833, var7 * 0.98F, true, true
                  );
               }
            } else if (var10 <= 4) {
               int var18 = var12.nextInt(3) == 0 ? 16770935 : 16755255;
               DragonBreathEffects.plume(var0, var1, var2, var3 * 0.87F, var4, var18, 15488024, var7 * 0.87F, var8, true);
            } else {
               DragonBreathEffects.plume(var0, var1, var2, var3 * (0.65F + var12.nextFloat() * 0.09F), var4, 16276763, 12003858, var7 * 0.72F, var8, true);
            }
         } else {
            DragonBreathEffects.plume(var0, var1, var2, var3, var4, var5, var6, var7, var8, var9);
         }
      }
   }
}
