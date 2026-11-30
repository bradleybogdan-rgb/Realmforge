#!/usr/bin/env python3
"""Compile and simulate the exact quick-wheel screen against minimal Minecraft API stubs."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE_SCREEN = ROOT / "src/main/java/com/bannerclaim/V254QuickWheelScreen.java"
SOURCE_CONTRACT = ROOT / "src/main/java/com/bannerclaim/V254WheelContract.java"

STUBS = {
"src/net/minecraft/network/chat/Component.java": r'''package net.minecraft.network.chat;
public final class Component { private final String text; private Component(String t){text=t;} public static Component literal(String t){return new Component(t);} public String getString(){return text;} }
''',
"src/net/minecraft/client/gui/Font.java": r'''package net.minecraft.client.gui; public final class Font {}''',
"src/net/minecraft/client/gui/GuiGraphics.java": r'''package net.minecraft.client.gui;
public final class GuiGraphics { public void fill(int a,int b,int c,int d,int e){} public void renderOutline(int a,int b,int c,int d,int e){} public void drawCenteredString(Font f,String s,int x,int y,int color){} }
''',
"src/net/minecraft/world/entity/Entity.java": r'''package net.minecraft.world.entity; public class Entity {}''',
"src/net/minecraft/client/Minecraft.java": r'''package net.minecraft.client;
import net.minecraft.client.gui.screens.Screen;
public final class Minecraft { private static final Minecraft INSTANCE=new Minecraft(); public Screen screen; public static Minecraft getInstance(){return INSTANCE;} public void setScreen(Screen s){screen=s;} }
''',
"src/net/minecraft/client/gui/screens/Screen.java": r'''package net.minecraft.client.gui.screens;
import java.util.*; import net.minecraft.client.Minecraft; import net.minecraft.client.gui.Font; import net.minecraft.client.gui.GuiGraphics; import net.minecraft.client.gui.components.Button; import net.minecraft.network.chat.Component;
public class Screen { protected int width=320,height=240; protected Font font=new Font(); protected Minecraft minecraft=Minecraft.getInstance(); public final List<Button> children=new ArrayList<>(); protected Screen(Component t){} protected void init(){} public void addRenderableWidget(Button b){children.add(b);} public void clearWidgets(){children.clear();} public void render(GuiGraphics g,int x,int y,float p){} public void onClose(){} public boolean isPauseScreen(){return true;} }
''',
"src/net/minecraft/client/gui/components/Button.java": r'''package net.minecraft.client.gui.components;
import java.util.function.Consumer; import net.minecraft.network.chat.Component;
public final class Button { public boolean active=true; public final Component label; private final Consumer<Button> action; public int x,y,w,h; private Button(Component c,Consumer<Button> a){label=c;action=a;} public void press(){if(active)action.accept(this);} public static Builder builder(Component c,Consumer<Button> a){return new Builder(c,a);} public static final class Builder {private final Component c;private final Consumer<Button> a;private int x,y,w,h;Builder(Component c,Consumer<Button>a){this.c=c;this.a=a;}public Builder bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}public Button build(){Button b=new Button(c,a);b.x=x;b.y=y;b.w=w;b.h=h;return b;}} }
''',
"src/com/bannerclaim/RegimentLabClient.java": r'''package com.bannerclaim; import java.util.*; public final class RegimentLabClient { public static int selected; public static final List<String> orders=new ArrayList<>(); public static int selectedRegimentCount(){return selected;} public static void order(String s){orders.add(s);} }''',
"src/com/bannerclaim/V254TargetsClient.java": r'''package com.bannerclaim; import net.minecraft.world.entity.Entity; public final class V254TargetsClient { public static int cycles; public static void next(Entity e){cycles++;} }''',
"src/com/bannerclaim/V25WheelText.java": r'''package com.bannerclaim; import net.minecraft.client.gui.GuiGraphics; import net.minecraft.client.gui.Font; public final class V25WheelText { public static void heading(GuiGraphics g,Font f,String s,int a,int b,int c,int d,int e,float scale){} }''',
"src/com/bannerclaim/RegimentWheelScreen.java": r'''package com.bannerclaim; import net.minecraft.client.gui.screens.Screen; import net.minecraft.network.chat.Component; public final class RegimentWheelScreen extends Screen { public RegimentWheelScreen(){super(Component.literal("Commander"));} }''',
"src/com/bannerclaim/ScreenHarness.java": r'''package com.bannerclaim;
import java.util.*; import net.minecraft.client.Minecraft; import net.minecraft.client.gui.GuiGraphics; import net.minecraft.client.gui.components.Button;
public final class ScreenHarness {
 private static int checks;
 private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
 private static void build(V254QuickWheelScreen s)throws Exception{ s.clearWidgets();var m=V254QuickWheelScreen.class.getDeclaredMethod("init");m.setAccessible(true);m.invoke(s); }
 public static void main(String[] args)throws Exception{
  RegimentLabClient.selected=0;RegimentLabClient.orders.clear();V254TargetsClient.cycles=0;
  V254QuickWheelScreen empty=new V254QuickWheelScreen();build(empty);check(empty.children.size()==5,"five buttons with no selection");check(empty.children.stream().noneMatch(b->b.active),"all disabled without selection");
  RegimentLabClient.selected=2;V254QuickWheelScreen screen=new V254QuickWheelScreen();build(screen);check(screen.children.size()==5,"five buttons with selection");
  List<String> labels=screen.children.stream().map(b->b.label.getString()).toList();
  check(labels.equals(List.of("Guard","Stay","Follow (pending)","Hunt","Targets")),"button labels");
  check(screen.children.stream().filter(b->b.active).count()==4,"four valid buttons enabled");
  check(!screen.children.get(2).active,"follow button disabled");
  check(screen.children.get(0).active&&screen.children.get(1).active&&screen.children.get(3).active&&screen.children.get(4).active,"valid button states");
  screen.render(new GuiGraphics(),0,0,0);check(!screen.isPauseScreen(),"does not pause");
  screen.children.get(0).press();check(RegimentLabClient.orders.equals(List.of("hold","behavior_defensive")),"guard sends exact orders");check(Minecraft.getInstance().screen==null,"guard closes quick screen");
  RegimentLabClient.orders.clear();screen=new V254QuickWheelScreen();build(screen);screen.children.get(1).press();check(RegimentLabClient.orders.equals(List.of("hold","behavior_hold")),"stay sends exact orders");
  RegimentLabClient.orders.clear();screen=new V254QuickWheelScreen();build(screen);screen.children.get(3).press();check(RegimentLabClient.orders.equals(List.of("behavior_offensive","attack")),"hunt sends exact orders");
  RegimentLabClient.orders.clear();screen=new V254QuickWheelScreen();build(screen);Minecraft.getInstance().setScreen(screen);screen.children.get(4).press();check(V254TargetsClient.cycles==1,"targets cycles local policy");check(Minecraft.getInstance().screen==screen,"targets leaves screen open");check(RegimentLabClient.orders.isEmpty(),"targets sends no server orders");
  screen=new V254QuickWheelScreen();build(screen);Minecraft.getInstance().setScreen(screen);screen.children.get(2).press();check(!screen.children.get(2).active,"follow stays disabled");check(RegimentLabClient.orders.isEmpty(),"follow sends no command");check(V254TargetsClient.cycles==1,"follow does not cycle targets");
  screen.onClose();check(Minecraft.getInstance().screen instanceof RegimentWheelScreen,"ESC returns to Commander");
  System.out.println("V254 quick-wheel screen simulation passed: "+checks+" assertions");
 }
}
'''
}

def write(base, rel, content):
    path=base/rel
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(content,encoding="utf-8")

def main():
    with tempfile.TemporaryDirectory(prefix="realmforge-v254-wheel-screen-") as tmp:
        base=Path(tmp)
        write(base,"src/com/bannerclaim/V254QuickWheelScreen.java",SOURCE_SCREEN.read_text(encoding="utf-8"))
        write(base,"src/com/bannerclaim/V254WheelContract.java",SOURCE_CONTRACT.read_text(encoding="utf-8"))
        for rel,content in STUBS.items(): write(base,rel,content)
        java=[str(p) for p in (base/"src").rglob("*.java")]
        classes=base/"classes";classes.mkdir()
        subprocess.run(["javac","--release","21","-d",str(classes),*java],check=True)
        subprocess.run(["java","-cp",str(classes),"com.bannerclaim.ScreenHarness"],check=True)
if __name__=="__main__": main()
