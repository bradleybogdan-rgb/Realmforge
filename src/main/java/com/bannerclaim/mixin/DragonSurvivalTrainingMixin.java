package com.bannerclaim.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.TabButton;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.util.ExperienceUtils;
import com.bannerclaim.ascendancy.dragonborn.DragonSurvivalCompanionScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.client.gui.screens.DragonAbilityScreen",remap=false)
abstract class DragonSurvivalTrainingMixin {
    @Redirect(method="init",at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/client/gui/widgets/buttons/TabButton;addTabButtonsToScreen(Lnet/minecraft/client/gui/screens/Screen;IILby/dragonsurvivalteam/dragonsurvival/client/gui/widgets/buttons/TabButton$TabButtonType;)V"))
    private void realmforge$playerTabs(Screen screen,int x,int y,TabButton.TabButtonType tab) {
        if(!(screen instanceof DragonSurvivalCompanionScreens.Training)) TabButton.addTabButtonsToScreen(screen,x,y,tab);
    }

    @Redirect(method="init",at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/registry/attachments/MagicData;getData(Lnet/minecraft/world/entity/player/Player;)Lby/dragonsurvivalteam/dragonsurvival/registry/attachments/MagicData;"))
    private MagicData realmforge$abilities(Player player) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen) return screen.magic();
        return MagicData.getData(player);
    }

    @Redirect(method="tick",at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/common/capability/DragonStateProvider;getData(Lnet/minecraft/world/entity/player/Player;)Lby/dragonsurvivalteam/dragonsurvival/common/capability/DragonStateHandler;"))
    private DragonStateHandler realmforge$species(Player player) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen) return screen.state();
        return DragonStateProvider.getData(player);
    }

    @Redirect(method="render",at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/util/ExperienceUtils;getTotalExperience(Lnet/minecraft/world/entity/player/Player;)I"))
    private int realmforge$experience(Player player) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen) return screen.points();
        return ExperienceUtils.getTotalExperience(player);
    }

    @Redirect(method="render",at=@At(value="FIELD",target="Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I"))
    private int realmforge$experienceLevel(LocalPlayer player) {
        if(Minecraft.getInstance().screen instanceof DragonSurvivalCompanionScreens.Training screen) return ExperienceUtils.getLevel(screen.points());
        return player.experienceLevel;
    }
}
