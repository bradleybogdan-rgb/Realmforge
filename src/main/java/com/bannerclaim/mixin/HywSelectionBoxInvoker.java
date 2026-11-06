package com.bannerclaim.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse HYW's own 3D selection projection for recruited vanilla mobs. */
@Pseudo
@Mixin(targets="ydmsama.hundred_years_war.client.freecam.selection.SelectionHandler",remap=false)
public interface HywSelectionBoxInvoker {
    @Invoker(value="isEntityInSelectionBox",remap=false)
    boolean bannerclaim$isInSelectionBox(Entity entity,Minecraft minecraft);
}
