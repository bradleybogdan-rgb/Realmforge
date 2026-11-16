package com.bannerclaim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Recovered five-entry v25.4 quick wheel for selected player regiments.
 *  This is a safe replacement UI shell, not byte-for-byte parity with the
 *  unrecovered UnifiedWheelScreen / entity-companion capabilities.
 *  The old Commander screen and deeper controls remain available.
 */
public final class V254QuickWheelScreen extends Screen {
    V254QuickWheelScreen() { super(Component.literal("Realmforge Quick Commands")); }

    @Override protected void init() {
        int cx=width/2,cy=height/2;
        int radius=Math.min(114,Math.max(65,Math.min(width,height)/3));
        int w=Math.min(112,Math.max(88,width/6));
        var choices=V254WheelContract.main();
        for(int i=0;i<choices.size();i++){
            var choice=choices.get(i);
            double angle=Math.toRadians(V254WheelContract.angleDegrees(i));
            int x=cx+(int)Math.round(Math.cos(angle)*radius)-w/2;
            int y=cy+(int)Math.round(Math.sin(angle)*radius)-12;
            Button button=Button.builder(Component.literal(choice.label()),b->choose(choice))
                .bounds(x,y,w,24).build();
            button.active=choice.enabled() && RegimentLabClient.selectedRegimentCount()>0;
            addRenderableWidget(button);
        }
    }

    private void choose(V254WheelContract.Choice choice){
        if(!choice.enabled() || RegimentLabClient.selectedRegimentCount()==0)return;
        if(choice.cycleTargets()){
            V254TargetsClient.next(null);
            return;
        }
        for(String command:choice.serverOrders())RegimentLabClient.order(command);
        if(minecraft!=null)minecraft.setScreen(null);
    }

    @Override public void onClose(){
        // ESC returns to the original Commander menu instead of hiding its
        // formations and battalion controls.
        if(minecraft!=null)minecraft.setScreen(new RegimentWheelScreen());
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        int cx=width/2,cy=height/2;
        g.fill(cx-142,cy-142,cx+142,cy+142,0xE9152826);
        g.renderOutline(cx-142,cy-142,284,284,0xFFE4BF79);
        g.fill(cx-52,cy-23,cx+52,cy+25,0xEB263B37);
        V25WheelText.heading(g,font,"QUICK ORDERS",cx,cy-6,cx,cy,0xFFFFDA92,1.0f);
        g.drawCenteredString(font,
            "Selected: "+RegimentLabClient.selectedRegimentCount(),cx,cy+13,0xFFCDE4DC);
        g.drawCenteredString(font,
            "Follow tracks your position (within 256 blocks)",cx,cy+42,0xFFF0BE89);
        g.drawCenteredString(font,"ESC: Commander",cx,cy+55,0xFFB8CAC4);
        super.render(g,mouseX,mouseY,partialTick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
