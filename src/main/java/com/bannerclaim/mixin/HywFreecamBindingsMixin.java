package com.bannerclaim.mixin;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.config.ModBindings",remap=false)
abstract class HywFreecamBindingsMixin {
    // The keyboard interceptor also reads raw codes from saved HYW options.
    @Inject(method={"getToggleKeyCode","getTripodResetKeyCode"},at=@At("HEAD"),cancellable=true,require=0)
    private static void realmforge$unbindRawCodes(CallbackInfoReturnable<Integer> result){
        result.setReturnValue(GLFW.GLFW_KEY_UNKNOWN);
    }
}
