package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/** Keeps virtual companies virtual at sea until physical boats are implemented.
 * No chunks are generated or loaded merely to check a virtual company position. */
final class RegimentBiomeRules {
    private RegimentBiomeRules() {}

    static boolean isOceanBiome(ServerLevel level,int x,int z) {
        Holder<Biome> biome;
        if(level.hasChunk(x >> 4,z >> 4)) {
            biome=level.getBiome(new BlockPos(x,level.getSeaLevel(),z));
        } else {
            // The virtual company can be in unloaded terrain; sample climate
            // rather than calling getBiome(), which could load its chunk.
            biome=level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(x),
                QuartPos.fromBlock(level.getSeaLevel()),
                QuartPos.fromBlock(z),
                level.getChunkSource().randomState().sampler());
        }
        if(biome.is(BiomeTags.IS_OCEAN))return true;
        // Some modded oceans omit vanilla tags; their biome IDs still describe them.
        return biome.unwrapKey().map(key->key.location().getPath()
            .toLowerCase(java.util.Locale.ROOT).contains("ocean")).orElse(false);
    }
}
