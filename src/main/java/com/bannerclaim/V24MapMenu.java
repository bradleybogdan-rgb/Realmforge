package com.bannerclaim;

import java.util.List;

public final class V24MapMenu {
   private V24MapMenu() {
   }

   public static void trimRoot(List var0) {
      if (var0.size() >= 9) {
         Object var1 = var0.get(0);
         Object var2 = var0.get(6);
         Object var3 = var0.get(8);
         var0.clear();
         var0.add(var1);
         var0.add(var2);
         var0.add(var3);
      }
   }
}
