package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PatrolScreen extends Screen {
    @Override public boolean isPauseScreen() { return false; }

    private static List<PatrolSnapshot.Entry> last = new ArrayList<>();
    private final Screen previous;
    private final String originDimension;
    private final int originX,originY,originZ;
    private EditBox name;
    private int page;
    private String pendingDisband="";
    private String pendingSupply="";
    private final List<Button> patrolButtons = new ArrayList<>();
    public PatrolScreen(Screen previous,String dimension,int x,int y,int z) {super(Component.literal("War Council - Regiments"));this.previous=previous;this.originDimension=dimension;this.originX=x;this.originY=y;this.originZ=z;}
    public static void open(Screen previous,String dimension,int x,int y,int z) {Minecraft.getInstance().setScreen(new PatrolScreen(previous,dimension,x,y,z));PacketDistributor.sendToServer(new PatrolPacket("list","","",0,0,0));}
    public static List<PatrolSnapshot.Entry> companies(){return List.copyOf(last);}
    public static void receive(PatrolSnapshot snapshot) {
        last=snapshot.patrols();
        ClaimXaeroOverlay.updatePatrolMarkers(snapshot.markers());
        MapRegimentCommands.refreshMarkers(snapshot.markers());
        PatrolWorldMarkers.update(snapshot.markers());
        XaeroPatrolWaypoints.update(last);
        PatrolMapClick.onSnapshot(last);
        if(Minecraft.getInstance().screen instanceof PatrolScreen screen)screen.rebuildWidgets();
        if(Minecraft.getInstance().screen instanceof LedgerScreen ledger)ledger.refreshWarCompanyButtons();
    }
    private void send(String action,String patrol) {PacketDistributor.sendToServer(new PatrolPacket(action,patrol,"",0,0,0));}
    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        init();
    }
    private int panelWidth(){return Math.min(760,width-16);}
    private int panelLeft(){return (width-panelWidth())/2;}
    private int panelBottom(){return Math.max(190,height-14);}
    private int perPage(){return Math.max(1,Math.min(4,(height-158)/52));}
    @Override protected void init() {
        int left=panelLeft(),wide=panelWidth(),bottom=panelBottom();
        int pageSize=perPage();
        int pages=Math.max(1,(last.size()+pageSize-1)/pageSize);
        page=LedgerUi.clamp(page,0,pages-1);
        name=new EditBox(font,left+16,69,Math.max(120,wide-238),22,Component.literal("Regiment name"));
        name.setMaxLength(32);name.setHint(Component.literal("Regiment name..."));addRenderableWidget(name);
        addRenderableWidget(LedgerUi.button(Component.literal("Muster Infantry · 2500 emeralds"),b->{
            String n=name.getValue().trim();if(!n.isBlank())PacketDistributor.sendToServer(
                new PatrolPacket("create",n,originDimension,originX,originY,originZ));
        }).tone(LedgerUi.Tone.PRIMARY).bounds(left+wide-210,69,194,22).build());
        addRenderableWidget(LedgerUi.button(Component.literal("← Back to Ledger"),b->Minecraft.getInstance().setScreen(previous))
            .bounds(left+wide-170,24,154,24).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Previous page"),b->{page=Math.max(0,page-1);rebuildWidgets();})
            .bounds(left+16,bottom-32,132,23).build()).active=page>0;
        addRenderableWidget(LedgerUi.button(Component.literal("Next page"),b->{page=Math.min(pages-1,page+1);rebuildWidgets();})
            .bounds(left+wide-148,bottom-32,132,23).build()).active=page<pages-1;
        patrolButtons.clear();
        int actionWidth=284, actionX=left+wide-actionWidth-14;
        for(int i=0;i<Math.min(pageSize,Math.max(0,last.size()-page*pageSize));i++) {
            PatrolSnapshot.Entry p=last.get(page*pageSize+i);
            int yy=106+i*52;
            patrolButtons.add(addRenderableWidget(LedgerUi.button(Component.literal(p.name().equals(pendingSupply)?"Confirm?":"Supply"),b->{
                if(p.name().equals(pendingSupply)){send("resupply",p.name());pendingSupply="";}
                else pendingSupply=p.name();rebuildWidgets();})
                .bounds(actionX,yy+12,66,24).build()));
            patrolButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Role"),b->Minecraft.getInstance().setScreen(new PatrolRoleScreen(this,p.name(),p.role())))
                .bounds(actionX+70,yy+12,54,24).build()));
            patrolButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Info"),b->Minecraft.getInstance().setScreen(new PatrolInfoScreen(this,p)))
                .bounds(actionX+128,yy+12,55,24).build()));
            patrolButtons.add(addRenderableWidget(LedgerUi.button(Component.literal(p.name().equals(pendingDisband)?"Confirm?":"Disband"),b->{
                if(p.name().equals(pendingDisband)){send("disband",p.name());pendingDisband="";}
                else pendingDisband=p.name();rebuildWidgets();
            }).bounds(actionX+187,yy+12,93,24).build()));
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        renderBackground(g,mx,my,dt);
        int left=panelLeft(),wide=panelWidth(),bottom=panelBottom();
        LedgerUiTheme.folio(g,left,12,wide,bottom-12);
        LedgerUiStudioDraw.drawString(g,"PatrolScreen:chapter",font,"WAR COUNCIL / REGIMENTS",left+20,32,LedgerUi.PAPER_INK,false);
        LedgerUiStudioDraw.drawString(g,"PatrolScreen:86:1",font,
            "Muster at a selected Holding. Recruitment costs and restrictions still apply.",
            left+24,57,LedgerUi.PAPER_INK,false);
        int pageSize=perPage();
        for(int i=0;i<Math.min(pageSize,Math.max(0,last.size()-page*pageSize));i++) {
            PatrolSnapshot.Entry p=last.get(page*pageSize+i);int y=106+i*52;
            LedgerUiTheme.section(g,left+20,y-3,wide-40,48);
            int labelWidth=Math.max(42,wide-326);
            String headline=RegimentVeterancy.rankFromInfo(p.combatInfo())+" "+p.name()+"  ·  "+p.role();
            LedgerUiStudioDraw.drawString(g,"PatrolScreen:95:2",font,LedgerUi.trim(font,headline,labelWidth),left+23,y+5,LedgerUi.PAPER_INK,false);
            String movement=p.order().replace('_',' ');
            int baseSight=switch(p.role()){case "SCOUT"->16;case "STRIKE"->8;case "ARTILLERY"->6;default->12;};
            int sightBonus=switch(p.order()){case "RECON"->2;case "FORCE_MARCH"->-6;default->0;};
            String location=p.combat()?"Combat":p.deployed()?"Deployed":p.remainingSeconds()>0?"ETA "+p.remainingSeconds()+"s":"Stationed";
            String meta=location+"  ·  "+movement+"  ·  sight "+Math.max(1,baseSight+sightBonus)+" chunks";
            LedgerUiStudioDraw.drawString(g,"PatrolScreen:101:3",font,LedgerUi.trim(font,meta,labelWidth),left+23,y+20,LedgerUi.PAPER_INK,false);
            LedgerUiStudioDraw.drawString(g,"PatrolScreen:102:4",font,"X "+p.x()+"  Z "+p.z(),left+23,y+32,LedgerUi.PAPER_INK,false);
        }
        if(last.isEmpty())LedgerUiStudioDraw.drawString(g,"PatrolScreen:104:5",font,"No regiments recruited yet.",left+25,130,LedgerUi.PAPER_INK,false);
        int pages=Math.max(1,(last.size()+pageSize-1)/pageSize);
        LedgerUiStudioDraw.drawCenteredString(g,"PatrolScreen:106:6",font,"Page "+(Math.min(page,pages-1)+1)+" / "+pages+" · "+last.size()+" regiments",
            left+wide/2,bottom-26,LedgerUi.SECONDARY);
        super.render(g,mx,my,dt);
    }

}
