package com.bannerclaim;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.world.level.block.state.properties.Property;

/** Native Realmforge architectural variation, operating only on its own NBT grids.
 * V1 preserves all openings, floor plans, marker coordinates (under whole-plan rotation),
 * vertical limits and footprint. No external generator or world reads. */
final class HoldVariationFeatures {
    private HoldVariationFeatures() {}
    record Result(BlockState[] cells,int[] flags,int rotation,int crests,int trim) {}
    private record Style(String main,String accent,String cap,String wall) {}
    private static Style style(String id) {
        if(id.contains("_desert_sultanate_"))return new Style("sandstone","cut_sandstone","smooth_sandstone","sandstone_wall");
        if(id.contains("_woodland_ranger_"))return new Style("stone_bricks","mossy_stone_bricks","mossy_cobblestone","mossy_stone_brick_wall");
        if(id.contains("_dwarven_"))return new Style("tuff_bricks","chiseled_tuff_bricks","polished_tuff","tuff_brick_wall");
        if(id.contains("_elvish_"))return new Style("polished_diorite","quartz_bricks","smooth_quartz","diorite_wall");
        if(id.contains("_orcish_"))return new Style("deepslate_bricks","cracked_deepslate_bricks","polished_deepslate","deepslate_brick_wall");
        if(id.contains("_undead_"))return new Style("deepslate_bricks","cracked_deepslate_bricks","cobbled_deepslate","deepslate_brick_wall");
        if(id.contains("_demon_"))return new Style("polished_blackstone_bricks","cracked_polished_blackstone_bricks","polished_blackstone","polished_blackstone_brick_wall");
        if(id.contains("_rohan_"))return new Style("stone_bricks","chiseled_stone_bricks","stone_bricks","stone_brick_wall");
        throw new IllegalArgumentException("Unsupported cultural hold "+id);
    }
    private static Block block(String id) {
        ResourceLocation key=ResourceLocation.fromNamespaceAndPath("minecraft",id);
        if(!BuiltInRegistries.BLOCK.containsKey(key))throw new IllegalStateException("Missing cultural block "+key);
        return BuiltInRegistries.BLOCK.get(key);
    }
    /** Use exactly the authored geometry, but express the original stone and roof/wood
     * vocabulary in each culture's own materials. V1 keep72 variants are untouched. */
    private record Palette(String stone,String trim,String rubble,String stair,String wall,String wood,String roof) {}
    private static Palette palette(String name){
        if(name.contains("_desert_sultanate_"))return new Palette("sandstone","cut_sandstone","smooth_sandstone","sandstone","sandstone_wall","jungle","acacia");
        if(name.contains("_woodland_ranger_"))return new Palette("mossy_stone_bricks","stone_bricks","mossy_cobblestone","mossy_stone_brick","mossy_stone_brick_wall","dark_oak","spruce");
        if(name.contains("_dwarven_"))return new Palette("tuff_bricks","chiseled_tuff_bricks","polished_tuff","tuff_brick","tuff_brick_wall","dark_oak","dark_oak");
        if(name.contains("_elvish_"))return new Palette("polished_diorite","quartz_bricks","smooth_quartz","polished_diorite","diorite_wall","birch","dark_oak");
        if(name.contains("_orcish_"))return new Palette("deepslate_bricks","cracked_deepslate_bricks","cobbled_deepslate","deepslate_brick","deepslate_brick_wall","acacia","dark_oak");
        if(name.contains("_undead_"))return new Palette("deepslate_bricks","cracked_deepslate_bricks","polished_deepslate","deepslate_brick","deepslate_brick_wall","dark_oak","spruce");
        if(name.contains("_demon_"))return new Palette("polished_blackstone_bricks","cracked_polished_blackstone_bricks","polished_blackstone","polished_blackstone_brick","polished_blackstone_brick_wall","crimson","crimson");
        return null; // Riverstone/Rohan uses its original palette exactly.
    }
    private static <T extends Comparable<T>> BlockState transfer(BlockState from,BlockState to,Property<T> property){
        return to.hasProperty(property)?to.setValue(property,from.getValue(property)):to;
    }
    private static BlockState recolor(BlockState from,Palette p){
        String id=BuiltInRegistries.BLOCK.getKey(from.getBlock()).getPath();
        String target=switch(id){
            case "stone_bricks"->p.stone;
            case "cracked_stone_bricks","mossy_stone_bricks"->p.trim;
            case "cobblestone","andesite","polished_andesite"->p.rubble;
            case "stone_brick_stairs"->p.stair+"_stairs";
            case "stone_brick_slab"->p.stair+"_slab";
            case "stone_brick_wall"->p.wall;
            case "stripped_spruce_log"->"stripped_"+p.wood+(p.wood.equals("crimson")?"_stem":"_log");
            case "spruce_planks","spruce_stairs","spruce_slab","spruce_door","spruce_fence","spruce_fence_gate"->p.wood+id.substring("spruce".length());
            case "dark_oak_planks","dark_oak_stairs","dark_oak_slab","dark_oak_fence_gate"->p.roof+id.substring("dark_oak".length());
            default->id;
        };
        if(target.equals(id))return from;
        BlockState to=block(target).defaultBlockState();
        // Preserve facing, half, stair shape, slab type, hinge, axis, wall
        // connections, open/powered flags and waterlogging where applicable.
        for(Property<?> property:from.getProperties())to=transfer(from,to,property);
        return to;
    }
    private static BlockState[] applyCulture(String name,BlockState[] cells){
        if(!HoldVariationPlan.riverstoneAlias(name))return cells;
        Palette p=palette(name);if(p==null)return cells;
        Map<BlockState,BlockState> mapped=new HashMap<>();
        BlockState[] result=new BlockState[cells.length];
        for(int i=0;i<cells.length;i++)result[i]=mapped.computeIfAbsent(cells[i],s->recolor(s,p));
        return result;
    }
    private static boolean open(BlockState state) {return state.isAir()||state.is(Blocks.STRUCTURE_VOID);}
    private static int at(int x,int y,int z,int w,int d){return (y*d+z)*w+x;}
    private static boolean protectedColumn(int x,int z,int cx,int cz,int[] flags){
        if(Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2)return true;
        for(int i=0;i+2<flags.length;i+=3)
            if(Math.abs(x-flags[i])<=2&&Math.abs(z-flags[i+2])<=2)return true;
        return false;
    }
    static Result generate(String name,int w,int h,int d,int cx,int cy,int cz,BlockState[] source,int[] originalFlags){
        long seed=HoldVariationPlan.seed(name);
        Style profile=style(name);
        Block main=block(profile.main),accent=block(profile.accent),cap=block(profile.cap),wall=block(profile.wall);
        // Same material family as the original culture; full blocks only.
        Set<Block> masonry=new java.util.HashSet<>();
        for(Block b:new Block[]{main,accent,cap,Blocks.COBBLESTONE,Blocks.MOSSY_COBBLESTONE,Blocks.POLISHED_ANDESITE,
            Blocks.ANDESITE,Blocks.STONE_BRICKS,Blocks.CHISELED_STONE_BRICKS})masonry.add(b);
        int rotation=HoldVariationPlan.rotation(seed,w,d,cx,cz);
        Rotation turn=switch(rotation){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};
        source=applyCulture(name,source);
        BlockState[] original=source;
        int[] flags=originalFlags.clone();
        if(rotation!=0){
            original=new BlockState[source.length];
            for(int y=0;y<h;y++)for(int z=0;z<d;z++)for(int x=0;x<w;x++)
                original[at(HoldVariationPlan.x(x,z,w,rotation),y,HoldVariationPlan.z(x,z,d,rotation),w,d)]
                    =source[at(x,y,z,w,d)].rotate(turn);
            for(int i=0;i+2<flags.length;i+=3){
                int x=flags[i],z=flags[i+2];
                flags[i]=HoldVariationPlan.x(x,z,w,rotation);flags[i+2]=HoldVariationPlan.z(x,z,d,rotation);
            }
        }
        BlockState[] result=original.clone();
        int crests=0,trim=0;
        int[][] sides={{1,0},{-1,0},{0,1},{0,-1}};
        for(int z=1;z<d-1;z++)for(int x=1;x<w-1;x++){
            if(protectedColumn(x,z,cx,cz,flags))continue;
            // Find the top of a masonry column. No changes under roofs, above entrances
            // or next to claim markers; only narrow crests with two exposed sides qualify.
            int top=h-1;
            while(top>=0&&open(original[at(x,top,z,w,d)]))top--;
            if(top>=(HoldVariationPlan.clearance(name)?Math.max(6,cy+3):Math.max(6,cy-2))&&top+3<h
                && masonry.contains(original[at(x,top,z,w,d)].getBlock())
                && masonry.contains(original[at(x,top-1,z,w,d)].getBlock())){
                int exposed=0;
                for(int[] side:sides){
                    if(open(original[at(x+side[0],top,z+side[1],w,d)])
                        &&open(original[at(x+side[0],top-1,z+side[1],w,d)]))exposed++;
                }
                int kind=HoldVariationPlan.crest(seed,x,z,w,d);
                if(exposed>=2&&kind!=0){
                    // Vary crenel tops: slender finial, solid merlon, or capped pinnacle.
                    result[at(x,top+1,z,w,d)]=(kind==1?wall:cap).defaultBlockState();
                    if(kind==3)result[at(x,top+2,z,w,d)]=wall.defaultBlockState();
                    crests++;
                }
            }
            // Apply a coordinated horizontal masonry trim to exposed faces, but
            // never replace stairs, doors, windows, floors, marker supports or air.
            for(int y=3;y<Math.min(h-1,top);y++){
                int idx=at(x,y,z,w,d);
                if(!original[idx].is(main)||!original[at(x,y-1,z,w,d)].is(main)
                    ||!original[at(x,y+1,z,w,d)].is(main)||!HoldVariationPlan.trim(seed,x,y,z))continue;
                for(int[] side:sides)if(open(original[at(x+side[0],y,z+side[1],w,d)])
                    &&open(original[at(x+side[0],y-1,z+side[1],w,d)])
                    &&open(original[at(x+side[0],y+1,z+side[1],w,d)])){
                    result[idx]=accent.defaultBlockState();trim++;break;
                }
            }
        }
        return new Result(result,flags,rotation,crests,trim);
    }
}
