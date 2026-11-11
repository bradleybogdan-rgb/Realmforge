package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.BatFlightPhysics;
import com.bannerclaim.ascendancy.network.BatFlightInputPayload;
import com.bannerclaim.ascendancy.network.BatFormStatePayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One atlas, fourteen billboard quads per transformed player, zero bat entities.
 * A short heartbeat prevents a stale disguise if the end packet is missed.
 */
@EventBusSubscriber(modid="bannerclaim",value=Dist.CLIENT)
public final class BatSwarmClient {
    private record View(long started,long until) {}
    private static final Map<Integer,View> ACTIVE=new HashMap<>();
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/vampire_bat_swarm.png");
    private static boolean predicted;
    private BatSwarmClient() { }

    public static void receive(BatFormStatePayload packet){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        long now=mc.level.getGameTime();
        if(!packet.active())ACTIVE.remove(packet.playerId());
        else ACTIVE.compute(packet.playerId(),(key,prior)->new View(
                prior==null?now:prior.started(),now+50));
    }

    private static boolean active(int id){
        Minecraft mc=Minecraft.getInstance();
        View view=ACTIVE.get(id);
        return view!=null && mc.level!=null && mc.level.getGameTime()<=view.until();
    }

    /** Called by the existing Ascendancy client tick; input is repeated for packet loss. */
    public static void tick(Minecraft mc){
        if(mc.level==null||mc.player==null){
            ACTIVE.clear();predicted=false;return;
        }
        long now=mc.level.getGameTime();
        ACTIVE.entrySet().removeIf(entry->entry.getValue().until()<now);
        boolean flying=active(mc.player.getId())&&ClientProgress.owns("bat_form");
        if(!flying){
            // The server restores original no-gravity state through entity data.
            // Never overwrite it locally after the flight-end packet arrives.
            predicted=false;
            return;
        }
        predicted=true;
        mc.player.setNoGravity(true);
        int forward=mc.screen==null?(mc.options.keyUp.isDown()?1:0)-(mc.options.keyDown.isDown()?1:0):0;
        int strafe=mc.screen==null?(mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0):0;
        int climb=mc.screen==null?(mc.options.keyJump.isDown()?1:0)-(mc.options.keyShift.isDown()?1:0):0;
        Vec3 old=mc.player.getDeltaMovement();
        double[] next=BatFlightPhysics.step(old.x,old.y,old.z,forward,strafe,climb,mc.player.getYRot());
        mc.player.setDeltaMovement(next[0],next[1],next[2]);
        mc.player.fallDistance=0;
        if(mc.player.tickCount%2==0)
            PacketDistributor.sendToServer(new BatFlightInputPayload((byte)forward,
                    (byte)strafe,(byte)climb,mc.player.getYRot()));
    }

    @SubscribeEvent public static void hidePlayer(RenderPlayerEvent.Pre event){
        if(active(event.getEntity().getId()))event.setCanceled(true);
    }

    @SubscribeEvent public static void hideFirstPersonHands(RenderHandEvent event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null&&active(mc.player.getId()))event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||event.getPoseStack()==null)
            return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||ACTIVE.isEmpty())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double t=(mc.level.getGameTime()+partial)*.20;
        Vec3 camera=event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        RenderType layer=RenderType.entityCutoutNoCull(ATLAS);
        VertexConsumer out=buffers.getBuffer(layer);
        boolean drew=false;
        for(var entry:ACTIVE.entrySet()){
            if(!active(entry.getKey())||!(mc.level.getEntity(entry.getKey()) instanceof Player player))
                continue;
            if(player==mc.player&&mc.options.getCameraType().isFirstPerson())continue;
            double x=player.xOld+(player.getX()-player.xOld)*partial;
            double y=player.yOld+(player.getY()-player.yOld)*partial+1.05;
            double z=player.zOld+(player.getZ()-player.zOld)*partial;
            double age=Math.max(0,(mc.level.getGameTime()+partial-entry.getValue().started())/20.0);
            double expand=1+.55*Math.max(0,1-age/.65);
            if(new Vec3(x,y,z).distanceToSqr(camera)>72*72)continue;
            for(int i=0;i<14;i++){
                double phase=i*2.399963229728653;
                double radius=(.32+.75*(i%5)/4.0)*expand;
                double angle=phase+t*(.75+(i%3)*.14);
                double dx=Math.cos(angle)*radius;
                double dz=Math.sin(angle)*radius;
                double dy=Math.sin(t*2.1+i*1.7)*.34+(i%4-1.5)*.18;
                float size=.20f+.055f*(i%4);
                int frame=((int)Math.floor(t*10+i*1.65))&3;
                float u0=frame*.25f,u1=u0+.25f;
                PoseStack pose=event.getPoseStack();
                pose.pushPose();
                pose.translate(x+dx-camera.x,y+dy-camera.y,z+dz-camera.z);
                pose.mulPose(event.getCamera().rotation());
                var mat=pose.last().pose();
                // Preserve the hand-painted crimson wing membranes, eyes, and charcoal body.\n                int red=255,green=255,blue=255;
                int light=0x00F000F0;
                out.addVertex(mat,-size,-size,0).setColor(red,green,blue,246)
                        .setUv(u0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose.last(),0,0,1);
                out.addVertex(mat,size,-size,0).setColor(red,green,blue,246)
                        .setUv(u1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose.last(),0,0,1);
                out.addVertex(mat,size,size,0).setColor(red,green,blue,246)
                        .setUv(u1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose.last(),0,0,1);
                out.addVertex(mat,-size,size,0).setColor(red,green,blue,246)
                        .setUv(u0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose.last(),0,0,1);
                pose.popPose();
                drew=true;
            }
        }
        if(drew)buffers.endBatch(layer);
    }
}
