package com.bannerclaim.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.LevelButton;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import com.bannerclaim.ascendancy.dragonborn.DragonSurvivalCompanionScreens;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.LevelButton",remap=false)
abstract class DragonSurvivalTrainingRankMixin {
    @Shadow @Final private DragonAbilityInstance ability;
    @Shadow @Final private LevelButton.Type type;

    @Inject(method="canModify",at=@At("HEAD"),cancellable=true)
    private void realmforge$canTrain(CallbackInfoReturnable<Boolean> result) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen)
            result.setReturnValue(screen.canChange(ability,type==LevelButton.Type.UPGRADE));
    }

    @Inject(method="getExperienceModification",at=@At("HEAD"),cancellable=true)
    private void realmforge$previewCost(CallbackInfoReturnable<Integer> result) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training)
            result.setReturnValue(type==LevelButton.Type.UPGRADE?-1:1);
    }

    @Inject(method="onPress",at=@At("HEAD"),cancellable=true)
    private void realmforge$train(CallbackInfo info) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen) {
            screen.change(ability,type==LevelButton.Type.UPGRADE);
            info.cancel();
        }
    }
}
