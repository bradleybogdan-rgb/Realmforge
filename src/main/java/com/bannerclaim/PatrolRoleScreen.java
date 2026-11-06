package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Company specialization menu. All purchases are validated on the server. */
public final class PatrolRoleScreen extends Screen {
    private static final String[] ROLES = {"Line","Stealth","Scout","Strike","Artillery","Sentinel","Raider","Support","Ranger"};
    private static final String[][] DETAILS = {
        {"COMBAT", "1d20; no role modifier", "VISION", "15 chunks", "MOVEMENT", "All four orders", "REQUIREMENTS", "None"},
        {"COMBAT", "1d10", "VISION", "15 chunks", "CONCEALMENT", "Detected within 5; engaged within 4 chunks", "MOVEMENT", "All four orders"},
        {"COMBAT", "1d20 -5", "VISION", "20 chunks", "SPECIALTY", "Long-range enemy spotting", "MOVEMENT", "All four orders"},
        {"COMBAT", "1d20 +4", "VISION", "10 chunks", "SPECIALTY", "Direct combat advantage", "MOVEMENT", "All four orders"},
        {"COMBAT", "1d20 -4", "VISION", "7.5 chunks", "ENGAGEMENT", "16 chunks; stays virtual beyond 8", "REQUIRES", "3 HYW siege weapons; no rams"},
        {"COMBAT", "1d20 +6 role, +2 Encamp = +8", "VISION", "15 chunks", "MOVEMENT", "Move or Encamp only", "SPECIALTY", "Defensive holding position"},
        {"COMBAT", "1d20 +6 while Force Marching", "VISION", "7.5 chunks (Force March)", "MOVEMENT", "FORCE MARCH ONLY", "RESTRICTION", "No Move, Recon or Encamp"},
        {"COMBAT", "1d10", "VISION", "15 chunks", "SUPPORT", "+1 to each other allied regiment", "MOVEMENT", "All four orders"},
        {"COMBAT", "1d20 -5", "VISION", "15 chunks", "MOVEMENT", "2x speed; Force March is 4x", "REQUIRES", "3 HYW cavalry / elf units"}
    };
    private final Screen previous;
    private final String patrol;
    private final String current;
    private int selected;
    public PatrolRoleScreen(Screen previous,String patrol,String current) {
        super(Component.literal("Regiment Role"));
        this.previous=previous;this.patrol=patrol;this.current=current;
        selected=0;
        for(int i=0;i<ROLES.length;i++)if(ROLES[i].equalsIgnoreCase(current))selected=i;
    }
    @Override protected void init() {
        int left=width/2-360, top=10;
        for(int i=0;i<ROLES.length;i++) {
            final int index=i;
            Button roleButton=addRenderableWidget(LedgerUi.button(Component.literal(ROLES[i]),b->{selected=index;refreshRoleButtons();})
                .bounds(left+20,top+76+i*34,248,28).build());
            if(roleButton instanceof LedgerUi.StyledButton themed)themed.selected(selected==index);
        }
        addRenderableWidget(LedgerUi.button(Component.literal("Select Role"),b->{
            String role=ROLES[selected];
            if(!role.equalsIgnoreCase(current))
                PacketDistributor.sendToServer(new PatrolPacket("role_"+role.toLowerCase(java.util.Locale.ROOT),patrol,"",0,0,0));
            Minecraft.getInstance().setScreen(previous);
        }).bounds(left+389,height-110,303,28).build());
        addRenderableWidget(LedgerUi.button(Component.literal("Back"),b->Minecraft.getInstance().setScreen(previous))
            .bounds(left+20,height-64,672,28).build());
    }
    private void refreshRoleButtons(){clearWidgets();init();}
    @Override public void render(GuiGraphics g,int mx,int my,float partialTick) {
        renderBackground(g,mx,my,partialTick);
        int left=width/2-360,top=10;
        LedgerUiTheme.submenu(g,font,left,top,720,height-18,
            "REGIMENT SPECIALIZATION","Assign a military role and inspect its modifiers");
        LedgerUiTheme.section(g,left+378,top+76,314,Math.max(80,height-202));

        LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:60:2",font,font.plainSubstrByWidth(patrol,300),left+20,top+95,0xFF49321C,false);
        for(int i=0;i<ROLES.length;i++) if(i==selected)
            g.fill(left+17,top+74+i*34,left+272,top+107+i*34,0x66AA8844);
        int x=left+390;
        LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:64:3",font,ROLES[selected].toUpperCase(java.util.Locale.ROOT),x,top+95,0xFF49321C,false);
        LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:65:4",font,selected==0?"FREE":"100 EMERALDS",x,top+119,0xFF7A4D1C,false);
        g.fill(x,top+140,left+680,top+141,0xFF9D845D);
        String[] info=DETAILS[selected];
        int y=top+160;
        for(int i=0;i<info.length;i+=2) {
            LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:70:5",font,info[i],x,y,0xFF775A37,false);
            y+=12;
            for(var line:font.split(Component.literal(info[i+1]),278)) {
                LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:73:6",font,line,x,y,0xFF34281E,false);
                y+=11;
            }
            y+=6;
        }
        g.fill(left+292,height-148,left+692,height-147,0xFF9D845D);
        LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:79:7",font,"Current: "+current,left+390,height-139,0xFF49321C,false);
        LedgerUiStudioDraw.drawString(g,"PatrolRoleScreen:80:8",font,"Roles can only change inside your own Holding.",width/2-font.width("Roles can only change inside your own Holding.")/2,height-25,0xFF49321C,false);
        super.render(g,mx,my,partialTick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
