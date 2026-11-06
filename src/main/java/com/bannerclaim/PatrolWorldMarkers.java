package com.bannerclaim;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.PoseStack;

/** Client-only, non-entity world-space nameplates for patrols. */
@EventBusSubscriber(modid = BannerClaim.MODID, value = Dist.CLIENT)
public final class PatrolWorldMarkers {
    private static volatile List<PatrolSnapshot.Marker> markers = List.of();
    private PatrolWorldMarkers() { }
    public static void update(List<PatrolSnapshot.Marker> next) { markers = List.copyOf(next); }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition();
        String dimension = mc.level.dimension().location().toString();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (PatrolSnapshot.Marker marker : markers) {
            if (!dimension.equals(marker.dimension()) || marker.name().startsWith("BATTLE:")) continue;
            double x = marker.x() + 0.5, z = marker.z() + 0.5;
            double dx = x - eye.x, dz = z - eye.z;
            double distanceSq = dx * dx + dz * dz;
            if (distanceSq > 128 * 128 || distanceSq < 0.01) continue;
            // World map markers don't carry elevation. Sample terrain near the patrol center.
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, marker.x(), marker.z());
            pose.pushPose();
            pose.translate(x - eye.x, y + 4.0 - eye.y, z - eye.z);
            pose.mulPose(camera.rotation());
            pose.scale(-0.026f, -0.026f, 0.026f);
            String label = distanceSq > 96 * 96 ? "◆" : marker.name();
            int color = marker.color() & 0xFFFFFF;
            Component text = Component.literal("◆ " + label);
            float offset = -mc.font.width(text) / 2f;
            mc.font.drawInBatch(text, offset, 0, color, false, pose.last().pose(), buffers,
                    net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 0x66000000, 15728880);
            pose.popPose();
        }
        buffers.endBatch();
    }
}
