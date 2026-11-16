package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * First playable class skill per evolution, with 3 authored behavioral modes.
 * No ability here changes world blocks, bypasses an occupied collision volume,
 * or infects players / owned or passive creatures. Monsters only for invasive casts.
 */
public final class SimbioteSkillsRuntime {
    private static final String KEY="RealmforgeSimbiote";
    private SimbioteSkillsRuntime(){}
    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag tag){p.getPersistentData().put(KEY,tag);}
    private static void cue(ServerPlayer p,double x,double y,double z,int count,float pitch){
        p.serverLevel().sendParticles(ParticleTypes.MYCELIUM,x,y,z,count,.25,.3,.25,.015);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.55f,pitch);
    }
    private static LivingEntity lookAtHostile(ServerPlayer p,double distance) {
        Vec3 eye=p.getEyePosition(), look=p.getLookAngle();
        LivingEntity chosen=null;
        double score=.78d;
        for(LivingEntity entity:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(distance),
                e->e!=p && e instanceof Enemy && e.isAlive())) {
            Vec3 dir=entity.getEyePosition().subtract(eye);
            if(dir.lengthSqr()>distance*distance||dir.lengthSqr()<1||!p.hasLineOfSight(entity))continue;
            double dot=dir.normalize().dot(look);
            if(dot>score){score=dot;chosen=entity;}
        }
        if(chosen==null)throw new IllegalArgumentException("Aim at a visible hostile creature within "+(int)distance+" blocks.");
        return chosen;
    }
    private static int cost(String skill){return switch(skill){
        case "fleshshift"->12;case "borrowed_skin"->15;case "infectious_touch"->12;
        case "lurking_limb"->16;case "slipform"->14;default->100;
    };}
    private static int cooldown(String skill){return switch(skill){
        case "fleshshift"->70;case "borrowed_skin"->180;case "infectious_touch"->150;
        case "lurking_limb"->90;case "slipform"->110;default->1000;
    };}
    public static String cast(ServerPlayer player,String skillId) {
        Progress progress=Progress.load(player);
        SimbioteSkillRules.Skill skill=SimbioteSkillRules.skill(skillId);
        if(skill==null||!"simbiote".equals(progress.primary)||!SimbioteSkillRules.owns(progress,skill)
                ||!skill.path().equals(progress.archetype))
            throw new IllegalArgumentException("This evolutionary technique is not integrated into your body.");
        if(player.isSpectator()||!player.isAlive())throw new IllegalArgumentException("A living host is required.");
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        if(now<tag.getLong("nextSkill_"+skillId))
            throw new IllegalArgumentException("Anatomy is recovering from its last exertion.");
        if(tag.getInt("biomass")<cost(skillId)||tag.getInt("strain")+12>100)
            throw new IllegalArgumentException("Biomass or strain prevents this technique.");
        SimbioteSkillRules.Mode chosen=SimbioteSkillRules.selected(progress,skill);
        String mode=chosen==null?skill.modes().get(0).id():chosen.id();
        String message;
        switch(skillId){
            case "fleshshift" -> {
                if("springcoil".equals(mode)){
                    if(!player.onGround())throw new IllegalArgumentException("Springcoil requires solid ground.");
                    Vec3 velocity=player.getDeltaMovement();
                    player.setDeltaMovement(velocity.x,.87d,velocity.z);
                    player.hurtMarked=true;
                    message="The tendon engine coils and launches your body into the air.";
                }else if("skimmer".equals(mode)){
                    if(!player.isInWater())throw new IllegalArgumentException("Skimmer must unfold while submerged.");
                    player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE,140,0));
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,140,0));
                    message="Fins and gill membranes spread through the water.";
                }else{
                    if(!player.onGround())throw new IllegalArgumentException("Fracture Step needs footing.");
                    Vec3 direction=player.getLookAngle();
                    Vec3 horizontal=new Vec3(direction.x,0,direction.z);
                    if(horizontal.lengthSqr()<.03d)throw new IllegalArgumentException("Look toward the direction you wish to launch.");
                    Vec3 velocity=horizontal.normalize().scale(1.32d);
                    player.setDeltaMovement(velocity.x,.24d,velocity.z);
                    player.hurtMarked=true;
                    message="The body releases a horizontal burst of stored tendon tension.";
                }
            }
            case "borrowed_skin" -> {
                if(player.hasEffect(MobEffects.INVISIBILITY))
                    throw new IllegalArgumentException("Wait for existing invisibility to expire before morphing the membrane.");
                if("stillwater".equals(mode)){
                    if(player.getDeltaMovement().horizontalDistanceSqr()>.02d)
                        throw new IllegalArgumentException("Stillwater requires a motionless host.");
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,160,0));
                    tag.putString("maskMode","stillwater");
                    tag.putLong("maskUntil",now+160);
                    message="Living skin imitates its surroundings until you move.";
                }else if("mothveil".equals(mode)){
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,45,0));
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,50,0));
                    tag.putString("maskMode","mothveil");
                    tag.putLong("maskUntil",now+45);
                    message="The outer membrane blurs as you flee.";
                }else{
                    if(!player.isCrouching())throw new IllegalArgumentException("Ghost Scent activates while crouching.");
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,100,0));
                    tag.putString("maskMode","ghost_scent");
                    tag.putLong("maskUntil",now+100);
                    message="The host's sensory signature collapses into silence.";
                }
            }
            case "infectious_touch" -> {
                tag.putLong("infectionUntil",now+200);
                tag.putString("infectionMode",mode);
                message="An invasive organ primes the next direct melee contact with a hostile creature.";
            }
            case "lurking_limb" -> {
                LivingEntity target=lookAtHostile(player,8d);
                Vec3 toward=player.position().subtract(target.position());
                if("snare".equals(mode)){
                    Vec3 impulse=toward.normalize().scale(.85d);
                    target.setDeltaMovement(target.getDeltaMovement().scale(.3d).add(impulse.x,.25d,impulse.z));
                    target.hurtMarked=true;
                    message="A living limb pulls the hostile target toward you.";
                }else if("repulse".equals(mode)){
                    Vec3 impulse=toward.normalize().scale(-1.1d);
                    target.setDeltaMovement(target.getDeltaMovement().scale(.2d).add(impulse.x,.33d,impulse.z));
                    target.hurtMarked=true;
                    message="Extruded sinew repels the hostile target.";
                }else{
                    Vec3 impulse=toward.normalize().scale(-1.0d);
                    player.setDeltaMovement(player.getDeltaMovement().scale(.2d).add(impulse.x,.25d,impulse.z));
                    player.hurtMarked=true;
                    message="The living limb launches your body toward its hostile anchor.";
                }
                cue(player,target.getX(),target.getY()+target.getBbHeight()*.5d,target.getZ(),12,.95f);
            }
            case "slipform" -> {
                Vec3 forward=player.getLookAngle();
                Vec3 flat=new Vec3(forward.x,0,forward.z);
                if(flat.lengthSqr()<.02d)throw new IllegalArgumentException("Look horizontally to guide Slipform.");
                flat=flat.normalize();
                Vec3 movement=switch(mode){
                    case "backwash"->flat.scale(-1);
                    case "lateral"->new Vec3(-flat.z,0,flat.x);
                    default->flat;
                };
                // Remain within normal collision/movement hooks; no teleport
                // can bypass a claim wall or siege boundary.
                Vec3 velocity=movement.scale(1.48d);
                player.setDeltaMovement(velocity.x,Math.max(0,player.getDeltaMovement().y),velocity.z);
                player.hurtMarked=true;
                message="Outer tissue flows into a low, directional burst of movement.";
            }
            default -> throw new IllegalArgumentException("Unimplemented morphological technique.");
        }
        tag.putInt("biomass",tag.getInt("biomass")-cost(skillId));
        tag.putInt("strain",Math.min(100,tag.getInt("strain")+12));
        tag.putLong("nextSkill_"+skillId,now+cooldown(skillId));
        save(player,tag);
        cue(player,player.getX(),player.getY()+1,player.getZ(),14,.78f);
        return message;
    }
    /** An infection is a limited hit-priming mechanic, not an uncontrolled epidemic. */
    public static void onMelee(ServerPlayer attacker,LivingEntity target){
        if(!(target instanceof Enemy)||target==attacker)return;
        Progress p=Progress.load(attacker);
        SimbioteSkillRules.Skill skill=SimbioteSkillRules.skill("infectious_touch");
        if(!"simbiote".equals(p.primary)||!SimbioteSkillRules.owns(p,skill)
                ||!"virophage".equals(p.archetype))return;
        CompoundTag state=read(attacker);
        long now=attacker.serverLevel().getGameTime();
        if(now>=state.getLong("infectionUntil"))return;
        String mode=state.getString("infectionMode");
        if("atrophy".equals(mode))target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,120,0));
        else if("fever".equals(mode))target.addEffect(new MobEffectInstance(MobEffects.POISON,75,0));
        else target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,110,1));
        state.putLong("infectionUntil",0);
        state.putInt("carrierEntity",target.getId());
        state.putLong("carrierUntil",now+120);
        state.putString("carrierDimension",attacker.level().dimension().location().toString());
        save(attacker,state);
        cue(attacker,target.getX(),target.getY()+.6d,target.getZ(),16,.53f);
    }
    /** Only cancel invisibility owned by Simbiote; never change other Callings' effects. */
    public static void tick(ServerPlayer player){
        if(player.tickCount%5!=0||!"simbiote".equals(Progress.load(player).primary))return;
        CompoundTag state=read(player);
        long now=player.serverLevel().getGameTime();
        if(now>=state.getLong("maskUntil"))return;
        String mask=state.getString("maskMode");
        boolean disrupted="stillwater".equals(mask)&&player.getDeltaMovement().horizontalDistanceSqr()>.025d
            ||"ghost_scent".equals(mask)&&!player.isCrouching();
        if(disrupted){
            // Do not clear another system's longer invisibility acquired during masking.
            var current=player.getEffect(MobEffects.INVISIBILITY);
            if(current!=null&&current.getAmplifier()==0
                    &&current.getDuration()<=(int)(state.getLong("maskUntil")-now)+8)
                player.removeEffect(MobEffects.INVISIBILITY);
            state.putLong("maskUntil",0);
            state.putString("maskMode","");
            save(player,state);
            player.displayClientMessage(Component.literal("The camouflage membrane destabilizes."),true);
        }
    }
}
