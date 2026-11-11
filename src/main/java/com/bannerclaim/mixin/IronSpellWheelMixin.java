package com.bannerclaim.mixin;

import com.bannerclaim.ascendancy.client.UnifiedWheelClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional target; leaves Iron's jar untouched and works only when Iron's is loaded. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay",remap=false)
public abstract class IronSpellWheelMixin {
    @Inject(method="open",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void ascendancy$replaceWheel(CallbackInfo ci) {
        if(UnifiedWheelClient.replacesIron()) {
            UnifiedWheelClient.openFromIron();
            ci.cancel();
        }
    }
}
