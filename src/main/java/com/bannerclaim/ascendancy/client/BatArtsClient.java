package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.network.BatArtsVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * High-density painted bat billboards: a single four-frame 64px atlas, no
 * per-bat entity models. Each tame swarm is twelve animated bat sprites.
 * Veil renders 72 bats across 32x32 blocks with a rising, turbulent vortex.
 * All positions and lifetimes come from server packets; animation is local.
 */
@EventBusSubscriber(modid="bannerclaim",value=Dist.CLIENT)
public final class BatArtsClient {
    private record Group(Vec3 previous,Vec3 center,int pose,long updated,long until) {}
    private record Veil(Vec3 center,long started,long until) {}
    private record Carry(int count,long until) {}
    private static final Map<Long,Group> GROUPS=new HashMap<>();
    private static final Map<Integer,Veil> VEILS=new HashMap<>();
    private static final Map<Integer,Carry> CARRIES=new HashMap<>();
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/vampire_bat_swarm.png");
    private static long levelKey=Long.MIN_VALUE;
    private BatArtsClient(){}

    private static long key(int owner,int group) {
        return (((long)owner)<<8) | (group&255);
    }
    public static void receive(BatArtsVisualPayload payload) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||payload.kind()<1||payload.kind()>3
                ||payload.index()<0||payload.index()>5
                ||!Double.isFinite(payload.x())||!Double.isFinite(payload.y())
                ||!Double.isFinite(payload.z()))return;
        long now=mc.level.getGameTime();
        if(payload.kind()==1) {
            long key=key(payload.ownerId(),payload.index());
            if(payload.life()<=0)GROUPS.remove(key);
            else {
                Vec3 point=new Vec3(payload.x(),payload.y(),payload.z());
                Group prior=GROUPS.get(key);
                GROUPS.put(key,new Group(prior==null?point:prior.center(),point,
                        Math.min(2,Math.max(0,payload.flags())),now,
                        now+Math.min(30,payload.life())));
            }
        }else if(payload.kind()==2){
            if(payload.life()<=0)VEILS.remove(payload.ownerId());
            else {
                var old=VEILS.get(payload.ownerId());
                VEILS.put(payload.ownerId(),new Veil(new Vec3(payload.x(),payload.y(),payload.z()),
                        old==null?now:old.started(),now+Math.min(90,payload.life())));
            }
        }else if(payload.kind()==3){
            if(payload.life()<=0)CARRIES.remove(payload.ownerId());
            else CARRIES.put(payload.ownerId(),new Carry(Math.max(0,Math.min(3,payload.flags())),
                    now+Math.min(25,payload.life())));
        }
    }
    public static int carryCount(int id) {
        Minecraft mc=Minecraft.getInstance();
        Carry c=CARRIES.get(id);
        return c==null||mc.level==null||mc.level.getGameTime()>c.until()?0:c.count();
    }
    public static void tick(Minecraft mc) {
        if(mc.level==null||mc.player==null) {
            GROUPS.clear();VEILS.clear();CARRIES.clear();levelKey=Long.MIN_VALUE;return;
        }
        // Level object identity is not persistent across rejoining worlds.
        long now=mc.level.getGameTime();
        if(levelKey!=Long.MIN_VALUE&&now+80<levelKey) {
            GROUPS.clear();VEILS.clear();CARRIES.clear();
        }
        levelKey=now;
        GROUPS.entrySet().removeIf(e->e.getValue().until()<now);
        VEILS.entrySet().removeIf(e->e.getValue().until()<now);
        CARRIES.entrySet().removeIf(e->e.getValue().until()<now);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES
                ||event.getPoseStack()==null)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||(GROUPS.isEmpty()&&VEILS.isEmpty()))return;
        float part=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time=mc.level.getGameTime()+part;
        Vec3 camera=event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffer=mc.renderBuffers().bufferSource();
        VertexConsumer out=buffer.getBuffer(RenderType.entityTranslucent(ATLAS));
        boolean rendered=false;
        for(var entry:GROUPS.entrySet()) {
            Group group=entry.getValue();
            // Smooth packet updates into continuous flock flight.
            double interpolation=Math.max(0,Math.min(1,(time-group.updated())/5.0));
            Vec3 p=group.previous().lerp(group.center(),interpolation);
            if(p.distanceToSqr(camera)>88*88)continue;
            int pose=group.pose();
            int groupIndex=(int)(entry.getKey()&255);
            for(int i=0;i<12;i++) {
                double theta=i*2.399963229728653+time*(pose==2?.32:.21)+groupIndex*1.9;
                double radius=pose==1?.75:pose==2?.62:1.02;
                double dx,dy,dz;
                if(pose==1) {
                    // A dense rectangular flying wall of animated bats.
                    dx=(i%4-1.5)*.37+Math.sin(theta)*.12;
                    dy=(i/4-1)*.47+Math.cos(theta*1.2)*.15;
                    dz=Math.sin(theta)*.18;
                }else {
                    dx=Math.cos(theta)*radius;
                    dz=Math.sin(theta)*radius;
                    dy=Math.sin(theta*1.7)*.35+(i%3-1)*.17;
                }
                float size=.19f+.042f*(i%4);
                int frame=((int)Math.floor(time*.75+i*.72+groupIndex))&3;
                draw(out,event.getPoseStack(),event.getCamera().rotation(),
                        p.add(dx,dy,dz),camera,size,frame,245);
                rendered=true;
            }
        }
        for(Veil veil:VEILS.values()){
            if(veil.center().distanceToSqr(camera)>100*100)continue;
            double age=Math.max(0,time-veil.started());
            double opening=Math.min(1,age/19.0);
            for(int i=0;i<72;i++) {
                // Golden-angle volume fill avoids clumps and duplicates.
                double theta=i*2.399963229728653+time*(.052+.011*(i%4));
                double ring=(3.3+(i%11)*1.15)*opening;
                double x=Math.cos(theta)*ring;
                double z=Math.sin(theta)*ring;
                double y=1.0+(i%9)*.72+Math.sin(theta*2+time*.11)*.9;
                Vec3 world=veil.center().add(x,y,z);
                float size=.19f+.032f*(i%6);
                int frame=((int)Math.floor(time*.82+i*.67))&3;
                int alpha=(int)(228*Math.min(1,(veil.until()-time)/8.0));
                if(alpha<=0)continue;
                draw(out,event.getPoseStack(),event.getCamera().rotation(),
                        world,camera,size,frame,alpha);
                rendered=true;
            }
        }
        if(rendered)buffer.endBatch(RenderType.entityTranslucent(ATLAS));
    }
    private static void draw(VertexConsumer out,PoseStack pose,org.joml.Quaternionf rotation,
                             Vec3 location,Vec3 camera,float size,int frame,int alpha) {
        pose.pushPose();
        pose.translate(location.x-camera.x,location.y-camera.y,location.z-camera.z);
        pose.mulPose(rotation);
        var matrix=pose.last().pose();
        float u0=frame*.25f,u1=u0+.25f;
        int light=0x00F000F0;
        out.addVertex(matrix,-size,-size,0).setColor(255,255,255,alpha)
                .setUv(u0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(matrix,size,-size,0).setColor(255,255,255,alpha)
                .setUv(u1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(matrix,size,size,0).setColor(255,255,255,alpha)
                .setUv(u1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        out.addVertex(matrix,-size,size,0).setColor(255,255,255,alpha)
                .setUv(u0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(),0,0,1);
        pose.popPose();
    }
}
