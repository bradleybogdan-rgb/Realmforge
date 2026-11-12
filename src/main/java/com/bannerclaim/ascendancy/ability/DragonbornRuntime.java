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
    private static final Set<UUID> UNFURLED=new HashSet<>();
    private static final int MIN_INHALE=12,MAX_INHALE=65,COOLDOWN=100;
    private DragonbornRuntime(){}
    public static void clear(ServerPlayer player){
        INHALES.remove(player.getUUID());
        UNFURLED.remove(player.getUUID());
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
        // Preserve the original once-per-second cost for non-gliding players.
        // A deployed glide still receives a physics update every server tick.
        if(player.tickCount%20!=0 && !player.isShiftKeyDown()
                && !UNFURLED.contains(player.getUUID()))return;
        Progress p=Progress.load(player);
        if(!"dragonborn".equals(p.primary)){
            if(player.tickCount%20==0)clear(player);
            return;
        }
        // The discovery pass remains bounded to once per second. Physics runs
        // every tick, because a one-second movement correction is not playable.
        if(player.tickCount%20==0){
            Long start=INHALES.get(player.getUUID());
            if(start!=null&&player.serverLevel().getGameTime()-start>MAX_INHALE+20){
                INHALES.remove(player.getUUID());
                player.sendSystemMessage(Component.literal("Your breath escapes unshaped."));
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
        Vec3 velocity=player.getDeltaMovement();
        boolean deploy=DragonGlidePhysics.eligible(
            true,p.unlocked.contains("db_wings"),player.isShiftKeyDown(),
            !player.onGround() && velocity.y < -0.05,
            player.isPassenger(),player.isInWater()||player.isInLava(),
            player.isFallFlying(),player.getAbilities().flying||player.isSpectator());
        if(!deploy){
            UNFURLED.remove(player.getUUID());
            return;
        }
        if(UNFURLED.add(player.getUUID()))
            player.serverLevel().playSound(null,player.blockPosition(),
                SoundEvents.ENDER_DRAGON_FLAP,SoundSource.PLAYERS,0.65f,1.35f);
        Vec3 look=player.getLookAngle();
        boolean gripping=p.unlocked.contains("db_talons")&&player.horizontalCollision;
        var motion=DragonGlidePhysics.step(velocity.x,velocity.y,velocity.z,
            look.x,look.y,look.z,p.unlocked.contains("db_glide"),gripping);
        if(motion.active()){
            player.setDeltaMovement(motion.x(),motion.y(),motion.z());
            player.hasImpulse=true;
            if(DragonGlidePhysics.safeLanding(motion.y()))player.fallDistance=0;
        }
    }
    /** First invocation inhales; second invocation after >=12 ticks releases. */
    public static String breath(ServerPlayer player){
        Progress p=Progress.load(player);
        if(!"dragonborn".equals(p.primary))return "Only Dragonborn can use Breathcraft.";
        if(!p.unlocked.contains("db_breathcraft"))return "First Exhalation is not yet awakened.";
        long now=player.serverLevel().getGameTime();
        UUID id=player.getUUID();Long start=INHALES.get(id);
        if(start==null){
            if(now-p.lastDragonBreathTick<COOLDOWN)return "Wyrmheart recovering.";
            INHALES.put(id,now);
            player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.PLAYERS,0.45f,1.45f);
            return "Inhaling... repeat /ascendancy dragon breath to exhale.";
        }
        long elapsed=now-start;
        if(elapsed<MIN_INHALE){
            INHALES.remove(id);
            return "Breath interrupted before enough pressure built.";
        }
        INHALES.remove(id);
        if(elapsed>MAX_INHALE)return "The breath escaped before release.";
        int charge=(int)elapsed;
        p.lastDragonBreathTick=now;p.save(player);
        Vec3 origin=player.getEyePosition(),look=player.getLookAngle().normalize();
        double reach=Math.min(12,5+charge*0.11),cone=charge>=45?0.70:0.79;
        int hits=0;
        for(LivingEntity target:player.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(reach),
                entity->entity instanceof Enemy&&entity.isAlive())){
            Vec3 delta=target.getBoundingBox().getCenter().subtract(origin);
            double distance=delta.length();
            if(distance<0.2||distance>reach||delta.normalize().dot(look)<cone||!player.hasLineOfSight(target))continue;
            if(target.hurt(player.damageSources().playerAttack(player),2.0f+Math.min(5f,charge*0.085f))){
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
