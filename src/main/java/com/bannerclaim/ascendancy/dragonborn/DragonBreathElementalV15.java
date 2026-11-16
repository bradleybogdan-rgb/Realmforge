package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathElementalV15 {
   private static final double TAU = Math.PI * 2;
   private static final double RANGE = 48.0;
   private static final double FRONT_SPEED = 3.1;

   private DragonBreathElementalV15() {
   }

   public static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, boolean var4, Kind var5) {
      if (var5 == Kind.STORM) {
         ElectricBreathVisual.emit(var0, var1, var2, var3, var4);
      } else if (var0 != null && var1 != null && !(var2.lengthSqr() < 0.01) && var3 > 0) {
         if (var5 == Kind.STORM) {
            DragonBreathLightningV16.emit(var0, var1, var2, var3);
         } else if (var5 == Kind.POISON) {
            ThreadLocalRandom var6 = ThreadLocalRandom.current();
            Vec3 var7 = var2.normalize();
            Vec3 var8 = CompanionBreath.mouth(var0);
            Vec3 var9 = CompanionBreath.crosswind(var7).normalize();
            if (var9.lengthSqr() < 0.001) {
               var9 = new Vec3(1.0, 0.0, 0.0);
            }

            Vec3 var10 = var9.cross(var7).normalize();
            double var11 = Math.sin((double)var0.tickCount * 0.17 + 1.0);
            double var13 = Math.sin((double)var0.tickCount * 0.071 + 1.7);
            int var15 = 44 + (int)Math.round(3.3 * var11 + 2.0 * var13);

            for (int var16 = 0; var16 < var15; var16++) {
               boolean var17 = (double)var16 < (double)var15 * 0.43;
               double var18 = var6.nextDouble() * (Math.PI * 2);
               Vec3 var20 = var9.scale(Math.cos(var18)).add(var10.scale(Math.sin(var18)));
               double var21 = var17 ? 0.2 + var6.nextDouble() * 0.17 : 0.5 + var6.nextDouble() * 0.55;
               double var23 = ((double)var16 + var6.nextDouble()) / (double)var15 * 2.5;
               Vec3 var25 = var8.add(var7.scale(var23)).add(var20.scale(var21 * Math.sqrt(var6.nextDouble())));
               double var26 = var17 ? 0.038 + var6.nextDouble() * 0.022 : 0.105 + var6.nextDouble() * 0.075;
               Vec3 var28 = var7.add(var20.scale(var26)).normalize();
               double var29 = var17 ? 2.43 + var6.nextDouble() * 0.43 : 1.72 + var6.nextDouble() * 0.45;
               Vec3 var31 = var28.scale(var29);
               int var32 = var17 ? (var6.nextBoolean() ? 12180583 : 8829260) : (var6.nextBoolean() ? 6654770 : 4681256);
               int var33 = var17 ? 7443266 : 3230756;
               float var34 = var17 ? 1.15F + var6.nextFloat() * 0.55F : 1.3F + var6.nextFloat() * 0.74F;
               DragonBreathEffects.plume(var1, var25, var31, var34, var17 ? 71 : 72, var32, var33, var17 ? 0.985F : 0.95F, false, false);
            }

            BlockHitResult var35 = CompanionBreath.trace(var0, var8, var8.add(var7.scale(48.0)));
            Vec3 var36 = var35.getLocation();
            double var37 = Math.min(48.0, Math.sqrt(var36.subtract(var8).lengthSqr()));
            double var38 = (double)var3 * 3.1;
            if (!(var37 <= 3.0) && !(var37 >= 47.25) && !(var38 < var37 - 3.0)) {
               byte var22 = 23;

               for (int var39 = 0; var39 < var22; var39++) {
                  double var24 = var6.nextDouble() * (Math.PI * 2);
                  Vec3 var40 = var9.scale(Math.cos(var24)).add(var10.scale(Math.sin(var24)));
                  double var27 = 0.2 + var6.nextDouble() * 2.4;
                  Vec3 var41 = var36.add(var7.scale(-var27)).add(var40.scale(0.88 + var6.nextDouble() * 2.3));
                  Vec3 var30 = new Vec3(0.0, 0.04 + var6.nextDouble() * 0.1, 0.0).add(var40.scale(0.1 + var6.nextDouble() * 0.09));
                  DragonBreathEffects.plume(var1, var41, var30, 1.05F + var6.nextFloat() * 0.89F, 73, 10866518, 4679204, 0.95F, false, false);
               }
            }
         }
      }
   }
}
