package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.network.VampireAbilityHudPayload;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import com.bannerclaim.ascendancy.progression.VampireWebDesign;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-owned, transient ability phases. A cast supplies no client target or position. */
final class VampireManeuvers {
    enum Art {
        SCENT, GAZE, SIGIL, RUPTURE, PURSUIT, EXECUTION, DOUBLE,
        COURT, TERROR, BREACH, BLADES, ABERRATION, OMEN
    }

    private static final Map<UUID, EnumMap<Art, Phase>> ACTIVE = new HashMap<>();

    private static final class Phase {
        final ResourceKey<Level> dimension;
        final Vec3 origin;
        final Vec3 forward;
        final UUID target;
        final long start;
        final long end;
        final Set<UUID> contacts = new HashSet<>();
        final int reach;
        final int control;
        final int force;
        final String modifier;
        int charge;
        Vec3 previous;
        boolean signaled;

        Phase(ServerPlayer player, Progress progress, String skill, LivingEntity target, int ticks) {
            dimension = player.level().dimension();
            origin = previous = player.position();
            forward = flat(player.getLookAngle());
            this.target = target == null ? null : target.getUUID();
            start = player.serverLevel().getGameTime();
            end = start + VampireAugments.duration(progress.unlocked, skill, ticks);
            reach = VampireAugments.level(progress.unlocked, skill, "reach");
            control = VampireAugments.level(progress.unlocked, skill, "control");
            force = VampireAugments.level(progress.unlocked, skill, "force");
            var spec=VampireWebDesign.skill(skill);
            modifier=spec==null?"":spec.modifiers().stream().map(VampireWebDesign.Modifier::id)
                    .filter(progress.unlocked::contains).findFirst().orElse("");
        }

        boolean uses(String suffix){return modifier.endsWith("__"+suffix);}
    }

    static void start(ServerPlayer player, Progress progress, Art art, String skill, LivingEntity target, int ticks) {
        var phases = ACTIVE.computeIfAbsent(player.getUUID(), id -> new EnumMap<>(Art.class));
        phases.put(art, new Phase(player, progress, skill, target, ticks));
    }

    static void clear(ServerPlayer player) { ACTIVE.remove(player.getUUID()); }

    static VampireAbilityHudPayload.Technique meter(ServerPlayer player) {
        var phases=ACTIVE.get(player.getUUID());
        if(phases==null)return null;
        long now=player.serverLevel().getGameTime();
        Art art=null;
        Phase phase=null;
        for(var entry:phases.entrySet()){
            Phase candidate=entry.getValue();
            if(candidate.end<=now||candidate.dimension!=player.level().dimension())continue;
            if(phase==null||candidate.start>phase.start){phase=candidate;art=entry.getKey();}
        }
        if(phase==null)return null;
        long age=now-phase.start;
        String name=switch(art){
            case SCENT -> "BLOOD SCENT";
            case GAZE -> "MESMERIZE";
            case SIGIL -> "BLOOD SIGILS";
            case RUPTURE -> "HEART RUPTURE";
            case PURSUIT -> "APEX PURSUIT";
            case EXECUTION -> "NO WITNESSES";
            case DOUBLE -> "SHADOW DOUBLE";
            case COURT -> "CRIMSON DOMINION";
            case TERROR -> "DOMINION OF WILL";
            case BREACH -> "CATACLYSM";
            case BLADES -> "SANGUINE BLADES";
            case ABERRATION -> "ABERRATION";
            case OMEN -> "ECHOES";
        };
        boolean ready=switch(art){
            case GAZE -> phase.charge>=8;
            case RUPTURE -> VampireManeuverRules.onBeat(age,phase.control,phase.charge);
            case OMEN -> phase.charge==1;
            case BLADES, ABERRATION -> phase.charge>0;
            case SIGIL, DOUBLE -> true;
            default -> false;
        };
        String prompt=switch(art){
            case GAZE -> ready?"Aim & recast":"Hold gaze";
            case RUPTURE -> ready?"Release now":age<18?"Wait for beat":"Beat passed";
            case SIGIL -> "Recast to snap";
            case DOUBLE -> "Crouch & recast";
            case BLADES,ABERRATION -> ready?phase.charge+" charged · Recast":"Strike hostiles";
            case OMEN -> ready?"Sidestep & recast":"Read approach";
            case EXECUTION -> "Crouch behind";
            case COURT -> player.isShiftKeyDown()?"Bar the edge":"Draw inward";
            default -> "";
        };
        return new VampireAbilityHudPayload.Technique(name,prompt,(int)(phase.end-now),(int)(phase.end-phase.start),ready);
    }

    private static Phase get(ServerPlayer player, Art art) {
        var phases = ACTIVE.get(player.getUUID());
        return phases == null ? null : phases.get(art);
    }

    private static void stop(ServerPlayer player, Art art) {
        var phases = ACTIVE.get(player.getUUID());
        if (phases == null) return;
        phases.remove(art);
        if (phases.isEmpty()) ACTIVE.remove(player.getUUID());
    }

    private static Vec3 flat(Vec3 v) { return new Vec3(v.x, 0, v.z).normalize(); }

    private static LivingEntity target(ServerPlayer player, Phase phase) {
        if (phase.target == null) return null;
        Entity entity = player.serverLevel().getEntity(phase.target);
        return entity instanceof LivingEntity victim && VampireBloodwebRuntime.hostile(player, victim)
                ? victim : null;
    }

    private static Vec3 chest(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .55, 0); }

    static boolean clearPath(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static boolean facing(ServerPlayer player, LivingEntity victim, double cone) {
        return player.getLookAngle().dot(chest(victim).subtract(player.getEyePosition()).normalize()) >= cone;
    }

    static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private static void slow(LivingEntity target, int ticks, int amp) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amp, false, true));
    }

    static void push(LivingEntity target, Vec3 direction, double impulse, double lift) {
        Vec3 n = flat(direction);
        if (n.lengthSqr() > .001) target.push(n.x * impulse, lift, n.z * impulse);
    }

    static void launch(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    static boolean safeRecall(ServerPlayer player, Vec3 destination) {
        var pos = net.minecraft.core.BlockPos.containing(destination);
        return player.serverLevel().hasChunkAt(pos) && player.level().getWorldBorder().isWithinBounds(pos)
                && player.serverLevel().noCollision(player,
                    player.getBoundingBox().move(destination.subtract(player.position())));
    }

    /** Only the corresponding ability may resolve its live phase. */
    static String recast(ServerPlayer player, Progress progress, String skill) {
        Art art = switch (skill) {
            case "mesmerize" -> Art.GAZE;
            case "heart_rupture" -> Art.RUPTURE;
            case "blood_sigils" -> Art.SIGIL;
            case "ns_evasion_2" -> Art.DOUBLE;
            case "ca_mutation_2" -> Art.BLADES;
            case "ca_perfect_aberration" -> Art.ABERRATION;
            case "echoes_of_tomorrow" -> Art.OMEN;
            default -> null;
        };
        if (art == null) return null;
        Phase phase = get(player, art);
        if (phase == null) return null;
        long now = player.serverLevel().getGameTime();
        if (phase.dimension != player.level().dimension() || now >= phase.end) return null;
        LivingEntity victim = target(player, phase);
        return switch (art) {
            case GAZE -> order(player, phase, victim);
            case RUPTURE -> rupture(player, progress, phase, victim, now);
            case SIGIL -> {
                stop(player, art);
                if (victim == null || !player.hasLineOfSight(victim)) yield "The sigil thread frays.";
                sigilSweep(player, phase, victim, true);
                yield "The crimson thread snaps back along its length.";
            }
            case DOUBLE -> {
                if (!player.isShiftKeyDown()) yield "Crouch and recast to slip back to your double.";
                if (player.isPassenger() || player.distanceToSqr(phase.origin) > 14 * 14
                        || !safeRecall(player, phase.origin)) yield "Your double is beyond a safe return.";
                stop(player, art);
                Vec3 from = player.position();
                player.teleportTo(phase.origin.x, phase.origin.y, phase.origin.z);
                player.fallDistance = 0;
                VampireArtFx.anchor(player.serverLevel(), from, now);
                VampireArtFx.anchor(player.serverLevel(), phase.origin, now);
                yield "Shadow Double: you take the double's place.";
            }
            case BLADES -> releaseBlades(player, progress, phase);
            case ABERRATION -> {
                stop(player, art);
                VampireMasteryRuntime.releaseAberration(player);
                if (phase.charge > 0) vent(player, phase);
                yield "Aberration shed. Exhaustion takes hold.";
            }
            case OMEN -> {
                if (victim == null || !player.hasLineOfSight(victim)) yield "You need sight of the foretold attacker.";
                if (phase.charge != 1) yield "Wait until the omen lights up, then step sideways and recast.";
                Vec3 lateral = flat(player.position().subtract(phase.origin));
                if (!VampireManeuverRules.crossedForecast(player.distanceToSqr(phase.origin),lateral.dot(phase.forward)))
                    yield "Move sideways across the predicted approach before recasting.";
                stop(player, art);
                progress.fateDebt = Math.max(0, progress.fateDebt - 9);
                progress.save(player); ProgressSync.send(player);
                if (victim instanceof Mob mob) mob.getNavigation().stop();
                slow(victim, 32 + phase.control * 4, 1);
                VampireArtFx.technique(player, "omen", phase.origin, victim.position(), 1.3, true);
                yield "You stepped outside the forecast. Fate Debt falls.";
            }
            default -> null;
        };
    }

    private static String order(ServerPlayer player, Phase phase, LivingEntity victim) {
        if (!(victim instanceof Mob mob) || phase.charge < 8) return "Hold your gaze until the golden ring closes.";
        Vec3 end = player.getEyePosition().add(player.getLookAngle().scale(7 + phase.reach));
        var hit = player.serverLevel().clip(new ClipContext(player.getEyePosition(), end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 point = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(player.getLookAngle().scale(.4));
        var feet = net.minecraft.core.BlockPos.containing(point);
        if (!player.serverLevel().hasChunkAt(feet) || !mob.getNavigation().moveTo(point.x, point.y, point.z, 1.15))
            return "Give the thrall a clear route across nearby ground.";
        stop(player, Art.GAZE);
        VampireBloodwebRuntime.afterCast(player,Progress.load(player),"mesmerize",mob,player.position());
        VampireArtFx.technique(player, "gaze", chest(mob), point, .8, true);
        return "Mesmerize: the thrall obeys your movement order.";
    }

    private static String rupture(ServerPlayer player, Progress progress, Phase phase, LivingEntity victim, long now) {
        long age = now - phase.start;
        double reach=14+phase.reach;
        if (victim == null || player.distanceToSqr(victim)>reach*reach
                || !player.hasLineOfSight(victim) || !facing(player, victim, .65)) {
            return "Keep the marked heart in sight before releasing.";
        }
        if (age < 18) return "Wait for the bright heartbeat.";
        stop(player, Art.RUPTURE);
        float damage = 2f + phase.charge * .13f + phase.force * .4f;
        boolean onBeat = VampireManeuverRules.onBeat(age,phase.control,phase.charge);
        if (onBeat) damage += 2.5f;
        boolean landed = victim.hurt(player.damageSources().playerAttack(player), damage);
        if (landed && onBeat) {
            slow(victim, 35 + phase.control * 4, 1);
            VampireBloodwebRuntime.afterCast(player, progress, "heart_rupture", victim, player.position());
        }
        slow(player, onBeat ? 14 : 32, 1);
        VampireArtFx.technique(player, "heart", chest(victim), null, onBeat ? 1.5 : .7, true);
        return onBeat ? "Heart Rupture: clean release on the beat." : "Heart Rupture: weak release off the beat.";
    }

    static void damaged(ServerPlayer player) {
        if (get(player, Art.RUPTURE) != null) {
            stop(player, Art.RUPTURE);
            say(player, "The hit broke your hold on the heart.");
        }
        stop(player, Art.GAZE);
    }

    static void struck(ServerPlayer player, LivingEntity victim) {
        if (!VampireBloodwebRuntime.hostile(player, victim)) return;
        Phase blade = get(player, Art.BLADES);
        if (blade != null) {
            blade.contacts.add(victim.getUUID());
            blade.charge = Math.min(3, blade.contacts.size());
            VampireArtFx.technique(player, "blade", chest(victim), null, .55 + .18 * blade.charge, false);
        }
        Phase unstable = get(player, Art.ABERRATION);
        if (unstable != null) {
            unstable.contacts.add(victim.getUUID());
            unstable.charge = Math.min(4, unstable.contacts.size());
        }
    }

    private static String releaseBlades(ServerPlayer player, Progress progress, Phase phase) {
        if (phase.charge == 0) return "Cut a hostile to seed the blades before releasing.";
        if (progress.instability >= 88) return "Your blades are too unstable to release safely.";
        stop(player, Art.BLADES);
        VampireMasteryRuntime.releaseBlades(player);
        int hits = 0;
        Vec3 forward = player.getLookAngle();
        for (LivingEntity enemy : VampireBloodwebRuntime.foes(player, 3.4 + .45 * phase.reach, 8)) {
            Vec3 delta = chest(enemy).subtract(player.getEyePosition());
            if (forward.dot(delta.normalize()) < .5 || hits >= phase.charge + 1) continue;
            enemy.hurt(player.damageSources().playerAttack(player), 2.5f + phase.force * .4f);
            push(enemy, delta, .35, .12);
            hits++;
        }
        progress.instability = Math.min(100, progress.instability + 10 + 3 * phase.charge);
        progress.save(player); ProgressSync.send(player);
        VampireArtFx.technique(player, "blade", player.position().add(0, 1, 0),
                player.position().add(flat(forward).scale(3)), 2, true);
        return "Sanguine Blades: " + hits + " caught in the rake. Instability rises.";
    }

    private static void vent(ServerPlayer player, Phase phase) {
        double radius = 1.5 + .6 * phase.charge;
        for (LivingEntity enemy : VampireBloodwebRuntime.foes(player, radius, 8)) {
            Vec3 direction = enemy.position().subtract(player.position());
            if (direction.lengthSqr() <= radius * radius) push(enemy, direction, .42 + .12 * phase.charge, .18);
        }
        VampireArtFx.technique(player, "blade", player.position(), null, radius, true);
    }

    static void tick(ServerPlayer player) {
        var phases = ACTIVE.get(player.getUUID());
        if (phases == null) return;
        if (!player.isAlive()) { clear(player); return; }
        long now = player.serverLevel().getGameTime();
        // Effects may synchronously call damage hooks. Iterate a stable set of keys.
        for (Art art : phases.keySet().toArray(Art[]::new)) {
            Phase phase = get(player, art);
            if (phase == null) continue;
            if (phase.dimension != player.level().dimension() || now >= phase.end) {
                stop(player, art);
                if (phase.dimension == player.level().dimension()) {
                    if (art == Art.RUPTURE) { slow(player, 24, 1); say(player, "The heartbeat passed without a release."); }
                    if (art == Art.OMEN) {
                        Progress p = Progress.load(player);
                        p.fateDebt = Math.min(100, p.fateDebt + 8);
                        p.save(player); ProgressSync.send(player);
                        say(player, "The forecast passed unused. Fate Debt rises.");
                    }
                }
                continue;
            }
            long age = now - phase.start;
            LivingEntity victim = target(player, phase);
            switch (art) {
                case SCENT -> scent(player, phase, age);
                case GAZE -> gaze(player, phase, victim, age);
                case RUPTURE -> pressure(player, phase, victim, age);
                case SIGIL -> {
                    if (victim == null || player.distanceToSqr(victim) > 18 * 18) stop(player, art);
                    else if (age % 4 == 0) {
                        sigilSweep(player, phase, victim, false);
                        VampireArtFx.sigil(player.serverLevel(),victim,now);
                    }
                }
                case PURSUIT -> pursue(player, phase, victim, age);
                case EXECUTION -> execute(player, phase, victim, age);
                case DOUBLE -> doubleStep(player, phase, age);
                case COURT -> court(player, phase, age);
                case TERROR -> terror(player, phase, age);
                case BREACH -> breach(player, phase, age);
                case BLADES, ABERRATION -> {
                    if (age % 12 == 0) VampireArtFx.technique(player, "blade",
                            player.position().add(0,.85,0), null, .6 + phase.charge * .16, false);
                }
                case OMEN -> omen(player, phase, victim, age);
            }
        }
    }

    private static void scent(ServerPlayer player, Phase phase, long age) {
        if (age % 5 != 0) return;
        double radius = Math.min(16 * (1 + .08 * phase.reach), 2 + age * (.46 + .03 * phase.reach));
        VampireArtFx.technique(player, "scent", phase.origin, null, radius, false);
        for (LivingEntity e : VampireBloodwebRuntime.foesNear(player, phase.origin, radius, 18)) {
            if (e.distanceToSqr(phase.origin) > radius * radius
                    || e.getHealth() > e.getMaxHealth() * (.65 + .05 * phase.force)
                    || !phase.contacts.add(e.getUUID())) continue;
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 65 + phase.control * 10));
            VampireArtFx.technique(player, "scent", e.position(), null, .6, true);
            if(phase.uses("blindspot")&&e instanceof Mob mob&&mob.getTarget()==player
                    &&flat(e.getLookAngle()).dot(flat(player.position().subtract(e.position())))<-.25)mob.setTarget(null);
            if(phase.uses("warning")&&e instanceof Mob mob&&mob.getTarget()==player)slow(e,22+phase.control*5,1);
            if(phase.uses("pulse_chain")&&!phase.signaled){
                phase.signaled=true;
                for(LivingEntity relay:VampireBloodwebRuntime.foesNear(player,e.position(),4,6)){
                    if(relay.distanceToSqr(e)>16||!phase.contacts.add(relay.getUUID()))continue;
                    relay.addEffect(new MobEffectInstance(MobEffects.GLOWING,42+phase.control*7));
                    VampireArtFx.technique(player,"scent",chest(e),chest(relay),.5,false);
                }
            }
        }
    }

    private static void gaze(ServerPlayer player, Phase phase, LivingEntity victim, long age) {
        if (!(victim instanceof Mob mob) || player.distanceToSqr(mob) > (8 + phase.reach) * (8 + phase.reach)) {
            stop(player, Art.GAZE);
            return;
        }
        if (player.hasLineOfSight(mob) && facing(player, mob, .94 - .025 * phase.control)) {
            phase.charge = Math.min(16, phase.charge + 1);
        } else phase.charge = Math.max(0, phase.charge - 3);
        if (phase.charge < 8) return;
        if (age % 4 == 0) {
            mob.getNavigation().stop();
            if (mob.getTarget() == player) mob.setTarget(null);
            slow(mob, 7, 3+phase.force/2);
            VampireArtFx.technique(player, "gaze", player.getEyePosition(), mob.getEyePosition(), .5, false);
        }
        if (!phase.signaled) {
            phase.signaled = true;
            VampireArtFx.sprite(player,9,mob,18);
            VampireAbilityHudServer.send(player);
            say(player, "Gaze locked. Aim at nearby ground and recast to order movement.");
        }
    }

    private static void pressure(ServerPlayer player, Phase phase, LivingEntity victim, long age) {
        if (victim == null || player.distanceToSqr(victim) > (14 + phase.reach) * (14 + phase.reach)) {
            stop(player, Art.RUPTURE);
            return;
        }
        if (player.hasLineOfSight(victim) && facing(player, victim, .9 - .02 * phase.control))
            phase.charge = Math.min(22, phase.charge + 1);
        else phase.charge = Math.max(0, phase.charge - 2);
        boolean ready=VampireManeuverRules.onBeat(age,phase.control,phase.charge);
        if (age % 6 == 0) VampireArtFx.technique(player, "heart", chest(victim), null,
                .35 + phase.charge * .028, ready);
        if(ready&&!phase.signaled){
            phase.signaled=true;
            say(player,"Heartbeat crest. Recast now.");
            VampireAbilityHudServer.send(player);
        }
    }

    private static void sigilSweep(ServerPlayer player, Phase phase, LivingEntity victim, boolean snap) {
        Vec3 start = phase.origin.add(0,.7,0);
        Vec3 end = chest(victim);
        Vec3 line = end.subtract(start);
        double distance = line.length();
        if (distance < .6 || distance > 12 + phase.reach || !clearPath(player, start, end)) return;
        VampireArtFx.technique(player, "sigil", start, end, .7, snap);
        if(phase.uses("blood_prison")&&victim.getDeltaMovement().dot(start.subtract(end).normalize())>.035)
            slow(victim,12,2);
        Set<UUID> present = new HashSet<>();
        double width = .6 + phase.control * .08+(phase.uses("tripwire")?.28:0);
        var nearby = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(start,end).inflate(width), e -> e != victim && VampireBloodwebRuntime.hostile(player,e));
        int affected = 0;
        for (LivingEntity enemy : nearby) {
            Vec3 position = chest(enemy);
            Vec3 offset=position.subtract(start);
            double t=VampireManeuverRules.segmentParameter(offset.x,offset.y,offset.z,line.x,line.y,line.z);
            if (position.distanceToSqr(start.add(line.scale(t))) > width * width) continue;
            present.add(enemy.getUUID());
            if ((snap || !phase.contacts.contains(enemy.getUUID())) && affected++ < 6) {
                slow(enemy, snap ? 42 : 22+phase.control*3, snap ? 2 : 1);
                if (snap) push(enemy, start.subtract(position), .56+phase.force*.08, .08);
                else if(phase.uses("crimson_threads")) {
                    enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING,38));
                    VampireArtFx.technique(player,"sigil",end,position,.55,true);
                }
            }
        }
        phase.contacts.clear();
        phase.contacts.addAll(present);
    }

    private static void pursue(ServerPlayer player, Phase phase, LivingEntity victim, long age) {
        if (victim == null) { stop(player, Art.PURSUIT); return; }
        if (age % 3 == 0) VampireArtFx.technique(player, "scent", phase.previous, player.position(), .55, false);
        double travel = phase.previous.distanceToSqr(player.position());
        var contactBox=victim.getBoundingBox().inflate(.48,.42,.48);
        boolean contacted=travel<16 && (contactBox.intersects(player.getBoundingBox()) ||
                contactBox.clip(phase.previous.add(0,.8,0),player.position().add(0,.8,0)).isPresent())
                && player.hasLineOfSight(victim);
        phase.previous = player.position();
        if (contacted) {
            stop(player, Art.PURSUIT);
            float hit = 3.5f + (float)Math.min(2, player.getDeltaMovement().horizontalDistance() * 2) + phase.force * .35f;
            victim.hurt(player.damageSources().playerAttack(player), hit);
            push(victim, player.getDeltaMovement(), .55, .16);
            VampireArtFx.technique(player, "scent", victim.position(), null, 1.5, true);
        } else if ((age > 3 && player.onGround()) || player.horizontalCollision) {
            stop(player, Art.PURSUIT);
            slow(player, 24 - phase.control * 3, 1);
            say(player, "Apex Pursuit missed. Recover your footing.");
        }
    }

    private static void execute(ServerPlayer player, Phase phase, LivingEntity victim, long age) {
        if (victim == null) { stop(player, Art.EXECUTION); return; }
        if (age % 6 == 0) VampireArtFx.technique(player, "scent", chest(victim), null, .5, false);
        if (age < 9 || !player.isShiftKeyDown() || !player.hasLineOfSight(victim)
                || player.distanceToSqr(victim) > 2.6 * 2.6 || !facing(player,victim,.65)
                || flat(victim.getLookAngle()).dot(flat(player.position().subtract(victim.position()))) > -.34) return;
        for (LivingEntity other : VampireBloodwebRuntime.foesNear(player, victim.position(), 5, 8))
            if (other != victim && other.distanceToSqr(victim) <= 25) return;
        if (victim.getHealth() > victim.getMaxHealth() * .4f) return;
        stop(player, Art.EXECUTION);
        victim.hurt(player.damageSources().playerAttack(player), Math.min(14, victim.getMaxHealth() * .35f));
        VampireBloodwebRuntime.afterCast(player, Progress.load(player), "ns_no_witnesses", victim, player.position());
        VampireArtFx.technique(player, "scent", chest(victim), null, 1.2, true);
    }

    private static void doubleStep(ServerPlayer player, Phase phase, long age) {
        if (age % 8 != 0) return;
        VampireArtFx.technique(player, "shadow", phase.origin, null, .75, false);
        if (player.distanceToSqr(phase.origin) < 4) return;
        for (LivingEntity e : VampireBloodwebRuntime.foesNear(player, phase.origin, 4, 6)) {
            if (e instanceof Mob mob && mob.getTarget() == player && phase.contacts.add(mob.getUUID())
                    && clearPath(player,mob.getEyePosition(),phase.origin.add(0,.7,0))) {
                mob.setTarget(null);
                mob.getNavigation().moveTo(phase.origin.x,phase.origin.y,phase.origin.z,1.08);
            }
        }
    }

    private static void court(ServerPlayer player, Phase phase, long age) {
        if (player.distanceToSqr(phase.origin) > 7 * 7) { stop(player, Art.COURT); return; }
        if (age % 6 != 0) return;
        double radius = 5 + phase.reach * .5;
        VampireArtFx.technique(player, "court", phase.origin, null, radius, false);
        for (LivingEntity enemy : VampireBloodwebRuntime.foesNear(player,phase.origin,radius,10)) {
            double distance = enemy.distanceToSqr(phase.origin);
            if (distance > radius * radius || !clearPath(player, phase.origin.add(0,1,0), chest(enemy))) continue;
            boolean bar = player.isShiftKeyDown();
            Vec3 delta = enemy.position().subtract(phase.origin);
            if (distance > radius * radius * .44) push(enemy, bar ? delta : delta.scale(-1),
                    .22 + phase.force * .045,.04);
            if (!bar) slow(enemy, 12 + phase.control, 0);
            if(phase.contacts.size()<12&&phase.contacts.add(enemy.getUUID())){
                if(phase.uses("court_of_silence"))enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,30));
                if(phase.uses("edict")&&bar&&enemy instanceof Mob mob&&mob.getTarget()==player)mob.setTarget(null);
                if(phase.uses("tribute_mark"))enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING,70));
            }
        }
    }

    private static void terror(ServerPlayer player, Phase phase, long age) {
        if (age % 5 != 0) return;
        Vec3 aim = flat(player.getLookAngle());
        double reach = 7 + phase.reach;
        VampireArtFx.technique(player, "terror", player.position().add(0,.8,0),
                player.position().add(aim.scale(reach)), 1.3, false);
        for (LivingEntity enemy : VampireBloodwebRuntime.foes(player, reach, 8)) {
            Vec3 delta = enemy.position().subtract(player.position());
            if (aim.dot(flat(delta)) < .7 || delta.lengthSqr() > reach * reach) continue;
            if (phase.contacts.size() >= 8 || !phase.contacts.add(enemy.getUUID())) continue;
            if (enemy instanceof Mob mob) {
                mob.setTarget(null);
                Vec3 flee = mob.position().add(flat(delta).scale(3.5 + phase.control * .4));
                mob.getNavigation().moveTo(flee.x,flee.y,flee.z,1.24);
            }
            push(enemy, delta, .35 + .05 * phase.force,.11);
        }
    }

    private static void breach(ServerPlayer player, Phase phase, long age) {
        if (age % 3 != 0) return;
        double distance = 1 + age * .46;
        Vec3 center = phase.origin.add(phase.forward.scale(distance));
        if (!clearPath(player, phase.origin.add(0,.65,0), center.add(0,.65,0))) {
            stop(player, Art.BREACH);
            VampireArtFx.technique(player, "terror", center, null, .8, true);
            return;
        }
        double width = 1.2 + phase.reach * .18+(phase.uses("falling_wall")?.52:0);
        VampireArtFx.technique(player, "terror", center, center.add(phase.forward.scale(.85)), width, false);
        for (LivingEntity enemy : VampireBloodwebRuntime.foesNear(player,center,width,7)) {
            if (enemy.distanceToSqr(center) > width * width
                    || !clearPath(player, center.add(0,.55,0), chest(enemy))
                    || phase.contacts.size() >= 8 || !phase.contacts.add(enemy.getUUID())) continue;
            push(enemy, phase.forward, .9 + phase.force * .09+(phase.uses("breach")?.36:0),.29);
            slow(enemy, 30 + phase.control * 5, 1);
        }
    }

    private static void omen(ServerPlayer player, Phase phase, LivingEntity victim, long age) {
        if (victim == null) return;
        if (age % 6 == 0) VampireArtFx.technique(player, "omen", victim.position().add(0,.22,0),
                phase.origin.add(0,.22,0), .5, phase.charge == 1 && age % 18 == 0);
        if (phase.charge == 0 && age >= 12 && victim.distanceToSqr(phase.origin) < 6 * 6
                && victim.getDeltaMovement().dot(phase.origin.subtract(victim.position()).normalize()) > .03) {
            phase.charge = 1;
            VampireArtFx.sprite(player,15,victim,20);
            VampireAbilityHudServer.send(player);
            say(player, "The forecast lights up. Step sideways and recast to break it.");
        }
    }

    private VampireManeuvers() {}
}
