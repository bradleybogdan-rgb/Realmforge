package com.bannerclaim.mixin;

import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGeneratorStructureState.class)
abstract class DragonSurvivalWorldgenMixin {
    @Inject(method="hasBiomesForStructureSet",at=@At("HEAD"),cancellable=true)
    private static void realmforge$disableDragonSurvivalStructures(StructureSet set,BiomeSource source,CallbackInfoReturnable<Boolean> result) {
        if (!set.structures().isEmpty()&&set.structures().stream().allMatch(entry->entry.structure().unwrapKey()
                .map(key->key.location().getNamespace().equals("dragonsurvival")).orElse(false))) result.setReturnValue(false);
    }
}
