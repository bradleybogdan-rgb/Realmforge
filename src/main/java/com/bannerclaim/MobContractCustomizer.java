package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

/** Species picker for the existing ten-slot company roster. Dedicated-server safe entrypoint. */
public final class MobContractCustomizer extends Screen {
    private final InteractionHand hand;
    private final List<ResourceLocation> choices=new ArrayList<>();
    private int page;
    private MobContractCustomizer(InteractionHand hand){super(Component.literal("Recruit a Vanilla Mob"));this.hand=hand;}
    public static void open(InteractionHand hand){Minecraft.getInstance().setScreen(new MobContractCustomizer(hand));}
    @Override protected void init(){
        if (choices.isEmpty() && minecraft!=null && minecraft.level!=null){
            for(ResourceLocation id:BuiltInRegistries.ENTITY_TYPE.keySet())
                if(MobUnitCatalog.isVanillaMob(id,minecraft.level))choices.add(id);
            choices.sort(Comparator.comparing(ResourceLocation::getPath));
        }
        int left=width/2-170,top=Math.max(32,height/2-132);
        for(int i=page*12;i<Math.min(choices.size(),(page+1)*12);i++){
            ResourceLocation id=choices.get(i);int n=i%12;
            addRenderableWidget(Button.builder(Component.literal(id.getPath().replace('_',' ')),b->{
                PacketDistributor.sendToServer(new MobContractPayload(id.toString(),hand==InteractionHand.OFF_HAND));
                onClose();
            }).bounds(left+(n%2)*174,top+(n/2)*27,168,22).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page=Math.max(0,page-1);rebuild();})
            .bounds(left,top+168,105,22).build()).active=page>0;
        addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;rebuild();})
            .bounds(left+243,top+168,105,22).build()).active=(page+1)*12<choices.size();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(left+117,top+199,115,22).build());
    }
    private void rebuild(){clearWidgets();init();}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        g.drawCenteredString(font,"VANILLA MOB UNIT CUSTOMIZER",width/2,Math.max(8,height/2-151),0xFFE5C991);
        g.drawCenteredString(font,"Keeps its natural attributes, animations and abilities",width/2,Math.max(19,height/2-137),0xFFB6D2C0);
        super.render(g,mx,my,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
