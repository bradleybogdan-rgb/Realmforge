package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Articulated wings, jaw, legs and tail shared by the companion and greater shapes. */
@EventBusSubscriber(modid = "bannerclaim", value = Dist.CLIENT)
public final class DragonVisuals {
    static void openCompanionMenu(DragonPackets.OpenMenu packet) {
        if (DragonSurvivalBridge.enabled()) DragonSurvivalCompanionScreens.open(packet);
    }
    @SubscribeEvent
    public static void blockSurvivalSelection(net.neoforged.neoforge.client.event.ScreenEvent.Opening event) {
        if (event.getNewScreen()!=null&&event.getNewScreen().getClass().getName().equals("by.dragonsurvivalteam.dragonsurvival.client.gui.screens.DragonAltarScreen"))
            event.setCanceled(true);
    }
    private record Design(int hide, int membrane, int accent, float length, float bulk, float span) {}
    private record Pose(DragonPackets.Visual state, long heard, long change) {}
    private static final Design[] DESIGNS = {
        new Design(0x766552, 0xAA7151, 0xF9C57D, 1, .85f, .8f),
        new Design(0x6B6F72, 0x5E5F66, 0xECB96E, 1.23f, 1.37f, .75f),
        new Design(0x59788F, 0x96BCC7, 0xE5EFF2, 1.18f, .73f, 1.55f),
        new Design(0x6B8247, 0x9FA96A, 0xF0B9A0, 1.08f, 1.05f, 1.2f),
        new Design(0x633932, 0xA55436, 0xFFBC64, .96f, 1.26f, .91f),
        new Design(0x53446D, 0x72658E, 0xC5B8FF, 1.42f, .86f, 1.32f)
    };
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("bannerclaim", "textures/entity/dragon_scales.png");
    private static final RenderType SURFACE = RenderType.entityCutoutNoCull(TEXTURE);
    private static final Map<Integer, Pose> PLAYERS = new HashMap<>();
    private static ClientLevel level;

    static void receive(DragonPackets.Visual packet) {
        var mc = Minecraft.getInstance();
        if (mc.level != level) { PLAYERS.clear(); level = mc.level; }
        if (level == null || packet.form() < 0 || packet.form() >= DESIGNS.length || packet.gesture() < 0 || packet.gesture() > 5) return;
        long time = level.getGameTime();
        Pose old = PLAYERS.get(packet.entity());
        long change = old != null && old.state.equals(packet) ? old.change : time;
        PLAYERS.entrySet().removeIf(e -> e.getValue().heard + 60 < time || level.getEntity(e.getKey()) == null);
        if (packet.form() == 0 && packet.gesture() == 0) PLAYERS.remove(packet.entity());
        else PLAYERS.put(packet.entity(), new Pose(packet, time, change));
        if ((old == null ? 0 : old.state.form()) != packet.form() && level.getEntity(packet.entity()) instanceof net.minecraft.client.player.AbstractClientPlayer p)
            p.refreshDimensions();
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.tickCount % 2 != 0) return;
        Pose pose = mc.level == level ? PLAYERS.get(mc.player.getId()) : null;
        if (!(mc.player.getVehicle() instanceof DragonCompanion) && (pose == null || pose.state.form() == 0)) return;
        int forward = mc.screen == null ? direction(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0;
        int sideways = mc.screen == null ? direction(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()) : 0;
        PacketDistributor.sendToServer(new DragonPackets.Ride((byte) forward, (byte) sideways, mc.options.keySprint.isDown(),
                mc.screen == null && mc.options.keyJump.isDown()));
    }

    @SubscribeEvent
    public static void resize(net.neoforged.neoforge.event.entity.EntityEvent.Size event) {
        if (level == null || !(event.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer p) || p.level() != level) return;
        Pose pose = PLAYERS.get(p.getId());
        if (pose != null && pose.state.form() > 0) event.setNewSize(DragonPowers.dimensions(pose.state.form()));
    }

    private static int direction(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (level == null || Minecraft.getInstance().level != level || player.isSpectator()) return;
        Pose pose = PLAYERS.get(player.getId());
        if (pose == null || level.getGameTime() - pose.heard > 60) return;
        float time = level.getGameTime() + event.getPartialTick();
        float elapsed = time - pose.change;
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot)));
        if (pose.state.form() != 0) {
            event.setCanceled(true);
            float swell = pose.state.gesture() == 4 ? Mth.lerp(Mth.clamp(elapsed / 14, 0, 1), .55f, 1.18f) : 1.18f;
            stack.scale(swell, swell, swell);
            dragon(stack, event.getMultiBufferSource().getBuffer(SURFACE), event.getPackedLight(), pose.state.form(),
                    time, player.walkAnimation.position(event.getPartialTick()), player.walkAnimation.speed(event.getPartialTick()),
                    player.getXRot(), !player.onGround(), pose.state.gesture() == 2);
        } else if (pose.state.gesture() == 1) {
            stack.translate(0, 1.18, .22);
            float extension = Mth.clamp(elapsed / 5, 0, 1);
            wings(stack, event.getMultiBufferSource().getBuffer(SURFACE), event.getPackedLight(), DESIGNS[0], time, extension);
        } else if (pose.state.gesture() == 3) {
            var out = event.getMultiBufferSource().getBuffer(SURFACE);
            for (int side : new int[]{-1, 1}) {
                stack.pushPose();
                stack.translate(side * .24, 1.31, .15);
                stack.mulPose(Axis.ZP.rotationDegrees(side * Mth.lerp(Mth.clamp(elapsed / 8, 0, 1), 35, 8)));
                for (int i = 0; i < 3; i++) box(stack, out, event.getPackedLight(), tint(0x9A6D53, 1 - i * .13f),
                        0, .13f - i * .11f, .08f - .01f * i, .20f, .12f, .081f);
                stack.popPose();
            }
        }
        stack.popPose();
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || level == null || mc.level != level || !event.getItemStack().isEmpty()) return;
        Pose pose = PLAYERS.get(mc.player.getId());
        if (pose == null || level.getGameTime() - pose.heard > 60 || pose.state.form() == 0 && pose.state.gesture() != 5) return;
        event.setCanceled(true);
        Design d = DESIGNS[pose.state.form()];
        boolean main = event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND;
        boolean rightHanded = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        float side = main == rightHanded ? 1 : -1;
        float swing = event.getSwingProgress();
        var stack = event.getPoseStack();
        var out = event.getMultiBufferSource().getBuffer(SURFACE);
        stack.pushPose();
        stack.translate(side * .42, -.50 - .14 * swing, -.65 + .22 * swing);
        stack.mulPose(Axis.XP.rotationDegrees(42 + 47 * swing));
        stack.mulPose(Axis.ZP.rotationDegrees(side * -15));
        box(stack,out,event.getPackedLight(),d.hide,0,0,0,.21f,.38f,.19f);
        box(stack,out,event.getPackedLight(),tint(d.hide,1.15f),0,.16f,-.04f,.24f,.16f,.21f);
        for (int i = -1; i <= 1; i++) box(stack,out,event.getPackedLight(),d.accent,i*.064f,.25f,-.095f,.033f,.13f,.054f);
        stack.popPose();
    }

    @EventBusSubscriber(modid = "bannerclaim", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(DragonEntities.COMPANION.get(), CompanionRenderer::new);
        }

        @SubscribeEvent
        public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) HatchlingRenderer::reload);
        }
    }

    private static final class CompanionRenderer extends EntityRenderer<DragonCompanion> {
        private final SurvivalDragonModel.Drawer survival;
        CompanionRenderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = 1.89f;
            survival=DragonSurvivalBridge.enabled()?SurvivalDragonModel.drawer(context):null;
        }
        @Override public ResourceLocation getTextureLocation(DragonCompanion dragon) { return TEXTURE; }
        @Override public void render(DragonCompanion companion, float yaw, float partial, PoseStack stack,
                                     MultiBufferSource buffers, int light) {
            stack.pushPose();
            stack.scale(3.0f, 3.0f, 3.0f);
            if (survival!=null&&survival.draw(companion,yaw,partial,stack,buffers,light)) {
                stack.popPose();
                return;
            }
            boolean growing = companion.stage() == 2 && (companion.hatchlingSignal() & 7) == DragonCompanion.FEED
                    && companion.hatchlingActionAge() < 36;
            if ((companion.stage() == 1 || growing) && HatchlingRenderer.draw(companion, stack, buffers, light, partial)) {
                super.render(companion, yaw, partial, stack, buffers, light);
                stack.popPose();
                return;
            }
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, companion.yBodyRotO, companion.yBodyRot)));
            var surface = buffers.getBuffer(SURFACE);
            if (companion.stage() == 0) {
                float pulse = .03f * Mth.sin((companion.tickCount + partial) * .16f);
                stack.mulPose(Axis.ZP.rotation(pulse));
                box(stack, surface, light, 0xA57857, 0,.28f,0,.46f,.43f,.43f);
                box(stack, surface, light, 0xC69D70, 0,.51f,0,.34f,.12f,.33f);
                box(stack, surface, light, 0x7D523F, 0,.1f,0,.34f,.19f,.34f);
                box(stack, surface, LightTexture.FULL_BRIGHT, 0xFFCA79, -.07f,.35f,-.218f,.025f,.15f,.013f);
            } else {
                float scale = companion.stage() == 1 ? .41f : companion.stage() == 2 ? .66f : .93f;
                stack.scale(scale, scale, scale);
                dragon(stack, surface, light, 0, companion.tickCount + partial, companion.walkAnimation.position(partial),
                        companion.walkAnimation.speed(partial), companion.getXRot(), !companion.onGround(), false);
            }
            stack.popPose();
            super.render(companion, yaw, partial, stack, buffers, light);
            stack.popPose();
        }
    }

    private static void dragon(PoseStack p, VertexConsumer out, int light, int form, float time, float stride,
                               float speed, float pitch, boolean open, boolean breath) {
        Design d = DESIGNS[form];
        float gait = Mth.clamp(speed * 2.2f, 0, 1);
        float y = 1.06f + .06f * Mth.cos(stride * 2) * gait + Mth.sin(time * .15f) * .018f;
        p.pushPose();
        p.scale(d.bulk, 1, d.length);
        box(p,out,light,d.hide,0,y,0,.83f,.68f,1.48f);
        box(p,out,light,tint(d.hide,.72f),0,y-.23f,-.21f,.65f,.25f,.99f);
        box(p,out,light,tint(d.hide,.88f),0,y+.12f,-.62f,.72f,.66f,.59f);
        for (int i = 0; i < 6; i++) {
            float crest = form == 1 ? .27f : form == 3 ? .23f + .07f * (i % 2) : .13f;
            box(p,out,light,i % 2 == 0 ? tint(d.hide,1.21f) : d.hide,0,y+.37f,.61f-i*.22f,
                    form == 1 ? .32f : .19f,crest,.16f);
        }
        for (int side : new int[]{-1, 1}) for (int leg : new int[]{-1, 1}) {
            p.pushPose();
            p.translate(side * .32, y - .17, leg * .52);
            p.mulPose(Axis.XP.rotation(open ? leg * -.52f : Mth.sin(stride + (side == leg ? 0 : Mth.PI)) * gait * .60f));
            box(p,out,light,d.hide,0,-.20f,0,.28f,.46f,.29f);
            p.translate(0,-.38,.05);
            p.mulPose(Axis.XP.rotation(open ? .83f : -.18f));
            box(p,out,light,tint(d.hide,.82f),0,-.16f,0,.21f,.44f,.24f);
            box(p,out,light,d.hide,0,-.34f,-.08f,.28f,.17f,.39f);
            for (int toe = -1; toe <= 1; toe++) box(p,out,light,d.accent,toe*.077f,-.36f,-.29f,.042f,.061f,.105f);
            p.popPose();
        }
        p.pushPose();
        p.translate(0,y+.26,-.87);
        p.mulPose(Axis.XP.rotationDegrees(pitch * .26f));
        box(p,out,light,d.hide,0,.08f,-.16f,.51f,.52f,.65f);
        box(p,out,light,tint(d.hide,1.17f),0,.08f,-.57f,.43f,.28f,.49f);
        p.pushPose();
        p.translate(0,-.09,-.24);
        p.mulPose(Axis.XP.rotationDegrees(breath ? 30 : 4 + Mth.sin(time * .19f) * 3));
        box(p,out,light,tint(d.hide,.75f),0,-.05f,-.29f,.42f,.125f,.52f);
        p.popPose();
        for (int side : new int[]{-1, 1}) {
            box(p,out,LightTexture.FULL_BRIGHT,d.accent,side*.23f,.145f,-.397f,.075f,.062f,.12f);
            p.pushPose();
            p.translate(side*.20,.31,.02);
            p.mulPose(Axis.ZP.rotationDegrees(-side * (form == 3 ? 43 : 22)));
            p.mulPose(Axis.XP.rotationDegrees(35));
            box(p,out,light,d.accent,0,.12f,0,.09f,form == 4 ? .38f : .27f,.10f);
            p.popPose();
        }
        p.popPose();
        p.pushPose();
        p.translate(0,y+.01,.68);
        for (int i = 0; i < 5; i++) {
            float width = .33f - .052f * i;
            p.mulPose(Axis.YP.rotation(Mth.sin(time * .17f - i * .77f) * .15f));
            p.mulPose(Axis.XP.rotation(i < 2 ? -.08f : .17f));
            box(p,out,light,tint(d.hide,1-i*.075f),0,0,.18f,width,width,.49f);
            p.translate(0,0,.37);
        }
        p.popPose();
        p.translate(0,y+.23,-.35);
        wings(p,out,light,d,time,open ? 1 : .12f);
        p.popPose();
    }

    private static void wings(PoseStack p, VertexConsumer out, int light, Design d, float time, float extension) {
        for (int side : new int[]{-1, 1}) {
            p.pushPose();
            p.translate(side*.32,0,0);
            p.mulPose(Axis.YP.rotationDegrees(side * (1-extension)*58));
            p.mulPose(Axis.ZP.rotationDegrees(side*(16 + Mth.sin(time*.33f) * (5+18*extension))));
            float span = d.span * (1.15f + .68f * extension);
            box(p,out,light,d.hide,side*span*.28f,.02f,.045f,span*.66f,.105f,.11f);
            for (int i = 0; i < 3; i++) {
                float x = side * span * (.57f + .16f*i);
                float z = .12f + .48f*i;
                membrane(p,out,light,tint(d.membrane,1-.14f*i),side*span*.49f,.045f, .10f,
                        x,-.015f,z,side*span*(.31f+.08f*i),-.04f,z+.48f);
            }
            box(p,out,light,d.accent,side*span*.61f,.038f,.03f,.13f,.08f,.13f);
            p.popPose();
        }
    }

    private static void membrane(PoseStack p,VertexConsumer o,int light,int color,float x,float y,float z,float a,float b,float c,float d,float e,float f) {
        quad(p,o,light,color,0,1,0,x,y,z,a,b,c,d,e,f,d,e,f);
    }

    private static int tint(int c,float s) {
        return Math.min(255,(int)((c>>16&255)*s))<<16 | Math.min(255,(int)((c>>8&255)*s))<<8 | Math.min(255,(int)((c&255)*s));
    }

    private static void box(PoseStack p,VertexConsumer o,int l,int c,float x,float y,float z,float w,float h,float depth) {
        float a=x-w/2,b=x+w/2,f=y-h/2,g=y+h/2,j=z-depth/2,k=z+depth/2;
        quad(p,o,l,tint(c,1.08f),0,1,0,a,g,k,b,g,k,b,g,j,a,g,j);
        quad(p,o,l,tint(c,.68f),0,-1,0,a,f,j,b,f,j,b,f,k,a,f,k);
        quad(p,o,l,tint(c,.9f),-1,0,0,a,f,k,a,g,k,a,g,j,a,f,j);
        quad(p,o,l,tint(c,.9f),1,0,0,b,f,j,b,g,j,b,g,k,b,f,k);
        quad(p,o,l,c,0,0,-1,a,f,j,a,g,j,b,g,j,b,f,j);
        quad(p,o,l,tint(c,.81f),0,0,1,b,f,k,b,g,k,a,g,k,a,f,k);
    }

    private static void quad(PoseStack p,VertexConsumer o,int light,int color,float nx,float ny,float nz,
                             float a,float b,float c,float d,float e,float f,float g,float h,float i,float j,float k,float l) {
        var m = p.last();
        vertex(m,o,light,color,a,b,c,0,1,nx,ny,nz);
        vertex(m,o,light,color,d,e,f,0,0,nx,ny,nz);
        vertex(m,o,light,color,g,h,i,1,0,nx,ny,nz);
        vertex(m,o,light,color,j,k,l,1,1,nx,ny,nz);
    }

    private static void vertex(PoseStack.Pose p,VertexConsumer o,int light,int color,float x,float y,float z,
                               float u,float v,float nx,float ny,float nz) {
        o.addVertex(p.pose(),x,y,z).setColor(color>>16&255,color>>8&255,color&255,255).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,nx,ny,nz);
    }

    private DragonVisuals() {}
}
