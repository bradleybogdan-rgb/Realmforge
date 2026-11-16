package com.bannerclaim.ascendancy.dragonborn;

import by.dragonsurvivalteam.dragonsurvival.client.gui.screens.DragonAbilityScreen;
import by.dragonsurvivalteam.dragonsurvival.client.gui.screens.dragon_editor.DragonEditorScreen;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.UnlockableBehavior.BodyEntry;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.DragonBody;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DragonSurvivalCompanionScreens {
    private DragonSurvivalCompanionScreens() {}

    static void open(DragonPackets.OpenMenu packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !(mc.level.getEntity(packet.entity()) instanceof DragonCompanion dragon)
                || !dragon.getUUID().equals(packet.dragon()) || !dragon.belongsTo(mc.player.getUUID())
                || DragonSurvivalBridge.species(dragon)==null) return;
        switch(packet.menu()) {
            case CUSTOMIZE -> mc.setScreen(new Appearance(dragon));
            case TRAIN -> mc.setScreen(new Training(dragon,packet));
            case REFRESH_TRAINING -> {
                if(mc.screen instanceof Training screen && screen.dragon==dragon) screen.refresh(packet);
            }
        }
    }

    public static final class Appearance extends DragonEditorScreen {
        private final DragonCompanion dragon;
        private final DragonStateHandler initial;

        Appearance(DragonCompanion dragon) {
            super(DragonSurvivalBridge.species(dragon),DragonBody.getBodiesForSpecies(dragon.registryAccess(),
                    DragonSurvivalBridge.species(dragon)).stream().filter(body->!body.value().noDragonModelRendering())
                    .map(body->new BodyEntry(body,true)).toList(),false);
            this.dragon=dragon;
            body=DragonSurvivalBridge.body(dragon);
            stage=DragonStage.get(species.value().getStages(dragon.registryAccess()),dragon.survivalGrowth());
            initial=SurvivalDragonModel.skinState(dragon);
        }

        public DragonStateHandler initial() { return initial; }

        @Override public void confirm() {
            PacketDistributor.sendToServer(new DragonPackets.SaveAppearance(dragon.getId(),dragon.getUUID(),
                    DragonSurvivalBridge.key(body),preset.serializeNBT(dragon.registryAccess())));
            onClose();
        }

        @Override public boolean isPauseScreen() { return false; }
    }

    public static final class Training extends DragonAbilityScreen {
        private final DragonCompanion dragon;
        private final DragonStateHandler state;
        private final MagicData magic=new MagicData();
        private int points;
        private boolean waiting;
        private int waitingTicks;

        Training(DragonCompanion dragon, DragonPackets.OpenMenu packet) {
            this.dragon=dragon;
            var species=DragonSurvivalBridge.species(dragon);
            state=new DragonStateHandler();
            state.setSpecies(null,species);
            magic.setCurrentSpecies(null,species.key());
            for (var ability:species.value().abilities()) {
                var entry=new DragonAbilityInstance(ability,0);
                magic.getAbilities().put(entry.key(),entry);
            }
            refresh(packet);
        }

        void refresh(DragonPackets.OpenMenu packet) {
            points=packet.points();
            CompoundTag ranks=packet.ranks()==null?new CompoundTag():packet.ranks();
            magic.getAbilities().values().forEach(entry -> entry.setLevel(ranks.getInt(entry.id())));
            waiting=false;
        }

        @Override public void init() {
            super.init();
            for(var widget:java.util.List.copyOf(children())) {
                if(widget.getClass().getName().equals(DragonAbilityScreen.class.getName()+"$1")) removeWidget(widget);
            }
        }

        public DragonStateHandler state() { return state; }
        public MagicData magic() { return magic; }
        public int points() { return points; }

        public boolean canChange(DragonAbilityInstance ability,boolean increase) {
            return !waiting && DragonSurvivalBridge.supported(ability.id())
                    && (increase?points>0&&ability.level()<DragonSurvivalBridge.companionMax(ability.id(),ability.getMaxLevel()):ability.level()>0);
        }

        public void change(DragonAbilityInstance ability,boolean increase) {
            if(!canChange(ability,increase)) return;
            waiting=true;
            waitingTicks=60;
            PacketDistributor.sendToServer(new DragonPackets.TrainingRank(dragon.getId(),dragon.getUUID(),ability.id(),increase));
        }

        @Override public void tick() {
            if(!dragon.isAlive() || minecraft.player==null || dragon.level()!=minecraft.level || dragon.distanceToSqr(minecraft.player)>36) {
                onClose();
                return;
            }
            if(waiting && --waitingTicks<=0) waiting=false;
            super.tick();
        }

        @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
            super.render(graphics,mouseX,mouseY,partialTick);
            graphics.drawCenteredString(font,Component.literal(dragon.getDisplayName().getString()+" · "+points+" training points"),
                    width/2,Math.max(5,height/2-108),0xFFFFE1A2);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
