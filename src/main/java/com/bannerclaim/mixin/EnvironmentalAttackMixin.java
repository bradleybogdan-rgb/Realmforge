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
@Mixin(Player.class)
public abstract class EnvironmentalAttackMixin {
    @WrapMethod(method="attack")
    private void responsibility$attack(Entity target, Operation<Void> original){
        EnvironmentalResponsibility.begin(EnvironmentalResponsibility.actor((Entity)(Object)this),EnvironmentalResponsibility.Kind.ACTION);
        try{original.call(target);}finally{EnvironmentalResponsibility.end();}
    }
}
