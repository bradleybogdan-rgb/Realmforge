package com.bannerclaim;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One registered block with nine coordinated segments, using the supplied large questboard model. */
public final class NoticeBoardBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BannerClaim.MODID);
    public static final DeferredBlock<NoticeBoardBlock> NOTICE_BOARD = BLOCKS.registerBlock(
        "notice_board", NoticeBoardBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F)
            .noOcclusion());

    private NoticeBoardBlocks() {}
}
