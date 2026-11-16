package com.bannerclaim.ascendancy;

import com.bannerclaim.ascendancy.command.AscendancyCommands;
import com.bannerclaim.ascendancy.lycanthrope.Lycanthrope;
import com.bannerclaim.ascendancy.lich.Lich;
import com.bannerclaim.ascendancy.dragonborn.Dragonborn;
import com.bannerclaim.ascendancy.simbiote.Simbiote;
import com.bannerclaim.ascendancy.simbiote.SimbioteSkillsRuntime;
import com.bannerclaim.ascendancy.simbiote.SimbioteSecondSkills;
import com.bannerclaim.ascendancy.simbiote.SimbioteThirdSkills;
import com.bannerclaim.ascendancy.simbiote.SimbioteFourthSkills;
import com.bannerclaim.ascendancy.simbiote.SimbioteUltimateSkills;
import com.bannerclaim.ascendancy.simbiote.SimbioteMimicryCalibration;
import com.bannerclaim.ascendancy.dragonborn.DragonEntities;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.ability.VampireAbilities;
import com.bannerclaim.ascendancy.ability.VampireAdvanced;
import com.bannerclaim.ascendancy.ability.VampireSurvival;
import com.bannerclaim.ascendancy.ability.WallLatchRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class Ascendancy {
    public static final String MODID = "bannerclaim";
    public Ascendancy(IEventBus modBus) {
        DragonEntities.register(modBus);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent event)->{
            if (com.bannerclaim.ascendancy.dragonborn.DragonSurvivalBridge.enabled())
                com.bannerclaim.ascendancy.dragonborn.DragonSurvivalBridge.disablePlayerMode();
        });
        modBus.addListener(ProgressSync::register);
        NeoForge.EVENT_BUS.addListener(AscendancyCommands::register);
        NeoForge.EVENT_BUS.addListener(this::onLogin);
        NeoForge.EVENT_BUS.addListener(this::onStartTracking);
        NeoForge.EVENT_BUS.addListener(this::onRespawn);
        NeoForge.EVENT_BUS.addListener(this::onDimensionChange);
        NeoForge.EVENT_BUS.addListener(this::onLogout);
        NeoForge.EVENT_BUS.addListener(this::onClone);
        NeoForge.EVENT_BUS.addListener(this::onKill);
        NeoForge.EVENT_BUS.addListener(this::onBeforeDamage);
        NeoForge.EVENT_BUS.addListener(this::onMelee);

        NeoForge.EVENT_BUS.addListener(this::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(this::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(this::onTick);
        NeoForge.EVENT_BUS.addListener(this::onShelfInteraction);
        NeoForge.EVENT_BUS.addListener(Dragonborn::resize);
    }
    private void onShelfInteraction(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(event.getEntity() instanceof ServerPlayer player&&event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                &&(Lich.interactWithShelf(player,event.getPos())||Dragonborn.interactBlock(player,event.getPos()))){
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }
    private void onStartTracking(PlayerEvent.StartTracking e){
        if(e.getEntity() instanceof ServerPlayer observer&&e.getTarget() instanceof ServerPlayer subject) {
            Lycanthrope.track(observer,subject);
            Dragonborn.track(observer,subject);
        }
    }
    private void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            Dragonborn.login(player);
            if (com.bannerclaim.ascendancy.dragonborn.DragonSurvivalBridge.enabled())
                com.bannerclaim.ascendancy.dragonborn.DragonSurvivalBridge.clearPlayerForm(player);
            ProgressSync.send(player);
        }
    }
    private void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) { Dragonborn.clear(player); Lycanthrope.clear(player); Lich.respawn(player); VampireAbilities.clear(player); Simbiote.clearTransient(player); ProgressSync.send(player); }
    }
    private void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) { Dragonborn.clear(player); Lycanthrope.clear(player); Lich.clear(player); VampireAbilities.clear(player); Simbiote.clearTransient(player); ProgressSync.send(player); }
    }
    private void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) { Dragonborn.clear(player); Lycanthrope.clear(player); Lich.clear(player); VampireAbilities.clear(player); Simbiote.clearTransient(player); }
    }
    private void onClone(PlayerEvent.Clone e) {
        // Vanilla entity persistent data is not guaranteed to survive player recreation.
        var old = e.getOriginal();
        boolean wasDead = old.isDeadOrDying();
        if (wasDead) old.revive();
        Progress.load(old).save(e.getEntity());
        if(old instanceof ServerPlayer source && e.getEntity() instanceof ServerPlayer target) Simbiote.copy(source,target);
        Lycanthrope.copy(new Lycanthrope.PlayerPair(old,e.getEntity()));
        Lich.copy(old,e.getEntity());
        Dragonborn.copy(old,e.getEntity());
        com.bannerclaim.ascendancy.ability.VampireBatArtsRuntime.copySavedSwarm(
                old,e.getEntity());
        if (wasDead) old.kill();
    }
    private void onKill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof com.bannerclaim.ascendancy.dragonborn.DragonCompanion dragon
                && dragon.getOwnerUUID()!=null) dragon.awardCombatXp(e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy?25:10);
        if(e.getEntity() instanceof ServerPlayer deceased)Lich.death(deceased);
        if (!(e.getSource().getEntity() instanceof ServerPlayer player)) return;
        Lich.fallen(player,e.getEntity());
        // Defeating hostile creatures develops Vampire mastery without inventory crafting or AFK feeding.
        // Once-per-tick credit limits mass-spawn farms and instantaneous AoE kill bursts.
        var p=Progress.load(player);
        if (!"vampire".equals(p.primary)) return;
        long now=player.serverLevel().getGameTime();
        boolean changed=false;
        if(e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy
                && now>p.lastBloodlineKillTick) {
            p.lastBloodlineKillTick=now;
            if(p.gainBloodlineExperience(1)) {
                changed=true;
                player.sendSystemMessage(Component.literal("Bloodline mastery advanced to rank "
                    +p.bloodlineRank+". +1 Ascendancy skill point."));
            }
        }
        String feat=e.getEntity() instanceof EnderDragon?"dragon":e.getEntity() instanceof WitherBoss?"wither":"";
        if(!feat.isEmpty() && p.awardOnce(feat,3)) {
            changed=true;
            player.sendSystemMessage(Component.literal("Ascendancy feat: " + feat
                    + " defeated! +3 skill points (first completion only)."));
        }
        // Persist the kill counter even when it has not yet earned a point.
        p.save(player);
        com.bannerclaim.ascendancy.ability.VampireMasteryRuntime.onKill(player,e.getEntity());
        com.bannerclaim.ascendancy.ability.VampireBloodwebRuntime.afterKill(player,e.getEntity());
        if(changed)ProgressSync.send(player);
    }
    private void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if(e.getLevel().isClientSide())return;
        var entity=e.getEntity();
        com.bannerclaim.ascendancy.ability.VampireBatArtsRuntime.recoverOrphanedCaptive(entity);
        if(!VampireAdvanced.isKnownTemporary(entity)) e.setCanceled(true);
    }
    private void onMelee(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer player){
            if(VampireAbilities.isMist(player)||VampireAdvanced.isPossessing(player))e.setCanceled(true);
            else { VampireAbilities.beginMelee(player,e.getTarget()); Lycanthrope.beginMelee(player,e.getTarget()); }
        }
    }
    private void onBeforeDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre e) {
        if(e.getSource().getDirectEntity() instanceof ServerPlayer attacker && VampireAbilities.isMist(attacker)) {
            e.setNewDamage(0);
            return;
        }
        if(e.getEntity() instanceof ServerPlayer player){
            e.setNewDamage(Dragonborn.incoming(player,e.getSource().getEntity(),e.getNewDamage()));
            e.setNewDamage(Lycanthrope.incoming(player,e.getSource().getEntity(),e.getNewDamage()));
            e.setNewDamage(Lich.incoming(player,e.getSource().getEntity(),e.getNewDamage()));
            e.setNewDamage(Simbiote.mitigate(player,e.getNewDamage()));
            e.setNewDamage(SimbioteSecondSkills.defend(player,e.getNewDamage()));
            e.setNewDamage(SimbioteThirdSkills.defend(player,e.getNewDamage()));
            e.setNewDamage(SimbioteFourthSkills.defend(player,e.getNewDamage()));
            e.setNewDamage(SimbioteUltimateSkills.defend(player,e.getNewDamage()));
            e.setNewDamage(com.bannerclaim.ascendancy.ability.VampireBloodwebRuntime
                    .mitigateGuardDamage(player,e.getSource().getEntity(),e.getNewDamage()));
        }
        if(e.getSource().getDirectEntity() instanceof ServerPlayer attacker&&e.getEntity()!=attacker&&e.getNewDamage()>0){
            e.setNewDamage(Simbiote.strike(attacker,e.getEntity(),e.getNewDamage()));
            e.setNewDamage(SimbioteUltimateSkills.strike(attacker,e.getEntity(),e.getNewDamage()));
        }
        if(e.getSource().getDirectEntity() instanceof ServerPlayer attacker&&e.getEntity()!=attacker&&e.getNewDamage()>0)
            e.setNewDamage(Lycanthrope.strike(attacker,e.getEntity(),e.getNewDamage()));
        if(e.getSource().getEntity() instanceof ServerPlayer attacker&&e.getEntity()!=attacker&&e.getNewDamage()>0)
            e.setNewDamage(Lich.strike(attacker,e.getEntity(),e.getSource().getDirectEntity(),e.getNewDamage()));
    }
    private void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer player && player.isAlive()) {
            VampireAdvanced.onDamaged(player);
            com.bannerclaim.ascendancy.ability.VampireBloodwebRuntime.afterDamaged(player,e.getSource().getEntity());
            com.bannerclaim.ascendancy.ability.VampireMasteryRuntime.onDamaged(player,e.getSource().getEntity());
            com.bannerclaim.ascendancy.ability.VampireMasteryRuntime.onAllyDamaged(player);
            VampireAdvanced.fatebound(player, e.getSource().getEntity());
        }
        if(e.getNewDamage()>0 && e.getSource().getEntity() instanceof ServerPlayer attacker &&
                e.getEntity() instanceof net.minecraft.world.entity.LivingEntity victim &&
                victim != attacker) {
            VampireAdvanced.onStrike(attacker,victim);
            if(e.getSource().getDirectEntity()==attacker){
                VampireAbilities.onMeleeDamage(attacker,victim);
                SimbioteSkillsRuntime.onMelee(attacker,victim);
            }
        }
    }
    private void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        VampireAbilities.tick(player);
        Lycanthrope.tick(player);
        Lich.tick(player);
        Dragonborn.tick(player);
        Simbiote.tick(player);
        SimbioteSkillsRuntime.tick(player);
        SimbioteSecondSkills.tick(player);
        SimbioteThirdSkills.tick(player);
        SimbioteFourthSkills.tick(player);
        SimbioteUltimateSkills.tick(player);
        SimbioteMimicryCalibration.tick(player);
        WallLatchRuntime.tick(player);
        VampireSurvival.tick(player);
        // A small 10-tick heartbeat covers timeouts, Veil expiry and interrupted
        // abilities without forcing a full progression sync on every frame.
        if(player.tickCount%10==0)
            com.bannerclaim.ascendancy.ability.VampireAbilityHudServer.tick(player);
        if (player.tickCount % 100 != 0) return;
        var p=Progress.load(player);
        if ("vampire".equals(p.primary)) {
            // All Vampire-specific passive gifts now run in VampireSurvival.
            return;
        }
        if (!p.unlocked.contains("discipline")) return;
        // Initial class gifts are intentionally modest; later versions use ability modifiers.
        switch(p.primary) {
            case "shadowblade" -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false));
            case "paladin", "druid" -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 140, 0, true, false));
            case "warlord" -> player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 140, 0, true, false));
            case "arcanist", "occultist" -> player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 140, 0, true, false));
            case "necromancer" -> player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 140, 0, true, false));
            default -> { }
        }
    }
}
