package com.bannerclaim;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Three-tab intelligence dashboard. Every text draw disables Minecraft's shadow. */
public final class AdminScreen extends Screen {
    private AdminSnapshotPayload snapshot;
    private int selected=0,scroll=0,objectiveScroll=0,holding=0;
    private boolean confirmQuickstart=false;
    private String section="Kingdoms",intelTab="Military";
    private EditBox argument;
    private String inputText="";
    private String simCycles="30";
    private int historyTop=0,historyBottom=0;
    private int objectiveTop=0,objectiveBottom=0;
    private int intelligenceX=0,intelligenceWidth=0,historyX=0,historyWidth=0;


    private AdminScreen(AdminSnapshotPayload data){super(Component.literal("Realmforge Administration"));snapshot=data;}
    public static void receive(AdminSnapshotPayload data){
        Minecraft mc=Minecraft.getInstance();
        if(mc.screen instanceof AdminScreen screen){
            screen.snapshot=data;
            screen.selected=Math.min(screen.selected,Math.max(0,data.kingdoms().size()-1));
        }else mc.setScreen(new AdminScreen(data));
    }
    private void command(String action){
        if(argument!=null)inputText=argument.getValue();
        PacketDistributor.sendToServer(new AdminActionPayload("cmd:"+action,current()==null?"":current().name(),0,inputText));
    }
    private void send(String action,String kingdom,int index){PacketDistributor.sendToServer(new AdminActionPayload(action,kingdom,index,""));}
    private void sendSelected(String action,int index){var k=current();if(k!=null)send(action,k.name(),index);}
    @Override protected void init(){rebuildWidgets();}
    @Override protected void rebuildWidgets(){
        if(argument!=null)inputText=argument.getValue();argument=null;clearWidgets();
        int left=width/2-345;
        int x=left;
        for(String tab:new String[]{"Kingdoms","Claims","Warfare","Settings"}){
            final String t=tab;
            Button tabButton=addRenderableWidget(LedgerUi.button(Component.literal(tab),b->{section=t;scroll=0;objectiveScroll=0;confirmQuickstart=false;rebuildWidgets();})
                .bounds(x,24,160,20).build());
            if(tabButton instanceof LedgerUi.StyledButton themed)themed.selected(section.equals(t));
            x+=170;
        }
        if(section.equals("Kingdoms")){
            int i=0;
            for(var k:snapshot.kingdoms()){
                final int idx=i++;int bx=left+(idx%4)*170,by=52+(idx/4)*22;
                if(by>height/3+12)break;
                Button entry=addRenderableWidget(LedgerUi.button(Component.literal(k.name()),b->{selected=idx;holding=0;scroll=0;objectiveScroll=0;rebuildWidgets();})
                    .bounds(bx,by,160,20).build());
                if(entry instanceof LedgerUi.StyledButton themed)themed.selected(selected==idx);
            }
            int kingdomRows=(Math.min(8,snapshot.kingdoms().size())+3)/4;
            int tabY=56+kingdomRows*22+3;
            for(int t=0;t<4;t++){
                final String label=new String[]{"Economy","Military","Politics","Identity"}[t];
                Button view=addRenderableWidget(LedgerUi.button(Component.literal(label),b->{intelTab=label;scroll=0;objectiveScroll=0;rebuildWidgets();})
                    .bounds(left+t*170,tabY,160,20).build());
                if(view instanceof LedgerUi.StyledButton themed)themed.selected(label.equals(intelTab));
            }
            int quickY=height-99;
            addRenderableWidget(LedgerUi.button(Component.literal(confirmQuickstart?"CONFIRM Quickstart (8)":"Quickstart: 8 Kingdoms"),b->{
                if(!confirmQuickstart){confirmQuickstart=true;rebuildWidgets();}
                else{confirmQuickstart=false;send("quickstart","",0);}
            }).bounds(left+510,quickY,160,20).build());
            var k=current();if(k!=null){
                int by=height-51;
                addRenderableWidget(LedgerUi.button(Component.literal("Advance World Cycle"),b->sendSelected("force_cycle",0))
                    .bounds(left,by,160,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal(k.ai()?"Pause AI":"Resume AI"),b->sendSelected("toggle_ai",0))
                    .bounds(left+170,by,160,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal("Refresh"),b->sendSelected("refresh",0))
                    .bounds(left+340,by,160,20).build());
                if(intelTab.equals("Identity")){
                    addRenderableWidget(LedgerUi.button(Component.literal("Next Primary Type"),b->sendSelected("cycle_primary",0))
                        .bounds(left,by-24,160,20).build());
                    addRenderableWidget(LedgerUi.button(Component.literal("Next Secondary Type"),b->sendSelected("cycle_secondary",0))
                        .bounds(left+170,by-24,160,20).build());
                    addRenderableWidget(LedgerUi.button(Component.literal("Next Personality"),b->sendSelected("cycle_personality",0))
                        .bounds(left+340,by-24,160,20).build());
                    addRenderableWidget(LedgerUi.button(Component.literal("Faction Workshop"),b->FactionLedgerWorkshopScreen.open(this))
                        .tone(LedgerUi.Tone.PRIMARY).bounds(left+510,by-24,160,20).build());
                }else{
                addRenderableWidget(LedgerUi.button(Component.literal("Upgrade Holding Tier"),b->sendSelected("upgrade_holding",holding))
                    .bounds(left,by-48,160,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal("Upgrade Garrison"),b->sendSelected("upgrade_garrison",holding))
                    .bounds(left,by-24,160,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal("Previous Holding"),b->{holding=Math.max(0,holding-1);rebuildWidgets();})
                    .bounds(left+170,by-24,160,20).build());
                addRenderableWidget(LedgerUi.button(Component.literal("Next Holding"),b->{
                    var chosen=current();if(chosen!=null)holding=Math.min(Math.max(0,chosen.garrisons().size()-1),holding+1);
                    rebuildWidgets();}).bounds(left+340,by-24,160,20).build());
                }
            }
        }else if(section.equals("Claims")||section.equals("Warfare")){
            argument=new EditBox(font,left+8,80,330,20,Component.literal("Command argument"));
            argument.setMaxLength(128);argument.setValue(inputText);
            argument.setHint(Component.literal(section.equals("Claims")?"Claim name / player / POI name":"Target kingdom / territory / amount"));
            addRenderableWidget(argument);
            String[] actions=section.equals("Claims")?
                new String[]{"Teleport to claim","End siege","Reset claim cooldown","Reset player cooldown","Test mode fast","Test mode normal","Test mode off","POI outputs"}:
                new String[]{"Kingdom info","Kingdom debug","Expand outpost","List patrols","Deploy patrol","Recall patrol","Destroy patrol","Add 100 emeralds","Remove 100 emeralds","Set growth 30","AI on","AI off","Skirmishes on","Skirmishes off"};
            for(int i=0;i<actions.length;i++){
                final String label=actions[i];int bx=left+8+(i%3)*225,by=115+(i/3)*27;
                addRenderableWidget(LedgerUi.button(Component.literal(label),b->command(label)).bounds(bx,by,215,22).build());
            }
        }else if(section.equals("Settings")){
            addRenderableWidget(LedgerUi.button(Component.literal(snapshot.simulationEnabled()?"Pause NPC simulation":"Resume NPC simulation"),
                b->send("simulation","",0)).bounds(left,65,230,22).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Refresh"),b->send("refresh","",0))
                .bounds(left+240,65,160,22).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Recording Level"),b->send("debug_audit_mode","",0))
                .bounds(left+535,137,130,20).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Start Tracking"),b->send("debug_record_start","",0))
                .bounds(left,98,160,22).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Stop Tracking"),b->send("debug_record_stop","",0))
                .bounds(left+170,98,160,22).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Dump Log"),b->send("debug_dump","",0))
                .bounds(left+340,98,160,22).build());
            EditBox simInput=new EditBox(font,left,137,115,20,Component.literal("Cycles"));
            simInput.setMaxLength(7);
            simInput.setValue(simCycles);
            simInput.setResponder(value->simCycles=value);
            addRenderableWidget(simInput);
            addRenderableWidget(LedgerUi.button(Component.literal("Fast-forward cycles"),b->
                PacketDistributor.sendToServer(new AdminActionPayload("debug_sim_start","",0,simCycles)))
                .bounds(left+125,137,190,20).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Cancel"),b->send("debug_sim_cancel","",0))
                .bounds(left+325,137,100,20).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Status"),b->send("debug_sim_status","",0))
                .bounds(left+435,137,90,20).build());
        }
        addRenderableWidget(LedgerUi.button(Component.literal("Close"),b->onClose()).bounds(left+510,height-51,160,20).build());
    }
    private AdminSnapshotPayload.KingdomView current(){
        return snapshot.kingdoms().isEmpty()?null:snapshot.kingdoms().get(Math.min(selected,snapshot.kingdoms().size()-1));
    }
    private List<String> objectives(AdminSnapshotPayload.KingdomView k){
        return switch(intelTab){case "Economy"->k.economyObjectives();case "Politics"->k.politicsObjectives();case "Identity"->k.identityDetails();default->k.militaryObjectives();};
    }
    private List<String> events(AdminSnapshotPayload.KingdomView k){
        return switch(intelTab){case "Economy"->k.economyHistory();case "Politics"->k.politicsHistory();case "Identity"->k.identityEffects();default->k.militaryHistory();};
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(section.equals("Kingdoms")&&mx>=intelligenceX&&mx<intelligenceX+intelligenceWidth
            &&my>=objectiveTop&&my<=objectiveBottom){
            int visible=Math.max(1,objectiveBottom-objectiveTop);
            objectiveScroll=Math.max(0,Math.min(Math.max(0,objectiveContentHeight-visible),
                objectiveScroll-(int)Math.signum(dy)*37));
            return true;
        }
        if(section.equals("Kingdoms")&&mx>=historyX&&mx<historyX+historyWidth
            &&my>=historyTop&&my<=historyBottom){
            int visible=Math.max(1,historyBottom-historyTop);
            scroll=Math.max(0,Math.min(Math.max(0,historyContentHeight-visible),scroll-(int)Math.signum(dy)*37));
            return true;
        }
        return super.mouseScrolled(mx,my,dx,dy);
    }
    private static final int PANEL_BG=0xFF242A2C;
    private static final int CARD_BG=0xFF303637;
    private static final int TEXT=0xFFE7E8E2;
    private static final int MUTED=0xFFB9C0BD;
    private static final int INFO=0xFF75C6D9;
    private static final int GOOD=0xFF87D6A6;
    private static final int WARN=0xFFFFC477;
    private static final int DANGER=0xFFFF8F89;
    private static final int BORDER=0xFF555D5D;
    private int objectiveContentHeight=0,historyContentHeight=0;

    private void line(GuiGraphics g,String text,int x,int y,int color,int maxWidth){
        LedgerUiStudioDraw.drawString(g,"AdminScreen:178:1",font,font.plainSubstrByWidth(text,Math.max(1,maxWidth)),x,y,color,false);
    }
    private List<net.minecraft.util.FormattedCharSequence> wrapText(String message,int maxWidth){
        return font.split(Component.literal(message),Math.max(1,maxWidth));
    }
    private int toneColor(String tone){
        return switch(tone){
            case "danger" -> DANGER;
            case "warning" -> WARN;
            case "good" -> GOOD;
            case "info", "personality" -> INFO;
            case "primary" -> 0xFFF4D28A;
            case "secondary" -> 0xFFC8B0F1;
            default -> 0xFFD2D6D0;
        };
    }
    private int tabColor(){
        return switch(intelTab){
            case "Economy" -> GOOD;
            case "Politics" -> 0xFFC8B0F1;
            case "Identity" -> 0xFFF4D28A;
            default -> INFO;
        };
    }
    private void framed(GuiGraphics g,int x,int y,int w,int h,int background,int edge){
        if(w<2||h<2)return;
        g.fill(x,y,x+w,y+h,edge);
        g.fill(x+1,y+1,x+w-1,y+h-1,background);
    }
    private void metric(GuiGraphics g,int x,int y,int w,String title,String value,int accent){
        framed(g,x,y,w,33,0xFF313638,BORDER);
        g.fill(x+1,y+1,x+4,y+32,accent);
        line(g,title.toUpperCase(Locale.ROOT),x+9,y+5,MUTED,w-16);
        line(g,value,x+9,y+17,TEXT,w-16);
    }
    private static String signedDelta(int value){
        return value>0?"+"+value:value<0?String.valueOf(value):"+/-0";
    }
    private void metricTrend(GuiGraphics g,int x,int y,int w,String title,String value,int accent,
            boolean known,int change,boolean increasingIsGood){
        framed(g,x,y,w,45,0xFF313638,BORDER);
        g.fill(x+1,y+1,x+4,y+44,accent);
        line(g,title.toUpperCase(Locale.ROOT),x+9,y+4,MUTED,w-16);
        line(g,value,x+9,y+16,TEXT,w-16);
        int trendColor=change==0?MUTED:(change>0)==increasingIsGood?GOOD:DANGER;
        line(g,known?"Last cycle: "+signedDelta(change):"Last cycle: n/a",x+9,y+30,
            known?trendColor:MUTED,w-16);
    }
    private static String identityValue(List<String> summary,String key){
        for(String line:summary)if(line.regionMatches(true,0,key+":",0,key.length()+1))
            return line.substring(key.length()+1).trim();
        return "Unassigned";
    }
    private int drawRelations(GuiGraphics g,List<AdminSnapshotPayload.RelationView> relations,int x,int y,int w){
        if(relations.isEmpty())return y;
        int columns=4,rows=(relations.size()+columns-1)/columns;
        int height=22+rows*36+5;
        framed(g,x,y,w,height,PANEL_BG,BORDER);
        line(g,"DIPLOMATIC RELATIONS   /   CHANGE SINCE LAST CYCLE",x+11,y+7,0xFFC8B0F1,w-20);
        int cellWidth=(w-16-(columns-1)*6)/columns;
        for(int i=0;i<relations.size();i++){
            var r=relations.get(i);
            int cx=x+8+(i%columns)*(cellWidth+6),cy=y+22+(i/columns)*36;
            framed(g,cx,cy,cellWidth,32,CARD_BG,0xFF4A5254);
            int nameColor=NpcKingdomColors.color(r.name());
            line(g,r.name(),cx+7,cy+4,nameColor,cellWidth-14);
            String score=(r.score()>0?"+":"")+r.score();
            int scoreColor=r.score()<=-26?DANGER:r.score()>=26?GOOD:TEXT;
            line(g,score,cx+7,cy+18,scoreColor,cellWidth-14);
            if(r.recentDelta()!=0){
                String delta="("+(r.recentDelta()>0?"+":"")+r.recentDelta()+")";
                int deltaColor=r.recentDelta()>0?GOOD:DANGER;
                line(g,delta,cx+cellWidth-7-font.width(delta),cy+18,deltaColor,cellWidth-16);
            }
        }
        return y+height+8;
    }
    private void scrollBar(GuiGraphics g,int x,int top,int bottom,int content,int offset,int accent){
        int viewport=bottom-top;
        if(content<=viewport||viewport<=0)return;
        int thumb=Math.max(16,viewport*viewport/content);
        int travel=Math.max(0,viewport-thumb);
        int pos=offset*travel/Math.max(1,content-viewport);
        g.fill(x,top,x+3,bottom,0xFF42494B);
        g.fill(x,top+pos,x+3,Math.min(bottom,top+pos+thumb),accent);
    }
    private int drawInsight(GuiGraphics g,AdminIntelFormatting.Insight insight,int x,int y,int w){
        int accent=toneColor(insight.tone());
        List<net.minecraft.util.FormattedCharSequence> wrapped=wrapText(insight.detail(),w-25);
        int lines=wrapped.size();
        int h=insight.progress()?38+lines*11:22+lines*11;
        framed(g,x,y,w,h,CARD_BG,0xFF434C4C);
        g.fill(x+1,y+1,x+4,y+h-1,accent);
        line(g,insight.title(),x+10,y+6,accent,insight.progress()?w-97:w-18);
        if(insight.progress()){
            String number=insight.value()+" / "+insight.target();
            line(g,number,x+w-8-font.width(number),y+6,TEXT,84);
            int bx=x+10,by=y+19,bw=w-20;
            g.fill(bx,by,bx+bw,by+6,0xFF171C1D);
            int fill=(int)Math.round(bw*insight.fraction());
            if(fill>0)g.fill(bx,by,bx+fill,by+6,accent);
            for(int i=0;i<lines;i++)
                LedgerUiStudioDraw.drawString(g,"AdminScreen:280:2",font,wrapped.get(i),x+10,y+30+i*11,MUTED,false);
        }else{
            for(int i=0;i<lines;i++)
                LedgerUiStudioDraw.drawString(g,"AdminScreen:283:3",font,wrapped.get(i),x+10,y+18+i*11,TEXT,false);
        }
        return h;
    }
    private void drawIntelligence(GuiGraphics g,List<String> raw,int x,int y,int w,int bottom){
        int accent=tabColor();
        framed(g,x,y,w,bottom-y,PANEL_BG,BORDER);
        g.fill(x+1,y+1,x+w-1,y+3,accent);
        line(g,intelTab.equals("Identity")?"IDENTITY PROFILES & DECISIONS":"LIVE KINGDOM INTELLIGENCE",x+11,y+10,accent,w-24);
        int bodyTop=y+28,bodyBottom=bottom-7,viewport=Math.max(1,bodyBottom-bodyTop);
        objectiveTop=bodyTop;objectiveBottom=bodyBottom;
        LinkedHashMap<String,List<AdminIntelFormatting.Insight>> groups=new LinkedHashMap<>();
        for(var insight:AdminIntelFormatting.parseAll(intelTab,raw))
            groups.computeIfAbsent(insight.group(),key->new ArrayList<>()).add(insight);
        objectiveScroll=Math.min(objectiveScroll,Math.max(0,objectiveContentHeight-viewport));
        g.enableScissor(x+3,bodyTop,x+w-5,bodyBottom);
        int cursor=bodyTop+4-objectiveScroll;
        for(var group:groups.entrySet()){
            if(cursor+14>=bodyTop&&cursor<=bodyBottom){
                g.fill(x+8,cursor+2,x+w-13,cursor+3,0xFF444F50);
                line(g,group.getKey(),x+11,cursor+6,MUTED,w-28);
            }
            cursor+=23;
            for(var item:group.getValue()){
                int h=drawInsightHeight(item,w-21);
                if(cursor+h>=bodyTop&&cursor<=bodyBottom)
                    drawInsight(g,item,x+9,cursor,w-21);
                cursor+=h+7;
            }
            cursor+=7;
        }
        if(groups.isEmpty())line(g,"No current intelligence available.",x+12,bodyTop+6,MUTED,w-30);
        g.disableScissor();
        objectiveContentHeight=Math.max(0,cursor+objectiveScroll-bodyTop+4);
        objectiveScroll=Math.min(objectiveScroll,Math.max(0,objectiveContentHeight-viewport));
        scrollBar(g,x+w-7,bodyTop,bodyBottom,objectiveContentHeight,objectiveScroll,accent);
    }
    private int drawInsightHeight(AdminIntelFormatting.Insight item,int w){
        int lines=wrapText(item.detail(),w-25).size();
        return item.progress()?38+lines*11:22+lines*11;
    }
    private void drawHistory(GuiGraphics g,List<String> history,int x,int y,int w,int bottom){
        framed(g,x,y,w,bottom-y,PANEL_BG,BORDER);
        line(g,intelTab.equals("Identity")?"ACTIVE MECHANICS":"DECISIONS & HISTORY",x+9,y+10,tabColor(),w-18);
        int bodyTop=y+28,bodyBottom=bottom-7,viewport=Math.max(1,bodyBottom-bodyTop);
        historyTop=bodyTop;historyBottom=bodyBottom;
        scroll=Math.min(scroll,Math.max(0,historyContentHeight-viewport));
        g.enableScissor(x+3,bodyTop,x+w-5,bodyBottom);
        int cursor=bodyTop+5-scroll;
        for(int i=0;i<history.size();i++){
            String event=history.get(intelTab.equals("Identity")?i:history.size()-1-i);
            List<net.minecraft.util.FormattedCharSequence> wrapped=wrapText(event,w-25);
            int h=13+wrapped.size()*11;
            int color=event.contains("War began")||event.contains("ALERT")||event.contains("Insolvent")
                ||event.contains("LOST")?DANGER:event.contains("PEACE")||event.contains("Captured")?GOOD:MUTED;
            if(cursor+h>=bodyTop&&cursor<=bodyBottom){
                framed(g,x+6,cursor,w-17,h,0xFF303536,0xFF444C4D);
                g.fill(x+7,cursor+1,x+9,cursor+h-1,color);
                for(int j=0;j<wrapped.size();j++)
                    LedgerUiStudioDraw.drawString(g,"AdminScreen:342:4",font,wrapped.get(j),x+14,cursor+7+j*11,TEXT,false);
            }
            cursor+=h+6;
        }
        if(history.isEmpty())line(g,intelTab.equals("Identity")?
            "No additional numeric effects.":"No events recorded yet.",x+12,bodyTop+6,MUTED,w-20);
        g.disableScissor();
        historyContentHeight=Math.max(0,cursor+scroll-bodyTop+4);
        scroll=Math.min(scroll,Math.max(0,historyContentHeight-viewport));
        scrollBar(g,x+w-7,bodyTop,bodyBottom,historyContentHeight,scroll,tabColor());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g,mx,my,dt);
        int left=width/2-350,top=12;
        LedgerUiTheme.instrumentFrame(g,left,top,700,height-22);
        line(g,"REALMFORGE  /  ADMINISTRATIVE INTELLIGENCE",left+10,top+5,0xFFF5E0AF,680);
        if(section.equals("Kingdoms")){
            var k=current();
            if(k==null)line(g,"No NPC kingdoms exist yet.",left+15,110,TEXT,660);
            else{
                int kingdomRows=(Math.min(8,snapshot.kingdoms().size())+3)/4;
                int y=56+kingdomRows*22+29;
                line(g,k.name().toUpperCase(Locale.ROOT),left+12,y,NpcKingdomColors.color(k.name()),220);
                line(g,"/  "+intelTab.toUpperCase(Locale.ROOT),left+235,y,0xFFF5E0AF,295);
                line(g,k.ai()?"AI ACTIVE":"AI PAUSED",left+590,y,k.ai()?GOOD:DANGER,96);
                y+=17;
                if(intelTab.equals("Economy")){
                    var t=k.trends();
                    metricTrend(g,left+11,y,131,"Treasury",k.treasury()+" emeralds",GOOD,t.available(),t.treasury(),true);
                    metricTrend(g,left+148,y,131,"Growth",String.valueOf(k.growth()),INFO,t.available(),t.growth(),true);
                    metricTrend(g,left+285,y,131,"Holding income","+"+k.income()+" / 30m",GOOD,t.available(),t.income(),true);
                    metricTrend(g,left+422,y,131,"Upkeep","-"+k.upkeep()+" / 30m",WARN,t.available(),t.upkeep(),false);
                    metricTrend(g,left+559,y,131,"Net cash flow",(k.netIncome()>0?"+":"")+k.netIncome()+" / 30m",
                        k.netIncome()<0?DANGER:k.netIncome()==0?WARN:GOOD,t.available(),t.net(),true);
                    y+=53;
                }else if(intelTab.equals("Identity")){
                    List<String> summary=k.identitySummary();
                    metric(g,left+11,y,164,"Visual culture",identityValue(summary,"Visual culture"),0xFFF4D28A);
                    metric(g,left+181,y,164,"Personality",identityValue(summary,"Personality"),INFO);
                    metric(g,left+351,y,164,"Primary type",identityValue(summary,"Primary type"),0xFFF4D28A);
                    metric(g,left+521,y,168,"Secondary type",identityValue(summary,"Secondary type"),0xFFC8B0F1);
                    y+=41;
                }else if(intelTab.equals("Military")){
                    var t=k.trends();
                    metricTrend(g,left+11,y,220,"Regiments",k.companies()+" / "+k.cap(),INFO,t.available(),t.companies(),true);
                    metricTrend(g,left+238,y,220,"Garrison soldiers",String.valueOf(k.garrison()),GOOD,t.available(),t.garrison(),true);
                    metricTrend(g,left+465,y,224,"Holdings",String.valueOf(k.holdings()),0xFFF4D28A,t.available(),t.holdings(),true);
                    y+=53;
                }
                if(intelTab.equals("Politics"))y=drawRelations(g,k.relations(),left+10,y,680);
                int panelBottom=Math.max(y+75,height-145);
                intelligenceX=left+10;
                intelligenceWidth=intelTab.equals("Identity")?475:445;
                historyX=intelligenceX+intelligenceWidth+9;
                historyWidth=left+690-historyX;
                drawIntelligence(g,objectives(k),intelligenceX,y,intelligenceWidth,panelBottom);
                drawHistory(g,events(k),historyX,y,historyWidth,panelBottom);
                if(!intelTab.equals("Identity")&&!k.garrisons().isEmpty()){
                    holding=Math.max(0,Math.min(holding,k.garrisons().size()-1));
                    line(g,"SELECTED HOLDING: "+k.garrisons().get(holding),left+13,height-132,GOOD,673);
                }
            }
        }else if(section.equals("Claims"))line(g,"Claim controls: enter a name for actions that require one.",left+15,65,TEXT,660);
        else if(section.equals("Warfare"))line(g,"Kingdom controls use the selected kingdom; territory index defaults to 0.",left+15,65,TEXT,660);
        else line(g,"Server-wide NPC simulation toggle and refresh.",left+15,110,TEXT,660);
        super.render(g,mx,my,dt);
    }
    @Override public void onClose(){send("close","",0);super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
