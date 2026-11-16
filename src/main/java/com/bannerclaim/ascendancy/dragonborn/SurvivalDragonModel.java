package com.bannerclaim.ascendancy.dragonborn;

import by.dragonsurvivalteam.dragonsurvival.common.codecs.StageResources;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.client.models.DragonModel;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.DragonEditorHandler;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.objects.SkinPreset;
import by.dragonsurvivalteam.dragonsurvival.client.util.FakeClientPlayer;
import by.dragonsurvivalteam.dragonsurvival.client.util.FakeClientPlayerUtils;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.DragonBody;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.animation.AnimationState;

final class SurvivalDragonModel extends GeoModel<SurvivalCompanion> {
    private record SkinPreview(String body, ResourceLocation stage, CompoundTag preset, FakeClientPlayer player) {}
    private final java.util.Map<SurvivalCompanion,SkinPreview> skins=new java.util.WeakHashMap<>();

    static Drawer drawer(EntityRendererProvider.Context context) {
        var renderer=new GeoEntityRenderer<>(context,new SurvivalDragonModel());
        return (dragon,yaw,partial,pose,buffers,light)->{
            if (!(dragon instanceof SurvivalCompanion entity) || dragon.stage()==0 || DragonSurvivalBridge.species(dragon)==null) return false;
            float scale=.39f+.61f*(float)Math.clamp((dragon.survivalGrowth()-10)/42,0,1);
            renderer.withScale(scale);
            renderer.render(entity,yaw,partial,pose,buffers,light);
            return true;
        };
    }

    interface Drawer {
        boolean draw(DragonCompanion dragon,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light);
    }

    private DragonBody body(SurvivalCompanion entity) { return DragonSurvivalBridge.body(entity).value(); }
    @Override public void setCustomAnimations(SurvivalCompanion dragon,long instance,AnimationState<SurvivalCompanion> state){
        super.setCustomAnimations(dragon,instance,state);
        float blend=dragon.breathPose(state.getPartialTick());
        getBone("MolangHandlerJaw").ifPresent(jaw->jaw.setRotX(-.52f*blend));
        getBone("HeadTurnHandlerHeadPitch").ifPresent(head->head.setRotX(
                (float)Math.clamp(-Math.asin(dragon.breathAim().y)*.68,-.7,.7)*blend));
    }
    @Override public ResourceLocation getModelResource(SurvivalCompanion entity) {
        return body(entity).model().withPrefix("geo/").withSuffix(".geo.json");
    }
    @Override public ResourceLocation getAnimationResource(SurvivalCompanion entity) {
        return body(entity).animation().withPrefix("animations/").withSuffix(".json");
    }
    @Override public ResourceLocation getTextureResource(SurvivalCompanion entity) {
        var species=DragonSurvivalBridge.species(entity);
        var stage=DragonStage.get(species.value().getStages(entity.registryAccess()),entity.survivalGrowth());
        var stageKey=stage.unwrapKey().orElseThrow();
        var fallback=StageResources.getDefaultSkin(species,stageKey,false);
        CompoundTag saved=entity.survivalSkin();
        if(saved.isEmpty()) {
            skins.remove(entity);
            return fallback;
        }
        var preview=skins.get(entity);
        if(preview==null || preview.preset()!=saved || !preview.body().equals(entity.survivalBody())
                || !preview.stage().equals(stageKey.location())) {
            var player=new FakeClientPlayer(FakeClientPlayerUtils.getNextIndex());
            player.setUUID(entity.getUUID());
            player.handler=skinState(entity);
            preview=new SkinPreview(entity.survivalBody(),stageKey.location(),saved,player);
            skins.put(entity,preview);
        }
        var state=preview.player().handler;
        if(state.getCurrentStageCustomization().defaultSkin) return fallback;
        var texture=DragonModel.dynamicTexture(preview.player(),state,false);
        if(state.needsSkinRecompilation() || !DragonEditorHandler.hasGeneratedSkinTexture(texture)) {
            DragonEditorHandler.generateSkinTextures(preview.player(),state);
            state.getSkinData().recompileSkin.put(stageKey,false);
        }
        if(!DragonEditorHandler.hasGeneratedSkinTexture(texture)) return fallback;
        DragonEditorHandler.markSkinTextureUsed(texture);
        return texture;
    }

    static DragonStateHandler skinState(DragonCompanion entity) {
        var species=DragonSurvivalBridge.species(entity);
        var body=DragonSurvivalBridge.body(entity);
        var state=new DragonStateHandler();
        state.setSpecies(null,species);
        state.setBody(null,body);
        state.setGrowth(null,entity.survivalGrowth());
        if(!entity.survivalSkin().isEmpty()) {
            var preset=new SkinPreset();
            preset.deserializeNBT(entity.registryAccess(),entity.survivalSkin(),species.key());
            if(body.value().model().equals(preset.getModel())) state.setCurrentSkinPreset(preset);
        }
        state.recompileCurrentSkin();
        return state;
    }
}
