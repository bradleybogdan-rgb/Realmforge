package com.bannerclaim.mixin;
import com.bannerclaim.EnvironmentalResponsibility;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(Level.class)
public abstract class EnvironmentalBlockMixin {
    @WrapMethod(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean responsibility$change(BlockPos pos,BlockState state,int flags,int recursion,Operation<Boolean> original){
        Object token=EnvironmentalResponsibility.beforeBlock((Level)(Object)this,pos,state);
        boolean result=original.call(pos,state,flags,recursion);EnvironmentalResponsibility.afterBlock(token,result);return result;
    }
}
