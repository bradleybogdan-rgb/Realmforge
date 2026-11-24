package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/** In-world, non-pausing wheel: player movement remains available while selecting. */
public final class UnifiedWheelClient {
    private UnifiedWheelClient() {}
    private static WheelModel profile;
    private static UUID profileId;
    private static boolean open, editing, pinned, tabWasDown, escWasDown;
    private static boolean wheelWasDown;
    private static List<IronSpellBridge.KnownSpell> cachedSpells=List.of();
    private static int page=0, hovered=-1;
    private static final int WHITE=0xFFEBDAD2, GOLD=0xFFE9C595, MUTED=0xFFAF9DA3, RED=0xFFEFA1AC;

    public static boolean replacesIron() { return IronSpellBridge.installed() && ensure() && profile.replaceIronWheel(); }
    public static boolean active() { return open; }
    /** The combat HUD highlights the currently equipped Vampire ability. */
    public static String selectedVampireAbility() {
        if(profile==null)return null;
        String selected=profile.selected();
        return selected!=null&&WheelModel.isClass(selected)
                ?selected.substring(6):null;
    }
    public static KeyMapping fallbackWheel() { return AscendancyClient.WHEEL; }
    public static KeyMapping fallbackCast() { return AscendancyClient.CAST; }

    private static boolean ensure() {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) return false;
        UUID id=mc.player.getUUID();
        if(!id.equals(profileId)) {
            profileId=id;profile=WheelProfileStore.load(id);page=0;open=false;editing=false;pinned=false;
        }
        if(!profile.seeded()) {
            ProgressSync progress=ClientProgress.snapshot();
            profile.initialize(progress!=null && "vampire".equals(progress.primary()),cachedSpells.stream().map(IronSpellBridge.KnownSpell::id).toList());
        }
        return true;
    }
    private static void save() { if(profileId!=null && profile!=null) WheelProfileStore.save(profileId,profile); }
    private static String primary() { ProgressSync p=ClientProgress.snapshot();return p==null?"":p.primary(); }
    private static Collection<String> unlocked() {ProgressSync p=ClientProgress.snapshot();return p==null?List.of():p.unlocked();}
    private static boolean allowed(String spec) {return WheelModel.unlocked(spec,primary(),unlocked());}
    private static void notice(String message) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null) mc.player.displayClientMessage(Component.literal(message),true);
    }
    /** Called from the optional Iron's Spells mixin instead of its original wheel open. */
    public static void openFromIron() {
        if(!replacesIron()) return;
        if(open) { finish(true); return; } // Native Iron's toggle-wheel key pressed twice.
        begin();
        if(!IronSpellBridge.isWheelHeld()) { pinned=true; } // Native toggle-wheel binding.
    }
    public static void begin() {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null || mc.screen!=null || !ensure()) return;
        if(open) return;
        cachedSpells=IronSpellBridge.spells();
        ProgressSync progress=ClientProgress.snapshot();
        profile.initialize(progress!=null && "vampire".equals(progress.primary()),cachedSpells.stream().map(IronSpellBridge.KnownSpell::id).toList());
        openedAt=System.nanoTime();paintedAt=0;displayedPage=-1;Arrays.fill(hoverLight,0);
        open=true; hovered=-1;tabWasDown=false;escWasDown=false;
        editing=ScreenKeys.shift();pinned=editing;wheelWasDown=true;
        mc.mouseHandler.releaseMouse();
    }
    private static void finish(boolean confirm) {
        if(!open) return;
        if(confirm && hovered>=0 && profile!=null) choose(page*WheelModel.PER_PAGE+hovered);
        open=false;editing=false;pinned=false;hovered=-1;
        Minecraft mc=Minecraft.getInstance();
        if(mc.screen==null) mc.mouseHandler.grabMouse();
    }
    private static void choose(int index) {
        String spec=profile.at(index);
        if(spec==null || "empty".equals(spec)) return;
        if(WheelModel.isClass(spec) && !allowed(spec)) {notice("Ascendancy power not unlocked: "+WheelModel.title(spec));return;}
        if(WheelModel.isSpell(spec) && !IronSpellBridge.select(spec.substring(6))) {notice("Spell not equipped: "+spec.substring(6));return;}
        profile.select(spec);save();
        notice("Selected: "+label(spec)+"  |  Cast: "+(IronSpellBridge.installed()?IronSpellBridge.castKeyName():fallbackCast().getTranslatedKeyMessage().getString()));
    }
    private static String label(String spec) {
        if(WheelModel.isClass(spec)) return WheelModel.title(spec);
        if(WheelModel.isSpell(spec)) {
            for(var sp:cachedSpells) if(sp.id().equals(spec.substring(6)))return sp.label();
            return spec.substring(6);
        }
        return "Empty";
    }
    private static void castVampire(String spec) {
        if(!WheelModel.isClass(spec)) return;
        if(!allowed(spec)){notice("Unlock "+WheelModel.title(spec)+" in your Calling first.");return;}
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null && mc.screen==null && !open)mc.player.connection.sendCommand("ascendancy cast "+spec.substring(6));
    }
    /** Injected at the beginning of Iron's normal input handler: consume only class casts. */
    public static void interceptIronCast() {
        if(!IronSpellBridge.installed() || !ensure() || !profile.replaceIronWheel() || !WheelModel.isClass(profile.selected())) return;
        if(IronSpellBridge.consumeCastPress()) castVampire(profile.selected());
    }
    /** Native Iron quick-cast keys now address the active unified-wheel page.
     * Real Iron spells still cast through Iron's server-validated QuickCastPacket. */
    public static void interceptIronQuickCasts() {
        if (!IronSpellBridge.installed() || !ensure() || !profile.replaceIronWheel()) return;
        for(int i=0; i<Math.min(WheelModel.PER_PAGE,IronSpellBridge.quickSlotCount()); i++) {
            if(!IronSpellBridge.consumeQuickPress(i))continue;
            // Wheel editing consumes quick presses rather than accidentally casting.
            if(open) continue;
            String spec=profile.at(page*WheelModel.PER_PAGE+i);
            if(WheelModel.isClass(spec))castVampire(spec);
            else if(WheelModel.isSpell(spec)) {
                if(!IronSpellBridge.quickCast(spec.substring(6)))notice("Spell no longer available: "+label(spec));
            } else notice("No ability equipped in quick slot "+(i+1));
        }
    }
    /** Only used without Iron's Spells. The native Iron cast binding is otherwise untouched. */
    public static void fallbackCastPressed() {
        if(!IronSpellBridge.installed() && ensure() && !open)castVampire(profile.selected());
    }
    public static void fallbackOpenPressed() {
        if(!IronSpellBridge.installed() && ensure())begin();
    }
    public static void tick() {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) {if(open)finish(false);profile=null;profileId=null;return;}
        if(!open) return;
        if(mc.screen!=null) {finish(false);return;}
        long window=mc.getWindow().getWindow();
        boolean tab=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_TAB)==GLFW.GLFW_PRESS;
        boolean esc=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_ESCAPE)==GLFW.GLFW_PRESS;
        if(tab && !tabWasDown){profile.switchLoadout();page=0;save();}
        if(esc && !escWasDown){finish(false);return;}
        tabWasDown=tab;escWasDown=esc;
        boolean held=IronSpellBridge.installed()?IronSpellBridge.isWheelHeld():fallbackWheel().isDown();
        if(!held && !pinned){finish(true);return;}
        if(pinned && held && !wheelWasDown) {finish(false);return;}
        wheelWasDown=held;
    }
    private static final class ScreenKeys {
        static boolean shift() {
            long window=Minecraft.getInstance().getWindow().getWindow();
            return GLFW.glfwGetKey(window,GLFW.GLFW_KEY_LEFT_SHIFT)==GLFW.GLFW_PRESS ||
                   GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_SHIFT)==GLFW.GLFW_PRESS;
        }
    }
    private static List<String> candidates() {
        List<String> all=new ArrayList<>();
        if("vampire".equals(primary())) for(String power:WheelModel.VAMPIRE_POWERS)if(allowed("class:"+power))all.add("class:"+power);
        if("lycanthrope".equals(primary())) for(String power:WheelModel.LYCANTHROPE_POWERS)if(allowed("class:"+power))all.add("class:"+power);
        if("lich".equals(primary())) for(String power:WheelModel.LICH_POWERS)if(allowed("class:"+power))all.add("class:"+power);
        if("dragonborn".equals(primary())) for(String power:WheelModel.DRAGON_POWERS)if(allowed("class:"+power))all.add("class:"+power);
        String riftStep = "class:" + PlaneswalkerCatalog.RIFT_STEP;
        if (allowed(riftStep)) all.add(riftStep);
        for(var spell:cachedSpells)all.add("spell:"+spell.id());
        return all;
    }
    /** Polar hit detection matches the radial centers instead of rectangular overlaps. */
    private static int hover(double x, double y, int w, int h, double scale) {
        double dx=(x-w/2)/scale,dy=(y-h/2)/scale;
        double radius=Math.hypot(dx,dy);
        if(radius<84 || radius>198) return -1;
        double theta=Math.atan2(dy,dx)+Math.PI/2;
        return Math.floorMod((int)Math.round(theta*4/Math.PI),8);
    }
    private static final ResourceLocation DIAL = wheelTexture("dial");
    private static final ResourceLocation SECTOR = wheelTexture("sector");
    private static final ResourceLocation GLINT = wheelTexture("glint");
    private static final int TEXTURE_SIZE = 1024;
    private static final float[] hoverLight = new float[WheelModel.PER_PAGE];
    private static long openedAt, paintedAt, changedAt;
    private static int displayedPage = -1;
    private static String displayedLoadout = "";

    private static ResourceLocation wheelTexture(String name) {
        return ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/ability_wheel/" + name + ".png");
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }

    private static int fade(int color, float alpha) {
        return (color & 0xFFFFFF) | (Math.round(clamp(alpha) * (color >>> 24)) << 24);
    }

    private static void layer(GuiGraphics g, ResourceLocation texture, float rotation, int tint, float opacity) {
        g.pose().pushPose();
        try {
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rotation));
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f,
                    (tint & 255) / 255f, clamp(opacity));
            g.blit(texture, -200, -200, 400, 400, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }

    private static ResourceLocation slotIcon(String spec) {
        if (WheelModel.isClass(spec)) {
            if (("class:" + PlaneswalkerCatalog.RIFT_STEP).equals(spec)) {
                return ResourceLocation.withDefaultNamespace("textures/item/ender_pearl.png");
            }
            return wheelTexture("icons/" + spec.substring(6));
        }
        if (WheelModel.isSpell(spec)) {
            for (var spell : cachedSpells) {
                if (spell.id().equals(spec.substring(6))) return spell.icon();
            }
        }
        return null;
    }

    private static void icon(GuiGraphics g, String spec, int x, int y, boolean ready, float opacity) {
        var texture = slotIcon(spec);
        if (texture == null) {
            int color = fade(0xFF9F8B86, opacity);
            g.fill(x-5,y-1,x+6,y+1,color);
            g.fill(x-1,y-5,x+1,y+6,color);
            return;
        }
        int pixels = WheelModel.isClass(spec) ? 128 : 24;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float light = ready ? 1 : .46f;
        RenderSystem.setShaderColor(light,light,light,opacity);
        try {
            g.blit(texture,x-17,y-17,34,34,0,0,pixels,pixels,pixels,pixels);
        } finally {
            RenderSystem.setShaderColor(1,1,1,1);
        }
    }

    private static void centeredLabel(GuiGraphics g, Minecraft mc, String name, int x, int y,
                                      int width, int color) {
        String ellipsis = "…";
        if (mc.font.width(name) > width) {
            name = mc.font.plainSubstrByWidth(name,width-mc.font.width(ellipsis)).stripTrailing()+ellipsis;
        }
        g.drawCenteredString(mc.font,name,x,y,color);
    }

    private static void details(GuiGraphics g, Minecraft mc, float opacity) {
        int index = hovered < 0 ? -1 : page*WheelModel.PER_PAGE+hovered;
        String spec = index < 0 ? profile.selected() : profile.at(index);
        boolean empty = spec == null || spec.isBlank() || spec.equals("empty");
        String kind = empty ? "UNASSIGNED" : WheelModel.isSpell(spec) ? "SPELL" : "CLASS ABILITY";
        boolean locked = !empty && !allowed(spec);
        String name = empty ? "Empty slot" : label(spec);
        String loadout = profile.activeLoadout().toUpperCase(Locale.ROOT);
        centeredLabel(g,mc,loadout+" LOADOUT",0,-40,134,fade(GOLD,opacity));
        centeredLabel(g,mc,name,0,-15,140,fade(WHITE,opacity));
        centeredLabel(g,mc,locked ? "LOCKED" : kind,0,4,132,fade(locked ? RED : MUTED,opacity));
        for (int i=0; i<WheelModel.PAGES; i++) {
            int x = (i-(WheelModel.PAGES-1)/2)*13;
            int color = fade(i==page ? GOLD : 0xFF68515B,opacity);
            g.fill(x-3,33,x+4,35,color);
        }
    }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!open || mc.player == null || mc.options.hideGui || mc.screen != null || profile == null) return;
        int width = g.guiWidth(), height = g.guiHeight();
        int cx = width/2, cy = height/2;
        long now = System.nanoTime();
        float progress = clamp((now-openedAt)/180_000_000f);
        float ease = 1-(1-progress)*(1-progress)*(1-progress);
        float dt = paintedAt == 0 ? 0 : Math.min(.06f,(now-paintedAt)/1_000_000_000f);
        paintedAt = now;
        if (displayedPage != page || !displayedLoadout.equals(profile.activeLoadout())) {
            displayedPage = page;
            displayedLoadout = profile.activeLoadout();
            changedAt = now;
        }
        float contentAlpha = ease * (.56f + .44f*clamp((now-changedAt)/140_000_000f));
        double scale = Math.min(1, Math.min((width-18)/436.0,(height-12)/484.0))*(.94+.06*ease);
        double mx = mc.mouseHandler.xpos()*width/mc.getWindow().getScreenWidth();
        double my = mc.mouseHandler.ypos()*height/mc.getWindow().getScreenHeight();
        hovered = hover(mx,my,width,height,scale);
        if (ease < .03f) return;
        g.fill(0,0,width,height,fade(0xB80B0911,ease));
        g.pose().pushPose();
        try {
            g.pose().translate(cx,cy,0);
            g.pose().scale((float)scale,(float)scale,1);
            layer(g,DIAL,0,0xFFFFFF,ease);
            layer(g,GLINT,((now-openedAt)/1_000_000_000f*8)%360,0xFFFFFF,ease*.9f);
            for (int i=0; i<WheelModel.PER_PAGE; i++) {
                String spec = profile.at(page*WheelModel.PER_PAGE+i);
                boolean assigned = spec != null && !spec.equals("empty");
                boolean selected = assigned && profile.selected().equals(spec);
                float target = i==hovered ? 1 : 0;
                hoverLight[i] += (target-hoverLight[i]) * (1-(float)Math.exp(-dt*22));
                float light = Math.max(hoverLight[i],selected ? .42f : 0);
                if (light>.01f) {
                    int tint = selected ? 0xEAC188 : WheelModel.isSpell(spec) ? 0xAE94F0 : 0xE3A7AC;
                    layer(g,SECTOR,i*45,tint,ease*light);
                }
            }
            for (int i=0; i<WheelModel.PER_PAGE; i++) {
                double angle = i*Math.PI/4-Math.PI/2;
                int x = (int)Math.round(138*Math.cos(angle));
                int y = (int)Math.round(138*Math.sin(angle));
                String spec = profile.at(page*WheelModel.PER_PAGE+i);
                boolean assigned = spec != null && !spec.equals("empty");
                boolean ready = !assigned || allowed(spec);
                boolean selected = assigned && profile.selected().equals(spec);
                icon(g,spec,x,y-12,ready,contentAlpha);
                centeredLabel(g,mc,assigned ? label(spec) : "Empty",x,y+10,82,fade(ready ? WHITE : MUTED,contentAlpha));
                String marker = !ready ? "Locked" : selected ? "Selected" : String.valueOf(i+1);
                centeredLabel(g,mc,marker,x,y+23,66,fade(selected ? GOLD : MUTED,contentAlpha));
            }
            details(g,mc,contentAlpha);
            centeredLabel(g,mc,"ABILITY WHEEL",0,-227,410,fade(GOLD,ease));
            String key = IronSpellBridge.installed() ? IronSpellBridge.wheelKeyName() : fallbackWheel().getTranslatedKeyMessage().getString();
            String instruction = editing ? "Right-click to cycle  ·  Shift to reverse  ·  Left-click to select"
                    : pinned ? "Press "+key+" to select  ·  Right-click to edit" : "Release "+key+" to select  ·  Right-click to edit";
            centeredLabel(g,mc,instruction,0,207,410,fade(WHITE,ease));
            centeredLabel(g,mc,"Scroll  Page     Tab  Loadout     Esc  Cancel",0,222,410,fade(MUTED,ease));
        } finally {
            RenderSystem.setShaderColor(1,1,1,1);
            g.pose().popPose();
        }
    }
    @EventBusSubscriber(modid="bannerclaim",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent public static void layers(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("ascendancy","unified_ability_wheel"),
                    (gui, delta) -> UnifiedWheelClient.render(gui));
        }
    }
    @EventBusSubscriber(modid="bannerclaim",value=Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent public static void onClientTick(ClientTickEvent.Post event) {UnifiedWheelClient.tick();}
        @SubscribeEvent public static void mouseScroll(InputEvent.MouseScrollingEvent e) {
            if(!open)return;
            if(e.getScrollDeltaY()!=0)page=Math.floorMod(page+(e.getScrollDeltaY()<0?1:-1),WheelModel.PAGES);
            e.setCanceled(true);
        }
        @SubscribeEvent public static void mouseButton(InputEvent.MouseButton.Pre e) {
            if(!open)return;
            if(e.getAction()==GLFW.GLFW_PRESS && e.getButton()==GLFW.GLFW_MOUSE_BUTTON_RIGHT && hovered>=0) {
                if(!editing){editing=true;pinned=true;}
                else {profile.cycle(page*8+hovered,candidates(),ScreenKeys.shift()?-1:1);save();}
            }
            if(e.getAction()==GLFW.GLFW_PRESS && e.getButton()==GLFW.GLFW_MOUSE_BUTTON_LEFT && hovered>=0 && editing) {
                choose(page*8+hovered);
            }
            e.setCanceled(true);
        }
    }
}
