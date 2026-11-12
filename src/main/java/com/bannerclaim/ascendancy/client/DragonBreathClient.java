package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.DragonBreathRules;
import com.bannerclaim.ascendancy.network.DragonBreathInputPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;

/** Local anticipation display; the server alone validates charge and damage. */
public final class DragonBreathClient {
    private static boolean pressed;
    private static int localTicks;
    private static boolean registered;
    private DragonBreathClient(){}
    public static void register(){
        if(!registered){registered=true;NeoForge.EVENT_BUS.register(DragonBreathClient.class);}
    }
    public static void tick(Minecraft mc,boolean held){
        boolean eligible=mc.player!=null && mc.screen==null
            && ClientProgress.snapshot()!=null
            && "dragonborn".equals(ClientProgress.snapshot().primary())
            && ClientProgress.owns("db_breathcraft");
        boolean down=eligible&&held;
        if(down!=pressed){
            if(mc.player!=null && mc.getConnection()!=null)
                PacketDistributor.sendToServer(new DragonBreathInputPayload(down));
            pressed=down;
            localTicks=0;
        }
        if(pressed) localTicks=Math.min(DragonBreathRules.MAX_TICKS+30,localTicks+1);
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(!pressed || mc.player==null || mc.options.hideGui)return;
        var gui=event.getGuiGraphics();
        int cx=gui.guiWidth()/2,baseY=gui.guiHeight()-62;
        int width=114;
        int x=cx-width/2;
        gui.fill(x-9,baseY-22,x+width+9,baseY+22,0xBC151016);
        gui.renderOutline(x-9,baseY-22,width+18,44,0xFF8E6A44);
        gui.drawCenteredString(mc.font,"W Y R M H E A R T",cx,baseY-15,0xFFF3CF8E);
        gui.fill(x,baseY,x+width,baseY+7,0xFF42312D);
        int fill=(int)Math.round(width*DragonBreathRules.normalizedPressure(localTicks));
        int tint=switch(DragonBreathRules.stage(localTicks)){
            case INHALING -> 0xFF916748;
            case READY -> 0xFFC48A48;
            case PRESSURIZED -> 0xFFE9B25B;
            case OVERHEATED -> 0xFFAA4741;
        };
        gui.fill(x,baseY,x+fill,baseY+7,tint);
        gui.renderOutline(x,baseY,width,7,0xFFC89B63);
        String hint=switch(DragonBreathRules.stage(localTicks)){
            case INHALING -> "INHALING";
            case READY -> "RELEASE TO EXHALE";
            case PRESSURIZED -> "FULL PRESSURE";
            case OVERHEATED -> "PRESSURE LOST";
        };
        gui.drawCenteredString(mc.font,hint,cx,baseY+11,0xFFF1D5A5);
    }
}
