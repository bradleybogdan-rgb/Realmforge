package com.bannerclaim.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Permit the requested high-rank hero stats; ordinary attribute values use vanilla rules. */
@Mixin(RangedAttribute.class)
public abstract class HeroAttributeRangeMixin {
    @Inject(method="sanitizeValue",at=@At("HEAD"),cancellable=true)
    private void bannerclaim$heroCeiling(double requested,CallbackInfoReturnable<Double> cir){
        if(!Double.isFinite(requested))return;
        String name=((RangedAttribute)(Object)this).getDescriptionId();
        if((name.endsWith("max_health")&&requested>1024)||(name.endsWith("attack_damage")&&requested>2048))
            cir.setReturnValue(Math.min(1048576,requested));
    }
}
