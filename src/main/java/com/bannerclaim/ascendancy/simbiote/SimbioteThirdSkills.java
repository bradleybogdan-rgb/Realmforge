package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * Third evolutionary organ per path. All cast/impact/tick mechanics are
 * server-authored and respect ordinary block collision and Claim permissions.
 * No world edits, permanent colonies, autonomous body switching, or player infection.
 */
public final class SimbioteThirdSkills {
    private static final String KEY="RealmforgeSimbiote";
    private static final int STRAIN=13;
    private SimbioteThirdSkills(){}
    private static CompoundTag read(ServerPlayer player){return player.getPersistentData().getCompound(KEY);}
    private static void save(ServerPlayer player,CompoundTag tag){player.getPersistentData().put(KEY,tag);}
    private static void cue(ServerPlayer player,Vec3 target,int count,float pitch){
        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,target.x,target.y,target.z,count,.30,.25,.30,.018);
        player.serverLevel().playSound(null,player.blockPosition(),SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.5f,pitch);
    }
    private static String mode(Progress p,SimbioteSkillRules.Skill skill){
        var selected=SimbioteSkillRules.selected(p,skill);
        return selected==null?skill.modes().get(0).id():selected.id();
    }
    private static int price(String id){return switch(id){
        case "tendon_engine"->15;
        case "mimic_anatomy"->14;
        case "cellular_rewriting"->18;
        case "bone_bloom"->17;
        case "empty_husk"->15;
        default->100;
    };}
    private static int recovery(String id){return switch(id){
        case "tendon_engine"->95;
        case "mimic_anatomy"->130;
        case "cellular_rewriting"->160;
        case "bone_bloom"->115;
        case "empty_husk"->125;
        default->200;
    };}
    private static List<LivingEntity> hostiles(ServerPlayer player,double radius){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(radius),
            entity->entity!=player&&entity.isAlive()&&entity instanceof Enemy);
    }
    private static LivingEntity target(ServerPlayer player,double radius){
        Vec3 eye=player.getEyePosition(),look=player.getLookAngle();
        LivingEntity found=null;double best=.86d;
        for(LivingEntity candidate:hostiles(player,radius)){
            Vec3 offset=candidate.getEyePosition().subtract(eye);
            if(offset.lengthSqr()<1d||offset.lengthSqr()>radius*radius||!player.hasLineOfSight(candidate))continue;
            double dot=offset.normalize().dot(look);
            if(dot>best){best=dot;found=candidate;}
        }
        if(found==null)throw new IllegalArgumentException("Look at a visible hostile creature within "+(int)radius+" blocks.");
        return found;
    }
    private static boolean hasSample(ServerPlayer player,String id){
        var state=read(player);
        for(var n:state.getList("morphCompleted",8))if(n.getAsString().equals(id))return true;
        return false;
    }
    private static boolean nearSurface(ServerPlayer player){
        Vec3 eye=player.getEyePosition();
        Vec3 toward=player.getLookAngle();
        HitResult hit=player.level().clip(new ClipContext(eye,eye.add(toward.scale(5d)),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        return hit instanceof BlockHitResult block && hit.getType()==HitResult.Type.BLOCK
            &&block.getDirection().getAxis()!=Direction.Axis.Y;
    }
    public static String cast(ServerPlayer player,String id){
        Progress progress=Progress.load(player);
        var skill=SimbioteSkillRules.skill(id);
        if(!"simbiote".equals(progress.primary)||skill==null||!SimbioteSkillRules.THIRD_SKILLS.contains(skill)
                ||!SimbioteSkillRules.owns(progress,skill)||!skill.path().equals(progress.archetype))
            throw new IllegalArgumentException("This third-generation biological organ is not integrated.");
        if(!player.isAlive()||player.isSpectator())throw new IllegalArgumentException("A living host is required.");
        CompoundTag tag=read(player);long now=player.serverLevel().getGameTime();
        if(now<tag.getLong("nextSkill_"+id))throw new IllegalArgumentException("This organ is still recovering.");
        if(tag.getInt("biomass")<price(id)||tag.getInt("strain")+STRAIN>100)
            throw new IllegalArgumentException("Biomass or biological strain prevents this mutation.");
        String behavior=mode(progress,skill), message;
        switch(id){
            case "tendon_engine" -> {
                if("ceiling_winch".equals(behavior)){
                    HitResult hit=player.pick(12,0,false);
                    if(!(hit instanceof BlockHitResult block)||hit.getType()!=HitResult.Type.BLOCK
                            ||block.getLocation().y<player.getY()+2)
                        throw new IllegalArgumentException("Aim at a reachable overhead solid surface.");
                    Vec3 toward=block.getLocation().subtract(player.position());
                    if(toward.lengthSqr()>145||toward.lengthSqr()<3)
                        throw new IllegalArgumentException("That ceiling is beyond your tendon reach.");
                    Vec3 impulse=toward.normalize().scale(1.10d);
                    player.setDeltaMovement(player.getDeltaMovement().scale(.22d).add(impulse));
                    player.hurtMarked=true;
                    message="A living tendon catches the overhead surface and lifts your body.";
                }else if("impact_brace".equals(behavior)){
                    if(tag.getLong("braceUntil")>now)throw new IllegalArgumentException("Impact struts are already deployed.");
                    tag.putLong("braceUntil",now+135);
                    message="Bone struts expand around your spine, braced against the next impact.";
                }else{
                    if(!player.onGround())throw new IllegalArgumentException("Recoil Stride requires footing.");
                    Vec3 look=player.getLookAngle(),horizontal=new Vec3(look.x,0,look.z);
                    if(horizontal.lengthSqr()<.08d)throw new IllegalArgumentException("Look along the desired travel direction.");
                    Vec3 dash=horizontal.normalize().scale(1.58d);
                    player.setDeltaMovement(dash.x,.16d,dash.z);player.hurtMarked=true;
                    message="Muscle fibers recoil to propel the host along the terrain.";
                }
            }
            case "mimic_anatomy" -> {
                if("arachnid_grip".equals(behavior)){
                    if(!hasSample(player,"arthropod"))throw new IllegalArgumentException("First stabilize an arthropod Morphogenesis specimen.");
                    if(!nearSurface(player))throw new IllegalArgumentException("Look toward a nearby vertical wall to attach the hooks.");
                    Vec3 look=player.getLookAngle();player.setDeltaMovement(-look.x*.16d,.72d,-look.z*.16d);
                    player.hurtMarked=true;
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,80,0));
                    message="Spider-like hooks seize the wall and lift your body.";
                }else if("gill_weave".equals(behavior)){
                    if(!hasSample(player,"aquatic"))throw new IllegalArgumentException("First stabilize an aquatic Morphogenesis specimen.");
                    if(!player.isInWater())throw new IllegalArgumentException("This respiratory organ must open underwater.");
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,220,0));
                    player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE,140,0));
                    message="Gills and swimming membranes unfurl in the current.";
                }else{
                    if(!hasSample(player,"predator")&&!hasSample(player,"wildlife"))
                        throw new IllegalArgumentException("Stabilize a predator or wildlife Morphogenesis specimen.");
                    if(!player.onGround())throw new IllegalArgumentException("Predator Gait must begin on the ground.");
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,145,1));
                    player.addEffect(new MobEffectInstance(MobEffects.JUMP,145,0));
                    message="Borrowed leg anatomy lengthens your stride.";
                }
            }
            case "cellular_rewriting" -> {
                LivingEntity victim=target(player,8d);
                if("motor_seizure".equals(behavior)){
                    tag.putInt("rewireEntity",victim.getId());
                    tag.putLong("rewireUntil",now+85);
                    tag.putString("rewireDimension",player.level().dimension().location().toString());
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,90,0));
                    message="An invasive filament begins pulsing through the target's locomotor nerves.";
                }else if("counterreflex".equals(behavior)){
                    Vec3 away=victim.position().subtract(player.position());
                    if(away.lengthSqr()>.1d){
                        away=away.normalize().scale(1.17d);
                        victim.setDeltaMovement(away.x,.43d,away.z);victim.hurtMarked=true;
                    }
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80,0));
                    message="Nerve inversion throws the hostile creature away from the host.";
                }else{
                    victim.addEffect(new MobEffectInstance(MobEffects.GLOWING,210,0));
                    tag.putLong("beaconUntil",now+210);
                    tag.putInt("beaconEntity",victim.getId());
                    tag.putString("beaconDimension",player.level().dimension().location().toString());
                    message="A bioluminescent neural beacon exposes the creature's position.";
                }
                cue(player,victim.position().add(0,.8d,0),15,.59f);
            }
            case "bone_bloom" -> {
                if("rib_cage".equals(behavior)){
                    tag.putLong("bloomGuardUntil",now+150);
                    message="A fan of external ribs spreads into a transient guard.";
                }else{
                    int affected=0;
                    Vec3 eye=player.getEyePosition(),look=player.getLookAngle();
                    for(LivingEntity enemy:hostiles(player,"spine_cone".equals(behavior)?5d:4d)){
                        if(affected>=6||!player.hasLineOfSight(enemy))continue;
                        Vec3 delta=enemy.position().subtract(player.position());
                        if("spine_cone".equals(behavior)&&delta.lengthSqr()>.2d
                                &&delta.normalize().dot(look)<.48d)continue;
                        if(enemy.hurt(player.damageSources().playerAttack(player),2.5f))affected++;
                        Vec3 direction=delta.lengthSqr()>.05d?delta.normalize():look;
                        double force="spine_cone".equals(behavior)?.54d:.95d;
                        enemy.setDeltaMovement(enemy.getDeltaMovement().add(direction.x*force,.25d,direction.z*force));
                        enemy.hurtMarked=true;
                        cue(player,enemy.position().add(0,.6d,0),5,.67f);
                    }
                    message="External skeletal growths displace "+affected+" hostile creature"+(affected==1?"":"s")+".";
                }
            }
            case "empty_husk" -> {
                if("husk_shell".equals(behavior)){
                    if(!player.isCrouching()||!player.onGround())throw new IllegalArgumentException("Crouch on the ground to fold into a protective husk.");
                    tag.putLong("huskUntil",now+125);
                    tag.putDouble("huskX",player.getX());tag.putDouble("huskZ",player.getZ());
                    message="The host folds into a dense stationary carapace until movement or impact disrupts it.";
                }else if("shed_decoy".equals(behavior)){
                    int distracted=0;
                    for(Mob enemy:player.serverLevel().getEntitiesOfClass(Mob.class,
                            player.getBoundingBox().inflate(10),mob->mob instanceof Enemy && mob.getTarget()==player && mob.isAlive())){
                        if(distracted>=6)break;
                        if(enemy.hasLineOfSight(player))continue;
                        enemy.setTarget(null);
                        enemy.getNavigation().moveTo(player.getX(),player.getY(),player.getZ(),1.1d);
                        distracted++;
                    }
                    message="A false skin is shed, confusing "+distracted+" pursuing creature"+(distracted==1?"":"s")+".";
                }else{
                    boolean anchorLive=tag.getLong("umbilicalUntil")>now
                            &&player.level().dimension().location().toString().equals(tag.getString("umbilicalDimension"));
                    Vec3 anchor=new Vec3(tag.getDouble("umbilicalX"),tag.getDouble("umbilicalY"),tag.getDouble("umbilicalZ"));
                    if(anchorLive&&(anchor.distanceToSqr(player.position())<=3d
                            ||anchor.distanceToSqr(player.position())>=13d*13d))
                        throw new IllegalArgumentException("The live anchor requires a retreat of two to thirteen blocks before recoiling.");
                    if(anchorLive){
                        Vec3 pull=anchor.subtract(player.position()).normalize().scale(1.08d);
                        player.setDeltaMovement(player.getDeltaMovement().scale(.2d).add(pull));
                        player.hurtMarked=true;
                        tag.putLong("umbilicalUntil",0);
                        message="The umbilical tendon contracts and pulls your body toward its previous anchor.";
                    }else{
                        if(!player.onGround())throw new IllegalArgumentException("Plant an umbilical anchor from solid ground.");
                        tag.putDouble("umbilicalX",player.getX());tag.putDouble("umbilicalY",player.getY());
                        tag.putDouble("umbilicalZ",player.getZ());tag.putLong("umbilicalUntil",now+180);
                        tag.putString("umbilicalDimension",player.level().dimension().location().toString());
                        message="An umbilical strand roots into the ground, awaiting your recoil.";
                    }
                }
            }
            default -> throw new IllegalArgumentException("Unknown third-generation organism.");
        }
        tag.putInt("biomass",tag.getInt("biomass")-price(id));
        tag.putInt("strain",Math.min(100,tag.getInt("strain")+STRAIN));
        tag.putLong("nextSkill_"+id,now+recovery(id));
        if("empty_husk".equals(id)&&"umbilical_anchor".equals(behavior))tag.putLong("nextSkill_"+id,now+15);
        save(player,tag);cue(player,player.position().add(0,.8d,0),15,.81f);
        return message;
    }
    public static float defend(ServerPlayer player,float amount){
        if(amount<=0||!"simbiote".equals(Progress.load(player).primary))return amount;
        CompoundTag tag=read(player);long now=player.serverLevel().getGameTime();
        if(tag.getLong("braceUntil")>now){tag.putLong("braceUntil",0);save(player,tag);return amount*.4f;}
        if(tag.getLong("bloomGuardUntil")>now){tag.putLong("bloomGuardUntil",0);save(player,tag);return amount*.52f;}
        if(tag.getLong("huskUntil")>now){
            tag.putLong("huskUntil",0);save(player,tag);return amount*.35f;
        }
        return amount;
    }
    public static void tick(ServerPlayer player){
        if(player.tickCount%10!=0||!"simbiote".equals(Progress.load(player).primary))return;
        CompoundTag tag=read(player);long now=player.serverLevel().getGameTime();
        boolean changed=false;
        if(tag.getLong("huskUntil")>now){
            double dx=player.getX()-tag.getDouble("huskX"),dz=player.getZ()-tag.getDouble("huskZ");
            if(!player.isCrouching()||dx*dx+dz*dz>1d){tag.putLong("huskUntil",0);changed=true;}
            else cue(player,player.position().add(0,.8d,0),2,.48f);
        }
        if(tag.getLong("rewireUntil")>now && player.level().dimension().location().toString().equals(tag.getString("rewireDimension"))){
            var candidate=player.serverLevel().getEntity(tag.getInt("rewireEntity"));
            if(candidate instanceof LivingEntity living&&living instanceof Enemy&&living.isAlive()
                    &&living.distanceToSqr(player)<16d*16d){
                Vec3 velocity=living.getDeltaMovement();
                living.setDeltaMovement(velocity.x*.48d,velocity.y,velocity.z*.48d);
                living.hurtMarked=true;
                cue(player,living.position().add(0,.6d,0),3,.55f);
            }else {tag.putLong("rewireUntil",0);changed=true;}
        }
        if(changed)save(player,tag);
    }
    public static void clearTransient(CompoundTag tag){
        for(String id:List.of("braceUntil","rewireUntil","beaconUntil","bloomGuardUntil","huskUntil","umbilicalUntil"))
            tag.putLong(id,0);
        tag.remove("rewireEntity");tag.remove("beaconEntity");
    }
}
