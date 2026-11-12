package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.network.VampireVfxPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * One 8-cell 64px pixel-art atlas covers all Vampire disciplines.
 * Billboard visuals follow real entities or the exact server-validated anchor
 * position. Timeouts prevent ghost decals on dimension changes or packet loss.
 * No extra entities, shaders, animated models or private particle render types.
 */
@EventBusSubscriber(modid="bannerclaim",value=Dist.CLIENT)
public final class VampireEffectsClient {
    private record View(int owner,int entity,int kind,Vec3 site,long began,long expires) {}
    // Key by target as well: blood drain and blood sigils may affect different mobs concurrently.
    private record Key(int owner,int entity,int kind) {}
    private static final Map<Key,View> ACTIVE=new HashMap<>();
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/vampire_vfx_atlas.png");
    private static final ResourceLocation TECHNIQUES=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/vampire_techniques.png");
    private static net.minecraft.world.level.Level previousLevel;
    private VampireEffectsClient(){}

    public static void receive(VampireVfxPayload packet) {
        Minecraft mc=Minecraft.getInstance();
        // A packet can arrive before the first render after joining a world.
        // Record the level now so that the first draw does not erase fresh effects.
        if(mc.level!=previousLevel){ACTIVE.clear();previousLevel=mc.level;}
        if(mc.level==null||packet.ownerId()<0||packet.kind()<0||packet.kind()>15
                ||packet.ticks()<0||packet.ticks()>200
                ||!Double.isFinite(packet.x())||!Double.isFinite(packet.y())
                ||!Double.isFinite(packet.z()))return;
        Key key=new Key(packet.ownerId(),packet.entityId(),packet.kind());
        if(packet.ticks()==0) {ACTIVE.remove(key);return;}
        long now=mc.level.getGameTime();
        View prior=ACTIVE.get(key);
        ACTIVE.put(key,new View(packet.ownerId(),packet.entityId(),packet.kind(),
                new Vec3(packet.x(),packet.y(),packet.z()),
                prior==null?now:prior.began(),now+packet.ticks()));
    }
    private static void clean(Minecraft mc) {
        if(mc.level!=previousLevel){ACTIVE.clear();previousLevel=mc.level;}
        if(mc.level!=null){
            long now=mc.level.getGameTime();
            ACTIVE.entrySet().removeIf(e->e.getValue().expires()<now);
        }
    }
    private static boolean mist(int playerId) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level!=previousLevel)return false;
        View v=ACTIVE.get(new Key(playerId,playerId,5));
        return v!=null&&v.expires()>=mc.level.getGameTime();
    }
    @SubscribeEvent public static void hideMistBody(RenderPlayerEvent.Pre event) {
        if(mist(event.getEntity().getId()))event.setCanceled(true);
    }
    @SubscribeEvent public static void hideMistHands(RenderHandEvent event) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null&&mist(mc.player.getId()))event.setCanceled(true);
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES
                ||event.getPoseStack()==null)return;
        Minecraft mc=Minecraft.getInstance();
        clean(mc);
        if(mc.level==null||ACTIVE.isEmpty())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera=event.getCamera().getPosition();
        double t=mc.level.getGameTime()+partial;
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        drawLayer(event,mc,buffers,RenderType.entityTranslucent(ATLAS),camera,t,partial,false);
        drawLayer(event,mc,buffers,RenderType.entityTranslucent(TECHNIQUES),camera,t,partial,true);
    }
    private static void drawLayer(RenderLevelStageEvent event,Minecraft mc,MultiBufferSource.BufferSource buffers,
                                  RenderType layer,Vec3 camera,double t,float partial,boolean techniques){
        VertexConsumer out=buffers.getBuffer(layer);
        boolean drew=false;
        for(View v:ACTIVE.values()) {
            if((v.kind()>=8)!=techniques)continue;
            Vec3 site=v.site();
            Entity tracked=v.entity()>=0?mc.level.getEntity(v.entity()):null;
            if(v.entity()>=0&&tracked==null)continue;
            if(tracked!=null)site=new Vec3(
                    tracked.xOld+(tracked.getX()-tracked.xOld)*partial,
                    tracked.yOld+(tracked.getY()-tracked.yOld)*partial,
                    tracked.zOld+(tracked.getZ()-tracked.zOld)*partial);
            if(site.distanceToSqr(camera)>68*68)continue;
            // The local 3-D mist should not fill the first-person camera view.
            if(v.kind()==5&&tracked==mc.player&&mc.options.getCameraType().isFirstPerson())continue;
            if(techniques){
                double lifetime=Math.max(1,v.expires()-v.began());
                double age=Math.max(0,Math.min(1,(t-v.began())/lifetime));
                float bloom=(float)(.30+.75*Math.sin(Math.PI*Math.min(1,age*.82+.13)));
                quad(event.getPoseStack(),out,event.getCamera().rotation(),
                        site.add(0,age*.44,0).subtract(camera),bloom,v.kind()-8,
                        (int)(235*Math.min(1,(1-age)*2.75)));
            }else if(v.kind()==5){ // layered vapor, not an invisible humanoid
                for(int i=0;i<6;i++){
                    double a=t*.09+i*2.399963,rad=.17+i*.085;
                    Vec3 p=site.add(Math.cos(a)*rad,.18+(i%3)*.45+Math.sin(t*.11+i)*.09,
                            Math.sin(a)*rad);
                    quad(event.getPoseStack(),out,event.getCamera().rotation(),p.subtract(camera),
                            .56f+.06f*(i%3),v.kind(),170);
                }
            }else {
                double height=v.kind()==4?.48:v.kind()==6?1.1:
                        tracked==null?1.0:tracked.getBbHeight()*.72+.35;
                Vec3 p=site.add(0,height+Math.sin(t*.13+v.kind())*.055,0);
                float size=v.kind()==6?.67f:v.kind()==2?.63f:.54f;
                // Ghost mask is faint; combat marks stay readable above mob heads.
                quad(event.getPoseStack(),out,event.getCamera().rotation(),p.subtract(camera),
                        size,v.kind(),v.kind()==6?192:235);
            }
            drew=true;
        }
        if(drew)buffers.endBatch(layer);
    }
    private static void quad(PoseStack stack,VertexConsumer out,
                             org.joml.Quaternionf orientation,Vec3 offset,
                             float size,int frame,int alpha){
        stack.pushPose();
        stack.translate(offset.x,offset.y,offset.z);
        stack.mulPose(orientation);
        var mat=stack.last().pose();
        float u0=frame/8.0f,u1=u0+.125f;
        out.addVertex(mat,-size,-size,0).setColor(255,255,255,alpha)
                .setUv(u0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0)
                .setNormal(stack.last(),0,0,1);
        out.addVertex(mat,size,-size,0).setColor(255,255,255,alpha)
                .setUv(u1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0)
                .setNormal(stack.last(),0,0,1);
        out.addVertex(mat,size,size,0).setColor(255,255,255,alpha)
                .setUv(u1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0)
                .setNormal(stack.last(),0,0,1);
        out.addVertex(mat,-size,size,0).setColor(255,255,255,alpha)
                .setUv(u0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0)
                .setNormal(stack.last(),0,0,1);
        stack.popPose();
    }
}
