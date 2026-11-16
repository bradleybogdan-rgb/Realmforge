package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * An inline Xaero World Map context menu. Unlike a Screen, this controller
 * never replaces GuiMap: selection, zoom, map coordinates and Xaero rendering
 * remain live while a user navigates its submenus.
 */
final class MapRegimentOrdersScreen {
    private record Action(String label,Runnable callback){}
    private final Screen map;
    private final List<PatrolSnapshot.Marker> selected;
    private final List<Action> actions=new ArrayList<>();
    private String page="root";
    private int firstInfo,anchorX,anchorY,x,y,w=246,h;
    private static final int HEADER=29,ROW=22;

    MapRegimentOrdersScreen(Screen map,List<PatrolSnapshot.Marker> selected,int mouseX,int mouseY){
        this.map=map;
        this.selected=List.copyOf(selected);
        this.anchorX=mouseX;this.anchorY=mouseY;
        rebuild();
    }
    private void add(String label,Runnable action){actions.add(new Action(label,action));}
    private void next(String target){
        page=target;
        if(page.equals("battalions"))BattalionClientData.request();
        rebuild();
    }
    void refreshBattalionLabels(){
        if(page.equals("battalions")||page.equals("slots"))rebuild();
    }
    private void close(){MapRegimentCommands.closeMenu();}
    private void battalion(String command){
        int slot=command.endsWith("_all")?0:BattalionClientData.activeSlot();
        List<String> names=command.equals("set")?selected.stream()
            .map(m->PatrolMapClick.stripPatrolLabel(m.name())).distinct().toList():List.of();
        PacketDistributor.sendToServer(new BattalionOrderPayload(command,slot,names));
        close();
    }
    private void sendRole(String role){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("role_"+role,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
            "Requested "+role+" for "+selected.size()+" regiment(s); server checks eligibility."),false);
        close();
    }
    private void sendBehavior(String behavior){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("behavior_"+behavior,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        close();
    }
    private void sendFormation(String formation){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("formation_"+formation,
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        close();
    }
    private void encampHere(){
        for(var regiment:selected)
            PacketDistributor.sendToServer(new PatrolPacket("encamp",
                PatrolMapClick.stripPatrolLabel(regiment.name()),
                regiment.dimension(),regiment.x(),0,regiment.z()));
        close();
    }
    private void chooseDestination(String order){
        PatrolMapClick.beginGroup(selected,order);
        close();
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
            order.equals("patrol_close")
                ?"Left-click near the first patrol point to close the loop."
                :"Left-click a destination for "+selected.size()+
                " regiment(s); right-click cancels."),false);
    }
    private void rebuild(){
        actions.clear();
        switch(page){
            case "movement" -> {
                add("Move",()->chooseDestination("waypoint"));
                add("Attack Move",()->chooseDestination("attack_move"));
                add("Queue Patrol Waypoint",()->chooseDestination("patrol_waypoint"));
                add("Close Patrol Loop",()->chooseDestination("patrol_close"));
                add("Force March",()->chooseDestination("force_march"));
                add("Recon",()->chooseDestination("recon"));
                add("Encamp Here",this::encampHere);
                add("Move and Encamp",()->chooseDestination("encamp"));
                add("Regiment Roles",()->next("roles"));
                add("Back",()->next("root"));
            }
            case "behavior" -> {
                add("Hold Position",()->sendBehavior("hold"));
                add("Defensive — Protect Allies",()->sendBehavior("defensive"));
                add("Offensive — Seek Enemies (Default)",()->sendBehavior("offensive"));
                add("Back",()->next("root"));
            }
            case "formations" -> {
                for(String formation:new String[]{"line","column","square","wedge","shield_wall",
                    "loose_order","volley_line","box","split"})
                    add("Formation: "+formation.replace('_',' '),()->sendFormation(formation));
                add("Back",()->next("root"));
            }
            case "roles" -> {
                add("Stealth (holding only)",()->sendRole("stealth"));
                add("Scout (holding only)",()->sendRole("scout"));
                add("Line (standard role)",()->sendRole("line"));
                add("Sentinel (holding only)",()->sendRole("sentinel"));
                add("Raider (holding only)",()->sendRole("raider"));
                add("Back",()->next("movement"));
            }
            case "battalions" -> {
                add(BattalionClientData.label(BattalionClientData.activeSlot()),()->next("slots"));
                add("Set Battalion from Selection",()->battalion("set"));
                add("Regroup This Battalion",()->battalion("regroup"));
                add("Form Up This Battalion",()->battalion("form_up"));
                add("Choose Saved Battalion",()->next("slots"));
                add("Back",()->next("root"));
            }
            case "slots" -> {
                for(int i=1;i<=6;i++){
                    final int slot=i;
                    add(BattalionClientData.label(i),()->{
                        BattalionClientData.selectSlot(slot);next("battalions");
                    });
                }
                add("Back",()->next("battalions"));
            }
            case "info" -> {
                int count=Math.max(0,Math.min(6,selected.size()-firstInfo));
                for(int i=0;i<count;i++){
                    var unit=selected.get(firstInfo+i);
                    add(PatrolMapClick.stripPatrolLabel(unit.name()),
                        ()->{close();ClaimXaeroOverlay.showCompanyInfo(map,unit);});
                }
                if(firstInfo>0)add("Previous",()->{firstInfo=Math.max(0,firstInfo-6);rebuild();});
                if(firstInfo+6<selected.size())add("Next",()->{firstInfo+=6;rebuild();});
                add("Back",()->next("root"));
            }
            default -> {
                add("Regiment Info"+(selected.size()==1?"":" — Choose"),()->{
                    if(selected.size()==1){
                        close();ClaimXaeroOverlay.showCompanyInfo(map,selected.get(0));
                    }else next("info");
                });
                add("Formations",()->next("formations"));
                add("Movement Orders",()->next("movement"));
                add("Form Up Battalions",()->battalion("form_up_all"));
                add("Regroup Battalions",()->battalion("regroup_all"));
                add("Battalions",()->next("battalions"));
                add("Stance",()->next("behavior"));
                add("Clear Selection",()->{MapRegimentCommands.clearSelection();close();});
                add("Return to Map",this::close);
            }
        }
        if (page.equals("root")) V24MapMenu.trimRoot(actions);
        h=HEADER+actions.size()*ROW+5;
        x=Math.max(4,Math.min(anchorX,Math.max(4,map.width-w-4)));
        y=Math.max(4,Math.min(anchorY,Math.max(4,map.height-h-4)));
    }
    boolean contains(double mx,double my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    /** All clicks inside the popup are consumed, including non-button areas. */
    boolean click(double mx,double my,int button){
        if(!contains(mx,my)){close();return false;}
        if(button!=0)return true;
        int row=(int)(my-y-HEADER)/ROW;
        if(my>=y+HEADER&&row>=0&&row<actions.size())
            actions.get(row).callback().run();
        else if(mx>=x+w-25&&my<y+HEADER)close();
        return true;
    }
    void render(GuiGraphics g,int mouseX,int mouseY){
        g.fill(x,y,x+w,y+h,0xEF18211E);
        g.renderOutline(x,y,w,h,0xFFC6A96B);
        g.drawString(Minecraft.getInstance().font,
            "REALMFORGE | "+selected.size()+" REGIMENT(S)",x+8,y+9,0xFFFFDEA3,false);
        g.drawString(Minecraft.getInstance().font,"X",x+w-15,y+9,0xFFFFDEA3,false);
        for(int i=0;i<actions.size();i++){
            int top=y+HEADER+i*ROW;
            boolean hover=mouseX>=x+4&&mouseX<x+w-4
                &&mouseY>=top&&mouseY<top+ROW-2;
            g.fill(x+4,top,x+w-4,top+ROW-2,hover?0xFF63786C:0xCC414B45);
            g.renderOutline(x+4,top,w-8,ROW-2,0xFF7B7F74);
            String label=Minecraft.getInstance().font.plainSubstrByWidth(
                actions.get(i).label(),w-23);
            g.drawString(Minecraft.getInstance().font,label,x+11,top+6,0xFFF2ECE1,false);
        }
    }
}
