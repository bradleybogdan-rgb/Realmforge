package com.bannerclaim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Commander orders for BannerAI. These are orders, not switches between AIs. */
public final class RegimentWheelScreen extends Screen {
    RegimentWheelScreen(){super(Component.literal("Regiment Orders"));}
    private String page="main";
    private void open(String target){page=target;clearWidgets();init();}
    @Override protected void init(){
        String[][] options=switch(page){
            case "formations" -> new String[][]{
                {"Square","square"},{"Shield Wall","shield_wall"},{"Wedge","wedge"},
                {"Pike Hedge","pike_hedge"},{"Loose Order","loose_order"},
                {"Schiltron","schiltron"},{"Volley Line","volley_line"},
                {"Box","box"},{"Split","split"},{"Back","back"}};
            case "stances" -> new String[][]{
                {"Attack Move ON","attack"},{"Attack Move OFF","peace"},
                {"Hold Position","hold"},{"Reform","reform"},{"Regroup","regroup"},
                {"Set Reserve","reserve"},{"Frontline Role","frontline"},{"Back","back"}};
            default -> new String[][]{{"Formations","formations"},{"Stances & Orders","stances"},
                {"Hold Position","hold"},{"Reform","reform"},{"Regroup","regroup"}};
        };
        for(int i=0;i<options.length;i++){
            final String action=options[i][1];
            double angle=-Math.PI/2+i*2*Math.PI/options.length;
            int cx=width/2,cy=height/2;
            int x=cx+(int)Math.round(Math.cos(angle)*137)-48;
            int y=cy+(int)Math.round(Math.sin(angle)*93)-12;
            addRenderableWidget(Button.builder(Component.literal(options[i][0]),b->{
                if(action.equals("back"))open("main");
                else if(action.equals("formations")||action.equals("stances"))open(action);
                else {RegimentLabClient.order(action);onClose();}
            }).bounds(x,y,96,24).build());
        }
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        int cx=width/2,cy=height/2;
        g.fill(cx-192,cy-132,cx+192,cy+132,0xC0182925);
        g.fill(cx-65,cy-18,cx+65,cy+18,0xEB263B37);
        g.drawCenteredString(font,page.equals("main")?"ORDERS":page.toUpperCase(java.util.Locale.ROOT),cx,cy-4,0xFFE6B0);
        g.drawCenteredString(font,"Middle-click hold • select option",cx,cy+37,0xE0E0E0);
        super.render(g,mouseX,mouseY,partialTick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
