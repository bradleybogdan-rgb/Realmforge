package com.bannerclaim.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.config.keys.HotKeyManager",remap=false)
abstract class HywCommandKeysMixin {
    @Inject(method="registerKeyMappings",at=@At("HEAD"),cancellable=true)
    private static void realmforge$skipCommandKeys(CallbackInfo info){info.cancel();}
}
