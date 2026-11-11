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

/** Uses standard Minecraft widgets; all actions are validated on the server. */
public final class DiplomacyScreen extends Screen {
    private static DiplomacySnapshotPayload latest;
    private static Screen returnScreen;
    private DiplomacySnapshotPayload data;
    private EditBox input;
    private LedgerUi.SearchPicker colorPicker;
    private int page=0;
    private boolean relationsView=false;
    private boolean standingsView=false;
    private final List<Button> listButtons=new ArrayList<>();
    private static final String[] COLORS={"white","gray","dark_gray","black","red","dark_red","gold","yellow","green","dark_green","aqua","dark_aqua","blue","dark_blue","light_purple","dark_purple"};
    private DiplomacyScreen(DiplomacySnapshotPayload data){super(Component.literal("Kingdom Politics"));this.data=data;}
    public static void update(DiplomacySnapshotPayload payload){latest=payload;if(Minecraft.getInstance().screen instanceof DiplomacyScreen s){s.data=payload;s.rebuildWidgets();}}
    public static void open(){open(false);}
    public static void open(boolean relations){
        if(latest!=null){returnScreen=Minecraft.getInstance().screen;DiplomacyScreen next=new DiplomacyScreen(latest);next.relationsView=relations;Minecraft.getInstance().setScreen(next);}
    }
    static void resumeFromHeraldry(){
        if(latest!=null)Minecraft.getInstance().setScreen(new DiplomacyScreen(latest));
    }
    private void act(String name,String value){PacketDistributor.sendToServer(new DiplomacyActionPayload(name,value));}
    @Override protected void init(){
        int left=width/2-360;
        addRenderableWidget(LedgerUi.button(Component.literal("← Kingdom Ledger"),b->Minecraft.getInstance().setScreen(returnScreen)).bounds(left+12,49,170,24).build());
        addRenderableWidget(LedgerUi.button(Component.literal(standingsView?"← Politics":"World Standings"),b->{
            standingsView=!standingsView;page=0;clearWidgets();init();
        }).bounds(left+194,49,164,24).build());
        if(relationsView||standingsView){rebuildList();return;}
        input=new EditBox(font,left+28,110,296,20,Component.literal("Kingdom or player name"));
        input.setHint(Component.literal(data.myTeam().isEmpty()?"Kingdom name":"Player to invite / kick"));addRenderableWidget(input);
        addRenderableWidget(LedgerUi.button(Component.literal(data.myTeam().isEmpty()?"Create Kingdom":"Invite"),b->act(data.myTeam().isEmpty()?"create":"invite",input.getValue())).bounds(left+383,110,305,22).build());
        if(!data.myTeam().isEmpty()){
            addRenderableWidget(LedgerUi.button(Component.literal("Heraldry Studio: Web Ledger"),b->
                Minecraft.getInstance().player.displayClientMessage(
                    Component.literal("Open My Kingdom → Heraldry Studio in the Web Ledger."),false))
                .bounds(left+383,78,305,23).build());

            addRenderableWidget(LedgerUi.button(Component.literal(data.leader()?"Disband Kingdom":"Leave Kingdom"),b->act(data.leader()?"disband":"leave","")).bounds(left+383,142,305,22).build());
            addRenderableWidget(LedgerUi.button(Component.literal("Kingdom color: "+data.color()+" ▾"),b->{
                if(!data.leader())return;
                colorPicker=new LedgerUi.SearchPicker(font,width,height,"Kingdom banner color",
                    java.util.Arrays.asList(COLORS),data.color(),left+28,142,296,
                    choice->act("color",choice));
            }).bounds(left+28,142,296,22).build()).active=data.leader();
        }
        rebuildList();
    }
    private void rebuildList(){
        for(Button b:listButtons)removeWidget(b);listButtons.clear();
        int left=width/2-360, y=relationsView||standingsView?138:222;
        List<Row> rows=new ArrayList<>();
        if(!relationsView&&!standingsView) for(String invite:data.invites())rows.add(new Row("Invitation: "+invite,"Accept","accept",""));
        if(!relationsView&&!standingsView) for(String member:data.members())rows.add(new Row("Member: "+member,"Kick","kick",member));
        if(relationsView&&!standingsView) for(DiplomacySnapshotPayload.Kingdom k:data.kingdoms()){
            rows.add(new Row(k.name()+"  ["+k.relation()+"]", "Declare War","war",k.id()));
        }
        if(standingsView)for(StandingLine line:standingLines())rows.add(new Row(line.name(),"","",""));
        int max=Math.max(0,(rows.size()-1)/6);page=Math.min(page,max);
        for(int i=page*6;i<Math.min(rows.size(),page*6+6);i++){
            Row r=rows.get(i);int yy=y+(i%6)*29;
            if(standingsView)continue;
            if(relationsView){
                String[] labels={"War","Peace","Ally","Pact","End","Gift","Fund"};
                String[] actions={"war","peace","alliance","pact","end_treaty","tribute","fund"};
                int[] widths={39,42,41,40,40,41,44};
                int xx=left+381;
                for(int a=0;a<labels.length;a++){
                    final String action=actions[a],target=actions[a].equals("tribute")?r.value+":1":r.value;
                    Button option=addRenderableWidget(LedgerUi.button(Component.literal(labels[a]),b->act(action,target))
                        .bounds(xx,yy,widths[a],23).build());
                    option.active=data.leader();listButtons.add(option);xx+=widths[a]+3;
                }
            }else{
                Button b=addRenderableWidget(LedgerUi.button(Component.literal(r.button),button->act(r.action,r.value)).bounds(left+383,yy,303,23).build());
                if(r.action.equals("kick"))b.active=data.leader();listButtons.add(b);
            }
        }
        listButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("<"),b->{page=Math.max(0,page-1);rebuildList();}).bounds(left+580,height-48,52,24).build()));
        listButtons.add(addRenderableWidget(LedgerUi.button(Component.literal(">"),b->{page=Math.min(max,page+1);rebuildList();}).bounds(left+648,height-48,52,24).build()));
    }
    private record Row(String text,String button,String action,String value){}
    private record StandingLine(String name,String title){}
    private List<StandingLine> standingLines(){
        List<StandingLine> lines=new ArrayList<>();
        if(!data.myTeam().isBlank())for(String title:data.myStandings())lines.add(new StandingLine(data.displayName(),title));
        for(DiplomacySnapshotPayload.Kingdom k:data.kingdoms())for(String title:k.standings())
            lines.add(new StandingLine(k.name(),title));
        return lines;
    }
    private int rowCount(){return standingsView?standingLines().size():relationsView?data.kingdoms().size():data.members().size()+data.invites().size();}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        int left=width/2-360;
        LedgerUiTheme.submenu(g,font,left,10,720,height-18,
            standingsView?"WORLD STANDINGS":relationsView?"KINGDOM RELATIONS":"KINGDOM & COUNCIL", "Politics · Crown administration");
        LedgerUiLayout.BookSpread book=LedgerUiLayout.spread(left,10,720,height-18,84,44);
        LedgerUiLayout.Bounds lp=book.left(),rp=book.right();
        LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:identity",font,
            "Kingdom: "+(data.myTeam().isEmpty()?"None":data.displayName())+(data.leader()?" (Leader)":""),lp.x(),91,0xFF49321C,false);
        if(!relationsView&&!standingsView&&input!=null)LedgerUiTheme.drawFieldFrame(g,input.getX()-2,input.getY()-2,input.getWidth()+4,24,false);
        int heading=relationsView||standingsView?113:190;
        LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:records",font,
            standingsView?"KINGDOM":relationsView?"FOREIGN KINGDOMS":"MEMBERS & INVITATIONS",lp.x()+3,heading,0xFF49321C,false);
        LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:actions",font,
            standingsView?"DISTINCTIONS & LEADERBOARDS":relationsView?"DIPLOMATIC ORDERS":"ACTIONS",rp.x()+3,heading,0xFF49321C,false);
        LedgerUiTheme.rule(g,lp.x(),heading+13,lp.width());
        LedgerUiTheme.rule(g,rp.x(),heading+13,rp.width());
        List<String> rows=new ArrayList<>();
        if(!relationsView&&!standingsView) for(String invite:data.invites())rows.add("Invitation: "+invite);
        if(!relationsView&&!standingsView) for(String member:data.members())rows.add("Member: "+member);
        if(relationsView&&!standingsView) for(DiplomacySnapshotPayload.Kingdom k:data.kingdoms())rows.add(k.name()+" ["+k.relation()+"]");
        List<StandingLine> standingLines=standingsView?standingLines():List.of();
        if(standingsView)for(StandingLine entry:standingLines)rows.add(entry.name());
        int start=relationsView||standingsView?138:222;
        for(int i=page*6;i<Math.min(rows.size(),page*6+6);i++){
            int yy=start+(i%6)*29;
            LedgerUi.row(g,lp.x()+2,yy,lp.width()-4,26,i%2==1);
            LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:entry",font,
                LedgerUi.trim(font,rows.get(i),lp.width()-20),lp.x()+12,yy+8,0xFF49321C,false);
            if(standingsView)LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:standing",font,
                LedgerUi.trim(font,standingLines.get(i).title(),rp.width()-20),rp.x()+10,yy+8,0xFF49321C,false);
        }
        if(rows.isEmpty())LedgerUiStudioDraw.drawString(g,"DiplomacyScreen:empty",font,
            "No records available.",lp.x()+12,start+14,0xFF72572D,false);
        LedgerUiTheme.footer(g,lp.x(),height-52,rp.x()+rp.width()-lp.x(),
            "Page "+(page+1)+" / "+Math.max(1,(rows.size()+5)/6),font);
        super.render(g,mx,my,partial);
        if(colorPicker!=null)colorPicker.draw(g,mx,my,partial);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(colorPicker!=null){LedgerUi.SearchPicker clickedPopup=colorPicker;clickedPopup.click(mx,my,button);if(colorPicker==clickedPopup&&clickedPopup.isClosed())colorPicker=null;return true;}
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean keyPressed(int code,int scan,int modifiers){
        if(colorPicker!=null){LedgerUi.SearchPicker activePopup=colorPicker;activePopup.key(code,scan,modifiers);if(colorPicker==activePopup&&activePopup.isClosed())colorPicker=null;return true;}
        return super.keyPressed(code,scan,modifiers);
    }
    @Override public boolean charTyped(char c,int modifiers){
        if(colorPicker!=null)return colorPicker.character(c,modifiers);
        return super.charTyped(c,modifiers);
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){if(colorPicker!=null)return colorPicker.wheel(sy);if(sy!=0){page=Math.max(0,Math.min(Math.max(0,(rowCount()-1)/6),page-(int)Math.signum(sy)));rebuildList();return true;}return super.mouseScrolled(x,y,sx,sy);}
    @Override public boolean isPauseScreen(){return false;}
}
