package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record UnifiedLedgerRequest() implements CustomPacketPayload {
   public static final Type<UnifiedLedgerRequest> TYPE = new Type<UnifiedLedgerRequest>(
      ResourceLocation.fromNamespaceAndPath("bannerclaim", "unified_ledger_open")
   );
   public static final StreamCodec<RegistryFriendlyByteBuf, UnifiedLedgerRequest> STREAM_CODEC = StreamCodec.<RegistryFriendlyByteBuf, UnifiedLedgerRequest>of(
      (buf, payload) -> {
      }, buf -> new UnifiedLedgerRequest()
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
