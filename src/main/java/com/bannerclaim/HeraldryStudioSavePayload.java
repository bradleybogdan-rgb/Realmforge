package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** User edits are advisory; the server revalidates every byte and checks
 * kingdom leadership before saving the canonical recipe. */
public record HeraldryStudioSavePayload(String recipe) implements CustomPacketPayload {
    public static final Type<HeraldryStudioSavePayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"heraldry_studio_save"));
    public static final StreamCodec<RegistryFriendlyByteBuf,HeraldryStudioSavePayload> STREAM_CODEC=StreamCodec.of(
        (buf,p)->buf.writeUtf(p.recipe(),HeraldryStudioRecipe.MAX_ENCODED),
        buf->new HeraldryStudioSavePayload(buf.readUtf(HeraldryStudioRecipe.MAX_ENCODED)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
