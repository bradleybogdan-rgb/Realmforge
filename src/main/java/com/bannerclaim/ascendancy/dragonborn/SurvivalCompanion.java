package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

final class SurvivalCompanion extends DragonCompanion implements GeoEntity {
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK=RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation FLY=RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation CHARGE=RawAnimation.begin().thenPlay("spell_charge");
    private static final RawAnimation SUPPORT=RawAnimation.begin().thenPlay("cast_mass_buff");
    private static final RawAnimation SPIN=RawAnimation.begin().thenPlay("fly_spin");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);

    SurvivalCompanion(EntityType<? extends DragonCompanion> type,Level level) { super(type,level); }
    static DragonCompanion create(EntityType<DragonCompanion> type,Level level) { return new SurvivalCompanion(type,level); }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"locomotion",5,
                state->state.setAndContinue(flyingOnOrder()?(combatAnimation()==4?SPIN:FLY):switch(combatAnimation()){
                    case 1 -> CHARGE;
                    case 3 -> SUPPORT;
                    default -> state.isMoving()?WALK:IDLE;
                })));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
