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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Five new physical skills, each with three materially different behavioral modes.
 * All targets are selected by the server; no browser supplies an entity ID or position.
 * No permanent infestation, block edits, player infection, or force-loaded chunks. */
public final class SimbioteSecondSkills {
    private static final String NBT="RealmforgeSimbiote";
    private SimbioteSecondSkills(){}
    private static CompoundTag read(ServerPlayer player){return player.getPersistentData().getCompound(NBT);}
    private static void save(ServerPlayer player,CompoundTag tag){player.getPersistentData().put(NBT,tag);}
    private static void cue(ServerPlayer player,Vec3 position,int count,float pitch){
        player.serverLevel().sendParticles(ParticleTypes.MYCELIUM,
                position.x,position.y,position.z,count,.30d,.28d,.30d,.02d);
        player.serverLevel().playSound(null,player.blockPosition(),
                SoundEvents.SLIME_BLOCK_PLACE,SoundSource.PLAYERS,.55f,pitch);
    }
    private static LivingEntity hostile(ServerPlayer player,double radius,boolean sight){
        LivingEntity selected=null;
        Vec3 eye=player.getEyePosition(),look=player.getLookAngle();
        double best=.80d;
        for(LivingEntity mob:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                other->other instanceof Enemy && other.isAlive() && other!=player)){
            Vec3 diff=mob.getEyePosition().subtract(eye);
            if(diff.lengthSqr()<1||diff.lengthSqr()>radius*radius)continue;
            if(sight&&!player.hasLineOfSight(mob))continue;
            double score=diff.normalize().dot(look);
            if(score>best){best=score;selected=mob;}
        }
        if(selected==null)throw new IllegalArgumentException(
                "Aim directly at an eligible hostile creature within "+(int)radius+" blocks.");
        return selected;
    }
    private static BlockHitResult anchor(ServerPlayer player,double reach){
        HitResult hit=player.pick(reach,0,false);
        if(!(hit instanceof BlockHitResult block)||hit.getType()!=HitResult.Type.BLOCK)
            throw new IllegalArgumentException("Aim at a visible solid terrain surface.");
        BlockPos pos=block.getBlockPos();
        if(!player.serverLevel().getBlockState(pos).blocksMotion())
            throw new IllegalArgumentException("The target surface cannot support organic fiber.");
        return block;
    }
    private static String mode(Progress progress,SimbioteSkillRules.Skill skill){
        var chosen=SimbioteSkillRules.selected(progress,skill);
        return chosen==null?skill.modes().get(0).id():chosen.id();
    }
    private static int cost(String skill){return switch(skill){
        case "bonecraft"->15;
        case "scentcraft"->12;
        case "parasitic_seed"->18;
        case "sinew_harpoon"->14;
        case "split_self"->16;
        default->101;
    };}
    private static int recovery(String skill){return switch(skill){
        case "bonecraft"->115;
        case "scentcraft"->140;
        case "parasitic_seed"->180;
        case "sinew_harpoon"->80;
        case "split_self"->130;
        default->1000;
    };}
    public static String cast(ServerPlayer player,String id){
        Progress progress=Progress.load(player);
        SimbioteSkillRules.Skill skill=SimbioteSkillRules.skill(id);
        if(skill==null||!SimbioteSkillRules.SECOND_SKILLS.contains(skill)
                ||!"simbiote".equals(progress.primary)||!skill.path().equals(progress.archetype)
                ||!SimbioteSkillRules.owns(progress,skill))
            throw new IllegalArgumentException("This specialized organ has not been integrated.");
        if(!player.isAlive()||player.isSpectator())throw new IllegalArgumentException("A living host is required.");
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        if(now<tag.getLong("nextSkill_"+id))
            throw new IllegalArgumentException("The specialized tissue is still recovering.");
        if(tag.getInt("biomass")<cost(id)||tag.getInt("strain")>86)
            throw new IllegalArgumentException("Insufficient biomass or excessive strain.");
        String behaviour=mode(progress,skill);
        String message;
        switch(id){
            case "bonecraft" -> {
                if("spine_fan".equals(behaviour)){
                    List<LivingEntity> nearby=player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            player.getBoundingBox().inflate(3.4d),
                            entity->entity instanceof Enemy&&entity.isAlive()&&entity!=player);
                    if(nearby.isEmpty())throw new IllegalArgumentException("No hostile creatures within three blocks to repel.");
                    for(LivingEntity enemy:nearby.stream().limit(6).toList()){
                        Vec3 away=enemy.position().subtract(player.position());
                        if(away.lengthSqr()<.001d)continue;
                        away=away.normalize().scale(.85d);
                        enemy.setDeltaMovement(enemy.getDeltaMovement().scale(.3d).add(away.x,.28d,away.z));
                        enemy.hurtMarked=true;
                        cue(player,enemy.position().add(0,enemy.getBbHeight()*.6d,0),6,.85f);
                    }
                    message="Articulated bone spines flare outward, forcing approaching creatures back.";
                }else if("marrow_guard".equals(behaviour)){
                    tag.putLong("marrowGuardUntil",now+140);
                    message="Your skeleton thickens into a flexible internal impact cage for seven seconds.";
                }else{
                    var surface=anchor(player,3.5d);
                    Vec3 toward=surface.getLocation().subtract(player.position()).normalize();
                    var motion=player.getDeltaMovement();
                    player.setDeltaMovement(motion.x+toward.x*.16d,.73d,motion.z+toward.z*.16d);
                    player.hurtMarked=true;
                    player.fallDistance=0;
                    message="Hooked bone claws catch the nearby wall and launch you upward.";
                }
            }
            case "scentcraft" -> {
                if("trail_read".equals(behaviour)){
                    LivingEntity target=null;
                    double distance=15d*15d;
                    for(LivingEntity entity:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            player.getBoundingBox().inflate(15),
                            candidate->candidate instanceof Enemy&&candidate.isAlive())){
                        double d=entity.distanceToSqr(player);
                        if(d<distance){distance=d;target=entity;}
                    }
                    if(target==null)throw new IllegalArgumentException("No hostile biological trail within 15 blocks.");
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING,100,0));
                    cue(player,target.position().add(0,target.getBbHeight()*.6,0),9,.92f);
                    message="Your host identifies and marks the nearest hostile scent trail.";
                }else if("false_trail".equals(behaviour)){
                    tag.putLong("scentUntil",now+160);
                    tag.putString("scentMode","false_trail");
                    tag.putInt("scentX",player.blockPosition().getX());
                    tag.putInt("scentY",player.blockPosition().getY());
                    tag.putInt("scentZ",player.blockPosition().getZ());
                    message="The parasite leaves a fading scent decoy at your current location.";
                }else{
                    if(!player.isCrouching())throw new IllegalArgumentException("Crouch before creating an Odorveil.");
                    tag.putLong("scentUntil",now+130);
                    tag.putString("scentMode","odorveil");
                    message="Your organism quiets its biological signature while you crouch.";
                }
            }
            case "parasitic_seed" -> {
                LivingEntity target=hostile(player,12.0d,true);
                if(target.getMaxHealth()>100.0f)
                    throw new IllegalArgumentException("This apex creature's physiology rejects an immature seed.");
                tag.putLong("seedUntil",now+120);
                tag.putString("seedDimension",player.level().dimension().location().toString());
                tag.putInt("seedEntity",target.getId());
                tag.putString("seedMode",behaviour);
                if("nerve_seed".equals(behaviour))
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,0));
                else if("lantern_seed".equals(behaviour))
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING,120,0));
                cue(player,target.position().add(0,target.getBbHeight()*.5d,0),13,.61f);
                message="A parasitic seed attaches to "+target.getName().getString()+" for six seconds.";
            }
            case "sinew_harpoon" -> {
                if("retrieval".equals(behaviour)){
                    ItemEntity item=null;double best=.78d;
                    Vec3 eye=player.getEyePosition(),view=player.getLookAngle();
                    for(ItemEntity candidate:player.serverLevel().getEntitiesOfClass(ItemEntity.class,
                            player.getBoundingBox().inflate(12.0d),
                            found->found.isAlive()&&!found.getItem().isEmpty())){
                        Vec3 delta=candidate.position().subtract(eye);
                        if(delta.lengthSqr()>144d||delta.lengthSqr()<.2d
                                ||!player.hasLineOfSight(candidate))continue;
                        double dot=delta.normalize().dot(view);
                        if(dot>best){best=dot;item=candidate;}
                    }
                    if(item==null)throw new IllegalArgumentException("Aim at a visible dropped item within 12 blocks.");
                    tag.putInt("tendonItem",item.getId());
                    tag.putLong("tendonUntil",now+50);
                    tag.putString("tendonMode","retrieval");
                    message="A fine retrieval tendon begins pulling the loose item toward your hand.";
                }else{
                    BlockHitResult surface=anchor(player,18d);
                    tag.putDouble("tendonX",surface.getLocation().x);
                    tag.putDouble("tendonY",surface.getLocation().y);
                    tag.putDouble("tendonZ",surface.getLocation().z);
                    tag.putString("tendonMode",behaviour);
                    tag.putLong("tendonUntil",now+("pendulum".equals(behaviour)?160:60));
                    message="pendulum".equals(behaviour)?
                            "An elastic tether forms; move sideways to orbit its anchor.":
                            "The muscular winch hauls your body toward the anchor.";
                }
            }
            case "split_self" -> {
                // Recoil mode's second cast launches back to the surviving fragment.
                if("recoil_thread".equals(behaviour)
                        && "recoil_thread".equals(tag.getString("splitMode"))
                        && now<tag.getLong("splitUntil")
                        && player.level().dimension().location().toString().equals(tag.getString("splitDimension"))){
                    Vec3 fragment=new Vec3(tag.getDouble("splitX"),tag.getDouble("splitY"),tag.getDouble("splitZ"));
                    Vec3 toward=fragment.subtract(player.position());
                    if(toward.lengthSqr()>225||toward.lengthSqr()<1)
                        throw new IllegalArgumentException("The old fragment is too close or far away to recoil toward.");
                    Vec3 pull=toward.normalize().scale(1.23d);
                    player.setDeltaMovement(pull.x,Math.max(.2d,pull.y+.18d),pull.z);
                    player.hurtMarked=true;
                    tag.putLong("splitUntil",0);
                    message="The anchored fragment contracts, pulling your original body back through open space.";
                }else{
                    tag.putString("splitMode",behaviour);
                    tag.putString("splitDimension",player.level().dimension().location().toString());
                    tag.putDouble("splitX",player.getX());
                    tag.putDouble("splitY",player.getY());
                    tag.putDouble("splitZ",player.getZ());
                    tag.putLong("splitUntil",now+200);
                    tag.putLong("splitNotice",0);
                    message=switch(behaviour){
                        case "eyelet"->"A living eyelet detaches to sense hostile movement behind you.";
                        case "trip_flesh"->"A single-use fragment lies in wait for the next hostile footstep.";
                        default->"An elastic fragment remains anchored until you recoil toward it.";
                    };
                }
            }
            default -> throw new IllegalArgumentException("Unknown specialized organ.");
        }
        tag.putInt("biomass",tag.getInt("biomass")-cost(id));
        tag.putInt("strain",Math.min(100,tag.getInt("strain")+11));
        tag.putLong("nextSkill_"+id,now+("split_self".equals(id)&&"recoil_thread".equals(behaviour)?24:recovery(id)));
        save(player,tag);
        cue(player,player.position().add(0,.9d,0),13,.75f);
        return message;
    }

    /** Stacked with the foundation carapace by the existing pre-damage hook. */
    public static float defend(ServerPlayer player,float amount){
        if(amount<=0||!"simbiote".equals(Progress.load(player).primary))return amount;
        CompoundTag tag=read(player);
        if(player.serverLevel().getGameTime()>=tag.getLong("marrowGuardUntil"))return amount;
        return amount*.80f;
    }

    public static void tick(ServerPlayer player){
        if(player.tickCount%5!=0||!"simbiote".equals(Progress.load(player).primary))return;
        CompoundTag tag=read(player);
        long now=player.serverLevel().getGameTime();
        boolean changed=false;
        String dimension=player.level().dimension().location().toString();
        if(now<tag.getLong("tendonUntil")){
            String behaviour=tag.getString("tendonMode");
            if("retrieval".equals(behaviour)){
                var found=player.serverLevel().getEntity(tag.getInt("tendonItem"));
                if(found instanceof ItemEntity item&&item.isAlive()
                        &&item.distanceToSqr(player)<180d&&player.hasLineOfSight(item)){
                    Vec3 toPlayer=player.getEyePosition().subtract(item.position());
                    if(toPlayer.lengthSqr()>1){
                        Vec3 pull=toPlayer.normalize().scale(.48d);
                        item.setDeltaMovement(item.getDeltaMovement().scale(.4d).add(pull));
                        item.hurtMarked=true;
                        cue(player,item.position(),2,1.15f);
                    }else{tag.putLong("tendonUntil",0);changed=true;}
                }else{tag.putLong("tendonUntil",0);changed=true;}
            }else{
                Vec3 anchor=new Vec3(tag.getDouble("tendonX"),tag.getDouble("tendonY"),tag.getDouble("tendonZ"));
                Vec3 distance=anchor.subtract(player.position());
                if(distance.lengthSqr()>32d*32d||distance.lengthSqr()<1.1d){
                    tag.putLong("tendonUntil",0);changed=true;
                }else{
                    double length=distance.length();
                    Vec3 pull=distance.normalize().scale("winch".equals(behaviour)?.24d:
                            Math.min(.17d,Math.max(.01d,(length-5d)*.028d)));
                    Vec3 current=player.getDeltaMovement();
                    player.setDeltaMovement(current.add(pull).scale("winch".equals(behaviour)?.88d:.985d));
                    player.hurtMarked=true;
                    if(player.tickCount%10==0)cue(player,anchor,2,.63f);
                }
            }
        }
        if(player.tickCount%20==0){
            if(now<tag.getLong("scentUntil")){
                String behaviour=tag.getString("scentMode");
                if("odorveil".equals(behaviour) && !player.isCrouching()){
                    tag.putLong("scentUntil",0);changed=true;
                }else{
                    int count=0;
                    for(Mob mob:player.serverLevel().getEntitiesOfClass(Mob.class,
                            player.getBoundingBox().inflate(13d),
                            other->other instanceof Enemy&&other.isAlive()&&other.getTarget()==player)){
                        if(++count>6)break;
                        if(mob.hasLineOfSight(player))continue;
                        if("odorveil".equals(behaviour))mob.setTarget(null);
                        else if("false_trail".equals(behaviour)){
                            mob.setTarget(null);
                            mob.getNavigation().moveTo(
                                    tag.getInt("scentX")+.5d,tag.getInt("scentY"),tag.getInt("scentZ")+.5d,1.0d);
                        }
                    }
                }
            }
            if(now<tag.getLong("seedUntil")
                    &&dimension.equals(tag.getString("seedDimension"))){
                var entity=player.serverLevel().getEntity(tag.getInt("seedEntity"));
                if(entity instanceof LivingEntity target&&target instanceof Enemy
                        &&target.isAlive()&&target.distanceToSqr(player)<20d*20d){
                    String behaviour=tag.getString("seedMode");
                    if("nerve_seed".equals(behaviour))
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,35,1));
                    else if("lantern_seed".equals(behaviour))
                        target.addEffect(new MobEffectInstance(MobEffects.GLOWING,35,0));
                    else if("leech_seed".equals(behaviour)){
                        if(target.hurt(player.damageSources().playerAttack(player),1.5f))
                            player.heal(.6f);
                    }
                    cue(player,target.position().add(0,target.getBbHeight()*.5d,0),3,.53f);
                }else{tag.putLong("seedUntil",0);changed=true;}
            }
            if(now<tag.getLong("splitUntil")
                    &&dimension.equals(tag.getString("splitDimension"))){
                Vec3 point=new Vec3(tag.getDouble("splitX"),tag.getDouble("splitY"),tag.getDouble("splitZ"));
                if(point.distanceToSqr(player.position())>24d*24d){
                    tag.putLong("splitUntil",0);changed=true;
                }else if(player.serverLevel().hasChunkAt(BlockPos.containing(point))){
                    String behaviour=tag.getString("splitMode");
                    cue(player,point.add(0,.2d,0),5,.60f);
                    if("eyelet".equals(behaviour)){
                        int sensed=Math.min(8,player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                                new net.minecraft.world.phys.AABB(point,point).inflate(5),
                                creature->creature instanceof Enemy&&creature.isAlive()).size());
                        if(sensed>0 && now>=tag.getLong("splitNotice")){
                            player.displayClientMessage(Component.literal("Detached eyelet senses "+sensed+" hostiles."),true);
                            tag.putLong("splitNotice",now+60);changed=true;
                        }
                    }else if("trip_flesh".equals(behaviour)){
                        List<LivingEntity> intruders=player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                                new net.minecraft.world.phys.AABB(point,point).inflate(2.0d,1.0d,2.0d),
                                creature->creature instanceof Enemy&&creature.isAlive());
                        if(!intruders.isEmpty()){
                            LivingEntity enemy=intruders.get(0);
                            enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,70,2));
                            cue(player,enemy.position(),14,.57f);
                            tag.putLong("splitUntil",0);changed=true;
                        }
                    }
                }
            }
        }
        if(changed)save(player,tag);
    }
}
