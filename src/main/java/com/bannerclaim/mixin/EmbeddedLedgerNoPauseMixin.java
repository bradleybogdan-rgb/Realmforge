package com.bannerclaim.mixin;

import com.bannerclaim.LedgerWebBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Some WebGUI releases override Screen#isPauseScreen themselves. In addition to
 * the Screen-level override, ensure Minecraft's integrated-server pause query
 * stays false while our authenticated Ledger is displayed in a WebGUI screen.
 */
@Mixin(Minecraft.class)
public abstract class EmbeddedLedgerNoPauseMixin {
    @Shadow public Screen screen;

    @Inject(method = "isPaused", at = @At("HEAD"), cancellable = true)
    private void bannerclaim$ledgerKeepsServerTicking(CallbackInfoReturnable<Boolean> cir) {
        if (screen != null && screen.getClass().getName().startsWith("land.webgui.")
                && LedgerWebBridge.hasActiveSession()) {
            cir.setReturnValue(false);
        }
    }
}
