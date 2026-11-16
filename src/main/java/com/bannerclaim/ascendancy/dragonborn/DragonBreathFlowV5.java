package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathFlowV5 {
   private static final double TAU = Math.PI * 2;
   private static final int[] WHITE_GOLD = new int[]{16775359, 16774561, 16771441, 16770668};
   private static final int[] HONEY_GOLD = new int[]{16769371, 16763970, 16767820};

   private DragonBreathFlowV5() {
   }

   public static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, boolean var4, Kind var5) {
      DragonBreathFlowV4.emit(var0, var1, var2, var3, var4, var5);
      if (var5 == Kind.FIRE && !(var2.lengthSqr() < 0.01)) {
         ThreadLocalRandom var6 = ThreadLocalRandom.current();
         Vec3 var7 = var2.normalize();
         Vec3 var8 = CompanionBreath.mouth(var0);
         Vec3 var9 = CompanionBreath.crosswind(var7);
         Vec3 var10 = var9.cross(var7);
         int var11 = var0.tickCount;

         for (int var12 = 0; var12 < 3; var12++) {
            double var13 = (double)var11 * (0.135 + (double)var12 * 0.023) + (double)var12 * 2.39;
            double var15 = 2.65 + 0.35 * Math.sin(var13) + 0.19 * Math.sin((double)var11 * 0.057 + (double)var12);
            int var17 = (int)var15 + (var6.nextDouble() < var15 - (double)((int)var15) ? 1 : 0);

            for (int var18 = 0; var18 < var17; var18++) {
               double var19 = (Math.PI * 2) * var6.nextDouble();
               double var21 = (var12 == 0 ? 0.032 : (var12 == 1 ? 0.105 : 0.18)) * Math.sqrt(var6.nextDouble());
               Vec3 var23 = var9.scale(Math.cos(var19)).add(var10.scale(Math.sin(var19)));
               Vec3 var24 = var8.add(var7.scale(var6.nextDouble() * 3.45)).add(var23.scale(var21));
               double var25 = (var12 == 0 ? 0.007 : (var12 == 1 ? 0.023 : 0.04)) + var6.nextDouble() * 0.018;
               Vec3 var27 = var7.add(var23.scale(var25)).normalize();
               double var28 = 3.15 + var6.nextDouble() * 0.65;
               int var30 = var12 == 0 ? WHITE_GOLD[var6.nextInt(WHITE_GOLD.length)] : HONEY_GOLD[var6.nextInt(HONEY_GOLD.length)];
               int var31 = var12 == 0 ? 16764762 : 16755765;
               float var32 = var12 == 0 ? 0.93F + var6.nextFloat() * 0.4F : 0.79F + var6.nextFloat() * 0.34F;
               float var33 = var12 == 0 ? 0.76F : 0.69F;
               DragonBreathEffects.plume(var1, var24, var27.scale(var28), var32, 29, var30, var31, var33, true, true);
            }
         }
      }
   }
}
