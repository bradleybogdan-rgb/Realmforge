package com.bannerclaim.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import com.bannerclaim.ascendancy.dragonborn.DragonSurvivalCompanionScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.client.gui.screens.dragon_editor.DragonEditorScreen",remap=false)
abstract class DragonSurvivalEditorMixin {
    @Redirect(method="init",at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/common/capability/DragonStateProvider;getData(Lnet/minecraft/world/entity/player/Player;)Lby/dragonsurvivalteam/dragonsurvival/common/capability/DragonStateHandler;"))
    private DragonStateHandler realmforge$appearance(Player player) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Appearance screen) return screen.initial();
        return DragonStateProvider.getData(player);
    }
}
