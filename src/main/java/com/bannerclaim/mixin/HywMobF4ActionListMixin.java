package com.bannerclaim.mixin;

import com.bannerclaim.MobF4Client;
import com.bannerclaim.HywF4OptionalClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HYW's ActionDisplayHandler filters for BaseCombatEntity.getActions(); with
 * only recruited vanilla mobs selected that filter leaves nothing to draw.
 * Give them the same on-screen bindings, without spoofing soldier instances.
 */
@Pseudo
@Mixin(targets = "ydmsama.hundred_years_war.client.freecam.ui.ActionDisplayHandler", remap = false)
public abstract class HywMobF4ActionListMixin {
    @Inject(method = "renderActionList(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At("HEAD"), require = 0, remap = false)
    private void bannerclaim$mobOrders(GuiGraphics graphics, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui || HywF4OptionalClient.buildMode()
            || MobF4Client.count() == 0 || HywF4OptionalClient.soldiersSelected()) return;

        int x = 20;
        int y = Math.max(38, graphics.guiHeight() / 2 - 80);
        String[] labels = {
            "Attack", "Hold", "Cancel", "Patrol", "Set Facing"
        };
        KeyMapping[] keys = {
            HywF4OptionalClient.binding("getAttackCommandKey"), HywF4OptionalClient.binding("getHoldCommandKey"),
            HywF4OptionalClient.binding("getCancelCommandKey"), HywF4OptionalClient.binding("getPatrolToggleKey"),
            HywF4OptionalClient.binding("getFormationFacingKey")
        };
        for (int i = 0; i < labels.length; i++) {
            String text = labels[i] + " [" + keyName(keys[i]) + "]";
            graphics.drawString(mc.font, text, x, y + i * 18, 0xFFF5F5F5, true);
        }
    }

    private static String keyName(KeyMapping mapping) {
        return mapping == null ? "?" : mapping.getTranslatedKeyMessage().getString();
    }
}
