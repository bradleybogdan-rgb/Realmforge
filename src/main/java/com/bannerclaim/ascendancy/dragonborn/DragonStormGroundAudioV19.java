package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class DragonStormGroundAudioV19 {
   private static final Map<ServerLevel, Map<Long, Long>> LAST = new WeakHashMap<ServerLevel, Map<Long, Long>>();

   private DragonStormGroundAudioV19() {
   }

   public static int particleCount(Kind var0) {
      return var0 == Kind.STORM ? 0 : 6;
   }

   public static void onPatch(ServerLevel var0, Vec3 var1, Kind var2, long var3) {
      if (var0 != null && var1 != null && var2 == Kind.STORM) {
         long var5 = (long)Math.floor(var1.x) >> 4;
         long var7 = (long)Math.floor(var1.z) >> 4;
         long var9 = var5 << 32 ^ var7 & 4294967295L;
         Map var11 = LAST.computeIfAbsent(var0, var0x -> new HashMap<Long, Long>());
         if (var11.size() > 256) {
            var11.clear();
         }

         Long var12 = (Long)var11.get(var9);
         if (var12 == null || var3 - var12 >= 55L || var3 < var12) {
            var11.put(var9, var3);
            var0.playSound(null, var1.x, var1.y + 0.15, var1.z, DragonSounds.GROUND_ELECTROCUTE, SoundSource.HOSTILE, 1.65F, 0.9F);
         }
      }
   }
}
