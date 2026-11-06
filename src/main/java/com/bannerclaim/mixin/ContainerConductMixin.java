package com.bannerclaim.mixin;
import com.bannerclaim.TerritoryConduct;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerConductMixin {
    @Inject(method="clicked",at=@At("HEAD"))
    private void bannerclaim$beforeClick(int slot,int button,ClickType type,Player player,CallbackInfo ci){
        if(player instanceof ServerPlayer server)TerritoryConduct.beforeStorageClick(server,(AbstractContainerMenu)(Object)this);
    }
    @Inject(method="clicked",at=@At("RETURN"))
    private void bannerclaim$afterClick(int slot,int button,ClickType type,Player player,CallbackInfo ci){
        if(player instanceof ServerPlayer server)TerritoryConduct.afterStorageClick(server,(AbstractContainerMenu)(Object)this);
    }
}
