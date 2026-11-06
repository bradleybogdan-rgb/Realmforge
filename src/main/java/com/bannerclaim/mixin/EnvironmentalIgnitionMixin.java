package com.bannerclaim.mixin;
import com.bannerclaim.EnvironmentalResponsibility;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(Entity.class)
public abstract class EnvironmentalIgnitionMixin {
    @WrapMethod(method="igniteForSeconds")
    private void responsibility$ignite(float seconds,Operation<Void> original){original.call(seconds);if(((Entity)(Object)this).isOnFire())EnvironmentalResponsibility.recordIgnition((Entity)(Object)this,seconds);}
}
