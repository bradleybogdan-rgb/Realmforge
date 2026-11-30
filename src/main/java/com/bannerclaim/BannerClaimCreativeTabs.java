package com.bannerclaim;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All Realmforge items and placeable tools in one creative inventory tab. */
public final class BannerClaimCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BannerClaim.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BANNER_CLAIMS =
        TABS.register("banner_claims", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.bannerclaim.banner_claims"))
            .icon(() -> new ItemStack(LedgerItems.LEDGER.get()))
            .displayItems((parameters, output) -> {
                output.accept(LedgerItems.LEDGER.get());
                output.accept(LedgerItems.NOTICE_BOARD.get());
                output.accept(LedgerItems.ARCHITECT_TABLE.get());
                output.accept(LedgerItems.MOB_CONTRACT.get());
                output.accept(LedgerItems.HERALDIC_PATTERN.get());
                output.accept(LedgerItems.KINGDOM_BANNER.get());
            })
            .build());

    private BannerClaimCreativeTabs() {}
}
