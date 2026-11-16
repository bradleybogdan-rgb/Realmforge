package com.bannerclaim.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.main.item.CommandStaffItem",remap=false)
abstract class HywCommandStaffMixin {
    // Saved staff targets can be applied by the item without an order packet.
    @Inject(method="inventoryTick",at=@At("HEAD"),cancellable=true)
    private void realmforge$disableStaffTick(CallbackInfo info){info.cancel();}

    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void realmforge$disableStaffUse(Level level,Player player,InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> result){
        result.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
    }

    @Inject(method="interactLivingEntity",at=@At("HEAD"),cancellable=true)
    private void realmforge$disableStaffInteract(CallbackInfoReturnable<InteractionResult> result){
        result.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method={"hurtEnemy","mineBlock"},at=@At("HEAD"),cancellable=true)
    private void realmforge$disableStaffHit(CallbackInfoReturnable<Boolean> result){result.setReturnValue(false);}
}
