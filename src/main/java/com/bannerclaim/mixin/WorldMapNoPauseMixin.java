package com.bannerclaim.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the integrated server ticking while Xaero's map or the embedded Ledger is open. */
@Mixin(Screen.class)
public abstract class WorldMapNoPauseMixin {
    @Inject(method = "isPauseScreen", at = @At("HEAD"), cancellable = true)
    private void bannerclaim$worldMapDoesNotPause(CallbackInfoReturnable<Boolean> cir) {
        Screen screen = (Screen)(Object)this;
        String screenClass = screen.getClass().getName();
        if (screenClass.startsWith("xaero.map.gui.")
                || (screenClass.startsWith("land.webgui.")
                    && com.bannerclaim.LedgerWebBridge.hasActiveSession())) {
            cir.setReturnValue(false);
        }
    }
}
