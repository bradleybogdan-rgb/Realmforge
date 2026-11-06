package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only the one already-selected, server-authorized villager utterance. */
public record VillagerDialoguePayload(String speaker,String profession,String message,boolean ambient) implements CustomPacketPayload {
    public static final Type<VillagerDialoguePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"villager_dialogue"));
    public static final StreamCodec<RegistryFriendlyByteBuf,VillagerDialoguePayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->{buf.writeUtf(p.speaker(),100);buf.writeUtf(p.profession(),80);buf.writeUtf(p.message(),900);buf.writeBoolean(p.ambient());},
        buf->new VillagerDialoguePayload(buf.readUtf(100),buf.readUtf(80),buf.readUtf(900),buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
