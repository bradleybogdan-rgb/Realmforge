package com.bannerclaim.mixin;

import com.bannerclaim.MobF4Client;
import com.bannerclaim.HywF4OptionalClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HYW's own keyboard action checks walk getSelectedEntities() and require a
 * BaseCombatEntity.getActions() entry. Our vanilla-mob selection deliberately
 * keeps that HYW soldier list untouched, so A/H/S/P/E are otherwise ignored.
 *
 * Mirror only commands for *mob-only* F4 selections. Mixed HYW/vanilla squads
 * continue through the normal HYW key handler and ClientPacketHandler mixin.
 * The mapping is read from HYW, not hard-coded to a particular keyboard layout.
 */
@Mixin(value = KeyboardHandler.class, priority = 1100)
public abstract class HywMobF4KeyboardMixin {
    @Inject(method = "keyPress(JIIII)V", at = @At("HEAD"), require = 0)
    private void bannerclaim$recruitedMobHotkeys(long window, int key, int scan, int action,
                                                 int modifiers, CallbackInfo ci) {
        if (action != 1) return; // one order per press; do not repeat while held
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.getWindow().getWindow() != window
            || !HywF4OptionalClient.enabled() || HywF4OptionalClient.buildMode() || MobF4Client.count() == 0
            || HywF4OptionalClient.soldiersSelected()) return;

        InputConstants.Key pressed = InputConstants.getKey(key, scan);
        // Query HYW's configured keys. This works with the user's remappings.
        if (HywF4OptionalClient.matches("getAttackCommandKey", pressed)) {
            HywF4OptionalClient.active("attack");
            MobF4Client.showOrderMode("Attack: click a target; click ground to attack-move");
        } else if (HywF4OptionalClient.matches("getHoldCommandKey", pressed)) {
            HywF4OptionalClient.active("");
            MobF4Client.send("hold", BlockPos.ZERO, -1, HywF4OptionalClient.queue());
            MobF4Client.showOrderMode("Hold position");
        } else if (HywF4OptionalClient.matches("getCancelCommandKey", pressed)) {
            HywF4OptionalClient.active("");
            MobF4Client.send("cancel", BlockPos.ZERO, -1, false);
            MobF4Client.showOrderMode("Cancel orders");
        } else if (HywF4OptionalClient.matches("getPatrolToggleKey", pressed)) {
            HywF4OptionalClient.active("patrol");
            MobF4Client.showOrderMode("Patrol: click waypoints; queue more with HYW queue modifier");
        } else if (HywF4OptionalClient.matches("getFormationFacingKey", pressed)) {
            HywF4OptionalClient.active("formation_facing");
            MobF4Client.showOrderMode("Set facing: click a direction");
        }
        // Do not cancel: HYW still tracks key-up and modifier state itself.
    }

}
