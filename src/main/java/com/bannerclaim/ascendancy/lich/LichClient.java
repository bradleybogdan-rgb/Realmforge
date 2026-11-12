package com.bannerclaim.ascendancy.lich;

import com.bannerclaim.ascendancy.client.ClientProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid="bannerclaim",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class LichClient {
    private static final int[] FINISH={0xFF7BE2CD,0xFFF0D4A5,0xFFBFABF3};
    private static LichHudPayload payload;
    private static ClientLevel level;
    private static long lastSeen;
    private static float shown=56;

    public static void receive(LichHudPayload next){
        var current=Minecraft.getInstance().level;
        if(current==null||next.coherence()>100||next.finish()>=FINISH.length||next.reserve()>2||next.echoes()>4)return;
        if(level!=current){level=current;shown=next.coherence();}
        payload=next;
        lastSeen=current.getGameTime();
    }

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event){
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("bannerclaim","lich_vessel"),(graphics,tick)->draw(graphics));
    }
    private static void draw(GuiGraphics g){
        var client=Minecraft.getInstance();
        var progress=ClientProgress.snapshot();
        var state=payload;
        if(client.level==null||level!=client.level||level.getGameTime()-lastSeen>65||state==null
                ||progress==null||!"lich".equals(progress.primary())||client.screen!=null||client.options.hideGui)return;
        int x=g.guiWidth()/2-61,y=g.guiHeight()-53;
        int ink=FINISH[state.finish()];
        shown+=(state.coherence()-shown)*.16f;
        g.fill(x-5,y-2,x+126,y+8,0xDD0A1717);
        g.fill(x,y+1,x+120,y+5,0xFF283739);
        g.fill(x,y+1,x+Math.round(120*shown/100),y+5,state.fractured()?0xFFF19980:ink);
        for(int i=0;i<=10;i++)g.fill(x+i*12,y+1,x+i*12+1,y+5,0x77202929);
        g.drawString(client.font,"COHERENCE",x,y-12,ink,false);
        String stateLabel=state.debt()>0?"DEBT "+Math.round(state.debt()):state.fractured()?"FRACTURED":state.tethered()?"TETHERED":"UNTETHERED";
        g.drawString(client.font,stateLabel,x+120-client.font.width(stateLabel),y-12,state.debt()>0?0xFFEDB189:0xFFB6C1B8,false);
        for(int i=0;i<2;i++)g.fill(x-5,y+i*5,x-2,y+i*5+3,i<state.reserve()?ink:0xFF314044);
        for(int i=0;i<state.echoes();i++)g.fill(x+123,y+i*2,x+125,y+i*2+1,0xFFE9D7A6);
    }
    private LichClient(){}
}
