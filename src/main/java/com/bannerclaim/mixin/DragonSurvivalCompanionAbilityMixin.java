package com.bannerclaim.mixin;

import com.bannerclaim.ascendancy.dragonborn.DragonSurvivalCompanionScreens;
import com.bannerclaim.ascendancy.dragonborn.DragonSurvivalBridge;
import by.dragonsurvivalteam.dragonsurvival.client.gui.screens.DragonAbilityScreen;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.AbilityButton",remap=false)
abstract class DragonSurvivalCompanionAbilityMixin {
    @Redirect(method="<init>(IILby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;Lby/dragonsurvivalteam/dragonsurvival/client/gui/screens/DragonAbilityScreen;FZ)V",
        at=@At(value="INVOKE",target="Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private boolean realmforge$rankControls(Predicate<Object> nativeNonManual,Object upgrade,int x,int y,
            DragonAbilityInstance ability,DragonAbilityScreen screen,float scale,boolean hotbar){
        if(screen instanceof DragonSurvivalCompanionScreens.Training) return !DragonSurvivalBridge.supported(ability.id());
        return nativeNonManual.test(upgrade);
    }
    @Inject(method={"onClick","onRelease"},at=@At("HEAD"),cancellable=true)
    private void realmforge$disablePlayerHotbar(double x,double y,CallbackInfo info) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training) info.cancel();
    }
}
