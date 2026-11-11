package com.bannerclaim.mixin;

import com.bannerclaim.ascendancy.client.UnifiedWheelClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Consume Iron's native cast press only for a selected Ascendancy class power. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.player.ClientInputEvents",remap=false)
public abstract class IronSpellCastMixin {
    @Inject(method="handleKeybinds",at=@At("HEAD"),require=0,remap=false)
    private static void ascendancy$interceptClassCast(CallbackInfo ci) {
        UnifiedWheelClient.interceptIronCast();
        UnifiedWheelClient.interceptIronQuickCasts();
    }
}
