package com.bannerclaim;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Xaero map orders share the same saved battalion slots and server authority
 * as the F6 commander wheel. Movement and role changes remain independent.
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
    void refreshBattalionLabels(){
        if(page.equals("battalions")||page.equals("slots"))rebuildWidgets();
    }
    private void next(String target){
        page=target;
        if(page.equals("battalions"))BattalionClientData.request();
        rebuildWidgets();
    }
    private int left(){return Math.max(5,(width-272)/2);}
    private void action(String label,int row,Runnable callback){
        addRenderableWidget(Button.builder(Component.literal(label),button->callback.run())
            .bounds(left()+12,58+row*27,248,23).build());
    }
    private void battalion(String command){
        int slot=command.endsWith("_all")?0:BattalionClientData.activeSlot();
        List<String> names=command.equals("set")?selected.stream()
            .map(m->PatrolMapClick.stripPatrolLabel(m.name())).distinct().toList():List.of();
        PacketDistributor.sendToServer(new BattalionOrderPayload(command,slot,names));
        Minecraft.getInstance().setScreen(map);
    }
    private void sendRole(String role){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("role_"+role,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)
            mc.player.displayClientMessage(Component.literal(
                "Requested "+role+" role for "+selected.size()+
                " regiment(s). Holding, cost and eligibility checked by server."),false);
        mc.setScreen(map);
    }
    private void sendBehavior(String behavior){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("behavior_"+behavior,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft.getInstance().setScreen(map);
    }
    private void sendFormation(String formation){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("formation_"+formation,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft.getInstance().setScreen(map);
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
                order.equals("patrol_close")
                    ?"Left-click near your patrol's first waypoint to close the loop."
                    :"Left-click destination for "+selected.size()+
                    " regiment(s); relative positions preserved. Right-click cancels."),false);
    }
    @Override protected void init(){
        addRenderableWidget(Button.builder(Component.literal("X"),b->onClose())
            .bounds(left()+239,27,24,22).build());
        switch(page){
            case "movement" -> {
                action("Move",0,()->chooseDestination("waypoint"));
                action("Attack Move",1,()->chooseDestination("attack_move"));
                action("Queue Patrol Waypoint",2,()->chooseDestination("patrol_waypoint"));
                action("Close Patrol Loop",3,()->chooseDestination("patrol_close"));
                action("Force March",4,()->chooseDestination("force_march"));
                action("Recon",5,()->chooseDestination("recon"));
                action("Encamp Here",6,this::encampHere);
                action("Move and Encamp",7,()->chooseDestination("encamp"));
                action("Regiment Roles",8,()->next("roles"));
                action("Back",9,()->next("root"));
            }
            case "behavior" -> {
                action("Hold Position",0,()->sendBehavior("hold"));
                action("Defensive — Protect Allies",1,()->sendBehavior("defensive"));
                action("Offensive — Seek Enemies (Default)",2,()->sendBehavior("offensive"));
                action("Back",3,()->next("root"));
            }
            case "formations" -> {
                String[] choices={"line","column","square","wedge","shield_wall",
                    "loose_order","volley_line","box","split"};
                for(int i=0;i<choices.length;i++){
                    String formation=choices[i];
                    action("Formation: "+formation.replace('_',' '),i,()->sendFormation(formation));
                }
                action("Back",9,()->next("root"));
            }
            case "roles" -> {
                action("Stealth (role; holding only)",0,()->sendRole("stealth"));
                action("Scout (role; holding only)",1,()->sendRole("scout"));
                action("Line (standard role)",2,()->sendRole("line"));
                action("Sentinel (role; holding only)",3,()->sendRole("sentinel"));
                action("Raider (role; holding only)",4,()->sendRole("raider"));
                action("Back",5,()->next("movement"));
            }
            case "battalions" -> {
                action(BattalionClientData.label(BattalionClientData.activeSlot()),0,
                    ()->next("slots"));
                action("Set Battalion from Selection",1,()->battalion("set"));
                action("Regroup This Battalion",2,()->battalion("regroup"));
                action("Form Up This Battalion",3,()->battalion("form_up"));
                action("Choose Saved Battalion",4,()->next("slots"));
                action("Back",5,()->next("root"));
            }
            case "slots" -> {
                for(int i=1;i<=6;i++){
                    final int slot=i;
                    action(BattalionClientData.label(i),i-1,()->{
                        BattalionClientData.selectSlot(slot);
                        next("battalions");
                    });
                }
                action("Back",6,()->next("battalions"));
            }
            case "info" -> {
                int count=Math.min(6,selected.size()-firstInfo);
                for(int i=0;i<count;i++){
                    final var regiment=selected.get(firstInfo+i);
                    action(PatrolMapClick.stripPatrolLabel(regiment.name()),i,
                        ()->ClaimXaeroOverlay.showCompanyInfo(this,regiment));
                }
                if(firstInfo>0)action("Previous",6,()->{
                    firstInfo=Math.max(0,firstInfo-6);rebuildWidgets();
                });
                if(firstInfo+6<selected.size())action("Next",6,()->{
                    firstInfo+=6;rebuildWidgets();
                });
                action("Back",7,()->next("root"));
            }
            default -> {
                action("Regiment Info"+(selected.size()==1?"":" (choose regiment)"),0,()->{
                    if(selected.size()==1)
                        ClaimXaeroOverlay.showCompanyInfo(this,selected.get(0));
                    else next("info");
                });
                action("Formations",1,()->next("formations"));
                action("Movement Orders",2,()->next("movement"));
                action("Form Up Battalions",3,()->battalion("form_up_all"));
                action("Regroup Battalions",4,()->battalion("regroup_all"));
                action("Battalions",5,()->next("battalions"));
                action("Behavior",6,()->next("behavior"));
                action("Clear Selection",7,()->{
                    MapRegimentCommands.clearSelection();Minecraft.getInstance().setScreen(map);
                });
                action("Return to Map",8,()->Minecraft.getInstance().setScreen(map));
            }
        }
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        renderBackground(graphics,mouseX,mouseY,partialTick);
        int tall=switch(page){
            case "root" -> 317;
            case "movement","formations" -> 345;
            case "info" -> 296;
            default -> 265;
        };
        graphics.fill(left(),18,left()+272,Math.min(height-12,18+tall),0xE51D2220);
        graphics.renderOutline(left(),18,272,Math.min(height-12,18+tall)-18,0xFFC6A96B);
        graphics.drawString(font,"REALMFORGE | "+selected.size()+" REGIMENT(S)",
            left()+13,33,0xFFFFDEA3,false);
        super.render(graphics,mouseX,mouseY,partialTick);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(map);}
}
