package com.bannerclaim;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LedgerItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BannerClaim.MODID);
    public static final DeferredItem<Item> LEDGER = ITEMS.register("claim_ledger", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> NOTICE_BOARD = ITEMS.register("notice_board",
        () -> new BlockItem(NoticeBoardBlocks.NOTICE_BOARD.get(), new Item.Properties()));
    public static final DeferredItem<Item> HERALDIC_PATTERN = ITEMS.register("heraldic_pattern",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<KingdomBannerItem> KINGDOM_BANNER = ITEMS.register("kingdom_banner",
        () -> new KingdomBannerItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> MOB_CONTRACT=ITEMS.register("mob_contract",
        ()->new MobContractItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> ARCHITECT_TABLE = ITEMS.register("architect_table",
        () -> new BlockItem(ArchitectBlocks.ARCHITECT_TABLE.get(), new Item.Properties()));
    private LedgerItems() {}
}
