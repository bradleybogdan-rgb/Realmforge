package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Non-world-changing GUI configuration accessible from the Kingdom Ledger. */
public final class LedgerUiSettingsScreen extends Screen {
    private final Screen previous;
    private final Runnable enableEdit;
    private String message="";
    private int page=0, pendingRebuild=0;
    public LedgerUiSettingsScreen(Screen previous,Runnable enableEdit){
        super(Component.literal("Realmforge · Interface Settings"));this.previous=previous;this.enableEdit=enableEdit;
    }
    private void button(String label,int x,int y,int w,Runnable action){
        addRenderableWidget(LedgerUi.button(Component.literal(label),b->action.run()).bounds(x,y,w,21).build());
    }
    private void change(String key,int delta,int min,int max){
        LedgerUiPreferences.set(key,LedgerUi.clamp(LedgerUiPreferences.get(key,min)+delta,min,max));
        pendingRebuild=1;
    }
    private void rebuild(){clearWidgets();initControls();}
    @Override protected void init(){initControls();}
    private void initControls(){
        int x=width/2-192,y=Math.max(8,height/2-195);
        button("← Back",x+12,y+12,90,()->onClose());
        button("Edit layout on screen",x+197,y+12,177,()->{Minecraft.getInstance().setScreen(previous);enableEdit.run();});
        button("Layout",x+12,y+37,170,()->{page=0;pendingRebuild=1;});
        button("Appearance",x+197,y+37,177,()->{page=1;pendingRebuild=1;});
        for(int i=0;i<4;i++){
            int yy=y+76+i*47;
            String key=page==0?switch(i){case 0->"workshopWidth";case 1->"workshopHeight";case 2->"uiDensity";default->"previewSpace";}
                :switch(i){case 0->"themeAccent";case 1->"pickerRows";case 2->"buttonBorder";default->"highContrast";};
            int min=page==0?switch(i){case 0->450;case 1->390;case 2->0;default->32;}:switch(i){case 0,3->0;case 1->4;default->1;};
            int max=page==0?switch(i){case 0->1600;case 1->1100;case 2->2;default->200;}:switch(i){case 0->3;case 1->12;case 2->3;default->1;};
            int step=page==0?switch(i){case 0,1->40;case 2->1;default->12;}:1;
            final String setting=key;final int minimum=min,maximum=max,increment=step;
            button("−",x+202,yy,35,()->change(setting,-increment,minimum,maximum));
            button("+",x+336,yy,35,()->change(setting,increment,minimum,maximum));
        }
        button(page==0?"Reset window size":"Reset appearance",x+12,y+283,170,()->{
            if(page==0){LedgerUiPreferences.set("workshopWidth",960);LedgerUiPreferences.set("workshopHeight",680);}
            else{LedgerUiPreferences.set("themeAccent",0);LedgerUiPreferences.set("pickerRows",10);
                LedgerUiPreferences.set("buttonBorder",1);LedgerUiPreferences.set("highContrast",0);}
            pendingRebuild=1;});
        button("Reset ALL page layouts",x+197,y+283,177,()->{
            LedgerUiPreferences.clearAllLayouts();message="All Ledger & Workshop page layouts reset";});
        button("Apply & Export UI Pack",x+12,y+316,359,()->{
            try{java.nio.file.Path exported=LedgerUiStudioExport.export();
                message="Exported: "+exported.getFileName()+" (bannerclaim-ui-exports)";
            }catch(Exception error){message="Export failed: "+error.getMessage();}
        });
        button("Capture real screenshot + layout audit",x+12,y+343,359,()->{
            Minecraft.getInstance().setScreen(previous);
            LedgerUiVisualQA.request(previous);
        });
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        if(pendingRebuild!=0){pendingRebuild=0;rebuild();}
        renderBackground(g,mx,my,delta);
        int x=width/2-192,y=Math.max(8,height/2-195);
        LedgerUiTheme.folio(g,x,y,384,387);
        String[] label=page==0?new String[]{"Workshop width", "Workshop height", "Control density", "Viewer breathing room"}
            :new String[]{"Accent palette", "Visible picker rows", "Button border thickness", "High contrast text"};
        String[] key=page==0?new String[]{"workshopWidth","workshopHeight","uiDensity","previewSpace"}
            :new String[]{"themeAccent","pickerRows","buttonBorder","highContrast"};
        int[] initial=page==0?new int[]{960,680,1,88}:new int[]{0,10,1,0};
        LedgerUiStudioDraw.drawString(g,"LedgerUiSettingsScreen:66:1",font,"REALMFORGE · SHARED UI STUDIO",x+93,y+18,0xFF73532B,false);
        for(int i=0;i<label.length;i++){
            int yy=y+76+i*47;
            LedgerUiStudioDraw.drawString(g,"LedgerUiSettingsScreen:69:2",font,label[i],x+13,yy+6,0xFF49321C,false);
            int v=LedgerUiPreferences.get(key[i],initial[i]);
            String shown=page==0?(i==2?new String[]{"Compact","Balanced","Spacious"}[LedgerUi.clamp(v,0,2)]:v+" px")
                :i==0?new String[]{"Gold","Sage","Cobalt","Rose"}[LedgerUi.clamp(v,0,3)]
                :i==3?(v==0?"Normal":"High"):Integer.toString(v);
            LedgerUiStudioDraw.drawCenteredString(g,"LedgerUiSettingsScreen:74:3",font,shown,x+286,yy+7,0xFF6E5535);
        }
        LedgerUiStudioDraw.drawString(g,"LedgerUiSettingsScreen:76:4",font,"Drag the Workshop's bottom-right corner to resize it.",x+12,y+257,0xFF6E5535,false);
        LedgerUiStudioDraw.drawString(g,"LedgerUiSettingsScreen:77:5",font,"Right-click in editor for text, shapes, grid, colors and layers.",x+12,y+270,0xFF6E5535,false);
        if(!message.isBlank())LedgerUiStudioDraw.drawString(g,"LedgerUiSettingsScreen:78:6",font,LedgerUi.trim(font,message,356),x+13,y+370,0xFF73532B,false);
        super.render(g,mx,my,delta);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
}
