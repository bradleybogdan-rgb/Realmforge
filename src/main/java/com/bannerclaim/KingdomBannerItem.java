package com.bannerclaim;

import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

/**
 * An official player-kingdom standard. Unlike a decorative white banner,
 * this item stamps the placer kingdom's current saved heraldry on placement.
 * It becomes a standard vanilla banner block with vanilla banner-pattern
 * layers, so it is fully compatible with walls, drops, shield decoration
 * and ordinary Minecraft banner rendering.
 *
 * Placed banners deliberately NEVER establish territory.
 */
public final class KingdomBannerItem extends BannerItem {
    public KingdomBannerItem(Properties properties){
        super(Blocks.WHITE_BANNER,Blocks.WHITE_WALL_BANNER,properties);
    }

    /** Do not replace Minecraft's vanilla block-to-item lookup for white
     * banner blocks. This branded item shares their placement behavior, not
     * their canonical drops or pick-block identity. */
    @Override public void registerBlocks(Map<Block,Item> blockToItemMap,Item item){
        // Vanilla white banner remains the canonical item of these blocks.
    }

    @Override public InteractionResult useOn(UseOnContext context){
        if(context.getLevel() instanceof ServerLevel level
            &&context.getPlayer() instanceof ServerPlayer player){
            String team=DiplomacyManager.team(level.getServer(),player.getUUID());
            if(team==null||team.isBlank()){
                player.displayClientMessage(Component.literal(
                    "Join or establish a kingdom before placing its royal standard."),true);
                return InteractionResult.FAIL;
            }
            String id=DiplomacyManager.heraldryForTeam(level.getServer(),team);
            Heraldry.Design heraldry=Heraldry.design(id);
            var lookup=level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
            BannerPatternLayers.Builder layers=new BannerPatternLayers.Builder();
            layers.add(lookup.getHolderOrThrow(BannerPatterns.BASE),dye(heraldry.field()));
            // The field division is a secondary heraldic color, chosen from
            // trim, or the charge dye when the border is disabled.
            DyeColor accent=dye(heraldry.trim().equals("none")?
                heraldry.charge():heraldry.trim());
            switch(heraldry.layout()){
                case "split"->layers.add(lookup.getHolderOrThrow(BannerPatterns.HALF_VERTICAL),accent);
                case "quartered"->{
                    layers.add(lookup.getHolderOrThrow(BannerPatterns.SQUARE_TOP_LEFT),accent);
                    layers.add(lookup.getHolderOrThrow(BannerPatterns.SQUARE_BOTTOM_RIGHT),accent);
                }
                case "cross"->layers.add(lookup.getHolderOrThrow(BannerPatterns.STRAIGHT_CROSS),accent);
                case "diagonal"->layers.add(lookup.getHolderOrThrow(BannerPatterns.DIAGONAL_LEFT),accent);
                case "chevron"->layers.add(lookup.getHolderOrThrow(BannerPatterns.TRIANGLE_BOTTOM),accent);
                default->{}
            }
            layers.add(lookup.getHolderOrThrow(devicePattern(heraldry.device())),dye(heraldry.charge()));
            if(!heraldry.trim().equals("none"))
                layers.add(lookup.getHolderOrThrow(BannerPatterns.BORDER),dye(heraldry.trim()));
            context.getItemInHand().set(DataComponents.BANNER_PATTERNS,layers.build());
            context.getItemInHand().set(DataComponents.CUSTOM_NAME,
                Component.literal(DiplomacyManager.displayName(level.getServer(),team)+" Standard"));
        }
        return super.useOn(context);
    }
    private static DyeColor dye(String color){
        if("gold".equals(color))return DyeColor.YELLOW;
        try{return DyeColor.valueOf(color.toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException ignored){return DyeColor.WHITE;}
    }
    /** Vanilla banner patterns provide broad compatibility even without
     * shipping new texture atlases. Devices map to the closest iconic charge. */
    private static ResourceKey<BannerPattern> devicePattern(String device){
        return switch(device){
            case "lion","wolf"->BannerPatterns.CREEPER;
            case "tower"->BannerPatterns.BRICKS;
            case "falcon"->BannerPatterns.FLOWER;
            case "stag"->BannerPatterns.GLOBE;
            case "sun","moon"->BannerPatterns.CIRCLE_MIDDLE;
            case "oak"->BannerPatterns.FLOWER;
            case "sword"->BannerPatterns.STRAIGHT_CROSS;
            case "dragon"->BannerPatterns.PIGLIN;
            case "crown"->BannerPatterns.MOJANG;
            default->BannerPatterns.RHOMBUS_MIDDLE;
        };
    }
}
