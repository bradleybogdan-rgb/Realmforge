package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Read-only, server-calculated combat information. No text shadows. */
public final class PatrolInfoScreen extends Screen {
    private final Screen previous;
    private int page=0;
    private final PatrolSnapshot.Entry patrol;
    public PatrolInfoScreen(Screen previous,PatrolSnapshot.Entry patrol) {
        super(Component.literal("Regiment Profile"));this.previous=previous;this.patrol=patrol;
    }
    @Override protected void init() {
        int panelWidth=Math.min(720,width-24),left=(width-panelWidth)/2;
        int gap=8,buttonWidth=(panelWidth-40-2*gap)/3;
        addRenderableWidget(LedgerUi.button(Component.literal("Previous"),b->{page=Math.max(0,page-1);})
            .bounds(left+20,height-56,buttonWidth,28).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Back"),b->Minecraft.getInstance().setScreen(previous))
            .bounds(left+20+buttonWidth+gap,height-56,buttonWidth,28).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Next"),b->{page++;})
            .bounds(left+20+2*(buttonWidth+gap),height-56,buttonWidth,28).build());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        renderBackground(g,mx,my,dt);
        int panelWidth=Math.min(720,width-24),left=(width-panelWidth)/2,top=10;
        LedgerUiTheme.folio(g,left,top,panelWidth,height-18);

        LedgerUiStudioDraw.drawString(g,"PatrolInfoScreen:34:2",font,font.plainSubstrByWidth(patrol.name()+" | "+patrol.role(),panelWidth-40),left+20,top+54,0xFF49321C,false);
        g.fill(left+20,top+77,left+panelWidth-20,top+78,0xFF9D845D);
        String[] lines=patrol.combatInfo().split("\\|");
        java.util.List<net.minecraft.util.FormattedCharSequence> wrapped=new java.util.ArrayList<>();
        for(String line:lines)wrapped.addAll(font.split(Component.literal(line),panelWidth-56));
        int perPage=Math.max(1,(height-180)/12);
        int maxPage=Math.max(0,(wrapped.size()-1)/perPage);
        page=Math.min(page,maxPage);
        String pageLabel="Page "+(page+1)+" / "+(maxPage+1);
        LedgerUiStudioDraw.drawString(g,"PatrolInfoScreen:43:3",font,pageLabel,left+panelWidth-20-font.width(pageLabel),top+31,0xFF49321C,false);
        int y=top+93;
        for(int i=page*perPage;i<Math.min(wrapped.size(),(page+1)*perPage);i++) {
            LedgerUiStudioDraw.drawString(g,"PatrolInfoScreen:46:4",font,wrapped.get(i),left+28,y,0xFF49321C,false);
            y+=12;
        }
        super.render(g,mx,my,dt);
    }
    @Override public boolean isPauseScreen(){return false;}
}
