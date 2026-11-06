package com.bannerclaim;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

final class LocalReputationScreen extends Screen {
    private final Screen previous;
    private LocalReputationPayload snapshot=new LocalReputationPayload("","Local reputation","Loading local records…",0,10000,0,0,0,false,List.of());
    private boolean waiting;private int scroll,rows;
    private LocalReputationScreen(Screen previous){super(Component.literal("Local reputation & pardons"));this.previous=previous;}
    static void open(Screen previous){var screen=new LocalReputationScreen(previous);Minecraft.getInstance().setScreen(screen);screen.request("open");}
    static void receive(LocalReputationPayload payload){if(Minecraft.getInstance().screen instanceof LocalReputationScreen screen){screen.snapshot=payload;screen.waiting=false;screen.clearWidgets();screen.init();}}
    private int w(){return Math.min(640,width-20);}private int h(){return Math.min(350,height-16);}private int x(){return (width-w())/2;}private int y(){return (height-h())/2;}
    private void request(String action){waiting=true;PacketDistributor.sendToServer(new LocalReputationActionPayload(action,snapshot.id(),snapshot.bribeCost()));clearWidgets();init();}
    @Override protected void init(){
        int x=x(),y=y(),w=w(),h=h();
        addRenderableWidget(LedgerUi.button(Component.literal("Deliver 64 wheat"),b->request("service")).bounds(x+12,y+h-54,(w-30)/2,20).build()).active=!waiting&&snapshot.canServe();
        addRenderableWidget(LedgerUi.button(Component.literal("Bribe official: "+snapshot.bribeCost()+" emeralds"),b->request("bribe")).bounds(x+18+(w-30)/2,y+h-54,(w-30)/2,20).build()).active=!waiting&&snapshot.required()>0;
        addRenderableWidget(LedgerUi.button(Component.literal("Intrigue"),b->onClose()).bounds(x+12,y+h-28,100,20).build());
        addRenderableWidget(LedgerUi.button(Component.literal(waiting?"Waiting…":"Refresh"),b->request("open")).bounds(x+w-112,y+h-28,100,20).build()).active=!waiting;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        int x=x(),y=y(),w=w(),h=h();g.fill(0,0,width,height,0x80000000);LedgerUiTheme.folio(g,x-2,y-2,w+4,h+4);
        LedgerUiStudioDraw.drawString(g,"LocalReputationScreen:chapter",font,"LOCAL REPUTATION & PARDONS",x+14,y+13,0xFF33251B,false);
        LedgerUiStudioDraw.drawString(g,"LocalReputationScreen:29:2",font,font.plainSubstrByWidth(snapshot.village(),w-28),x+14,y+29,0xFF72572D,false);
        List<String> text=new ArrayList<>();text.add(String.format(Locale.ROOT,"Village goodwill: %.2f | Goodwill gain rate: %.0f%%",snapshot.goodwill(),snapshot.rate()/100.0));
        text.add("Active titles:");if(snapshot.titles().isEmpty())text.add("No titles known to this representative.");else text.addAll(snapshot.titles());
        text.add("");text.add(snapshot.required()>0?"Service progress: "+snapshot.service()+" / "+snapshot.required()+" credits. Supply deliveries and village defense count; five credits per day maximum.":"No active criminal case. Supplies and village defense still earn goodwill; five service credits per day maximum.");
        text.add("Daily limits use 20 minutes of world time; sleeping does not reset them.");text.add("Service works even at a 0% goodwill gain rate. A pardon clears your active penalties here, not your history or reputation elsewhere.");
        text.add("Local criminal severity fades one rank per 180 days without that offense. Reoffending or new recognized infamy can revoke a pardon.");text.add("");text.add(snapshot.status());
        List<FormattedCharSequence> lines=new ArrayList<>();for(String line:text)lines.addAll(font.split(Component.literal(line.isEmpty()?" ":line),w-32));
        rows=Math.max(1,(h-116)/11);scroll=Math.max(0,Math.min(scroll,Math.max(0,lines.size()-rows)));
        g.enableScissor(x+10,y+48,x+w-10,y+h-63);for(int i=scroll;i<Math.min(lines.size(),scroll+rows);i++)LedgerUiStudioDraw.drawString(g,"LocalReputationScreen:37:3",font,lines.get(i),x+14,y+50+(i-scroll)*11,0xFF33251B,false);g.disableScissor();
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){scroll=Math.max(0,scroll-(int)Math.signum(dy)*3);return true;}
    @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
    @Override public boolean isPauseScreen(){return false;}
}


