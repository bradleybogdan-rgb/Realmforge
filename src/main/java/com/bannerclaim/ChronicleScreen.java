package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Two-section World Chronicle: Rumors > Kingdom > Village > Type > Reports,
 * and Renown > Region. All graphics are derived from discovered facts and live
 * server-computed regional fame. No text shadows, invented timelines or scans.
 */
public final class ChronicleScreen extends Screen {
    private static final int W=700,H=400;
    private static final int PAPER=0xFFE8DFC9, PANEL=0xFFF5EFDF, EDGE=0xFF97866D;
    private static final int INK=0xFF302B28, MUTED=0xFF6C6458, DARK=0xFF342E2A;
    private static final int BLUE=0xFF315F78, BLUE_PALE=0xFFD6E4E7;
    private static final int GOLD=0xFF8E692B, GOLD_PALE=0xFFE8D8AE;
    private static final int GREEN=0xFF3C785D, GREEN_PALE=0xFFDCEBDD;
    private static final int SELECT=0xFFDED0AD, ROW_BG=0xFFECE4D3;
    private static final int LIST_Y=158, LIST_ROWS=7, LIST_STEP=23, RENOWN_ROWS=5;
    private static final String[] TYPES={"All", "Kingdoms", "Wars", "Territory",
        "Economy", "Local", "Villages"};
    private enum Section {HOME,RUMORS,RENOWN}
    private enum RumorStage {KINGDOMS,VILLAGES,TYPES,REPORTS}

    private final ChronicleSnapshotPayload snapshot;
    private final Screen previous;
    private Section section=Section.HOME;
    private RumorStage rumorStage=RumorStage.KINGDOMS;
    private String chosenRegion="",chosenVillage="",chosenType="All";
    private String chosenRenown="";
    private int page=0,detailScroll=0;
    private ChronicleSnapshotPayload.Entry selected;
    private final List<BoardLine> boardLines=new ArrayList<>();
    private int boardScroll=0;
    private record BoardLine(FormattedCharSequence text,int color) {}

    private ChronicleScreen(ChronicleSnapshotPayload snapshot,Screen previous) {
        super(Component.literal(snapshot.heading()));
        this.snapshot=snapshot;this.previous=previous;
    }
    public static void open(ChronicleSnapshotPayload snapshot) {
        Minecraft mc=Minecraft.getInstance();Screen prior=mc.screen;
        mc.setScreen(new ChronicleScreen(snapshot,prior instanceof LedgerScreen ? prior
            :prior instanceof ChronicleScreen old?old.previous:null));
    }
    private int x(){return width/2-W/2;}
    private int y(){return Math.max(12,(height-H)/2);}
    private void refresh(){clearWidgets();init();}
    private void navigate(Section next){section=next;page=0;detailScroll=0;selected=null;
        if(next==Section.RUMORS)rumorStage=RumorStage.KINGDOMS;
        if(next==Section.RENOWN)chosenRenown="";
        refresh();}
    private void ascend(){
        if(section==Section.RENOWN){if(!chosenRenown.isBlank())chosenRenown="";else section=Section.HOME;}
        else if(section==Section.RUMORS){
            switch(rumorStage){
                case REPORTS -> rumorStage=RumorStage.TYPES;
                case TYPES -> rumorStage=RumorStage.VILLAGES;
                case VILLAGES -> rumorStage=RumorStage.KINGDOMS;
                case KINGDOMS -> section=Section.HOME;
            }
        }else{onClose();return;}
        page=0;selected=null;detailScroll=0;refresh();
    }
    private static String type(ChronicleSnapshotPayload.Entry e){
        return switch(e.category()){
            case "Military","War","Diplomacy" -> "Wars";
            case "Culture","Court","Kingdom" -> "Kingdoms";
            case "History","Territory","Conquest","Expansion","Founding" -> "Territory";
            case "Trade","Economy" -> "Economy";
            case "Village" -> "Villages";
            default -> "Local";
        };
    }
    private List<ChronicleSnapshotPayload.Entry> rumors(){
        List<ChronicleSnapshotPayload.Entry> result=new ArrayList<>();
        for(var e:snapshot.entries())if(!e.category().equals("Renown") && !e.category().equals("Profile"))
            result.add(e);
        return result;
    }
    private List<ChronicleSnapshotPayload.Entry> deeds(){
        List<ChronicleSnapshotPayload.Entry> result=new ArrayList<>();
        for(var e:snapshot.entries())if(e.category().equals("Renown"))result.add(e);
        result.sort(Comparator.comparingLong(ChronicleSnapshotPayload.Entry::day).reversed());
        return result;
    }
    private static String region(ChronicleSnapshotPayload.Entry e){
        return e.region().isBlank()?"Unattributed":e.region();
    }
    private static String village(ChronicleSnapshotPayload.Entry e){
        return e.heardIn().isBlank()?"Earlier discoveries":e.heardIn();
    }
    private List<String> regions(){
        Set<String> unique=new LinkedHashSet<>();
        for(var e:rumors())unique.add(region(e));
        List<String> list=new ArrayList<>(unique);
        list.sort(String.CASE_INSENSITIVE_ORDER);return list;
    }
    private List<String> villages(){
        Set<String> unique=new LinkedHashSet<>();
        for(var e:rumors())if(region(e).equals(chosenRegion))unique.add(village(e));
        List<String> list=new ArrayList<>(unique);
        list.sort(String.CASE_INSENSITIVE_ORDER);return list;
    }
    private List<ChronicleSnapshotPayload.Entry> filtered(){
        List<ChronicleSnapshotPayload.Entry> list=new ArrayList<>();
        for(var e:rumors())if(region(e).equals(chosenRegion)&&village(e).equals(chosenVillage)
            &&(chosenType.equals("All")||type(e).equals(chosenType)))list.add(e);
        list.sort(Comparator.comparingLong(ChronicleSnapshotPayload.Entry::day).reversed());
        return list;
    }
    private int count(String r,String v,String t){
        int n=0;for(var e:rumors())if((r==null||region(e).equals(r))
            &&(v==null||village(e).equals(v))&&(t==null||t.equals("All")||type(e).equals(t)))n++;
        return n;
    }
    private void reputationBar(GuiGraphics g,int x,int y,int width,int renown,int notoriety){
        bar(g,x,y,width,5,renown,GOLD);
        bar(g,x,y+6,width,5,notoriety,0xFFB34848);
    }
    private ChronicleSnapshotPayload.RenownRegion currentRenown(){
        for(var r:snapshot.renownRegions())if(r.kingdom().equals(chosenRenown))return r;
        return null;
    }
    private void boardText(String text,int color){
        for(String paragraph:text.split("\n",-1)){
            if(paragraph.isEmpty())boardLines.add(new BoardLine(
                FormattedCharSequence.forward("",net.minecraft.network.chat.Style.EMPTY),color));
            else for(FormattedCharSequence line:font.split(Component.literal(paragraph),630))
                boardLines.add(new BoardLine(line,color));
        }
    }
    private void buildVillageBoard(){
        boardLines.clear();boolean current=false,history=false;int count=0;
        for(var e:snapshot.entries()){
            if(e.category().equals("Profile")){
                boardText(e.title(),GOLD);boardText(e.detail(),INK);boardText("",MUTED);continue;
            }
            if(e.source().startsWith("Current notice")&&!current){boardText("CURRENT NOTICES",GOLD);current=true;}
            else if(e.source().startsWith("Historical notice")&&!history){
                if(!current){boardText("CURRENT NOTICES",GOLD);
                    boardText("No public announcements are posted today.",MUTED);current=true;}
                boardText("",MUTED);boardText("HISTORICAL NOTICES",GOLD);history=true;
            }
            boardText(e.title(),INK);boardText(e.source(),MUTED);boardText(e.detail(),INK);
            boardText("",MUTED);count++;
        }
        if(count==0){boardText("CURRENT NOTICES",GOLD);
            boardText("No public announcements have reached this board yet.",MUTED);}
        boardScroll=0;
    }
    @Override protected void init(){
        int x=x(),y=y();
        if(snapshot.mode().equals("village")){
            addRenderableWidget(LedgerUi.button(Component.literal("Back"),b->onClose())
                .bounds(x+580,y+357,102,20).build());buildVillageBoard();return;
        }
        if(snapshot.mode().equals("denied")){
            addRenderableWidget(LedgerUi.button(Component.literal("Back"),b->onClose())
                .bounds(x+580,y+357,102,20).build());return;
        }
        Button homeTab=addRenderableWidget(LedgerUi.button(Component.literal("Home"),b->navigate(Section.HOME))
            .bounds(x+18,y+51,90,20).build());
        if(homeTab instanceof LedgerUi.StyledButton themed)themed.selected(section==Section.HOME);
        Button rumorsTab=addRenderableWidget(LedgerUi.button(Component.literal("Rumors"),b->navigate(Section.RUMORS))
            .bounds(x+118,y+51,126,20).build());
        if(rumorsTab instanceof LedgerUi.StyledButton themed)themed.selected(section==Section.RUMORS);
        Button reputationTab=addRenderableWidget(LedgerUi.button(Component.literal("Reputation"),b->navigate(Section.RENOWN))
            .bounds(x+254,y+51,126,20).build());
        if(reputationTab instanceof LedgerUi.StyledButton themed)themed.selected(section==Section.RENOWN);
        if(section!=Section.HOME)addRenderableWidget(LedgerUi.button(Component.literal("Up one level"),b->ascend())
            .bounds(x+396,y+51,140,20).build());
        if(section==Section.RUMORS&&rumorStage==RumorStage.REPORTS){
            addRenderableWidget(LedgerUi.button(Component.literal("Previous"),b->{page=Math.max(0,page-1);selected=null;detailScroll=0;})
                .bounds(x+18,y+357,92,20).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Next"),b->{
                page=Math.min(Math.max(0,(filtered().size()-1)/LIST_ROWS),page+1);
                selected=null;detailScroll=0;
            }).bounds(x+116,y+357,92,20).build());
        }else if(section==Section.RENOWN&&chosenRenown.isBlank()&&snapshot.renownRegions().size()>RENOWN_ROWS){
            addRenderableWidget(LedgerUi.button(Component.literal("Previous"),b->page=Math.max(0,page-1))
                .bounds(x+18,y+357,92,20).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Next"),b->page=Math.min(
                (snapshot.renownRegions().size()-1)/RENOWN_ROWS,page+1))
                .bounds(x+116,y+357,92,20).build());
        }else if(section==Section.RUMORS && (rumorStage==RumorStage.KINGDOMS || rumorStage==RumorStage.VILLAGES)){
            int n=rumorStage==RumorStage.KINGDOMS?regions().size():villages().size();
            if(n>LIST_ROWS){
                addRenderableWidget(LedgerUi.button(Component.literal("Previous"),b->page=Math.max(0,page-1))
                    .bounds(x+18,y+357,92,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal("Next"),b->page=Math.min((n-1)/LIST_ROWS,page+1))
                    .bounds(x+116,y+357,92,20).build());
            }
        }
        addRenderableWidget(LedgerUi.button(Component.literal("Close"),b->onClose())
            .bounds(x+580,y+357,102,20).build());
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
    private void panel(GuiGraphics g,int x,int y,int w,int h,int stripe){
        g.fill(x,y,x+w,y+h,EDGE);g.fill(x+1,y+1,x+w-1,y+h-1,PANEL);
        g.fill(x+1,y+1,x+w-1,y+30,stripe);
    }
    private void label(GuiGraphics g,String s,int x,int y,int color,int max){
        LedgerUiStudioDraw.drawString(g,"ChronicleScreen:215:1",font,font.plainSubstrByWidth(s,max),x,y,color,false);
    }
    private void wrapped(GuiGraphics g,String s,int x,int y,int width,int color,int maxLines){
        List<FormattedCharSequence> lines=font.split(Component.literal(s),width);
        for(int i=0;i<Math.min(maxLines,lines.size());i++)
            LedgerUiStudioDraw.drawString(g,"ChronicleScreen:220:2",font,lines.get(i),x,y+i*12,color,false);
    }
    private void bar(GuiGraphics g,int x,int y,int w,int h,int score,int color){
        int v=Math.max(0,Math.min(100,score));
        g.fill(x,y,x+w,y+h,0xFF8B8175);
        g.fill(x+1,y+1,x+w-1,y+h-1,0xFFE1DACD);
        if(v>0)g.fill(x+1,y+1,x+1+(w-2)*v/100,y+h-1,color);
    }
    private static int renownColor(int value){
        return value>=90?0xFF955B7C:value>=70?0xFFB17A35:value>=50?GOLD:
            value>=30?GREEN:value>=15?BLUE:0xFF8E8B82;
    }
    private void title(GuiGraphics g,String heading,int x,int y,int color){
        label(g,heading,x,y,color,310);
    }
    private void renderBase(GuiGraphics g){
        int x=x(),y=y();
        LedgerUi.openLedger(g,x-2,y-2,W+4,H+4);
        LedgerUiTheme.rule(g,x+20,y+46,W-40);
        label(g,snapshot.heading(),x+24,y+22,INK,460);
        label(g,snapshot.mode().equals("denied")?"ACCESS RESTRICTED":
            snapshot.mode().equals("village")?"PUBLIC NOTICES":"DISCOVERED HISTORY",
            x+548,y+22,MUTED,136);
        if(!snapshot.mode().equals("journal"))return;
        int active=section==Section.HOME?0:section==Section.RUMORS?1:2;
        int bx=active==0?x+18:active==1?x+118:x+254;
        int bw=active==0?90:126;
        g.fill(bx,y+72,bx+bw,y+75,active==2?GOLD:BLUE);
    }
    private void renderHome(GuiGraphics g,int mx,int my){
        int x=x(),y=y();
        panel(g,x+18,y+88,324,237,BLUE_PALE);
        panel(g,x+358,y+88,324,237,GOLD_PALE);
        title(g,"RUMORS  /  DISCOVERED WORLD",x+30,y+99,BLUE);
        title(g,"REPUTATION  /  DEEDS & TITLES",x+370,y+99,GOLD);
        List<ChronicleSnapshotPayload.Entry> all=rumors();
        label(g,all.size()+" discovered reports",x+32,y+138,INK,288);
        label(g,regions().size()+" known regions",x+32,y+155,MUTED,288);
        Set<String> towns=new LinkedHashSet<>();
        for(var e:all)towns.add(region(e)+"|"+village(e));
        label(g,towns.size()+" sources and settlements",x+32,y+172,MUTED,288);
        g.fill(x+31,y+194,x+329,y+195,EDGE);
        int offset=0;
        for(String t:new String[]{"Wars","Kingdoms","Territory","Villages"}){
            int c=count(null,null,t);
            if(c>0){label(g,t+"  "+c,x+32+(offset%2)*146,y+208+(offset/2)*22,BLUE,137);offset++;}
        }
        wrapped(g,"Browse by kingdom, then village, then rumor type.",x+32,y+273,287,MUTED,3);
        int total=snapshot.totalRenown();
        label(g,"Overall reputation",x+373,y+135,MUTED,270);
        label(g,"Renown "+total+" | Notoriety "+snapshot.totalNotoriety(),x+373,y+152,INK,270);
        reputationBar(g,x+373,y+169,285,total,snapshot.totalNotoriety());
        label(g,snapshot.renownRegions().size()+" kingdoms with separate reputations",x+373,y+190,MUTED,285);
        int j=0;
        for(var r:snapshot.renownRegions()){
            if(j>=4)break;
            int yy=y+211+j*21;
            label(g,r.kingdom(),x+373,yy,INK,112);
            reputationBar(g,x+485,yy,100,r.score(),r.notoriety());
            label(g,r.score()+" / "+r.notoriety(),x+591,yy,INK,68);
            label(g,r.title().isBlank()?"No known titles":r.title(),x+373,yy+11,MUTED,285);j++;
        }
        label(g,"Click either panel to explore",x+23,y+336,MUTED,400);
        label(g,"Overall fame grows by the strongest gain per Minecraft day.",x+23,y+348,MUTED,650);
    }
    private String crumb(){
        if(rumorStage==RumorStage.KINGDOMS)return "RUMORS  /  KINGDOMS";
        if(rumorStage==RumorStage.VILLAGES)return "RUMORS  /  "+chosenRegion+"  /  VILLAGES";
        if(rumorStage==RumorStage.TYPES)return "RUMORS  /  "+chosenRegion+"  /  "+chosenVillage+"  /  TYPES";
        return "RUMORS  /  "+chosenRegion+"  /  "+chosenVillage+"  /  "+chosenType;
    }
    private void renderRumors(GuiGraphics g,int mx,int my){
        int x=x(),y=y();
        label(g,crumb(),x+23,y+89,BLUE,640);
        label(g,"Browse only reports you have discovered through conversations and village life.",
            x+23,y+105,MUTED,650);
        panel(g,x+18,y+123,312,211,BLUE_PALE);
        panel(g,x+338,y+123,344,211,0xFFE6DFCE);
        String head=switch(rumorStage){
            case KINGDOMS->"KNOWN KINGDOMS";case VILLAGES->"VILLAGES & SOURCES";
            case TYPES->"RUMOR TYPES";case REPORTS->"DISCOVERED REPORTS";};
        title(g,head,x+29,y+134,BLUE);
        List<String> names=new ArrayList<>();
        List<ChronicleSnapshotPayload.Entry> reports=List.of();
        if(rumorStage==RumorStage.KINGDOMS)names=regions();
        else if(rumorStage==RumorStage.VILLAGES)names=villages();
        else if(rumorStage==RumorStage.TYPES)names=List.of(TYPES);
        else reports=filtered();
        int size=rumorStage==RumorStage.REPORTS?reports.size():names.size();
        if(size==0)label(g,"Nothing discovered here yet.",x+30,y+162,MUTED,284);
        g.enableScissor(x+22,y+155,x+326,y+324);
        for(int i=0;i<LIST_ROWS;i++){
            int index=page*LIST_ROWS+i;
            if(index>=size)break;
            int yy=y+LIST_Y+i*LIST_STEP;
            boolean hovering=mx>=x+24&&mx<x+325&&my>=yy&&my<yy+21;
            ChronicleSnapshotPayload.Entry e=rumorStage==RumorStage.REPORTS?reports.get(index):null;
            boolean active=e!=null&&e==selected;
            if(hovering||active)g.fill(x+24,yy-2,x+324,yy+20,active?SELECT:ROW_BG);
            if(e!=null){
                label(g,e.title(),x+30,yy,INK,282);
                label(g,type(e)+"  |  Day "+e.day(),x+30,yy+11,MUTED,280);
            }else{
                String name=names.get(index);
                int n=rumorStage==RumorStage.KINGDOMS?count(name,null,null):
                    rumorStage==RumorStage.VILLAGES?count(chosenRegion,name,null):
                    count(chosenRegion,chosenVillage,name);
                label(g,name,x+30,yy+2,INK,227);
                label(g,Integer.toString(n),x+288,yy+2,BLUE,28);
            }
        }
        g.disableScissor();
        if(rumorStage==RumorStage.REPORTS){
            title(g,"REPORT DETAIL",x+349,y+134,BLUE);
            if(selected==null && !reports.isEmpty())selected=reports.get(Math.min(page*LIST_ROWS,reports.size()-1));
            if(selected!=null){
                label(g,selected.title(),x+350,y+162,INK,318);
                label(g,type(selected)+"  |  Day "+selected.day(),x+350,y+178,MUTED,320);
                g.fill(x+350,y+193,x+667,y+194,EDGE);
                List<FormattedCharSequence> lines=font.split(Component.literal(selected.detail()),312);
                detailScroll=Math.min(detailScroll,Math.max(0,lines.size()-10));
                g.enableScissor(x+349,y+200,x+671,y+321);
                for(int i=detailScroll;i<Math.min(lines.size(),detailScroll+10);i++)
                    LedgerUiStudioDraw.drawString(g,"ChronicleScreen:345:3",font,lines.get(i),x+350,y+202+(i-detailScroll)*12,INK,false);
                g.disableScissor();
                if(lines.size()>10)label(g,"Scroll to read more",x+350,y+317,MUTED,300);
            }else label(g,"Select a report.",x+350,y+162,MUTED,300);
        }else{
            String explanation=switch(rumorStage){
                case KINGDOMS->"Select a kingdom to see the villages where you first heard its rumors. Independent and unattributed sources are grouped separately.";
                case VILLAGES->"Select a village to browse the stories you learned there. A rumor stays filed under its first known source.";
                case TYPES->"Choose a subject. All includes every discovered report from this village, including village standing.";
                default->"";
            };
            title(g,"HOW TO BROWSE",x+349,y+134,BLUE);
            wrapped(g,explanation,x+351,y+166,307,INK,10);
            g.fill(x+350,y+254,x+667,y+255,EDGE);
            label(g,size+" available "+(rumorStage==RumorStage.KINGDOMS?"regions":
                rumorStage==RumorStage.VILLAGES?"villages":"types"),x+350,y+268,MUTED,305);
            label(g,"Kingdom  >  Village  >  Type  >  Reports",x+350,y+290,BLUE,313);
        }
        if(size>LIST_ROWS)label(g,"Page "+(page+1)+" / "+((size+LIST_ROWS-1)/LIST_ROWS),
            x+234,y+363,MUTED,310);
    }
    private void renderRenown(GuiGraphics g,int mx,int my){
        int x=x(),y=y();
        var current=currentRenown();
        label(g,current==null?"REPUTATION  /  REGIONAL OVERVIEW":"REPUTATION  /  "+current.kingdom(),
            x+23,y+89,GOLD,640);
        label(g,"Gold: renown. Red: notoriety. Each has its own 0–100 scale; neither cancels the other.",
            x+23,y+105,MUTED,650);
        panel(g,x+18,y+123,312,211,GOLD_PALE);
        panel(g,x+338,y+123,344,211,GREEN_PALE);
        if(current==null){
            title(g,"OVERALL & REGIONAL",x+29,y+134,GOLD);
            int total=snapshot.totalRenown();
            label(g,"Overall: renown "+total+" | notoriety "+snapshot.totalNotoriety(),x+29,y+156,INK,287);
            reputationBar(g,x+29,y+171,289,total,snapshot.totalNotoriety());
            label(g,"Regional recognition is shown below.",x+29,y+188,MUTED,289);
            List<ChronicleSnapshotPayload.RenownRegion> regions=snapshot.renownRegions();
            int start=page*RENOWN_ROWS;
            for(int i=0;i<Math.min(RENOWN_ROWS,regions.size()-start);i++){
                var r=regions.get(start+i);int yy=y+212+i*22;
                if(mx>=x+25&&mx<x+324&&my>=yy-2&&my<yy+19)
                    g.fill(x+25,yy-2,x+324,yy+18,ROW_BG);
                label(g,r.kingdom(),x+30,yy,INK,100);
                reputationBar(g,x+137,yy,100,r.score(),r.notoriety());
                label(g,r.score()+" / "+r.notoriety(),x+244,yy,INK,74);
                label(g,r.title().isBlank()?"No known titles":r.title(),x+30,yy+11,MUTED,288);
            }
            title(g,"REGIONAL COMPARISON",x+349,y+134,GREEN);
            int idx=0;
            for(var r:regions){
                if(idx>=6)break;
                int yy=y+160+idx*25;
                label(g,r.kingdom(),x+351,yy,INK,105);
                reputationBar(g,x+460,yy,135,r.score(),r.notoriety());
                label(g,r.score()+" / "+r.notoriety(),x+600,yy,INK,68);
                label(g,r.title().isBlank()?"No known titles":r.title(),x+351,yy+12,MUTED,315);idx++;
            }
            if(regions.isEmpty())wrapped(g,"No kingdoms have been discovered yet.",x+350,y+163,310,MUTED,5);
        }else{
            title(g,"KINGDOM REPUTATION",x+29,y+134,GOLD);
            label(g,current.kingdom(),x+29,y+157,INK,282);
            label(g,"Renown "+current.score()+" | Notoriety "+current.notoriety(),x+29,y+177,INK,285);
            reputationBar(g,x+29,y+195,288,current.score(),current.notoriety());
            int next=nextTier(current.score());
            label(g,current.score()>=100?"At the current maximum; fame can still fade.":
                current.tier()+": "+(next-current.score())+" renown to next tier; feat gates apply",
                x+29,y+219,MUTED,290);
            label(g,"Kingdom relations: "+current.diplomacy()+" | "+relation(current.diplomacy()),x+29,y+243,INK,289);
            label(g,"Notoriety reflects crimes this kingdom knows.",x+29,y+267,INK,289);
            label(g,"Major feats: "+current.majorKinds()+" | Extraordinary: "+current.epicKinds(),x+29,y+287,INK,289);
            title(g,"TITLES (HOVER FOR EFFECTS)",x+349,y+134,GREEN);
            String[] titles=current.title().isBlank()?new String[]{"No established regional title yet"}:current.title().split(" • ");
            for(int t=0;t<Math.min(3,titles.length);t++)label(g,titles[t],x+350,y+157+t*12,GOLD,316);
            g.fill(x+350,y+194,x+667,y+195,EDGE);
            label(g,"Recent accomplishments (personal Chronicle)",x+350,y+202,MUTED,315);
            int i=0;
            for(var d:deeds()){
                if(i>=6)break;
                int yy=y+219+i*18;
                label(g,d.title(),x+350,yy,INK,250);
                if(!d.source().equals("Recorded title identity"))label(g,"D"+d.day(),x+622,yy,MUTED,42);i++;
            }
            if(i==0)wrapped(g,"No exceptional feats recorded yet. Noteworthy deeds and boss victories will appear here.",
                x+350,y+218,307,MUTED,6);
        }
        label(g,"Select a kingdom to inspect its renown, title, diplomacy and deed requirements.",
            x+23,y+338,MUTED,650);
        if(current!=null&&mx>=x+350&&mx<x+667&&my>=y+155&&my<y+191){
            int index=(my-y-155)/12;String[] details=current.titleDetails().split("\n\n");
            if(index<details.length&&!details[index].isBlank()){
                java.util.List<net.minecraft.util.FormattedCharSequence> lines=new java.util.ArrayList<>();
                for(String line:details[index].split("\n"))lines.addAll(font.split(Component.literal(line),280));
                g.renderTooltip(font,lines,mx,my);
            }
        }
    }
    private static String relation(int value){
        return value>=26?"Allied / admired":value<=-26?"Hostile / feared if legendary":"Neutral / respected";
    }
    private static int nextTier(int score){
        for(int threshold:new int[]{15,30,50,70,90,100})if(score<threshold)return threshold;
        return 100;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        if(button!=0||!snapshot.mode().equals("journal"))return false;
        int x=x(),y=y();
        if(section==Section.HOME){
            if(mx>=x+18&&mx<x+342&&my>=y+88&&my<y+325){navigate(Section.RUMORS);return true;}
            if(mx>=x+358&&mx<x+682&&my>=y+88&&my<y+325){navigate(Section.RENOWN);return true;}
        }else if(section==Section.RUMORS){
            if(mx>=x+24&&mx<x+326&&my>=y+LIST_Y-2&&my<y+LIST_Y+LIST_ROWS*LIST_STEP){
                int index=page*LIST_ROWS+(int)((my-(y+LIST_Y))/LIST_STEP);
                if(index<0)return false;
                switch(rumorStage){
                    case KINGDOMS -> {var list=regions();if(index>=list.size())return false;
                        chosenRegion=list.get(index);rumorStage=RumorStage.VILLAGES;}
                    case VILLAGES -> {var list=villages();if(index>=list.size())return false;
                        chosenVillage=list.get(index);rumorStage=RumorStage.TYPES;}
                    case TYPES -> {if(index>=TYPES.length)return false;
                        chosenType=TYPES[index];rumorStage=RumorStage.REPORTS;}
                    case REPORTS -> {var list=filtered();if(index>=list.size())return false;
                        selected=list.get(index);detailScroll=0;return true;}
                }
                page=0;selected=null;detailScroll=0;refresh();return true;
            }
        }else if(section==Section.RENOWN&&chosenRenown.isBlank()){
            // Overview region rows occupy the left panel beneath the overall meter.
            if(mx>=x+25&&mx<x+324&&my>=y+210&&my<y+320){
                int index=page*RENOWN_ROWS+(int)((my-(y+210))/22);
                if(index>=0&&index<snapshot.renownRegions().size()){
                    chosenRenown=snapshot.renownRegions().get(index).kingdom();page=0;refresh();return true;
                }
            }
            // The right-side comparison is also directly selectable.
            if(mx>=x+348&&mx<x+670&&my>=y+158&&my<y+309){
                int index=(int)((my-(y+158))/25);
                if(index>=0&&index<Math.min(6,snapshot.renownRegions().size())){
                    chosenRenown=snapshot.renownRegions().get(index).kingdom();page=0;refresh();return true;
                }
            }
        }
        return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(snapshot.mode().equals("village")){
            if(dy!=0)boardScroll=Math.max(0,Math.min(Math.max(0,boardLines.size()-23),
                boardScroll-(int)Math.signum(dy)*3));return true;
        }
        if(snapshot.mode().equals("journal")&&dy!=0){
            if(section==Section.RUMORS){
                if(rumorStage==RumorStage.REPORTS&&mx>x()+338){
                    int max=selected==null?0:Math.max(0,font.split(Component.literal(selected.detail()),312).size()-10);
                    detailScroll=Math.max(0,Math.min(max,detailScroll-(int)Math.signum(dy)*2));
                }else{
                    int count=rumorStage==RumorStage.KINGDOMS?regions().size():
                        rumorStage==RumorStage.VILLAGES?villages().size():
                        rumorStage==RumorStage.TYPES?TYPES.length:filtered().size();
                    page=Math.max(0,Math.min(Math.max(0,(count-1)/LIST_ROWS),page-(int)Math.signum(dy)));
                    selected=null;detailScroll=0;
                }return true;
            }
            if(section==Section.RENOWN&&chosenRenown.isBlank()){
                page=Math.max(0,Math.min(Math.max(0,(snapshot.renownRegions().size()-1)/RENOWN_ROWS),
                    page-(int)Math.signum(dy)));return true;
            }
        }
        return super.mouseScrolled(mx,my,dx,dy);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        renderBackground(g,mx,my,delta);renderBase(g);
        int x=x(),y=y();
        if(snapshot.mode().equals("village")){
            g.fill(x+17,y+62,x+683,y+339,EDGE);g.fill(x+18,y+63,x+682,y+338,PANEL);
            g.enableScissor(x+22,y+67,x+678,y+333);
            for(int i=boardScroll;i<Math.min(boardLines.size(),boardScroll+23);i++){
                BoardLine l=boardLines.get(i);
                LedgerUiStudioDraw.drawString(g,"ChronicleScreen:522:4",font,l.text(),x+30,y+72+(i-boardScroll)*12,l.color(),false);
            }
            g.disableScissor();
            label(g,snapshot.footer(),x+23,y+343,MUTED,640);
            label(g,"Scroll to read  |  "+(boardScroll+1)+"/"+Math.max(1,boardLines.size()-23),
                x+23,y+364,MUTED,480);
        }else if(snapshot.mode().equals("denied")){
            panel(g,x+20,y+85,660,241,0xFFE8D8C5);
            label(g,"ACCESS DENIED",x+40,y+128,0xFF9B443B,600);
            wrapped(g,snapshot.footer(),x+40,y+157,590,INK,10);
        }else{
            switch(section){
                case HOME->renderHome(g,mx,my);
                case RUMORS->renderRumors(g,mx,my);
                case RENOWN->renderRenown(g,mx,my);
            }
        }
        super.render(g,mx,my,delta);
    }
}



