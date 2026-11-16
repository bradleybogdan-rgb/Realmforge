package com.bannerclaim.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.HundredYearsWarClient",remap=false)
abstract class HywFreecamKeysMixin {
    // This subscriber registers only the RTS toggle and tripod reset.
    @Inject(method="onRegisterKeyMappings",at=@At("HEAD"),cancellable=true)
    private static void realmforge$skipFreecamKeys(CallbackInfo info){info.cancel();}
}
