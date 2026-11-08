package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Command menu shared by one or many selected Xaero regiment markers.
 * Each order is revalidated independently against the player's ownership
 * and regiment role by PatrolManager.action on the server.
 */
public final class MapRegimentOrdersScreen extends Screen {
    private final Screen map;
    private final List<PatrolSnapshot.Marker> selected;
    private String page="root";
    private int firstInfo;
    MapRegimentOrdersScreen(Screen map,List<PatrolSnapshot.Marker> selected){
        super(Component.literal("Realmforge Map Orders"));
        this.map=map;
        this.selected=List.copyOf(selected);
    }
    @Override public boolean isPauseScreen(){return false;}
    private void next(String page){this.page=page;rebuildWidgets();}
    private int left(){return Math.max(5,(width-272)/2);}
    private void action(String label,int row,Runnable callback){
        addRenderableWidget(Button.builder(Component.literal(label),button->callback.run())
            .bounds(left()+12,58+row*27,248,23).build());
    }
    private void sendRole(String role){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("role_"+role,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)
            mc.player.displayClientMessage(Component.literal(
                "Requested "+role+" role for "+selected.size()
                +" regiment(s). Holding, cost and eligibility checked by server."),false);
        mc.setScreen(map);
    }
    private void encampHere(){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("encamp",
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft.getInstance().setScreen(map);
    }
    private void chooseDestination(String order){
        PatrolMapClick.beginGroup(selected,order);
        Minecraft.getInstance().setScreen(map);
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)
            mc.player.displayClientMessage(Component.literal(
                "Left-click destination for "+selected.size()
                +" selected regiment(s). Preserves their relative map positions. Right-click cancels."),false);
    }
    @Override protected void init(){
        addRenderableWidget(Button.builder(Component.literal("X"),b->onClose())
            .bounds(left()+239,27,24,22).build());
        switch(page){
            case "stances" -> {
                action("Move to Destination",0,()->chooseDestination("waypoint"));
                action("Attack Move to Destination",1,()->chooseDestination("attack_move"));
                action("Queue Patrol Waypoint",2,()->chooseDestination("patrol_waypoint"));
                action("Close Patrol Loop (click start)",3,()->chooseDestination("patrol_close"));
                action("Force March",4,()->chooseDestination("force_march"));
                action("Recon",5,()->chooseDestination("recon"));
                action("Encamp at Current Position",6,this::encampHere);
                action("Move and Encamp",7,()->chooseDestination("encamp"));
                action("Regiment Roles (holding only)",8,()->next("roles"));
                action("Back",9,()->next("root"));
            }
            case "roles" -> {
                action("Stealth (role; holding only)",0,()->sendRole("stealth"));
                action("Scout (role; holding only)",1,()->sendRole("scout"));
                action("Line (standard role)",2,()->sendRole("line"));
                action("Sentinel (role; holding only)",3,()->sendRole("sentinel"));
                action("Raider (role; holding only)",4,()->sendRole("raider"));
                action("Back",5,()->next("stances"));
            }
            case "info" -> {
                int count=Math.min(6,selected.size()-firstInfo);
                for(int i=0;i<count;i++){
                    final var regiment=selected.get(firstInfo+i);
                    action(PatrolMapClick.stripPatrolLabel(regiment.name()),i,
                        ()->ClaimXaeroOverlay.showCompanyInfo(this,regiment));
                }
                if(firstInfo>0)action("Previous",6,()->{firstInfo=Math.max(0,firstInfo-6);rebuildWidgets();});
                if(firstInfo+6<selected.size())
                    action("Next",6,()->{firstInfo+=6;rebuildWidgets();});
                action("Back",7,()->next("root"));
            }
            default -> {
                action("Regiment Info"+(selected.size()==1?"":" (choose regiment)"),0,()->{
                    if(selected.size()==1)ClaimXaeroOverlay.showCompanyInfo(this,selected.get(0));
                    else next("info");
                });
                action("Stances & Movement Orders",1,()->next("stances"));
                action("Clear Selection",2,()->{
                    MapRegimentCommands.clearSelection();Minecraft.getInstance().setScreen(map);
                });
                action("Return to Map",3,()->Minecraft.getInstance().setScreen(map));
            }
        }
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        renderBackground(graphics,mouseX,mouseY,partialTick);
        int tall=page.equals("root")?180:page.equals("info")?290:
            page.equals("stances")?338:275;
        graphics.fill(left(),18,left()+272,Math.min(height-12,18+tall),0xE51D2220);
        graphics.renderOutline(left(),18,272,Math.min(height-12,18+tall)-18,0xFFC6A96B);
        graphics.drawString(font,"REALMFORGE | "+selected.size()+" REGIMENT(S)",
            left()+13,33,0xFFFFDEA3,false);
        super.render(graphics,mouseX,mouseY,partialTick);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(map);}
}
