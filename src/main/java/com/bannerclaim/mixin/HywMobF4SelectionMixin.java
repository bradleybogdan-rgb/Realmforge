package com.bannerclaim.mixin;

import com.bannerclaim.MobF4Client;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirror HYWs F4 rubber-band selection without placing Mob into its BaseCombatEntity lists. */
@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.selection.SelectionHandler",remap=false)
public abstract class HywMobF4SelectionMixin {
    @Shadow(remap=false) private boolean isSelecting;
    @Inject(method="hasSelectedEntities()Z",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void bannerclaim$hasMobSelection(CallbackInfoReturnable<Boolean> cir){
        if(!cir.getReturnValue() && MobF4Client.count()>0)cir.setReturnValue(true);
    }
    @Inject(method="startSelection(DD)V",at=@At("HEAD"),require=0,remap=false)
    private void bannerclaim$start(double x,double y,CallbackInfo ci){
        // Vanilla HYW queue-modifier logic is handled by its own selection.
        // Clear stale selections when starting a new drag.
        MobF4Client.begin(false);
    }
    @Inject(method="endSelection()V",at=@At("TAIL"),require=0,remap=false)
    private void bannerclaim$finish(CallbackInfo ci){MobF4Client.finishSelection();}
    @Inject(method="updateSelectedEntities()V",at=@At("TAIL"),require=0,remap=false)
    private void bannerclaim$update(CallbackInfo ci){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || !isSelecting)return;
        HywSelectionBoxInvoker selector=(HywSelectionBoxInvoker)(Object)this;
        for(Entity entity:mc.level.entitiesForRendering()) {
            if(entity instanceof Mob && MobF4Client.controllable(entity))
                MobF4Client.update(entity,selector.bannerclaim$isInSelectionBox(entity,mc));
        }
    }
}
