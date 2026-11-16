package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathV5Timing {
   private static final Map<DragonCompanion, Integer> CAST_DELAYS = Collections.<DragonCompanion, Integer>synchronizedMap(
      new WeakHashMap<DragonCompanion, Integer>()
   );

   private DragonBreathV5Timing() {
   }

   public static int travelTicks(double var0) {
      return Math.max(2, Math.min(18, (int)Math.ceil(Math.max(0.0, var0) / 3.2) + 1));
   }

   private static int lead(DragonCompanion var0, Vec3 var1, Kind var2) {
      if (var2 == Kind.STORM) {
         return 0;
      } else if (var1 != null && !(var1.lengthSqr() < 0.01)) {
         Vec3 var3 = CompanionBreath.mouth(var0);
         BlockHitResult var4 = CompanionBreath.trace(var0, var3, var3.add(var1.normalize().scale(48.0)));
         return travelTicks(var3.distanceTo(var4.getLocation()));
      } else {
         return 0;
      }
   }

   public static long extendEnd(long var0, DragonCompanion var2, Vec3 var3, Kind var4) {
      int var5 = lead(var2, var3, var4);
      if (var5 > 0) {
         CAST_DELAYS.put(var2, var5);
      } else {
         CAST_DELAYS.remove(var2);
      }

      return var0 + (long)var5;
   }

   public static long pulseAge(long var0, DragonCompanion var2, Vec3 var3, Kind var4) {
      Integer var5 = CAST_DELAYS.get(var2);
      int var6 = var5 != null ? var5 : lead(var2, var3, var4);
      if (var6 == 0) {
         return var0;
      } else {
         return var0 < (long)var6 ? 1L : var0 - (long)var6;
      }
   }
}
