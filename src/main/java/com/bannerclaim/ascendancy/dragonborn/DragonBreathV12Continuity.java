package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathV12Continuity {
   private static final double RANGE = 48.0;
   private static final double FRONT_SPEED = 3.1;
   private static final double TAU = Math.PI * 2;

   private DragonBreathV12Continuity() {
   }

   public static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, boolean var4, Kind var5) {
      if (var5 == Kind.FIRE && !(var2.lengthSqr() < 0.01) && var3 > 0) {
         ThreadLocalRandom var6 = ThreadLocalRandom.current();
         Vec3 var7 = var2.normalize();
         Vec3 var8 = CompanionBreath.mouth(var0);
         Vec3 var9 = CompanionBreath.crosswind(var7).normalize();
         if (var9.lengthSqr() < 0.001) {
            var9 = new Vec3(1.0, 0.0, 0.0);
         }

         Vec3 var10 = var9.cross(var7).normalize();
         double var11 = Math.sin((double)var0.tickCount * 0.145 + 0.4) * 2.5 + Math.sin((double)var0.tickCount * 0.051 + 1.8) * 1.8;
         int var13 = Math.max(27, 33 + (int)Math.round(var11));

         for (int var14 = 0; var14 < var13; var14++) {
            boolean var15 = (double)var14 < (double)var13 * 0.56;
            double var16 = var6.nextDouble() * (Math.PI * 2);
            Vec3 var18 = var9.scale(Math.cos(var16)).add(var10.scale(Math.sin(var16)));
            double var19 = var15 ? 0.065 + var6.nextDouble() * 0.19 : 0.19 + var6.nextDouble() * 0.36;
            double var21 = ((double)var14 + var6.nextDouble()) / (double)var13;
            Vec3 var23 = var8.add(var7.scale(var21 * 3.0)).add(var18.scale(var19));
            double var24 = var15 ? 0.01 + var6.nextDouble() * 0.025 : 0.042 + var6.nextDouble() * 0.065;
            Vec3 var26 = var7.add(var18.scale(var24)).normalize();
            double var27 = var15 ? 3.45 + var6.nextDouble() * 0.46 : 3.05 + var6.nextDouble() * 0.6;
            Vec3 var29 = var26.scale(var27);
            int var30 = var15 ? (var6.nextBoolean() ? 16774078 : 16769946) : (var6.nextBoolean() ? 16759358 : 16749348);
            int var31 = var15 ? 16756034 : 12139801;
            float var32 = var15 ? 1.2F + var6.nextFloat() * 0.43F : 1.1F + var6.nextFloat() * 0.47F;
            float var33 = var15 ? 0.98F : 0.91F;
            DragonBreathEffects.plume(var1, var23, var29, var32, 33, var30, var31, var33, true, true);
         }

         int var34 = 5 + (int)Math.round(1.2 * Math.sin((double)var0.tickCount * 0.23));

         for (int var35 = 0; var35 < var34; var35++) {
            boolean var37 = var35 < 3;
            double var17 = var6.nextDouble() * (Math.PI * 2);
            Vec3 var41 = var9.scale(Math.cos(var17)).add(var10.scale(Math.sin(var17)));
            double var20 = var37 ? 0.13 : 0.34;
            Vec3 var22 = var8.add(var7.scale(var6.nextDouble() * 3.0)).add(var41.scale(var20 * Math.sqrt(var6.nextDouble())));
            double var44 = var37 ? 0.014 + var6.nextDouble() * 0.02 : 0.065 + var6.nextDouble() * 0.04;
            Vec3 var25 = var7.add(var41.scale(var44)).normalize().scale(var37 ? 3.55 + var6.nextDouble() * 0.25 : 3.0 + var6.nextDouble() * 0.35);
            DragonBreathEffects.plume(
               var1, var22, var25, var37 ? 0.97F : 0.86F, 29, var37 ? 16773806 : 15421210, var37 ? 16760418 : 11218713, var37 ? 0.95F : 0.86F, true, true
            );
         }

         Vec3 var36 = var8.add(var7.scale(48.0));
         BlockHitResult var38 = CompanionBreath.trace(var0, var8, var36);
         Vec3 var39 = var38.getLocation();
         double var40 = Math.min(48.0, Math.sqrt(var39.subtract(var8).lengthSqr()));
         double var42 = Math.min(var40, (double)var3 * 3.1);
         if (var40 > 3.0 && var40 < 47.25 && var42 >= var40 - 8.0) {
            int var43 = 6 + (var0.tickCount & 3);

            for (int var45 = 0; var45 < var43; var45++) {
               double var46 = var6.nextDouble() * (Math.PI * 2);
               Vec3 var47 = var9.scale(Math.cos(var46)).add(var10.scale(Math.sin(var46)));
               double var48 = 0.65 + var6.nextDouble() * 3.0;
               Vec3 var49 = var8.add(var7.scale(Math.max(0.3, Math.min(var42, var40) - var48))).add(var47.scale(0.2 + var6.nextDouble() * 0.85));
               Vec3 var50 = var7.scale(0.85 + var6.nextDouble() * 0.32).add(var47.scale(0.14 + var6.nextDouble() * 0.12));
               DragonBreathEffects.plume(var1, var49, var50, 1.08F + var6.nextFloat() * 0.48F, 20, 16755509, 15090712, 0.88F, true, true);
            }
         }
      }
   }
}
