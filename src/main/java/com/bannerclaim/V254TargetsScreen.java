package com.bannerclaim;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Scrollable editor of every registered mob, grouped by vanilla/modded spawn category.
 *  The editor stores local reusable profiles; Apply sends owner-checked unit policies to the server.
 */
public final class V254TargetsScreen extends Screen {
  private static final int BG=0xF00B1D20, PANEL=0xEE1D3233, GOLD=0xFFEBC17A, TEXT=0xFFE7EADD, MUTED=0xFFA2B9B4;
  private final Entity target;
  private V254TargetsClient.Profile editing;
  private String tab="hostile";
  private int mobScroll,profileScroll;
  private boolean typing;
  private String typedName="";
  private final TargetProfileNameInput nameInput=new TargetProfileNameInput();
  public V254TargetsScreen(Entity target){super(Component.literal("Realmforge Target Profiles"));this.target=target;}
  @Override protected void init(){
    List<V254TargetsClient.Profile> list=V254TargetsClient.profiles();
    if(editing==null && !list.isEmpty())editing=list.get(0);
  }
  private static void button(GuiGraphics g,net.minecraft.client.gui.Font font,String text,int x,int y,int w,int h,boolean active){
    g.fill(x,y,x+w,y+h,active?0xFF604C2C:0xFF304647);
    g.fill(x,y,x+w,y+1,active?GOLD:0xFF617D76);
    g.drawCenteredString(font,text,x+w/2,y+(h-9)/2,active?0xFFFFE2A5:TEXT);
  }
  private int left(){return Math.max(8,width/2-Math.min(340,(width-16)/2));}
  private int panelWidth(){return Math.min(680,width-16);}
  private int rows(){return Math.max(3,Math.min(14,(height-222)/20));}
  private static String title(String id){
    int colon=id.indexOf(':');String word=colon<0?id:id.substring(colon+1);
    word=word.replace('_',' ');return Character.toUpperCase(word.charAt(0))+word.substring(1);
  }
  private String role(String key){
    if(editing==null)return "ignore";
    String override=editing.overrides.get(key);
    if(override==null){String group=tab;return V254TargetRules.defaultRule(group);}
    return switch(override){case "o"->"offensive";case "d"->"defensive";default->"ignore";};
  }
  private String status(String key){
    return switch(role(key)){case "offensive"->"OFFENSE";case "defensive"->"DEFEND";default->"IGNORE";};
  }
  @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){/* editor paints its own panel */}
  @Override public void render(GuiGraphics g,int mx,int my,float dt){
    int l=left(), w=panelWidth(), right=l+w,mid=l+190;
    g.fill(l-3,16,right+3,height-15,0xDB071416);
    g.fill(l,19,right,height-18,BG);
    g.fill(l,19,right,21,GOLD);
    g.drawCenteredString(font,"REALMFORGE  /  TARGET POLICIES",width/2,28,GOLD);
    g.drawCenteredString(font,"Choose a profile, then assign each mob: Offensive / Defensive / Ignore",width/2,44,MUTED);
    g.fill(mid-4,65,mid-3,height-73,0xFF5E7470);
    g.drawString(font,"SAVED PROFILES",l+9,69,GOLD,true);
    List<V254TargetsClient.Profile> profiles=V254TargetsClient.profiles();
    int rowCount=rows();
    for(int i=profileScroll;i<Math.min(profiles.size(),profileScroll+rowCount);i++){
      V254TargetsClient.Profile p=profiles.get(i);
      int y=87+(i-profileScroll)*20;
      button(g,font,p.name.length()>23?p.name.substring(0,20)+"...":p.name,l+6,y,174,18,p==editing);
    }
    button(g,font,"NEW",l+6,height-91,54,20,false);
    button(g,font,"COPY",l+65,height-91,54,20,false);
    button(g,font,"DELETE",l+124,height-91,56,20,false);
    button(g,font,typing?"NAME: "+typedName+"_":"RENAME",l+6,height-66,174,20,typing);
    for(int i=0;i<3;i++){
      String[] tabs={"hostile","neutral","peaceful"};
      button(g,font,tabs[i].toUpperCase(Locale.ROOT),mid+i*(w-194)/3,70,(w-202)/3,23,tab.equals(tabs[i]));
    }
    List<String> entities=V254TargetsClient.mobTypes(tab);
    g.drawString(font,"MOB  /  CLICK STATUS TO CYCLE",mid+8,102,MUTED,true);
    int usable=Math.min(rowCount,Math.max(2,(height-150)/20));
    int rowWidth=right-mid-19;
    for(int i=mobScroll;i<Math.min(entities.size(),mobScroll+usable);i++){
      String id=entities.get(i);int y=120+(i-mobScroll)*20;
      g.fill(mid+2,y,right-9,y+19,(i%2==0)?0x80233937:0x803A4C49);
      String label=title(id);
      int max=Math.max(9,(rowWidth-102)/6);
      if(label.length()>max)label=label.substring(0,max-2)+"..";
      g.drawString(font,label,mid+8,y+5,TEXT,true);
      int accent=role(id).equals("offensive")?0xFFE7A96F:role(id).equals("defensive")?0xFFADD5A9:0xFF869B9B;
      button(g,font,status(id),right-96,y+1,86,17,false);
      g.fill(right-96,y+1,right-93,y+18,accent);
    }
    if(editing==null)g.drawCenteredString(font,"NEW to create a custom profile",(mid+right)/2,height/2,GOLD);
    int pw=Math.max(58,(right-mid-12)/3);
    button(g,font,"HOSTILE",mid+3,height-91,pw-4,20,false);
    button(g,font,"NEUTRAL",mid+3+pw,height-91,pw-4,20,false);
    button(g,font,"PEACEFUL",mid+3+2*pw,height-91,pw-4,20,false);
    button(g,font,"APPLY PROFILE",right-150,height-63,140,24,editing!=null);
    button(g,font,"CLOSE",right-236,height-63,80,24,false);
    g.drawString(font,"Local profiles / World-saved unit rules",l+9,height-31,MUTED,true);
    super.render(g,mx,my,dt);
  }
  private void renamed(){
    if(editing==null)return;
    String text=nameInput.commit().trim();
    if(!text.isEmpty())editing.name=TargetProfileStore.normalizedName(text);
    typedName=editing.name;
    typing=false;V254TargetsClient.save();
  }
  private void newProfile(boolean copy){
    V254TargetsClient.Profile next=V254TargetsClient.create("New Target Profile",copy?editing:null);
    if(next!=null){editing=next;nameInput.set(next.name);typedName=nameInput.value();typing=true;profileScroll=Math.max(0,V254TargetsClient.profiles().size()-rows());}
  }
  @Override public boolean mouseClicked(double mx,double my,int button){
    if(button!=0)return true;
    int l=left(),right=l+panelWidth(),mid=l+190;
    if(mx<l||mx>right)return true;
    int listSize=V254TargetsClient.profiles().size();
    if(mx<mid-5){
      if(my>=87&&my<87+rows()*20){int idx=profileScroll+((int)my-87)/20;if(idx<listSize){editing=V254TargetsClient.profiles().get(idx);typing=false;}}
      else if(my>=height-91&&my<height-71){
        if(mx<l+60)newProfile(false);
        else if(mx<l+122)newProfile(true);
        else if(editing!=null){V254TargetsClient.delete(editing);editing=V254TargetsClient.profiles().isEmpty()?null:V254TargetsClient.profiles().get(0);}
      }else if(my>=height-66&&my<height-46 && editing!=null){nameInput.set(editing.name);typedName=nameInput.value();typing=true;}
      return true;
    }
    if(my>=70&&my<94){String[] tabs={"hostile","neutral","peaceful"};int i=(int)((mx-mid)*3/(panelWidth()-194));if(i>=0&&i<3){tab=tabs[i];mobScroll=0;}return true;}
    int usable=rows();
    if(my>=120&&my<120+usable*20 && editing!=null){
      int idx=mobScroll+((int)my-120)/20;
      List<String> entities=V254TargetsClient.mobTypes(tab);
      if(idx<entities.size()){
        String key=entities.get(idx);
        String next=switch(role(key)){case "offensive"->"d";case "defensive"->"i";default->"o";};
        String baseline=V254TargetRules.defaultRule(tab);
        if((next.equals("o")&&baseline.equals("offensive")) || (next.equals("d")&&baseline.equals("defensive")) || (next.equals("i")&&baseline.equals("ignore")))editing.overrides.remove(key);
        else editing.overrides.put(key,next);
        V254TargetsClient.save();
      }
      return true;
    }
    if(my>=height-91&&my<height-71&&editing!=null){
      int pw=Math.max(58,(right-mid-12)/3);
      int i=(int)((mx-mid-3)/pw);
      if(i<0 || i>2)return true;
      String group=i==0?"hostile":i==1?"neutral":"peaceful";
      // Presets reset the selected category to its built-in baseline without flooding the server.
      for(String id:V254TargetsClient.mobTypes(group))editing.overrides.remove(id);
      V254TargetsClient.save();return true;
    }
    if(my>=height-63&&my<height-39){
      if(mx>=right-150 && editing!=null){
        if(typing)renamed();
        int i=V254TargetsClient.profiles().indexOf(editing);
        V254TargetsClient.apply(target,3+i);Minecraft.getInstance().setScreen(null);return true;
      }
      if(mx>=right-236){Minecraft.getInstance().setScreen(null);return true;}
    }
    return true;
  }
  @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
    int amount=sy>0?-1:1;
    if(mx<left()+187)profileScroll=Math.max(0,Math.min(Math.max(0,V254TargetsClient.profiles().size()-rows()),profileScroll+amount));
    else mobScroll=Math.max(0,Math.min(Math.max(0,V254TargetsClient.mobTypes(tab).size()-rows()),mobScroll+amount));
    return true;
  }
  @Override public boolean charTyped(char ch,int mods){
    if(typing && nameInput.append(ch)){typedName=nameInput.value();return true;}return super.charTyped(ch,mods);
  }
  @Override public boolean keyPressed(int key,int scan,int mods){
    if(typing){if(key==259){nameInput.backspace();typedName=nameInput.value();}
       else if(key==257||key==335)renamed();else if(key==256){typedName=nameInput.commit();typing=false;}return true;}
    if(key==256){Minecraft.getInstance().setScreen(null);return true;}
    return super.keyPressed(key,scan,mods);
  }
  @Override public boolean isPauseScreen(){return false;}
}
