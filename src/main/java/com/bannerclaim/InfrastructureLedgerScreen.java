package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Locale;
import java.util.Map;

/** Native-ledger parity: same rules and exact effect values as the WebGUI
 * Ledger. This does not duplicate purchasing logic or trust the client. */
public final class InfrastructureLedgerScreen extends Screen {
    private final Screen parent;
    private final LedgerPayload.Entry holding;
    private int selected=0;
    private HoldingInfrastructure.Site site;
    private Button build,demolish,upgrade,greatWork,expand;
    private Button[] specializations;
    private static final HoldingInfrastructure.Category[] CATEGORIES=HoldingInfrastructure.Category.values();
    InfrastructureLedgerScreen(Screen parent,LedgerPayload.Entry holding){
        super(Component.literal("Holding Infrastructure"));this.parent=parent;this.holding=holding;
        site=new HoldingInfrastructure.Site();site.deserialize(holding.infrastructure(),holding.size());
    }
    @Override protected void init(){
        int x=width/2-154,top=Math.max(24,height/2-142);
        addRenderableWidget(Button.builder(Component.literal("Back"),b->Minecraft.getInstance().setScreen(parent))
            .bounds(x,top,70,20).build());
        addRenderableWidget(Button.builder(Component.literal("< Category"),b->{selected=Math.floorMod(selected-1,CATEGORIES.length);update();})
            .bounds(x+80,top,102,20).build());
        addRenderableWidget(Button.builder(Component.literal("Category >"),b->{selected=(selected+1)%CATEGORIES.length;update();})
            .bounds(x+186,top,122,20).build());
        build=addRenderableWidget(Button.builder(Component.literal("Construct I"),b->send("build",""))
            .bounds(x,top+116,308,20).build());
        specializations=new Button[3];
        for(int i=0;i<3;i++){
            final int branch=i;
            specializations[i]=addRenderableWidget(Button.builder(Component.literal("Charter"),b->{
                send("specialize",CATEGORIES[selected].branchIds[branch]);
            }).bounds(x,top+116+i*24,308,20).build());
        }
        upgrade=addRenderableWidget(Button.builder(Component.literal("Improve to Level III"),b->send("upgrade",""))
            .bounds(x,top+116,308,20).build());
        demolish=addRenderableWidget(Button.builder(Component.literal("Demolish · no refund"),b->send("demolish",""))
            .bounds(x,top+204,149,20).build());
        expand=addRenderableWidget(Button.builder(Component.literal("Expand footprint"),b->send("expand",""))
            .bounds(x+159,top+204,149,20).build());
        greatWork=addRenderableWidget(Button.builder(Component.literal("Construct Great Work: Pestilent Crucible"),b->{
            PacketDistributor.sendToServer(new InfrastructureActionPayload(holding.dimension(),holding.x(),holding.y(),holding.z(),
                GreatWorks164.CRUCIBLE,"great_work",""));
        }).bounds(x,top+235,308,20).build());
        update();
    }
    private void send(String operation,String charter){
        PacketDistributor.sendToServer(new InfrastructureActionPayload(holding.dimension(),holding.x(),holding.y(),holding.z(),
            CATEGORIES[selected].name(),operation,charter));
    }
    private void update(){
        var category=CATEGORIES[selected];var present=site.get(category);
        build.visible=present==null;build.active=present==null&&site.remainingSlots(holding.size())>=1;
        upgrade.visible=present!=null&&present.tier()==2;
        if(upgrade.visible)upgrade.active=site.rejection(holding.size(),category,"upgrade","").isEmpty();
        demolish.visible=present!=null;
        int next=Math.max(4,holding.size()+1);
        expand.active=next<=HoldingInfrastructure.maxFootprint(site);
        expand.setMessage(Component.literal(expand.active?"Expand to "+next+" × "+next:"Footprint limit"));
        for(int i=0;i<3;i++){
            var b=specializations[i];b.visible=present!=null&&present.tier()==1;
            b.active=b.visible&&site.rejection(holding.size(),category,"specialize",category.branchIds[i]).isEmpty();
            b.setMessage(Component.literal(category.branchNames[i]+" II · " +
                site.price(category,"specialize").emeralds()+" emeralds / "+
                site.price(category,"specialize").growth()+" growth"));
        }
    }
    @Override public void render(GuiGraphics gui,int mouseX,int mouseY,float partialTick){
        renderBackground(gui,mouseX,mouseY,partialTick);
        int x=width/2-154,top=Math.max(24,height/2-142);
        gui.drawString(font,"HOLDING DEVELOPMENT · "+holding.name(),x,top+32,0xFFF4E5C8,false);
        gui.drawString(font,"Slots: "+site.slotsUsed()+" / "+holding.capacity()+
            "    Growth: "+Math.max(0,holding.growth()),x,top+47,0xFFD5DDD6,false);
        var category=CATEGORIES[selected];var building=site.get(category);
        gui.drawString(font,category.label+" — "+(building==null?category.base+" (not built)":building.title()),
            x,top+67,0xFFDFC788,false);
        gui.drawString(font,"Construction costs: I 200E/5G · II 680E/12G · III 1850E/28G",x,top+82,0xFFBDC8C3,false);
        if(building!=null){
            StringBuilder effects=new StringBuilder();for(Map.Entry<String,Integer> pair:HoldingInfrastructure.effects(building).entrySet()){
                if(effects.length()>0)effects.append(" · ");effects.append(pair.getKey()).append(' ').append(pair.getValue());
            }
            gui.drawString(font,font.plainSubstrByWidth(effects.toString(),310),x,top+99,0xFFE4E4E0,false);
        }else gui.drawString(font,"Basic effect: "+HoldingInfrastructure.effects(
                new HoldingInfrastructure.Building(category,1,"")),x,top+99,0xFFCDD9D5,false);
        gui.drawString(font,"Exclusive charters; changing paths requires full demolition.",x,top+191,0xFFDFB899,false);
        gui.drawString(font,"Great Work requires Foundry III, Spy Network II, 7x7 hold,",x,top+225,0xFFBBCAC4,false);
        gui.drawString(font,"6200 emeralds and 55 growth. Only one worldwide.",x,top+261,0xFFBBCAC4,false);
        super.render(gui,mouseX,mouseY,partialTick);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(parent);}
}
