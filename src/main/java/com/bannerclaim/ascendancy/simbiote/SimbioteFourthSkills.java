package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * Milestone V: five fourth-generation skills, fifteen distinct behavior modes.
 * Focused on the individual host and temporary external anatomy, not colonies.
 * All target selection and purchasing are server-owned. No world block edits,
 * player infection, remote camera, possession, or dimension skipping.
 */
public final class SimbioteFourthSkills {
    private static final String KEY="RealmforgeSimbiote";
    private SimbioteFourthSkills(){}
    private static CompoundTag tag(ServerPlayer p){return p.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer p,CompoundTag state){p.getPersistentData().put(KEY,state);}
    private static String dimension(ServerPlayer p){return p.level().dimension().location().toString();}
    private static String mode(Progress p,SimbioteSkillRules.Skill skill){
        SimbioteSkillRules.Mode chosen=SimbioteSkillRules.selected(p,skill);
        return chosen==null?skill.modes().get(0).id():chosen.id();
    }
    private static int cost(String id){return switch(id){
        case "adaptive_organs"->18;
        case "false_flesh"->16;
        case "contagion"->19;
        case "creepweave"->18;
        case "inhabit"->20;
        default->100;
    };}
    private static int recovery(String id){return switch(id){
        case "adaptive_organs"->190;
        case "false_flesh"->180;
        case "contagion"->140;
        case "creepweave"->250;
        case "inhabit"->180;
        default->400;
    };}
    private static void pulse(ServerPlayer p,Vec3 at,int amount,float pitch){
        p.serverLevel().sendParticles(ParticleTypes.MYCELIUM,at.x,at.y,at.z,amount,.32,.24,.32,.02);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.53f,pitch);
    }
    private static List<LivingEntity> hostiles(ServerPlayer p,Vec3 center,double radius){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,
            new AABB(center,center).inflate(radius),
            entity->entity!=p&&entity instanceof Enemy&&entity.isAlive());
    }
    private static LivingEntity aimed(ServerPlayer p,double range){
        LivingEntity best=null;double alignment=.84d;
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle();
        for(LivingEntity entity:hostiles(p,p.position(),range)){
            Vec3 delta=entity.getEyePosition().subtract(eye);
            if(delta.lengthSqr()<1||delta.lengthSqr()>range*range||!p.hasLineOfSight(entity))continue;
            double dot=delta.normalize().dot(look);
            if(dot>alignment){alignment=dot;best=entity;}
        }
        if(best==null)throw new IllegalArgumentException("Aim at an eligible visible hostile creature within "+(int)range+" blocks.");
        return best;
    }
    private static LivingEntity carrier(ServerPlayer player,CompoundTag state,long now){
        for(String prefix:List.of("seed","carrier")){
            long end=state.getLong(prefix+"Until");
            if(end<=now||!dimension(player).equals(state.getString(prefix+"Dimension")))continue;
            var entity=player.serverLevel().getEntity(state.getInt(prefix+"Entity"));
            if(entity instanceof LivingEntity living&&living instanceof Enemy&&living.isAlive()
                &&living.distanceToSqr(player)<11d*11d&&player.hasLineOfSight(living))
                return living;
        }
        throw new IllegalArgumentException("First establish a visible live infection with Parasitic Seed or Infectious Touch.");
    }
    private static void anchor(ServerPlayer player,CompoundTag state,String prefix,long end){
        state.putLong(prefix+"Until",end);
        state.putString(prefix+"Dimension",dimension(player));
        BlockPos feet=player.blockPosition();
        state.putDouble(prefix+"X",feet.getX()+.5d);
        state.putDouble(prefix+"Y",feet.getY());
        state.putDouble(prefix+"Z",feet.getZ()+.5d);
    }
    private static Vec3 anchorPoint(CompoundTag state,String prefix){
        return new Vec3(state.getDouble(prefix+"X"),state.getDouble(prefix+"Y"),state.getDouble(prefix+"Z"));
    }
    public static String cast(ServerPlayer player,String id){
        Progress progress=Progress.load(player);
        SimbioteSkillRules.Skill skill=SimbioteSkillRules.skill(id);
        if(skill==null||!SimbioteSkillRules.FOURTH_SKILLS.contains(skill)
            ||!"simbiote".equals(progress.primary)||!skill.path().equals(progress.archetype)
            ||!SimbioteSkillRules.owns(progress,skill))
            throw new IllegalArgumentException("This fourth-generation organ is not integrated.");
        if(!player.isAlive()||player.isSpectator())throw new IllegalArgumentException("A living host is required.");
        CompoundTag state=tag(player);long now=player.serverLevel().getGameTime();
        if(now<state.getLong("nextSkill_"+id))throw new IllegalArgumentException("The biological organ is still recovering.");
        if(state.getInt("biomass")<cost(id)||state.getInt("strain")>85)
            throw new IllegalArgumentException("Insufficient biomass or excessive strain.");
        String behavior=mode(progress,skill),message;
        switch(id){
            case "adaptive_organs" -> {
                if("echo_lung".equals(behavior)){
                    anchor(player,state,"echoLung",now+120);
                    int nearby=hostiles(player,player.position(),13d).size();
                    message="A resonant lung pulses through nearby solid terrain and detects "+nearby+" hostile life signs.";
                }else if("thermal_mantle".equals(behavior)){
                    player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,165,0));
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,165,0));
                    message="Insulating skin and emergency respiratory tissue fold around the host.";
                }else{
                    if(!player.isCrouching()||!player.onGround()||player.getFoodData().getFoodLevel()<8)
                        throw new IllegalArgumentException("Crouch on solid ground with eight hunger points to begin the molt.");
                    if(player.getHealth()>=player.getMaxHealth())
                        throw new IllegalArgumentException("The host has no wounds requiring emergency regrowth.");
                    player.getFoodData().setFoodLevel(player.getFoodData().getFoodLevel()-2);
                    anchor(player,state,"molt",now+95);
                    message="The host curls into a vulnerable, stationary cocoon that gradually repairs damaged tissue.";
                }
            }
            case "false_flesh" -> {
                if("scent_masque".equals(behavior)&&!player.isCrouching())
                    throw new IllegalArgumentException("Crouch to quiet your own biological trail.");
                Vec3 point=player.position();
                if("false_footfalls".equals(behavior)){
                    Vec3 look=player.getLookAngle();
                    Vec3 across=new Vec3(-look.z,0,look.x);
                    if(across.lengthSqr()>.01d)point=point.add(across.normalize().scale(4d));
                }
                state.putLong("falseFleshUntil",now+120);
                state.putString("falseFleshMode",behavior);
                state.putString("falseFleshDimension",dimension(player));
                state.putDouble("falseFleshX",point.x);
                state.putDouble("falseFleshY",point.y);
                state.putDouble("falseFleshZ",point.z);
                message=switch(behavior){
                    case "lure_husk"->"A temporary shed-skin echo lingers where your body stood.";
                    case "false_footfalls"->"False biological footfalls spread along a decoy route.";
                    default->"Your own scent signal is muted, disrupting eligible pursuing hunters.";
                };
                pulse(player,point.add(0,1d,0),16,.86f);
            }
            case "contagion" -> {
                LivingEntity source=carrier(player,state,now);
                if("antibody_harvest".equals(behavior)){
                    state.putLong("seedUntil",0);state.putLong("carrierUntil",0);
                    state.putLong("rewireUntil",0);
                    player.heal(2.0f);
                    state.putInt("biomass",Math.min(100,state.getInt("biomass")+7));
                    message="The temporary infection retracts, converting remaining tissue into a small regenerative pulse.";
                }else{
                    int affected=0;
                    for(LivingEntity candidate:hostiles(player,source.position(),
                            "relay_strain".equals(behavior)?4d:3d)){
                        if(candidate==source&&"relay_strain".equals(behavior))continue;
                        if(affected>=("relay_strain".equals(behavior)?2:5)
                                ||!player.hasLineOfSight(candidate))continue;
                        if(candidate.getMaxHealth()>100.0f)continue;
                        if("relay_strain".equals(behavior))
                            candidate.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,85,1));
                        else candidate.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,85,0));
                        pulse(player,candidate.position().add(0,.7d,0),6,.58f);
                        affected++;
                    }
                    if(affected==0)throw new IllegalArgumentException("No susceptible visible hostiles are within range of the infected carrier.");
                    message="A short-lived biological signal spreads from the carrier to "+affected+" hostile creature"+(affected==1?"":"s")+".";
                }
            }
            case "creepweave" -> {
                if(!player.onGround()||!player.serverLevel().getBlockState(player.blockPosition().below()).blocksMotion())
                    throw new IllegalArgumentException("Stand on solid ground before extruding a creep membrane.");
                anchor(player,state,"creepweave",now+220);
                state.putString("creepweaveMode",behavior);
                message=switch(behavior){
                    case "nerve_mat"->"A temporary sensory mat settles across nearby ground, registering enemy footsteps.";
                    case "trip_tissue"->"Living threads tighten beneath hostile footsteps near your body.";
                    default->"The membrane connects the host to the ground, reinforcing your stance while you stay within it.";
                };
            }
            case "inhabit" -> {
                LivingEntity target=aimed(player,8.0d);
                if(!(target instanceof Mob mob)||target.getMaxHealth()>100.0f)
                    throw new IllegalArgumentException("This host's nervous system is too complex for limited inhabitation.");
                if("rejection_reflex".equals(behavior)){
                    Vec3 delta=target.position().subtract(player.position());
                    if(delta.lengthSqr()<.02d)throw new IllegalArgumentException("No room for the rejection reflex.");
                    Vec3 force=delta.normalize().scale(.98d);
                    target.setDeltaMovement(target.getDeltaMovement().add(force.x,.3d,force.z));
                    target.hurtMarked=true;
                    message="The parasite recoils through the hostile nervous system, expelling its target.";
                }else{
                    state.putLong("inhabitUntil",now+("sensory_link".equals(behavior)?150:70));
                    state.putInt("inhabitEntity",mob.getId());
                    state.putString("inhabitDimension",dimension(player));
                    state.putString("inhabitMode",behavior);
                    if("motor_suggestion".equals(behavior)){
                        Vec3 look=player.getLookAngle(),destination=mob.position().add(
                            new Vec3(look.x,0,look.z).scale(4d));
                        state.putDouble("inhabitX",destination.x);
                        state.putDouble("inhabitY",destination.y);
                        state.putDouble("inhabitZ",destination.z);
                        message="A brief parasitic motor suggestion diverts the hostile's pathfinding. The host remains independently embodied.";
                    }else{
                        message="A neural sensor links to the hostile organism. You remain in your original, vulnerable body.";
                    }
                }
                pulse(player,target.position().add(0,.7d,0),11,.63f);
            }
            default -> throw new IllegalArgumentException("Unimplemented fourth-generation anatomy.");
        }
        state.putInt("biomass",Math.max(0,state.getInt("biomass")-cost(id)));
        state.putInt("strain",Math.min(100,state.getInt("strain")+14));
        state.putLong("nextSkill_"+id,now+recovery(id));
        save(player,state);
        pulse(player,player.position().add(0,1d,0),14,.76f);
        return message;
    }
    public static float defend(ServerPlayer player,float damage){
        if(damage<=0||!"simbiote".equals(Progress.load(player).primary))return damage;
        CompoundTag state=tag(player);long now=player.serverLevel().getGameTime();
        if(now<state.getLong("moltUntil")){state.putLong("moltUntil",0);save(player,state);}
        if(now>=state.getLong("creepweaveUntil")||!"rooted_guard".equals(state.getString("creepweaveMode")))
            return damage;
        Vec3 center=anchorPoint(state,"creepweave");
        if(!dimension(player).equals(state.getString("creepweaveDimension"))
                ||!player.onGround()||center.distanceToSqr(player.position())>36d)return damage;
        return damage*.76f;
    }
    public static void tick(ServerPlayer player){
        if(player.tickCount%20!=0||!"simbiote".equals(Progress.load(player).primary))return;
        CompoundTag state=tag(player);long now=player.serverLevel().getGameTime();
        boolean changed=false;
        if(now<state.getLong("echoLungUntil")
                &&dimension(player).equals(state.getString("echoLungDimension"))){
            int count=Math.min(20,hostiles(player,player.position(),13d).size());
            if(count>0)player.displayClientMessage(Component.literal("Echo Lung detects "+count+" hostile life sign"+(count==1?"":"s")+" nearby."),true);
            pulse(player,player.position().add(0,1d,0),4,.61f);
        }
        if(now<state.getLong("moltUntil")){
            Vec3 original=anchorPoint(state,"molt");
            if(!dimension(player).equals(state.getString("moltDimension"))
                    ||!player.isCrouching()||!player.onGround()
                    ||original.distanceToSqr(player.position())>1.5d){
                state.putLong("moltUntil",0);changed=true;
            }else if(player.getHealth()<player.getMaxHealth()){
                player.heal(.8f);
                pulse(player,player.position().add(0,.8d,0),6,.52f);
            }
        }
        if(now<state.getLong("falseFleshUntil")
                &&dimension(player).equals(state.getString("falseFleshDimension"))){
            Vec3 point=anchorPoint(state,"falseFlesh");
            String behavior=state.getString("falseFleshMode");
            if(point.distanceToSqr(player.position())<17d*17d){
                if(!"scent_masque".equals(behavior))pulse(player,point.add(0,1d,0),6,.91f);
                for(Mob mob:player.serverLevel().getEntitiesOfClass(Mob.class,
                        player.getBoundingBox().inflate(11),
                        other->other instanceof Enemy&&other.isAlive()&&other.getTarget()==player)){
                    if(mob.hasLineOfSight(player))continue;
                    if("scent_masque".equals(behavior) && !player.isCrouching())break;
                    mob.setTarget(null);
                    if(!"scent_masque".equals(behavior))mob.getNavigation().moveTo(point.x,point.y,point.z,1d);
                }
            }
        }
        if(now<state.getLong("creepweaveUntil")
                &&dimension(player).equals(state.getString("creepweaveDimension"))){
            Vec3 center=anchorPoint(state,"creepweave");
            if(center.distanceToSqr(player.position())<=12d*12d
                    &&player.serverLevel().hasChunkAt(BlockPos.containing(center))){
                String behavior=state.getString("creepweaveMode");
                pulse(player,center.add(0,.15d,0),6,.49f);
                List<LivingEntity> foes=hostiles(player,center,5d);
                if("nerve_mat".equals(behavior)&&!foes.isEmpty()
                        &&now>=state.getLong("creepweaveNotice")){
                    player.displayClientMessage(Component.literal("Creepweave senses "+foes.size()+" hostile footstep"+(foes.size()==1?"":"s")+"."),true);
                    state.putLong("creepweaveNotice",now+60);changed=true;
                }
                if("trip_tissue".equals(behavior))for(LivingEntity enemy:foes.stream().limit(6).toList()){
                    if(enemy.onGround())
                        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,32,0));
                }
            }else{state.putLong("creepweaveUntil",0);changed=true;}
        }
        if(now<state.getLong("inhabitUntil")
                &&dimension(player).equals(state.getString("inhabitDimension"))){
            var entity=player.serverLevel().getEntity(state.getInt("inhabitEntity"));
            if(!(entity instanceof Mob mob)||!(entity instanceof Enemy)
                    ||!mob.isAlive()||mob.distanceToSqr(player)>12d*12d){
                state.putLong("inhabitUntil",0);changed=true;
            }else if("sensory_link".equals(state.getString("inhabitMode"))){
                player.displayClientMessage(Component.literal("Neural link · "+mob.getName().getString()
                        +" · "+(int)mob.getHealth()+"/"+(int)mob.getMaxHealth()+" vitality"),true);
                pulse(player,mob.position().add(0,1d,0),3,.62f);
            }else if("motor_suggestion".equals(state.getString("inhabitMode"))){
                mob.setTarget(null);
                mob.getNavigation().moveTo(state.getDouble("inhabitX"),state.getDouble("inhabitY"),
                    state.getDouble("inhabitZ"),1d);
                pulse(player,mob.position().add(0,.7d,0),3,.71f);
            }
        }
        if(changed)save(player,state);
    }
    public static void clearTransient(CompoundTag state){
        for(String name:List.of("echoLungUntil","moltUntil","falseFleshUntil","creepweaveUntil","inhabitUntil",
                "creepweaveNotice"))
            state.putLong(name,0);
        state.remove("inhabitEntity");
        state.remove("falseFleshMode");state.remove("creepweaveMode");
        state.remove("inhabitMode");
    }
}
