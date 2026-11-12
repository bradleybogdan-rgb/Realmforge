package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.VampireHudMath;
import com.bannerclaim.ascendancy.network.VampireAbilityHudPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Gothic Vampire combat HUD, centered over vanilla XP.
 * Bar: Slam and Veil drain with a numeric time; Swarm uses live capacity segments.
 * Cooldown chips above the bar display the server's remaining cast timers.
 * No client state can grant an ability, reset a cooldown or affect entity damage.
 */
@EventBusSubscriber(modid="bannerclaim",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class VampireAbilityHudClient {
    private static final int WHITE=0xFFE7DBD9;
    private static final int MUTED=0xFFBDA6AA;
    private static final int GOLD=0xFFE5B78C;
    private static final int EDGE=0xD08B5D69;
    private static final int BACK=0xD30D0B13;
    private static final int EMPTY=0xBF382C3A;
    private static final int SLAM=0xFFF05A65;
    private static final int SWARM=0xFFD27A91;
    private static final int VEIL=0xFFAE7DE6;
    private static final int BAR=182;
    private static VampireAbilityHudPayload state;
    private static long receivedAt;
    private static net.minecraft.client.multiplayer.ClientLevel receivedLevel;

    public static void clear() {
        state=null;
        receivedAt=0;
        receivedLevel=null;
    }
    public static void receive(VampireAbilityHudPayload payload) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        state=payload;
        receivedAt=mc.level.getGameTime();
        receivedLevel=mc.level;
    }
    private static int ticksSinceUpdate(Minecraft mc) {
        if(mc.level==null||mc.level!=receivedLevel)return Integer.MAX_VALUE;
        return (int)Math.max(0,Math.min(200,mc.level.getGameTime()-receivedAt));
    }
    private static int shownTicks(int ticks,int elapsed){
        return Math.max(0,ticks-elapsed);
    }
    private static String time(int ticks) {
        int tenth=VampireHudMath.secondsTenths(ticks);
        return (tenth/10)+"."+(tenth%10)+"s";
    }
    private static int paint(int color,int alpha) {
        return (color&0x00FFFFFF)|((alpha&255)<<24);
    }
    private static void frame(GuiGraphics g,int left,int top,int right,int bottom) {
        g.fill(left-2,top-2,right+2,bottom+2,EDGE);
        g.fill(left-1,top-1,right+1,bottom+1,0xE01B131C);
        g.fill(left,top,right,bottom,BACK);
        g.fill(left,top,right,top+1,0x997D4658);
    }
    private static String label(String id) {
        return switch(id) {
            case "predators_leap" -> "LEAP";
            case "mesmerize" -> "MESMERIZE";
            case "mist_form" -> "MIST";
            case "bat_form" -> "BAT ARTS";
            case "hunt_mark" -> "HUNT";
            case "blood_scent" -> "SCENT";
            case "graveguard" -> "GUARD";
            case "heart_rupture" -> "RUPTURE";
            case "shadow_anchor" -> "ANCHOR";
            case "blood_sigils" -> "SIGILS";
            case "borrowed_face" -> "GLAMOUR";
            case "body_possession" -> "POSSESS";
            default -> {
                String display=id.replace('_',' ').toUpperCase(java.util.Locale.ROOT);
                yield display.length()>11?display.substring(0,11):display;
            }
        };
    }
    private static void renderMeter(GuiGraphics g,Minecraft mc,int mode,int elapsed,
                                    int cx,int barTop) {
        int left=cx-BAR/2,right=cx+BAR/2;
        int fill;
        int accent=mode==1?SLAM:mode==2?SWARM:VEIL;
        int remaining=shownTicks(state.remaining(),elapsed);
        if(mode!=2&&remaining<=0)return;
        String name=mode==1?"SLAM":mode==2?"SWARM":"VEIL";
        String amount=mode==2
                ?(state.swarmCount()*12)+" / "+(state.swarmCapacity()*12)+" BATS"
                :time(remaining);
        g.drawString(mc.font,name,left,barTop-16,GOLD,false);
        g.drawString(mc.font,amount,right-mc.font.width(amount),barTop-16,
                WHITE,false);
        frame(g,left,barTop,right,barTop+7);
        if(mode==2) {
            int segments=Math.max(1,Math.min(5,state.swarmCapacity()));
            int summoned=VampireHudMath.segments(state.swarmCount(),segments);
            int usable=BAR-4,gap=3;
            for(int i=0;i<segments;i++) {
                int x1=left+2+(usable*i/segments)+i*gap/segments;
                int x2=left+2+(usable*(i+1)/segments);
                if(i<segments-1)x2-=gap;
                if(x2<=x1)x2=x1+1;
                g.fill(x1,barTop+2,x2,barTop+6,i<summoned?accent:EMPTY);
                if(i<summoned&&x2-x1>5)
                    g.fill(x1,barTop+2,x2,barTop+3,0xFFE8A9B5);
            }
        }else{
            fill=VampireHudMath.width(BAR-4,remaining,state.total());
            if(fill>0) {
                int edge=Math.max(1,fill);
                g.fill(left+2,barTop+2,left+2+edge,barTop+6,accent);
                g.fill(left+2,barTop+2,left+2+edge,barTop+3,
                        mode==1?0xFFFFB6A4:0xFFE2B7F5);
            }
        }
        // Marked end caps give the simple Minecraft HUD bar a gothic edge.
        g.fill(left+1,barTop+1,left+2,barTop+7,GOLD);
        g.fill(right-2,barTop+1,right-1,barTop+7,GOLD);
    }
    private static void renderCooldowns(GuiGraphics g,Minecraft mc,int elapsed,
                                        int cx,int top,int availableWidth) {
        List<VampireAbilityHudPayload.Cooldown> showing=new ArrayList<>();
        for(var c:state.cooldowns())
            if(shownTicks(c.remaining(),elapsed)>0)showing.add(c);
        if(showing.isEmpty())return;
        String selected=UnifiedWheelClient.selectedVampireAbility();
        if(selected!=null)showing.sort((a,b)->{
            if(a.abilityId().equals(selected))return -1;
            if(b.abilityId().equals(selected))return 1;
            return 0;
        });
        int limit=Math.min(6,showing.size());
        int totalWidth=0, actual=0;
        List<String> tokens=new ArrayList<>();
        List<Integer> sizes=new ArrayList<>();
        for(int i=0;i<limit;i++) {
            var c=showing.get(i);
            String token=label(c.abilityId())+" "+time(shownTicks(c.remaining(),elapsed));
            int size=mc.font.width(token)+12;
            if(totalWidth+size+(actual>0?4:0)>availableWidth)break;
            tokens.add(token);sizes.add(size);
            totalWidth+=size+(actual>0?4:0);actual++;
        }
        if(actual==0)return;
        int x=cx-totalWidth/2;
        for(int i=0;i<actual;i++) {
            var c=showing.get(i);
            int w=sizes.get(i),left=x,right=x+w;
            boolean focused=c.abilityId().equals(selected);
            g.fill(left,top,right,top+13,0xD318111B);
            g.fill(left,top,right,top+1,focused?GOLD:0xC0774F61);
            g.fill(left+2,top+3,left+4,top+10,focused?GOLD:SLAM);
            g.drawString(mc.font,tokens.get(i),left+7,top+3,
                    focused?WHITE:MUTED,false);
            x=right+4;
        }
    }
    public static void render(GuiGraphics g) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.options.hideGui||mc.screen!=null||state==null
                ||ClientProgress.snapshot()==null
                ||!"vampire".equals(ClientProgress.snapshot().primary()))return;
        int elapsed=ticksSinceUpdate(mc);
        if(elapsed>35)return; // missing server heartbeat: never show a stale active ability
        int mode=state.mode();
        if(mode!=2 && state.remaining()-elapsed<=0)mode=0;
        var technique=state.technique();
        boolean showTechnique=mode==0&&technique!=null&&technique.remaining()>elapsed;
        boolean hasCooldown=false;
        for(var c:state.cooldowns())if(c.remaining()-elapsed>0){hasCooldown=true;break;}
        if(mode==0&&!hasCooldown&&!showTechnique)return;
        int cx=g.guiWidth()/2;
        int top=g.guiHeight()-56;
        if(mode!=0)renderMeter(g,mc,mode,elapsed,cx,top);
        if(showTechnique){
            int left=cx-BAR/2,right=cx+BAR/2;
            frame(g,left,top,right,top+7);
            int fill=VampireHudMath.width(BAR-4,shownTicks(technique.remaining(),elapsed),technique.total());
            if(fill>0)g.fill(left+2,top+2,left+2+fill,top+6,technique.ready()?GOLD:SLAM);
            g.drawString(mc.font,technique.name(),left,top-12,GOLD,false);
            g.drawString(mc.font,technique.prompt(),right-mc.font.width(technique.prompt()),top-12,WHITE,false);
        }
        if(hasCooldown)renderCooldowns(g,mc,elapsed,cx,
                mode==0&&!showTechnique?g.guiHeight()-63:top-37,Math.min(g.guiWidth()-26,440));
    }
    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(
                "bannerclaim","vampire_ability_meters"),(graphics,delta)->render(graphics));
    }
}
