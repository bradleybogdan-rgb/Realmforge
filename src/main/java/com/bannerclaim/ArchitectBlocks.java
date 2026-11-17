package com.bannerclaim;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Realmforge's standalone procedural building workstation. */
public final class ArchitectBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BannerClaim.MODID);
    public static final DeferredBlock<ArchitectTableBlock> ARCHITECT_TABLE = BLOCKS.registerBlock(
        "architect_table", ArchitectTableBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F)
            .sound(SoundType.WOOD).noOcclusion());
    private ArchitectBlocks() {}
}
