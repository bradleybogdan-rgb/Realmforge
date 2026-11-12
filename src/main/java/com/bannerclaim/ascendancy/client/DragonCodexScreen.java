package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.progression.DragonbornGraph;
import com.bannerclaim.ascendancy.progression.DragonbornGraph.Node;
import com.bannerclaim.ascendancy.network.ProgressSync;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/**
 * First Wyrm Codex, a distinct client presentation backed by server-owned
 * purchases and discoveries. Bloodline pages are deliberately read-only until
 * the five real form mechanics and Ascendancy Trials are implemented.
 */
public final class DragonCodexScreen extends Screen {
    private static final int INK=0xFF2A211B, QUIET=0xFF746248, GOLD=0xFFC18C43,
        PAPER=0xFFD8BD8B, PAGE=0xFFE3CAA0, DEEP=0xFF130F14, RUNE=0xFF775A31;
    private static final String[] TABS={"THE BODY","BREATH & WINGS","REMEMBERED CLUES","LOST BLOODLINES"};
    private static final String[] CLUES={"deep_echo","high_roost","survived_blow","ember_witness","freefall"};
    private static final String[] CLUE_NAMES={"Heart Beneath the Stone","Call of the Heights","The First Wound",
        "Witness to Flame","Learning the Fall"};
    private int tab=0,selected=0;
    private int x,y,w,h;
    public DragonCodexScreen(){super(Component.literal("The First Wyrm Codex"));}
    public void onProgressUpdated(){}
    @Override public boolean isPauseScreen(){return false;}
    private void bounds(){
        w=Math.max(300,Math.min(900,width-24));h=Math.max(220,Math.min(570,height-24));
        x=(width-w)/2;y=(height-h)/2;
    }
    private void label(GuiGraphics g,String text,int px,int py,int color){
        g.drawString(font,text,px,py,color,false);
    }
    private void centered(GuiGraphics g,String text,int px,int py,int color){
        g.drawCenteredString(font,text,px,py,color);
    }
    private void panel(GuiGraphics g,int l,int t,int r,int b,int fill,int trim){
        g.fill(l,t,r,b,fill);g.renderOutline(l,t,r-l,b-t,trim);
    }
    private List<Node> nodes(){
        return DragonbornGraph.nodes().stream().filter(n -> tab==0
            ? (n.chapter().equals("AWAKENING")||n.chapter().equals("BODY"))
            : (n.chapter().equals("BREATH")||n.chapter().equals("WINGS"))).toList();
    }
    private Node selectedNode(){
        List<Node> list=nodes();
        return list.get(Math.max(0,Math.min(selected,list.size()-1)));
    }
    private ProgressSync progress(){return ClientProgress.snapshot();}
    private String check(Node n){
        ProgressSync p=progress();
        if(p==null)return "WAITING FOR SERVER";
        return DragonbornGraph.check(p.primary(),ClientProgress.unlockedSet(),
            Set.copyOf(p.dragonDiscoveries()),p.points(),n.id());
    }
    private int wrapped(GuiGraphics g,String content,int px,int py,int limit,int color,int line){
        StringBuilder current=new StringBuilder();
        for(String word:content.split(" ")){
            String candidate=current.length()==0?word:current+" "+word;
            if(font.width(candidate)>limit && current.length()>0){
                label(g,current.toString(),px,py,color);py+=line;current=new StringBuilder(word);
            }else current=new StringBuilder(candidate);
        }
        if(current.length()>0){label(g,current.toString(),px,py,color);py+=line;}
        return py;
    }
    private void ornament(GuiGraphics g,int cx,int cy,int radius){
        int rr=Math.max(4,radius);
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6;
            int px=cx+(int)(Math.sin(a)*rr),py=cy+(int)(Math.cos(a)*rr);
            g.fill(px-1,py-1,px+2,py+2,RUNE);
        }
        g.renderOutline(cx-rr/2,cy-rr/2,rr,rr,RUNE);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float frame){
        bounds();
        g.fill(0,0,width,height,0xEF090B10);
        g.fill(x-5,y-5,x+w+5,y+h+5,0xFF322721);
        panel(g,x,y,x+w,y+h,PAPER,0xFFE5BA70);
        g.fill(x+6,y+6,x+w-6,y+h-6,PAGE);
        g.fill(x+w/2-2,y+11,x+w/2+2,y+h-12,0x779B794C);
        for(int i=0;i<4;i++){
            int off=12+i*4;
            g.renderOutline(x+off,y+off,w-off*2,h-off*2,i==0?0xFF9F7847:0x337A522A);
        }
        centered(g,"THE FIRST WYRM CODEX",x+w/2,y+21,INK);
        centered(g,"fragments of a forgotten inheritance",x+w/2,y+37,RUNE);
        ornament(g,x+43,y+31,14);ornament(g,x+w-43,y+31,14);
        int tx=x+20,ty=y+58,tw=(w-40)/4;
        for(int i=0;i<TABS.length;i++){
            int l=tx+tw*i;
            g.fill(l,ty,l+tw-2,ty+21,i==tab?0xFF3C3025:0x886A5638);
            centered(g,TABS[i],l+(tw-2)/2,ty+6,i==tab?0xFFF5D9A2:0xFFF0D39D);
        }
        int contentTop=y+94;
        int left=x+21,right=x+w-21,bottom=y+h-27;
        int divider=x+(int)(w*0.44);
        g.fill(divider,contentTop,divider+2,bottom,0x667A603E);
        if(tab<=1){
            List<Node> list=nodes();
            label(g,tab==0?"I. THE BODY":"II. THE BREATH & SKY",left,contentTop+2,INK);
            for(int i=0;i<list.size();i++){
                Node n=list.get(i);
                int yy=contentTop+27+i*37;
                if(yy+30>=bottom)break;
                boolean owned=ClientProgress.owns(n.id());
                boolean ready=check(n).isEmpty();
                g.fill(left,yy,divider-12,yy+31,i==selected?0xAA9E7953:0x33754F2D);
                if(i==selected)g.renderOutline(left,yy,divider-left-12,31,INK);
                g.fill(left+7,yy+9,left+18,yy+20,owned?0xFF426D55:ready?0xFFB58C42:0xFF725E51);
                label(g,n.name(),left+25,yy+6,INK);
                label(g,owned?"AWAKENED":ready?"READY TO LEARN":"SEALED",left+25,yy+18,owned?0xFF2E684C:QUIET);
            }
            Node n=selectedNode();
            int rx=divider+17,rw=right-rx-8;
            label(g,"ANATOMICAL PLATE",rx,contentTop+2,QUIET);
            ornament(g,rx+rw/2,contentTop+65,33);
            centered(g,n.name(),rx+rw/2,contentTop+111,INK);
            int end=wrapped(g,n.description(),rx,contentTop+136,rw,INK,15);
            String state=ClientProgress.owns(n.id())?"AWAKENED":check(n);
            wrapped(g,state.isEmpty()?"Your body is ready to learn this technique.":state,
                rx,Math.max(end+8,contentTop+173),rw,QUIET,14);
            int by=bottom-37;
            boolean available=state.isEmpty();
            g.fill(rx,by,right-8,by+27,available?0xFF4B3629:0xFF89775C);
            centered(g,ClientProgress.owns(n.id())?"INSCRIBED":
                available?"AWAKEN TECHNIQUE (1 PT)":"SEALED BY THE CODEX",
                (rx+right-8)/2,by+9,0xFFF1D8A8);
        }else if(tab==2){
            label(g,"III. PAGES THAT REMEMBER",left,contentTop+2,INK);
            ProgressSync p=progress();
            Set<String> found=p==null?Set.of():Set.copyOf(p.dragonDiscoveries());
            for(int i=0;i<CLUES.length;i++){
                int yy=contentTop+29+i*35;
                if(yy+31>=bottom)break;
                boolean discovered=found.contains(CLUES[i]);
                label(g,discovered?"*":"?",left+4,yy,discovered?0xFF8B521D:QUIET);
                label(g,CLUE_NAMES[i],left+21,yy,discovered?INK:QUIET);
                label(g,discovered?"RECORDED":"UNDECIPHERED",left+21,yy+13,discovered?0xFF4D6744:QUIET);
            }
            int rx=divider+17;
            label(g,"A BOOK THAT LEARNS",rx,contentTop+10,INK);
            wrapped(g,"Each clue is earned through movement, danger, exploration or a brush with ancient forces. The world writes the Codex; no menu can invent these memories.",
                rx,contentTop+35,right-rx-9,INK,16);
            ornament(g,rx+(right-rx)/2,contentTop+185,43);
        }else{
            label(g,"IV. THE FIVE LOST BLOODLINES",left,contentTop+2,INK);
            int yy=contentTop+27;
            for(var bloodline:DragonbornGraph.bloodlines()){
                if(yy+35>=bottom)break;
                label(g,bloodline.name(),left+7,yy,INK);
                label(g,bloodline.role(),left+7,yy+13,QUIET);
                yy+=39;
            }
            int rx=divider+17;
            label(g,"THE PROPHECY IS INCOMPLETE",rx,contentTop+10,INK);
            wrapped(g,"Five true-dragon bodies await their own ancestral trials. These bloodlines are not purchasable abilities or reskinned elements. The Codex will not allow a false Ascension.",
                rx,contentTop+35,right-rx-9,INK,16);
            ornament(g,rx+(right-rx)/2,contentTop+190,45);
        }
        ProgressSync p=progress();
        label(g,"WYRMHEART  /  "+(p==null?"UNBOUND":p.primary().toUpperCase(Locale.ROOT)),
            x+25,y+h-19,RUNE);
        centered(g,"MASTERY  "+(p==null?"?":p.points()),x+w-96,y+h-19,INK);
        super.render(g,mx,my,frame);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0){
            bounds();
            int tx=x+20,ty=y+58,tw=(w-40)/4;
            if(my>=ty&&my<ty+21&&mx>=tx&&mx<tx+tw*4){
                tab=Math.max(0,Math.min(3,(int)((mx-tx)/tw)));selected=0;
                return true;
            }
            if(tab<=1){
                int top=y+94,divider=x+(int)(w*0.44),left=x+21;
                int index=(int)((my-top-27)/37);
                var nodes=nodes();
                if(mx>=left&&mx<divider-12&&my>=top+27&&index>=0&&index<nodes.size()){
                    selected=index;return true;
                }
                int by=y+h-27-37,rx=divider+17,right=x+w-21;
                if(mx>=rx&&mx<=right-8&&my>=by&&my<by+27){
                    Node n=selectedNode();
                    if(check(n).isEmpty()&&minecraft!=null&&minecraft.player!=null)
                        minecraft.player.connection.sendCommand("ascendancy unlock "+n.id());
                    return true;
                }
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        return super.keyPressed(key,scan,modifiers);
    }
}
