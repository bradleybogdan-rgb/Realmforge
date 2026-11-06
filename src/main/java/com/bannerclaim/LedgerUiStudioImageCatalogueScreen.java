package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable image catalogue: import PNG/JPEG/BMP once and reuse the stored image
 * in any Ledger menu, subpage, or the Faction Workshop. Small GUI sizes are
 * supported with fewer thumbnails per page instead of clipping the controls.
 */
public final class LedgerUiStudioImageCatalogueScreen extends Screen {
    private final Screen previous;
    private final LedgerUiLiveEditor studio;
    private final String scope,elementId,assetKey;
    private final boolean newImage;
    private List<LedgerUiStudioAssets.CatalogueImage> all=List.of(),shown=List.of();
    private EditBox search,filePath;
    private int page;
    private String chosen="",message="";

    public LedgerUiStudioImageCatalogueScreen(Screen previous,LedgerUiLiveEditor studio,String scope,String elementId,boolean newImage,String assetKey){
        super(Component.literal("Realmforge Image Catalogue"));
        this.previous=previous;this.studio=studio;this.scope=scope;this.elementId=elementId;
        this.newImage=newImage;this.assetKey=assetKey;
    }
    private int panelW(){return Math.max(240,Math.min(540,width-14));}
    private int panelH(){return Math.max(242,Math.min(465,height-14));}
    private int left(){return (width-panelW())/2;}
    private int top(){return (height-panelH())/2;}
    private int cols(){return Math.max(2,Math.min(4,(panelW()-24)/124));}
    private int rows(){return Math.max(1,Math.min(3,(panelH()-158)/83));}
    private int pageSize(){return cols()*rows();}
    private int gridTop(){return top()+65;}
    private int navY(){return top()+panelH()-94;}
    private int gridHeight(){return Math.max(55,navY()-gridTop()-7);}
    private int tileW(){return Math.max(40,(panelW()-24-(cols()-1)*7)/cols());}
    private int tileH(){return Math.max(40,(gridHeight()-(rows()-1)*5)/rows());}
    private int tileX(int col){return left()+12+col*(tileW()+7);}
    private int tileY(int row){return gridTop()+row*(tileH()+5);}
    private void button(String title,int x,int y,int w,Runnable action){
        addRenderableWidget(LedgerUi.button(Component.literal(title),b->action.run()).bounds(x,y,w,21).build());
    }
    private void filter(){
        String term=search==null?"":search.getValue().trim().toLowerCase(Locale.ROOT);
        List<LedgerUiStudioAssets.CatalogueImage> matches=new ArrayList<>();
        for(var asset:all)if(term.isEmpty()||asset.name().toLowerCase(Locale.ROOT).contains(term)||asset.id().contains(term))matches.add(asset);
        shown=matches;page=Math.min(page,Math.max(0,(shown.size()-1)/pageSize()));
    }
    private void reload(){all=LedgerUiStudioAssets.catalogue();filter();}
    @Override protected void init(){
        int x=left(),y=top(),w=panelW();
        search=new EditBox(font,x+12,y+39,w-24,19,Component.literal("Search image catalogue"));
        search.setHint(Component.literal("Search imported or bundled images..."));
        search.setResponder(value->{page=0;filter();});addRenderableWidget(search);
        filePath=new EditBox(font,x+12,y+panelH()-62,w-130,20,Component.literal("Image path"));
        filePath.setMaxLength(600);filePath.setHint(Component.literal("PNG, JPG, BMP · up to 8192px source"));addRenderableWidget(filePath);
        button("Import",x+w-110,y+panelH()-62,98,this::importNew);
        button("Prev",x+12,navY(),58,()->page=Math.max(0,page-1));
        button("Next",x+76,navY(),58,()->page=Math.min(Math.max(0,(shown.size()-1)/pageSize()),page+1));
        button("Use Selected",x+w-237,y+panelH()-31,119,this::apply);
        button("Cancel",x+w-108,y+panelH()-31,96,this::onClose);
        reload();
        JsonObject existing=elementId.startsWith("shape/")?studio.shape(elementId):studio.properties(elementId);
        if(existing!=null&&existing.has(assetKey))chosen=LedgerUiLiveEditor.s(existing,assetKey,"");
    }
    private void importNew(){
        try{
            chosen=LedgerUiStudioAssets.importImage(filePath.getValue());
            search.setValue("");reload();
            message="Imported at up to 4096px. Select Use Selected to apply.";
        }catch(Exception e){message="Import failed: "+e.getMessage();}
    }
    private void apply(){
        if(chosen.isBlank()){message="Choose or import an image first.";return;}
        if(!studio.assignImage(scope,elementId,chosen,assetKey)){message="The selected UI element no longer exists.";return;}
        Minecraft.getInstance().setScreen(previous);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0){
            for(int i=0;i<pageSize();i++){
                int index=page*pageSize()+i;if(index>=shown.size())break;
                int col=i%cols(),row=i/cols(),cx=tileX(col),cy=tileY(row);
                if(mx>=cx&&mx<cx+tileW()&&my>=cy&&my<cy+tileH()){
                    chosen=shown.get(index).id();return true;
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
        renderBackground(g,mouseX,mouseY,delta);
        int x=left(),y=top(),w=panelW(),h=panelH();
        LedgerUiTheme.folio(g,x,y,w,h);
        g.drawString(font,"IMAGE CATALOGUE / "+assetKey.toUpperCase(Locale.ROOT),x+12,y+10,0xFF49321D,false);
        g.drawString(font,LedgerUi.trim(font,"Original artwork is clearer than upscaled crops. 4K runtime textures supported.",w-22),x+12,y+24,0xFF756047,false);
        for(int i=0;i<pageSize();i++){
            int index=page*pageSize()+i;if(index>=shown.size())break;
            var asset=shown.get(index);int col=i%cols(),row=i/cols(),cx=tileX(col),cy=tileY(row);
            boolean active=asset.id().equals(chosen);int cw=tileW(),ch=tileH();
            g.fill(cx,cy,cx+cw,cy+ch,active?0xFF866637:0xFFBAA17A);
            g.fill(cx+2,cy+2,cx+cw-2,cy+ch-2,0xFFE5D8C1);
            g.fill(cx+4,cy+4,cx+cw-4,cy+ch-15,0xFF2F3939);
            LedgerUiStudioAssets.draw(g,asset.id(),cx+6,cy+6,cw-12,ch-23);
            String name=asset.name();
            if(asset.width()>0&&asset.height()>0)name+=" · "+asset.width()+"x"+asset.height();
            g.drawString(font,LedgerUi.trim(font,name,cw-10),cx+5,cy+ch-12,0xFF3E2D1E,false);
        }
        int pages=Math.max(1,(shown.size()+pageSize()-1)/pageSize());
        g.drawString(font,shown.size()+" images · "+(page+1)+"/"+pages,x+143,navY()+7,0xFF67492C,false);
        g.drawString(font,"Import file",x+12,y+h-77,0xFF67492C,false);
        if(!message.isBlank())g.drawString(font,LedgerUi.trim(font,message,w-160),x+12,y+h-21,0xFF794C25,false);
        super.render(g,mouseX,mouseY,delta);
    }
    @Override public void onClose(){
        if(newImage)studio.discardEmptyImage(scope,elementId);
        Minecraft.getInstance().setScreen(previous);
    }
}
