package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * A single screen-wide canvas zoom/resize control, independent for every
 * Ledger screen, tab and subpage. The existing Faction Workshop already uses
 * a native window resize handle, so it is not transformed twice.
 *
 * Mouse coordinates are converted back to Minecraft's original screen-space
 * before being handed to widgets and the editor.
 */
public final class LedgerUiStudioWindow {
    private LedgerUiStudioWindow(){}
    private static boolean dragging;
    private static Screen active;
    private static int startMouseX,startMouseY,startPercent;
    private static final int HANDLE=16;

    public static boolean supports(Screen screen){
        return LedgerUiLiveEditor.supports(screen)&&!(screen instanceof FactionLedgerWorkshopScreen);
    }
    private static JsonObject config(Screen screen){
        return LedgerUiPreferences.layout(LedgerUiLiveEditor.scopeFor(screen));
    }
    public static int percent(Screen screen){
        if(!supports(screen))return 100;
        try{
            JsonObject props=config(screen);
            if(props.has("windowScalePercent"))return LedgerUi.clamp(props.get("windowScalePercent").getAsInt(),55,150);
        }catch(RuntimeException ignored){}
        return 100;
    }
    public static float scale(Screen screen){return percent(screen)/100f;}
    public static double logicalX(Screen screen,double x){
        return (x-screen.width/2.0)/scale(screen)+screen.width/2.0;
    }
    public static double logicalY(Screen screen,double y){
        return (y-screen.height/2.0)/scale(screen)+screen.height/2.0;
    }
    public static int visualX(Screen screen,int x){
        return Math.round(screen.width/2f+(x-screen.width/2f)*scale(screen));
    }
    public static int visualY(Screen screen,int y){
        return Math.round(screen.height/2f+(y-screen.height/2f)*scale(screen));
    }
    public static void push(GuiGraphics graphics,Screen screen){
        if(!supports(screen))return;
        float s=scale(screen);
        graphics.pose().pushPose();
        graphics.pose().translate(screen.width/2f,screen.height/2f,0);
        graphics.pose().scale(s,s,1f);
        graphics.pose().translate(-screen.width/2f,-screen.height/2f,0);
    }
    public static void pop(GuiGraphics graphics,Screen screen){
        if(supports(screen))graphics.pose().popPose();
    }
    private static int[] handle(Screen screen){
        LedgerUiLiveEditor.Frame frame=LedgerUiLiveEditor.shared().resizeBounds(screen);
        int x=visualX(screen,frame.x()+frame.w());
        int y=visualY(screen,frame.y()+frame.h());
        return new int[]{LedgerUi.clamp(x-12,6,screen.width-24),LedgerUi.clamp(y-12,35,screen.height-24)};
    }
    public static boolean begin(Screen screen,double x,double y,int button){
        if(!supports(screen)||button!=0)return false;
        int[] p=handle(screen);
        if(x<p[0]-2||x>p[0]+HANDLE+2||y<p[1]-2||y>p[1]+HANDLE+2)return false;
        if(Screen.hasShiftDown()){
            config(screen).remove("windowScalePercent");LedgerUiPreferences.save();
            return true;
        }
        dragging=true;active=screen;
        startMouseX=(int)x;startMouseY=(int)y;startPercent=percent(screen);
        return true;
    }
    public static boolean drag(Screen screen,double x,double y,int button){
        if(!dragging||active!=screen||button!=0)return false;
        // Dragging down/right enlarges the whole menu. Shift is not required.
        int dx=(int)x-startMouseX,dy=(int)y-startMouseY;
        int next=LedgerUi.clamp(startPercent+Math.round((dx+dy)/6f),55,150);
        config(screen).addProperty("windowScalePercent",next);
        return true;
    }
    public static boolean release(Screen screen,int button){
        if(!dragging||active!=screen||button!=0)return false;
        dragging=false;active=null;LedgerUiPreferences.save();
        return true;
    }
    /** A fixed-size Studio entry remains reachable even when the book is zoomed. */
    public static boolean studioButton(Screen screen,double x,double y){
        return supports(screen)&&x>=screen.width-88&&x<screen.width-7&&y>=4&&y<27;
    }
    public static void paint(GuiGraphics g,Screen screen,int mouseX,int mouseY){
        if(!supports(screen))return;
        boolean editing=LedgerUiLiveEditor.shared().editing();
        g.fill(screen.width-88,4,screen.width-7,27,editing?0xFF7B5439:0xFF294D42);
        g.renderOutline(screen.width-88,4,81,23,0xFFC6AB77);
        g.drawString(net.minecraft.client.Minecraft.getInstance().font,
            editing?"Finish Edit":"UI Studio",screen.width-83,11,0xFFFFFFFF,false);
        int[] p=handle(screen);
        int x=p[0], y=p[1];
        boolean hover=(mouseX>=x-2&&mouseX<=x+HANDLE+2&&mouseY>=y-2&&mouseY<=y+HANDLE+2);
        g.fill(x-2,y-2,x+HANDLE+2,y+HANDLE+2,0xFF2D2018);
        g.fill(x,y,x+HANDLE,y+HANDLE,hover||dragging?0xFFE2C778:0xFFB99B67);
        g.fill(x+3,y+HANDLE-4,x+HANDLE-2,y+HANDLE-2,0xFF5A4029);
        g.fill(x+HANDLE-4,y+3,x+HANDLE-2,y+HANDLE-2,0xFF5A4029);
        if(hover||dragging){
            int textX=LedgerUi.clamp(x-87,6,Math.max(6,screen.width-110));
            int textY=Math.max(32,y-19);
            g.fill(textX-4,textY-4,textX+108,textY+13,0xF21D211F);
            g.drawString(net.minecraft.client.Minecraft.getInstance().font,
                "Menu size: "+percent(screen)+"%",textX,textY,0xFFF2DBAC,false);
        }
    }
}
