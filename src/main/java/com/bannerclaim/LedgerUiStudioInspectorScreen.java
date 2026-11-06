package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Unified properties: free text, position, font, scale, colors, outlines, image import. */
public final class LedgerUiStudioInspectorScreen extends Screen {
    private final Screen previous;
    private final LedgerUiLiveEditor studio;
    private final String scope,id;
    private JsonObject before;
    private EditBox label,fontId,color,background,border,scale,stroke,assetPath;
    private Button sliceButton;
    private boolean nineSlice;
    private String message="";
    public LedgerUiStudioInspectorScreen(Screen previous,LedgerUiLiveEditor studio,String scope,String id){
        super(Component.literal("Realmforge UI Studio · Element Properties"));
        this.previous=previous;this.studio=studio;this.scope=scope;this.id=id;
    }
    private boolean shape(){return id.startsWith("shape/");}
    private boolean panel(){return id.startsWith("panel/")||id.equals("background/frame");}
    private String mainKey(){return shape()?"color":panel()?"paperColor":id.startsWith("text/")?"color":"textColor";}
    private String backgroundKey(){return panel()?"paperEdgeColor":"bg";}
    private String borderKey(){return panel()?"trimColor":"border";}
    private JsonObject item(){return shape()?studio.shape(id):studio.properties(id);}
    private EditBox field(String title,int x,int y,int w,int max,String value){
        EditBox box=new EditBox(font,x,y,w,20,Component.literal(title));box.setMaxLength(max);box.setValue(value);
        addRenderableWidget(box);return box;
    }
    private Button addButton(String text,int x,int y,int w,Runnable action){
        return addRenderableWidget(LedgerUi.button(Component.literal(text),b->action.run()).bounds(x,y,w,21).build());
    }
    private static int get(JsonObject j,String key,int fallback){try{return j.has(key)?j.get(key).getAsInt():fallback;}catch(Exception ex){return fallback;}}
    @Override protected void init(){
        before=LedgerUiPreferences.layout(scope).deepCopy();
        JsonObject obj=item();if(obj==null){onClose();return;}
        int x=width/2-218,y=Math.max(5,height/2-215);
        label=field("Content / label",x+127,y+55,292,128,LedgerUiLiveEditor.s(obj,"label",""));
        fontId=field("Font ID",x+127,y+85,292,128,LedgerUiLiveEditor.s(obj,"font","minecraft:default"));
        int fg=get(obj,mainKey(),0xFF48331E);
        color=field("Text / fill ARGB",x+127,y+115,136,10,String.format("%08X",fg));
        background=field("Background ARGB",x+281,y+115,138,10,String.format("%08X",get(obj,backgroundKey(),0xFF315E43)));
        border=field("Border ARGB",x+127,y+145,136,10,String.format("%08X",get(obj,borderKey(),0xFF3B281C)));
        scale=field("Text scale percent",x+281,y+145,138,4,Integer.toString(get(obj,"scale",100)));
        stroke=field("Stroke thickness",x+127,y+175,136,3,Integer.toString(get(obj,"stroke",2)));
        addButton("Default font",x+281,y+175,138,()->fontId.setValue("minecraft:default"));
        addButton("Uniform",x+13,y+207,195,()->fontId.setValue("minecraft:uniform"));
        addButton("Alt",x+228,y+207,191,()->fontId.setValue("minecraft:alt"));
        nineSlice=obj.has("nineSlice")&&obj.get("nineSlice").getAsBoolean();
        sliceButton=addButton(nineSlice?"Nine-slice button texture: ON":"Nine-slice button texture: OFF",x+13,y+232,405,()->{
            nineSlice=!nineSlice;
            sliceButton.setMessage(Component.literal(nineSlice?"Nine-slice button texture: ON":"Nine-slice button texture: OFF"));
        });
        assetPath=field("Image / font file path",x+13,y+278,405,400,"");
        addButton("Image Catalogue / Skin",x+13,y+305,195,()->{
            studio.openImageCatalogue(this,id,false);
        });
        addButton("Import TTF / OTF",x+228,y+305,191,this::importFont);
        addButton("Save & return",x+13,y+364,195,this::save);
        addButton("Cancel",x+228,y+364,191,this::onClose);
    }
    private static int hex(String value){
        String text=value.trim().replace("#","");
        if(text.length()!=8)throw new NumberFormatException("ARGB needs exactly 8 hexadecimal digits");
        return (int)Long.parseLong(text,16);
    }
    private void importImage(){
        try{
            if(!shape())throw new IllegalArgumentException("Create an Image element first (right-click → Image)");
            String asset=LedgerUiStudioAssets.importImage(assetPath.getValue());
            JsonObject obj=item();if(obj==null)return;obj.addProperty("assetId",asset);
            if(!LedgerUiLiveEditor.s(obj,"kind","").equals("IMAGE"))obj.addProperty("kind","IMAGE");
            message="Image copied into Realmforge assets: "+asset;
        }catch(Exception ex){message="Image import failed: "+ex.getMessage();}
    }
    private void importFont(){
        try{
            String id=LedgerUiStudioAssets.importFont(assetPath.getValue());
            fontId.setValue(id);
            message="Font imported. Export / enable the UI resource pack, then reload resources.";
        }catch(Exception ex){message="Font import failed: "+ex.getMessage();}
    }
    private void save(){
        try{
            JsonObject obj=item();if(obj==null)return;
            if(!label.getValue().isBlank())obj.addProperty("label",label.getValue());
            obj.addProperty("font",fontId.getValue().trim());
            obj.addProperty(mainKey(),hex(color.getValue()));
            obj.addProperty(backgroundKey(),hex(background.getValue()));
            obj.addProperty(borderKey(),hex(border.getValue()));
            obj.addProperty("scale",LedgerUi.clamp(Integer.parseInt(scale.getValue()),50,400));
            obj.addProperty("stroke",LedgerUi.clamp(Integer.parseInt(stroke.getValue()),1,16));
            obj.addProperty("nineSlice",nineSlice);
            if(!shape())LedgerUiPreferences.layout(scope).add(id,obj);
            studio.saveInspector(scope,before);
            Minecraft.getInstance().setScreen(previous);
        }catch(RuntimeException ex){message="Invalid value: "+ex.getMessage();}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick){
        renderBackground(g,mx,my,tick);
        int x=width/2-218,y=Math.max(5,height/2-215);
        LedgerUiTheme.folio(g,x,y,436,405);
        g.drawString(font,"UI STUDIO · ELEMENT PROPERTIES",x+13,y+10,0xFF42301E,false);
        g.drawString(font,LedgerUi.trim(font,scope+" / "+id,405),x+13,y+25,0xFF775B3B,false);
        g.drawString(font,"Label / text",x+13,y+60,0xFF503B2A,false);
        g.drawString(font,"Font",x+13,y+90,0xFF503B2A,false);
        g.drawString(font,"Text / fill",x+13,y+120,0xFF503B2A,false);
        g.drawString(font,"Background",x+281,y+103,0xFF503B2A,false);
        g.drawString(font,"Border / trim",x+13,y+150,0xFF503B2A,false);
        g.drawString(font,"Font size",x+281,y+133,0xFF503B2A,false);
        g.drawString(font,"Stroke",x+13,y+180,0xFF503B2A,false);
        g.drawString(font,"Artwork stays independent of live editable text.",x+13,y+260,0xFF503B2A,false);
        g.drawString(font,"ARGB: AA RR GG BB · fonts require a resource reload",x+13,y+335,0xFF775B3B,false);
        if(!message.isEmpty())g.drawString(font,LedgerUi.trim(font,message,408),x+13,y+351,0xFF992F2F,false);
        super.render(g,mx,my,tick);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
}
