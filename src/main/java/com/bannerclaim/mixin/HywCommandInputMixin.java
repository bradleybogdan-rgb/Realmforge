package com.bannerclaim.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.config.keys.HywInputRouter",remap=false)
abstract class HywCommandInputMixin {
    // HYW can poll these independently of Minecraft's registered key mappings.
    @Inject(method={"isActiveEvent","matches","consumeClick","isDown","consumePhysicalClick","isPhysicalDown"},
        at=@At("HEAD"),cancellable=true)
    private static void realmforge$ignoreCommandInput(CallbackInfoReturnable<Boolean> result){result.setReturnValue(false);}
}
