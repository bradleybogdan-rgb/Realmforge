package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import com.bannerclaim.ascendancy.progression.VampireWebDesign;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Bloodweb v2 tactical dispatch. This class does not give the browser gameplay authority.
 * Every cast and reaction checks owner purchases and eligibility on the logical server.
 * Temporary hunts, braces and echo zones die at logout / death / dimension changes.
 */
public final class VampireBloodwebRuntime {
    private record Mark(UUID victim,long until) {}
    private record Anchor(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,Vec3 point,long until) {}
    private record Guard(long until, Vec3 origin, boolean triggered) {}
    private record Echo(Vec3 point,long until, int radius,boolean repel) {}
    private static final Map<UUID,Mark> MARKS=new HashMap<>();
    private static final Map<UUID,Anchor> ANCHORS=new HashMap<>();
    private static final Map<UUID,Guard> GUARDS=new HashMap<>();
    private static final Map<UUID,Echo> ECHOES=new HashMap<>();
    private static final Map<UUID,Long> VEILED_LEAP=new HashMap<>();
    private static final Set<String> RECONSTRUCTED=Set.of("hunt_mark","blood_scent","graveguard","heart_rupture","shadow_anchor");
    public static boolean handles(String id){return RECONSTRUCTED.contains(id);}
    public static void clear(ServerPlayer player){
        UUID id=player.getUUID();MARKS.remove(id);ANCHORS.remove(id);GUARDS.remove(id);ECHOES.remove(id);VEILED_LEAP.remove(id);
    }
    /** Feeding can affect wild animals, but tactical offense must affect enemies ONLY. */
    static boolean hostile(ServerPlayer caster,LivingEntity victim){
        if(!VampireAbilities.eligible(caster,victim))return false;
        String kingdom=KingdomMobAllegiance.kingdom(caster.getServer(),victim);
        if(kingdom.isEmpty())return victim instanceof Enemy;
        String ours=KingdomMobAllegiance.kingdom(caster.getServer(),caster);
        return !ours.isEmpty()&&"HOSTILE".equals(DiplomacyManager.kingdomStatus(caster.getServer(),ours,kingdom));
    }
    /** Evaluate departure/arrival zone effects at the actual point of the teleport. */
    static List<LivingEntity> foesNear(ServerPlayer player,Vec3 point,double distance,int maximum) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(point,point).inflate(distance),e->hostile(player,e))
                .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(point)))
                .limit(maximum).toList();
    }
    static List<LivingEntity> foes(ServerPlayer player,double distance,int maximum){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(distance),
                e->hostile(player,e)&&player.hasLineOfSight(e)).stream()
                .sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(maximum).toList();
    }
    /** Scent intentionally penetrates walls, unlike ordinary combat targeting. */
    private static List<LivingEntity> woundedFoes(ServerPlayer player,double radius,int cap){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                e->hostile(player,e)&&VampireCorePolishRules.isWounded(e.getHealth(),e.getMaxHealth()))
                .stream().sorted(Comparator.comparingDouble(player::distanceToSqr))
                .limit(cap).toList();
    }
    static LivingEntity aimed(ServerPlayer player,double distance){
        LivingEntity e=VampireAbilities.aimedAt(player,distance);
        return e!=null&&hostile(player,e)?e:null;
    }
    private static void fx(LivingEntity e,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,int ticks,int amp){
        if(e!=null)e.addEffect(new MobEffectInstance(effect,Math.max(1,ticks),amp,false,true));
    }
    private static void shove(LivingEntity enemy,Vec3 from,double strength){
        if(enemy==null)return;
        Vec3 delta=enemy.position().subtract(from);
        if(delta.horizontalDistanceSqr()<.001)return;
        Vec3 n=new Vec3(delta.x,0,delta.z).normalize();enemy.push(n.x*strength,.16,n.z*strength);
    }
    private static Mob nearestAttacker(ServerPlayer player){
        return foes(player,11,12).stream().filter(e->e instanceof Mob mob&&mob.getTarget()==player)
                .map(e->(Mob)e).findFirst().orElse(null);
    }
    private static String modifier(Progress p,String skill){
        var spec=VampireWebDesign.skill(skill);if(spec==null)return "";
        return spec.modifiers().stream().filter(m->p.unlocked.contains(m.id())).map(VampireWebDesign.Modifier::id).findFirst().orElse("");
    }
    private static boolean ready(Progress p,String skill,long now,int ticks){
        return now-p.signatureCooldowns.getOrDefault(skill,-1000000L)>=VampireAugments.cooldown(p.unlocked,skill,ticks);
    }
    private static void commit(ServerPlayer player,Progress p,String skill,long now,int cost){
        p.blood-=cost;p.signatureCooldowns.put(skill,now);p.save(player);ProgressSync.send(player);
    }
    public static String cast(ServerPlayer player,Progress p,String id){
        if(!RECONSTRUCTED.contains(id))return "Unknown Bloodweb skill";
        if(!"vampire".equals(p.primary)||!p.unlocked.contains(id))return "Unlock "+id.replace('_',' ')+" in the Bloodweb first.";
        long now=player.getServer().getTickCount();
        boolean returning="shadow_anchor".equals(id)&&ANCHORS.containsKey(player.getUUID());
        int blood=VampireAugments.bloodCost(p.unlocked,id,switch(id){
            case "hunt_mark"->9;case "blood_scent"->12;case "graveguard"->14;case "heart_rupture"->17;default->13;});
        if(!returning&&!ready(p,id,now,switch(id){
            case "hunt_mark"->160;case "blood_scent"->200;case "graveguard"->260;case "heart_rupture"->240;default->300;}))
            return "This blood art is still recovering.";
        if(p.blood<blood)return "More blood is required to cast "+id.replace('_',' ')+".";
        if(player.isPassenger()&&(id.equals("shadow_anchor")||id.equals("graveguard")))return "Dismount before using this blood art.";
        LivingEntity target=null;
        if(id.equals("hunt_mark")||id.equals("heart_rupture")){
            target=aimed(player,VampireAugments.reach(p.unlocked,id,12));
            if(target==null)return "Aim at a visible hostile target within range.";
        }
        // A dry scent pulse must not consume blood or initiate a cooldown.
        List<LivingEntity> sensed=id.equals("blood_scent")
                ?woundedFoes(player,VampireAugments.reach(p.unlocked,id,16),15):List.of();
        if(id.equals("blood_scent")&&sensed.isEmpty())
            return "No wounded hostile creatures are close enough to sense.";
        if(id.equals("graveguard")&&!player.onGround())return "Graveguard must begin on solid ground.";
        if(id.equals("shadow_anchor")&&returning){
            Anchor a=ANCHORS.get(player.getUUID());
            if(a==null||a.dimension()!=player.level().dimension()||now>a.until()){
                ANCHORS.remove(player.getUUID());return "Your anchor has expired.";
            }
            double distance=VampireAugments.reach(p.unlocked,id,32);
            if(player.distanceToSqr(a.point())>distance*distance)return "Your anchor is out of range.";
            Vec3 delta=a.point().subtract(player.position());
            if(!player.serverLevel().noCollision(player,player.getBoundingBox().move(delta)))return "Anchor location is obstructed.";
            Vec3 departure=player.position();
            player.teleportTo(a.point().x,a.point().y,a.point().z);
            player.fallDistance=0;ANCHORS.remove(player.getUUID());
            commit(player,p,id,now,blood);
            VampireArtFx.anchor(player.serverLevel(),departure,now);
            afterCast(player,p,id,null,departure);
            return "Shadow Anchor: returned safely through your bound shadow.";
        }
        commit(player,p,id,now,blood);
        switch(id){
            case "hunt_mark" -> {
                MARKS.put(player.getUUID(),new Mark(target.getUUID(),now+VampireAugments.duration(p.unlocked,id,240)));
                fx(target,MobEffects.GLOWING,VampireAugments.duration(p.unlocked,id,140),0);
            }
            case "blood_scent" -> {
                for(LivingEntity enemy:sensed)fx(enemy,MobEffects.GLOWING,
                        VampireAugments.duration(p.unlocked,id,110),0);
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(),player.getY()+1.0,player.getZ(),36,2.0,.6,2.0,.035);
            }
            case "graveguard" -> {
                GUARDS.put(player.getUUID(),new Guard(now+VampireAugments.duration(p.unlocked,id,100),player.position(),false));
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(),player.getY()+.3,player.getZ(),20,1,.3,1,.03);
            }
            case "heart_rupture" -> {
                // A powerful ranged rupture leaves a genuine 1.5 second recovery opening.
                // Distinct from the instant Blood Drain bond-break.
                float strength=VampireAugments.force(p.unlocked,id,5.5f);
                target.hurt(player.damageSources().playerAttack(player),strength);
                fx(target,MobEffects.MOVEMENT_SLOWDOWN,VampireAugments.control(p.unlocked,id,55),1);
                fx(player,MobEffects.MOVEMENT_SLOWDOWN,30,1);
                fx(player,MobEffects.WEAKNESS,30,0);
                player.heal(1f);
                player.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR,target.getX(),target.getY()+1,
                        target.getZ(),20,.45,.7,.45,.15);
            }
            case "shadow_anchor" -> {
                ANCHORS.put(player.getUUID(),new Anchor(player.level().dimension(),player.position(),
                        now+VampireAugments.duration(p.unlocked,id,1200)));
                VampireArtFx.cast(player,id,null);
            }
            default -> { }
        }
        if(!id.equals("shadow_anchor"))afterCast(player,p,id,target,player.position());
        return switch(id){
            case "hunt_mark"->"Hunter's Brand: quarry marked. Hunt it before the mark expires.";
            case "blood_scent"->"Blood Scent: wounded enemies revealed around you.";
            case "graveguard"->"Graveguard: hold your ground; moving breaks the brace.";
            case "heart_rupture"->"Heart Rupture: a hostile's blood pressure fractures.";
            default->"Shadow Anchor: recall this safe point by casting again.";
        };
    }
    /** Invoked only AFTER a successful cast. This is the 90-choice behavior layer:
     * each modifier is a tactical response, not a numeric stat or unconditional buff.
     */
    public static void afterCast(ServerPlayer player,Progress p,String id,LivingEntity castTarget,Vec3 before){
        // The visual signature is intrinsic to the base art, even without any modifier.
        VampireArtFx.cast(player,id,castTarget);
        String m=modifier(p,id);if(m.isEmpty())return;
        LivingEntity target=castTarget!=null&&hostile(player,castTarget)?castTarget:aimed(player,14);
        if(target==null){
            var enemies="blood_scent".equals(id)?woundedFoes(player,14,1):foes(player,12,1);
            target=enemies.isEmpty()?null:enemies.get(0);
        }
        int control=VampireAugments.control(p.unlocked,id,70);
        switch(m){
            // Predation: launch, a committed quarry, or a radial hunting read.
            case "mod_predators_leap__wall_latch" -> { } // live client/server physics hook
            case "mod_predators_leap__target_pounce" -> { } // contact pin lives in VampireAbilities.tickLeap
            case "mod_predators_leap__ricochet" -> { } // instant contact cooldown refund lives in tickLeap
            case "mod_hunt_mark__packbreaker" -> { } // onKill checks the marked UUID
            case "mod_hunt_mark__bloodtrail" -> { if(target!=null)fx(target,MobEffects.GLOWING,control,0); }
            case "mod_hunt_mark__ambush" -> { } // rear strike consumes the mark
            case "mod_blood_scent__blindspot" -> {
                for(LivingEntity e:foes(player,14,6))if(e instanceof Mob mob &&
                    e.getLookAngle().dot(player.position().subtract(e.position()).normalize())<-.25)mob.setTarget(null);
            }
            case "mod_blood_scent__pulse_chain" -> {
                if(target!=null)for(LivingEntity e:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                     target.getBoundingBox().inflate(7),v->hostile(player,v)))fx(e,MobEffects.GLOWING,control,0);
            }
            case "mod_blood_scent__warning" -> {for(LivingEntity e:foes(player,12,6))if(e instanceof Mob mob&&mob.getTarget()==player){fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,1);}}
            // Domination: redirection, forced space, and surveillance.
            case "mod_mesmerize__false_order" -> {
                if(target instanceof Mob mob){for(LivingEntity foe:foes(player,9,6))if(foe!=target){mob.setTarget(foe);break;}}
            }
            case "mod_mesmerize__hush" -> {
                if(target instanceof Mob mob)mob.setTarget(null);
                for(LivingEntity e:foes(player,5,5))if(e instanceof Mob mob&&mob.getTarget()==player)mob.setTarget(null);
            }
            case "mod_mesmerize__compel" -> {if(target!=null)shove(target,player.position(),.85);}
            case "mod_borrowed_face__false_scent" -> {
                Mob attacker=nearestAttacker(player);if(attacker!=null)for(LivingEntity foe:foes(player,10,8))
                    if(foe!=attacker){attacker.setTarget(foe);break;}
            }
            case "mod_borrowed_face__feigned_death" -> { } // damage reaction
            case "mod_borrowed_face__silent_entry" -> {for(LivingEntity e:foes(player,9,8))if(e instanceof Mob mob&&mob.getTarget()==player)mob.setTarget(null);}
            case "mod_body_possession__sabotage" -> { // puppet is controlled within VampireAdvanced; order another hostile to change targets
                if(target instanceof Mob mob)for(LivingEntity foe:foes(player,9,8))if(foe!=target){mob.setTarget(foe);break;}
            }
            case "mod_body_possession__withdraw" -> { } // return camera event
            case "mod_body_possession__scout" -> {for(LivingEntity e:foes(player,13,9))fx(e,MobEffects.GLOWING,control,0);}
            // Bloodcraft: high-risk control of space and enemy movement.
            case "mod_blood_drain__sanguine_puppet" -> { } // tether pulses
            case "mod_blood_drain__hemal_bait" -> {
                if(target!=null)for(LivingEntity e:foes(player,9,6))if(e instanceof Mob mob&&e!=target)mob.setTarget(target);
            }
            case "mod_blood_drain__chain_tether" -> {if(target!=null)for(LivingEntity e:foes(player,8,3))if(e!=target)fx(e,MobEffects.GLOWING,60,0);}
            case "mod_blood_sigils__crimson_threads" -> {if(target!=null)for(LivingEntity e:foes(player,8,4))if(e!=target){fx(e,MobEffects.WITHER,65,0);fx(e,MobEffects.GLOWING,85,0);}}
            case "mod_blood_sigils__tripwire" -> {if(target!=null)for(LivingEntity e:foes(player,6,6))if(e!=target)fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,1);}
            case "mod_blood_sigils__blood_prison" -> {if(target!=null)fx(target,MobEffects.MOVEMENT_SLOWDOWN,control,5);}
            case "mod_heart_rupture__arterial_echo" -> {if(target!=null)ECHOES.put(player.getUUID(),new Echo(target.position(),player.getServer().getTickCount()+65,3,true));}
            case "mod_heart_rupture__scarlet_field" -> {if(target!=null)ECHOES.put(player.getUUID(),new Echo(target.position(),player.getServer().getTickCount()+100,4,false));}
            case "mod_heart_rupture__siphon_rescue" -> {
                ServerPlayer ally=closestAlliedVampire(player,8);
                if(ally!=null&&ally.getHealth()<ally.getMaxHealth())ally.heal(2f);
            }
            // Monstrosity: existing carrying/rushing runtime owns the contact physics.
            case "mod_monstrous_strength__rending_throw" -> { }
            case "mod_monstrous_strength__living_shield" -> { }
            case "mod_monstrous_strength__gentle_hand" -> { }
            case "mod_bloodrush__corner_runner" -> { }
            case "mod_bloodrush__kinetic_pounce" -> { }
            case "mod_bloodrush__ram" -> { }
            case "mod_graveguard__countercharge" -> { }
            case "mod_graveguard__blood_bastion" -> {
                ServerPlayer ally=closestAlliedVampire(player,VampireAugments.reach(p.unlocked,id,6));
                if(ally!=null&&p.blood>=2){p.blood-=2;p.save(player);fx(ally,MobEffects.ABSORPTION,control,0);}
            }
            case "mod_graveguard__groundbreaker" -> { }
            // Shadow: vision, retreat lanes, and control over target locks.
            case "mod_bat_form__night_dive" -> { } // bat landing is signaled on the main flight tick
            case "mod_bat_form__echo_locator" -> {for(LivingEntity e:foes(player,12,7))fx(e,MobEffects.GLOWING,control,0);}
            case "mod_bat_form__decoy_flock" -> { } // server-enforced timed target immunity in VampireAdvanced
            case "mod_mist_form__gloom_ambush" -> {Mob mob=nearestAttacker(player);if(mob!=null){mob.setTarget(null);fx(mob,MobEffects.GLOWING,control,0);}}
            case "mod_mist_form__haunting_wake" -> {ECHOES.put(player.getUUID(),new Echo(player.position(),player.getServer().getTickCount()+100,4,false));}
            case "mod_mist_form__shrouded_extraction" -> {for(LivingEntity e:foes(player,7,7))if(e instanceof Mob mob&&mob.getTarget()!=player)mob.setTarget(null);}
            case "mod_shadow_anchor__uninvited" -> {for(LivingEntity e:foesNear(player,before,8,7))fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,1);}
            case "mod_shadow_anchor__echo_guard" -> {for(LivingEntity e:foesNear(player,player.position(),6,6))shove(e,player.position(),.5);}
            case "mod_shadow_anchor__misdirection" -> {for(LivingEntity e:foesNear(player,before,8,7))if(e instanceof Mob mob&&mob.getTarget()==player){mob.setTarget(null);fx(e,MobEffects.BLINDNESS,control,0);}}
            // Nightstalker: an isolated hunter pays with Focus under scrutiny.
            case "mod_apex_pursuit__isolation" -> {if(target!=null&&foes(player,7,3).size()==1)fx(target,MobEffects.BLINDNESS,control,0);}
            case "mod_apex_pursuit__marked_return" -> {if(target!=null){MARKS.put(player.getUUID(),new Mark(target.getUUID(),player.getServer().getTickCount()+120));fx(target,MobEffects.GLOWING,120,0);}}
            case "mod_apex_pursuit__knife_in_dark" -> {if(target instanceof Mob mob&&target.getLookAngle().dot(player.position().subtract(target.position()).normalize())<0)mob.setTarget(null);}
            case "mod_ns_evasion_2__false_exits" -> {for(LivingEntity e:foes(player,7,8))shove(e,player.position(),.32);}
            case "mod_ns_evasion_2__vengeful_echo" -> {ECHOES.put(player.getUUID(),new Echo(player.position(),player.getServer().getTickCount()+55,5,true));}
            case "mod_ns_evasion_2__silent_switch" -> {VEILED_LEAP.put(player.getUUID(),(long)player.getServer().getTickCount()+160L);}
            case "mod_ns_no_witnesses__clean_cut" -> {if(target!=null&&!target.isAlive())fx(player,MobEffects.INVISIBILITY,control,0);}
            case "mod_ns_no_witnesses__last_breath" -> {if(target!=null)for(LivingEntity e:foes(player,7,6))if(e!=target)fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,3);}
            case "mod_ns_no_witnesses__blood_oath" -> {if(target!=null&&target.isAlive())fx(target,MobEffects.GLOWING,control*2,0);}
            // Blood Sovereign: a strong court is expensive and ally-dependent.
            case "mod_crimson_dominion__edict" -> {for(LivingEntity e:foes(player,9,7)){shove(e,player.position(),.28);if(e instanceof Mob mob)mob.setTarget(null);}}
            case "mod_crimson_dominion__tribute_mark" -> {if(target!=null)fx(target,MobEffects.GLOWING,150,0);}
            case "mod_crimson_dominion__court_of_silence" -> {if(target!=null)fx(target,MobEffects.BLINDNESS,control,0);}
            case "mod_bs_covenant_2__shelter" -> {ServerPlayer ally=closestAlliedVampire(player,8);if(ally!=null)fx(ally,MobEffects.ABSORPTION,control,0);}
            case "mod_bs_covenant_2__shared_mark" -> {for(LivingEntity e:foes(player,10,5))fx(e,MobEffects.GLOWING,control,0);}
            case "mod_bs_covenant_2__rally_call" -> {ServerPlayer ally=closestAlliedVampire(player,8);if(ally!=null)for(LivingEntity e:foes(player,8,7))shove(e,ally.position(),.4);}
            case "mod_bs_throne_of_veins__red_audience" -> {for(LivingEntity e:foes(player,9,7))if(e instanceof Mob mob)mob.setTarget(null);}
            case "mod_bs_throne_of_veins__royal_bulwark" -> {ServerPlayer ally=closestAlliedVampire(player,8);if(ally!=null)for(LivingEntity e:foes(player,8,7))shove(e,ally.position(),.55);}
            case "mod_bs_throne_of_veins__debt_collector" -> {for(LivingEntity e:foes(player,8,7))fx(e,MobEffects.GLOWING,control,0);}
            // Dreadlord: hold ground and trade escape for morale control.
            case "mod_dl_siege_2__breach" -> {for(LivingEntity e:foes(player,8,8))if(player.getLookAngle().dot(e.position().subtract(player.position()).normalize())>.5)shove(e,player.position(),.7);}
            case "mod_dl_siege_2__falling_wall" -> {for(LivingEntity e:foes(player,9,8))fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,2);}
            case "mod_dl_siege_2__iron_banner" -> {for(net.minecraft.server.level.ServerPlayer ally:player.serverLevel().players())if(ally!=player&&player.isAlliedTo(ally)&&player.distanceToSqr(ally)<49)fx(ally,MobEffects.ABSORPTION,control,0);}
            case "mod_dominion_of_will__broken_morale" -> {for(LivingEntity e:foes(player,8,7))if(e.getHealth()<e.getMaxHealth()*.5f)shove(e,player.position(),.8);}
            case "mod_dominion_of_will__fear_chain" -> {for(LivingEntity e:foes(player,9,6))if(e instanceof Mob mob)mob.setTarget(null);}
            case "mod_dominion_of_will__dread_anchor" -> {if(player.onGround())for(LivingEntity e:foes(player,5,5))shove(e,player.position(),.5);}
            case "mod_dl_black_coronation__iron_throne" -> {for(LivingEntity e:foes(player,5,6))shove(e,player.position(),.85);}
            case "mod_dl_black_coronation__tolling_bell" -> {for(LivingEntity e:foes(player,7,7))fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,2);}
            case "mod_dl_black_coronation__last_bastion" -> {if(p.blood<25)for(LivingEntity e:foes(player,4,5))shove(e,player.position(),.5);}
            // Alchemist: each crowd-control gain still incurs Instability in Pass10 meters.
            case "mod_ca_mutation_2__serrated" -> {if(target!=null)fx(target,MobEffects.WITHER,control,0);}
            case "mod_ca_mutation_2__volatile_edge" -> {for(LivingEntity e:foes(player,7,4))fx(e,MobEffects.GLOWING,control,0);}
            case "mod_ca_mutation_2__adaptive_spine" -> {for(LivingEntity e:foes(player,5,5))fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,1);}
            case "mod_hemal_construct__sentry" -> {for(LivingEntity e:foes(player,7,8)){fx(e,MobEffects.GLOWING,control,0);fx(e,MobEffects.MOVEMENT_SLOWDOWN,35,0);}}
            case "mod_hemal_construct__feeding_altar" -> {for(LivingEntity e:foes(player,6,4))fx(e,MobEffects.GLOWING,control,0);}
            case "mod_hemal_construct__unstable_core" -> { } // true expiration event in VampireAdvanced.finishWard
            case "mod_ca_perfect_aberration__spore_storm" -> {for(LivingEntity e:foes(player,7,9))shove(e,player.position(),.6);}
            case "mod_ca_perfect_aberration__predatory_limb" -> {if(target!=null)fx(target,MobEffects.MOVEMENT_SLOWDOWN,control,4);}
            case "mod_ca_perfect_aberration__volatile_shed" -> { } // timed expiration handled by mastery runtime
            // Oracle: predictions create counterplay rather than passive invulnerability.
            case "mod_echoes_of_tomorrow__false_future" -> {for(LivingEntity e:foes(player,10,7))if(e instanceof Mob mob)mob.setTarget(null);}
            case "mod_echoes_of_tomorrow__omen_bell" -> {for(LivingEntity e:foes(player,13,7))if(e instanceof Mob mob&&mob.getTarget()==player)fx(e,MobEffects.GLOWING,control,0);}
            case "mod_echoes_of_tomorrow__fate_lure" -> {
                for(LivingEntity e:foes(player,12,12))if(e instanceof Mob mob &&
                    mob.getTarget() instanceof ServerPlayer ally && ally!=player &&
                    (ally.isAlliedTo(player)||sameOrFriendlyKingdom(player,ally))){mob.setTarget(player);break;}
            }
            case "mod_so_threads_2__silk_trap" -> {if(target!=null)fx(target,MobEffects.MOVEMENT_SLOWDOWN,control,1);}
            case "mod_so_threads_2__turning_point" -> {for(LivingEntity e:foes(player,10,4))if(e instanceof Mob mob&&e!=target)mob.setTarget(null);}
            case "mod_so_threads_2__thread_the_needle" -> {if(target!=null)fx(target,MobEffects.GLOWING,control*2,0);}
            case "mod_so_unwritten_hour__afterimage" -> {ECHOES.put(player.getUUID(),new Echo(before,player.getServer().getTickCount()+70,4,false));}
            case "mod_so_unwritten_hour__borrowed_seconds" -> {for(LivingEntity e:foes(player,8,8))fx(e,MobEffects.MOVEMENT_SLOWDOWN,control,1);}
            case "mod_so_unwritten_hour__unmaking" -> {for(LivingEntity e:foes(player,5,5))shove(e,player.position(),.5);}
            default -> { }
        }
    }
    private static boolean sameOrFriendlyKingdom(ServerPlayer a,ServerPlayer b){
        String ak=KingdomMobAllegiance.kingdom(a.getServer(),a);
        String bk=KingdomMobAllegiance.kingdom(a.getServer(),b);
        return !ak.isBlank()&&!bk.isBlank()&&(ak.equals(bk)||
                "ALLY".equals(DiplomacyManager.kingdomStatus(a.getServer(),ak,bk)));
    }
    /** Night Dive emits a physical knockback pulse, not block damage or PvP damage. */
    public static void onBatReleased(ServerPlayer player,boolean groundedDive) {
        if(!groundedDive)return;
        Progress p=Progress.load(player);
        if(!p.unlocked.contains("mod_bat_form__night_dive"))return;
        Vec3 impact=player.position();
        int rank=VampireAugments.level(p.unlocked,"bat_form","force");
        double radius=BatDivePhysics.SHOCK_RADIUS;
        for(LivingEntity target:foesNear(player,impact,radius,24)) {
            Vec3 diff=target.position().subtract(impact);
            double distance=Math.sqrt(diff.x*diff.x+diff.z*diff.z);
            if(distance>radius||Math.abs(diff.y)>3||!player.hasLineOfSight(target))continue;
            double push=BatDivePhysics.knockback(distance,rank);
            double angle=distance>.01?Math.atan2(diff.z,diff.x)
                    :player.getYRot()*Math.PI/180+.5;
            target.push(Math.cos(angle)*push,.55,Math.sin(angle)*push);
            target.hurtMarked=true;
        }
        var l=player.serverLevel();
        VampireArtFx.nightDive(l,impact,l.getGameTime());
        BlockPos block=player.blockPosition().below();
        BlockState debris=l.getBlockState(block);
        if(debris.isAir())debris=l.getBlockState(block.below());
        if(!debris.isAir())l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,debris),
                impact.x,impact.y+.18,impact.z,105,1.7,.35,1.7,.36);
        l.sendParticles(ParticleTypes.POOF,impact.x,impact.y+.28,impact.z,32,1.6,.26,1.6,.15);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,new com.bannerclaim.ascendancy.network.BatDiveBurstPayload(
                        player.getId(),impact.x,impact.y+.6,impact.z));
    }
    /** Unstable Core detonates only as a construct ends, never when it is summoned. */
    /** The volatile mutation leaves a dangerous shell ONLY at the end of its lifetime. */
    public static void onAberrationExpired(ServerPlayer player){
        if("mod_ca_perfect_aberration__volatile_shed".equals(modifier(Progress.load(player),"ca_perfect_aberration")))
            ECHOES.put(player.getUUID(),new Echo(player.position(),player.getServer().getTickCount()+110,6,false));
    }
    public static void onWardReleased(ServerPlayer player,Vec3 position){
        if(!"mod_hemal_construct__unstable_core".equals(modifier(Progress.load(player),"hemal_construct")))return;
        ECHOES.put(player.getUUID(),new Echo(position,player.getServer().getTickCount()+65,6,true));
        Progress p=Progress.load(player);
        p.instability=Math.min(100,p.instability+8);
        p.save(player);ProgressSync.send(player);
    }
    private static ServerPlayer closestAlliedVampire(ServerPlayer player,double max){
        ServerPlayer found=null;double best=max*max;
        for(ServerPlayer other:player.serverLevel().players()){
            if(other==player||!other.isAlive()||!"vampire".equals(Progress.load(other).primary))continue;
            if(!player.isAlliedTo(other)){
                String ours=KingdomMobAllegiance.kingdom(player.getServer(),player);
                String theirs=KingdomMobAllegiance.kingdom(player.getServer(),other);
                if(ours.isBlank()||theirs.isBlank()||!(ours.equals(theirs)||"ALLY".equals(DiplomacyManager.kingdomStatus(player.getServer(),ours,theirs))))continue;
            }
            double dist=player.distanceToSqr(other);if(dist<best){found=other;best=dist;}
        }
        return found;
    }
    public static void afterStrike(ServerPlayer player,LivingEntity victim){
        if(!hostile(player,victim))return;
        Progress p=Progress.load(player);long now=player.getServer().getTickCount();
        Mark mark=MARKS.get(player.getUUID());
        if(mark!=null&&mark.until()>=now&&victim.getUUID().equals(mark.victim())&&
                "mod_hunt_mark__ambush".equals(modifier(p,"hunt_mark"))){
            Vec3 behind=player.position().subtract(victim.position());
            if(behind.horizontalDistanceSqr()>.001&&victim.getLookAngle().dot(behind.normalize())<-.3){
                if(victim instanceof Mob mob)mob.setTarget(null);
                fx(victim,MobEffects.BLINDNESS,60,0);MARKS.remove(player.getUUID());
            }
        }
        if("mod_ca_mutation_2__volatile_edge".equals(modifier(p,"ca_mutation_2"))){
            for(LivingEntity e:foes(player,5,3))if(e!=victim)fx(e,MobEffects.WITHER,50,0);
        }
        if("mod_hemal_construct__feeding_altar".equals(modifier(p,"hemal_construct"))&&VampireAdvanced.hasWard(player)&&p.blood<100){
            p.blood=Math.min(100,p.blood+1);p.save(player);
        }
    }
    /** Applies defense at the pre-health-damage hook, not after the hit has landed.
     * Leaving the original spot or the ground immediately cancels protection.
     */
    public static float mitigateGuardDamage(ServerPlayer player,Entity attacker,float damage){
        Guard guard=GUARDS.get(player.getUUID());
        if(guard==null||attacker==null||!(attacker instanceof LivingEntity living)
                ||!hostile(player,living))return damage;
        long now=player.getServer().getTickCount();
        boolean braced=now<=guard.until()&&player.onGround()
                &&player.distanceToSqr(guard.origin())<=2.2;
        if(braced)GUARDS.put(player.getUUID(),new Guard(guard.until(),guard.origin(),true));
        return VampireCorePolishRules.guardedDamage(damage,braced);
    }
    public static void afterDamaged(ServerPlayer player,Entity source){
        if(!(source instanceof LivingEntity attacker)||!hostile(player,attacker))return;
        Progress p=Progress.load(player);long now=player.getServer().getTickCount();
        Guard guard=GUARDS.get(player.getUUID());
        if(guard!=null&&now<=guard.until()&&player.onGround()&&player.distanceToSqr(guard.origin())<2.2){
            GUARDS.put(player.getUUID(),new Guard(guard.until(),guard.origin(),true));
            String m=modifier(p,"graveguard");
            if("mod_graveguard__countercharge".equals(m)){shove(attacker,player.position(),.9);fx(attacker,MobEffects.GLOWING,70,0);}
            if("mod_graveguard__groundbreaker".equals(m)){
                for(LivingEntity e:foes(player,4,7))shove(e,player.position(),.55);
            }
        }
        if("mod_borrowed_face__feigned_death".equals(modifier(p,"borrowed_face")) && p.signatureCooldowns.getOrDefault("borrowed_face",-1000000L)+120>now){
            for(LivingEntity e:foes(player,7,7))if(e instanceof Mob mob&&mob.getTarget()==player)mob.setTarget(null);
        }
        if("mod_monstrous_strength__living_shield".equals(modifier(p,"monstrous_strength")) && VampireForce.carrying(player)){
            LivingEntity captive=VampireForce.carriedCreature(player);
            if(captive!=null&&hostile(player,captive)){
                captive.hurt(player.damageSources().playerAttack(player),2f);
                player.heal(1f); // post-damage redirected impact, never heals more than suffered
            }
        }
    }
    public static void afterKill(ServerPlayer player,LivingEntity victim){
        Progress p=Progress.load(player);Mark mark=MARKS.get(player.getUUID());
        if(mark==null||!mark.victim().equals(victim.getUUID()))return;
        MARKS.remove(player.getUUID());
        if("mod_hunt_mark__packbreaker".equals(modifier(p,"hunt_mark")))for(LivingEntity e:foes(player,9,7)){
            if(e instanceof Mob mob)mob.setTarget(null);
            fx(e,MobEffects.MOVEMENT_SLOWDOWN,80,1);
        }
    }
    public static void onPossessionEnded(ServerPlayer player){
        Progress p=Progress.load(player);
        if("mod_body_possession__withdraw".equals(modifier(p,"body_possession")))
            for(LivingEntity e:foes(player,5,6))shove(e,player.position(),.75);
    }
    public static void onHourReturned(ServerPlayer player,Vec3 from){
        afterCast(player,Progress.load(player),"so_unwritten_hour",null,from);
    }
    public static void onLeapLanded(ServerPlayer player,boolean damagedTarget){
        if(!damagedTarget)return;
        Progress p=Progress.load(player);
        if(VEILED_LEAP.remove(player.getUUID())!=null)fx(player,MobEffects.INVISIBILITY,70,0);
    }
    public static void tick(ServerPlayer player){
        if(!player.isAlive()) {clear(player);return;}
        long now=player.getServer().getTickCount();UUID id=player.getUUID();
        Guard guard=GUARDS.get(id);
        if(guard!=null){
            if(now>guard.until()||!player.onGround()||player.distanceToSqr(guard.origin())>2.2){
                if(guard.triggered()&&"mod_graveguard__groundbreaker".equals(modifier(Progress.load(player),"graveguard")))
                    for(LivingEntity e:foes(player,5,7))shove(e,player.position(),.8);
                GUARDS.remove(id);
            }else if(player.tickCount%12==0){
                if(player.tickCount%36==0)VampireArtFx.sprite(player,4,player,48);
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(),player.getY()+.15,player.getZ(),9,.65,.12,.65,.01);
            }
        }
        Mark mark=MARKS.get(id);
        if(mark!=null){
            Entity target=player.serverLevel().getEntity(mark.victim());
            if(now>mark.until()||!(target instanceof LivingEntity e)||!hostile(player,e))MARKS.remove(id);
            else if(player.tickCount%12==0) {
                VampireArtFx.mark(player.serverLevel(),(LivingEntity)target,now);
                if(player.tickCount%36==0)VampireArtFx.sprite(player,0,(LivingEntity)target,48);
                if("mod_hunt_mark__bloodtrail".equals(modifier(Progress.load(player),"hunt_mark"))) {
                    player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                            target.getX(),target.getY()+.7,target.getZ(),7,.35,.30,.35,.03);
                    fx((LivingEntity)target,MobEffects.GLOWING,35,0);
                }
            }
        }
        Anchor bound=ANCHORS.get(id);
        if(bound!=null){
            if(now>bound.until()||bound.dimension()!=player.level().dimension())ANCHORS.remove(id);
            else if(player.tickCount%12==0) {
                VampireArtFx.anchor(player.serverLevel(),bound.point(),now);
                if(player.tickCount%36==0)VampireArtFx.sprite(player,4,null,bound.point(),48);
            }
        }
        Echo echo=ECHOES.get(id);
        if(echo!=null){
            if(now>echo.until()){ECHOES.remove(id);}
            else if(player.tickCount%10==0){
                for(LivingEntity e:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(echo.point(),echo.point()).inflate(echo.radius()),v->hostile(player,v))){
                    if(echo.repel())shove(e,echo.point(),.23);
                    else fx(e,MobEffects.MOVEMENT_SLOWDOWN,32,1);
                }
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,echo.point().x,echo.point().y+.1,echo.point().z,
                        8,.8,.25,.8,.03);
            }
        }
        if(VEILED_LEAP.getOrDefault(id,0L)<now)VEILED_LEAP.remove(id);
    }
    private VampireBloodwebRuntime(){}
}
