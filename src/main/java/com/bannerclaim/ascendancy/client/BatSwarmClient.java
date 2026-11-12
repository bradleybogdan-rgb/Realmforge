package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.BatFlightPhysics;
import com.bannerclaim.ascendancy.ability.BatSlamPhysics;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import com.bannerclaim.ascendancy.network.BatDiveBurstPayload;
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
    private record Scatter(Vec3 origin,long born) {}
    private static final Map<Integer,View> ACTIVE=new HashMap<>();
    private static final Map<Integer,Scatter> SCATTERS=new HashMap<>();
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/vampire_bat_swarm.png");
    private static boolean predicted;
    private static long localSlamStarted=-1;
    private static boolean localSlamSpent;
    private BatSwarmClient() { }

    public static void receive(BatFormStatePayload packet){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        long now=mc.level.getGameTime();
        if(!packet.active()) {
            ACTIVE.remove(packet.playerId());
            if(mc.player!=null&&mc.player.getId()==packet.playerId()){localSlamStarted=-1;localSlamSpent=false;}
        }
        else ACTIVE.compute(packet.playerId(),(key,prior)->new View(
                prior==null?now:prior.started(),now+50));
    }

    /** Only an approved server packet can spawn the one-shot impact scatter. */
    public static void receive(BatDiveBurstPayload packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||!Double.isFinite(packet.x())||!Double.isFinite(packet.y())
                ||!Double.isFinite(packet.z()))return;
        SCATTERS.put(packet.playerId(),new Scatter(
                new Vec3(packet.x(),packet.y(),packet.z()),mc.level.getGameTime()));
    }
    private static boolean active(int id){
        Minecraft mc=Minecraft.getInstance();
        View view=ACTIVE.get(id);
        return view!=null && mc.level!=null && mc.level.getGameTime()<=view.until();
    }

    /** Called by the existing Ascendancy client tick; input is repeated for packet loss. */
    public static void tick(Minecraft mc){
        if(mc.level==null||mc.player==null){
            ACTIVE.clear();SCATTERS.clear();predicted=false;localSlamStarted=-1;localSlamSpent=false;return;
        }
        long now=mc.level.getGameTime();
        ACTIVE.entrySet().removeIf(entry->entry.getValue().until()<now);
        SCATTERS.entrySet().removeIf(entry->entry.getValue().born()+26<now);
        boolean flying=active(mc.player.getId())&&ClientProgress.owns("bat_form");
        if(!flying){
            // The server restores original no-gravity state through entity data.
            // Never overwrite it locally after the flight-end packet arrives.
            predicted=false;localSlamStarted=-1;localSlamSpent=false;
            return;
        }
        predicted=true;
        mc.player.setNoGravity(true);
        int forward=mc.screen==null?(mc.options.keyUp.isDown()?1:0)-(mc.options.keyDown.isDown()?1:0):0;
        int strafe=mc.screen==null?(mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0):0;
        int climb=mc.screen==null?(mc.options.keyJump.isDown()?1:0)-(mc.options.keyShift.isDown()?1:0):0;
        Vec3 old=mc.player.getDeltaMovement();
        View view=ACTIVE.get(mc.player.getId());
        if(ClientProgress.owns("mod_bat_form__night_dive")&&climb<0&&view!=null
                &&now-view.started()>3&&!mc.player.onGround()
                &&!localSlamSpent) {
            localSlamStarted=now;
            localSlamSpent=true;
        }
        int rank=VampireAugments.level(ClientProgress.unlockedSet(),"bat_form","duration");
        int elapsed=localSlamStarted<0?0:(int)(now-localSlamStarted);
        if(localSlamStarted>=0&&(elapsed>=BatSlamPhysics.boostTicks(rank)
                ||mc.player.horizontalCollision||mc.player.verticalCollision||mc.player.onGround()))
            localSlamStarted=-1;
        double[] next=localSlamStarted>=0
                ?BatSlamPhysics.step(old.x,old.y,old.z,
                        mc.player.getYRot(),mc.player.getXRot(),elapsed,
                        BatArtsClient.carryCount(mc.player.getId()),climb<0,
                        VampireAugments.level(ClientProgress.unlockedSet(),"bat_form","control"))
                :BatFlightPhysics.step(old.x,old.y,old.z,
                        forward,strafe,climb,mc.player.getYRot());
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
        if(mc.level==null||(ACTIVE.isEmpty()&&SCATTERS.isEmpty()))return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double t=(mc.level.getGameTime()+partial)*.20;
        Vec3 camera=event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        RenderType layer=RenderType.entityTranslucent(ATLAS);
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
            Vec3 travel=player.getDeltaMovement();
            double speed=travel.length();
            // During the Slam, bats stretch into a comet-like flock behind their master.
            double tail=Math.min(2.25,Math.max(0,speed-.38)*1.4);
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
                PoseStack pose=event.getPoseStack();
                pose.pushPose();
                double drag=(i%5)*.22*tail;
                pose.translate(x+dx-travel.x*drag-camera.x,
                        y+dy-travel.y*drag-camera.y,
                        z+dz-travel.z*drag-camera.z);
                pose.mulPose(event.getCamera().rotation());
                quad(out,pose,size,frame,246);
                pose.popPose();
                drew=true;
            }
        }
        // A grounded Night Dive scatters the same painted vampire bats
        // in a spherical burst for ~1.3 seconds, then fades them completely.
        for(var burst:SCATTERS.entrySet()) {
            Scatter scatter=burst.getValue();
            double age=mc.level.getGameTime()+partial-scatter.born();
            if(age<0||age>25||scatter.origin().distanceToSqr(camera)>72*72)continue;
            double travel=.14+age*.21;
            int alpha=Math.max(0,(int)(248*(1-age/25)));
            for(int i=0;i<20;i++) {
                double angle=i*2.399963229728653;
                double vertical=Math.sin(i*1.754)*.64;
                double horizontal=Math.sqrt(1-vertical*vertical);
                double dx=Math.cos(angle)*travel*horizontal;
                double dz=Math.sin(angle)*travel*horizontal;
                double dy=vertical*travel+.10;
                PoseStack pose=event.getPoseStack();
                pose.pushPose();
                pose.translate(scatter.origin().x+dx-camera.x,
                        scatter.origin().y+dy-camera.y,
                        scatter.origin().z+dz-camera.z);
                pose.mulPose(event.getCamera().rotation());
                float size=.23f+.035f*(i%4);
                int frame=((int)Math.floor(t*12+i*1.35))&3;
                quad(out,pose,size,frame,alpha);
                pose.popPose();
                drew=true;
            }
        }
        if(drew)buffers.endBatch(layer);
    }
    /** White vertex tint preserves the exact per-pixel crimson and charcoal palette. */
    private static void quad(VertexConsumer out,PoseStack pose,float size,int frame,int alpha){
        float u0=frame*.25f,u1=u0+.25f;
        var mat=pose.last().pose();
        int light=0x00F000F0;
        out.addVertex(mat,-size,-size,0).setColor(255,255,255,alpha)
                .setUv(u0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(mat,size,-size,0).setColor(255,255,255,alpha)
                .setUv(u1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(mat,size,size,0).setColor(255,255,255,alpha)
                .setUv(u1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(mat,-size,size,0).setColor(255,255,255,alpha)
                .setUv(u0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
    }
}
