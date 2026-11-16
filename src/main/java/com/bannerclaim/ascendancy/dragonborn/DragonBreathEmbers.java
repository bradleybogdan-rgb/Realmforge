package com.bannerclaim.ascendancy.dragonborn;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathEmbers {
   private DragonBreathEmbers() {
   }

   public static void afterPlume(ClientLevel var0, Vec3 var1, Vec3 var2, float var3, int var4, int var5, int var6, float var7, boolean var8, boolean var9) {
      if (var9) {
         ThreadLocalRandom var10 = ThreadLocalRandom.current();
         double var11 = var2.lengthSqr();
         if (var11 > 0.26 && var10.nextInt(50) == 0) {
            Vec3 var13 = new Vec3(
               var2.x * (0.52 + var10.nextDouble() * 0.12) + (var10.nextDouble() - 0.5) * 0.05,
               var2.y * (0.52 + var10.nextDouble() * 0.1) + (var10.nextDouble() - 0.45) * 0.05,
               var2.z * (0.52 + var10.nextDouble() * 0.12) + (var10.nextDouble() - 0.5) * 0.05
            );
            DragonBreathEffects.Plume var14 = new DragonBreathEffects.Plume(
               var0, var1, var13, 0.58F + var10.nextFloat() * 0.34F, 12 + var10.nextInt(4), var4, var5, var7 * 0.76F, true, true
            );
            Minecraft.getInstance().particleEngine.add(var14);
         }

         if (var11 <= 0.26 && var10.nextInt(9) == 0) {
            Vec3 var15 = new Vec3(
               var2.x * (0.22 + var10.nextDouble() * 0.12) + (var10.nextDouble() - 0.5) * 0.025,
               0.045 + var10.nextDouble() * 0.035,
               var2.z * (0.22 + var10.nextDouble() * 0.12) + (var10.nextDouble() - 0.5) * 0.025
            );
            DragonBreathEffects.Plume var19 = new DragonBreathEffects.Plume(
               var0, var1, var15, 0.95F + var10.nextFloat() * 0.38F, 12 + var10.nextInt(5), var4, var5, Math.min(1.0F, var7 * 0.92F), true, true
            );
            Minecraft.getInstance().particleEngine.add(var19);
         }

         if (var11 <= 0.055 && var10.nextInt(7) == 0) {
            Vec3 var16 = new Vec3(
               var2.x * 0.15 + (var10.nextDouble() - 0.5) * 0.02, 0.11 + var10.nextDouble() * 0.07, var2.z * 0.15 + (var10.nextDouble() - 0.5) * 0.02
            );
            DragonBreathEffects.Plume var20 = new DragonBreathEffects.Plume(
               var0, var1, var16, 1.18F + var10.nextFloat() * 0.34F, 16 + var10.nextInt(5), var4, var5, Math.min(1.0F, var7), true, true
            );
            Minecraft.getInstance().particleEngine.add(var20);
         }

         if (var10.nextInt(32) == 0) {
            Vec3 var17 = new Vec3(
               var2.x * (0.6 + var10.nextDouble() * 0.18) + (var10.nextDouble() - 0.5) * 0.09,
               var2.y * 0.66 + (var10.nextDouble() - 0.4) * 0.1,
               var2.z * (0.6 + var10.nextDouble() * 0.18) + (var10.nextDouble() - 0.5) * 0.09
            );
            DragonBreathEffects.Plume var21 = new DragonBreathEffects.Plume(
               var0, var1, var17, 0.1F + var10.nextFloat() * 0.13F, 90, 16765550, 5775385, 0.78F, true, false
            );
            Minecraft.getInstance().particleEngine.add(var21);
         }

         if (var10.nextInt(110) == 0) {
            Vec3 var18 = new Vec3(
               var2.x * 0.08 + (var10.nextDouble() - 0.5) * 0.03, 0.025 + var10.nextDouble() * 0.03, var2.z * 0.08 + (var10.nextDouble() - 0.5) * 0.03
            );
            DragonBreathEffects.Plume var22 = new DragonBreathEffects.Plume(
               var0, var1, var18, 0.34F + var10.nextFloat() * 0.16F, 26 + var10.nextInt(14), 8416090, 3486261, 0.22F, false, false
            );
            Minecraft.getInstance().particleEngine.add(var22);
         }
      }
   }
}
