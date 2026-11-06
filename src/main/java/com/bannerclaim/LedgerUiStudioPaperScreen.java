package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Edit both parchment pages, leather, binding and imported page textures. */
public final class LedgerUiStudioPaperScreen extends Screen {
    private final Screen previous;
    private final LedgerUiLiveEditor editor;
    private final String scope;
    private JsonObject before;
    private boolean applied;
    private final List<EditBox> colors=new ArrayList<>();
    private EditBox imagePath;
    private String message="";
    private static final String[] KEYS={"paperColor","paperAltColor","paperEdgeColor",
        "trimColor","leatherColor","spineColor"};
    private static final String[] TITLES={"Left parchment","Right parchment","Page edges",
        "Page dividers / trim","Leather cover","Book spine"};
    private static final int[] DEFAULTS={LedgerUi.PAGE,LedgerUi.PAGE_ALT,LedgerUi.PAGE_EDGE,
        LedgerUi.PAGE_RULE,LedgerUi.LEATHER,LedgerUi.SPINE};
    public LedgerUiStudioPaperScreen(Screen previous,LedgerUiLiveEditor editor,String scope){
        super(Component.literal("UI Studio · Ledger Paper & Cover"));
        this.previous=previous;this.editor=editor;this.scope=scope;
    }
    private static int read(JsonObject o,String key,int fallback){
        try{return o.has(key)?o.get(key).getAsInt():fallback;}catch(Exception ex){return fallback;}
    }
    @Override protected void init(){
        before=LedgerUiPreferences.layout(scope).deepCopy();colors.clear();
        JsonObject paper=editor.properties("background/frame");
        int x=width/2-213,y=Math.max(8,height/2-203);
        for(int i=0;i<KEYS.length;i++){
            EditBox box=new EditBox(font,x+201,y+48+i*32,210,20,Component.literal(TITLES[i]));
            box.setMaxLength(8);box.setValue(String.format("%08X",read(paper,KEYS[i],DEFAULTS[i])));
            addRenderableWidget(box);colors.add(box);
        }
        imagePath=new EditBox(font,x+13,y+275,396,20,Component.literal("Image PNG JPG BMP path"));
        imagePath.setMaxLength(512);addRenderableWidget(imagePath);
        addRenderableWidget(LedgerUi.button(Component.literal("Import LEFT page image"),b->importPage(true))
            .bounds(x+13,y+303,190,23).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Import RIGHT page image"),b->importPage(false))
            .bounds(x+218,y+303,191,23).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Apply background"),b->save())
            .bounds(x+13,y+349,190,23).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Cancel"),b->onClose())
            .bounds(x+218,y+349,191,23).build());
    }
    private void importPage(boolean left){
        try{
            String asset=LedgerUiStudioAssets.importImage(imagePath.getValue());
            JsonObject p=editor.properties("background/frame");
            p.addProperty(left?"leftPageImage":"rightPageImage",asset);
            LedgerUiPreferences.layout(scope).add("background/frame",p);
            message=(left?"Left":"Right")+" page texture imported · Apply to save";
        }catch(Exception ex){message="Import failed: "+ex.getMessage();}
    }
    private void save(){
        try{
            JsonObject p=editor.properties("background/frame");
            for(int i=0;i<KEYS.length;i++){
                String hex=colors.get(i).getValue().trim().replace("#","");
                if(hex.length()!=8)throw new IllegalArgumentException(TITLES[i]+" requires AARRGGBB");
                p.addProperty(KEYS[i],(int)Long.parseLong(hex,16));
            }
            LedgerUiPreferences.layout(scope).add("background/frame",p);
            editor.saveInspector(scope,before);
            applied=true;
            Minecraft.getInstance().setScreen(previous);
        }catch(RuntimeException ex){message="Invalid color: "+ex.getMessage();}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        int x=width/2-213,y=Math.max(8,height/2-203);
        LedgerUiTheme.folio(g,x,y,426,389);
        g.drawString(font,"UI STUDIO / PAPER & COVER",x+13,y+12,LedgerUi.PAPER_INK,false);
        g.drawString(font,"Edit ARGB as AA RR GG BB (8 hexadecimal digits)",x+13,y+30,0xFF694D33,false);
        for(int i=0;i<TITLES.length;i++){
            int yy=y+48+i*32;
            g.drawString(font,TITLES[i],x+13,yy+6,LedgerUi.PAPER_INK,false);
            int val=read(editor.properties("background/frame"),KEYS[i],DEFAULTS[i]);
            g.fill(x+375,yy+3,x+408,yy+17,val);
        }
        g.drawString(font,"Page image file path (PNG / JPG / BMP)",x+13,y+255,LedgerUi.PAPER_INK,false);
        g.drawString(font,"Images are saved with your UI assets and export pack",x+13,y+330,LedgerUi.PAPER_INK,false);
        if(!message.isBlank())g.drawString(font,LedgerUi.trim(font,message,390),x+13,y+376,0xFF8D3527,false);
        super.render(g,mx,my,partial);
    }
    @Override public void onClose(){
        if(!applied&&before!=null)LedgerUiPreferences.replaceLayout(scope,before);
        Minecraft.getInstance().setScreen(previous);
    }
}
