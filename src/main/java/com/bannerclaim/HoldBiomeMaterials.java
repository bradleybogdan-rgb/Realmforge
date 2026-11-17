package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;

/** Read-only biome selection at a loaded holding site. No material writes or chunk generation. */
final class HoldBiomeMaterials {
    private HoldBiomeMaterials(){}
    record Selection(String biome,float temperature,HoldCulturalArchitecture.Region region,HoldCulturalArchitecture.Palette palette){}
    static Selection resolve(ServerLevel level,BlockPos at,long seed){
        if(!level.hasChunkAt(at))throw new IllegalArgumentException("Load holding center chunk before biome preview");
        var holder=level.getBiome(at);
        String biome=holder.unwrapKey().map(k->k.location().toString()).orElse("unregistered");
        float temperature=holder.value().getBaseTemperature();
        var region=HoldCulturalArchitecture.region(biome,temperature);
        var palette=HoldCulturalArchitecture.palette(region,seed);
        for(String name:palette.blocks())if(!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.fromNamespaceAndPath("minecraft",name)))
            throw new IllegalStateException("Missing palette block minecraft:"+name);
        if(!(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("minecraft",palette.masonryStair())) instanceof StairBlock)
            ||!(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("minecraft",palette.roofStair())) instanceof StairBlock)
            ||!(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("minecraft",palette.masonrySlab())) instanceof SlabBlock))
            throw new IllegalStateException("Incompatible architectural block palette "+region);
        return new Selection(biome,temperature,region,palette);
    }
}
