package com.bannerclaim.mixin;

import com.bannerclaim.RegimentFriendlyCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Intercepts entity-on-entity repulsion only; block, fluid, and cliff
 * collision remain vanilla. All modded Mob subclasses participate. */
@Mixin(Entity.class)
public abstract class RegimentFriendlyPushMixin {
    @Inject(method="push(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true)
    private void bannerclaim$alliedRegimentPass(Entity other,CallbackInfo ci){
        Entity self=(Entity)(Object)this;
        if(self instanceof Mob a && other instanceof Mob b
            && RegimentFriendlyCollision.mayOverlap(a,b))ci.cancel();
    }
}
