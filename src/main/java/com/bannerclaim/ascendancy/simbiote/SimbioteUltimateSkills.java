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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * Five fully server-owned active ultimate skills. Each has three distinct
 * modes and a bounded lifetime. Their source-level gameplay is real, but
 * does not claim final 3D anatomical model/sound parity.
 *
 * No hostile body becomes another player, no saved inventory changes, no
 * world edit, no forced chunks, no teleportation and no player infection.
 */
public final class SimbioteUltimateSkills {
    private static final String KEY="RealmforgeSimbiote";
    private static final int MAX_STRAIN=100;
    private SimbioteUltimateSkills(){}
    private static CompoundTag read(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag state){p.getPersistentData().put(KEY,state);}
    private static String dimension(ServerPlayer p){return p.level().dimension().location().toString();}
    private static Vec3 point(CompoundTag tag,String prefix){
        return new Vec3(tag.getDouble(prefix+"X"),tag.getDouble(prefix+"Y"),tag.getDouble(prefix+"Z"));
    }
    private static void point(CompoundTag tag,String prefix,Vec3 pos){
        tag.putDouble(prefix+"X",pos.x);tag.putDouble(prefix+"Y",pos.y);tag.putDouble(prefix+"Z",pos.z);
    }
    private static void cue(ServerPlayer p,Vec3 v,int amount,float pitch){
        p.serverLevel().sendParticles(ParticleTypes.MYCELIUM,v.x,v.y,v.z,amount,.50,.55,.50,.028);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.7f,pitch);
    }
    private static List<LivingEntity> enemies(ServerPlayer p,Vec3 origin,double reach){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(reach),
            e->e.isAlive()&&e instanceof Enemy&&e!=p);
    }
    private static LivingEntity aimed(ServerPlayer p,double range){
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle();
        LivingEntity best=null;double score=.83d;
        for(LivingEntity enemy:enemies(p,p.position(),range)){
            Vec3 delta=enemy.getEyePosition().subtract(eye);
            if(delta.lengthSqr()<1.0d||delta.lengthSqr()>range*range||!p.hasLineOfSight(enemy))continue;
            double dot=delta.normalize().dot(look);
            if(dot>score){score=dot;best=enemy;}
        }
        if(best==null)throw new IllegalArgumentException("Aim at a visible hostile creature within "+(int)range+" blocks.");
        return best;
    }
    private static LivingEntity infected(ServerPlayer p,CompoundTag state,long tick){
        for(String prefix:List.of("seed","carrier")){
            if(state.getLong(prefix+"Until")<=tick
                    ||!dimension(p).equals(state.getString(prefix+"Dimension")))continue;
            Entity candidate=p.serverLevel().getEntity(state.getInt(prefix+"Entity"));
            if(candidate instanceof LivingEntity target && target instanceof Enemy && target.isAlive()
                    &&target.getMaxHealth()<=100 &&target.distanceToSqr(p)<12d*12d
                    &&p.hasLineOfSight(target))return target;
        }
        throw new IllegalArgumentException("First infect an eligible hostile using Parasitic Seed or Infectious Touch.");
    }
    private static int price(String name){return switch(name){
        case "apex_mutation"->28;
        case "perfect_impostor"->26;
        case "host_assimilation"->27;
        case "monstrous_emergence"->30;
        case "reconstitution"->29;
        default->100;
    };}
    private static String mode(Progress p,SimbioteSkillRules.Skill skill){
        var choice=SimbioteSkillRules.selected(p,skill);
        return choice==null?skill.modes().get(0).id():choice.id();
    }
    private static boolean active(CompoundTag state,long now,String skill,String mode){
        return state.getLong("ultimateUntil")>now &&skill.equals(state.getString("ultimateSkill"))
                &&mode.equals(state.getString("ultimateMode"));
    }
    public static String cast(ServerPlayer player,String id){
        Progress progress=Progress.load(player);
        SimbioteSkillRules.Skill skill=SimbioteSkillRules.skill(id);
        if(skill==null||!SimbioteSkillRules.ULTIMATE_SKILLS.contains(skill)
                ||!"simbiote".equals(progress.primary)||!skill.path().equals(progress.archetype)
                ||!SimbioteSkillRules.owns(progress,skill))
            throw new IllegalArgumentException("The final biological Ascendancy has not been integrated.");
        if(!player.isAlive()||player.isSpectator())throw new IllegalArgumentException("An embodied living host is required.");
        CompoundTag state=read(player);
        long now=player.serverLevel().getGameTime();
        String behavior=mode(progress,skill);

        // Somatic Recall is an anchored *two-stage* physical action.
        // Its second use only contracts a finite tendon; it does not teleport.
        if("reconstitution".equals(id)&&"recall".equals(behavior)
                &&active(state,now,id,behavior)&&dimension(player).equals(state.getString("ultimateDimension"))){
            Vec3 home=point(state,"recall");
            Vec3 offset=home.subtract(player.position());
            if(offset.lengthSqr()<4d||offset.lengthSqr()>18d*18d)
                throw new IllegalArgumentException("The memory tendon needs two to eighteen blocks of clear range.");
            Vec3 impulse=offset.normalize().scale(1.36d);
            player.setDeltaMovement(player.getDeltaMovement().scale(.25d).add(impulse.x,
                    impulse.y+.15d,impulse.z));
            player.hurtMarked=true;
            state.putLong("ultimateUntil",0);
            save(player,state);
            cue(player,home.add(0,1d,0),20,.76f);
            return "Somatic Recall contracts toward the original body anchor through normal collision.";
        }
        if(now<state.getLong("nextUltimate_"+id))
            throw new IllegalArgumentException("Apex tissue is rebuilding. This Ascendancy has not finished recovering.");
        if(state.getInt("biomass")<price(id)||state.getInt("strain")+22>MAX_STRAIN)
            throw new IllegalArgumentException("This transformation requires more biomass or less physiological strain.");
        if(state.getLong("ultimateUntil")>now)
            throw new IllegalArgumentException("Retract the existing apex morphology before changing its identity.");

        String text;
        int duration=220;
        switch(id){
            case "apex_mutation" -> {
                if("aerial".equals(behavior)&&!player.onGround()){
                    // Starting airborne is permitted; game movement still handles collision.
                }
                if("juggernaut".equals(behavior)){
                    duration=260;
                    text="A heavy apex carapace emerges. It absorbs blows and periodically repels close hostile contact.";
                }else if("hunter".equals(behavior)){
                    duration=235;
                    text="Predatory legs unfurl. Your strikes and movement gain violent, directional momentum.";
                }else{
                    duration=300;
                    text="A wide flight membrane unfolds. Airborne movement becomes a controlled glide, never a teleport.";
                }
            }
            case "perfect_impostor" -> {
                if("facsimile".equals(behavior)){
                    if(read(player).getList("morphCompleted",8).isEmpty())
                        throw new IllegalArgumentException("Archive an observed Morphogenesis specimen before assuming its camouflage.");
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,160,0));
                    duration=160;
                    text="The host adopts an adaptive biological surface; it becomes indistinct without becoming invulnerable.";
                }else if("mirrored_prey".equals(behavior)){
                    duration=175;
                    text="Living false silhouettes peel away, breaking pursuit by creatures that lose visual contact.";
                }else{
                    duration=190;
                    text="Predator instincts are stolen. Your living body prepares a reactive counter to incoming attacks.";
                }
            }
            case "host_assimilation" -> {
                LivingEntity target=infected(player,state,now);
                state.putInt("ultimateTarget",target.getId());
                state.putString("ultimateTargetDimension",dimension(player));
                if("devour".equals(behavior)){
                    duration=100;
                    text="The parasite begins a brief, interruptible siphon from the infected hostile.";
                }else if("nerve_crown".equals(behavior)){
                    for(LivingEntity enemy:enemies(player,target.position(),4.5d).stream().limit(5).toList()){
                        if(enemy.getMaxHealth()>100||!player.hasLineOfSight(enemy))continue;
                        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,100,1));
                        enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,0));
                        cue(player,enemy.position().add(0,.7d,0),7,.60f);
                    }
                    duration=80;
                    text="A neural corona overwhelms susceptible hostile creatures around the infected carrier.";
                }else{
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,165,0));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,150,0));
                    duration=165;
                    text="Assimilated tissue shelters the host with a limited healing and resistant membrane.";
                }
                state.putLong("seedUntil",0);
                state.putLong("carrierUntil",0);
                cue(player,target.position().add(0,.8d,0),17,.55f);
            }
            case "monstrous_emergence" -> {
                if("rootspine".equals(behavior)){
                    if(!player.onGround()||!player.serverLevel().getBlockState(player.blockPosition().below()).blocksMotion())
                        throw new IllegalArgumentException("Rootspine requires contact with solid terrain.");
                    point(state,"ultimateRoot",player.position());
                    duration=215;
                    text="Short-lived living roots reach into the nearby ground, resisting enemy approach.";
                }else if("living_aegis".equals(behavior)){
                    state.putInt("ultimateGuardCharges",3);
                    duration=230;
                    text="Three articulated external limbs form an intercepting defensive canopy.";
                }else{
                    duration=200;
                    text="Colossal arms unfurl around your body to repel nearby hostile attackers.";
                }
            }
            case "reconstitution" -> {
                if("cocoon".equals(behavior)){
                    if(!player.onGround()||!player.isCrouching())
                        throw new IllegalArgumentException("Plant the rebirth cocoon by crouching on solid ground.");
                    duration=180;
                    text="A single-use, visible cocoon grows around the vulnerable host, ready to interrupt one lethal blow.";
                }else if("scatter".equals(behavior)){
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,120,1));
                    duration=120;
                    text="Surface tissue scatters into an evasive membrane. Your original body stays present and vulnerable.";
                }else{
                    if(!player.onGround())throw new IllegalArgumentException("A living somatic anchor must begin on the ground.");
                    point(state,"recall",player.position());
                    duration=240;
                    text="The body records its current position in a living umbilical thread. Cast again to contract toward it.";
                }
            }
            default -> throw new IllegalArgumentException("Unknown final organism.");
        }
        state.putString("ultimateSkill",id);
        state.putString("ultimateMode",behavior);
        state.putString("ultimateDimension",dimension(player));
        state.putLong("ultimateUntil",now+duration);
        state.putLong("nextUltimate_"+id,now+920);
        state.putInt("biomass",Math.max(0,state.getInt("biomass")-price(id)));
        state.putInt("strain",Math.min(100,state.getInt("strain")+22));
        save(player,state);
        SimbioteApexFX.emerge(player,id,behavior);
        return text;
    }
    /** Incoming damage is already validated by the event that invokes this hook. */
    public static float defend(ServerPlayer player,float incoming){
        if(incoming<=0||!"simbiote".equals(Progress.load(player).primary))return incoming;
        CompoundTag state=read(player);
        long now=player.serverLevel().getGameTime();
        if(state.getLong("ultimateUntil")<=now||!dimension(player).equals(state.getString("ultimateDimension")))
            return incoming;
        String skill=state.getString("ultimateSkill"),mode=state.getString("ultimateMode");
        if("apex_mutation".equals(skill)&&"juggernaut".equals(mode))return incoming*.64f;
        if("monstrous_emergence".equals(skill)&&"living_aegis".equals(mode)
                &&state.getInt("ultimateGuardCharges")>0){
            state.putInt("ultimateGuardCharges",state.getInt("ultimateGuardCharges")-1);
            save(player,state);
            cue(player,player.position().add(0,1d,0),13,.54f);
            return incoming*.40f;
        }
        if("perfect_impostor".equals(skill)&&"stolen_instinct".equals(mode)){
            state.putLong("ultimateUntil",0);
            save(player,state);
            return incoming*.55f;
        }
        if("reconstitution".equals(skill)&&"cocoon".equals(mode)
                &&incoming>=player.getHealth()&&player.getHealth()>0){
            state.putLong("ultimateUntil",0);
            save(player,state);
            player.heal(Math.min(7f,player.getMaxHealth()-player.getHealth()));
            cue(player,player.position().add(0,1d,0),30,.51f);
            return 0f;
        }
        if("reconstitution".equals(skill)&&"scatter".equals(mode))return incoming*.8f;
        return incoming;
    }
    public static float strike(ServerPlayer player,LivingEntity target,float damage){
        if(damage<=0||target==player||!(target instanceof Enemy)
                ||!"simbiote".equals(Progress.load(player).primary))return damage;
        CompoundTag state=read(player);
        long now=player.serverLevel().getGameTime();
        if(!dimension(player).equals(state.getString("ultimateDimension"))
                ||!active(state,now,"apex_mutation","hunter"))return damage;
        Vec3 away=target.position().subtract(player.position());
        if(away.lengthSqr()>.01d){
            Vec3 launch=away.normalize().scale(.35d);
            target.setDeltaMovement(target.getDeltaMovement().add(launch.x,.10d,launch.z));
            target.hurtMarked=true;
        }
        return damage+3f;
    }
    public static void tick(ServerPlayer player){
        if(player.tickCount%10!=0||!"simbiote".equals(Progress.load(player).primary))return;
        CompoundTag state=read(player);long now=player.serverLevel().getGameTime();
        if(state.getLong("ultimateUntil")<=now)return;
        if(!dimension(player).equals(state.getString("ultimateDimension"))){
            clearTransient(state);save(player,state);return;
        }
        String skill=state.getString("ultimateSkill"),mode=state.getString("ultimateMode");
        SimbioteApexFX.sustain(player,skill,mode);
        // Sustained apex organs require maintenance and cannot remain active at zero biomass.
        if(player.tickCount%40==0){
            if(state.getInt("biomass")<2){clearTransient(state);save(player,state);
                player.displayClientMessage(Component.literal("Apex anatomy retracts from metabolic exhaustion."),true);
                return;}
            state.putInt("biomass",state.getInt("biomass")-2);save(player,state);
        }
        if("apex_mutation".equals(skill)){
            if("hunter".equals(mode)){
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,28,1));
                player.addEffect(new MobEffectInstance(MobEffects.JUMP,28,0));
            }else if("aerial".equals(mode)&&!player.onGround()){
                Vec3 d=player.getDeltaMovement();
                Vec3 look=player.getLookAngle(),flat=new Vec3(look.x,0,look.z);
                if(flat.lengthSqr()>.01d){
                    flat=flat.normalize().scale(.12d);
                    double speed=Math.min(.62d,Math.hypot(d.x+flat.x,d.z+flat.z));
                    Vec3 heading=new Vec3(d.x+flat.x,0,d.z+flat.z);
                    if(heading.lengthSqr()>.001d){
                        heading=heading.normalize().scale(speed);
                        player.setDeltaMovement(heading.x,Math.max(-.15d,d.y),heading.z);
                        player.hurtMarked=true;
                    }
                }
            }else if("juggernaut".equals(mode)&&now%40<10){
                for(LivingEntity mob:enemies(player,player.position(),2.8d).stream().limit(4).toList()){
                    Vec3 outward=mob.position().subtract(player.position());
                    if(outward.lengthSqr()<.1d)continue;
                    outward=outward.normalize().scale(.32d);
                    mob.setDeltaMovement(mob.getDeltaMovement().add(outward.x,.12d,outward.z));mob.hurtMarked=true;
                }
            }
        }
        if("perfect_impostor".equals(skill)){
            if("facsimile".equals(mode)){
                for(LivingEntity enemy:enemies(player,player.position(),5d)){
                    if(enemy instanceof Mob mob&&mob.getTarget()==player&&!mob.hasLineOfSight(player)){
                        mob.setTarget(null);
                    }
                }
                if(player.isSprinting()){
                    clearTransient(state);save(player,state);
                    player.removeEffect(MobEffects.INVISIBILITY);
                    return;
                }
            }else if("mirrored_prey".equals(mode)){
                Vec3 forward=player.getLookAngle(),across=new Vec3(-forward.z,0,forward.x);
                if(across.lengthSqr()>.01d)across=across.normalize().scale(1.5d);
                cue(player,player.position().add(across).add(0,1d,0),5,1.11f);
                for(LivingEntity enemy:enemies(player,player.position(),9d)){
                    if(enemy instanceof Mob mob&&mob.getTarget()==player&&!mob.hasLineOfSight(player)){
                        mob.setTarget(null);
                        mob.getNavigation().moveTo(player.getX()+across.x,player.getY(),player.getZ()+across.z,1d);
                    }
                }
            }
        }
        if("host_assimilation".equals(skill)&&"devour".equals(mode)){
            Entity entity=player.serverLevel().getEntity(state.getInt("ultimateTarget"));
            if(!(entity instanceof LivingEntity victim)||!(victim instanceof Enemy)||!victim.isAlive()
                    ||victim.distanceToSqr(player)>10d*10d||!player.hasLineOfSight(victim)){
                clearTransient(state);save(player,state);return;
            }
            if(victim.hurt(player.damageSources().playerAttack(player),1.5f))
                player.heal(1.0f);
            cue(player,victim.position().add(0,.8d,0),7,.58f);
        }
        if("monstrous_emergence".equals(skill)){
            if("colossus".equals(mode)&&now%40<10){
                for(LivingEntity enemy:enemies(player,player.position(),3.2d).stream().limit(5).toList()){
                    Vec3 outward=enemy.position().subtract(player.position());
                    if(outward.lengthSqr()<.1d)continue;
                    outward=outward.normalize().scale(.72d);
                    enemy.setDeltaMovement(enemy.getDeltaMovement().add(outward.x,.18d,outward.z));
                    enemy.hurtMarked=true;
                    cue(player,enemy.position().add(0,.6d,0),6,.55f);
                }
            }else if("rootspine".equals(mode)){
                Vec3 anchor=point(state,"ultimateRoot");
                if(anchor.distanceToSqr(player.position())>12d*12d||!player.onGround()){
                    clearTransient(state);save(player,state);return;
                }
                for(LivingEntity enemy:enemies(player,anchor,5d).stream().limit(6).toList())
                    if(enemy.onGround() && player.hasLineOfSight(enemy))
                        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,28,1));
                player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,anchor.x,anchor.y+.1d,anchor.z,
                    12,2.8d,.15d,2.8d,.009d);
            }
        }
        if("reconstitution".equals(skill)&&"scatter".equals(mode)){
            player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,player.getX(),player.getY()+1,
                player.getZ(),9,.55,.45,.55,.04);
        }
    }
    public static void clearTransient(CompoundTag state){
        state.putLong("ultimateUntil",0);
        state.putString("ultimateSkill","");
        state.putString("ultimateMode","");
        state.putInt("ultimateGuardCharges",0);
        state.remove("ultimateTarget");
    }
}
