package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Overheard dialogue never opens a screen or interrupts gameplay. */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class VillagerSpeechToast {
    private static VillagerDialoguePayload current;
    private static long until;
    public static void receive(VillagerDialoguePayload p){current=p;until=System.currentTimeMillis()+6500L;}
    public static void clear(){current=null;}
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event){
        if(current==null||System.currentTimeMillis()>until){current=null;return;}
        Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||mc.options.hideGui||VillagerDialogueScreen.isShowing())return;
        GuiGraphics g=event.getGuiGraphics();int w=Math.min(380,g.guiWidth()-36),x=(g.guiWidth()-w)/2,y=g.guiHeight()-87;
        g.fill(x,y,x+w,y+52,0xD91A2832);
        g.fill(x,y,x+w,y+2,0xFFC8A86C);
        g.drawString(mc.font,current.speaker(),x+9,y+7,0xFFF4D49F,false);
        int yy=y+20;
        for(var line:mc.font.split(Component.literal(current.message()),w-18)){
            if(yy>y+44)break;
            g.drawString(mc.font,line,x+9,yy,0xFFEEE8D9,false);yy+=10;
        }
    }
}
