package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-only, short-lived physical Vampire powers. No client can submit entity IDs,
 * positions, impulses or damage values. The server chooses and validates all targets.
 * No player targets, block destruction, movement of block entities, or claim bypasses.
 */
public final class VampireForce {
    private static final Map<UUID, Rush> RUSHES = new HashMap<>();
    private static final Map<UUID, Carry> CARRIES = new HashMap<>();
    private static final Map<UUID, Throw> THROWS = new HashMap<>();
    private record Rush(Vec3 heading, double bank, long nextBloodTick) { }
    private record Carry(Mob mob, boolean hadNoAi, boolean hadNoGravity, long began, long expires) { }
    private record Throw(Mob mob, boolean hadNoAi, boolean hadNoGravity, Vec3 previous, double speed, long released, long expires) { }

    public static boolean rushing(ServerPlayer player) { return RUSHES.containsKey(player.getUUID()); }
    public static boolean carrying(ServerPlayer player) { return CARRIES.containsKey(player.getUUID()); }
    public static LivingEntity carriedCreature(ServerPlayer player){
        Carry c=CARRIES.get(player.getUUID());return c==null?null:c.mob();
    }

    private static void restore(Mob mob, boolean noAi, boolean noGravity) {
        if (!mob.isRemoved()) {
            mob.setNoAi(noAi);
            mob.setNoGravity(noGravity);
        }
    }

    public static void clear(ServerPlayer player) {
        UUID id = player.getUUID();
        RUSHES.remove(id);
        Carry carry = CARRIES.remove(id);
        if (carry != null) restore(carry.mob(), carry.hadNoAi(), carry.hadNoGravity());
        Throw thrown = THROWS.remove(id);
        if (thrown != null) restore(thrown.mob(), thrown.hadNoAi(), thrown.hadNoGravity());
    }

    public static void stopRush(ServerPlayer player) {
        if (RUSHES.remove(player.getUUID()) != null) ProgressSync.send(player);
    }

    public static String bloodrush(ServerPlayer player, Progress progress) {
        UUID id = player.getUUID();
        if (!progress.unlocked.contains("bloodrush")) return "Unlock Bloodrush on the Vampire wheel first.";
        if (RUSHES.remove(id) != null) {
            ProgressSync.send(player);
            return "Bloodrush released. Your remaining momentum is yours to control.";
        }
        if (player.isPassenger() || player.isInWater()) return "You cannot begin Bloodrush while mounted or swimming.";
        if (CARRIES.containsKey(id)) return "Release what you are carrying before beginning Bloodrush.";
        if (progress.blood < 3) return "Bloodrush requires at least 3 blood to begin.";
        Vec3 look = player.getLookAngle();
        Vec3 direction = new Vec3(look.x, 0, look.z);
        if (direction.lengthSqr() < 0.001) return "Look along the ground to start Bloodrush.";
        progress.blood -= 2; // Up-front cost prevents cost-free toggle spam.
        progress.save(player);
        RUSHES.put(id, new Rush(direction.normalize(), 0, player.serverLevel().getGameTime() + 10));
        ProgressSync.send(player);
        return "Bloodrush begun. Crouch to drift and bank momentum, then stand to release the boost. Recast to coast. Blood drains while active.";
    }

    public static String strength(ServerPlayer player, Progress progress) {
        if (!progress.unlocked.contains("monstrous_strength")) return "Unlock Monstrous Strength on the Vampire wheel first.";
        UUID id = player.getUUID();
        Carry carry = CARRIES.remove(id);
        if (carry != null) {
            if (player.isShiftKeyDown() && progress.unlocked.contains("mod_monstrous_strength__gentle_hand")) {
                // The creature is already held in clear space ahead of the player.
                carry.mob().fallDistance = 0;
                carry.mob().setDeltaMovement(Vec3.ZERO);
                restore(carry.mob(), carry.hadNoAi(), carry.hadNoGravity());
                ProgressSync.send(player);
                return "Gentle Hand: target released unharmed.";
            }
            throwMob(player, carry, progress);
            ProgressSync.send(player);
            return "Monstrous Strength: target hurled. Collisions can strike nearby creatures.";
        }
        if (RUSHES.containsKey(id)) return "Release Bloodrush before grabbing a creature.";
        if (THROWS.containsKey(id)) return "Your previous throw has not yet resolved.";
        LivingEntity aimed = VampireAbilities.aimedAt(player, 3.3);
        if (!(aimed instanceof Mob mob) || mob.getBbWidth() > 1.7 || mob.getBbHeight() > 3.0
                || mob.getMaxHealth() > 80 || (mob instanceof TamableAnimal pet && pet.isTame())
                || mob.isPassenger() || mob.isVehicle())
            return "Aim directly at an eligible, carryable creature within 3.3 blocks.";
        for (Carry other : CARRIES.values()) if (other.mob() == mob) return "Another Vampire is already carrying that creature.";
        if (progress.blood < 5) return "Monstrous Strength requires 5 blood to lift a creature.";
        Vec3 carryPosition = player.getEyePosition().add(player.getLookAngle().scale(2.1))
                .subtract(0, mob.getBbHeight() * 0.55, 0);
        if (!player.serverLevel().noCollision(mob, mob.getBoundingBox().move(carryPosition.subtract(mob.position()))))
            return "There is not enough room to lift that creature.";
        progress.blood -= 5;
        progress.save(player);
        long now=player.serverLevel().getGameTime();
        CARRIES.put(id, new Carry(mob, mob.isNoAi(), mob.isNoGravity(), now,
                now + (VampireAugments.duration(progress.unlocked,"monstrous_strength",120))));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        ProgressSync.send(player);
        return "Creature lifted. Hold your grip to build throwing force, then aim and recast. Gentle Hand can lower the creature while crouched.";
    }

    private static void throwMob(ServerPlayer player, Carry carry, Progress progress) {
        Mob mob = carry.mob();
        if (!mob.isAlive() || mob.level() != player.level()) {
            restore(mob, carry.hadNoAi(), carry.hadNoGravity());
            return;
        }
        Vec3 look = player.getLookAngle();
        double hold = Math.min(1, (player.serverLevel().getGameTime()-carry.began()) / 24.0);
        double weight = Math.min(1, mob.getBbWidth() * mob.getBbHeight() / 3.5);
        Vec3 impulse = look.scale(.82 + hold*.67 - weight*.22)
                .add(player.getDeltaMovement().scale(.38)).add(0,.28 - weight*.07,0);
        mob.setNoGravity(carry.hadNoGravity());
        // AI remains suspended during flight, then is restored on impact or timeout.
        mob.setDeltaMovement(impulse);
        mob.hurtMarked = true;
        mob.fallDistance = 0;
        long now = player.serverLevel().getGameTime();
        THROWS.put(player.getUUID(), new Throw(mob, carry.hadNoAi(), carry.hadNoGravity(), mob.position(), impulse.length(), now, now + 50));
        // Measured Grip rewards holding a struggling victim deliberately: after
        // 2 seconds of restraint, throwing it briefly disrupts its footing.
        int maxHold=progress.unlocked.contains("measured_grip")?200:120;
        if(progress.unlocked.contains("measured_grip") && now-(carry.expires()-maxHold)>=40)
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,85,1,false,true));
        if(progress.unlocked.contains("mod_monstrous_strength__rending_throw"))
            mob.addEffect(new MobEffectInstance(MobEffects.WITHER,80,0,false,true));
    }

    public static void tick(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!RUSHES.containsKey(id) && !CARRIES.containsKey(id) && !THROWS.containsKey(id)) return;
        Progress progress = Progress.load(player);
        if (!player.isAlive() || !"vampire".equals(progress.primary)) { clear(player); return; }
        long now = player.serverLevel().getGameTime();

        Rush rush = RUSHES.get(id);
        if (rush != null) {
            if (player.isPassenger() || player.isInWater() || progress.blood <= 0) {
                stopRush(player);
                player.displayClientMessage(Component.literal("Bloodrush ended."), true);
            } else {
                Vec3 look = player.getLookAngle();
                Vec3 desired = new Vec3(look.x, 0, look.z);
                if (desired.lengthSqr() < 0.001) desired = rush.heading();
                else desired = desired.normalize();
                boolean drift=player.isShiftKeyDown()&&player.onGround();
                double steer = progress.unlocked.contains("mod_bloodrush__corner_runner") ? 0.19 : 0.11;
                if(drift)steer*=2.45;
                Vec3 heading = rush.heading().scale(1.0 - steer).add(desired.scale(steer)).normalize();
                Vec3 motion = player.getDeltaMovement();
                double turn=1-Math.max(-1,Math.min(1,rush.heading().dot(desired)));
                double bank=drift?Math.min(.28,rush.bank()+turn*.08):0;
                double speed=drift?Math.max(.26,motion.horizontalDistance()*.80):
                        Math.min(1.17,Math.max(.23,motion.horizontalDistance())+.045+rush.bank());
                if(player.horizontalCollision){
                    stopRush(player);
                    VampireArtFx.technique(player,"terror",player.position(),null,.9,true);
                    player.displayClientMessage(Component.literal("Bloodrush: collision broke your run."),true);
                    return;
                }
                if(!drift&&rush.bank()>.05)VampireArtFx.technique(player,"blade",player.position(),player.position().add(heading.scale(1.8)),.65,true);
                player.setDeltaMovement(heading.x * speed, motion.y, heading.z * speed);
                player.hurtMarked = true;
                // ServerPlayer movement is client-predicted; regularly synchronize the physical impulse.
                if (player.tickCount % 5 == 0) player.connection.send(new ClientboundSetEntityMotionPacket(player));
                long nextDrain = rush.nextBloodTick();
                if (now >= nextDrain) {
                    progress.blood = Math.max(0, progress.blood - 1);
                    progress.save(player);
                    ProgressSync.send(player);
                    nextDrain = now + (10 + VampireAugments.level(progress.unlocked,"bloodrush","economy")*3);
                    if (progress.blood <= 0) {
                        stopRush(player);
                        player.displayClientMessage(Component.literal("Your blood reserve is exhausted."), true);
                    }
                }
                if (RUSHES.containsKey(id)) RUSHES.put(id, new Rush(heading, bank, nextDrain));
                if(progress.unlocked.contains("mod_bloodrush__ram") && now%5==0){
                    for(LivingEntity contact:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            player.getBoundingBox().inflate(1.2),e->VampireBloodwebRuntime.hostile(player,e))){
                        Vec3 away=contact.position().subtract(player.position());
                        if(away.horizontalDistanceSqr()>.01){away=away.normalize();contact.push(away.x*.95,.25,away.z*.95);}
                        contact.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,1,false,true));
                        stopRush(player);break;
                    }
                }
                if(progress.unlocked.contains("mod_bloodrush__kinetic_pounce") && motion.y>.17){
                    player.setDeltaMovement(heading.x*1.1,Math.max(.55,motion.y),heading.z*1.1);
                    stopRush(player);
                }
                if (player.tickCount % 4 == 0) {
                    VampireArtFx.rush(player.serverLevel(),player.position(),heading);
                    if(drift)VampireArtFx.technique(player,"blade",player.position(),null,.52+bank,false);
                    if(player.tickCount%32==0)VampireArtFx.sprite(player,3,player,45);
                }
            }
        }

        Carry carry = CARRIES.get(id);
        if (carry != null) {
            // Living Shield redirects a hit through the held enemy in onDamaged,
            // never grants an unconditional armor buff.
            Mob mob = carry.mob();
            if (!mob.isAlive() || !VampireAbilities.eligible(player, mob)
                    || mob.level() != player.level() || now >= carry.expires()
                    || player.distanceToSqr(mob) > 40 || player.isPassenger()) {
                CARRIES.remove(id);
                restore(mob, carry.hadNoAi(), carry.hadNoGravity());
                ProgressSync.send(player);
            } else {
                Vec3 goal = player.getEyePosition().add(player.getLookAngle().scale(2.1))
                        .subtract(0, mob.getBbHeight() * 0.55, 0);
                Vec3 offset = goal.subtract(mob.position());
                if (player.serverLevel().noCollision(mob, mob.getBoundingBox().move(offset))
                        && VampireManeuvers.clearPath(player,mob.getEyePosition(),goal.add(0,mob.getEyeHeight(),0))) {
                    if(player.tickCount%4==0&&player.getDeltaMovement().horizontalDistanceSqr()>.035){
                        Vec3 motion=player.getDeltaMovement();
                        double drag=Math.max(.65,.94-mob.getBbWidth()*mob.getBbHeight()*.07);
                        VampireManeuvers.launch(player,new Vec3(motion.x*drag,motion.y,motion.z*drag));
                    }
                    mob.setPos(goal.x, goal.y, goal.z);
                    if(player.tickCount%10==0) {
                        VampireArtFx.tether(player.serverLevel(),player.getEyePosition(),
                                mob.position().add(0,mob.getBbHeight()*.5,0),true);
                        if(player.tickCount%30==0)VampireArtFx.sprite(player,3,mob,45);
                    }
                    mob.setDeltaMovement(Vec3.ZERO);
                    mob.fallDistance = 0;
                    mob.hurtMarked = true;
                } else {
                    CARRIES.remove(id);
                    restore(mob, carry.hadNoAi(), carry.hadNoGravity());
                    ProgressSync.send(player);
                    player.displayClientMessage(Component.literal("You lose your grip against an obstruction."), true);
                }
            }
        }

        Throw thrown = THROWS.get(id);
        if (thrown != null) {
            Mob mob = thrown.mob();
            if (!mob.isAlive() || !VampireAbilities.eligible(player, mob)
                    || mob.level() != player.level() || now >= thrown.expires()) {
                THROWS.remove(id);
                restore(mob, thrown.hadNoAi(), thrown.hadNoGravity());
            } else if (now >= thrown.released() + 3) {
                LivingEntity struck = null;
                for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new net.minecraft.world.phys.AABB(thrown.previous(),mob.position()).inflate(.7),
                        e -> e != mob && VampireBloodwebRuntime.hostile(player,e))) {
                    if(!other.getBoundingBox().inflate(.4).intersects(mob.getBoundingBox())
                            &&other.getBoundingBox().inflate(.4).clip(thrown.previous().add(0,.5,0),mob.position().add(0,.5,0)).isEmpty())continue;
                    if(!mob.hasLineOfSight(other))continue;
                    struck = other;
                    break;
                }
                if (struck != null || mob.horizontalCollision || mob.verticalCollision) {
                    // A single collision resolves the throw; it cannot repeatedly damage victims.
                    float damage = (float)(1.5+Math.min(5,thrown.speed()*2.8));
                    if (struck != null) struck.hurt(player.damageSources().playerAttack(player), damage + 1.0F);
                    mob.hurt(player.damageSources().playerAttack(player), damage);
                    if(progress.unlocked.contains("mod_monstrous_strength__rending_throw")) {
                        // A concussive displacement is different from a flat
                        // damage multiplier; only validated hostile targets move.
                        int displaced=0;
                        for(LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                                mob.getBoundingBox().inflate(2.1), e->e!=mob && VampireAbilities.eligible(player,e))) {
                            Vec3 away=other.position().subtract(mob.position());
                            if(away.horizontalDistanceSqr()>.01)other.push(away.x*.22,.16,away.z*.22);
                            if(++displaced>=3)break;
                        }
                    }
                    player.serverLevel().sendParticles(ParticleTypes.CRIT,
                            mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(),
                            8, 0.25, 0.3, 0.25, 0.12);
                    VampireArtFx.landing(player.serverLevel(),mob.position(),now);
                    THROWS.remove(id);
                    restore(mob, thrown.hadNoAi(), thrown.hadNoGravity());
                } else {
                    THROWS.put(id,new Throw(mob,thrown.hadNoAi(),thrown.hadNoGravity(),mob.position(),
                            mob.getDeltaMovement().length(),thrown.released(),thrown.expires()));
                    if(now%4==0)VampireArtFx.technique(player,"blade",thrown.previous(),mob.position(),.58,false);
                }
            }
        }
    }

    private VampireForce() { }
}
