package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathV5Impact {
   private DragonBreathV5Impact() {
   }

   public static boolean hasArrived(int var0, double var1) {
      return var0 >= DragonBreathV5Timing.travelTicks(var1);
   }

   public static void spillOnArrival(
      DragonCompanion var0, ClientLevel var1, BlockHitResult var2, Vec3 var3, DragonBreathEffects.Palette var4, Kind var5, boolean var6, int var7
   ) {
      if (var5 == Kind.FIRE) {
         double var8 = CompanionBreath.mouth(var0).distanceTo(var2.getLocation());
         if (!hasArrived(var7, var8)) {
            return;
         }
      }

      DragonBreathEffects.spill(var0, var1, var2, var3, var4, var5, var6);
   }
}
