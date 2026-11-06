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
@Mixin(ServerPlayerGameMode.class)
public abstract class EnvironmentalUseMixin {
    @WrapMethod(method="useItemOn")
    private InteractionResult responsibility$useItemOn(ServerPlayer player,Level level,ItemStack stack,InteractionHand hand,BlockHitResult hit, Operation<InteractionResult> original){
        EnvironmentalResponsibility.begin(EnvironmentalResponsibility.actor(player),EnvironmentalResponsibility.Kind.ACTION);
        try{return original.call(player,level,stack,hand,hit);}finally{EnvironmentalResponsibility.end();}
    }
    @WrapMethod(method="useItem")
    private InteractionResult responsibility$useItem(ServerPlayer player,Level level,ItemStack stack,InteractionHand hand, Operation<InteractionResult> original){
        EnvironmentalResponsibility.begin(EnvironmentalResponsibility.actor(player),EnvironmentalResponsibility.Kind.ACTION);
        try{return original.call(player,level,stack,hand);}finally{EnvironmentalResponsibility.end();}
    }
}
