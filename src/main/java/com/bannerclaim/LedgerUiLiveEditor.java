package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One unified, client-only visual editor for every Realmforge ledger screen.
 * Layouts are isolated by screen + active tab/subpage, never by a label that
 * happens to be repeated on multiple screens. Does not mutate server data.
 */
public final class LedgerUiLiveEditor {
    public enum Tool { SELECT, TEXT, LINE, RECTANGLE, CIRCLE, TRIANGLE, IMAGE }
    private record WidgetHit(String id,AbstractWidget widget,int x,int y,int w,int h){}
    private record PanelHit(String id,int x,int y,int w,int h){}
    public record TextHit(String id,String content,int x,int y,int w,int h){}
    public record Frame(int x,int y,int w,int h){}
    private record Snapshot(String scope,JsonObject before,JsonObject after){}
    private static final LedgerUiLiveEditor SHARED=new LedgerUiLiveEditor();
    public static LedgerUiLiveEditor shared(){return SHARED;}
    private LedgerUiLiveEditor(){}
    /** Backward-compatible construction; new screens use shared(). */
    public LedgerUiLiveEditor(String ignored){}

    private final List<WidgetHit> widgets=new ArrayList<>();
    private final List<PanelHit> panels=new ArrayList<>();
    private final List<TextHit> labels=new ArrayList<>();
    private final Map<String,Integer> textOccurrences=new HashMap<>();
    private final Map<String,Integer> panelOccurrences=new HashMap<>();
    private final IdentityHashMap<AbstractWidget,String> applied=new IdentityHashMap<>();
    private final IdentityHashMap<AbstractWidget,String> widgetIds=new IdentityHashMap<>();
    private final IdentityHashMap<AbstractWidget,Frame> widgetDefaults=new IdentityHashMap<>();
    private final Map<String,Frame> panelDefaults=new HashMap<>();
    private final Deque<Snapshot> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private Screen screen;
    private String scope="";
    private boolean editing,dragging,resizing,contextOpen,pickerOpen,fill=true,snap=true;
    private int grid=8,stroke=2,mouseDownX,mouseDownY,startX,startY,startW,startH;
    private String selected="";
    private final LinkedHashSet<String> selection=new LinkedHashSet<>();
    private final Map<String,Frame> dragOrigins=new LinkedHashMap<>();
    private Frame groupStart;
    private boolean resizingGroup;
    private final JsonArray clipboard=new JsonArray();
    private JsonObject styleClipboard;
    private int clipboardX,clipboardY,pasteCount;
    private Frame frame,frameDefault;
    private Tool tool=Tool.SELECT;
    private int contextX,contextY,color=0xFFAA7145,pickerX,pickerY,pickerChannel=0,colorTarget=0;
    private float hue=0.09f;
    private String status="";
    private long lastClickTime;
    private String lastClicked="";
    private JsonObject dragBefore;

    public boolean editing(){return SHARED.editing;}
    public void editing(boolean enabled){
        if(!enabled&&SHARED.editing&&SHARED.dragging)SHARED.onRelease(0);
        SHARED.editing=enabled;SHARED.dragging=false;SHARED.resizing=false;
        SHARED.contextOpen=false;SHARED.pickerOpen=false;LedgerUiPreferences.save();
    }
    public void sync(Screen s){SHARED.attach(s);}
    public void draw(GuiGraphics g,int mx,int my){/* Global Render.Post owns the overlay, not individual screens. */}
    public boolean click(Screen parent,double x,double y,int button){return SHARED.onClick(parent,x,y,button);}
    public boolean drag(double x,double y,int button){return SHARED.onDrag(x,y,button);}
    public boolean release(int button){return SHARED.onRelease(button);}

    public static boolean supports(Screen s){
        if(s==null)return false;
        String name=s.getClass().getName();
        return name.startsWith("com.bannerclaim.")&&name.endsWith("Screen")
            &&!(s instanceof LedgerUiElementSettingsScreen)
            &&!(s instanceof LedgerUiStudioInspectorScreen)
            &&!(s instanceof LedgerUiStudioPaperScreen)
            &&!(s instanceof LedgerUiStudioImageCatalogueScreen);
    }
    /** Page identity: only visible / meaningful active subpages enter the scope. */
    public static String scopeFor(Screen s){
        StringBuilder id=new StringBuilder(s.getClass().getSimpleName());
        if(s instanceof LedgerScreen){
            int tab=fieldNumber(s,"tab",0);
            id.append("/tab=").append(tab);
            if(tab==0){
                id.append("/land=").append(fieldNumber(s,"landTab",0));
                boolean upgrade=fieldBool(s,"upgradesOpen",false);
                id.append("/upgrades=").append(upgrade);
                if(upgrade)id.append("/type=").append(fieldString(s,"upgradePage",""));
                else id.append("/page=").append(fieldNumber(s,"page",0));
            }else if(tab==1)id.append("/page=").append(fieldNumber(s,"page",0));
            else if(tab==2){
                boolean intrigue=fieldBool(s,"intrigueOpen",false);
                id.append("/intrigue=").append(intrigue);
                if(intrigue)id.append("/operation=").append(fieldNumber(s,"intriguePage",0));
            }
        }else if(s instanceof FactionLedgerWorkshopScreen){
            int page=fieldNumber(s,"page",0);
            id.append("/page=").append(page);
            if(page==2)id.append("/equipment=").append(fieldNumber(s,"equipPage",0));
        }else{
            for(String field:new String[]{"tab","page","relationsView"}){
                Object value=fieldValue(s,field);
                if(value!=null)id.append('/').append(field).append('=').append(value);
            }
        }
        return id.toString();
    }
    private static Object fieldValue(Screen s,String field){
        try{var member=s.getClass().getDeclaredField(field);member.setAccessible(true);
            return member.get(s);
        }catch(ReflectiveOperationException|RuntimeException ignored){return null;}
    }
    private static int fieldNumber(Screen s,String field,int fallback){
        Object val=fieldValue(s,field);return val instanceof Number number?number.intValue():fallback;
    }
    private static boolean fieldBool(Screen s,String field,boolean fallback){
        Object val=fieldValue(s,field);return val instanceof Boolean b?b:fallback;
    }
    private static String fieldString(Screen s,String field,String fallback){
        Object val=fieldValue(s,field);return val instanceof String value?value:fallback;
    }
    private static int n(JsonObject j,String key,int fallback){try{return j.has(key)?j.get(key).getAsInt():fallback;}catch(Exception ex){return fallback;}}
    private static boolean b(JsonObject j,String key,boolean fallback){try{return j.has(key)?j.get(key).getAsBoolean():fallback;}catch(Exception ex){return fallback;}}
    public static String s(JsonObject j,String key,String fallback){try{return j.has(key)?j.get(key).getAsString():fallback;}catch(Exception ex){return fallback;}}
    private static JsonObject child(JsonObject root,String id){return root.has(id)&&root.get(id).isJsonObject()?root.getAsJsonObject(id):new JsonObject();}
    public JsonObject properties(String id){return child(LedgerUiPreferences.layout(scope),id);}
    public JsonObject widgetAppearance(AbstractWidget widget){
        String id=widgetIds.get(widget);
        return id==null?new JsonObject():properties(id);
    }
    public String selected(){return selected;}
    public String scope(){return scope;}
    public Tool tool(){return tool;}
    public boolean snap(){return snap;}
    public int grid(){return grid;}
    private int round(int pos){return snap?Math.round(pos/(float)grid)*grid:pos;}

    public void attach(Screen s){
        if(!supports(s))return;
        String nextScope=scopeFor(s);
        boolean changed=screen!=s||!scope.equals(nextScope);
        screen=s;scope=nextScope;
        labels.clear();textOccurrences.clear();panels.clear();panelOccurrences.clear();
        if(changed){
            // Restore old page geometry before attaching a new tab. Reused widget
            // instances must never carry a previous page's saved offsets.
            for(WidgetHit previous:widgets){
                AbstractWidget w=previous.widget();
                w.setX(previous.x());w.setY(previous.y());
                w.setWidth(Math.max(22,previous.w()));w.setHeight(Math.max(16,previous.h()));
            }
            selected="";selection.clear();dragOrigins.clear();
            contextOpen=false;pickerOpen=false;dragging=false;
            applied.clear();widgetIds.clear();widgetDefaults.clear();panelDefaults.clear();
        }
        widgets.clear();panels.clear();frame=null;frameDefault=null;
        Map<String,Integer> counter=new HashMap<>();
        JsonObject layout=LedgerUiPreferences.layout(scope);
        for(GuiEventListener listener:s.children()){
            if(!(listener instanceof AbstractWidget w))continue;
            String label=w.getMessage().getString();
            int colon=label.indexOf(':');if(colon>0)label=label.substring(0,colon);
            label=label.replaceAll("\\s+"," ").trim();
            String defaultId="widget/"+label+"#"+counter.merge(label,1,Integer::sum);
            String id=widgetIds.computeIfAbsent(w,unused->defaultId);
            widgetDefaults.computeIfAbsent(w,unused->new Frame(w.getX(),w.getY(),w.getWidth(),w.getHeight()));
            if(!scope.equals(applied.get(w))){
                int bx=w.getX(),by=w.getY(),bw=w.getWidth(),bh=w.getHeight();
                JsonObject edit=child(layout,id);
                w.setX(bx+n(edit,"dx",0));w.setY(by+n(edit,"dy",0));
                w.setWidth(Math.max(22,bw+n(edit,"dw",0)));w.setHeight(Math.max(16,bh+n(edit,"dh",0)));
                if(w instanceof LedgerUi.StyledButton styled){
                    if(edit.has("label"))styled.setMessage(Component.literal(s(edit,"label",label)));
                    if(edit.has("tone"))try{styled.tone(LedgerUi.Tone.valueOf(s(edit,"tone","STANDARD")));}catch(IllegalArgumentException ignored){}
                    styled.studioColors(n(edit,"bg",-1),n(edit,"border",-1),n(edit,"textColor",-1));
                    styled.studioType(n(edit,"scale",100),s(edit,"font","minecraft:default"));
                    styled.studioLayer(n(edit,"z",0));
                    styled.studioNineSlice(b(edit,"nineSlice",false));
                    // No saved image override means keep the native themed button skin.
                    // Clearing it here used to erase every default image during the first render.
                    String normal=s(edit,"assetId",""),hover=s(edit,"assetHover",""),
                        pressed=s(edit,"assetPressed",""),disabled=s(edit,"assetDisabled","");
                    if(LedgerUiStudioAssets.available(normal)||LedgerUiStudioAssets.available(hover)
                        ||LedgerUiStudioAssets.available(pressed)||LedgerUiStudioAssets.available(disabled))
                        styled.studioImages(normal,hover,pressed,disabled);
                }
                applied.put(w,scope);
            }
            Frame base=widgetDefaults.get(w);
            widgets.add(new WidgetHit(id,w,base.x(),base.y(),base.w(),base.h()));
        }
    }
    /** The physical book frame is a selectable, resizable UI Studio element too. */
    public Frame registerBackground(int x,int y,int w,int h){
        if(!supports(screen))return new Frame(x,y,w,h);
        frameDefault=new Frame(x,y,w,h);
        JsonObject props=properties("background/frame");
        frame=new Frame(x+n(props,"dx",0),y+n(props,"dy",0),
            Math.max(150,w+n(props,"dw",0)),Math.max(100,h+n(props,"dh",0)));
        return frame;
    }
    /** Individual parchment surfaces inside the ledger are editable too. */
    public Frame registerPanel(String site,int x,int y,int w,int h){
        if(!supports(screen))return new Frame(x,y,w,h);
        String id="panel/"+site+"#"+panelOccurrences.merge(site,1,Integer::sum);
        panelDefaults.putIfAbsent(id,new Frame(x,y,w,h));
        JsonObject props=properties(id);
        Frame adjusted=new Frame(x+n(props,"dx",0),y+n(props,"dy",0),
            Math.max(20,w+n(props,"dw",0)),Math.max(20,h+n(props,"dh",0)));
        panels.add(new PanelHit(id,adjusted.x(),adjusted.y(),adjusted.w(),adjusted.h()));
        return adjusted;
    }
    public int panelCount(String site){return panelOccurrences.getOrDefault(site,0);}    
    public String panelIdForCurrentOccurrence(String site){return "panel/"+site+"#"+panelCount(site);}    
    /** Called by the text renderer for every text draw command in every Ledger menu. */
    public String textId(String site){return "text/"+site+"#"+textOccurrences.merge(site,1,Integer::sum);}
    public JsonObject registerText(String id,String content,int x,int y,int pixelWidth,int height){
        JsonObject obj=properties(id);
        int scale=Math.max(50,Math.min(400,n(obj,"scale",100)));
        int tx=x+n(obj,"dx",0),ty=y+n(obj,"dy",0);
        labels.add(new TextHit(id,content,tx,ty,Math.max(6,pixelWidth*scale/100),Math.max(8,height*scale/100)));
        return obj;
    }

    /**
     * Read-only diagnostic snapshot of the rendered UI; used by the F8 visual QA capture.
     * Capture after the screen render so text and panel coordinates are current.
     */
    public JsonObject diagnosticSnapshot(Screen target){
        JsonObject result=new JsonObject();
        result.addProperty("scope",scope);
        result.addProperty("screen",target.getClass().getSimpleName());
        result.addProperty("screenWidth",target.width);
        result.addProperty("screenHeight",target.height);
        result.addProperty("windowScalePercent",LedgerUiStudioWindow.percent(target));
        result.addProperty("editorActive",editing);
        JsonArray widgetsData=new JsonArray(),textsData=new JsonArray(),panelsData=new JsonArray(),warnings=new JsonArray();
        result.add("widgets",widgetsData);result.add("text",textsData);
        result.add("panels",panelsData);result.add("warnings",warnings);
        Frame book=frame;
        if(book!=null){JsonObject b=new JsonObject();
            b.addProperty("x",book.x());b.addProperty("y",book.y());
            b.addProperty("width",book.w());b.addProperty("height",book.h());result.add("book",b);}
        List<WidgetHit> visible=new ArrayList<>();
        for(WidgetHit hit:widgets){
            AbstractWidget widget=hit.widget();
            if(!widget.visible||widget.getWidth()<1||widget.getHeight()<1)continue;
            visible.add(hit);
            JsonObject entry=qaRect(hit.id(),widget.getX(),widget.getY(),widget.getWidth(),widget.getHeight());
            entry.addProperty("label",widget.getMessage().getString());
            entry.addProperty("active",widget.active);
            widgetsData.add(entry);
            qaBounds(warnings,"Widget "+hit.id(),widget.getX(),widget.getY(),widget.getWidth(),widget.getHeight(),target.width,target.height);
            if(book!=null&&widget.getY()>book.y()+60&&!within(book,widget.getX(),widget.getY(),widget.getWidth(),widget.getHeight()))
                warnings.add("Widget outside ledger book: "+hit.id());
        }
        for(int a=0;a<visible.size();a++)for(int b=a+1;b<visible.size();b++){
            AbstractWidget first=visible.get(a).widget(),second=visible.get(b).widget();
            int overlapW=Math.min(first.getX()+first.getWidth(),second.getX()+second.getWidth())-Math.max(first.getX(),second.getX());
            int overlapH=Math.min(first.getY()+first.getHeight(),second.getY()+second.getHeight())-Math.max(first.getY(),second.getY());
            if(overlapW>=5&&overlapH>=5)
                warnings.add("Overlapping widgets: "+visible.get(a).id()+" and "+visible.get(b).id()
                    +" ("+overlapW+"x"+overlapH+")");
        }
        for(TextHit text:labels){
            JsonObject entry=qaRect(text.id(),text.x(),text.y(),text.w(),text.h());
            entry.addProperty("content",text.content());textsData.add(entry);
            qaBounds(warnings,"Text "+text.id(),text.x(),text.y(),text.w(),text.h(),target.width,target.height);
        }
        for(int a=0;a<labels.size();a++)for(int b=a+1;b<labels.size();b++){
            TextHit first=labels.get(a),second=labels.get(b);
            int overlapW=Math.min(first.x()+first.w(),second.x()+second.w())-Math.max(first.x(),second.x());
            int overlapH=Math.min(first.y()+first.h(),second.y()+second.h())-Math.max(first.y(),second.y());
            if(overlapW>=7&&overlapH>=6)
                warnings.add("Overlapping text: "+first.id()+" / "+second.id());
        }
        for(PanelHit p:panels)panelsData.add(qaRect(p.id(),p.x(),p.y(),p.w(),p.h()));
        result.addProperty("visibleWidgetCount",visible.size());
        result.addProperty("textCount",labels.size());
        result.addProperty("warningCount",warnings.size());
        result.addProperty("note","Warnings are heuristics; inspect the screenshot to confirm real issues.");
        return result;
    }
    private static JsonObject qaRect(String id,int x,int y,int w,int h){
        JsonObject obj=new JsonObject();obj.addProperty("id",id);obj.addProperty("x",x);
        obj.addProperty("y",y);obj.addProperty("width",w);obj.addProperty("height",h);return obj;
    }
    private static boolean within(Frame f,int x,int y,int w,int h){
        return x>=f.x()&&y>=f.y()&&x+w<=f.x()+f.w()&&y+h<=f.y()+f.h();
    }
    private static void qaBounds(JsonArray warnings,String name,int x,int y,int w,int h,int width,int height){
        if(x<0||y<0||x+w>width||y+h>height)warnings.add(name+" is clipped by the screen");
    }

    /** Current page's physical book or union of registered panels, for its resize grip. */
    public Frame resizeBounds(Screen forScreen){
        if(frame!=null)return frame;
        int left=Integer.MAX_VALUE,top=Integer.MAX_VALUE,right=Integer.MIN_VALUE,bottom=Integer.MIN_VALUE;
        for(PanelHit p:panels){
            left=Math.min(left,p.x());top=Math.min(top,p.y());
            right=Math.max(right,p.x()+p.w());bottom=Math.max(bottom,p.y()+p.h());
        }
        if(left==Integer.MAX_VALUE){
            for(WidgetHit hit:widgets){
                AbstractWidget w=hit.widget();if(!w.visible)continue;
                left=Math.min(left,w.getX());top=Math.min(top,w.getY());
                right=Math.max(right,w.getX()+w.getWidth());bottom=Math.max(bottom,w.getY()+w.getHeight());
            }
        }
        if(left==Integer.MAX_VALUE){
            int w=Math.min(forScreen.width-16,720);
            return new Frame((forScreen.width-w)/2,8,w,forScreen.height-16);
        }
        return new Frame(Math.max(0,left),Math.max(0,top),Math.max(120,right-left),Math.max(80,bottom-top));
    }
    private WidgetHit widgetAt(double x,double y){
        for(int i=widgets.size()-1;i>=0;i--){WidgetHit hit=widgets.get(i);AbstractWidget w=hit.widget();
            if(w.visible && w.getWidth()>0 && w.getHeight()>0
                && x>=w.getX()-2&&x<=w.getX()+w.getWidth()+2&&y>=w.getY()-2&&y<=w.getY()+w.getHeight()+2)return hit;
        }return null;
    }
    private PanelHit panelAt(double x,double y){
        for(int i=panels.size()-1;i>=0;i--){PanelHit p=panels.get(i);
            if(x>=p.x()-2&&x<=p.x()+p.w()+2&&y>=p.y()-2&&y<=p.y()+p.h()+2)return p;
        }return null;
    }
    private String at(double x,double y){
        // Native widgets on top of painted text, custom artwork on top of everything.
        String shape=shapeAt(x,y);if(!shape.isEmpty())return shape;
        WidgetHit w=widgetAt(x,y);if(w!=null)return w.id();
        for(int i=labels.size()-1;i>=0;i--){TextHit t=labels.get(i);
            if(x>=t.x()-2&&x<=t.x()+t.w()+2&&y>=t.y()-3&&y<=t.y()+t.h()+3)return t.id();
        }
        PanelHit p=panelAt(x,y);if(p!=null)return p.id();
        if(frame!=null&&inside(x,y,frame.x(),frame.y(),frame.w(),frame.h()))return "background/frame";
        return "";
    }
    private String shapeAt(double x,double y){
        List<JsonObject> sorted=new ArrayList<>();
        for(JsonElement e:shapes())if(e.isJsonObject())sorted.add(e.getAsJsonObject());
        sorted.sort(Comparator.comparingInt(item->n(item,"z",0)));
        for(int i=sorted.size()-1;i>=0;i--){JsonObject item=sorted.get(i);
            int sx=n(item,"x",0),sy=n(item,"y",0),w=n(item,"w",30),h=n(item,"h",30);
            int tx="LINE".equals(s(item,"kind",""))?n(item,"x2",sx+w):sx+w;
            int ty="LINE".equals(s(item,"kind",""))?n(item,"y2",sy+h):sy+h;
            if(x>=Math.min(sx,tx)-5&&x<=Math.max(sx,tx)+5
                &&y>=Math.min(sy,ty)-5&&y<=Math.max(sy,ty)+5)return "shape/"+s(item,"id","");
        }return "";
    }
    private JsonArray shapes(){JsonObject page=LedgerUiPreferences.layout(scope);if(!page.has("shapes")||!page.get("shapes").isJsonArray())page.add("shapes",new JsonArray());return page.getAsJsonArray("shapes");}
    JsonObject shape(String id){
        for(JsonElement e:shapes()){JsonObject item=e.getAsJsonObject();if(("shape/"+s(item,"id","")).equals(id))return item;}
        return null;
    }
    private boolean inside(double x,double y,int ax,int ay,int width,int height){return x>=ax&&y>=ay&&x<ax+width&&y<ay+height;}
    public boolean onClick(Screen parent,double mx,double my,int button){
        if(!editing)return false;
        if(pickerOpen){pickerClick(mx,my,button);return true;}
        if(contextOpen){contextClick(parent,mx,my,button);return true;}
        int right=parent.width;
        if(inside(mx,my,right-136,6,128,23)){
            editing(false);status="Layout applied and saved";return true;
        }
        if(inside(mx,my,right-245,6,102,23)){
            try{LedgerUiStudioExport.export();status="Exported UI resource pack";}
            catch(Exception ex){status="Export failed: "+ex.getMessage();}
            return true;
        }
        if(button==1){
            String hit=at(mx,my);
            if(!hit.isBlank()&&!selection.contains(hit)){
                // Right-clicking spare parchment should not drop a Ctrl-click group.
                if(!hit.equals("background/frame")||selection.isEmpty())selectOnly(hit);
            }
            contextX=(int)mx;contextY=(int)my;contextOpen=true;return true;
        }
        if(button!=0)return true;
        if(tool!=Tool.SELECT){
            dragBefore=LedgerUiPreferences.layout(scope).deepCopy();
            if(tool==Tool.TEXT||tool==Tool.IMAGE){
                JsonObject item=new JsonObject();item.addProperty("id",UUID.randomUUID().toString().substring(0,8));
                item.addProperty("kind",tool.name());item.addProperty("x",round((int)mx));item.addProperty("y",round((int)my));
                item.addProperty("w",120);item.addProperty("h",18);item.addProperty("label","New text");
                item.addProperty("color",color);item.addProperty("fill",true);item.addProperty("stroke",1);item.addProperty("z",10);
                shapes().add(item);selectOnly("shape/"+s(item,"id",""));commit(dragBefore);
                boolean wasImage=tool==Tool.IMAGE;
                tool=Tool.SELECT;
                if(wasImage)openImageCatalogue(parent,selected,true);
                else inspect(parent);
                return true;
            }
            JsonObject item=new JsonObject();item.addProperty("id",UUID.randomUUID().toString().substring(0,8));
            item.addProperty("kind",tool.name());item.addProperty("x",round((int)mx));item.addProperty("y",round((int)my));
            item.addProperty("w",tool==Tool.LINE?0:8);item.addProperty("h",tool==Tool.LINE?0:8);
            if(tool==Tool.LINE){item.addProperty("x2",round((int)mx));item.addProperty("y2",round((int)my));}
            item.addProperty("color",color);
            item.addProperty("border",0xFF392A1D);item.addProperty("fill",fill);item.addProperty("stroke",stroke);item.addProperty("z",0);
            shapes().add(item);selectOnly("shape/"+s(item,"id",""));tool=Tool.SELECT;
            dragging=true;resizing=true;mouseDownX=(int)mx;mouseDownY=(int)my;
            startX=n(item,"x",0);startY=n(item,"y",0);startW=8;startH=8;return true;
        }
        if(selection.size()>1){
            Frame group=boundsOfSelection();
            if(group!=null&&inside(mx,my,group.x()+group.w()-10,group.y()+group.h()-10,18,18)){
                dragBefore=LedgerUiPreferences.layout(scope).deepCopy();
                dragging=true;resizing=true;resizingGroup=true;
                mouseDownX=(int)mx;mouseDownY=(int)my;
                captureDragOrigins();groupStart=boundsOfSelection();
                return true;
            }
        }
        String hit=at(mx,my);
        if(Screen.hasControlDown()){
            // Ctrl-click toggles a single element without starting a drag.
            if(!hit.isBlank()){
                if(!selection.remove(hit)){selection.add(hit);selected=hit;}
                else selected=selection.isEmpty()?"":selection.iterator().next();
            }
            return true;
        }
        if(hit.isEmpty()){selectOnly("");return true;}
        if(!selection.contains(hit))selectOnly(hit);
        else selected=hit;
        long now=System.currentTimeMillis();
        if(lastClicked.equals(hit)&&now-lastClickTime<=380){lastClicked="";inspect(parent);return true;}
        lastClicked=hit;lastClickTime=now;
        dragBefore=LedgerUiPreferences.layout(scope).deepCopy();
        resizingGroup=false;groupStart=null;
        dragging=true;mouseDownX=(int)mx;mouseDownY=(int)my;
        captureDragOrigins();
        if(hit.equals("background/frame")){
            if(frame==null)return true;
            startX=frame.x();startY=frame.y();startW=frame.w();startH=frame.h();
        }else if(hit.startsWith("widget/")){
            WidgetHit w=widgetById(hit);if(w==null)return true;
            startX=w.widget().getX();startY=w.widget().getY();startW=w.widget().getWidth();startH=w.widget().getHeight();
        }else if(hit.startsWith("shape/")){
            JsonObject item=shape(hit);if(item==null)return true;
            startX=n(item,"x",0);startY=n(item,"y",0);
            startW="LINE".equals(s(item,"kind",""))?n(item,"x2",startX)-startX:n(item,"w",30);
            startH="LINE".equals(s(item,"kind",""))?n(item,"y2",startY)-startY:n(item,"h",30);
        }else if(hit.startsWith("panel/")){
            PanelHit p=panelById(hit);if(p==null)return true;
            startX=p.x();startY=p.y();startW=p.w();startH=p.h();
        }else{
            JsonObject obj=properties(hit);
            TextHit t=textById(hit);if(t==null)return true;
            startX=n(obj,"dx",0);startY=n(obj,"dy",0);startW=t.w();startH=t.h();
        }
        resizing=selection.size()==1&&(int)mx>=Math.max(startX,startX+startW)-9
            &&(int)my>=Math.max(startY,startY+startH)-9;
        if(hit.startsWith("text/"))resizing=false;
        return true;
    }
    private void selectOnly(String id){
        selection.clear();selected=id;
        if(!id.isBlank())selection.add(id);
    }
    private void captureDragOrigins(){
        dragOrigins.clear();
        for(String id:selection){
            if(id.equals("background/frame")&&frame!=null)dragOrigins.put(id,frame);
            else if(id.startsWith("widget/")){
                WidgetHit hit=widgetById(id);
                if(hit!=null){AbstractWidget w=hit.widget();
                    dragOrigins.put(id,new Frame(w.getX(),w.getY(),w.getWidth(),w.getHeight()));}
            }else if(id.startsWith("shape/")){
                JsonObject sh=shape(id);
                if(sh!=null){int x=n(sh,"x",0),y=n(sh,"y",0);
                    int w="LINE".equals(s(sh,"kind",""))?n(sh,"x2",x)-x:n(sh,"w",20);
                    int h="LINE".equals(s(sh,"kind",""))?n(sh,"y2",y)-y:n(sh,"h",20);
                    dragOrigins.put(id,new Frame(x,y,w,h));}
            }else if(id.startsWith("panel/")){
                PanelHit p=panelById(id);if(p!=null)dragOrigins.put(id,new Frame(p.x(),p.y(),p.w(),p.h()));
            }else{
                JsonObject ob=properties(id);
                TextHit tx=textById(id);
                if(tx!=null)dragOrigins.put(id,new Frame(tx.x(),tx.y(),tx.w(),tx.h()));
            }
        }
    }
    private WidgetHit widgetById(String id){for(WidgetHit w:widgets)if(w.id().equals(id))return w;return null;}
    private PanelHit panelById(String id){for(PanelHit p:panels)if(p.id().equals(id))return p;return null;}
    private TextHit textById(String id){for(TextHit t:labels)if(t.id().equals(id))return t;return null;}
    private Frame boundsOfSelection(){
        int left=Integer.MAX_VALUE,top=Integer.MAX_VALUE,right=Integer.MIN_VALUE,bottom=Integer.MIN_VALUE;
        for(String id:selection){
            Frame rect=null;
            if(id.equals("background/frame"))rect=frame;
            else if(id.startsWith("widget/")){
                WidgetHit hit=widgetById(id);if(hit!=null){AbstractWidget w=hit.widget();
                    if(w.visible)rect=new Frame(w.getX(),w.getY(),w.getWidth(),w.getHeight());}
            }else if(id.startsWith("panel/")){
                PanelHit p=panelById(id);if(p!=null)rect=new Frame(p.x(),p.y(),p.w(),p.h());
            }else if(id.startsWith("shape/")){
                JsonObject sh=shape(id);if(sh!=null){int x=n(sh,"x",0),y=n(sh,"y",0);
                    int ex="LINE".equals(s(sh,"kind",""))?n(sh,"x2",x):x+n(sh,"w",20);
                    int ey="LINE".equals(s(sh,"kind",""))?n(sh,"y2",y):y+n(sh,"h",20);
                    rect=new Frame(Math.min(x,ex),Math.min(y,ey),Math.abs(ex-x),Math.abs(ey-y));}
            }else if(id.startsWith("text/")){
                TextHit hit=textById(id);if(hit!=null)rect=new Frame(hit.x(),hit.y(),hit.w(),hit.h());
            }
            if(rect==null)continue;
            left=Math.min(left,rect.x());top=Math.min(top,rect.y());
            right=Math.max(right,rect.x()+rect.w());bottom=Math.max(bottom,rect.y()+rect.h());
        }
        return left==Integer.MAX_VALUE?null:new Frame(left,top,Math.max(1,right-left),Math.max(1,bottom-top));
    }
    private int originalFrameX(String id){Frame f=dragOrigins.get(id);return f==null?0:f.x();}
    private int originalFrameY(String id){Frame f=dragOrigins.get(id);return f==null?0:f.y();}
    private static int scaled(int anchor,int coord,double scale){return anchor+(int)Math.round((coord-anchor)*scale);}
    private void applyGroupResize(double dragX,double dragY){
        if(groupStart==null)return;
        int nextW=Math.max(20,round(groupStart.w()+(int)dragX));
        int nextH=Math.max(20,round(groupStart.h()+(int)dragY));
        double sx=nextW/(double)Math.max(1,groupStart.w());
        double sy=nextH/(double)Math.max(1,groupStart.h());
        for(var entry:dragOrigins.entrySet()){
            String id=entry.getKey();Frame original=entry.getValue();
            int nx=scaled(groupStart.x(),original.x(),sx);
            int ny=scaled(groupStart.y(),original.y(),sy);
            int nw=Math.max(1,(int)Math.round(original.w()*sx));
            int nh=Math.max(1,(int)Math.round(original.h()*sy));
            if(id.startsWith("widget/")){
                WidgetHit hit=widgetById(id);if(hit!=null){AbstractWidget w=hit.widget();
                    w.setX(nx);w.setY(ny);w.setWidth(Math.max(22,nw));w.setHeight(Math.max(16,nh));}
            }else if(id.startsWith("shape/")){
                JsonObject sh=shape(id);if(sh==null)continue;
                if("LINE".equals(s(sh,"kind",""))){
                    Frame originalLine=entry.getValue();
                    sh.addProperty("x",nx);sh.addProperty("y",ny);
                    sh.addProperty("x2",nx+(int)Math.round(originalLine.w()*sx));
                    sh.addProperty("y2",ny+(int)Math.round(originalLine.h()*sy));
                }else{
                    sh.addProperty("x",nx);sh.addProperty("y",ny);
                    sh.addProperty("w",Math.max(4,nw));sh.addProperty("h",Math.max(4,nh));
                }
            }else if(id.startsWith("panel/")||id.equals("background/frame")){
                Frame base=id.equals("background/frame")?frameDefault:panelDefaults.get(id);
                if(base==null)continue;
                JsonObject prop=properties(id);
                prop.addProperty("dx",nx-base.x());prop.addProperty("dy",ny-base.y());
                prop.addProperty("dw",Math.max(id.equals("background/frame")?150:20,nw)-base.w());
                prop.addProperty("dh",Math.max(id.equals("background/frame")?100:20,nh)-base.h());
                LedgerUiPreferences.layout(scope).add(id,prop);
            }else if(id.startsWith("text/")){
                JsonObject prop=properties(id);
                JsonObject originalTextProperties=dragBefore.has(id)&&dragBefore.get(id).isJsonObject()
                    ?dragBefore.getAsJsonObject(id):new JsonObject();
                prop.addProperty("dx",n(originalTextProperties,"dx",0)+nx-originalFrameX(id));
                prop.addProperty("dy",n(originalTextProperties,"dy",0)+ny-originalFrameY(id));
                int oldScale=n(originalTextProperties,"scale",100);
                prop.addProperty("scale",LedgerUi.clamp((int)Math.round(oldScale*Math.min(sx,sy)),50,400));
                LedgerUiPreferences.layout(scope).add(id,prop);
            }
        }
    }
    public boolean onDrag(double x,double y,int button){
        if(!editing)return false;
        if(!dragging||button!=0||selected.isBlank())return true;
        int rawX=(int)x-mouseDownX,rawY=(int)y-mouseDownY;
        if(resizingGroup){applyGroupResize(rawX,rawY);return true;}
        if(resizing&&selection.size()==1){
            String id=selected;
            if(id.startsWith("shape/")){
                JsonObject sh=shape(id);if(sh==null)return true;
                if("LINE".equals(s(sh,"kind",""))){
                    // An independent endpoint allows exactly horizontal or vertical lines.
                    int endpointX=round(startX+rawX),endpointY=round(startY+rawY);
                    if(Screen.hasShiftDown()){
                        int dx=endpointX-startX,dy=endpointY-startY;
                        if(Math.abs(dx)>=Math.abs(dy))endpointY=startY;
                        else endpointX=startX;
                    }
                    sh.addProperty("x2",endpointX);sh.addProperty("y2",endpointY);
                }else{
                    sh.addProperty("w",Math.max(4,round(startW+rawX)));
                    sh.addProperty("h",Math.max(4,round(startH+rawY)));
                }
            }else if(id.equals("background/frame")&&frameDefault!=null){
                JsonObject ob=properties(id);
                ob.addProperty("dw",Math.max(150,round(startW+rawX))-frameDefault.w());
                ob.addProperty("dh",Math.max(100,round(startH+rawY))-frameDefault.h());
                LedgerUiPreferences.layout(scope).add(id,ob);
            }else if(id.startsWith("panel/")){
                Frame base=panelDefaults.get(id);if(base!=null){
                    JsonObject ob=properties(id);
                    ob.addProperty("dw",Math.max(20,round(startW+rawX))-base.w());
                    ob.addProperty("dh",Math.max(20,round(startH+rawY))-base.h());
                    LedgerUiPreferences.layout(scope).add(id,ob);
                }
            }else if(id.startsWith("widget/")){
                WidgetHit wh=widgetById(id);if(wh!=null){
                    wh.widget().setWidth(Math.max(25,round(startW+rawX)));
                    wh.widget().setHeight(Math.max(16,round(startH+rawY)));
                }
            }
        }else{
            for(var entry:dragOrigins.entrySet()){
                String id=entry.getKey();Frame from=entry.getValue();
                int xx=round(from.x()+rawX),yy=round(from.y()+rawY);
                if(id.equals("background/frame")&&frameDefault!=null){
                    JsonObject ob=properties(id);
                    ob.addProperty("dx",xx-frameDefault.x());ob.addProperty("dy",yy-frameDefault.y());
                    LedgerUiPreferences.layout(scope).add(id,ob);
                }else if(id.startsWith("widget/")){
                    WidgetHit wh=widgetById(id);
                    if(wh!=null){wh.widget().setX(xx);wh.widget().setY(yy);}
                }else if(id.startsWith("panel/")){
                    Frame base=panelDefaults.get(id);if(base!=null){
                        JsonObject ob=properties(id);
                        ob.addProperty("dx",xx-base.x());ob.addProperty("dy",yy-base.y());
                        LedgerUiPreferences.layout(scope).add(id,ob);
                    }
                }else if(id.startsWith("shape/")){
                    JsonObject sh=shape(id);if(sh!=null){
                        sh.addProperty("x",xx);sh.addProperty("y",yy);
                        if("LINE".equals(s(sh,"kind",""))){
                            sh.addProperty("x2",xx+from.w());sh.addProperty("y2",yy+from.h());
                        }
                    }
                }else{
                    TextHit hit=textById(id);if(hit==null)continue;
                    JsonObject ob=properties(id);
                    JsonObject original=dragBefore.has(id)&&dragBefore.get(id).isJsonObject()
                        ?dragBefore.getAsJsonObject(id):new JsonObject();
                    ob.addProperty("dx",n(original,"dx",0)+xx-from.x());
                    ob.addProperty("dy",n(original,"dy",0)+yy-from.y());
                    LedgerUiPreferences.layout(scope).add(id,ob);
                }
            }
        }
        return true;
    }
    public boolean onRelease(int button){
        if(!editing)return false;
        if(button==0&&dragging){
            for(String id:selection){
                if(!id.startsWith("widget/"))continue;
                WidgetHit hit=widgetById(id);if(hit==null)continue;
                AbstractWidget w=hit.widget();JsonObject obj=properties(id);
                obj.addProperty("dx",w.getX()-hit.x());obj.addProperty("dy",w.getY()-hit.y());
                obj.addProperty("dw",w.getWidth()-hit.w());obj.addProperty("dh",w.getHeight()-hit.h());
                LedgerUiPreferences.layout(scope).add(id,obj);
            }
            commit(dragBefore);dragging=false;resizing=false;resizingGroup=false;
            groupStart=null;dragOrigins.clear();
        }
        return true;
    }
    public boolean onKey(int key,int modifiers){
        if(!editing)return false;
        boolean ctrl=(modifiers&2)!=0;
        if(ctrl&&(key==90||key==89)){if(key==90)undo();else redo();return true;}
        if(ctrl&&key==67){copyElements();return true;}
        if(ctrl&&key==86){pasteElements(-1,-1);return true;}
        if(key==256){if(pickerOpen)pickerOpen=false;else if(contextOpen)contextOpen=false;else editing(false);return true;}
        if(key==261&&!selection.isEmpty()){deleteSelection();return true;}
        return true;
    }
    private void deleteSelection(){
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        for(String id:new ArrayList<>(selection)){
            if(id.startsWith("shape/")){
                JsonArray arr=shapes();for(int i=arr.size()-1;i>=0;i--)
                    if(("shape/"+s(arr.get(i).getAsJsonObject(),"id","")).equals(id))arr.remove(i);
            }else LedgerUiPreferences.layout(scope).remove(id);
        }
        selectOnly("");commit(before);refreshScreen();
    }
    public void commit(JsonObject before){
        if(before==null)return;
        JsonObject after=LedgerUiPreferences.layout(scope).deepCopy();
        if(before.equals(after))return;
        undo.addLast(new Snapshot(scope,before,after));while(undo.size()>20)undo.removeFirst();redo.clear();LedgerUiPreferences.save();
    }
    public void undo(){if(undo.isEmpty())return;Snapshot action=undo.removeLast();redo.addLast(action);
        LedgerUiPreferences.replaceLayout(action.scope(),action.before());refreshScreen();}
    public void redo(){if(redo.isEmpty())return;Snapshot action=redo.removeLast();undo.addLast(action);
        LedgerUiPreferences.replaceLayout(action.scope(),action.after());refreshScreen();}
    private void refreshScreen(){
        // Restore original geometry before reapplying saved deltas. Otherwise
        // reloading an edit could add the same offset more than once.
        for(WidgetHit hit:widgets){AbstractWidget w=hit.widget();w.setX(hit.x());w.setY(hit.y());
            w.setWidth(Math.max(22,hit.w()));w.setHeight(Math.max(16,hit.h()));}
        applied.clear();if(screen!=null)attach(screen);
    }
    /** Show the same image catalogue from every Ledger subpage and the Faction Workshop. */
    public void openImageCatalogue(Screen parent,String id,boolean newlyCreated){
        openImageCatalogue(parent,id,newlyCreated,"assetId");
    }
    public void openImageCatalogue(Screen parent,String id,boolean newlyCreated,String key){
        if(id==null||id.isBlank())return;
        Minecraft.getInstance().setScreen(new LedgerUiStudioImageCatalogueScreen(parent,this,scope,id,newlyCreated,key));
    }
    public boolean assignImage(String pageScope,String id,String assetId){
        return assignImage(pageScope,id,assetId,"assetId");
    }
    public boolean assignImage(String pageScope,String id,String assetId,String key){
        if(!scope.equals(pageScope)||!assetId.matches("[a-z0-9]{12}"))return false;
        JsonObject target=id.startsWith("shape/")?shape(id):properties(id);
        if(target==null)return false;
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        if(id.startsWith("shape/")&&"IMAGE".equals(s(target,"kind","")))target.addProperty("kind","IMAGE");
        if(!java.util.Set.of("assetId","assetHover","assetPressed","assetDisabled").contains(key))return false;
        target.addProperty(key,assetId);
        if(!id.startsWith("shape/"))LedgerUiPreferences.layout(scope).add(id,target);
        commit(before);
        refreshScreen();return true;
    }
    public void discardEmptyImage(String pageScope,String id){
        if(!scope.equals(pageScope))return;
        JsonObject item=shape(id);if(item==null||item.has("assetId"))return;
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        JsonArray elements=shapes();
        for(int i=elements.size()-1;i>=0;i--)if(id.equals("shape/"+s(elements.get(i).getAsJsonObject(),"id",""))){elements.remove(i);break;}
        commit(before);selectOnly("");
    }
    public void inspect(Screen parent){if(selected.isBlank())return;
        if(selected.equals("background/frame"))
            Minecraft.getInstance().setScreen(new LedgerUiStudioPaperScreen(parent,this,scope));
        else Minecraft.getInstance().setScreen(new LedgerUiStudioInspectorScreen(parent,this,scope,selected));}
    public JsonObject edit(String pageScope,String id,java.util.function.Consumer<JsonObject> mutator){
        JsonObject before=LedgerUiPreferences.layout(pageScope).deepCopy();
        JsonObject obj=child(LedgerUiPreferences.layout(pageScope),id);mutator.accept(obj);
        LedgerUiPreferences.layout(pageScope).add(id,obj);commit(before);return obj;
    }
    public void saveInspector(String pageScope,JsonObject before){
        if(!scope.equals(pageScope))return;commit(before);refreshScreen();
    }

    /** Visual elements are duplicated as independent artwork. Native buttons are copied
     * as visual BUTTON elements; their gameplay actions are never replicated implicitly. */
    private void copyElements(){
        while(clipboard.size()>0)clipboard.remove(0);
        int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE;
        for(String id:selection){
            JsonObject obj=new JsonObject();
            int x=0,y=0;
            if(id.startsWith("shape/")){
                JsonObject sh=shape(id);if(sh==null)continue;
                obj=sh.deepCopy();x=n(obj,"x",0);y=n(obj,"y",0);
            }else if(id.startsWith("widget/")){
                WidgetHit wh=widgetById(id);if(wh==null)continue;
                AbstractWidget w=wh.widget();x=w.getX();y=w.getY();
                obj.addProperty("kind","BUTTON");obj.addProperty("label",w.getMessage().getString());
                obj.addProperty("w",w.getWidth());obj.addProperty("h",w.getHeight());
                JsonObject props=properties(id);
                for(String key:new String[]{"bg","border","textColor","font","scale","stroke","z","assetId","assetHover","assetPressed","assetDisabled","nineSlice"})
                    if(props.has(key))obj.add(key,props.get(key).deepCopy());
            }else if(id.startsWith("text/")){
                TextHit txt=textById(id);if(txt==null)continue;
                JsonObject props=properties(id);
                x=txt.x();y=txt.y();obj.addProperty("kind","TEXT");
                obj.addProperty("label",s(props,"label",txt.content()));
                obj.addProperty("w",txt.w());obj.addProperty("h",txt.h());
                for(String key:new String[]{"color","font","scale","z"})
                    if(props.has(key))obj.add(key,props.get(key).deepCopy());
            }else continue;
            obj.addProperty("x",x);obj.addProperty("y",y);
            clipboard.add(obj);minX=Math.min(minX,x);minY=Math.min(minY,y);
        }
        clipboardX=minX==Integer.MAX_VALUE?0:minX;
        clipboardY=minY==Integer.MAX_VALUE?0:minY;
        pasteCount=0;
        status=clipboard.size()+" element(s) copied";
    }
    private void pasteElements(int atX,int atY){
        if(clipboard.size()==0){status="Nothing copied";return;}
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        int dx=atX<0?16*(pasteCount+1):atX-clipboardX;
        int dy=atY<0?16*(pasteCount+1):atY-clipboardY;
        selection.clear();selected="";
        for(JsonElement e:clipboard){
            JsonObject item=e.getAsJsonObject().deepCopy();
            item.addProperty("id",UUID.randomUUID().toString().substring(0,8));
            item.addProperty("x",round(n(item,"x",0)+dx));
            item.addProperty("y",round(n(item,"y",0)+dy));
            if("LINE".equals(s(item,"kind",""))){
                item.addProperty("x2",round(n(item,"x2",0)+dx));
                item.addProperty("y2",round(n(item,"y2",0)+dy));
            }
            shapes().add(item);
            String id="shape/"+s(item,"id","");selection.add(id);selected=id;
        }
        pasteCount++;commit(before);
        status="Pasted "+selection.size()+" visual element(s)";
    }
    private JsonObject styling(String id){
        if(id.startsWith("shape/"))return shape(id);
        return properties(id);
    }
    private void copyStyle(){
        if(selected.isBlank()){status="Select an element first";return;}
        JsonObject source=styling(selected);if(source==null)return;
        styleClipboard=new JsonObject();
        for(String k:new String[]{"color","bg","border","textColor","scale","font","fill","stroke","tone","paperColor","paperAltColor","trimColor","paperEdgeColor","assetId","assetHover","assetPressed","assetDisabled","nineSlice"})
            if(source.has(k))styleClipboard.add(k,source.get(k).deepCopy());
        // Convert the source's main visible color to the appropriate target roles.
        int main,outline,text;
        if(selected.equals("background/frame")){
            main=n(source,"paperColor",color);
            outline=n(source,"trimColor",0xFF674C35);
            text=n(source,"paperEdgeColor",0xFF443322);
        }else if(selected.startsWith("panel/")){
            main=n(source,"paperColor",color);
            outline=n(source,"paperEdgeColor",0xFF674C35);
            text=n(source,"trimColor",0xFF443322);
        }else{
            main=n(source,selected.startsWith("widget/")?"bg":"color",color);
            outline=n(source,"border",0xFF674C35);
            text=n(source,selected.startsWith("widget/")?"textColor":"color",0xFF443322);
            if(selected.startsWith("widget/")){
                WidgetHit hit=widgetById(selected);
                if(hit!=null&&hit.widget() instanceof LedgerUi.StyledButton button){
                    main=n(source,"bg",button.studioEffectiveBackground());
                    outline=n(source,"border",button.studioEffectiveBorder());
                    text=n(source,"textColor",button.studioEffectiveText());
                }
            }
        }
        styleClipboard.addProperty("_main",main);styleClipboard.addProperty("_outline",outline);
        styleClipboard.addProperty("_text",text);
        if(selected.equals("background/frame")&&frame!=null){styleClipboard.addProperty("_w",frame.w());styleClipboard.addProperty("_h",frame.h());}
        else if(selected.startsWith("panel/")){PanelHit p=panelById(selected);if(p!=null){styleClipboard.addProperty("_w",p.w());styleClipboard.addProperty("_h",p.h());}}
        else if(selected.startsWith("widget/")){WidgetHit hit=widgetById(selected);if(hit!=null){styleClipboard.addProperty("_w",hit.widget().getWidth());styleClipboard.addProperty("_h",hit.widget().getHeight());}}
        else if(selected.startsWith("shape/")){JsonObject sh=shape(selected);if(sh!=null){styleClipboard.addProperty("_w","LINE".equals(s(sh,"kind",""))?n(sh,"x2",0)-n(sh,"x",0):n(sh,"w",0));styleClipboard.addProperty("_h","LINE".equals(s(sh,"kind",""))?n(sh,"y2",0)-n(sh,"y",0):n(sh,"h",0));}}
        status="Style and size copied";
    }
    private void pasteStyle(){
        if(styleClipboard==null||selection.isEmpty()){status="Select targets and copy a scheme first";return;}
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        for(String id:selection){
            JsonObject target=styling(id);if(target==null)continue;
            int main=n(styleClipboard,"_main",color),edge=n(styleClipboard,"_outline",0xFF674C35);
            int text=n(styleClipboard,"_text",0xFF443322);
            if(id.startsWith("widget/")){
                target.addProperty("bg",main);target.addProperty("border",edge);
                target.addProperty("textColor",text);
            }else if(id.equals("background/frame")){
                target.addProperty("paperColor",main);target.addProperty("trimColor",edge);
            }else if(id.startsWith("panel/")){
                target.addProperty("paperColor",main);target.addProperty("paperEdgeColor",edge);
                target.addProperty("trimColor",text);
            }else{
                target.addProperty("color",id.startsWith("text/")?text:main);
                target.addProperty("border",edge);
            }
            for(String k:new String[]{"font","scale","stroke","fill","paperAltColor","paperEdgeColor","trimColor","paperColor","assetId","assetHover","assetPressed","assetDisabled","nineSlice"})
                if(styleClipboard.has(k))target.add(k,styleClipboard.get(k).deepCopy());
            if(styleClipboard.has("_w")&&styleClipboard.has("_h")){
                int w=Math.max(1,n(styleClipboard,"_w",0)),h=Math.max(1,n(styleClipboard,"_h",0));
                if(id.equals("background/frame")&&frameDefault!=null){target.addProperty("dw",Math.max(150,w)-frameDefault.w());target.addProperty("dh",Math.max(100,h)-frameDefault.h());}
                else if(id.startsWith("panel/")){Frame base=panelDefaults.get(id);if(base!=null){target.addProperty("dw",Math.max(20,w)-base.w());target.addProperty("dh",Math.max(20,h)-base.h());}}
                else if(id.startsWith("widget/")){WidgetHit wh=widgetById(id);if(wh!=null){Frame base=widgetDefaults.get(wh.widget());if(base!=null){target.addProperty("dw",Math.max(22,w)-base.w());target.addProperty("dh",Math.max(16,h)-base.h());wh.widget().setWidth(Math.max(22,w));wh.widget().setHeight(Math.max(16,h));}}}
                else if(id.startsWith("shape/")){if("LINE".equals(s(target,"kind",""))){target.addProperty("x2",n(target,"x",0)+w);target.addProperty("y2",n(target,"y",0)+h);}else{target.addProperty("w",w);target.addProperty("h",h);}}
            }
            if(!id.startsWith("shape/"))LedgerUiPreferences.layout(scope).add(id,target);
        }
        commit(before);refreshScreen();status="Style applied to "+selection.size()+" element(s)";
    }
    // Two-column context toolbox: compact and usable at small GUI scales.
    private static final String[] ACTION_NAMES={
        "Select / Move","Properties...","Copy Elements","Paste Elements",
        "Copy Color Scheme","Paste Color Scheme","Ctrl+click: Multi","Clear Selection",
        "Add Text","Add Image","Draw Line","Draw Rectangle",
        "Draw Circle","Draw Triangle","Solid / Hollow","Stroke +",
        "Snap Grid On/Off","Grid Cell Size","Color Target","8-bit Color Picker",
        "Bring Forward","Send Backward","Delete Selected","Reset This Page",
        "Undo (Ctrl+Z)","Redo (Ctrl+Y)","Image Background...","Hover Image...",
        "Pressed Image...","Disabled Image..."
    };
    private static final int MENU_WIDTH=394,MENU_HEADER=32,MENU_ROW=23,MENU_COL=197;
    private int contextHeight(){return MENU_HEADER+((ACTION_NAMES.length+1)/2)*MENU_ROW+6;}
    private void contextClick(Screen parent,double mx,double my,int button){
        if(button!=0){contextOpen=false;return;}
        int x=contextX,y=contextY;
        if(mx<x||mx>=x+MENU_WIDTH||my<y||my>=y+contextHeight()){contextOpen=false;return;}
        int row=((int)my-y-MENU_HEADER)/MENU_ROW;
        if((int)my<y+MENU_HEADER||row<0)return;
        int col=(int)(mx-x)/MENU_COL;
        int action=row*2+col;
        if(action<0||action>=ACTION_NAMES.length)return;
        JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
        switch(action){
            case 0 -> tool=Tool.SELECT;
            case 1 -> {if(!selected.isBlank())inspect(parent);}
            case 2 -> copyElements();
            case 3 -> pasteElements(contextX,contextY);
            case 4 -> copyStyle();
            case 5 -> pasteStyle();
            case 6 -> status="Hold Ctrl and click to add/remove elements";
            case 7 -> selectOnly("");
            case 8 -> tool=Tool.TEXT;
            case 9 -> tool=Tool.IMAGE;
            case 10 -> tool=Tool.LINE;
            case 11 -> tool=Tool.RECTANGLE;
            case 12 -> tool=Tool.CIRCLE;
            case 13 -> tool=Tool.TRIANGLE;
            case 14 -> {
                fill=!fill;
                for(String id:selection)if(id.startsWith("shape/")){
                    JsonObject sh=shape(id);if(sh!=null)sh.addProperty("fill",fill);
                }
                commit(before);
            }
            case 15 -> {
                stroke=stroke>=12?1:stroke+1;
                for(String id:selection)if(id.startsWith("shape/")){
                    JsonObject sh=shape(id);if(sh!=null)sh.addProperty("stroke",stroke);
                }
                commit(before);
            }
            case 16 -> snap=!snap;
            case 17 -> grid=grid==4?8:grid==8?16:4;
            case 18 -> colorTarget=(colorTarget+1)%6;
            case 19 -> {pickerOpen=true;pickerX=contextX+20;pickerY=contextY+20;
                if(!selected.isBlank()){
                    JsonObject obj=styling(selected);if(obj!=null)color=n(obj,colorKey(selected),color);
                }
                hue=java.awt.Color.RGBtoHSB((color>>>16)&255,(color>>>8)&255,color&255,null)[0];
            }
            case 20 -> {changeOrder(before,1);}
            case 21 -> {changeOrder(before,-1);}
            case 22 -> deleteSelection();
            case 23 -> {LedgerUiPreferences.replaceLayout(scope,new JsonObject());commit(before);refreshScreen();selectOnly("");}
            case 24 -> undo();
            case 25 -> redo();
            case 26 -> {if(!selected.isBlank())openImageCatalogue(parent,selected,false);}
            case 27 -> {if(!selected.isBlank())openImageCatalogue(parent,selected,false,"assetHover");}
            case 28 -> {if(!selected.isBlank())openImageCatalogue(parent,selected,false,"assetPressed");}
            case 29 -> {if(!selected.isBlank())openImageCatalogue(parent,selected,false,"assetDisabled");}

        }
        contextOpen=false;
    }
    private void changeOrder(JsonObject before,int step){
        for(String id:selection){
            if(id.startsWith("shape/")){
                JsonObject item=shape(id);if(item!=null)item.addProperty("z",n(item,"z",0)+step);
            }else{
                JsonObject item=properties(id);item.addProperty("z",n(item,"z",0)+step);
                LedgerUiPreferences.layout(scope).add(id,item);
            }
        }
        commit(before);refreshScreen();
    }
    private String colorKey(String id){
        if(id.equals("background/frame"))return switch(colorTarget){
            case 1->"paperAltColor";case 2->"trimColor";case 3->"leatherColor";
            case 4->"spineColor";case 5->"paperEdgeColor";default->"paperColor";};
        if(id.startsWith("panel/"))return switch(colorTarget){
            case 1->"trimColor";case 2->"paperEdgeColor";default->"paperColor";};
        if(id.startsWith("text/"))return "color";
        if(colorTarget==2)return "border";
        if(colorTarget==1)return id.startsWith("widget/")?"textColor":"border";
        return id.startsWith("widget/")?"bg":"color";
    }
    private void pickerClick(double mx,double my,int button){
        if(button!=0){pickerOpen=false;return;}
        int x=pickerX,y=pickerY;
        if(mx<x||my<y||mx>=x+260||my>=y+335){pickerOpen=false;return;}
        int alpha=(color>>>24)&255;
        // Saturation/brightness cube, with a separate hue strip.
        if(inside(mx,my,x+12,y+30,144,144)){
            float saturation=Math.max(0,Math.min(1,((float)mx-x-12)/143));
            float brightness=1f-Math.max(0,Math.min(1,((float)my-y-30)/143));
            color=(alpha<<24)|(java.awt.Color.HSBtoRGB(hue,saturation,brightness)&0xFFFFFF);
            return;
        }
        if(inside(mx,my,x+168,y+30,17,144)){
            hue=Math.max(0,Math.min(1,((float)my-y-30)/143));
            float[] sv=java.awt.Color.RGBtoHSB((color>>>16)&255,(color>>>8)&255,color&255,null);
            color=(alpha<<24)|(java.awt.Color.HSBtoRGB(hue,sv[1],sv[2])&0xFFFFFF);
            return;
        }
        // Alpha and RGB sliders are each 8-bit, 0..255.
        if(inside(mx,my,x+58,y+182,184,93)){
            int ch=((int)my-y-182)/23;
            if(ch>=0&&ch<4){
                int value=Math.max(0,Math.min(255,Math.round(((float)mx-x-58)/178f*255)));
                int shift=(3-ch)*8;
                color=(color&~(255<<shift))|(value<<shift);
                return;
            }
        }
        if(inside(mx,my,x+8,y+291,244,33)){
            JsonObject before=LedgerUiPreferences.layout(scope).deepCopy();
            for(String id:selection){
                JsonObject obj=styling(id);if(obj==null)continue;
                obj.addProperty(colorKey(id),color);
                if(!id.startsWith("shape/"))LedgerUiPreferences.layout(scope).add(id,obj);
            }
            commit(before);refreshScreen();pickerOpen=false;
        }
    }
    public void drawPageShapes(GuiGraphics g){
        if(!supports(screen))return;
        List<JsonObject> elements=new ArrayList<>();for(JsonElement e:shapes())if(e.isJsonObject())elements.add(e.getAsJsonObject());
        elements.sort(Comparator.comparingInt(item->n(item,"z",0)));
        for(JsonObject item:elements)paintShape(g,item);
    }
    private static void segment(GuiGraphics g,int x,int y,int xx,int yy,int c,int width){
        int len=Math.max(Math.abs(xx-x),Math.abs(yy-y));
        for(int i=0;i<=len;i++){
            int px=len==0?x:x+(xx-x)*i/len,py=len==0?y:y+(yy-y)*i/len;
            g.fill(px-width/2,py-width/2,px+(width+1)/2,py+(width+1)/2,c);
        }
    }
    private static void circle(GuiGraphics g,int x,int y,int w,int h,int color,int stroke,boolean fill){
        float rx=Math.max(1,w/2f),ry=Math.max(1,h/2f),cx=x+rx,cy=y+ry;
        for(int py=y;py<y+h;py++){
            float u=(py+0.5f-cy)/ry;
            if(Math.abs(u)>1)continue;
            float dx=(float)Math.sqrt(1-u*u)*rx;
            int left=(int)Math.ceil(cx-dx),right=(int)Math.floor(cx+dx);
            if(fill)g.fill(left,py,right+1,py+1,color);
            else {g.fill(left,py,Math.min(right+1,left+stroke),py+1,color);g.fill(Math.max(left,right-stroke+1),py,right+1,py+1,color);}
        }
    }
    private static void paintShape(GuiGraphics g,JsonObject item){
        int x=n(item,"x",0),y=n(item,"y",0),w=Math.max(1,n(item,"w",20)),h=Math.max(1,n(item,"h",20));
        int color=n(item,"color",0xFFBA7D3A),edge=n(item,"border",0xFF392A1D),stroke=Math.max(1,Math.min(16,n(item,"stroke",2)));
        boolean filled=b(item,"fill",true);
        switch(s(item,"kind","RECTANGLE")){
            case "IMAGE" -> LedgerUiStudioAssets.draw(g,s(item,"assetId",""),x,y,w,h);
            case "TEXT" -> {
                Font font=Minecraft.getInstance().font;
                String label=s(item,"label","New text");int scale=Math.max(50,Math.min(400,n(item,"scale",100)));
                g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale/100f,scale/100f,1);
                net.minecraft.resources.ResourceLocation face=net.minecraft.resources.ResourceLocation.tryParse(s(item,"font","minecraft:default"));
                Component glyphs=Component.literal(label);
                if(face!=null)glyphs=glyphs.copy().withStyle(st->st.withFont(face));
                g.drawString(font,glyphs,0,0,color,false);g.pose().popPose();
            }
            case "LINE" -> segment(g,x,y,n(item,"x2",x+w),n(item,"y2",y+h),color,stroke);
            case "BUTTON" -> {
                int background=n(item,"bg",0xFF315E43),border=n(item,"border",0xFF876842);
                if(!LedgerUiStudioAssets.drawIfPresent(g,s(item,"assetId",""),x,y,w,h)){
                    g.fill(x,y,x+w,y+h,border);g.fill(x+2,y+2,x+w-2,y+h-2,background);
                }
                String label=s(item,"label","Copied button");
                Font font=Minecraft.getInstance().font;
                g.drawCenteredString(font,LedgerUi.trim(font,label,w-8),x+w/2,y+Math.max(2,(h-9)/2),
                    n(item,"textColor",0xFFEEE1C4));
            }
            case "RECTANGLE" -> {
                if(filled)g.fill(x,y,x+w,y+h,color);
                stroke=Math.min(stroke,Math.max(1,Math.min(w,h)/2));
                g.fill(x,y,x+w,y+stroke,edge);g.fill(x,y+h-stroke,x+w,y+h,edge);
                g.fill(x,y,x+stroke,y+h,edge);g.fill(x+w-stroke,y,x+w,y+h,edge);
            }
            case "CIRCLE" -> {circle(g,x,y,w,h,color,stroke,filled);if(filled&&stroke>0){
                // Thin edge pixels are sufficient for a readable parchment outline.
                circle(g,x,y,w,h,edge,1,false);
            }}
            case "TRIANGLE" -> {
                int a=x+w/2,ay=y,bl=x,by=y+h,br=x+w;
                if(filled){
                    for(int py=y;py<y+h;py++){
                        float f=(float)(py-y)/Math.max(1,h);
                        int half=(int)(f*w/2);g.fill(a-half,py,a+half+1,py+1,color);
                    }
                }
                segment(g,a,ay,bl,by,edge,stroke);segment(g,a,ay,br,by,edge,stroke);segment(g,bl,by,br,by,edge,stroke);
            }
        }
    }
    /** Image skins for legacy/native buttons not using LedgerUi.StyledButton.
     * Draws the image and its editable caption after vanilla, without changing any action handlers. */
    private void drawLegacyButtonSkins(GuiGraphics g,int mx,int my){
        if(screen instanceof LedgerScreen)return; // Ledger has its own flat button renderer
        Font font=Minecraft.getInstance().font;
        for(WidgetHit entry:widgets){
            if(!(entry.widget() instanceof net.minecraft.client.gui.components.Button b)
                    || b instanceof LedgerUi.StyledButton || !b.visible)continue;
            JsonObject props=properties(entry.id());
            String image=s(props,"assetId","");
            if(!b.active)image=s(props,"assetDisabled",image);
            else if(mx>=b.getX()&&mx<b.getX()+b.getWidth()&&my>=b.getY()&&my<b.getY()+b.getHeight())
                image=s(props,"assetHover",image);
            if(!LedgerUiStudioAssets.drawIfPresent(g,image,b.getX(),b.getY(),b.getWidth(),b.getHeight(),b(props,"nineSlice",false)))continue;
            float size=Math.max(0.5f,Math.min(4f,n(props,"scale",100)/100f));
            String raw=s(props,"label",b.getMessage().getString());
            String caption=font.plainSubstrByWidth(raw,Math.max(8,(int)((b.getWidth()-10)/size)));
            net.minecraft.resources.ResourceLocation face=net.minecraft.resources.ResourceLocation.tryParse(s(props,"font","minecraft:default"));
            Component literal=Component.literal(caption);
            if(face!=null)literal=literal.copy().withStyle(style->style.withFont(face));
            g.pose().pushPose();
            g.pose().translate(b.getX()+b.getWidth()/2f,b.getY()+b.getHeight()/2f,0);
            g.pose().scale(size,size,1);
            g.drawCenteredString(font,literal,0,-4,n(props,"textColor",0xFFF5E8D3));
            g.pose().popPose();
        }
    }
    public void drawOverlay(GuiGraphics g,int mx,int my){
        if(!supports(screen))return;
        drawLegacyButtonSkins(g,mx,my);
        drawPageShapes(g);
        Font font=Minecraft.getInstance().font;
        if(!editing){
            // Globally resizable screens use an unscaled, always-reachable entry;
            // the Workshop keeps the original Studio button inside its native window.
            if(!LedgerUiStudioWindow.supports(screen)){
                g.fill(screen.width-72,5,screen.width-7,24,0xCC2A4037);
                g.drawString(font,"UI Studio",screen.width-67,11,0xFFF4E1BA,false);
            }
            return;
        }
        if(snap){
            int left=frame==null?0:Math.max(0,frame.x());int right=frame==null?screen.width:Math.min(screen.width,frame.x()+frame.w());
            int top=frame==null?0:Math.max(0,frame.y());int bottom=frame==null?screen.height:Math.min(screen.height,frame.y()+frame.h());
            for(int gx=((left+grid-1)/grid)*grid;gx<right;gx+=grid)g.fill(gx,top,gx+1,bottom,0x119C8558);
            for(int gy=((top+grid-1)/grid)*grid;gy<bottom;gy+=grid)g.fill(left,gy,right,gy+1,0x119C8558);
        }
        for(TextHit label:labels){
            if(label.x()+label.w()<0||label.y()+label.h()<0
                ||label.x()>screen.width||label.y()>screen.height)continue;
            int color=selection.contains(label.id())?0xFFFFCC69:0x667EB8B1;
            g.renderOutline(label.x()-2,label.y()-2,label.w()+4,label.h()+4,color);
        }
        for(PanelHit panel:panels){
            if(panel.x()+panel.w()<0||panel.y()+panel.h()<0||panel.x()>screen.width||panel.y()>screen.height)continue;
            int c=selection.contains(panel.id())?0xFFFFCF72:0x667DB8A0;
            g.renderOutline(panel.x(),panel.y(),panel.w(),panel.h(),c);
            g.fill(panel.x()+panel.w()-6,panel.y()+panel.h()-6,panel.x()+panel.w()+1,panel.y()+panel.h()+1,c);
        }
        if(frame!=null){int c=selection.contains("background/frame")?0xFFFFCF72:0x667DB8A0;
            g.renderOutline(frame.x(),frame.y(),frame.w(),frame.h(),c);
            g.fill(frame.x()+frame.w()-8,frame.y()+frame.h()-8,frame.x()+frame.w()+2,frame.y()+frame.h()+2,c);
        }
        for(WidgetHit entry:widgets){
            AbstractWidget w=entry.widget();
            if(!w.visible||w.getWidth()<=0||w.getHeight()<=0)continue;
            if(w.getX()+w.getWidth()<0||w.getY()+w.getHeight()<0||w.getX()>screen.width||w.getY()>screen.height)continue;
            int x=w.getX(),y=w.getY();int col=selection.contains(entry.id())?0xFFF5CD80:0x8860A89B;
            g.renderOutline(x-1,y-1,w.getWidth()+2,w.getHeight()+2,col);
            g.fill(x+w.getWidth()-5,y+w.getHeight()-5,x+w.getWidth()+2,y+w.getHeight()+2,col);
        }
        for(String id:selection)if(id.startsWith("shape/")){
            JsonObject sh=shape(id);if(sh==null)continue;
            int sx=n(sh,"x",0),sy=n(sh,"y",0),ex="LINE".equals(s(sh,"kind",""))?n(sh,"x2",sx):sx+n(sh,"w",20),
                ey="LINE".equals(s(sh,"kind",""))?n(sh,"y2",sy):sy+n(sh,"h",20);
            g.renderOutline(Math.min(sx,ex)-2,Math.min(sy,ey)-2,Math.abs(ex-sx)+5,Math.abs(ey-sy)+5,0xFFFFCF72);
        }
        if(selection.size()>1){
            Frame group=resizingGroup&&groupStart!=null
                ?new Frame(groupStart.x(),groupStart.y(),Math.max(20,groupStart.w()+mouseXDelta(mx)),
                    Math.max(20,groupStart.h()+mouseYDelta(my)))
                :boundsOfSelection();
            if(group!=null){
                g.renderOutline(group.x()-2,group.y()-2,group.w()+4,group.h()+4,0xFFEDBF5D);
                int hx=group.x()+group.w(),hy=group.y()+group.h();
                g.fill(hx-8,hy-8,hx+5,hy+5,0xFFFFCE65);
                g.renderOutline(hx-8,hy-8,13,13,0xFF49321F);
            }
        }
        g.fill(6,5,Math.min(screen.width-142,420),30,0xEE172621);
        g.drawString(font,LedgerUi.trim(font,"UI STUDIO · Right-click · Ctrl+Click multi · Ctrl+C/V · "+tool.name()+" ["+selection.size()+"]",380),
            12,13,0xFFF3DFB5,false);
        int right=screen.width;
        g.fill(right-245,6,right-143,29,0xFF795F3A);
        g.renderOutline(right-245,6,102,23,0xFFE1CF91);
        g.drawString(font,"Export Pack",right-233,14,0xFFFFFFFF,false);
        g.fill(right-136,6,right-8,29,0xFF315E43);
        g.renderOutline(right-136,6,128,23,0xFFC9E1AC);
        g.drawString(font,"Apply / Finish",right-123,14,0xFFFFFFFF,false);
        if(contextOpen)context(g,font);
        if(pickerOpen)picker(g,font);
        if(!status.isEmpty())g.drawString(font,LedgerUi.trim(font,status,Math.max(140,screen.width-20)),10,screen.height-15,0xFFF0DCB3,true);
    }
    private int mouseXDelta(int mx){return dragging?mx-mouseDownX:0;}
    private int mouseYDelta(int my){return dragging?my-mouseDownY:0;}
    private void context(GuiGraphics g,Font font){
        int x=Math.min(contextX,Math.max(4,screen.width-MENU_WIDTH-6));
        int y=Math.min(contextY,Math.max(4,screen.height-contextHeight()-6));
        contextX=x;contextY=y;
        int h=contextHeight();
        g.fill(x-2,y-2,x+MENU_WIDTH+2,y+h+2,0xFF1C1714);
        g.fill(x,y,x+MENU_WIDTH,y+h,0xFFF0E2C8);
        g.fill(x,y,x+MENU_WIDTH,y+MENU_HEADER,0xFF493427);
        g.drawString(font,"UI STUDIO   /   "+selection.size()+" SELECTED",x+12,y+11,0xFFFFE6B7,false);
        for(int i=0;i<ACTION_NAMES.length;i++){
            int col=i%2,row=i/2,xx=x+col*MENU_COL,yy=y+MENU_HEADER+row*MENU_ROW;
            int shade=(row%2==0?0xFFE8D7B9:0xFFF4E8D3);
            g.fill(xx+2,yy+1,xx+MENU_COL-2,yy+MENU_ROW-1,shade);
            g.fill(xx+2,yy+MENU_ROW-2,xx+MENU_COL-2,yy+MENU_ROW-1,0xFFBAA47F);
            String label=ACTION_NAMES[i];
            if(i==14)label="Fill: "+(fill?"SOLID":"HOLLOW");
            if(i==15)label="Stroke: "+stroke+" px";
            if(i==16)label="Snap grid: "+(snap?"ON":"OFF");
            if(i==17)label="Grid: "+grid+" px";
            if(i==18)label="Color: "+new String[]{"Fill/Paper","Text/Page 2","Trim","Leather","Spine","Page Edge"}[colorTarget];
            g.drawString(font,LedgerUi.trim(font,label,MENU_COL-26),xx+12,yy+7,0xFF38271C,false);
        }
    }
    private void picker(GuiGraphics g,Font font){
        int x=Math.min(pickerX,Math.max(4,screen.width-265)),y=Math.min(pickerY,Math.max(4,screen.height-341));
        pickerX=x;pickerY=y;
        g.fill(x,y,x+260,y+335,0xFF211710);g.fill(x+2,y+2,x+258,y+333,0xFFEEDFC5);
        g.drawString(font,"8-BIT RGBA · HUE PICKER",x+12,y+11,0xFF402D1E,false);
        // 16x16 saturation/brightness cube, 9px per cell.
        for(int by=0;by<16;by++)for(int bx=0;bx<16;bx++){
            int rgb=java.awt.Color.HSBtoRGB(hue,bx/15f,1f-by/15f);
            g.fill(x+12+bx*9,y+30+by*9,x+21+bx*9,y+39+by*9,rgb|0xFF000000);
        }
        for(int row=0;row<144;row++){
            int rgb=java.awt.Color.HSBtoRGB(row/143f,1f,1f);
            g.fill(x+168,y+30+row,x+185,y+31+row,rgb|0xFF000000);
        }
        int[] parts={(color>>>24)&255,(color>>>16)&255,(color>>>8)&255,color&255};
        String[] names={"A","R","G","B"};
        for(int i=0;i<4;i++){
            int yy=y+182+i*23;
            g.drawString(font,names[i]+" "+parts[i],x+13,yy+4,0xFF39271B,false);
            g.fill(x+58,yy+6,x+238,yy+11,0xFF9F998B);
            int pos=x+58+parts[i]*178/255;
            g.fill(pos-2,yy+2,pos+3,yy+15,0xFF26211F);
        }
        g.fill(x+8,y+291,x+252,y+324,color);
        g.drawString(font,String.format("Apply #%08X",color),x+75,y+302,0xFFFFFFFF,true);
    }

}
