package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Double-click editor for a native UI element while layout-edit mode is active. */
public final class LedgerUiElementSettingsScreen extends Screen {
    private final Screen previous;
    private final String scope,id;
    private final AbstractWidget widget;
    private EditBox label;
    private LedgerUi.Tone tone=LedgerUi.Tone.STANDARD;
    public LedgerUiElementSettingsScreen(Screen previous,String scope,String id,AbstractWidget widget){
        super(Component.literal("Edit Ledger UI Element"));this.previous=previous;this.scope=scope;this.id=id;this.widget=widget;
        JsonObject root=LedgerUiPreferences.layout(scope);
        if(root.has(id)&&root.get(id).isJsonObject()&&root.getAsJsonObject(id).has("tone")){
            try{tone=LedgerUi.Tone.valueOf(root.getAsJsonObject(id).get("tone").getAsString());}catch(Exception ignored){}
        }
    }
    @Override protected void init(){
        int x=width/2-150,y=height/2-92;
        label=new EditBox(font,x+12,y+43,276,20,Component.literal("Element label"));label.setMaxLength(96);
        label.setValue(widget.getMessage().getString());addRenderableWidget(label);
        addRenderableWidget(LedgerUi.button(Component.literal("Appearance: "+tone),b->{
            tone=LedgerUi.Tone.values()[(tone.ordinal()+1)%LedgerUi.Tone.values().length];b.setMessage(Component.literal("Appearance: "+tone));
        }).bounds(x+12,y+76,276,22).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Save element"),b->{
            JsonObject all=LedgerUiPreferences.layout(scope);JsonObject obj=all.has(id)&&all.get(id).isJsonObject()?all.getAsJsonObject(id):new JsonObject();
            obj.addProperty("label",label.getValue());obj.addProperty("tone",tone.name());all.add(id,obj);LedgerUiPreferences.save();
            Minecraft.getInstance().setScreen(previous);
        }).bounds(x+12,y+110,133,22).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Reset element"),b->{
            LedgerUiPreferences.layout(scope).remove(id);LedgerUiPreferences.save();Minecraft.getInstance().setScreen(previous);
        }).bounds(x+155,y+110,133,22).build());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        renderBackground(g,mx,my,delta);int x=width/2-150,y=height/2-92;
        LedgerUiTheme.folio(g,x,y,300,154);
        g.drawString(font,"EDIT ELEMENT · "+LedgerUi.trim(font,id,260),x+12,y+12,LedgerUi.PAPER_INK,false);
        g.drawString(font,"Label",x+12,y+31,0xFF72572D,false);
        super.render(g,mx,my,delta);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
}
