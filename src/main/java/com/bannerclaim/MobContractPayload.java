package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Untrusted selection: never accepts an item stack, owner UUID, or client supplied cost. */
public record MobContractPayload(String mob,boolean offhand) implements CustomPacketPayload {
    public static final Type<MobContractPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"mob_contract"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MobContractPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{b.writeUtf(p.mob(),100);b.writeBoolean(p.offhand());},
        b->new MobContractPayload(b.readUtf(100),b.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(ServerPlayer player,MobContractPayload selection){
        ItemStack inHand=player.getItemInHand(selection.offhand()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        if (!MobUnitCatalog.canCustomize(inHand)) return;
        ResourceLocation type=ResourceLocation.tryParse(selection.mob());
        if (!MobUnitCatalog.isVanillaMob(type,player.serverLevel())) return;
        MobUnitCatalog.setType(inHand,type);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Recruit contract: "+type.getPath().replace('_',' ')+". Put this contract in a regiment roster."));
    }
}
