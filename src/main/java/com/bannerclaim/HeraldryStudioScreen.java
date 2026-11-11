package com.bannerclaim;

import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Non-destructive in-game heraldry editor. All gameplay changes go through a
 * server-authorized save, but preview/undo/clipboard/presets stay local.
 * A bounded number of layers means scrolling/dragging never runs on the server.
 */
public final class HeraldryStudioScreen extends Screen {
    private static final int BORDER=0xFF88734E, PANEL=0xFF192326, SIDE=0xFF263136,
        GOLD=0xFFE2BE76, TEXT=0xFFE5E2D8, MUTED=0xFF9DAEB0;
    private static final int[] SWATCHES={0xFFFFFF,0xD8C7A4,0xE5B85F,0xC0C8D0,
        0x131B23,0x8D1931,0xCF5536,0xC97A32,0xEBCB69,0x487240,0x28666E,0x244D8C,
        0x6D3188,0xBB669B,0x734C38,0x858D8C};
    private final boolean canSave;
    private HeraldryStudioRecipe.Recipe recipe;
    private final Deque<HeraldryStudioRecipe.Recipe> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private int selected=-1,activeColor=2,assetTab=0,assetPage=0,layerPage=0;
    private EditBox hex,presetName;
    private boolean dirty=true,dragging=false,resizing=false,dragWasChanged=false;
    private double startMx,startMy;
    private HeraldryStudioRecipe.Recipe beforeDrag;
    private HeraldryStudioRecipe.Layer startLayer;
    private ResourceLocation preview;
    private float zoom=1f;
    private String message="Drag a stamp to move it; right-drag to resize; Shift+wheel rotates.";

    private HeraldryStudioScreen(HeraldryStudioRecipe.Recipe initial,boolean canSave){
        super(Component.literal("Realmforge Heraldry Studio"));
        this.recipe=initial;this.canSave=canSave;
        this.selected=initial.layers().isEmpty()?-1:initial.layers().size()-1;
    }
    public static void open(String current,boolean leader){
        Minecraft.getInstance().setScreen(new HeraldryStudioScreen(
            HeraldryStudioRecipe.fromHeraldry(current),leader));
    }
    private int panelW(){return Math.min(940,width-12);}
    private int panelH(){return Math.min(610,height-12);}
    private int x(){return (width-panelW())/2;}
    private int y(){return (height-panelH())/2;}
    private int sideW(){return Math.max(164,Math.min(210,panelW()/4));}
    private int midX(){return x()+sideW()+10;}
    private int midW(){return panelW()-sideW()*2-20;}
    private int rightX(){return x()+panelW()-sideW();}
    private int artH(){return Math.min(374,Math.max(130,panelH()-123));}
    private int artW(){return Math.min((int)(artH()*2/3f*zoom),midW()-22);}
    private int artX(){return midX()+(midW()-artW())/2;}
    private int artY(){return y()+77+(Math.max(0,artH()-artW()*3/2))/2;}
    private int artVisibleH(){return Math.min(artH(),artW()*3/2);}
    private Path presetDir(){return Minecraft.getInstance().gameDirectory.toPath()
        .resolve("config").resolve("realmforge_heraldry_presets");}
    private static Component c(String s){return Component.literal(s);}
    private Button button(String label,int bx,int by,int bw,int bh,Button.OnPress action){
        return addRenderableWidget(Button.builder(c(label),action).bounds(bx,by,Math.max(20,bw),bh).build());
    }
    private HeraldryStudioRecipe.Layer layer(){return selected>=0&&selected<recipe.layers().size()?recipe.layers().get(selected):null;}
    private int currentColor(){return switch(activeColor){
        case 0->recipe.fieldColor();case 1->recipe.trimColor();
        case 3->recipe.hardware().poleColor();case 4->recipe.hardware().finialColor();
        default->layer()!=null?layer().color():recipe.fieldColor();
    };}
    private void push(){undo.addLast(recipe);if(undo.size()>40)undo.removeFirst();redo.clear();}
    private void changed(HeraldryStudioRecipe.Recipe next){
        if(next.equals(recipe))return;push();recipe=next;dirty=true;syncHex();
    }
    private void changeLayer(HeraldryStudioRecipe.Layer next){
        if(layer()==null)return;
        List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(recipe.layers());layers.set(selected,next);
        changed(recipe.withLayers(layers));
    }
    private void syncHex(){if(hex!=null)hex.setValue(String.format("#%06X",currentColor()));}
    private void refresh(){clearWidgets();init();}
    @Override protected void init(){
        int xx=x(),yy=y(),h=panelH(),leftSide=sideW(),right=rightX(),sw=sideW();
        button("Close",xx+8,yy+26,65,21,b->onClose());
        button("Undo",xx+82,yy+26,56,21,b->undo());
        button("Redo",xx+144,yy+26,56,21,b->redo());
        button("New",xx+207,yy+26,50,21,b->{changed(HeraldryStudioRecipe.starter());selected=0;refresh();});
        Button save=button("Apply To Kingdom",xx+panelW()-157,yy+26,148,21,b->save());save.active=canSave;
        button("Shape: "+recipe.shape(),midX()+5,yy+51,Math.max(75,midW()/3-7),21,
            b->{String next=cycle(HeraldryStudioRecipe.SHAPES,recipe.shape());
                changed(recipe.withBase(next,recipe.fabric(),recipe.trim(),recipe.fieldColor(),recipe.trimColor()));refresh();});
        button("Fabric: "+recipe.fabric(),midX()+midW()/3,yy+51,Math.max(75,midW()/3-6),21,
            b->{String next=cycle(HeraldryStudioRecipe.FABRICS,recipe.fabric());
                changed(recipe.withBase(recipe.shape(),next,recipe.trim(),recipe.fieldColor(),recipe.trimColor()));refresh();});
        button("Trim: "+recipe.trim(),midX()+2*midW()/3,yy+51,Math.max(75,midW()/3-5),21,
            b->{String next=cycle(HeraldryStudioRecipe.TRIMS,recipe.trim());
                changed(recipe.withBase(recipe.shape(),recipe.fabric(),next,recipe.fieldColor(),recipe.trimColor()));refresh();});
        // Asset palette, split into stamps, geometric fields and saved presets.
        int bw=(leftSide-17)/4;
        button("Stamps",xx+5,yy+55,bw,21,b->{assetTab=0;assetPage=0;refresh();});
        button("Shapes",xx+6+bw,yy+55,bw,21,b->{assetTab=1;assetPage=0;refresh();});
        button("Presets",xx+7+2*bw,yy+55,bw,21,b->{assetTab=2;assetPage=0;refresh();});
        button("Rod",xx+8+3*bw,yy+55,bw,21,b->{assetTab=3;assetPage=0;refresh();});
        List<String> choices=choices();
        int visible=Math.max(4,Math.min(10,(h-218)/25));
        assetPage=Math.min(assetPage,Math.max(0,(choices.size()-1)/visible));
        for(int n=0;n<visible;n++){
            int index=assetPage*visible+n;if(index>=choices.size())break;
            String name=choices.get(index);
            button((assetTab==0?"+ ":assetTab==1?"▣ ":assetTab==3?"• ":"★ ")+name,
                xx+9,yy+82+n*25,leftSide-18,22,b->{
                    if(assetTab==2)loadPreset(name);
                    else if(assetTab==3)setHardwareOption(name);
                    else addLayer(assetTab==0?HeraldryStudioRecipe.STAMP:HeraldryStudioRecipe.DRAWING,name);
                });
        }
        button("<",xx+10,yy+h-129,46,21,b->{assetPage=Math.max(0,assetPage-1);refresh();});
        button(">",xx+leftSide-57,yy+h-129,46,21,b->{assetPage++;refresh();});
        if(assetTab==3){
            int hw=(leftSide-24)/2;
            button("Pole ←",xx+10,yy+h-100,hw,21,b->adjustPole(0,-4));
            button("Pole →",xx+14+hw,yy+h-100,hw,21,b->adjustPole(0,4));
            button("Pole ↑",xx+10,yy+h-75,hw,21,b->adjustPole(1,-4));
            button("Pole ↓",xx+14+hw,yy+h-75,hw,21,b->adjustPole(1,4));
            button("Length −",xx+10,yy+h-50,hw,21,b->adjustPole(2,-5));
            button("Length +",xx+14+hw,yy+h-50,hw,21,b->adjustPole(2,5));
            button("Thin −",right+7,yy+h-140,sw/2-10,20,b->adjustPole(3,-10));
            button("Thick +",right+sw/2,yy+h-140,sw/2-7,20,b->adjustPole(3,10));
        }else{
        presetName=new EditBox(font,xx+10,yy+h-100,leftSide-20,19,c("Local preset name"));
        presetName.setMaxLength(32);presetName.setHint(c("Preset name (local)"));addRenderableWidget(presetName);
        button("Save Local Preset",xx+10,yy+h-73,leftSide-20,22,b->savePreset());
        button("Copy Design Code",xx+10,yy+h-46,leftSide-20,22,b->copy());
        }
        // Right-hand editable layer stack. Layer z-order is list order.
        int pageCount=Math.max(0,(recipe.layers().size()-1)/7);layerPage=Math.min(layerPage,pageCount);
        for(int n=0;n<7;n++){
            int index=layerPage*7+n;if(index>=recipe.layers().size())break;
            HeraldryStudioRecipe.Layer layer=recipe.layers().get(index);
            String title=(index==selected?"> ":"  ")+(layer.visible()?"":"[H] ")+layer.asset();
            button(title,right+7,yy+85+n*25,sw-14,22,b->{selected=index;activeColor=2;syncHex();refresh();});
        }
        button("<",right+6,yy+267,37,19,b->{layerPage=Math.max(0,layerPage-1);refresh();});
        button(">",right+sw-43,yy+267,37,19,b->{layerPage++;refresh();});
        int row=yy+292;int unit=(sw-15)/4;
        button("Up",right+6,row,unit,21,b->moveLayer(1));
        button("Down",right+7+unit,row,unit,21,b->moveLayer(-1));
        button("Copy",right+8+unit*2,row,unit,21,b->duplicate());
        button("Del",right+9+unit*3,row,unit-2,21,b->remove());
        row+=24;
        button("Hide/Show",right+6,row,sw/2-10,21,b->{if(layer()!=null)changeLayer(layer().withVisibility(!layer().visible()));refresh();});
        button("Flip X",right+sw/2,row,sw/2-7,21,b->{if(layer()!=null){
            changeLayer(layer().withFlipX(!layer().flipX()));} });
        row+=25;
        button("Tip -",right+7,row,sw/2-10,20,b->sizeTopper(-10));
        button("Tip +",right+sw/2,row,sw/2-7,20,b->sizeTopper(10));
        row+=23;
        int colorW=(sw-15)/5;
        String[] colorNames={"Field","Trim","Layer","Pole","Top"};
        for(int n=0;n<5;n++){
            int choice=n;
            button(colorNames[n],right+7+colorW*n,row,colorW-1,20,b->{activeColor=choice;syncHex();});
        }
        button("Hue -",right+7,yy+h-171,sw/2-10,21,b->hue(-15));
        button("Hue +",right+sw/2,yy+h-171,sw/2-7,21,b->hue(15));
        hex=new EditBox(font,right+7,yy+h-110,sw-67,20,c("#RRGGBB"));
        hex.setMaxLength(7);addRenderableWidget(hex);syncHex();
        button("Set",right+sw-57,yy+h-110,50,20,b->applyHex());
        button("Paste Design",right+7,yy+h-49,sw-14,21,b->paste());
    }
    private static String cycle(String[] values,String current){
        int index=Arrays.asList(values).indexOf(current);return values[(Math.max(0,index)+1)%values.length];
    }
    private List<String> choices(){
        if(assetTab==0){
            List<String> curated=new ArrayList<>();
            curated.addAll(Arrays.asList(HeraldryStudioRecipe.APPROVED_STAMPS));
            curated.addAll(Arrays.asList(HeraldryStudioRecipe.APPROVED_ACCESSORIES));
            return curated;
        }
        if(assetTab==1)return Arrays.asList(HeraldryStudioRecipe.DRAWINGS);
        if(assetTab==3){
            List<String> options=new ArrayList<>();
            for(String pole:HeraldryStudioRecipe.POLES)options.add("Pole: "+pole);
            for(String hanger:HeraldryStudioRecipe.HANGERS)options.add("Hanger: "+hanger);
            for(String finial:HeraldryStudioRecipe.FINIALS)options.add("Topper: "+finial);
            return options;
        }
        List<String> result=new ArrayList<>(List.of("Royal Lion","Silver Dragon"));
        try{
            if(Files.isDirectory(presetDir()))try(var stream=Files.list(presetDir())){
                stream.filter(p->p.getFileName().toString().endsWith(".rhd"))
                    .sorted(Comparator.comparing(Path::toString)).limit(120).forEach(p->{
                        String name=p.getFileName().toString();result.add(name.substring(0,name.length()-4));
                    });
            }
        }catch(IOException problem){message="Could not read local presets.";}
        return result;
    }
    private void setHardwareOption(String value){
        HeraldryStudioRecipe.Hardware h=recipe.hardware(),next=h;
        if(value.startsWith("Pole: "))next=h.withPole(value.substring(6));
        else if(value.startsWith("Hanger: "))next=h.withHanger(value.substring(8));
        else if(value.startsWith("Topper: "))next=h.withFinial(value.substring(8));
        if(!next.equals(h)){
            changed(recipe.withHardware(next));
            if(value.startsWith("Pole: "))activeColor=3;
            if(value.startsWith("Topper: "))activeColor=4;
            syncHex();message="Hardware updated: "+value;
        }
    }
    private void adjustPole(int what,int delta){
        var hw=recipe.hardware();
        int width=hw.poleWidth(),thickness=hw.poleThickness(),x=hw.poleOffsetX(),y=hw.poleOffsetY();
        switch(what){
            case 0->x=Math.max(-20,Math.min(20,x+delta));
            case 1->y=Math.max(-20,Math.min(20,y+delta));
            case 2->width=Math.max(65,Math.min(115,width+delta));
            case 3->thickness=Math.max(50,Math.min(160,thickness+delta));
            default->{return;}
        }
        changed(recipe.withHardware(hw.withPoleTransform(width,thickness,x,y)));
        message="Pole: "+width+"% long, "+thickness+"% thick, offset ("+x+", "+y+")";
    }
    private void sizeTopper(int delta){
        HeraldryStudioRecipe.Hardware h=recipe.hardware();
        int scale=Math.max(60,Math.min(160,h.scale()+delta));
        changed(recipe.withHardware(h.withScale(scale)));
        message="Topper size: "+scale+"%";
    }
    private void addLayer(int kind,String asset){
        if(recipe.layers().size()>=HeraldryStudioRecipe.MAX_LAYERS){message="Maximum of 24 layers reached.";return;}
        List<HeraldryStudioRecipe.Layer> next=new ArrayList<>(recipe.layers());
        boolean sticker=kind==HeraldryStudioRecipe.STAMP && asset.startsWith("accent_")
            && java.util.Arrays.asList(HeraldryStudioRecipe.APPROVED_ACCESSORIES).contains(asset);
        int[] p=sticker?HeraldryStudioRecipe.accessoryInitialPlacement(asset):null;
        next.add(new HeraldryStudioRecipe.Layer(kind,asset,
            p!=null?p[0]:500,p!=null?p[1]:500,
            p!=null?p[2]:(kind==HeraldryStudioRecipe.STAMP?670:1000),
            p!=null?p[3]:(kind==HeraldryStudioRecipe.STAMP?550:1000),
            p!=null?p[4]:0,0xE5BE68,true,false));
        changed(recipe.withLayers(next));selected=next.size()-1;activeColor=2;
        layerPage=selected/7;refresh();
    }
    private void moveLayer(int delta){
        if(layer()==null)return;int nextIndex=selected+delta;
        if(nextIndex<0||nextIndex>=recipe.layers().size())return;
        List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(recipe.layers());
        java.util.Collections.swap(layers,selected,nextIndex);changed(recipe.withLayers(layers));
        selected=nextIndex;layerPage=selected/7;refresh();
    }
    private void duplicate(){
        if(layer()==null||recipe.layers().size()>=HeraldryStudioRecipe.MAX_LAYERS)return;
        List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(recipe.layers());
        HeraldryStudioRecipe.Layer old=layer();
        layers.add(selected+1,old.withPosition(Math.min(1500,old.x()+35),Math.min(1500,old.y()+35)));
        changed(recipe.withLayers(layers));selected++;layerPage=selected/7;refresh();
    }
    private void remove(){
        if(layer()==null)return;List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(recipe.layers());
        layers.remove(selected);changed(recipe.withLayers(layers));selected=Math.min(selected,layers.size()-1);refresh();
    }
    private void undo(){
        if(undo.isEmpty())return;redo.addLast(recipe);recipe=undo.removeLast();
        selected=Math.min(selected,recipe.layers().size()-1);dirty=true;refresh();
    }
    private void redo(){
        if(redo.isEmpty())return;undo.addLast(recipe);recipe=redo.removeLast();
        selected=Math.min(selected,recipe.layers().size()-1);dirty=true;refresh();
    }
    private void changeColor(int color){
        if(activeColor==2&&layer()!=null)changeLayer(layer().withColor(color));
        else if(activeColor==3)changed(recipe.withHardware(recipe.hardware().withPoleColor(color)));
        else if(activeColor==4)changed(recipe.withHardware(recipe.hardware().withFinialColor(color)));
        else if(activeColor==1)changed(recipe.withBase(recipe.shape(),recipe.fabric(),recipe.trim(),recipe.fieldColor(),color));
        else changed(recipe.withBase(recipe.shape(),recipe.fabric(),recipe.trim(),color,recipe.trimColor()));
        syncHex();
    }
    private void applyHex(){
        String value=hex.getValue().trim();if(value.startsWith("#"))value=value.substring(1);
        if(!value.matches("[0-9a-fA-F]{6}")){message="Color must be #RRGGBB.";return;}
        changeColor(Integer.parseInt(value,16));message="Color updated.";
    }
    private void hue(int degrees){
        int rgb=currentColor();float[] hsb=Color.RGBtoHSB((rgb>>16)&255,(rgb>>8)&255,rgb&255,null);
        changeColor(Color.HSBtoRGB((hsb[0]+degrees/360f+1)%1,hsb[1],hsb[2])&0xFFFFFF);
    }
    private void save(){
        if(!canSave){message="Only a kingdom leader can save heraldry.";return;}
        PacketDistributor.sendToServer(new HeraldryStudioSavePayload(HeraldryStudioRecipe.encode(recipe)));
        message="Sent heraldry to the server for validation and saving.";
    }
    private void copy(){Minecraft.getInstance().keyboardHandler.setClipboard(HeraldryStudioRecipe.encode(recipe));
        message="Design code copied to clipboard.";}
    private void paste(){
        String code=Minecraft.getInstance().keyboardHandler.getClipboard().trim();
        HeraldryStudioRecipe.Recipe loaded=HeraldryStudioRecipe.decode(code);
        if(loaded==null){message="Clipboard is not a valid Realmforge design code.";return;}
        changed(loaded);selected=recipe.layers().size()-1;refresh();message="Design imported from clipboard.";
    }
    private void savePreset(){
        String name=presetName.getValue().trim();
        if(!name.matches("[A-Za-z0-9_-]{1,32}")){message="Preset names: 1-32 letters, digits, _ or -.";return;}
        try{
            Files.createDirectories(presetDir());
            Files.writeString(presetDir().resolve(name+".rhd"),HeraldryStudioRecipe.encode(recipe),StandardCharsets.UTF_8);
            message="Saved local preset: "+name;
            if(assetTab==2)refresh();
        }catch(IOException ex){message="Could not save local preset: "+ex.getMessage();}
    }
    private void loadPreset(String name){
        HeraldryStudioRecipe.Recipe loaded=null;
        if("Royal Lion".equals(name))loaded=HeraldryStudioRecipe.starter();
        else if("Silver Dragon".equals(name))loaded=new HeraldryStudioRecipe.Recipe(
            "swallowtail","brocade","gothic",0x193B77,0xB8C7D4,
            List.of(new HeraldryStudioRecipe.Layer(HeraldryStudioRecipe.STAMP,"dragon",
                500,465,735,620,0,0xD7DDE8,true,false)),
            new HeraldryStudioRecipe.Hardware("iron","dragon","rings",0xB0C4D8,0xDBE5F0,110));
        else if(name.matches("[A-Za-z0-9_-]{1,32}"))try{
            String data=Files.readString(presetDir().resolve(name+".rhd"),StandardCharsets.UTF_8);
            loaded=HeraldryStudioRecipe.decode(data.trim());
        }catch(IOException failure){message="Could not read preset.";}
        if(loaded==null){message="Preset is invalid.";return;}
        changed(loaded);selected=recipe.layers().size()-1;refresh();message="Loaded: "+name;
    }
    private static int wrapAngle(int angle){return Math.floorMod(angle+180,361)-180;}
    private boolean onCanvas(double mx,double my){return mx>=artX()&&mx<artX()+artW()
        &&my>=artY()&&my<artY()+artVisibleH();}
    private double nx(double mx){return (mx-artX())/(double)artW();}
    private double ny(double my){return (my-artY())/(double)artVisibleH();}
    private int hitLayer(double mx,double my){
        double u=nx(mx),v=ny(my);
        for(int i=recipe.layers().size()-1;i>=0;i--){
            HeraldryStudioRecipe.Layer l=recipe.layers().get(i);if(!l.visible())continue;
            double dx=u-l.x()/1000.,dy=v-l.y()/1000.;double rad=Math.toRadians(l.angle());
            double lx=(dx*Math.cos(rad)+dy*Math.sin(rad))/(l.width()/1000.);
            double ly=(-dx*Math.sin(rad)+dy*Math.cos(rad))/(l.height()/1000.);
            if(Math.abs(lx)<=.5&&Math.abs(ly)<=.5)return i;
        }
        return -1;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        if(button==0||button==1){
            if(onCanvas(mx,my)){
                if(button==0)selected=hitLayer(mx,my);
                if(layer()!=null){
                    dragging=true;resizing=button==1;dragWasChanged=false;beforeDrag=recipe;
                    startLayer=layer();startMx=mx;startMy=my;activeColor=2;
                }
                syncHex();refresh();return true;
            }
            // Clickable RGB swatch palette on right panel.
            int sw=sideW(),right=rightX(),startY=y()+panelH()-145;
            if(mx>=right+7&&mx<right+sw-7&&my>=startY&&my<startY+30){
                int col=(int)((mx-(right+7))*8/(sw-14));int row=(int)((my-startY)/15);
                int index=Math.min(15,Math.max(0,row*8+col));changeColor(SWATCHES[index]);return true;
            }
        }
        return false;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(dragging&&layer()!=null){
            int ddx=(int)Math.round((mx-startMx)*1000/artW());
            int ddy=(int)Math.round((my-startMy)*1000/artVisibleH());
            if(ddx==0&&ddy==0)return true;
            HeraldryStudioRecipe.Layer changedLayer;
            if(resizing){
                changedLayer=startLayer.withSize(Math.max(10,Math.min(2200,startLayer.width()+ddx*2)),
                    Math.max(10,Math.min(2200,startLayer.height()+ddy*2)));
            }else{
                int x=Math.max(-500,Math.min(1500,startLayer.x()+ddx));
                int y=Math.max(-500,Math.min(1500,startLayer.y()+ddy));
                // Snap to the standard center, unless Shift is held.
                if(!hasShiftDown()){if(Math.abs(x-500)<13)x=500;if(Math.abs(y-500)<13)y=500;}
                changedLayer=startLayer.withPosition(x,y);
            }
            if(!changedLayer.equals(layer())){
                if(!dragWasChanged){undo.addLast(beforeDrag);if(undo.size()>40)undo.removeFirst();redo.clear();}
                List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(recipe.layers());
                layers.set(selected,changedLayer);recipe=recipe.withLayers(layers);dragWasChanged=true;dirty=true;
            }
            return true;
        }
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(dragging){dragging=false;resizing=false;return true;}
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(onCanvas(mx,my)&&sy!=0){
            if(hasShiftDown()&&layer()!=null){
                changeLayer(layer().withAngle(wrapAngle(layer().angle()+(int)Math.signum(sy)*15)));
            }else zoom=Math.max(.55f,Math.min(1.4f,zoom+.1f*(float)Math.signum(sy)));
            return true;
        }
        if(sy!=0){assetPage=Math.max(0,assetPage-(int)Math.signum(sy));refresh();return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(hasControlDown()&&key==GLFW.GLFW_KEY_Z){undo();return true;}
        if(hasControlDown()&&key==GLFW.GLFW_KEY_Y){redo();return true;}
        if(hasControlDown()&&key==GLFW.GLFW_KEY_S){save();return true;}
        if(key==GLFW.GLFW_KEY_DELETE&&layer()!=null&&getFocused()!=hex&&getFocused()!=presetName){remove();return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose(){HeraldryStudioTextureCache.clearPreview();DiplomacyScreen.resumeFromHeraldry();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt){
        renderBackground(g,mouseX,mouseY,dt);
        int xx=x(),yy=y(),w=panelW(),h=panelH(),rx=rightX();
        g.fill(xx-1,yy-1,xx+w+1,yy+h+1,BORDER);
        g.fill(xx,yy,xx+w,yy+h,PANEL);
        g.fill(xx,yy,xx+w,yy+22,0xFF334143);
        g.fill(xx+2,yy+51,xx+sideW(),yy+h-5,SIDE);
        g.fill(rx,yy+51,xx+w-2,yy+h-5,SIDE);
        g.drawString(font,"REALMFORGE  |  HERALDRY STUDIO",xx+9,yy+7,GOLD,false);
        g.drawString(font,"ASSET LIBRARY",xx+11,yy+80-15,GOLD,false);
        g.drawString(font,"LAYER STACK  (bottom → top)",rx+9,yy+76,GOLD,false);
        var hw=recipe.hardware();
        g.drawString(font,"Pole: "+hw.pole()+" | Topper: "+hw.finial()+" ("+hw.scale()+"%)",
            midX()+8,yy+h-32,MUTED,false);
        g.drawString(font,""+recipe.layers().size()+" / 24 layers",rx+9,yy+59,MUTED,false);
        g.drawString(font,"COLOR  "+(activeColor==0?"FABRIC":activeColor==1?"TRIM":
            activeColor==3?"POLE":activeColor==4?"TOPPER":"SELECTED LAYER"),
            rx+8,yy+h-193,GOLD,false);
        if(dirty||preview==null){
            try{preview=HeraldryStudioTextureCache.preview(Minecraft.getInstance(),recipe);message=message==null?"":message;}
            catch(RuntimeException failure){message="Preview unavailable: "+failure.getMessage();preview=null;}
            dirty=false;
        }
        int px=artX(),py=artY(),pw=artW(),ph=artVisibleH();
        g.fill(px-4,py-4,px+pw+4,py+ph+4,BORDER);
        // dark checkerboard makes the transparent cut of each banner obvious.
        g.fill(px,py,px+pw,py+ph,0xFF2B3239);
        for(int y=0;y<ph;y+=16)for(int x=0;x<pw;x+=16)
            if((((x/16)+(y/16))&1)==0)g.fill(px+x,py+y,Math.min(px+pw,px+x+16),Math.min(py+ph,py+y+16),0xFF40454A);
        if(preview!=null)g.blit(preview,px,py,pw,ph,0,0,256,384,256,384);
        HeraldryStudioRecipe.Layer selectedLayer=layer();
        if(selectedLayer!=null){
            double centerX=px+pw*selectedLayer.x()/1000.,centerY=py+ph*selectedLayer.y()/1000.;
            int fw=(int)Math.round(pw*selectedLayer.width()/1000.),fh=(int)Math.round(ph*selectedLayer.height()/1000.);
            int lx=(int)centerX-fw/2,ly=(int)centerY-fh/2;
            g.hLine(lx,lx+fw,ly,0xFFD6CC91);g.hLine(lx,lx+fw,ly+fh,0xFFD6CC91);
            g.vLine(lx,ly,ly+fh,0xFFD6CC91);g.vLine(lx+fw,ly,ly+fh,0xFFD6CC91);
            g.fill(lx+fw-3,ly+fh-3,lx+fw+4,ly+fh+4,0xFFF1D077);
        }
        int palY=yy+h-145,palW=(sideW()-14)/8;
        for(int i=0;i<SWATCHES.length;i++){
            int qx=rx+7+(i%8)*palW,qy=palY+(i/8)*15;
            g.fill(qx,qy,qx+palW-2,qy+13,0xFF000000|SWATCHES[i]);
        }
        g.drawString(font,message==null?"":font.plainSubstrByWidth(message,w-20),xx+9,yy+h-13,TEXT,false);
        super.render(g,mouseX,mouseY,dt);
    }
}
