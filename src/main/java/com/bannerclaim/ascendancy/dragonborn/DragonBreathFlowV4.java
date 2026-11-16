package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathFlowV4 {
   private static final double TAU = Math.PI * 2;
   private static final int[] CORE = new int[]{16774845, 16770664, 16767307, 16771202};
   private static final int[] ORANGE = new int[]{16758573, 16751129, 16759867};
   private static final int[] RED = new int[]{16011808, 15025689, 14364698};

   private DragonBreathFlowV4() {
   }

   public static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, boolean var4, Kind var5) {
      if (var5 == Kind.FIRE && !(var2.lengthSqr() < 0.01)) {
         ThreadLocalRandom var6 = ThreadLocalRandom.current();
         Vec3 var7 = var2.normalize();
         Vec3 var8 = CompanionBreath.mouth(var0);
         Vec3 var9 = CompanionBreath.crosswind(var7);
         Vec3 var10 = var9.cross(var7);
         double var11 = Math.min(48.0, (double)Math.max(1, var3) * 9.0);
         BlockHitResult var13 = CompanionBreath.trace(var0, var8, var8.add(var7.scale(var11)));
         double var14 = var8.distanceTo(var13.getLocation());
         int var16 = var0.tickCount;

         for (int var17 = 0; var17 < 7; var17++) {
            int var18 = countForLane(var17, var16, var6.nextDouble());

            for (int var19 = 0; var19 < var18; var19++) {
               double var20 = var6.nextDouble() * 2.4;
               double var22 = (Math.PI * 2) * var6.nextDouble();
               double var24 = var17 < 3 ? 0.08 : (var17 < 5 ? 0.14 : 0.24);
               Vec3 var26 = var9.scale(Math.cos(var22)).add(var10.scale(Math.sin(var22)));
               Vec3 var27 = var8.add(var7.scale(var20)).add(var26.scale(var24 * Math.sqrt(var6.nextDouble())));
               double var28 = var17 < 3
                  ? 0.006 + var6.nextDouble() * 0.024
                  : (var17 < 5 ? 0.052 + var6.nextDouble() * 0.052 : 0.116 + var6.nextDouble() * 0.06);
               Vec3 var30 = var7.add(var26.scale(var28)).normalize();
               double var31 = var17 < 3 ? 3.2 + var6.nextDouble() * 0.65 : (var17 < 5 ? 2.65 + var6.nextDouble() * 0.55 : 2.35 + var6.nextDouble() * 0.45);
               Vec3 var33 = var30.scale(var31);
               int var34;
               int var35;
               float var36;
               float var37;
               if (var17 < 3) {
                  var34 = CORE[var6.nextInt(CORE.length)];
                  var35 = var6.nextInt(5) == 0 ? 16761676 : 16759345;
                  var36 = 0.64F + var6.nextFloat() * 0.27F;
                  var37 = 0.94F;
               } else if (var17 < 5) {
                  var34 = ORANGE[var6.nextInt(ORANGE.length)];
                  var35 = 15291925;
                  var36 = 0.78F + var6.nextFloat() * 0.32F;
                  var37 = 0.82F;
               } else {
                  var34 = RED[var6.nextInt(RED.length)];
                  var35 = 8462361;
                  var36 = 0.64F + var6.nextFloat() * 0.25F;
                  var37 = 0.58F;
               }

               DragonBreathEffects.plume(var1, var27, var33, var36, 26, var34, var35, var37, true, true);
            }
         }
      }
   }

   public static void emitAccent(
      ClientLevel var0, ParticleOptions var1, double var2, double var4, double var6, double var8, double var10, double var12, Kind var14
   ) {
      if (var14 != Kind.FIRE) {
         var0.addParticle(var1, var2, var4, var6, var8, var10, var12);
      }
   }

   static int countForLane(int var0, int var1, double var2) {
      double var4 = var0 < 3 ? (var0 == 0 ? 4.7 : 4.1) : (var0 < 5 ? 2.35 : 1.45);
      double var6 = 1.0
         + 0.12 * Math.sin(((double)var1 + (double)var0 * 13.0) * (0.23 + (double)var0 * 0.037))
         + 0.05 * Math.sin((double)var1 * (0.071 + (double)var0 * 0.016) + (double)var0 * 1.91);
      double var8 = var4 * var6;
      return (int)Math.floor(var8) + (var2 < var8 - Math.floor(var8) ? 1 : 0);
   }
}
