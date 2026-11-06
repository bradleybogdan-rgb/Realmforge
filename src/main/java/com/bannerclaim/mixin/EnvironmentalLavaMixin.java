package com.bannerclaim.mixin;
import com.bannerclaim.EnvironmentalResponsibility;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(LavaFluid.class)
public abstract class EnvironmentalLavaMixin {
    @WrapMethod(method="randomTick")
    private void responsibility$randomTick(Level level,BlockPos pos,FluidState state,RandomSource random, Operation<Void> original){
        EnvironmentalResponsibility.beginFire(level,pos);
        try{original.call(level,pos,state,random);}finally{EnvironmentalResponsibility.end();}
    }
}
