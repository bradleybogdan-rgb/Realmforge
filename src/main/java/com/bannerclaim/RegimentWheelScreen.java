package com.bannerclaim;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** One commander menu for physical regiment formations and saved battalions.
 * No redundant attack-move toggle, reserve, frontline, reform or old regroup.
 * F6's right-click/double-right-click control handles Move/Attack Move.
 */
public final class RegimentWheelScreen extends Screen {
    RegimentWheelScreen(){super(Component.literal("Regiment Orders"));}
    private String page="main";

    void refreshBattalionLabels(){
        if(page.equals("battalions")||page.equals("slots"))rebuildWidgets();
    }
    private void open(String target){
        page=target;
        if(page.equals("battalions"))BattalionClientData.request();
        clearWidgets();init();
    }
    private void battalion(String action){
        int slot=action.endsWith("_all")?0:BattalionClientData.activeSlot();
        List<String> selection=action.equals("set")
            ?RegimentLabClient.selectedBattalionNames():List.of();
        PacketDistributor.sendToServer(new BattalionOrderPayload(action,slot,selection));
        onClose();
    }
    @Override protected void init(){
        String[][] options=switch(page){
            case "formations" -> new String[][]{
                {"Square","square"},{"Shield Wall","shield_wall"},{"Wedge","wedge"},
                {"Pike Hedge","pike_hedge"},{"Loose Order","loose_order"},
                {"Schiltron","schiltron"},{"Volley Line","volley_line"},
                {"Box","box"},{"Split","split"},{"Back","back"}};
            case "behavior" -> new String[][]{
                {"Hold Position","behavior_hold"},
                {"Defensive","behavior_defensive"},
                {"Offensive (Default)","behavior_offensive"},
                {"Back","back"}};
            case "dragon" -> new String[][]{
                {"Fly","dragon_fly"},{"Land","dragon_land"},{"Follow","dragon_follow"},
                {"Hunt enemies","dragon_hunt_enemies"},{"Hunt neutral","dragon_hunt_neutral"},
                {"Hunt both","dragon_hunt_both"},{"Back","back"}};
            case "battalions" -> new String[][]{
                {BattalionClientData.label(BattalionClientData.activeSlot()),"slots"},
                {"Set Battalion","set"},{"Regroup This","regroup"},
                {"Form Up This","form_up"},{"Select Battalion","slots"},
                {"Back","back"}};
            case "slots" -> new String[][]{
                {BattalionClientData.label(1),"slot1"},
                {BattalionClientData.label(2),"slot2"},
                {BattalionClientData.label(3),"slot3"},
                {BattalionClientData.label(4),"slot4"},
                {BattalionClientData.label(5),"slot5"},
                {BattalionClientData.label(6),"slot6"},
                {"Back","battalions"}};
            default -> new String[][]{
                {"Quick Commands","v254_quick_wheel"},
                {"Formations","formations"},{"Form Up","form_up_all"},
                {"Regroup","regroup_all"},{"Battalions","battalions"},
                {"Behavior","behavior"},{"Close","close"}};
        };
        options = WheelV22Visual.adaptCommands(options, page);
        if(page.equals("main")&&RegimentLabClient.hasSelectedDragon()){
            options=java.util.Arrays.copyOf(options,options.length+1);
            options[options.length-1]=new String[]{"Dragon orders","dragon"};
        }
        int buttonWidth=page.equals("slots")?122:page.equals("battalions")?114:108;
        for(int i=0;i<options.length;i++){
            final String action=options[i][1];
            double angle=-Math.PI/2+i*2*Math.PI/options.length;
            int cx=width/2,cy=height/2;
            int x=cx+(int)Math.round(Math.cos(angle)*Math.min(170,width*.35))-buttonWidth/2;
            int y=cy+(int)Math.round(Math.sin(angle)*Math.min(111,height*.28))-12;
            addRenderableWidget(Button.builder(Component.literal(options[i][0]),b->{
                if(action.equals("close"))onClose();
                else if(action.equals("v254_quick_wheel"))
                    net.minecraft.client.Minecraft.getInstance().setScreen(new V254QuickWheelScreen());
                else if(action.equals("back"))open("main");
                else if(action.equals("formations")||action.equals("battalions")
                    ||action.equals("slots")||action.equals("behavior")||action.equals("dragon"))
                    open(action);
                else if(action.startsWith("slot")){
                    BattalionClientData.selectSlot(Integer.parseInt(action.substring(4)));
                    open("battalions");
                }else if(action.equals("set")||action.equals("regroup")
                    ||action.equals("form_up")||action.equals("regroup_all")
                    ||action.equals("form_up_all"))battalion(action);
                else{RegimentLabClient.order(action);onClose();}
            }).bounds(x,y,buttonWidth,24).build());
        }
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        int cx=width/2,cy=height/2;
        WheelV22Visual.drawBackground(g, cx, cy);
        g.fill(cx-79,cy-23,cx+79,cy+25,0xEB263B37);
        g.drawCenteredString(font,page.equals("main")?"ORDERS":page.toUpperCase(java.util.Locale.ROOT),
            cx,cy-10,0xFFE6B0);
        String detail=page.equals("battalions")||page.equals("slots")
            ?"Saved positions | Player-relative"
            :page.equals("main")?"Regiments: "+RegimentLabClient.selectedRegimentCount()
            :page.equals("behavior")?"Choose engagement behavior"
            :page.equals("dragon")?"Flight and hunting"
            :"Choose formation";
        g.drawCenteredString(font,detail,cx,cy+6,0xD0E1DA);
        g.drawCenteredString(font,
            page.equals("main")?"RMB Move | Double RMB Attack Move | Ctrl RMB Patrol":"",
            cx,cy+47,0xE0E0E0);
        super.render(g,mouseX,mouseY,partialTick);
        WheelV22Visual.paintSpecialBorders(g, children());
    }
    @Override public boolean isPauseScreen(){return false;}
}
