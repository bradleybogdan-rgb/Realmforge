package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathLightBridge {
   private static volatile DragonBreathLightBridge.LightingSink sink;

   private DragonBreathLightBridge() {
   }

   public static void install(DragonBreathLightBridge.LightingSink var0) {
      sink = var0;
   }

   public static void onBreath(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3, Kind var4) {
      DragonBreathLightBridge.LightingSink var5 = sink;
      if (var5 != null && var2.lengthSqr() > 0.01) {
         var5.pulse(var0, var1, var2, var3);
      }
   }

   public interface LightingSink {
      void pulse(DragonCompanion var1, ClientLevel var2, Vec3 var3, int var4);
   }
}
