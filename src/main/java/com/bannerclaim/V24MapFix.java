package com.bannerclaim;

import com.bannerclaim.PatrolSnapshot.Marker;

public final class V24MapFix {
   private V24MapFix() {
   }

   public static boolean commandable(Marker var0) {
      if (var0 != null && var0.color() == -13183398) {
         String var1 = var0.name();
         return var1 != null && !var1.startsWith("BATTLEFIELD:") && !var1.startsWith("CONSTRUCTION:");
      } else {
         return false;
      }
   }

   public static boolean sameLocation(Marker var0, ClaimXaeroOverlay.OverlayElement var1) {
      return var0 != null
         && var1 != null
         && var0.dimension().equals(var1.dimension())
         && Math.abs((double)var0.x() - var1.x()) < 16.0
         && Math.abs((double)var0.z() - var1.z()) < 16.0;
   }
}
