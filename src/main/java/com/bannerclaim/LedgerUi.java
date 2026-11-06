package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Dependency-free shared controls for Realmforge screens (Minecraft 1.21.1).
 * Presentation only. This class never writes to a world, performs an economic
 * transaction or bypasses any of the server's existing validation.
 *
 * The UI supports both parchment pages (existing ledger copy stays legible)
 * and dark workshop surfaces while sharing the same accessible keyboard-
 * operable controls, search pickers, focus/hover styling and layout helpers.
 */
public final class LedgerUi {
    private LedgerUi() {}
    public static final int BG=0xFF162126, SURFACE=0xFF25343A, SURFACE_ALT=0xFF2D4041;
    public static final int BORDER=0xFF57726A, ACCENT=0xFFC8AE70, INK=0xFFF2F0E5;
    public static final int SECONDARY=0xFFBDCAC0, PAPER=0xFFE8DCC5, PAPER_INK=0xFF453526;
    public static final int DANGER=0xFF9A544C, SUCCESS=0xFF4E8068;
    public static final int LEATHER_DARK=0xFF2F1F17, LEATHER=0xFF543726, LEATHER_LIGHT=0xFF714D36;
    public static final int PAGE=0xFFEEE1C8, PAGE_ALT=0xFFE6D7BA, PAGE_EDGE=0xFFC8B089;
    public static final int PAGE_RULE=0xFFB79C6F, PAGE_SHADOW=0x55311F14, SPINE=0xFF40291D;

    public enum Tone { STANDARD, PRIMARY, DANGER, MUTED }
    public static int accent(){
        return switch(clamp(LedgerUiPreferences.get("themeAccent",0),0,3)){
            case 1->0xFF91CBA7;case 2->0xFF88B5E8;case 3->0xFFE39D94;default->ACCENT;
        };
    }

    /** Shared primitives for constructing custom panels without vanilla fixed-size widgets. */
    public static void divider(GuiGraphics g,int x,int y,int width,boolean parchment){
        g.fill(x,y,x+width,y+1,parchment?0xFFB3A27C:BORDER);
        g.fill(x,y+1,x+width,y+2,parchment?0x77FFFFFF:0x446FA38E);
    }
    public static void title(GuiGraphics g,Font font,String text,int x,int y,int maxWidth,int color){
        LedgerUiStudioDraw.drawString(g,"LedgerUi:title",font,trim(font,text,Math.max(8,maxWidth)),x,y,color,false);
    }
    /** Draw a resource-pack-aware GUI sprite; useful for customizable heraldry and separators. */
    public static void sprite(GuiGraphics g,ResourceLocation sprite,int x,int y,int width,int height){
        if(sprite!=null&&width>0&&height>0)g.blitSprite(sprite,x,y,width,height);
    }
    public static void icon(GuiGraphics g,ResourceLocation itemId,int x,int y){
        if(itemId!=null&&BuiltInRegistries.ITEM.containsKey(itemId))
            g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(itemId)),x,y);
    }
    /** Panel spacing remains adjustable independently of Minecraft's global GUI scale. */
    public static int spacing(int compact,int standard,int spacious){
        return switch(clamp(LedgerUiPreferences.get("uiDensity",1),0,2)){
            case 0->compact;case 2->spacious;default->standard;
        };
    }

    public static Builder button(Component text, Button.OnPress action) {
        return new Builder(text, action);
    }
    public static final class Builder {
        private final Component label;
        private final Button.OnPress press;
        private int x,y,width=150,height=20;
        private Tone tone=Tone.STANDARD;
        private Tooltip tooltip;
        private Builder(Component label,Button.OnPress press) {this.label=label;this.press=press;}
        public Builder bounds(int x,int y,int width,int height) {
            this.x=x;this.y=y;this.width=width;this.height=height;return this;
        }
        public Builder tone(Tone tone){this.tone=tone;return this;}
        public Builder tooltip(Tooltip tooltip){this.tooltip=tooltip;return this;}
        public Button build(){
            StyledButton button=new StyledButton(x,y,width,height,label,press,tone);
            LedgerUiTheme.applyDefaultSkin(button);
            if(tooltip!=null)button.setTooltip(tooltip);
            else if(Minecraft.getInstance().font.width(label)>width-10)
                button.setTooltip(Tooltip.create(label));
            return button;
        }
    }
    public static final class StyledButton extends Button {
        private Tone tone;
        private boolean selected;
        private int studioBackground=-1,studioBorder=-1,studioText=-1,studioScale=100,studioLayer=0;
        private String studioFont="minecraft:default";
        private boolean studioNineSlice;
        private String skinNormal="",skinHover="",skinPressed="",skinDisabled="";
        private StyledButton(int x,int y,int width,int height,Component text,OnPress press,Tone tone){
            super(x,y,width,height,text,press,DEFAULT_NARRATION);
            this.tone=tone;
            String label=text.getString().toLowerCase(Locale.ROOT);
            if(tone==Tone.STANDARD && (label.contains("delete")||label.contains("disband")||label.startsWith("remove")
                    ||label.equals("war")||label.contains("declare war")))this.tone=Tone.DANGER;
        }
        public StyledButton selected(boolean value){selected=value;return this;}
        public StyledButton tone(Tone value){tone=value;return this;}
        /** Read actual rendered palette when copying a button's color scheme. */
        public int studioEffectiveBackground(){
            return studioBackground!=-1?studioBackground:!active?0xFF3B4445
                :selected?0xFF3D634E:tone==Tone.DANGER?0xFF67403B
                :tone==Tone.PRIMARY?0xFF476A56:tone==Tone.MUTED?0xFF2B363B:0xFF29413E;
        }
        public int studioEffectiveBorder(){
            return studioBorder!=-1?studioBorder:!active?0xFF57605D
                :selected?0xFFE8CF88:tone==Tone.DANGER?0xFFAF6860:0xFF63897B;
        }
        public int studioEffectiveText(){
            return studioText!=-1?studioText:!active?0xFF9AA7A2:0xFFF1F3EB;
        }
        public StyledButton studioColors(int bg,int border,int text){
            this.studioBackground=bg;this.studioBorder=border;this.studioText=text;return this;
        }
        public StyledButton studioType(int scale,String fontId){
            this.studioScale=clamp(scale,50,400);this.studioFont=fontId;return this;
        }
        public StyledButton studioLayer(int z){this.studioLayer=clamp(z,-20,20);return this;}
        public StyledButton studioNineSlice(boolean enabled){studioNineSlice=enabled;return this;}
        /** Image skin changes only the drawing: original onPress action and editable label are preserved. */
        public StyledButton studioImages(String normal,String hover,String pressed,String disabled){
            skinNormal=normal;skinHover=hover;skinPressed=pressed;skinDisabled=disabled;return this;
        }
        @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float delta){
            g.pose().pushPose();g.pose().translate(0,0,studioLayer*8.0f);
            int l=getX(),t=getY(),r=l+getWidth(),b=t+getHeight();
            boolean hover=isHovered;
            int base= !active?0xFF3B4445 : tone==Tone.DANGER?0xFF67403B : tone==Tone.PRIMARY?0xFF476A56
                :tone==Tone.MUTED?0xFF2B363B:0xFF29413E;
            int edge= !active?0xFF57605D : selected?0xFFE8CF88 :hover?0xFFE1C88D :tone==Tone.DANGER?0xFFAF6860:0xFF63897B;
            if(selected)base=0xFF3D634E;
            else if(hover&&active)base=tone==Tone.DANGER?0xFF83514A:0xFF3D6556;
            int thick=clamp(LedgerUiPreferences.get("buttonBorder",1),1,3);
            if(studioBackground!=-1)base=studioBackground;
            if(studioBorder!=-1)edge=studioBorder;
            String skin=!active&&!skinDisabled.isBlank()?skinDisabled
                :selected&&!skinPressed.isBlank()?skinPressed
                :hover&&!skinHover.isBlank()?skinHover:skinNormal;
            boolean textured=LedgerUiStudioAssets.drawIfPresent(g,skin,l,t,getWidth(),getHeight(),studioNineSlice);
            if(!textured){
            g.fill(l,t,r,b,selected?accent():edge);
            g.fill(l+thick,t+thick,r-thick,b-thick,base);
            if(getWidth()>6&&getHeight()>6){
                g.fill(l+2,t+2,r-2,t+3,hover?0x668FE0A8:0x333BC29D);
                if(selected)g.fill(l+2,b-3,r-2,b-2,accent());
            }
            }
            int textColor=!active?0xFF9AA7A2:LedgerUiPreferences.enabled("highContrast",false)?0xFFFFFFFF:0xFFF1F3EB;
            if(studioText!=-1)textColor=studioText;
            String full=getMessage().getString();
            Font font=Minecraft.getInstance().font;
            float factor=studioScale/100f;
            int maxWidth=Math.max(4,(int)((getWidth()-10)/factor));
            String shown=font.plainSubstrByWidth(full,maxWidth);
            if(shown.length()<full.length())shown=font.plainSubstrByWidth(full,Math.max(4,maxWidth-font.width("…")))+"…";
            g.pose().pushPose();
            g.pose().translate(l+getWidth()/2f,t+getHeight()/2f,0);
            g.pose().scale(factor,factor,1f);
            ResourceLocation face=ResourceLocation.tryParse(studioFont);
            Component caption=Component.literal(shown);
            if(face!=null)caption=caption.copy().withStyle(style->style.withFont(face));
            g.drawCenteredString(font,caption,0,-4,textColor);
            g.pose().popPose();
            g.pose().popPose();
        }
    }


    /** Main Realmforge visual identity: an opened ledger with a visible spine and two parchment pages. */
    private static int paperPaint(String key,int fallback){
        if(!LedgerUiLiveEditor.supports(Minecraft.getInstance().screen))return fallback;
        try{
            var config=LedgerUiLiveEditor.shared().properties("background/frame");
            return config.has(key)?config.get(key).getAsInt():fallback;
        }catch(Exception ignored){return fallback;}
    }
    private static String paperImage(String key){
        if(!LedgerUiLiveEditor.supports(Minecraft.getInstance().screen))return "";
        return LedgerUiLiveEditor.s(LedgerUiLiveEditor.shared().properties("background/frame"),key,"");
    }
    public static void openLedger(GuiGraphics g,int x,int y,int width,int height){
        LedgerUiLiveEditor.Frame frame=LedgerUiLiveEditor.shared().registerBackground(x,y,width,height);
        x=frame.x();y=frame.y();width=frame.w();height=frame.h();
        if(width<120||height<90)return;
        int right=x+width,bottom=y+height;
        int leather=paperPaint("leatherColor",LEATHER);
        int edge=paperPaint("paperEdgeColor",PAGE_EDGE);
        int paper=paperPaint("paperColor",PAGE);
        int other=paperPaint("paperAltColor",PAGE_ALT);
        int spine=paperPaint("spineColor",SPINE);
        int trim=paperPaint("trimColor",PAGE_RULE);
        g.fill(x,y,right,bottom,LEATHER_DARK);
        g.fill(x+2,y+2,right-2,bottom-2,leather);
        g.fill(x+6,y+6,right-6,bottom-6,LEATHER_LIGHT);
        int pageMargin=Math.max(12,width/45);
        int gutter=Math.max(12,width/32);
        int pageTop=y+14,pageBottom=bottom-14;
        int mid=x+width/2;
        int leftPageLeft=x+pageMargin,leftPageRight=mid-gutter/2;
        int rightPageLeft=mid+gutter/2,rightPageRight=right-pageMargin;
        g.fill(leftPageLeft,pageTop,leftPageRight,pageBottom,edge);
        g.fill(rightPageLeft,pageTop,rightPageRight,pageBottom,edge);
        g.fill(leftPageLeft+2,pageTop+2,leftPageRight-2,pageBottom-2,paper);
        g.fill(rightPageLeft+2,pageTop+2,rightPageRight-2,pageBottom-2,other);
        g.fill(mid-gutter/2,y+9,mid+gutter/2,bottom-9,spine);
        g.fill(mid-1,y+12,mid+1,bottom-12,0x669C734F);
        g.fill(mid-gutter/2+2,y+12,mid-gutter/2+3,bottom-12,0x3321110B);
        g.fill(mid+gutter/2-3,y+12,mid+gutter/2-2,bottom-12,0x3321110B);
        g.fill(leftPageLeft+12,pageTop+18,leftPageRight-12,pageTop+19,trim);
        g.fill(rightPageLeft+12,pageTop+18,rightPageRight-12,pageTop+19,trim);
        // The complete illustrated book replaces the procedural cover/spine.
        // Optional left/right page textures are applied over it.
        String fullBook=paperImage("assetId");
        if(!LedgerUiStudioAssets.available(fullBook))fullBook=LedgerUiTheme.LEDGER_CLASSIC;
        LedgerUiStudioAssets.draw(g,fullBook,x,y,width,height);
        String leftImage=paperImage("leftPageImage"),rightImage=paperImage("rightPageImage");
        if(!leftImage.isBlank())LedgerUiStudioAssets.draw(g,leftImage,leftPageLeft+2,pageTop+2,
            Math.max(1,leftPageRight-leftPageLeft-4),Math.max(1,pageBottom-pageTop-4));
        if(!rightImage.isBlank())LedgerUiStudioAssets.draw(g,rightImage,rightPageLeft+2,pageTop+2,
            Math.max(1,rightPageRight-rightPageLeft-4),Math.max(1,pageBottom-pageTop-4));
    }

    /** A page-shaped content frame used inside the opened ledger. */
    public static void pagePanel(GuiGraphics g,int x,int y,int width,int height,boolean emphasized){
        if(width<8||height<8)return;
        String site=emphasized?"pagePanel.alt":"pagePanel";
        int paper=paperPaint(emphasized?"paperAltColor":"paperColor",emphasized?PAGE_ALT:PAPER);
        int edge=paperPaint("paperEdgeColor",PAGE_EDGE);
        int trim=emphasized?accent():paperPaint("trimColor",PAGE_RULE);
        if(LedgerUiLiveEditor.supports(Minecraft.getInstance().screen)){
            LedgerUiLiveEditor.Frame area=LedgerUiLiveEditor.shared().registerPanel(site,x,y,width,height);
            x=area.x();y=area.y();width=area.w();height=area.h();
            var props=LedgerUiLiveEditor.shared().properties(LedgerUiLiveEditor.shared().panelIdForCurrentOccurrence(site));
            if(props.has("paperColor"))paper=props.get("paperColor").getAsInt();
            if(props.has("paperEdgeColor"))edge=props.get("paperEdgeColor").getAsInt();
            if(props.has("trimColor"))trim=props.get("trimColor").getAsInt();
            String asset=LedgerUiLiveEditor.s(props,"assetId","");
            if(!asset.isBlank()&&LedgerUiStudioAssets.drawIfPresent(g,asset,x,y,width,height))return;
        }
        g.fill(x,y,x+width,y+height,edge);
        // Transparent paper keeps the high-resolution opened ledger visible beneath content.
        // For full opaque panels, choose a custom texture in UI Studio.
        g.fill(x+1,y+1,x+width-1,y+height-1,(paper&0x00FFFFFF)|0xB8000000);
        g.fill(x+2,y+2,x+width-2,y+3,trim);
        g.fill(x+2,y+height-2,x+width-2,y+height-1,0x55A58A60);
    }

    /** Rectilinear panel with a subtle accent cap; no texture resources required. */
    public static void panel(GuiGraphics g,int x,int y,int width,int height,boolean parchment){
        if(width<4||height<4)return;
        if(parchment){pagePanel(g,x,y,width,height,false);return;}
        g.fill(x,y,x+width,y+height,BORDER);
        g.fill(x+1,y+1,x+width-1,y+height-1,BG);
        if(LedgerUiPreferences.enabled("panelCaps",true))
            g.fill(x+2,y+2,x+width-2,y+4,accent());
        g.fill(x+2,y+height-3,x+width-2,y+height-2,0x223D6D5B);
    }
    public static void header(GuiGraphics g,Font font,String title,String subtitle,int x,int y,int width){
        int height=32;
        int paper=PAGE_ALT,edge=PAGE_EDGE,trimColor=PAGE_RULE;
        if(LedgerUiLiveEditor.supports(Minecraft.getInstance().screen)){
            LedgerUiLiveEditor.Frame area=LedgerUiLiveEditor.shared().registerPanel("header",x,y,width,height);
            x=area.x();y=area.y();width=area.w();height=area.h();
            var props=LedgerUiLiveEditor.shared().properties(LedgerUiLiveEditor.shared().panelIdForCurrentOccurrence("header"));
            if(props.has("paperColor"))paper=props.get("paperColor").getAsInt();
            if(props.has("paperEdgeColor"))edge=props.get("paperEdgeColor").getAsInt();
            if(props.has("trimColor"))trimColor=props.get("trimColor").getAsInt();
            String image=LedgerUiLiveEditor.s(props,"assetId",LedgerUiTheme.HEADER_ART);
            if(!image.isBlank()&&LedgerUiStudioAssets.drawIfPresent(g,image,x,y,width,height,true)){
                LedgerUiStudioDraw.drawString(g,"LedgerUi:header",font,trim(font,title,width-24),x+13,y+6,PAPER_INK,false);
                if(subtitle!=null&&!subtitle.isBlank())LedgerUiStudioDraw.drawString(g,"LedgerUi:subheader",font,trim(font,subtitle,width-24),x+13,y+16,0xFF6C5944,false);
                return;
            }
        }
        g.fill(x,y,x+width,y+height,edge);
        g.fill(x+1,y+1,x+width-1,y+height-1,paper);
        g.fill(x+3,y+3,x+6,y+height-3,accent());
        g.fill(x+10,y+height-8,x+width-10,y+height-7,trimColor);
        LedgerUiStudioDraw.drawString(g,"LedgerUi:header",font,trim(font,title,width-24),x+13,y+6,PAPER_INK,false);
        if(subtitle!=null&&!subtitle.isBlank())LedgerUiStudioDraw.drawString(g,"LedgerUi:subheader",font,trim(font,subtitle,width-24),x+13,y+16,0xFF6C5944,false);
    }
    public static void row(GuiGraphics g,int x,int y,int width,int height,boolean selected){
        g.fill(x,y,x+width,y+height,selected?0xFFD9C69C:0xFFEADFCC);
        g.fill(x,y,x+3,y+height,selected?SUCCESS:0xFFBAA981);
    }
    public static String trim(Font font,String text,int width){
        if(font.width(text)<=width)return text;
        return font.plainSubstrByWidth(text,Math.max(4,width-font.width("…")))+"…";
    }
    public static int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    /** Pixels are computed from available width instead of assumed 720px screens. */
    public static int column(int totalWidth,int columns,int spacing){return Math.max(20,(totalWidth-(columns-1)*spacing)/columns);}

    /** Searchable, scrollable modal shared by the in-game Faction Workshop and Ledger. */
    public static final class SearchPicker {
        private static final int ROW=21;
        private final Font font;
        private final List<String> choices;
        private final Consumer<String> selection;
        private final EditBox query;
        private final String title,oldValue;
        private final int left,top,width,height,visibleRows;
        private int scroll;
        private boolean closed;
        public SearchPicker(Font font,int screenWidth,int screenHeight,String title,List<String> choices,String current,
                int anchorX,int anchorY,int anchorWidth,Consumer<String> onSelect){
            this.font=font;this.title=title;this.oldValue=current;
            this.choices=List.copyOf(choices);this.selection=onSelect;
            width=Math.min(Math.max(190,anchorWidth),Math.max(190,screenWidth-18));
            left=clamp(anchorX,8,Math.max(8,screenWidth-width-8));
            visibleRows=Math.max(2,Math.min(clamp(LedgerUiPreferences.get("pickerRows",10),4,12),(screenHeight-93)/ROW));
            height=48+visibleRows*ROW+14;
            top=clamp(anchorY+22,5,Math.max(5,screenHeight-height-5));
            query=new EditBox(font,left+9,top+23,width-18,18,Component.literal("Search choices"));
            query.setMaxLength(120);
            query.setHint(Component.literal("Search " + title.toLowerCase(Locale.ROOT) + "..."));
            query.setResponder(s->scroll=0);
            query.setFocused(true);
            int selected=filtered().indexOf(current);
            if(selected>=visibleRows)scroll=Math.max(0,selected-visibleRows/2);
        }
        private static String display(String s){
            if(s.isBlank())return "Keep unit default";
            int idx=s.indexOf(':');if(idx>=0)s=s.substring(idx+1);
            return s.replaceFirst("^scroll_","").replace('_',' ');
        }
        private List<String> filtered(){
            String s=query.getValue().toLowerCase(Locale.ROOT).trim();
            if(s.isEmpty())return choices;
            List<String> found=new ArrayList<>();
            for(String option:choices)if(option.toLowerCase(Locale.ROOT).contains(s)
                    ||display(option).toLowerCase(Locale.ROOT).contains(s))found.add(option);
            return found;
        }
        public boolean isClosed(){return closed;}
        public void draw(GuiGraphics g,int mouseX,int mouseY,float delta){
            // Explicit positive depth prevents underlying controls, tooltips and
            // render items from appearing through the modal list.
            g.pose().pushPose();
            g.pose().translate(0.0,0.0,450.0);
            g.fill(0,0,Minecraft.getInstance().getWindow().getGuiScaledWidth(),
                Minecraft.getInstance().getWindow().getGuiScaledHeight(),0xD9000000);
            LedgerUiTheme.modal(g,left,top,width,height);
            g.drawString(font,trim(font,title+"  ·  "+choices.size()+" options",width-20),left+10,top+8,PAPER_INK,false);
            query.render(g,mouseX,mouseY,delta);
            List<String> rows=filtered();
            scroll=clamp(scroll,0,Math.max(0,rows.size()-visibleRows));
            for(int i=0;i<visibleRows&&i+scroll<rows.size();i++){
                int yy=top+45+i*ROW;
                String value=rows.get(i+scroll);
                boolean hot=mouseX>=left+6&&mouseX<left+width-6&&mouseY>=yy&&mouseY<yy+ROW;
                g.fill(left+7,yy,left+width-7,yy+ROW-1,
                    hot?0xFFE0BD76:value.equals(oldValue)?0xFFCEBB8C:(i%2==0?0xFFF4E8CF:0xFFE8DBC0));
                boolean hasIcon=false;
                if(value.indexOf(':')>0){
                    ResourceLocation id=ResourceLocation.tryParse(value);
                    if(id!=null&&BuiltInRegistries.ITEM.containsKey(id)){
                        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)),left+11,yy+2);
                        hasIcon=true;
                    }
                }
                g.drawString(font,trim(font,display(value),width-(hasIcon?51:30)),
                    left+(hasIcon?33:13),yy+6,PAPER_INK,false);
            }
            if(rows.isEmpty())g.drawString(font,"No matching options",left+13,top+53,PAPER_INK,false);
            if(rows.size()>visibleRows)g.drawString(font,(scroll+1)+"–"+Math.min(scroll+visibleRows,rows.size())+" / "+rows.size(),
                left+10,top+height-13,PAPER_INK,false);
            g.pose().popPose();
        }
        public boolean click(double mx,double my,int button){
            if(button!=0)return true;
            if(mx<left||mx>left+width||my<top||my>top+height){closed=true;return true;}
            if(my>=top+22&&my<=top+43){query.mouseClicked(mx,my,button);return true;}
            int idx=(int)(my-(top+45))/ROW;
            List<String> rows=filtered();
            if(my>=top+45&&idx>=0&&idx<visibleRows&&idx+scroll<rows.size()){
                String value=rows.get(idx+scroll);closed=true;selection.accept(value);
            }
            return true;
        }
        public boolean wheel(double amount){
            List<String> rows=filtered();
            scroll=clamp(scroll+(amount>0?-3:amount<0?3:0),0,Math.max(0,rows.size()-visibleRows));
            return true;
        }
        public boolean key(int key,int scan,int modifiers){
            if(key==256){closed=true;return true;}
            if(key==264){scroll=clamp(scroll+1,0,Math.max(0,filtered().size()-visibleRows));return true;}
            if(key==265){scroll=clamp(scroll-1,0,Math.max(0,filtered().size()-visibleRows));return true;}
            if(key==257||key==335){
                List<String> rows=filtered();
                if(!rows.isEmpty()){closed=true;selection.accept(rows.get(Math.min(scroll,rows.size()-1)));}
                return true;
            }
            return query.keyPressed(key,scan,modifiers);
        }
        public boolean character(char c,int modifiers){return query.charTyped(c,modifiers);}
    }
}
