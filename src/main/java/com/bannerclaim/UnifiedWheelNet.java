package com.bannerclaim;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class UnifiedWheelNet {
   private UnifiedWheelNet() {
   }

   public static void register(PayloadRegistrar var0) {
      var0.playToServer(UnifiedLedgerRequest.TYPE, UnifiedLedgerRequest.STREAM_CODEC, (var0x, var1) -> var1.enqueueWork(() -> {
            if (var1.player() instanceof ServerPlayer var1x) {
               ClaimEvents.openLedger(var1x.serverLevel(), var1x);
            }
         }));
   }
}
