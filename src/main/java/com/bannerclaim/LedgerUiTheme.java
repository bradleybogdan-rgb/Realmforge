package com.bannerclaim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;

/**
 * Shared art/skin registry for the illustrated ledger redesign.
 * The goal is to let screens request semantic assets (tabs, action buttons,
 * framed illustrations) without hardcoding per-screen rendering logic.
 */
public final class LedgerUiTheme {
    private LedgerUiTheme() {}

    // Hand-cut, text-free sprites from the new generated medieval asset suite.
    // Reused by the existing onPress buttons; only appearance changes.
    public static final String LEDGER_CLASSIC = "21dad0dc5907";
    public static final String HEADER_ART = "ac7557fd6fe5";
    public static final String PAGE_FRAME = "3444c4770011";
    public static final String PAGE_FRAME_ALT = "94b1b18b291a";
    public static final String BTN_PRIMARY = "403b68470000";
    public static final String BTN_PRIMARY_HOVER = "e169767d1069";
    public static final String BTN_PRIMARY_PRESSED = "15f9cce3e20b";
    public static final String BTN_PRIMARY_DISABLED = "5e5822685bd9";
    public static final String BTN_SECONDARY = "e3b7c1a6b70e";
    public static final String BTN_SECONDARY_HOVER = "705e4bb39142";
    public static final String BTN_SECONDARY_PRESSED = "61335fda111e";
    public static final String BTN_SECONDARY_DISABLED = "6e4a59c09337";
    public static final String BTN_COMPACT = "53988df5e81f";
    public static final String BTN_COMPACT_HOVER = "f3890a53ce9b";
    public static final String BTN_COMPACT_PRESSED = "cce746cd149e";
    public static final String BTN_COMPACT_DISABLED = "989c5c64131f";
    public static final String TAB_DEFAULT = "ff8d647c74bc";
    public static final String TAB_SELECTED = "3a6e150e8eb5";
    public static final String TAB_HOVER = "0bda4b785954";
    public static final String TAB_DISABLED = "6705cf8de4eb";
    public static final String FIELD_DARK = "ea956d90cc5f";
    public static final String FIELD_LIGHT = "2f913c092770";
    public static final String ILL_LANDS = "5b8d7a279330";
    public static final String ILL_RESOURCES = "694f8522e342";
    public static final String ILL_POLITICS_KINGDOM = "542185afa656";
    public static final String ILL_POLITICS_RELATIONS = "52a1f094fac1";
    public static final String ILL_POLITICS_INTRIGUE = "c7fbb1fffaf1";
    public static final String ILL_POLITICS_CHRONICLE = "d9d436a7a9af";
    public static final String ILL_WAR_COUNCIL = "b7c4dbb518fb";
    public static final String ILL_WORKSHOP_IDENTITY = "343d166d57f3";
    public static final String ILL_UNIT_CLASSES = "4d50e6fd103c";

    private static String[] palette(String color){
        return switch(color){
            case "Ivory" -> new String[]{"ff8d647c74bc","0bda4b785954","3a6e150e8eb5","6705cf8de4eb"};
            case "Teal" -> new String[]{"403b68470000","e169767d1069","15f9cce3e20b","5e5822685bd9"};
            case "Slate blue" -> new String[]{"e3b7c1a6b70e","705e4bb39142","61335fda111e","6e4a59c09337"};
            case "Burgundy" -> new String[]{"d4f277125d4a","ccaf21b2cccc","f6336a221d71","1180bb3a9c15"};
            case "Forest green" -> new String[]{"7f54f76809eb","e9d463775d6f","95e4d187c41b","b35661fda1c7"};
            case "Royal purple" -> new String[]{"77a355ab42f8","2690cdee962b","c50ae9764845","845c1e50c629"};
            case "Brass gold" -> new String[]{"53988df5e81f","f3890a53ce9b","cce746cd149e","989c5c64131f"};
            case "Charcoal" -> new String[]{"d392819bb9ea","be67e07af4af","733938ffe71a","0085669e8ac0"};
            default -> new String[]{BTN_PRIMARY,BTN_PRIMARY_HOVER,BTN_PRIMARY_PRESSED,BTN_PRIMARY_DISABLED};
        };
    }
    private static String tabPalette(String label){
        String t=label.toLowerCase(java.util.Locale.ROOT);
        if(t.contains("lands")||t.contains("kingdom"))return "Ivory";
        if(t.contains("resources")||t.contains("company"))return "Teal";
        if(t.contains("politics")||t.contains("saved"))return "Slate blue";
        if(t.contains("war council")||t.contains("unit customizer"))return "Burgundy";
        if(t.contains("identity"))return "Forest green";
        return "Brass gold";
    }
    private static void usePalette(LedgerUi.StyledButton styled,String color){
        String[] states=palette(color);
        styled.studioImages(states[0],states[1],states[2],states[3]);
        styled.studioNineSlice(true);
        styled.studioColors(-1,-1,color.equals("Ivory")||color.equals("Brass gold")?0xFF3B2B17:0xFFF8EEDA);
    }

    public static void applyDefaultSkin(Button button){
        if(!(button instanceof LedgerUi.StyledButton styled)||customizedSkin(button))return;
        String label=button.getMessage().getString();
        if(label.equals("<")||label.equals(">")||label.equals("◀")||label.equals("▶")){
            usePalette(styled,"Brass gold");styled.studioType(95,"minecraft:default");return;
        }
        String lower=label.toLowerCase(java.util.Locale.ROOT);
        if(lower.contains("lands")||lower.contains("resources")||lower.contains("politics")
            ||lower.contains("war council")||lower.contains("identity")||lower.contains("regiment designs")
            ||lower.contains("unit customizer")||lower.contains("new draft")||lower.contains("saved drafts")
            ||lower.equals("kingdoms")){
            usePalette(styled,tabPalette(label));styled.studioType(96,"minecraft:default");return;
        }
        usePalette(styled,lower.contains("delete")||lower.contains("disband")?"Burgundy":"Teal");
        styled.studioType(96,"minecraft:default");
    }

    private static boolean customizedSkin(Button button){
        var props=LedgerUiLiveEditor.shared().widgetAppearance(button);
        for(String key:new String[]{"assetId","assetHover","assetPressed","assetDisabled"})
            if(props.has(key)&&LedgerUiStudioAssets.available(LedgerUiLiveEditor.s(props,key,"")))return true;
        return false;
    }
    public static void stylePrimary(Button button){
        if(button instanceof LedgerUi.StyledButton styled && !customizedSkin(button)){
            usePalette(styled,"Teal");styled.studioType(96,"minecraft:default");
        }
    }
    public static void styleSecondary(Button button){
        if(button instanceof LedgerUi.StyledButton styled && !customizedSkin(button)){
            usePalette(styled,"Slate blue");styled.studioType(96,"minecraft:default");
        }
    }
    public static void styleCompact(Button button){
        if(button instanceof LedgerUi.StyledButton styled && !customizedSkin(button)){
            usePalette(styled,"Brass gold");styled.studioType(94,"minecraft:default");
        }
    }
    public static void styleTab(Button button,boolean selected){
        if(button instanceof LedgerUi.StyledButton styled){
            styled.selected(selected);
            if(!customizedSkin(button))usePalette(styled,tabPalette(button.getMessage().getString()));
            styled.studioType(96,"minecraft:default");
        }
    }

    public static void drawFieldFrame(GuiGraphics g,int x,int y,int w,int h,boolean light){
        String asset=light?FIELD_LIGHT:FIELD_DARK;
        if(!LedgerUiStudioAssets.drawIfPresent(g,asset,x,y,w,h)){
            g.fill(x,y,x+w,y+h,0xFF533922);
            g.fill(x+2,y+2,x+w-2,y+h-2,light?0xFFEEE1C8:0xFF172125);
        }
    }

    public static void drawFramedIllustration(GuiGraphics g,String assetId,int x,int y,int w,int h){
        LedgerUi.pagePanel(g,x,y,w,h,true);
        if(assetId!=null && !assetId.isBlank()){
            LedgerUiStudioAssets.drawIfPresent(g,assetId,x+6,y+6,Math.max(1,w-12),Math.max(1,h-12));
        }
    }
    /** Thin single-pixel rules: avoid repeated thick/doubled vanilla borders. */
    public static void rule(GuiGraphics g,int x,int y,int width){
        if(width<=0)return;
        g.fill(x,y,x+width,y+1,0xFFAD8957);
        g.fill(x+2,y+1,x+Math.max(2,width-2),y+2,0x33FFF0D3);
    }

    /**
     * Studio-selectable parchment container: geometry, colors and background image
     * can be changed without replacing the owning screen's widgets or actions.
     */
    public static void section(GuiGraphics g,int x,int y,int w,int h){
        if(w<8||h<8)return;
        int paper=0xCBEAD9B7,edge=0xFF8B643A,trim=0xFFAE8C5D;
        String background="";
        if(LedgerUiLiveEditor.supports(net.minecraft.client.Minecraft.getInstance().screen)){
            var studio=LedgerUiLiveEditor.shared();
            var bounds=studio.registerPanel("theme.section",x,y,w,h);
            x=bounds.x();y=bounds.y();w=bounds.w();h=bounds.h();
            var props=studio.properties(studio.panelIdForCurrentOccurrence("theme.section"));
            if(props.has("paperColor"))paper=props.get("paperColor").getAsInt();
            if(props.has("paperEdgeColor"))edge=props.get("paperEdgeColor").getAsInt();
            if(props.has("trimColor"))trim=props.get("trimColor").getAsInt();
            background=LedgerUiLiveEditor.s(props,"assetId","");
        }
        if(background.isBlank())background=PAGE_FRAME;
        if(LedgerUiStudioAssets.drawIfPresent(g,background,x,y,w,h,true))return;
        g.fill(x,y,x+w,y+h,edge);
        g.fill(x+1,y+1,x+w-1,y+h-1,paper);
        g.fill(x+4,y+4,x+w-4,y+5,trim);
    }

    /**
     * Image inside its own decorative mat, not on top of the outer panel edge.
     * The scissor is in GUI-scaled coordinates, just like the widget bounds.
     * A Studio image override may change the picture but not the page's mat size.
     */
    public static void picture(GuiGraphics g,String assetId,int x,int y,int w,int h){
        if(w<24||h<24||assetId==null||assetId.isEmpty())return;
        if(LedgerUiLiveEditor.supports(net.minecraft.client.Minecraft.getInstance().screen)){
            var studio=LedgerUiLiveEditor.shared();
            var bounds=studio.registerPanel("theme.picture",x,y,w,h);
            x=bounds.x();y=bounds.y();w=bounds.w();h=bounds.h();
            var props=studio.properties(studio.panelIdForCurrentOccurrence("theme.picture"));
            String requested=LedgerUiLiveEditor.s(props,"assetId",assetId);
            if(LedgerUiStudioAssets.available(requested))assetId=requested;
        }
        // Solid mat guarantees that scenery is never shown under the ornament.
        g.fill(x,y,x+w,y+h,0xFF6D4A2D);
        g.fill(x+2,y+2,x+w-2,y+h-2,0xFFDBBE87);
        g.fill(x+4,y+4,x+w-4,y+h-4,0xFF3F3126);
        int inset=Math.min(8,Math.max(4,Math.min(w,h)/9));
        int cx=x+inset,cy=y+inset,cw=w-inset*2,ch=h-inset*2;
        if(cw>0&&ch>0){
            g.enableScissor(cx,cy,cx+cw,cy+ch);
            try{LedgerUiStudioAssets.drawIfPresent(g,assetId,cx,cy,cw,ch);}finally{g.disableScissor();}
        }
        // A thin inner rule remains visible after the image has been painted.
        g.renderOutline(cx-1,cy-1,cw+2,ch+2,0xFFB8955A);
    }

    /** Contain editable artwork inside an inlaid parent, including corners/trim. */
    public static void pictureWithin(GuiGraphics g,String assetId,LedgerUiLayout.Bounds panel,
                                     LedgerUiLayout.Bounds requested){
        var safe=LedgerUiLayout.withinInlay(panel,requested);
        picture(g,assetId,safe.x(),safe.y(),safe.width(),safe.height());
    }

    /** A slim fixed-height footer in the book rather than another oversized panel. */
    public static void footer(GuiGraphics g,int x,int y,int width,String caption,Font font){
        // Readable compact footer on a parchment slip, safely above the book's leather trim.
        g.fill(x,y,x+width,y+19,0xE6E6D5B7);
        rule(g,x,y,width);
        LedgerUiStudioDraw.drawString(g,"LedgerUiTheme:footer",font,
            LedgerUi.trim(font,caption,Math.max(8,width-18)),x+7,y+6,0xFF49321C,false);
    }

    /** Same printable motif across Ledger-linked submenus; content remains interactive. */
    public static void submenu(GuiGraphics g,Font font,int x,int y,int w,int h,String title,String subtitle){
        LedgerUi.openLedger(g,x,y,w,h);
        LedgerUiLayout.BookSpread pages=LedgerUiLayout.spread(x,y,w,h,35,25);
        int lx=pages.left().x(),rx=pages.right().x();
        LedgerUiStudioDraw.drawString(g,"LedgerUiTheme:submenu",font,
            LedgerUi.trim(font,title,Math.max(32,pages.left().width()+pages.right().width()-20)),
            lx,y+21,0xFF49321C,false);
        rule(g,lx,y+33,pages.left().width());
        rule(g,rx,y+33,pages.right().width());
        if(subtitle!=null&&!subtitle.isBlank())
            LedgerUiStudioDraw.drawString(g,"LedgerUiTheme:subtitle",font,
                LedgerUi.trim(font,subtitle,Math.max(50,pages.left().width()+pages.right().width()-16)),
                lx,y+41,0xFF725A36,false);
    }

    /** Single crease-free folio, suitable for reports, catalogues and settings. */
    public static void folio(GuiGraphics g,int x,int y,int w,int h){
        if(LedgerUiLiveEditor.supports(net.minecraft.client.Minecraft.getInstance().screen)){
            var area=LedgerUiLiveEditor.shared().registerBackground(x,y,w,h);
            x=area.x();y=area.y();w=area.w();h=area.h();
        }
        if(w<10||h<10)return;
        if(!LedgerUiStudioAssets.drawIfPresent(g,ILL_LANDS,x,y,w,h)){
            g.fill(x,y,x+w,y+h,0xFF3E291D);
            g.fill(x+3,y+3,x+w-3,y+h-3,0xFF9D7547);
            g.fill(x+5,y+5,x+w-5,y+h-5,0xFFE9DCC1);
            g.fill(x+10,y+10,x+w-10,y+11,0xFFAD8D5B);
            g.fill(x+10,y+h-11,x+w-10,y+h-10,0xFFAD8D5B);
        }
    }

    /** Readable, opaque selector modal above all ordinary game controls. */
    public static void modal(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x-2,y-2,x+w+2,y+h+2,0xFF2E2119);
        g.fill(x,y,x+w,y+h,0xFFB99C6B);
        g.fill(x+2,y+2,x+w-2,y+h-2,0xFFE4D4B5);
        rule(g,x+8,y+39,w-16);
    }

    /** Admin is a dark instrument board in a gilded ledger enclosure. */
    public static void instrumentFrame(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xFF2B1E17);
        g.fill(x+2,y+2,x+w-2,y+h-2,0xFFAB8652);
        g.fill(x+5,y+5,x+w-5,y+h-5,0xFF202628);
        rule(g,x+11,y+26,w-22);
    }

}
