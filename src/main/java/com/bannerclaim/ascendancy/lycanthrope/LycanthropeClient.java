package com.bannerclaim.ascendancy.lycanthrope;

import com.bannerclaim.ascendancy.client.ClientProgress;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Articulated beast rigs. The player remains the authoritative entity in every form. */
@EventBusSubscriber(modid="bannerclaim",value=Dist.CLIENT)
public final class LycanthropeClient {
    private static final ResourceLocation FUR=ResourceLocation.fromNamespaceAndPath(
            "bannerclaim","textures/entity/lycanthrope_fur.png");
    private static final RenderType BODY=RenderType.entityCutoutNoCull(FUR);
    private static final int[] COATS={0xA19B83,0xDBE9EC,0xB07454,0x626576};
    private static final Map<Integer,View> FORMS=new HashMap<>();
    private record View(LycanthropeVisual state,long seen,long change) {}
    private static net.minecraft.client.multiplayer.ClientLevel level;

    public static void receive(LycanthropeVisual packet){
        var mc=Minecraft.getInstance();
        if(level!=mc.level){FORMS.clear();level=mc.level;}
        if(level==null||packet.form()<0||packet.form()>3||packet.mode()<0||packet.mode()>4
                ||packet.coat()<0||packet.coat()>3||packet.stamina()<0||packet.stamina()>100
                ||packet.moon()<0||packet.moon()>7)return;
        long now=level.getGameTime();
        if(packet.form()==0&&(mc.player==null||packet.entityId()!=mc.player.getId())){
            FORMS.remove(packet.entityId());
            return;
        }
        var prior=FORMS.get(packet.entityId());
        long change=prior!=null&&prior.state().form()==packet.form()&&prior.state().mode()==packet.mode()?prior.change():now;
        if(FORMS.size()>64)FORMS.entrySet().removeIf(e->e.getValue().seen()+65<now||level.getEntity(e.getKey())==null);
        FORMS.put(packet.entityId(),new View(packet,now,change));
    }

    private static View find(int id){
        var mc=Minecraft.getInstance();
        if(level==null||mc.level!=level)return null;
        View view=FORMS.get(id);
        return view!=null&&level.getGameTime()-view.seen()<=65?view:null;
    }

    @SubscribeEvent public static void renderBeast(RenderPlayerEvent.Pre event){
        var player=event.getEntity();
        View view=find(player.getId());
        if(view==null||view.state().form()==0||view.state().mode()==3||player.isSpectator())return;
        event.setCanceled(true);
        var state=view.state();
        var pose=event.getPoseStack();
        var out=event.getMultiBufferSource().getBuffer(BODY);
        float partial=event.getPartialTick();
        float phase=player.walkAnimation.position(partial)*(state.form()==2?.56f:1.18f);
        float gait=Math.min(1,player.walkAnimation.speed(partial)*2.1f);
        double clock=level.getGameTime()+partial;
        double elapsed=clock-view.change();
        float swell=(float)(.72+.28*Math.clamp(elapsed/9,0,1));
        if(state.mode()==1)swell*=1.15f;
        float yaw=Mth.rotLerp(partial,player.yBodyRotO,player.yBodyRot);
        float headYaw=Mth.wrapDegrees(Mth.rotLerp(partial,player.yHeadRotO,player.yHeadRot)-yaw);
        float swing=player.getAttackAnim(partial);
        int coat=COATS[state.coat()];
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180-yaw));
        pose.scale(swell,swell,swell);
        pose.translate(0,Math.cos(phase*2)*gait*.034+Math.sin(clock*.15)*.018,0);
        switch(state.form()){
            case 1 -> canine(pose,out,event.getPackedLight(),coat,phase,gait,clock,headYaw,player.getXRot(),swing,state.mode()==2,player.isCrouching());
            case 2 -> bear(pose,out,event.getPackedLight(),coat,phase,gait,clock,headYaw,player.getXRot(),swing,state.mode()==2,player.isCrouching());
            case 3 -> lynx(pose,out,event.getPackedLight(),coat,phase,gait,clock,headYaw,player.getXRot(),swing,state.mode()==2,player.isCrouching());
        }
        pose.popPose();
    }

    private static void canine(PoseStack p,VertexConsumer o,int l,int c,float stride,float gait,double time,float yaw,float pitch,float attack,boolean hybrid,boolean crouch){
        float y=crouch?.64f:.79f;
        if(hybrid&&!crouch&&gait<.32f)y=1.01f;
        box(p,o,l,c,0,y,.03,.63f,.48f,1.19f,0);
        box(p,o,l,tint(c,.72),0,y+.16f,-.38,.73f,.62f,.51f,0);
        box(p,o,l,tint(c,.82),0,y-.11,.43,.59f,.43f,.40f,0);
        limbs(p,o,l,c,.25f,.41f,y-.15f,.58f,.16f,stride,gait,attack);
        head(p,o,l,c,0,y+.36f,-.77,yaw,pitch,.43f,.41f,.43f,attack,false,false);
        tail(p,o,l,c,y+.04f,.64f,.53f,Math.sin(time*.29)*.28);
        if(hybrid&&!crouch&&gait<.32f){
            leg(p,o,l,c,.38f,y+.13f,-.54f,.38f,.17f,-.55f,attack);
            leg(p,o,l,c,-.38f,y+.13f,-.54f,.38f,.17f,.55f,0);
        }
    }

    private static void bear(PoseStack p,VertexConsumer o,int l,int c,float stride,float gait,double time,float yaw,float pitch,float attack,boolean hybrid,boolean crouch){
        float y=crouch?.86f:1.04f;
        box(p,o,l,c,0,y,.13,1.06f,.82f,1.52f,0);
        box(p,o,l,tint(c,.84),0,y+.19f,-.35,1.20f,1.02f,.82f,0);
        limbs(p,o,l,c,.40f,.52f,y-.21f,.67f,.31f,stride,gait,attack);
        head(p,o,l,c,0,y+.30f,-.89,yaw*.65f,pitch*.75f,.69f,.54f,.59f,attack,true,hybrid);
        box(p,o,l,tint(c,.74),0,y+.08f,.92,.22f,.22f,.19f,0);
        if(hybrid){
            for(int side:new int[]{-1,1}){
                p.pushPose();
                p.translate(side*.56,y+.27,-.18);
                p.mulPose(Axis.ZP.rotationDegrees(side*(crouch?15:40)+(float)Math.sin(time*.21)*4));
                for(int i=0;i<4;i++)box(p,o,l,tint(c,.92+i*.09),side*(.19+i*.13),-.10+i*.02,.14+i*.1,.35f,.10f,.58f-i*.05f,1);
                p.popPose();
            }
        }
    }

    private static void lynx(PoseStack p,VertexConsumer o,int l,int c,float stride,float gait,double time,float yaw,float pitch,float attack,boolean hybrid,boolean crouch){
        float y=crouch?.56f:.76f;
        box(p,o,l,c,0,y,.06,.49f,.39f,1.04f,2);
        box(p,o,l,tint(c,.88),0,y+.06f,-.35,.54f,.47f,.48f,2);
        limbs(p,o,l,c,.205f,.37f,y-.12f,.52f,.14f,stride+1,gait,attack);
        head(p,o,l,c,0,y+.28f,-.64,yaw,pitch,.47f,.40f,.38f,attack,false,hybrid);
        for(int side:new int[]{-1,1}){
            box(p,o,l,tint(c,.47),side*.145,y+.70f,-.67,.06f,.20f,.055f,0);
            box(p,o,l,tint(c,1.2),side*.22,y+.17f,-.68,.15f,.14f,.25f,1);
        }
        tail(p,o,l,c,y+.10f,.57f,.24f,Math.sin(time*.37)*.40);
    }

    private static void head(PoseStack p,VertexConsumer o,int l,int c,double x,double y,double z,float yaw,float pitch,
                             float width,float height,float depth,float attack,boolean bear,boolean beak){
        p.pushPose();p.translate(x,y,z);
        p.mulPose(Axis.YP.rotationDegrees(-yaw*.66f));p.mulPose(Axis.XP.rotationDegrees(pitch*.50f));
        box(p,o,l,c,0,0,0,width,height,depth,0);
        float muzzle=width*(bear?.57f:.60f);
        box(p,o,l,tint(c,1.19),0,-height*.20,-depth*.57,muzzle,height*.46f,depth*.51f,1);
        box(p,o,l,0x2D3441,0,-height*.12,-depth*.83,muzzle*.63f,.072f,.052f,1);
        if(beak&&bear){
            box(p,o,l,0xD3AA70,0,-height*.21,-depth*.85,muzzle*.80f,.12f,.18f,1);
            box(p,o,l,0x9C7449,0,-height*.32,-depth*.9,muzzle*.47f,.11f,.10f,1);
        }
        for(int side:new int[]{-1,1}){
            float ear=width*(bear?.31f:.22f);
            box(p,o,l,tint(c,.65),side*width*.36,height*.58,depth*.10,ear,bear?.14f:.23f,ear,0);
            box(p,o,l,0xD4B769,side*width*.31,height*.09,-depth*.51,.074f,.049f,.024f,1);
            box(p,o,l,0x283039,side*width*.31,height*.09,-depth*.54,.022f,.047f,.016f,1);
        }
        p.pushPose();
        p.translate(0,-height*.25,-depth*.32);
        p.mulPose(Axis.XP.rotationDegrees((float)Math.sin(attack*Math.PI)*29));
        box(p,o,l,tint(c,.70),0,-height*.13,-depth*.29,muzzle*.84f,.09f,depth*.48f,1);
        p.popPose();p.popPose();
    }

    private static void limbs(PoseStack p,VertexConsumer o,int l,int c,float x,float z,float y,float height,float width,float phase,float gait,float attack){
        for(int side:new int[]{-1,1})for(int row:new int[]{-1,1}){
            float angle=(float)Math.sin(phase+(side==row?0:Math.PI))*gait*.72f;
            leg(p,o,l,c,side*x,y,row*z,height,width,angle,row==-1&&side==1?attack:0);
        }
    }
    private static void leg(PoseStack p,VertexConsumer o,int l,int c,float x,float y,float z,float height,float width,float angle,float attack){
        p.pushPose();p.translate(x,y,z);
        float swipe=(float)Math.sin(attack*Math.PI);
        p.mulPose(Axis.XP.rotation(angle-swipe*1.13f));
        box(p,o,l,c,0,-height*.23,0,width,height*.53f,width*1.08f,0);
        p.translate(0,-height*.47,.012);
        p.mulPose(Axis.XP.rotation(-angle*.65f+Math.abs(angle)*.45f));
        box(p,o,l,tint(c,.69),0,-height*.18,0,width*.80f,height*.37f,width*.81f,0);
        box(p,o,l,tint(c,.65),0,-height*.37,-width*.24,width*1.03f,height*.16f,width*1.49f,1);
        for(int i=-1;i<=1;i++)box(p,o,l,0xDDD6BF,i*width*.23,-height*.37,-width*.94,width*.12f,.031f,width*.34f,1);
        p.popPose();
    }
    private static void tail(PoseStack p,VertexConsumer o,int l,int c,float y,float z,float length,double wag){
        p.pushPose();p.translate(0,y,z);
        p.mulPose(Axis.YP.rotation((float)wag));p.mulPose(Axis.XP.rotation(.31f));
        box(p,o,l,c,0,0,length*.38,.17f,.16f,length,0);
        box(p,o,l,tint(c,.63),0,-.015,length*.91,.13f,.12f,length*.31f,0);
        p.popPose();
    }
    private static int tint(int color,double factor){
        int r=Math.min(255,(int)(((color>>16)&255)*factor));
        int g=Math.min(255,(int)(((color>>8)&255)*factor));
        int b=Math.min(255,(int)((color&255)*factor));
        return (r<<16)|(g<<8)|b;
    }
    private static void box(PoseStack p,VertexConsumer out,int light,int color,double x,double y,double z,
                            float w,float h,float d,int tile){
        float a=(float)x-w/2,b=(float)x+w/2,c=(float)y-h/2,e=(float)y+h/2,f=(float)z-d/2,g=(float)z+d/2;
        var matrix=p.last();
        face(matrix,out,light,tint(color,1.08),tile,0,1,0,a,e,g,b,e,g,b,e,f,a,e,f);
        face(matrix,out,light,tint(color,.64),tile,0,-1,0,a,c,f,b,c,f,b,c,g,a,c,g);
        face(matrix,out,light,tint(color,.91),tile,-1,0,0,a,c,g,a,e,g,a,e,f,a,c,f);
        face(matrix,out,light,tint(color,.91),tile,1,0,0,b,c,f,b,e,f,b,e,g,b,c,g);
        face(matrix,out,light,color,tile,0,0,-1,a,c,f,a,e,f,b,e,f,b,c,f);
        face(matrix,out,light,tint(color,.81),tile,0,0,1,b,c,g,b,e,g,a,e,g,a,c,g);
    }
    private static void face(PoseStack.Pose pose,VertexConsumer o,int light,int color,int tile,float nx,float ny,float nz,
                             float a,float b,float c,float d,float e,float f,float g,float h,float i,float j,float k,float l){
        float u0=(tile*32+.5f)/96,u1=(tile*32+31.5f)/96;
        vertex(pose,o,light,color,a,b,c,u0,.98f,nx,ny,nz);
        vertex(pose,o,light,color,d,e,f,u0,.02f,nx,ny,nz);
        vertex(pose,o,light,color,g,h,i,u1,.02f,nx,ny,nz);
        vertex(pose,o,light,color,j,k,l,u1,.98f,nx,ny,nz);
    }
    private static void vertex(PoseStack.Pose p,VertexConsumer o,int light,int color,float x,float y,float z,
                               float u,float v,float nx,float ny,float nz){
        o.addVertex(p.pose(),x,y,z).setColor((color>>16)&255,(color>>8)&255,color&255,255).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,nx,ny,nz);
    }

    @SubscribeEvent public static void claws(RenderHandEvent event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||!event.getItemStack().isEmpty())return;
        View view=find(mc.player.getId());
        if(view==null||view.state().form()==0)return;
        event.setCanceled(true);
        float side=event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND?1:-1;
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.translate(side*.44,-.53-event.getSwingProgress()*.12,-.59+event.getSwingProgress()*.17);
        pose.mulPose(Axis.XP.rotationDegrees(-26-event.getSwingProgress()*52));
        pose.mulPose(Axis.ZP.rotationDegrees(side*16));
        box(pose,event.getMultiBufferSource().getBuffer(BODY),event.getPackedLight(),COATS[view.state().coat()],
                0,0,0,.21f,.42f,.20f,0);
        for(int i=-1;i<=1;i++)box(pose,event.getMultiBufferSource().getBuffer(BODY),event.getPackedLight(),0xDDD6BF,
                i*.060,.24,-.08,.032f,.10f,.051f,1);
        pose.popPose();
    }

    private static void hud(GuiGraphics g){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.options.hideGui||mc.screen!=null||ClientProgress.snapshot()==null
                ||!"lycanthrope".equals(ClientProgress.snapshot().primary()))return;
        View view=find(mc.player.getId());
        if(view==null)return;
        var state=view.state();
        int x=g.guiWidth()/2-59,y=g.guiHeight()-53;
        String name=switch(state.form()){case 1->"WOLF";case 2->"BEAR";case 3->"LYNX";default->state.night()?"NIGHT":"DAYLIGHT";};
        String phase=LycanthropeRules.phase(state.moon()).title;
        g.fill(x-3,y-2,x+121,y+7,0xD1101B22);
        g.fill(x-2,y-1,x+120,y,0xFF779CA3);
        g.fill(x,y,x+118,y+5,0xFF263942);
        g.fill(x,y,x+118*state.stamina()/100,y+5,state.stamina()<25?0xFFDA975E:0xFF86C3BF);
        g.drawString(mc.font,name,x,y-11,0xFFD4EAEB,false);
        g.drawString(mc.font,phase,x+118-mc.font.width(phase),y-11,0xFFBEC7CE,false);
    }

    @EventBusSubscriber(modid="bannerclaim",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Gui {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent event){
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("bannerclaim","lycanthrope_breath"),(g,t)->hud(g));
        }
    }
    private LycanthropeClient(){}
}
