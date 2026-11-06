package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Ledger Politics / Intrigue intelligence office: dispatch, assignments, private reports. */
public final class SpyScreen extends Screen {
    private static final int W=700,H=420,INK=0xFF302B28,MUTED=0xFF6C6458,EDGE=0xFF97866D;
    private static final int ROWS=5,DETAIL_LINES=13;
    private final Screen previous;
    private SpySnapshotPayload snapshot=new SpySnapshotPayload(0,"Contacting the intelligence office...",List.of(),List.of(),List.of(),"",List.of());
    private SpyRules.Topic topic=SpyRules.Topic.ECONOMY;
    private String target="",report="";
    private int reportPage,scroll,refreshTicks,sinceSnapshot;
    private boolean waiting;
    private List<FormattedCharSequence> detail=List.of();
    private SpyScreen(Screen previous){super(Component.literal("Spies & intelligence"));this.previous=previous;}
    static void open(Screen previous){
        SpyScreen screen=new SpyScreen(previous);Minecraft.getInstance().setScreen(screen);screen.request("open");
    }
    static void receive(SpySnapshotPayload payload){
        if(!(Minecraft.getInstance().screen instanceof SpyScreen screen))return;
        boolean same=screen.report.equals(payload.selected());
        screen.snapshot=payload;screen.waiting=false;screen.sinceSnapshot=0;
        screen.report=payload.selected();if(!same)screen.scroll=0;
        if(payload.targets().stream().noneMatch(t->t.id().equals(screen.target)))
            screen.target=payload.targets().isEmpty()?"":payload.targets().get(0).id();
        screen.reportPage=Math.min(screen.reportPage,Math.max(0,(payload.reports().size()-1)/ROWS));
        screen.rebuild();
    }
    private int x(){return width/2-W/2;}
    private int y(){return Math.max(4,(height-H)/2);}
    private void request(String action){
        PacketDistributor.sendToServer(new SpyActionPayload(action,target,topic.name(),report));
    }
    private void rebuild(){clearWidgets();init();}
    private SpySnapshotPayload.Target target(){
        return snapshot.targets().stream().filter(t->t.id().equals(target)).findFirst().orElse(null);
    }
    private void cycle(int direction){
        if(snapshot.targets().isEmpty())return;
        int index=0;for(int i=0;i<snapshot.targets().size();i++)if(snapshot.targets().get(i).id().equals(target))index=i;
        target=snapshot.targets().get(Math.floorMod(index+direction,snapshot.targets().size())).id();rebuild();
    }
    @Override protected void init(){
        int x=x(),y=y();
        addRenderableWidget(LedgerUi.button(Component.literal("Intrigue"),b->onClose()).bounds(x+574,y+17,108,20).build());
        addRenderableWidget(LedgerUi.button(Component.literal("<"),b->cycle(-1)).bounds(x+25,y+80,24,20).build()).active=!snapshot.targets().isEmpty();
        addRenderableWidget(LedgerUi.button(Component.literal(">"),b->cycle(1)).bounds(x+208,y+80,24,20).build()).active=!snapshot.targets().isEmpty();
        int i=0;for(var option:SpyRules.Topic.values()){
            final var selected=option;
            Button button=addRenderableWidget(LedgerUi.button(Component.literal(option.label+" — "+option.cost),b->{topic=selected;rebuild();})
                .bounds(x+25,y+128+i*24,207,21).tooltip(Tooltip.create(Component.literal(option.description+" Cost: "+option.cost+" emeralds. Return: "+option.seconds+" seconds."))).build());
            button.active=true;
            if(button instanceof LedgerUi.StyledButton themed)themed.selected(option==topic);
            i++;
        }
        var dispatch=addRenderableWidget(LedgerUi.button(Component.literal(waiting?"Dispatching...":"Send spy — "+topic.cost+" emeralds"),b->{waiting=true;request("hire");rebuild();})
            .bounds(x+25,y+345,207,24).build());
        dispatch.active=!waiting&&target()!=null&&snapshot.missions().size()<SpyRules.MAX_ACTIVE;
        addRenderableWidget(LedgerUi.button(Component.literal("<"),b->{reportPage=Math.max(0,reportPage-1);rebuild();}).bounds(x+270,y+351,30,20).build()).active=reportPage>0;
        addRenderableWidget(LedgerUi.button(Component.literal(">"),b->{reportPage++;rebuild();}).bounds(x+393,y+351,30,20).build()).active=(reportPage+1)*ROWS<snapshot.reports().size();
        var dossier=snapshot.reports().stream().filter(r->r.id().equals(snapshot.selected())).findFirst().orElse(null);
        if(dossier!=null&&dossier.topic().equals("POSITIONS")){
            var toggle=addRenderableWidget(LedgerUi.button(Component.literal("Minimap locations: "+(XaeroSpyWaypoints.enabled(dossier.id())?"ON":"OFF")),b->{
                XaeroSpyWaypoints.toggle(dossier.id(),dossier.observed(),snapshot.positions());rebuild();
            }).bounds(x+438,y+353,234,20).tooltip(Tooltip.create(Component.literal(
                "Show or hide this report's observed troop positions as temporary Xaero Minimap waypoints. These positions do not track moving troops."))).build());
            toggle.active=!snapshot.positions().isEmpty();
        }
        detail=new ArrayList<>();
        for(String line:snapshot.lines()){
            if(line.isEmpty())detail.add(FormattedCharSequence.forward("",net.minecraft.network.chat.Style.EMPTY));
            else detail.addAll(font.split(Component.literal(line),231));
            detail.add(FormattedCharSequence.forward("",net.minecraft.network.chat.Style.EMPTY));
        }
        scroll=Math.min(scroll,Math.max(0,detail.size()-DETAIL_LINES));
    }
    @Override public void tick(){
        sinceSnapshot++;if(++refreshTicks>=100){refreshTicks=0;request("refresh");}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
    private void label(GuiGraphics g,String text,int xx,int yy,int color,int width){
        LedgerUiStudioDraw.drawString(g,"SpyScreen:93:1",font,font.plainSubstrByWidth(text,width),xx,yy,color,false);
    }
    private void wrap(GuiGraphics g,String text,int xx,int yy,int width,int color,int max){
        var lines=font.split(Component.literal(text),width);
        for(int i=0;i<Math.min(lines.size(),max);i++)LedgerUiStudioDraw.drawString(g,"SpyScreen:97:2",font,lines.get(i),xx,yy+i*11,color,false);
    }
    private void panel(GuiGraphics g,int xx,int yy,int w,int h){
        LedgerUiTheme.section(g,xx,yy,w,h);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g,mx,my,dt);int x=x(),y=y();
        LedgerUiTheme.folio(g,x-2,y-2,W+4,H+4);
        label(g,"SPIES / PRIVATE KINGDOM INTELLIGENCE",x+24,y+22,INK,535);
        panel(g,x+18,y+55,222,323);panel(g,x+254,y+55,428,114);panel(g,x+254,y+178,428,200);
        label(g,"DISPATCH A SPY",x+25,y+64,0xFF315F78,205);
        var chosen=target();
        label(g,chosen==null?"No foreign kingdoms":chosen.name(),x+54,y+86,INK,150);
        label(g,chosen==null?"No foreign kingdoms registered.":chosen.kind(),x+25,y+108,MUTED,207);
        wrap(g,topic.description,x+25,y+304,207,INK,2);
        label(g,"Return: "+topic.seconds+"s  |  Fee paid once",x+25,y+332,MUTED,207);
        label(g,"ACTIVE ASSIGNMENTS  "+snapshot.missions().size()+" / "+SpyRules.MAX_ACTIVE,x+266,y+65,0xFF315F78,400);
        if(snapshot.missions().isEmpty())label(g,"No spies are currently on assignment.",x+266,y+89,MUTED,400);
        int row=0;for(var m:snapshot.missions()){
            var kind=SpyRules.Topic.parse(m.topic());long seconds=Math.max(0,(m.due()-snapshot.now()-sinceSnapshot+19)/20);
            label(g,m.name()+" — "+(kind==null?m.topic():kind.label),x+266,y+86+row*25,INK,315);
            label(g,seconds==0?"Returning...":"~"+seconds+"s",x+598,y+86+row*25,MUTED,75);row++;
        }
        label(g,"REPORT ARCHIVE",x+266,y+188,0xFF8E692B,158);
        label(g,"PRIVATE DOSSIER",x+437,y+188,0xFF8E692B,236);
        if(snapshot.reports().isEmpty())wrap(g,"Completed reports appear here. The latest 24 are retained.",x+266,y+213,157,MUTED,5);
        for(int i=0;i<ROWS;i++){
            int index=reportPage*ROWS+i;if(index>=snapshot.reports().size())break;
            var r=snapshot.reports().get(index);int yy=y+211+i*27;
            g.fill(x+265,yy-2,x+425,yy+23,r.id().equals(report)?0xFFDED0AD:0xFFECE4D3);
            var kind=SpyRules.Topic.parse(r.topic());
            label(g,r.name(),x+270,yy,INK,148);label(g,kind==null?r.topic():kind.label,x+270,yy+11,MUTED,148);
        }
        label(g,"Page "+(reportPage+1)+" / "+Math.max(1,(snapshot.reports().size()+ROWS-1)/ROWS),x+307,y+358,MUTED,80);
        g.enableScissor(x+435,y+209,x+675,y+354);
        if(detail.isEmpty())wrap(g,"Select a completed report to read its findings.",x+438,y+214,231,MUTED,5);
        for(int i=scroll;i<Math.min(detail.size(),scroll+DETAIL_LINES);i++)LedgerUiStudioDraw.drawString(g,"SpyScreen:136:3",font,detail.get(i),x+438,y+211+(i-scroll)*11,INK,false);
        g.disableScissor();
        if(snapshot.reports().stream().noneMatch(r->r.id().equals(snapshot.selected())&&r.topic().equals("POSITIONS")))
            label(g,"Scroll dossier to read  "+(detail.isEmpty()?0:scroll+1)+" / "+detail.size(),x+438,y+360,MUTED,233);
        wrap(g,snapshot.status(),x+22,y+388,654,MUTED,2);
        super.render(g,mx,my,dt);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(super.mouseClicked(mx,my,button))return true;
        if(button==0&&mx>=x()+265&&mx<x()+425&&my>=y()+209&&my<y()+346){
            int row=(int)(my-y()-209)/27,index=reportPage*ROWS+row;
            if(index>=0&&index<snapshot.reports().size()){
                report=snapshot.reports().get(index).id();scroll=0;request("read");return true;
            }
        }return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(mx>=x()+435&&mx<x()+680&&my>=y()+205&&my<y()+375){
            scroll=Math.max(0,Math.min(Math.max(0,detail.size()-DETAIL_LINES),scroll-(int)Math.signum(dy)*3));return true;
        }return super.mouseScrolled(mx,my,dx,dy);
    }
}
