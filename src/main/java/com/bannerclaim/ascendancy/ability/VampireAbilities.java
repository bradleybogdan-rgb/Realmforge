package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * First real Vampire abilities. Everything here runs on the logical server.
 * Feeding and blood bonds are deliberately session-only: relogging, dying, or
 * changing dimensions must never preserve a dangling creature reference.
 *
 * No player targets yet: a later PvP update must honor world claims and PvP rules.
 */
public final class VampireAbilities {
    private record Melee(UUID target,long tick) {}
    private static final Map<UUID,Melee> MELEE = new HashMap<>();
    private static final Map<UUID, Channel> FEEDING = new HashMap<>();
    private static final Map<UUID, Bond> BONDS = new HashMap<>();
    private static final Map<UUID, Leap> LEAPS = new HashMap<>();
    private static final Map<UUID, Long> MIST_FORMS = new HashMap<>();
    private static final long FEED_DURATION = 120;   // 6 seconds
    private static final long BOND_DURATION = 240;   // 12 seconds
    private static final int MAX_BLOOD = VampireBalance.MAX_BLOOD;

    private record Channel(UUID target, long end, long nextPulse) { }
    private record Bond(UUID target, long end, long nextPulse, int outOfRangeTicks) { }
    private record Leap(long start, UUID hit, boolean apex) { }
    private record Pin(UUID target,Vec3 anchor,long until,
                       net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) { }
    private static final Map<UUID,Pin> PINS=new HashMap<>();

    public static boolean isMist(ServerPlayer player) { return MIST_FORMS.containsKey(player.getUUID()); }
    public static boolean isFeeding(ServerPlayer player) { return FEEDING.containsKey(player.getUUID()); }
    public static boolean isBonded(ServerPlayer player) { return BONDS.containsKey(player.getUUID()); }
    public static LivingEntity bondedTarget(ServerPlayer player) {
        Bond bond=BONDS.get(player.getUUID());
        return bond==null?null:target(player,bond.target());
    }

    public static void beginMelee(ServerPlayer player,Entity victim){
        if(victim instanceof LivingEntity&&"vampire".equals(Progress.load(player).primary))
            MELEE.put(player.getUUID(),new Melee(victim.getUUID(),player.serverLevel().getGameTime()));
    }
    public static void onMeleeDamage(ServerPlayer player,LivingEntity victim){
        Melee attempt=MELEE.remove(player.getUUID());
        if(attempt==null||!attempt.target().equals(victim.getUUID())||attempt.tick()!=player.serverLevel().getGameTime())return;
        VampireManeuvers.struck(player,victim);
        VampireMasteryRuntime.onStrike(player,victim);
        VampireBloodwebRuntime.afterStrike(player,victim);
    }

    public static void clear(ServerPlayer player) {
        MELEE.remove(player.getUUID());
        FEEDING.remove(player.getUUID());
        BONDS.remove(player.getUUID());
        LEAPS.remove(player.getUUID());
        PINS.remove(player.getUUID());
        MIST_FORMS.remove(player.getUUID());
        VampireManeuvers.clear(player);
        VampireForce.clear(player);
        VampireAdvanced.clear(player);
        VampireBloodwebRuntime.clear(player);
        VampireSurvival.clear(player);
        WallLatchRuntime.clear(player);
    }

    /** Feeding may still target wild animals, but NEVER tameables, allied
     * mobs, players, or non-hostile kingdom units. Recheck on every pulse in
     * case a regiment's diplomacy changes while an ability is channeling.
     */
    static boolean eligible(ServerPlayer player, LivingEntity e) {
        if (!e.isAlive() || e instanceof Player || e instanceof EnderDragon || e instanceof WitherBoss
                || player.isAlliedTo(e) || (e instanceof TamableAnimal pet && pet.isTame())) return false;
        String targetKingdom = KingdomMobAllegiance.kingdom(player.getServer(), e);
        if (targetKingdom.isEmpty()) return true; // wild mobs / unclaimed animals
        String ours = KingdomMobAllegiance.kingdom(player.getServer(), player);
        return !ours.isEmpty() && "HOSTILE".equals(DiplomacyManager.kingdomStatus(player.getServer(), ours, targetKingdom));
    }

    /** Only select a visible target actually under the player's look direction. */
    static LivingEntity aimedAt(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(player.position(), player.position()).inflate(range + 1), e -> eligible(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist < 0.05 || dist > range || dist >= best) continue;
            // A small cone rather than an arbitrary nearby-entity pickup.
            double threshold = Math.max(0.965, 1.0 - 0.12 / Math.max(1.0, dist));
            if (look.dot(to.scale(1.0 / dist)) < threshold) continue;
            if (!player.hasLineOfSight(e)) continue;
            nearest = e;
            best = dist;
        }
        return nearest;
    }

    public static String cast(ServerPlayer player, String skill) {
        Progress progress = Progress.load(player);
        if (MIST_FORMS.containsKey(player.getUUID())) {
            if (!"mist_form".equals(skill)) return "Reform from mist before casting another art.";
            MIST_FORMS.remove(player.getUUID());
            VampireArtFx.sprite(player,5,player,0);
            VampireArtFx.technique(player,"shadow",player.position(),null,1.2,true);
            return "Mist Form: reformed at your current position.";
        }
        if ("vampire".equals(progress.primary) && progress.unlocked.contains(skill)) {
            String release = VampireManeuvers.recast(player, progress, skill);
            if (release != null) return release;
        }
        if(VampireBloodwebRuntime.handles(skill))return VampireBloodwebRuntime.cast(player,progress,skill);
        if(VampireMasteryRuntime.isPower(skill))return VampireMasteryRuntime.cast(player,progress,skill,player.getServer().getTickCount());
        if(VampireMasteryRuntime.isCoronated(player) && ("mist_form".equals(skill)||"predators_leap".equals(skill)||"bloodrush".equals(skill)))
            return "Black Coronation seals your movement powers until the siege stance ends.";
        if (!"vampire".equals(progress.primary)) return "This power requires the Vampire origin.";
        long now = player.serverLevel().getGameTime();
        UUID owner = player.getUUID();
        if (VampireAdvancedBalance.get(skill) != null)
            return VampireAdvanced.cast(player, progress, skill, player.getServer().getTickCount());
        switch (skill) {
            case "feed" -> {
                if (FEEDING.remove(owner) != null) {
                    ProgressSync.send(player);
                    return "Feeding interrupted.";
                }
                if (progress.blood >= MAX_BLOOD) return "Your blood reserve is full.";
                LivingEntity victim = aimedAt(player, 3.5);
                if (victim == null) return "Look directly at a living creature within 3.5 blocks to feed.";
                FEEDING.put(owner, new Channel(victim.getUUID(), now + FEED_DURATION, now + 1));
                ProgressSync.send(player);
                return "Feeding from " + victim.getName().getString() + ". Keep close and maintain sight.";
            }
            case "mesmerize" -> {
                if (!progress.unlocked.contains("mesmerize")) return "Unlock Mesmerize first.";
                if (now >= progress.lastMesmerizeTick && now - progress.lastMesmerizeTick < VampireAugments.cooldown(progress.unlocked,"mesmerize",160))
                    return "Mesmerize is still recovering.";
                if (progress.blood < VampireAugments.bloodCost(progress.unlocked,"mesmerize",12)) return "Mesmerize requires more blood.";
                LivingEntity victim=aimedAt(player, VampireAugments.reach(progress.unlocked,"mesmerize",6.0));
                if (!(victim instanceof net.minecraft.world.entity.Mob)
                        || !VampireBloodwebRuntime.hostile(player,victim))
                    return "Aim at a hostile mob within 6 blocks.";
                VampireManeuvers.start(player,progress,VampireManeuvers.Art.GAZE,skill,victim,52);
                progress.blood-=VampireAugments.bloodCost(progress.unlocked,"mesmerize",12);
                progress.lastMesmerizeTick=now;
                progress.save(player);
                ProgressSync.send(player);
                VampireArtFx.cast(player,"mesmerize",victim);
                return "Mesmerize: maintain eye contact, then aim at the ground and recast to give an order.";
            }
            case "mist_form" -> {
                if (!progress.unlocked.contains("mist_form")) return "Unlock Mist Form first.";
                if (now >= progress.lastMistTick && now - progress.lastMistTick < VampireAugments.cooldown(progress.unlocked,"mist_form",400)) return "Mist Form is recovering.";
                if (progress.blood < VampireAugments.bloodCost(progress.unlocked,"mist_form",20)) return "Mist Form requires more blood.";
                if (VampireAdvanced.inBatForm(player)) return "Reform from Bat Form before dispersing into mist.";
                if (player.isPassenger()||VampireForce.carrying(player)) return "Dismount and release any creature before dispersing.";
                VampireForce.stopRush(player);
                progress.blood-=VampireAugments.bloodCost(progress.unlocked,"mist_form",20);
                progress.lastMistTick=now;
                MIST_FORMS.put(owner,now+VampireAugments.duration(progress.unlocked,"mist_form",100));
                progress.save(player);
                VampireManeuvers.launch(player,player.getDeltaMovement().add(player.getLookAngle().scale(.24)));
                ProgressSync.send(player);
                VampireBloodwebRuntime.afterCast(player,progress,"mist_form",null,player.position());
                return "Mist Form: steer by looking; sneak to disperse and brake. Recast to reform.";
            }
            case "blood_drain" -> {
                if (!progress.unlocked.contains("blood_drain")) return "Unlock Blood Drain on the Vampire skill wheel first.";
                if (BONDS.containsKey(owner)) return rupture(player, false);
                if (progress.blood < VampireAugments.bloodCost(progress.unlocked,"blood_drain",8)) return "Blood Drain needs more blood to establish a bond.";
                LivingEntity victim = aimedAt(player, VampireAugments.reach(progress.unlocked,"blood_drain",4.0));
                if (victim == null || !VampireBloodwebRuntime.hostile(player,victim))
                    return "Look directly at a hostile creature within 4 blocks to start a blood bond.";
                BONDS.put(owner, new Bond(victim.getUUID(), now + VampireAugments.duration(progress.unlocked,"blood_drain",(int)BOND_DURATION), now + 20, 0));
                progress.blood -= VampireAugments.bloodCost(progress.unlocked,"blood_drain",8);
                progress.save(player);
                ProgressSync.send(player);
                VampireBloodwebRuntime.afterCast(player,progress,"blood_drain",victim,player.position());
                return "Blood bond established with " + victim.getName().getString() + ". Keep sight, crouch to haul instead of drinking, or recast to rupture.";
            }
            case "heart_rupture" -> {
                if (!progress.unlocked.contains("heart_rupture")) return "Unlock Heart Rupture before using its enhanced effect.";
                return rupture(player, true);
            }
            case "bloodrush" -> {
                String result=VampireForce.bloodrush(player,progress);
                if(result.startsWith("Bloodrush begun"))VampireBloodwebRuntime.afterCast(player,progress,"bloodrush",null,player.position());
                return result;
            }
            case "monstrous_strength" -> {
                String result=VampireForce.strength(player,progress);
                if(result.startsWith("Creature lifted"))VampireBloodwebRuntime.afterCast(player,progress,"monstrous_strength",null,player.position());
                return result;
            }
            case "predators_leap" -> {
                if (!progress.unlocked.contains("predators_leap")) return "Unlock Predator's Leap first.";
                if (now >= progress.lastLeapTick && now - progress.lastLeapTick < VampireAugments.cooldown(progress.unlocked,"predators_leap",80))
                    return "Predator's Leap is recovering.";
                if (player.isPassenger()) return "You cannot leap while riding another entity.";
                int leapBlood=VampireAugments.bloodCost(progress.unlocked,"predators_leap",4);
                if(progress.blood<leapBlood)return "Predator's Leap requires "+leapBlood+" blood.";
                // No Target Pounce homing or rebound speed buff: both are on-contact effects.
                Vec3 dir=player.getLookAngle();
                Vec3 momentum=player.getDeltaMovement();
                VampireForce.stopRush(player);
                WallLatchRuntime.onLeaped(player);
                double preserved=player.isSprinting()?.43:.2;
                double speed=1.05*VampireAugments.reach(progress.unlocked,"predators_leap",1.0);
                player.setDeltaMovement(momentum.x * preserved + dir.x * speed,
                        Math.max(0.47, dir.y * 0.65 + 0.52), momentum.z * preserved + dir.z * speed);
                player.hurtMarked = true;
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                progress.lastLeapTick = now;
                progress.blood-=leapBlood;
                progress.save(player);ProgressSync.send(player);
                // Next landing resolves one small shock, never a repeat AoE.
                LEAPS.put(owner,new Leap(now,null,progress.unlocked.contains("apex_predator")));
                VampireBloodwebRuntime.afterCast(player,progress,"predators_leap",null,player.position());
                return "Predator's Leap!";
            }
            default -> { return "Unknown implemented Vampire ability: " + skill; }
        }
    }

    private static String rupture(ServerPlayer player, boolean enhancedRequested) {
        Bond bond = BONDS.remove(player.getUUID());
        if (bond == null) return "You do not have an active blood bond.";
        Progress progress = Progress.load(player);
        boolean enhanced = enhancedRequested && progress.unlocked.contains("heart_rupture");
        LivingEntity victim = target(player, bond.target());
        if (victim == null || !VampireBloodwebRuntime.hostile(player,victim) || !player.hasLineOfSight(victim)
                || player.distanceToSqr(victim)>256) { ProgressSync.send(player); return "The broken line carries no blood."; }
        if (victim.isAlive()) {
            if(player.isShiftKeyDown()) VampireManeuvers.push(victim,player.position().subtract(victim.position()),.68,.11);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, enhanced ? 35 : 15,
                    enhanced ? 6 : 3, false, true));
        }
        player.heal(enhanced ? 4.0F : 1.5F);
        ProgressSync.send(player);
        return enhanced ? "Heart Rupture: bond consumed for healing and a stronger slowing shock."
                : "Blood bond ruptured: a brief slowing shock and immediate healing.";
    }

    private static LivingEntity target(ServerPlayer player, UUID id) {
        var e = player.serverLevel().getEntity(id);
        return e instanceof LivingEntity living ? living : null;
    }

    /** Contact during flight, not a distant gaze lock or an automatic leap redirect. */
    private static void tickLeap(ServerPlayer player) {
        UUID owner=player.getUUID();
        long now=player.serverLevel().getGameTime();
        Pin pin=PINS.get(owner);
        if(pin!=null) {
            LivingEntity target=target(player,pin.target());
            if(now>=pin.until()||pin.dimension()!=player.level().dimension()
                    ||target==null||!VampireBloodwebRuntime.hostile(player,target))PINS.remove(owner);
            else {
                if(target instanceof net.minecraft.world.entity.Mob mob)mob.getNavigation().stop();
                target.setPos(pin.anchor().x,pin.anchor().y,pin.anchor().z);
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked=true;
            }
        }
        Leap leap=LEAPS.get(owner);
        if(leap==null)return;
        Progress progress=Progress.load(player);
        int window=VampireAugments.duration(progress.unlocked,"predators_leap",60);
        if(!player.isAlive()||now<leap.start()||now-leap.start()>window) {
            LEAPS.remove(owner);return;
        }
        if(leap.hit()==null&&VampireLeapBalance.contactWindow(now,leap.start(),window)) {
            // A small contact volume ensures an actual physical hit, never nearby
            // enemies within the old 2.35-block landing shock radius.
            for(LivingEntity enemy:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(.28,.18,.28),
                    e->VampireBloodwebRuntime.hostile(player,e))) {
                if(!player.getBoundingBox().inflate(.28,.18,.28).intersects(enemy.getBoundingBox()))continue;
                if(!enemy.hurt(player.damageSources().playerAttack(player),
                        VampireAugments.force(progress.unlocked,"predators_leap",
                                VampireLeapBalance.impactDamage(leap.apex()))))continue;
                LEAPS.put(owner,new Leap(leap.start(),enemy.getUUID(),leap.apex()));
                if(progress.unlocked.contains("mod_predators_leap__target_pounce")) {
                    int rank=VampireAugments.level(progress.unlocked,"predators_leap","control");
                    int ticks=VampireLeapBalance.pinTicks(rank);
                    PINS.put(owner,new Pin(enemy.getUUID(),enemy.position(),now+ticks,
                            player.level().dimension()));
                    enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            ticks,10,false,true));
                    if(enemy instanceof net.minecraft.world.entity.Mob mob)mob.getNavigation().stop();
                }
                if(progress.unlocked.contains("mod_predators_leap__ricochet")) {
                    // Hit confirms a reset immediately; the next cast still pays blood.
                    progress.lastLeapTick=-1000000L;
                    progress.save(player);
                    ProgressSync.send(player);
                }
                VampireArtFx.landing(player.serverLevel(),enemy.position(),now);
                break;
            }
            leap=LEAPS.get(owner);
        }
        if(player.isShiftKeyDown() && !player.onGround() && player.getDeltaMovement().y<-.05 && now%3==0) {
            Vec3 motion=player.getDeltaMovement();
            VampireManeuvers.launch(player,new Vec3(motion.x*.78,Math.max(-1.12,motion.y-.18),motion.z*.78));
            VampireArtFx.rush(player.serverLevel(),player.position(),motion);
        }
        if(!VampireLeapBalance.readyToLand(now,leap.start(),player.onGround(),window))return;
        LEAPS.remove(owner);
        int hits=leap.hit()!=null?1:0;
        double landingRadius=player.isShiftKeyDown()?1.45:2.35;
        float landingForce=player.isShiftKeyDown()?1.28f:1f;
        for(LivingEntity enemy:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(landingRadius,.8,landingRadius),
                e->VampireBloodwebRuntime.hostile(player,e)&&player.hasLineOfSight(e))) {
            if(enemy.getUUID().equals(leap.hit()))continue; // contact victim was already hit
            if(enemy.hurt(player.damageSources().playerAttack(player),
                    VampireAugments.force(progress.unlocked,"predators_leap",
                            VampireLeapBalance.impactDamage(leap.apex())*landingForce))) {
                if(++hits>=3)break;
            }
        }
        VampireBloodwebRuntime.onLeapLanded(player,hits>0);
        VampireArtFx.landing(player.serverLevel(),player.position(),now);
        if(hits>0) {
            int replenish=0;
            if(leap.hit()!=null&&progress.unlocked.contains("patient_hunter")
                    &&VampireSurvival.consumePreparedHunt(player))replenish+=3;
            if(leap.hit()!=null&&leap.apex()&&progress.unlocked.contains("apex_predator")) {
                replenish+=2;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,50,1,true,true));
            }
            if(replenish>0) {
                progress.blood=Math.min(MAX_BLOOD,progress.blood+replenish);
                progress.save(player);ProgressSync.send(player);
            }
            player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                    player.getX(),player.getY()+.25,player.getZ(),15,.6,.25,.6,.025);
        }
    }

    /** Called once per server-player tick; no world-wide entity searches. */
    public static void tick(ServerPlayer player) {
        VampireForce.tick(player);
        VampireAdvanced.tick(player);
        tickLeap(player);
        VampireBloodwebRuntime.tick(player);
        VampireManeuvers.tick(player);
        Long mistUntil=MIST_FORMS.get(player.getUUID());
        if(mistUntil!=null){
            if(player.serverLevel().getGameTime()>=mistUntil || !player.isAlive()){
                MIST_FORMS.remove(player.getUUID());
                VampireArtFx.sprite(player,5,player,0);
            }
            else if(player.tickCount%3==0){
                Vec3 motion=player.getDeltaMovement();
                Vec3 gaze=player.getLookAngle();
                double speed=player.isShiftKeyDown()?.18:.53;
                Vec3 flow=new Vec3(gaze.x*speed,Math.max(-.12,Math.min(.09,motion.y+gaze.y*.075)),gaze.z*speed);
                if(player.horizontalCollision)flow=flow.scale(.35);
                VampireManeuvers.launch(player,motion.scale(.30).add(flow.scale(.70)));
                player.fallDistance=0;
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,6,0,false,false));
                if(player.isShiftKeyDown())player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,6,1,false,false));
                if(player.tickCount%6==0)VampireArtFx.mist(player.serverLevel(),player.position(),player.tickCount);
                if(player.tickCount%28==0)VampireArtFx.sprite(player,5,player,42);
            }
        }
        UUID owner = player.getUUID();
        if (!FEEDING.containsKey(owner) && !BONDS.containsKey(owner)) return;
        long now = player.serverLevel().getGameTime();
        Progress progress = Progress.load(player);
        if (!"vampire".equals(progress.primary) || !player.isAlive()) { clear(player); return; }

        Channel channel = FEEDING.get(owner);
        if (channel != null) {
            LivingEntity victim = target(player, channel.target());
            if (victim == null || !eligible(player, victim) || now >= channel.end()
                    || player.distanceToSqr(victim) > 3.5 * 3.5 || !player.hasLineOfSight(victim)
                    || progress.blood >= MAX_BLOOD) {
                FEEDING.remove(owner);
                ProgressSync.send(player);
            } else if (now >= channel.nextPulse()) {
                if (victim.hurt(player.damageSources().playerAttack(player), 1.0F)) {
                    progress.blood = Math.min(MAX_BLOOD, progress.blood + VampireBalance.feedGain(
                            progress.unlocked.contains("sovereign_circulation"),
                            "crimson_alchemist".equals(progress.archetype)));
                    progress.save(player);
                    player.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                            victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(),
                            4, 0.2, 0.2, 0.2, 0.04);
                    ProgressSync.send(player);
                    player.displayClientMessage(Component.literal("Feeding: blood " + progress.blood + "/100"), true);
                }
                FEEDING.put(owner, new Channel(channel.target(), channel.end(), now + 20));
            }
        }

        Bond bond = BONDS.get(owner);
        if (bond != null) {
            LivingEntity victim = target(player, bond.target());
            double range = VampireAugments.reach(progress.unlocked,"blood_drain",16.0);
            int outside = victim == null ? 999 :
                    (player.distanceToSqr(victim) > range * range || !player.hasLineOfSight(victim) ? bond.outOfRangeTicks() + 1 : 0);
            int grace = VampireAugments.control(progress.unlocked,"blood_drain",10);
            if (victim == null || !VampireBloodwebRuntime.hostile(player, victim) || now >= bond.end() || outside > grace) {
                BONDS.remove(owner);
                ProgressSync.send(player);
                player.displayClientMessage(Component.literal("Your blood bond has broken."), true);
            } else if(now%8==0 && outside==0) {
                VampireArtFx.tether(player.serverLevel(),player.getEyePosition(),
                        victim.position().add(0,victim.getBbHeight()*.6,0),false);
                if(player.tickCount%32==0)VampireArtFx.sprite(player,2,victim,46);
                BONDS.put(owner,new Bond(bond.target(),bond.end(),bond.nextPulse(),outside));
            } else if (now >= bond.nextPulse()) {
                boolean haul=player.isShiftKeyDown()&&player.onGround()&&player.distanceToSqr(victim)>9;
                if (outside == 0 && haul) {
                    VampireManeuvers.push(victim,player.position().subtract(victim.position()),.72,.08);
                    VampireArtFx.technique(player,"sigil",victim.position(),player.position(),.5,true);
                } else if (outside == 0 && victim.hurt(player.damageSources().playerAttack(player), 1.0F)) {
                    if(progress.unlocked.contains("mod_blood_drain__sanguine_puppet") && victim instanceof net.minecraft.world.entity.Mob thrall) {
                        thrall.setTarget(null);
                        thrall.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,40,0,false,true));
                    }
                    player.heal(1.0F);
                    progress.blood = Math.min(MAX_BLOOD, progress.blood +
                            (progress.unlocked.contains("sovereign_circulation") ? 5 : 3));
                    progress.save(player);
                    player.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                            victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(),
                            3, 0.15, 0.2, 0.15, 0.02);
                    VampireArtFx.tether(player.serverLevel(),player.getEyePosition(),
                            victim.position().add(0,victim.getBbHeight()*.6,0),true);
                    ProgressSync.send(player);
                }
                BONDS.put(owner, new Bond(bond.target(), bond.end(), now + 20, outside));
            } else {
                BONDS.put(owner, new Bond(bond.target(), bond.end(), bond.nextPulse(), outside));
            }
        }
    }

    private VampireAbilities() { }
}
