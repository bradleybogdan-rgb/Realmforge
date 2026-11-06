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
@Mixin(Explosion.class)
public abstract class EnvironmentalExplosionMixin {
    @WrapMethod(method="explode")
    private void responsibility$explode( Operation<Void> original){
        EnvironmentalResponsibility.beginExplosion((Explosion)(Object)this);
        try{original.call();}finally{EnvironmentalResponsibility.end();}
    }
    @WrapMethod(method="finalizeExplosion")
    private void responsibility$finalizeExplosion(boolean particles, Operation<Void> original){
        EnvironmentalResponsibility.beginExplosion((Explosion)(Object)this);
        try{original.call(particles);}finally{EnvironmentalResponsibility.end();}
    }
}
