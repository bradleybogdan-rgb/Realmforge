package com.bannerclaim.mixin;
import com.bannerclaim.EnvironmentalResponsibility;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(LightningBolt.class)
public abstract class EnvironmentalLightningMixin {
    @WrapMethod(method="tick")
    private void responsibility$lightning(Operation<Void> original){EnvironmentalResponsibility.beginLightning((LightningBolt)(Object)this);try{original.call();}finally{EnvironmentalResponsibility.end();}}
}
