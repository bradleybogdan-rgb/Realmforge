package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonBreathStormV16 {
   private DragonBreathStormV16() {
   }

   public static List<BlockHitResult> impacts(DragonCompanion var0, Vec3 var1, Vec3 var2, Kind var3) {
      return var3 == Kind.STORM
         ? List.<BlockHitResult>of(CompanionBreath.trace(var0, var1, var1.add(var2.normalize().scale(48.0))))
         : CompanionBreath.impacts(var0, var1, var2);
   }

   public static boolean inBeam(Vec3 var0, Vec3 var1, Kind var2) {
      if (var2 != Kind.STORM) {
         return CompanionBreath.inCone(var0, var1);
      } else {
         double var3 = var0.x * var1.x + var0.y * var1.y + var0.z * var1.z;
         if (!(var3 < 0.0) && !(var3 > 48.0)) {
            double var5 = Math.max(0.0, var0.lengthSqr() - var3 * var3);
            return var5 <= 4.0;
         } else {
            return false;
         }
      }
   }

   public static float amplify(float var0, Kind var1, long var2) {
      return var1 != Kind.STORM ? var0 : var0 * (1.0F + 0.65F * (float)Math.min(1.0, (double)Math.max(0L, var2) / 30.0));
   }

   public static SoundEvent pulseSound(Kind var0) {
      return var0 == Kind.STORM ? DragonSounds.GROUND_ELECTROCUTE : (var0 == Kind.POISON ? DragonSounds.POISON : DragonSounds.BREATH);
   }

   public static void channelSound(DragonCompanion var0, long var1, Kind var3) {
      if (var0 != null && var1 >= 0L) {
         if (var3 == Kind.STORM) {
            if (var1 == 0L) {
               var0.playSound(DragonSounds.STORM_THUNDER, 5.0F, 0.78F);
            } else if (var1 % 10000L == 0L) {
               var0.playSound(DragonSounds.GROUND_ELECTROCUTE, 0.65F, 1.0F + (float)(var1 % 5L) * 0.06F);
            }
         } else if (var3 == Kind.FIRE) {
            if (var1 == 0L || var1 % 72L == 0L) {
               var0.playSound(DragonSounds.BREATH, 3.8F, 0.76F);
            }
         } else if (var3 == Kind.POISON && (var1 == 0L || var1 % 52L == 0L)) {
            var0.playSound(DragonSounds.POISON, 3.0F, 0.78F);
         }
      }
   }
}
