package com.bannerclaim;

import java.util.Set;
import java.util.UUID;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Highlight recruited vanilla selections without passing them into HYW's BaseCombatEntity-only rendering lists. */
@EventBusSubscriber(modid=BannerClaim.MODID, value=Dist.CLIENT)
public final class MobF4SelectionOutlines {
    private MobF4SelectionOutlines() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.options.hideGui)return;
        Set<UUID> ids=MobF4Client.selectedIds();
        if(ids.isEmpty())return;
        Camera camera=mc.gameRenderer.getMainCamera();
        Vec3 eye=camera.getPosition();
        PoseStack pose=event.getPoseStack();
        if(pose==null)return;
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        var lines=buffers.getBuffer(RenderType.lines());
        int drawn=0;
        for(Entity entity:mc.level.entitiesForRendering()) {
            if(!(entity instanceof Mob) || !ids.contains(entity.getUUID()) || !entity.isAlive())continue;
            if(entity.distanceToSqr(eye)>128*128)continue;
            pose.pushPose();
            pose.translate(-eye.x,-eye.y,-eye.z);
            LevelRenderer.renderLineBox(pose,lines,entity.getBoundingBox().inflate(0.16),0.18f,1.0f,0.35f,0.95f);
            BlockPos destination=MobF4Client.shownDestination(entity.getUUID());
            if(destination!=null){
                // HYW draws routes only for BaseCombatEntity. Show the same
                // green order indication for selected recruited vanilla mobs.
                Vec3 from=entity.position().add(0,entity.getBbHeight()*0.5,0);
                Vec3 to=destination.getCenter().add(0,0.2,0);
                lines.addVertex(pose.last().pose(),(float)from.x,(float)from.y,(float)from.z)
                    .setColor(46,255,85,220).setNormal(pose.last(),0,1,0);
                lines.addVertex(pose.last().pose(),(float)to.x,(float)to.y,(float)to.z)
                    .setColor(46,255,85,220).setNormal(pose.last(),0,1,0);
            }
            pose.popPose();
            drawn++;
            if(drawn>=40)break;
        }
        if(drawn>0)buffers.endBatch(RenderType.lines());
    }
}
