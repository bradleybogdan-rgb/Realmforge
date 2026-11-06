package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * In-game companion to the web Faction Workshop. All editor changes go through
 * the same server-side validators and persistent kingdom data as the web UI.
 * Native Minecraft's entity renderer displays real modded models and equipment;
 * unlike a browser, no fake model or external Chromium dependency is needed.
 *
 * First implementation is intentionally limited to integrated single-player
 * servers. Dedicated-server access requires a separately authenticated packet
 * transport; it must not expose the loopback web-editor bearer token.
 */
public final class FactionLedgerWorkshopScreen extends Screen {
    private static final int BG=0xFF172125, PANEL=0xFF243035, EDGE=0xFF526658;
    private static final int INK=0xFFECF0E9, MUTED=0xFFB6C6B9, GOLD=0xFFDDC992;
    private final Screen previous;
    private JsonObject state, working;
    private int source=0, sourceIndex=0; // 0 new, 1 saved draft, 2 active kingdom
    private int page=0, companyIndex=0, slotIndex=0, equipPage=0;
    private int companyPresetIndex=0;
    private boolean dirty=false, busy=false, closePending=false;
    private String status="Loading faction data...", inspectEntity="";
    private EditBox nameInput, companyInput, presetInput, inspectInput;
    private LivingEntity preview;
    private String previewSignature="";
    private float yaw=0.35f, pitch=-0.12f, zoom=1.0f;
    private boolean rotating;
    private LedgerUi.SearchPicker optionPopup;
    private final LedgerUiLiveEditor liveEditor=LedgerUiLiveEditor.shared();
    private boolean resizingWindow,movingWindow;
    private String presetDraft="";
    private int startMouseX,startMouseY,startX,startY,startW,startH;
    private int x, y, w, h, previewLeft, previewTop, previewWidth, previewHeight;

    private FactionLedgerWorkshopScreen(Screen previous) {
        super(Component.literal("Faction Workshop"));
        this.previous=previous;
    }

    public static void open(Screen previous) {
        Minecraft.getInstance().setScreen(new FactionLedgerWorkshopScreen(previous));
    }

    @Override protected void init() {
        LedgerUiLayout.Bounds frame=LedgerUiLayout.window(width,height,
            LedgerUiPreferences.get("workshopWidth",960),LedgerUiPreferences.get("workshopHeight",680),
            LedgerUiPreferences.get("workshopOffsetX",0),LedgerUiPreferences.get("workshopOffsetY",0));
        x=frame.x();y=frame.y();w=frame.width();h=frame.height();
        if(state==null){buildFrame();load();}else rebuild();
    }

    private static String prop(JsonObject object,String name,String fallback) {
        try {return object!=null && object.has(name) && !object.get(name).isJsonNull()
            ?object.get(name).getAsString():fallback;}
        catch(RuntimeException ex){return fallback;}
    }
    private static JsonObject object(JsonObject o,String key) {
        return o!=null&&o.has(key)&&o.get(key).isJsonObject()?o.getAsJsonObject(key):new JsonObject();
    }
    private static JsonArray array(JsonObject o,String key) {
        return o!=null&&o.has(key)&&o.get(key).isJsonArray()?o.getAsJsonArray(key):new JsonArray();
    }
    private static List<String> strings(JsonArray arr){
        List<String> result=new ArrayList<>();for(JsonElement e:arr)if(e.isJsonPrimitive())result.add(e.getAsString());
        return result;
    }
    private static String display(String str) {
        String v=str==null?"":str;
        int colon=v.indexOf(':');if(colon>=0)v=v.substring(colon+1);
        return v.replaceFirst("^scroll_","").replace('_',' ');
    }
    private static String shorten(String value,int max){return value.length()>max?value.substring(0,max-1)+"…":value;}
    private void label(GuiGraphics g,String s,int posX,int posY,int color){
        int space=Math.max(20,x+w-posX-16);
        // Text on a page may not bleed into the binding or the facing page.
        if(posY>=y+60&&posY<y+h-43){
            LedgerUiLayout.BookSpread pages=workshopPages();
            LedgerUiLayout.Bounds current=posX<pages.right().x()?pages.left():pages.right();
            space=Math.max(8,current.right()-posX-9);
        }
        String shown=font.plainSubstrByWidth(s,space);
        if(shown.length()<s.length())shown=font.plainSubstrByWidth(s,Math.max(4,space-font.width("…")))+"…";
        int readable=color;
        boolean onPreview=posX>=previewLeft&&posX<previewLeft+previewWidth&&posY>=previewTop&&posY<previewTop+previewHeight;
        if(!onPreview){
            if(color==MUTED)readable=0xFF53402C;
            else if(color==GOLD)readable=0xFF986223;
            else if(color==INK)readable=0xFF3C3024;
        }
        LedgerUiStudioDraw.drawString(g,"FactionLedgerWorkshopScreen:label",font,shown,posX,posY,readable,false);
    }
    private void backgroundBox(GuiGraphics g,int l,int t,int r,int b,int c) {
        LedgerUi.pagePanel(g,l,t,r-l,b-t,c!=PANEL && c!=BG);
    }
    private Button button(String text,int bx,int by,int bw,int bh,Runnable click){
        return addRenderableWidget(LedgerUi.button(Component.literal(text), b->click.run())
            .bounds(bx,by,Math.max(16,bw),Math.max(16,bh)).build());
    }
    private Button tabButton(String text,int bx,int by,int bw,int bh,boolean selected,Runnable action){
        Button b=button(text,bx,by,bw,bh,action);
        if(b instanceof LedgerUi.StyledButton themed)themed.selected(selected);
        return b;
    }
    private EditBox edit(String content,int bx,int by,int bw,int limit,Consumer<String> onChange){
        EditBox box=new EditBox(font,bx,by,Math.max(30,bw),20,Component.literal("Value"));
        box.setMaxLength(limit);box.setValue(content);
        box.setResponder(v->{onChange.accept(v);dirty=true;});
        addRenderableWidget(box);return box;
    }
    private void resetPreview(){if(preview!=null)preview.discard();preview=null;previewSignature="";}
    private void load(){
        Minecraft mc=Minecraft.getInstance();MinecraftServer server=mc.getSingleplayerServer();
        if(server==null||mc.player==null){status="In-game Workshop is currently single-player only; use the browser for dedicated servers.";return;}
        UUID uuid=mc.player.getUUID();busy=true;
        server.execute(()->{
            String value=null,problem=null;
            try {value=FactionWebEditor.snapshotForLedger(server,uuid);}
            catch(Exception error){problem=error.getMessage();}
            final String result=value,failure=problem;
            mc.execute(()->{
                if(mc.screen!=this)return;
                busy=false;
                if(failure!=null){status=failure;rebuild();return;}
                try {state=JsonParser.parseString(result).getAsJsonObject();
                    status="Ready: changes are applied only when you save.";
                    selectSource();}
                catch(Exception error){status="Cannot read faction data: "+error.getMessage();rebuild();}
            });
        });
    }
    private void submit(String path,JsonObject data,Runnable after){
        Minecraft mc=Minecraft.getInstance();MinecraftServer server=mc.getSingleplayerServer();
        if(server==null||mc.player==null){status="No integrated server available";return;}
        UUID id=mc.player.getUUID();busy=true;status="Saving...";
        server.execute(()->{
            String value=null,problem=null;
            try{value=FactionWebEditor.editForLedger(server,id,path,data);}
            catch(Exception e){problem=e.getMessage();}
            final String result=value,failure=problem;
            mc.execute(()->{
                if(mc.screen!=this)return;
                busy=false;
                if(failure!=null){status="Save rejected: "+failure;return;}
                status=prop(JsonParser.parseString(result).getAsJsonObject(),"message","Saved");
                dirty=false;
                if(after!=null)after.run();
            });
        });
    }
    private void refreshKeepSelection(){
        Minecraft mc=Minecraft.getInstance();MinecraftServer server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        UUID id=mc.player.getUUID();int oldSource=source;String key=prop(working,"name","");
        busy=true;
        server.execute(()->{
            String data=null,problem=null;
            try{data=FactionWebEditor.snapshotForLedger(server,id);}catch(Exception e){problem=e.getMessage();}
            final String value=data,err=problem;
            mc.execute(()->{
                if(mc.screen!=this)return;
                busy=false;
                if(err!=null){status=err;return;}
                state=JsonParser.parseString(value).getAsJsonObject();
                source=oldSource;
                List<String> names=sourceNames();
                if(source!=0){sourceIndex=0;for(int i=0;i<names.size();i++)
                    if(names.get(i).equalsIgnoreCase(key)){sourceIndex=i;break;}}
                selectSource();
            });
        });
    }
    private List<String> sourceNames(){
        if(state==null)return List.of();
        List<String> keys=new ArrayList<>();
        if(source==1)keys.addAll(object(state,"drafts").keySet());
        if(source==2)for(JsonElement e:array(state,"kingdoms"))keys.add(prop(e.getAsJsonObject(),"name",""));
        return keys;
    }
    private void selectSource(){
        closePending=false;
        if(state==null){rebuild();return;}
        List<String> keys=sourceNames();
        sourceIndex=keys.isEmpty()?0:Math.floorMod(sourceIndex,keys.size());
        if(source==0){
            working=new JsonObject();working.addProperty("name","");
            List<String> cultures=strings(array(state,"cultures"));
            List<String> claimed=new ArrayList<>();
            for(JsonElement e:array(state,"kingdoms"))claimed.add(prop(e.getAsJsonObject(),"culture",""));
            working.addProperty("culture",cultures.stream().filter(c->!claimed.contains(c)).findFirst().orElse(""));
            for(String key:new String[]{"primaryType","secondaryType","personality"}){
                JsonArray pool=array(state,key.equals("primaryType")?"primary":key.equals("secondaryType")?"secondary":"personalities");
                working.addProperty(key,pool.size()>0?prop(pool.get(0).getAsJsonObject(),"id",""):"");
            }
            working.add("companies",new JsonArray());
        } else if(keys.isEmpty()) working=null;
        else if(source==1) working=object(state,"drafts").getAsJsonObject(keys.get(sourceIndex)).deepCopy();
        else {
            JsonObject selected=null;
            for(JsonElement e:array(state,"kingdoms"))if(prop(e.getAsJsonObject(),"name","").equals(keys.get(sourceIndex)))selected=e.getAsJsonObject();
            if(selected!=null){working=new JsonObject();
                for(String key:new String[]{"name","culture","primaryType","secondaryType","personality"})
                    working.addProperty(key,prop(selected,key,""));
                working.add("companies",array(selected,"companyDesigns").deepCopy());
            } else working=null;
        }
        companyIndex=slotIndex=page=equipPage=0;companyPresetIndex=0;optionPopup=null;
        dirty=false;inspectEntity="";resetPreview();rebuild();
    }
    private void changeSource(int next){source=Math.floorMod(next,3);sourceIndex=0;selectSource();}
    private void changePage(int next){page=next;equipPage=0;optionPopup=null;resetPreview();rebuild();}
    private JsonArray companies(){return array(working,"companies");}
    private JsonObject company(){JsonArray companies=companies();return companies.size()>0?companies.get(Math.floorMod(companyIndex,companies.size())).getAsJsonObject():null;}
    private JsonObject unit(){JsonObject c=company();JsonArray units=array(c,"units");return units.size()>0?units.get(Math.floorMod(slotIndex,units.size())).getAsJsonObject():null;}
    private String firstUnit(){JsonArray ids=array(state,"unitItems");return ids.size()>0?ids.get(0).getAsString():"";}
    private JsonObject makeUnit(String item){
        JsonObject u=new JsonObject();u.addProperty("item",item);
        for(String field:new String[]{"mainHand","offHand","head","chest","legs","feet"})u.addProperty(field,"");
        u.addProperty("buff","NONE");
        for(String field:new String[]{"health","damage","armor","speed"})u.addProperty(field,0);
        return u;
    }
    private JsonObject makeCompany(String composition){
        JsonObject c=new JsonObject();c.addProperty("name",display(composition)+" Regiment "+(companies().size()+1));
        c.addProperty("composition",composition);
        JsonArray units=new JsonArray();JsonArray defaults=array(object(state,"defaultRosters"),composition);
        for(int i=0;i<10;i++){
            String v=i<defaults.size()?defaults.get(i).getAsString():"";
            if(!strings(array(state,"unitItems")).contains(v))v=firstUnit();
            units.add(makeUnit(v));
        }
        c.add("units",units);return c;
    }
    /** Workshop shares the exact ornament-aware page inlays with the Ledger. */
    private LedgerUiLayout.BookSpread workshopPages(){
        return LedgerUiLayout.spread(x,y,w,h,118,42);
    }
    private LedgerUiLayout.Bounds workshopLeft(){return workshopPages().left();}
    private LedgerUiLayout.Bounds workshopRight(){return workshopPages().right();}

    private void buildFrame(){clearWidgets();
        int edge=workshopLeft().x()+12;
        button("← Ledger",edge,y+10,Math.min(104,workshopLeft().width()/3),22,()->onClose());
        button("Reload",workshopRight().right()-87,y+10,76,22,
            ()->{if(!dirty)load();else status="Save your edits before reloading.";});
    }
    private void rebuild(){
        optionPopup=null;
        clearWidgets();buildFrame();
        if(state==null){liveEditor.sync(this);return;}
        int top=y+38;
        LedgerUiLayout.Bounds leftPage=workshopLeft(),rightPage=workshopRight();
        int gap=7,navMargin=13;
        int leftTabW=(leftPage.width()-2*navMargin-gap)/2;
        int rightTabW=rightPage.width()-2*navMargin;
        int leftNav=leftPage.x()+navMargin,rightNav=rightPage.x()+navMargin;
        tabButton("New Draft",leftNav,top,leftTabW,20,source==0,()->changeSource(0));
        tabButton("Saved Drafts",leftNav+leftTabW+gap,top,leftTabW,20,source==1,()->changeSource(1));
        tabButton("Kingdoms",rightNav,top,rightTabW,20,source==2,()->changeSource(2));
        if(source!=0){
            button("◀",leftPage.x(),top+25,28,20,()->{sourceIndex--;selectSource();});
            button("▶",rightPage.right()-28,top+25,28,20,()->{sourceIndex++;selectSource();});
        }
        if(working==null){liveEditor.sync(this);return;}
        int tabsY=top+51;
        tabButton("Identity",leftNav,tabsY,leftTabW,20,page==0,()->changePage(0));
        tabButton("Regiment designs",leftNav+leftTabW+gap,tabsY,leftTabW,20,page==1,()->changePage(1));
        tabButton("Unit customizer",rightNav,tabsY,rightTabW,20,page==2,()->changePage(2));
        if(page==0)buildIdentity(tabsY+26);
        if(page==1)buildCompanies(tabsY+26);
        if(page==2)buildUnit(tabsY+26);
        if(source!=2 && page!=0 && prop(working,"name","").trim().isBlank()){
            button("! Name kingdom before saving",rightPage.x(),y+64,
                Math.min(235,rightPage.width()),18,()->changePage(0));
        }
        int footer=y+h-73;
        int saveGap=8,saveWidth=(leftPage.width()-saveGap)/2;
        if(source==2){
            button("Save identity",leftPage.x(),footer,saveWidth,22,()->saveIdentity());
            button("Save designs",leftPage.x()+saveWidth+saveGap,footer,saveWidth,22,()->saveDesigns());
        } else {
            button("Save draft",leftPage.x(),footer,saveWidth,22,()->saveDraft(false));
            button("Finalize kingdom",leftPage.x()+saveWidth+saveGap,footer,saveWidth,22,()->saveDraft(true));
        }
        liveEditor.sync(this);
    }
    /** A genuine selectable dropdown, rather than cycling hundreds of registry entries. */
    private void cycleField(String title,JsonObject target,String field,List<String> pool,int rowX,int rowY,int rowW){
        String current=prop(target,field,"");
        String displayValue=current.isBlank()?"Keep unit default":display(current);
        button(title+": "+displayValue+"  ▾",rowX,rowY,rowW,20,()->{
            openOptions(title,pool,current,rowX,rowY,rowW,value->{
                if(field.equals("health")||field.equals("damage")||field.equals("armor")||field.equals("speed")){
                    try{target.addProperty(field,Integer.parseInt(value));}
                    catch(NumberFormatException e){return;}
                }else target.addProperty(field,value);
                dirty=true;
                if(page==2)resetPreview();
                rebuild();
            });
        });
    }

    private void openOptions(String title,List<String> options,String selected,int bx,int by,int bw,Consumer<String> onSelect){
        if(options.isEmpty()){status="No options available for "+title;return;}
        optionPopup=new LedgerUi.SearchPicker(font,width,height,title,options,selected,bx,by,bw,onSelect);
    }

    private List<String> profileIds(String key){
        List<String> ids=new ArrayList<>();for(JsonElement e:array(state,key))ids.add(prop(e.getAsJsonObject(),"id",""));
        return ids;
    }
    private void buildIdentity(int top){
        int density=LedgerUiPreferences.get("uiDensity",1);
        LedgerUiLayout.Bounds page=workshopLeft();
        int left=page.x()+7, row=Math.max(22,Math.min(density==0?27:density==2?38:33,(h-184)/6));
        int formWidth=page.width()-14;
        if(source!=2){
            nameInput=edit(prop(working,"name",""),left+95,top+2,Math.max(140,formWidth-95),40,v->working.addProperty("name",v));
        }
        List<String> cultures=strings(array(state,"cultures"));
        if(source!=2)cycleField("Culture",working,"culture",cultures,left,top+row,formWidth);
        cycleField("Primary",working,"primaryType",profileIds("primary"),left,top+row*2,formWidth);
        cycleField("Secondary",working,"secondaryType",profileIds("secondary"),left,top+row*3,formWidth);
        cycleField("Personality",working,"personality",profileIds("personalities"),left,top+row*4,formWidth);
    }
    /** Two-page company editor: editable controls on left, live roster summary on right. */
    private void buildCompanies(int top){
        JsonArray arr=companies();LedgerUiLayout.Bounds page=workshopLeft();
        int left=page.x()+7,formWidth=page.width()-14;
        if(arr.size()>0)companyIndex=Math.floorMod(companyIndex,arr.size());
        if(arr.size()>0){
            button("◀",left,top,28,20,()->{companyIndex=Math.floorMod(companyIndex-1,companies().size());rebuild();});
            button("▶",left+formWidth-28,top,28,20,()->{companyIndex=(companyIndex+1)%companies().size();rebuild();});
            JsonObject c=company();
            companyInput=edit(prop(c,"name",""),left+98,top+32,Math.max(110,formWidth-98),50,v->c.addProperty("name",v));
            List<String> compositions=strings(array(state,"compositions"));
            button("Composition: "+display(prop(c,"composition",""))+"  ▾",left,top+64,formWidth,22,
                ()->openOptions("Regiment composition",compositions,prop(c,"composition",""),left,top+64,formWidth,this::selectComposition));
            int half=(formWidth-8)/2;
            button("Remove selected",left,top+97,half,21,()->{
                companies().remove(companyIndex);companyIndex=Math.max(0,companyIndex-1);dirty=true;rebuild();});
            button("Duplicate",left+half+8,top+97,half,21,()->{
                if(companies().size()>=32){status="Maximum 32 regiment designs";return;}
                JsonObject copy=c.deepCopy();copy.addProperty("name",prop(copy,"name","Regiment")+" Copy");
                companies().add(copy);companyIndex=companies().size()-1;dirty=true;rebuild();});
            button("Customize unit slots",left,top+130,formWidth,22,()->changePage(2));
            presetInput=edit(presetDraft,left,top+165,Math.max(100,half),40,v->presetDraft=v);
            button("Save regiment preset",left+half+8,top+165,half,20,()->savePreset("company",c));
            List<String> names=new ArrayList<>(object(state,"companyPresets").keySet());
            if(!names.isEmpty()){
                companyPresetIndex=Math.floorMod(companyPresetIndex,names.size());
                button("Apply saved regiment preset ▾",left,top+195,formWidth,20,()->{
                    openOptions("Regiment presets",names,"",left,top+195,formWidth,chosen->{
                        JsonObject preset=object(state,"companyPresets").getAsJsonObject(chosen).deepCopy();
                        companies().set(companyIndex,preset);dirty=true;rebuild();
                    });
                });
            }
        }else button("+ Create a regiment",left,top+39,formWidth,25,()->addCompany("INFANTRY"));
        List<String> categories=strings(array(state,"compositions"));
        int footer=y+h-129,half=(formWidth-8)/2;
        button("+ Infantry",left,footer,half,20,()->addCompany("INFANTRY"));
        button("+ Archers",left+half+8,footer,half,20,()->addCompany("ARCHERS"));
        button("+ Choose type ▾",left,footer+24,formWidth,20,()->{
            openOptions("New regiment composition",categories,"",left,footer+24,formWidth,this::addCompany);});
    }
    private void selectComposition(String next){
        JsonObject old=company();if(old==null)return;
        if(next.equals(prop(old,"composition","")))return;
        JsonObject replacement=makeCompany(next);
        replacement.addProperty("name",prop(old,"name","Regiment"));
        companies().set(companyIndex,replacement);
        slotIndex=0;resetPreview();dirty=true;
        status="Composition changed; the regiment roster was reset to its default "+display(next)+" units.";
        rebuild();
    }
    private void addCompany(String composition){
        if(companies().size()>=32){status="Maximum 32 regiment designs";return;}
        if(firstUnit().isEmpty()){status="Hundred Years War recruitment items not detected";return;}
        companies().add(makeCompany(composition));companyIndex=companies().size()-1;slotIndex=0;dirty=true;rebuild();
    }
    private void buildUnit(int top){
        JsonObject c=company();if(c==null)return;
        JsonArray units=array(c,"units");if(units.size()==0)return;
        slotIndex=Math.floorMod(slotIndex,units.size());
        int density=LedgerUiPreferences.get("uiDensity",1);
        LedgerUiLayout.Bounds leftPage=workshopLeft(),rightPage=workshopRight();
        int left=leftPage.x()+7, aw=leftPage.width()-14;
        int step=Math.max(19,Math.min(density==0?20:density==2?30:25,(h-240)/8));
        // Eight visible selectors must end above the lower page inlay at every GUI size.
        int rowStride=Math.max(22,Math.min(step+3,(h-80-(top+53-y)-20)/7));
        for(int i=0;i<10;i++){
            final int index=i;
            int bx=left+(i%5)*(aw/5),by=top+(i/5)*23;
            tabButton((i+1)+" "+display(prop(units.get(i).getAsJsonObject(),"item","")),
                bx,by,aw/5-4,21,i==slotIndex,
                ()->{slotIndex=index;inspectEntity="";resetPreview();rebuild();});
        }
        int start=top+53;
        previewLeft=left;previewTop=start+4;
        previewWidth=aw;
        previewHeight=Math.max(100,y+h-131-previewTop);
        int right=rightPage.x()+7,rw=rightPage.width()-14;
        JsonObject u=unit();
        int fieldY=start;
        List<String> ids=strings(array(state,"unitItems"));
        cycleField("Unit",u,"item",ids,right,fieldY,rw);fieldY+=rowStride;
        // At larger window sizes show the entire loadout and stats together.
        // Compact windows retain the two-page mode so nothing overlaps.
        boolean allFields=fieldY+11*rowStride+28<y+h-64;
        if(!allFields){button(equipPage==0?"Equipment ›":"‹ Equipment",right,fieldY,rw,20,
            ()->{equipPage=(equipPage+1)%2;rebuild();});fieldY+=rowStride;}
        if(allFields||equipPage==0){
            for(String key:new String[]{"mainHand","offHand","head","chest","legs","feet"}){
                cycleField(switch(key){case "mainHand"->"Weapon";case "offHand"->"Offhand";case "head"->"Helmet";
                        case "chest"->"Chest";case "legs"->"Legs";default->"Boots";},
                        u,key,strings(array(object(state,"equipment"),key)),right,fieldY,rw);
                fieldY+=rowStride;
            }
        }
        if(allFields||equipPage==1){
            cycleField("Effect",u,"buff",strings(array(object(state,"equipment"),"buffs")),right,fieldY,rw);
            fieldY+=rowStride;
            for(String key:new String[]{"health","damage","armor","speed"}){
                int max=switch(key){case "health"->10;case "damage"->3;case "armor"->4;default->20;};
                List<String> values=new ArrayList<>();for(int j=0;j<=max;j++)values.add(Integer.toString(j));
                cycleField("+"+key,u,key,values,right,fieldY,rw);fieldY+=rowStride;
            }
        }
        // An inspector is visual-only. It never overwrites the HYW roster slot.
        int insY=y+h-99;
        if(previewWidth>=155){
            inspectInput=new EditBox(font,previewLeft,insY,Math.max(120,previewWidth-64),20,Component.literal("Preview entity ID"));
            inspectInput.setMaxLength(110);inspectInput.setValue(inspectEntity);
            inspectInput.setResponder(v->inspectEntity=v);
            addRenderableWidget(inspectInput);
            button("View",previewLeft+previewWidth-58,insY,58,20,()->{resetPreview();rebuild();});
        }
        if(fieldY+21<y+h-96){
            button("Copy gear to same troops",right,fieldY,rw,20,()->{
                JsonObject original=unit();String id=prop(original,"item","");
                for(int i=0;i<units.size();i++)if(i!=slotIndex&&id.equals(prop(units.get(i).getAsJsonObject(),"item","")))
                    units.set(i,original.deepCopy());
                dirty=true;status="Copied customization to matching slots";rebuild();});
        }
        // Unit presets are intentionally omitted from the in-game customizer.
        // Company presets remain available in Company designs, and the web
        // editor can still access previously saved unit presets.
    }
    private void reloadPresetsWithoutDiscardingEdits(){
        Minecraft mc=Minecraft.getInstance();MinecraftServer server=mc.getSingleplayerServer();
        if(server==null||mc.player==null)return;
        UUID id=mc.player.getUUID();
        server.execute(()->{
            String value=null;
            try{value=FactionWebEditor.snapshotForLedger(server,id);}catch(Exception ignored){}
            final String snapshot=value;
            mc.execute(()->{
                if(mc.screen!=this||snapshot==null)return;
                // Preserve unsaved company designs and loadouts while refreshing
                // the shared preset lists from the server.
                JsonObject fresh=JsonParser.parseString(snapshot).getAsJsonObject();
                state.add("unitPresets",object(fresh,"unitPresets").deepCopy());
                state.add("companyPresets",object(fresh,"companyPresets").deepCopy());
                rebuild();
            });
        });
    }
    private void savePreset(String kind,JsonObject value){
        String preset=presetInput==null?"":presetInput.getValue().trim();
        if(preset.isBlank()){status="Enter a name for this preset";return;}
        JsonObject data=new JsonObject();data.addProperty("kind",kind);data.addProperty("name",preset);
        data.add("value",value.deepCopy());
        boolean draftWasDirty=dirty;
        submit("/api/preset/save",data,()->{
            dirty=draftWasDirty; // A preset save does NOT save the draft using it.
            reloadPresetsWithoutDiscardingEdits();
        });
    }
    private void saveDraft(boolean finalize){
        if(working==null)return;
        String draftName=prop(working,"name","").trim();
        if(draftName.isBlank()){
            status="Enter a kingdom name on the Identity tab before saving your draft.";
            page=0;
            rebuild();
            if(nameInput!=null)setFocused(nameInput);
            return;
        }
        JsonObject draft=working.deepCopy();
        draft.addProperty("name",draftName);
        submit("/api/draft/save",draft,()->{
            if(!finalize){source=1;status="Saved draft. Finalize only when its regiments are ready.";refreshKeepSelection();return;}
            JsonObject arg=new JsonObject();arg.addProperty("name",prop(draft,"name",""));
            String name=prop(draft,"name","");
            submit("/api/draft/finalize",arg,()->{
                source=2;sourceIndex=0;status="Kingdom finalized without free troops or territory.";refreshKeepSelection();
            });
        });
    }
    private void saveIdentity(){
        JsonObject data=new JsonObject();
        for(String key:new String[]{"name","primaryType","secondaryType","personality"})
            data.addProperty(key,prop(working,key,""));
        submit("/api/kingdom/update",data,()->{status="Kingdom identity saved.";});
    }
    private void saveDesigns(){
        JsonObject data=new JsonObject();data.addProperty("name",prop(working,"name",""));
        data.add("companies",companies().deepCopy());
        submit("/api/kingdom/designs",data,()->{status="Future regiment designs saved.";});
    }
    private String currentPreviewId(){
        if(!inspectEntity.isBlank())return inspectEntity.trim();
        JsonObject u=unit();if(u==null)return "";
        return prop(object(state,"unitEntityTypes"),prop(u,"item",""),"");
    }
    private void ensurePreview(){
        if(state==null||page!=2||unit()==null||minecraft==null||minecraft.level==null)return;
        String entityId=currentPreviewId();JsonObject equipment=unit();
        String key=entityId+"|"+(inspectEntity.isBlank()?equipment.toString():"");
        if(key.equals(previewSignature))return;
        resetPreview();previewSignature=key;
        try {
            ResourceLocation id=ResourceLocation.tryParse(entityId);
            if(id==null||!BuiltInRegistries.ENTITY_TYPE.containsKey(id))return;
            EntityType<?> type=BuiltInRegistries.ENTITY_TYPE.get(id);
            Entity entity=type.create(minecraft.level);
            if(!(entity instanceof LivingEntity mob)){
                if(entity!=null)entity.discard();return;
            }
            preview=mob;
            preview.moveTo(minecraft.player.getX(),minecraft.player.getY(),minecraft.player.getZ(),0,0);
            preview.tickCount=40;
            preview.yBodyRot=preview.yBodyRotO=preview.yHeadRot=preview.yHeadRotO=0;
            if(inspectEntity.isBlank()){
                assign(preview,equipment,"mainHand",EquipmentSlot.MAINHAND);
                assign(preview,equipment,"offHand",EquipmentSlot.OFFHAND);
                assign(preview,equipment,"head",EquipmentSlot.HEAD);
                assign(preview,equipment,"chest",EquipmentSlot.CHEST);
                assign(preview,equipment,"legs",EquipmentSlot.LEGS);
                assign(preview,equipment,"feet",EquipmentSlot.FEET);
            }
        }catch(RuntimeException e){status="Preview unavailable: "+e.getMessage();resetPreview();}
    }
    private static void assign(LivingEntity mob,JsonObject unit,String field,EquipmentSlot slot){
        String value=prop(unit,field,"");if(value.isBlank())return;
        ResourceLocation id=ResourceLocation.tryParse(value);
        if(id!=null&&BuiltInRegistries.ITEM.containsKey(id))mob.setItemSlot(slot,new ItemStack(BuiltInRegistries.ITEM.get(id)));
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
        renderBackground(g,mouseX,mouseY,delta);
        LedgerUi.openLedger(g,x,y,w,h);
        // Never cover the Back or Reload buttons, even in a resized workshop.
        int headerX=workshopLeft().x()+Math.min(104,workshopLeft().width()/3)+28;
        int headerRight=workshopRight().right()-105;
        LedgerUi.header(g,font,"REALMFORGE  /  FACTION WORKSHOP","Design identities, regiments and troops",
            headerX,y+6,Math.max(90,headerRight-headerX));
        // The pages are defined by the book's actual binding; no floating page labels.
        if(state!=null){
            String sourceLabel=source==0?"New kingdom draft":source==1?"Saved draft":"Existing kingdom";
            String name=working==null?"No selection":prop(working,"name","Unnamed");
            label(g,sourceLabel+"  ·  "+shorten(name,28)+(dirty?"  * unsaved":""),x+46,y+68,INK);
            if(working!=null&&page==0){
                int yy=y+117;
                if(source!=2&&nameInput!=null)LedgerUiTheme.drawFieldFrame(g,nameInput.getX()-2,nameInput.getY()-2,nameInput.getWidth()+4,nameInput.getHeight()+4,false);
                LedgerUiLayout.Bounds leftPage=workshopLeft(),rightPage=workshopRight();
                int artX=rightPage.x()+8,artY=y+142;
                int artW=rightPage.width()-16;
                int artH=Math.min(205,Math.max(96,h-294));
                LedgerUiTheme.pictureWithin(g,LedgerUiTheme.ILL_WORKSHOP_IDENTITY,
                    new LedgerUiLayout.Bounds(rightPage.x(),y+132,rightPage.width(),artH+24),
                    new LedgerUiLayout.Bounds(artX,artY,artW,artH));
                if(source!=2)label(g,"Kingdom name",leftPage.x()+7,yy+4,MUTED);
                label(g,"Culture: "+prop(working,"culture",""),leftPage.x()+7,y+h-140,MUTED);
                label(g,"Culture, personality and type rules stay unchanged.",leftPage.x()+7,y+h-124,MUTED);
                label(g,"Preview & Details",rightPage.x()+12,artY+artH+12,GOLD);
                label(g,"Values use the existing kingdom simulation rules.",rightPage.x()+12,artY+artH+29,MUTED);
            }
            if(working!=null&&page==1){
                JsonArray comps=companies();
                String current=comps.size()==0?"No regiments yet":prop(company(),"name","Regiment");
                if(companyInput!=null)LedgerUiTheme.drawFieldFrame(g,companyInput.getX()-2,companyInput.getY()-2,companyInput.getWidth()+4,companyInput.getHeight()+4,false);
                if(presetInput!=null)LedgerUiTheme.drawFieldFrame(g,presetInput.getX()-2,presetInput.getY()-2,presetInput.getWidth()+4,presetInput.getHeight()+4,false);
                LedgerUiLayout.Bounds right=workshopRight();
                int detailsX=right.x()+5,detailsW=right.width()-10;
                LedgerUiTheme.section(g,detailsX,y+143,detailsW,Math.max(135,h-259));
                label(g,"REGIMENT ROSTER",detailsX+12,y+154,GOLD);
                if(comps.isEmpty()){
                    label(g,"Create a regiment on the facing page.",detailsX+12,y+185,MUTED);
                }else{
                    JsonObject active=company();JsonArray list=array(active,"units");
                    label(g,"Composition: "+display(prop(active,"composition","")),detailsX+12,y+173,MUTED);
                    for(int i=0;i<Math.min(10,list.size());i++){
                        JsonObject troop=list.get(i).getAsJsonObject();
                        int yy=y+195+i*16;
                        if(yy>=y+h-100)break;
                        label(g,(i+1)+". "+display(prop(troop,"item","")),detailsX+14,yy,INK);
                    }
                }
                label(g,"Regiment "+(comps.isEmpty()?0:companyIndex+1)+" / "+comps.size()+"  ·  "+shorten(current,30),workshopLeft().x()+7,y+114,GOLD);
                if(comps.size()>0){
                    label(g,"Regiment name",workshopLeft().x()+7,y+134,MUTED);
                    label(g,"Regiment preset name",workshopLeft().x()+7,y+242,MUTED);
                    label(g,"Designs affect future recruits, not existing soldiers.",workshopRight().x()+12,y+h-93,MUTED);
                }
            }
            if(working!=null&&page==2){
                if(company()==null){label(g,"Create a regiment first in Regiment designs.",x+15,y+138,MUTED);}
                else {
                    ensurePreview();
                    // Open stage, not a close 'back wall'. Give rotated models visual breathing room.
                    g.fill(previewLeft-3,previewTop-3,previewLeft+previewWidth+3,previewTop+previewHeight+3,0xFF6D4A2D);
                    g.fill(previewLeft-1,previewTop-1,previewLeft+previewWidth+1,previewTop+previewHeight+1,0xFFB8955A);
                    g.fill(previewLeft,previewTop,previewLeft+previewWidth,previewTop+previewHeight,0xFF10191F);
                    g.fill(previewLeft+2,previewTop+2,previewLeft+previewWidth-2,previewTop+3,0xFF335149);
                    if(preview!=null){
                        float extent=Math.max(0.6f,Math.max(preview.getBbHeight(),preview.getBbWidth()*1.2f));
                        int space=LedgerUiPreferences.get("previewSpace",88);
                        float size=Math.max(8,Math.min(Math.max(30,previewWidth-space),Math.max(40,previewHeight-space))/extent*zoom);
                        float cy=previewTop+previewHeight*0.53f;
                        // Clip the actual HYW entity, arms and equipment to the stage mat.
                        g.enableScissor(previewLeft+2,previewTop+3,
                            previewLeft+previewWidth-2,previewTop+previewHeight-3);
                        try{
                            // Actual Minecraft renderer, not a synthetic troop illustration.
                            InventoryScreen.renderEntityInInventory(g,
                                previewLeft+previewWidth/2f,cy,size,
                                new Vector3f(0f,preview.getBbHeight()/2f,0f),
                                new Quaternionf().rotateZ((float)Math.PI).rotateX(pitch).rotateY(yaw),null,preview);
                        }catch(RuntimeException e){label(g,"Renderer unavailable",previewLeft+10,previewTop+22,MUTED);}
                        finally{g.disableScissor();}
                    } else label(g,"Entity unavailable for native preview",previewLeft+8,previewTop+22,MUTED);
                    label(g,"Drag to rotate · scroll to zoom",previewLeft+5,previewTop+previewHeight-13,MUTED);
                    label(g,"Inspect entity ID (visual only)",previewLeft,y+h-111,MUTED);
                }
            }
        }
        g.fill(workshopLeft().x(),y+h-80,workshopLeft().right(),y+h-79,EDGE);
        g.fill(workshopRight().x(),y+h-80,workshopRight().right(),y+h-79,EDGE);
        // The missing-name warning occupies the status row on company/unit pages;
        // do not draw another status label behind it.
        boolean nameWarning = source!=2 && page!=0 && working!=null
            && prop(working,"name","").trim().isBlank();
        if(!nameWarning&&!liveEditor.editing())label(g,shorten(status,Math.max(15,workshopRight().width()/6)),
            workshopRight().x()+6,y+69,busy?GOLD:MUTED);
        super.render(g,mouseX,mouseY,delta);
        liveEditor.draw(g,mouseX,mouseY);
        if(liveEditor.editing()&&!nameWarning){
            LedgerUiStudioDraw.drawString(g,"FactionLedgerWorkshopScreen:598:4",font,
                "UI edit active · Escape to finish",workshopRight().x()+6,y+69,0xFF68451B,false);
        }
        g.fill(x+w-15,y+h-15,x+w-3,y+h-3,LedgerUi.ACCENT);
        g.fill(x+w-12,y+h-12,x+w-3,y+h-3,LedgerUi.BG);
        if(optionPopup!=null)optionPopup.draw(g,mouseX,mouseY,delta);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(liveEditor.editing())return liveEditor.click(this,mx,my,button);
        if(optionPopup!=null){LedgerUi.SearchPicker clickedPopup=optionPopup;clickedPopup.click(mx,my,button);if(optionPopup==clickedPopup&&clickedPopup.isClosed())optionPopup=null;return true;}
        if(button==0&&mx>=x+w-17&&my>=y+h-17&&mx<=x+w+2&&my<=y+h+2){
            resizingWindow=true;startMouseX=(int)mx;startMouseY=(int)my;startW=w;startH=h;return true;
        }
        if(button==0&&mx>=x+106&&mx<=x+w-214&&my>=y+4&&my<=y+32){
            movingWindow=true;startMouseX=(int)mx;startMouseY=(int)my;startX=x;startY=y;return true;
        }
        if(button==0&&page==2&&preview!=null&&mx>=previewLeft&&mx<=previewLeft+previewWidth
            &&my>=previewTop&&my<=previewTop+previewHeight){rotating=true;return true;}
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(liveEditor.editing())return liveEditor.drag(mx,my,button);
        if(optionPopup!=null)return true;
        if(button==0&&resizingWindow){
            int minW=Math.min(600,width-12),minH=Math.min(430,height-12);
            w=LedgerUi.clamp(startW+(int)mx-startMouseX,minW,Math.max(minW,width-x-6));
            h=LedgerUi.clamp(startH+(int)my-startMouseY,minH,Math.max(minH,height-y-6));
            rebuild();return true;
        }
        if(button==0&&movingWindow){
            x=LedgerUi.clamp(startX+(int)mx-startMouseX,6,Math.max(6,width-w-6));
            y=LedgerUi.clamp(startY+(int)my-startMouseY,6,Math.max(6,height-h-6));
            rebuild();return true;
        }
        if(rotating&&button==0){yaw+=(float)dx*0.018f;pitch=Math.max(-1.2f,Math.min(1.2f,pitch-(float)dy*0.013f));return true;}
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(liveEditor.editing())return liveEditor.release(button);
        if(button==0&&(resizingWindow||movingWindow)){
            resizingWindow=false;movingWindow=false;
            LedgerUiPreferences.set("workshopWidth",w);LedgerUiPreferences.set("workshopHeight",h);
            LedgerUiPreferences.set("workshopOffsetX",x-(width-w)/2);
            LedgerUiPreferences.set("workshopOffsetY",y-(height-h)/2);
            return true;
        }
        if(button==0&&rotating){rotating=false;return true;}
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double scrollX,double scrollY){
        if(optionPopup!=null)return optionPopup.wheel(scrollY);
        if(page==2&&mx>=previewLeft&&mx<=previewLeft+previewWidth
            &&my>=previewTop&&my<=previewTop+previewHeight){
            zoom=Math.max(0.35f,Math.min(3.5f,zoom+(float)scrollY*0.12f));return true;
        }
        return super.mouseScrolled(mx,my,scrollX,scrollY);
    }
    @Override public boolean keyPressed(int code,int scan,int modifiers){
        if(liveEditor.editing()&&code==256){liveEditor.editing(false);return true;}
        if(optionPopup!=null){LedgerUi.SearchPicker activePopup=optionPopup;activePopup.key(code,scan,modifiers);if(optionPopup==activePopup&&activePopup.isClosed())optionPopup=null;return true;}
        return super.keyPressed(code,scan,modifiers);
    }
    @Override public boolean charTyped(char character,int modifiers){
        if(optionPopup!=null)return optionPopup.character(character,modifiers);
        return super.charTyped(character,modifiers);
    }
    @Override public void onClose(){
        if(dirty&&!closePending){
            closePending=true;
            status="Unsaved changes. Press Back or Escape again to discard them, or Save first.";
            return;
        }
        resetPreview();Minecraft.getInstance().setScreen(previous);
    }
    @Override public boolean isPauseScreen(){return false;}
}
