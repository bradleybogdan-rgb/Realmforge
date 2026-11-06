package com.bannerclaim;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Map-only public jurisdiction card. Village details are server-supplied and player-specific. */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class TerritoryMapCard {
    private static TerritoryStatusPayload status=empty();
    private static TerritoryStatusPayload empty(){return new TerritoryStatusPayload("","","Wilderness",true,"","",0,0);}
    static void receive(TerritoryStatusPayload packet){status=packet;}
    static void clear(){status=empty();}
    private static void line(GuiGraphics g,Minecraft mc,String value,int x,int y,int width,int color){
        g.drawString(mc.font,mc.font.plainSubstrByWidth(value,width),x,y,color,false);
    }
    @SubscribeEvent public static void onRender(ScreenEvent.Render.Post event){
        if(!ClaimXaeroOverlay.enabled("territory"))return;
        String cls=event.getScreen().getClass().getName();
        if(!cls.startsWith("xaero.map.gui.")||!cls.toLowerCase(Locale.ROOT).contains("map"))return;
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        boolean village=!status.villageName().isBlank();
        GuiGraphics g=event.getGuiGraphics();int w=247,h=village?92:58;
        int x=Math.max(10,event.getScreen().width-w-18);
        int y=Math.min(185,Math.max(10,event.getScreen().height-h-12));
        g.fill(x-2,y-2,x+w+2,y+h+2,0xFFB99C67);
        g.fill(x,y,x+w,y+h,0xEA1A2832);
        String ownership=status.owner().isBlank()?"Unclaimed land":status.owner();
        if(village){
            line(g,mc,"VILLAGE  "+status.villageName(),x+8,y+7,w-16,0xFFE7C98D);
            line(g,mc,"Sentiment: "+status.villageSentiment(),x+8,y+21,w-16,0xFFFFFFFF);
            line(g,mc,String.format(Locale.ROOT,"Local goodwill: %+.2f/100",status.villageGoodwillHundredths()/100.0),
                x+8,y+33,w-16,0xFFBAC6CC);
            line(g,mc,"Familiarity: "+VillageSocialRules.tier(status.villageFamiliarity())+
                " ("+status.villageFamiliarity()+"/100)",x+8,y+45,w-16,0xFFBAC6CC);
            String allegiance=status.influence().isBlank()?"Independent":status.influence();
            line(g,mc,"Allegiance: "+allegiance,x+8,y+57,w-16,0xFFBAC6CC);
            line(g,mc,status.zone()+" | "+ownership,x+8,y+69,w-16,0xFFBAC6CC);
            line(g,mc,status.buildingAllowed()?"Construction permitted":"Building may harm relations",x+8,y+81,
                w-16,status.buildingAllowed()?0xFF92D6A6:0xFFE7A98A);
        }else{
            line(g,mc,"TERRITORY  "+status.zone(),x+8,y+7,w-16,0xFFE7C98D);
            line(g,mc,ownership,x+8,y+21,w-16,0xFFFFFFFF);
            String influence=status.influence().isBlank()?"No foreign influence":"Influence: "+status.influence();
            line(g,mc,influence,x+8,y+33,w-16,0xFFBAC6CC);
            line(g,mc,status.buildingAllowed()?"Construction permitted":"Building may harm relations",x+8,y+45,
                w-16,status.buildingAllowed()?0xFF92D6A6:0xFFE7A98A);
        }
    }
}
