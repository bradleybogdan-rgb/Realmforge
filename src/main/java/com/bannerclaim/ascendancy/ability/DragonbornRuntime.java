package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A bounded, server-authoritative first slice; never edits world blocks. */
public final class DragonbornRuntime {
    private static final Map<UUID,Long> INHALES=new HashMap<>();
    private static final int MIN_INHALE=DragonBreathRules.MIN_TICKS,MAX_INHALE=DragonBreathRules.MAX_TICKS,COOLDOWN=DragonBreathRules.COOLDOWN_TICKS;
    private DragonbornRuntime(){}
    public static void clear(ServerPlayer player){INHALES.remove(player.getUUID());}
    /** Per-tick wing controller; physics must not be applied every 20 ticks. */
    private static void wings(ServerPlayer player, Progress p) {
        boolean membranes=p.unlocked.contains("db_wings");
        boolean eligible=DragonWingPhysics.canDeploy(
            "dragonborn".equals(p.primary),membranes,player.onGround(),
            player.isInWaterOrBubble()||player.isInLava(),player.isFallFlying()||player.getAbilities().flying,
            player.isPassenger(),player.isSpectator());
        var movement=player.getDeltaMovement();
        boolean gripping=p.unlocked.contains("db_talons")&&player.isShiftKeyDown()
            &&player.horizontalCollision&&movement.y<0&&!player.onGround()
            &&!player.isInWaterOrBubble()&&!player.isInLava()
            &&!player.isFallFlying()&&!player.getAbilities().flying
            &&!player.isPassenger()&&!player.isSpectator();
        if(!eligible&&!gripping)return;
        boolean falling=movement.y< -0.075;
        boolean manual=eligible&&player.isShiftKeyDown();
        boolean glide=eligible&&p.unlocked.contains("db_glide")&&movement.horizontalDistanceSqr()>0.03;
        if(!gripping&&!falling)return;
        if(!gripping&&!manual&&!glide)return;
        var look=player.getLookAngle();
        var next=DragonWingPhysics.advance(manual||glide,glide,gripping,
            movement.x,movement.y,movement.z,look.x,look.y,look.z);
        if(!next.stabilized())return;
        player.setDeltaMovement(next.motion().x(),next.motion().y(),next.motion().z());
        player.hasImpulse=true; // notify the server movement system about the correction
        player.fallDistance=0;
    }
    private static void discover(ServerPlayer player,Progress p,String key,String message){
        if(!p.discoverDragon(key))return;
        p.save(player);ProgressSync.send(player);
        player.sendSystemMessage(Component.literal("Codex discovery: "+message+" (+1 mastery point)"));
        player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.PLAYERS,0.7f,0.85f);
    }
    public static void damaged(ServerPlayer player){
        Progress p=Progress.load(player);
        if("dragonborn".equals(p.primary)&&player.isAlive())
            discover(player,p,"survived_blow","You survived a blow; the scales remember.");
    }
    public static void tick(ServerPlayer player){
        if(player.isSpectator())return;
        Progress p=Progress.load(player);
        if("dragonborn".equals(p.primary))wings(player,p);
        if(player.tickCount%20!=0)return;
        if(!"dragonborn".equals(p.primary)){clear(player);return;}
        Long start=INHALES.get(player.getUUID());
        if(start!=null&&player.serverLevel().getGameTime()-start>MAX_INHALE+20){
            clear(player);player.sendSystemMessage(Component.literal("Your breath escapes unshaped."));
        }
        if(player.level().dimension()==Level.OVERWORLD){
            if(player.getY()<=-24)discover(player,p,"deep_echo","A heartbeat beneath the stone.");
            if(player.getY()>=128)discover(player,p,"high_roost","The heights call to your blood.");
        }
        if(player.isOnFire()||player.level().dimension()==Level.NETHER)
            discover(player,p,"ember_witness","The old heat recognizes you.");
        if(player.fallDistance>=6)discover(player,p,"freefall","Gravity teaches you the shape of wings.");
        if(p.unlocked.contains("db_sight")&&player.isShiftKeyDown())
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,80,0,true,false));
        if(p.unlocked.contains("db_scales"))
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100,0,true,false));
    }
    /** A press/release request from the bounded client payload. Never trusts client charge. */
    public static void breathInput(ServerPlayer player,boolean pressed){
        UUID id=player.getUUID();
        if(player.isSpectator()||!player.isAlive()){
            clear(player);return;
        }
        if(pressed){
            if(INHALES.containsKey(id))return; // duplicates cannot reset the charge clock
            Progress p=Progress.load(player);
            if(!"dragonborn".equals(p.primary)||!p.unlocked.contains("db_breathcraft"))return;
            if(DragonBreathRules.coolingDown(player.serverLevel().getGameTime(),p.lastDragonBreathTick)){
                player.sendSystemMessage(Component.literal("Your Wyrmheart is still recovering."));
                return;
            }
            breath(player);
        }else{
            Long started=INHALES.get(id);
            if(started==null)return;
            long elapsed=player.serverLevel().getGameTime()-started;
            if(elapsed<MIN_INHALE||elapsed>MAX_INHALE){
                clear(player);
                if(elapsed>MAX_INHALE)
                    player.sendSystemMessage(Component.literal("Your breath overheated and scattered."));
                return;
            }
            breath(player);
        }
    }
    /** Legacy two-invocation command for manual testing; key input uses breathInput. */
    public static String breath(ServerPlayer player){
        Progress p=Progress.load(player);
        if(!"dragonborn".equals(p.primary))return "Only Dragonborn can use Breathcraft.";
        if(!p.unlocked.contains("db_breathcraft"))return "First Exhalation is not yet awakened.";
        long now=player.serverLevel().getGameTime();
        UUID id=player.getUUID();Long start=INHALES.get(id);
        if(start==null){
            if(DragonBreathRules.coolingDown(now,p.lastDragonBreathTick))return "Wyrmheart recovering.";
            INHALES.put(id,now);
            player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.PLAYERS,0.45f,1.45f);
            return "Inhaling... repeat /ascendancy dragon breath to exhale.";
        }
        long elapsed=now-start;
        if(elapsed<MIN_INHALE)return "Keep inhaling a moment longer.";
        INHALES.remove(id);
        if(elapsed>MAX_INHALE)return "The breath escaped before release.";
        int charge=(int)elapsed;
        p.lastDragonBreathTick=now;p.save(player);
        Vec3 origin=player.getEyePosition(),look=player.getLookAngle().normalize();
        double reach=DragonBreathRules.reach(charge),cone=DragonBreathRules.aimDotThreshold(charge);
        int hits=0;
        for(LivingEntity target:player.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(reach),
                entity->entity instanceof Enemy&&entity.isAlive())){
            Vec3 delta=target.getBoundingBox().getCenter().subtract(origin);
            double distance=delta.length();
            if(distance<0.2||distance>reach||delta.normalize().dot(look)<cone||!player.hasLineOfSight(target))continue;
            if(target.hurt(player.damageSources().playerAttack(player),DragonBreathRules.damage(charge))){
                target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(),40));hits++;
            }
        }
        for(int i=1;i<=10;i++){
            Vec3 pos=origin.add(look.scale(reach*i/10.0));
            player.serverLevel().sendParticles(ParticleTypes.FLAME,pos.x,pos.y,pos.z,3,0.15+i*0.04,0.11+i*0.025,0.15+i*0.04,0.008);
            if(i%3==0)player.serverLevel().sendParticles(ParticleTypes.SMOKE,pos.x,pos.y,pos.z,2,0.22,0.15,0.22,0.012);
        }
        player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.BLAZE_SHOOT,SoundSource.PLAYERS,1.3f,0.75f+charge/180f);
        return "First Exhalation hit "+hits+" hostile creatures; charge "+(charge/20.0)+"s.";
    }
}
