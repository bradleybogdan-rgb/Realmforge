package com.bannerclaim.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.Freecam",remap=false)
abstract class HywFreecamMixin {
    @Inject(method="toggle",at=@At("HEAD"),cancellable=true)
    private static void realmforge$disableToggle(CallbackInfo info){info.cancel();}

    @Inject(method="activateTripodHandler",at=@At("HEAD"),cancellable=true,require=0)
    private static void realmforge$disableTripods(CallbackInfoReturnable<Boolean> result){result.setReturnValue(false);}
}
