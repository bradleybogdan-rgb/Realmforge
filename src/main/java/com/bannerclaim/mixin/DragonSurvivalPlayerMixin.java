package com.bannerclaim.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler",remap=false)
abstract class DragonSurvivalPlayerMixin {
    @Inject(method="setSpecies(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Holder;Z)V",at=@At("HEAD"),cancellable=true)
    private void realmforge$disablePlayerSpecies(Player player,Holder<?> species,boolean sync,CallbackInfo ci) {
        if (species!=null&&player instanceof net.minecraft.server.level.ServerPlayer) ci.cancel();
    }
}
