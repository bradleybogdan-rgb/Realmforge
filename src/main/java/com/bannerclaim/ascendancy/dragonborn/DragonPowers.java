package com.bannerclaim.ascendancy.dragonborn;

import static com.bannerclaim.ascendancy.dragonborn.Dragonborn.*;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
import com.bannerclaim.KingdomMobAllegiance;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

final class DragonPowers {
    static String cast(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, String key, String archetype) {
        if (key.equals("dragon_shift")) {
            require(now(p) >= a.cooldown[5] || a.form != 0, "Your greater shape is recovering.");
            require(!p.isPassenger() && !p.isFallFlying() && !p.isSwimming() && !p.isSleeping(), "Stand clear and fold your wings before changing shape.");
            if (a.form == 0) {
                int form = 1 + DragonCodex.form(archetype.substring("dragon_".length()));
                require(p.serverLevel().noCollision(p, dimensions(form).makeBoundingBox(p.position())), "Move into open space before taking greater shape.");
                a.form = form;
                a.lift = liftCapacity(form);
            } else a.form = 0;
            a.cooldown[5] = now(p) + 120;
            a.wingInput = false;
            p.refreshDimensions();
            cloud(p, ParticleTypes.WAX_ON, 55, .8, .25);
            cue(p, DragonSounds.BOND, .8f, a.form == 0 ? 1.22f : .83f);
            gesture(p, a, 4, 16);
            return a.form == 0 ? "Your human shape returns." : DragonCodex.FORMS.get(a.form - 1).name() + " takes shape. Hold Jump in the air to ride the wind.";
        }
        if (key.equals("dragon_bloodline")) {
            require(a.form != 0, "Take your greater shape first.");
            return bloodline(p, s, a);
        }
        int chapter = DragonCodex.chapter(key.substring("dragon_".length()));
        int mode = mode(a, s, chapter);
        long time = now(p);
        require(time >= a.cooldown[chapter] || chapter == 3 && mode == 2 && a.impact > 0,
                "Recovering · " + Math.max(1, (a.cooldown[chapter] - time + 19) / 20) + "s.");
        return switch (chapter) {
            case 0 -> keeping(p, s, a, mode);
            case 1 -> breath(p, s, a, mode);
            case 2 -> wings(p, s, a, mode);
            case 3 -> scales(p, s, a, mode);
            default -> claws(p, s, a, mode);
        };
    }

    private static String keeping(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, int mode) {
        DragonCompanion dragon = dragon(p, s);
        require(dragon != null && s.stage > 0, "Tend your reconstructed egg, or return to your dragon.");
        double range = 24 + 8 * s.refinement(0, 0);
        require(dragon.distanceToSqr(p) <= range * range, "Your dragon is out of calling range.");
        boolean apart = dragon.distanceToSqr(p) >= 25;
        if (mode == 1 && s.stage == 3 && dragon.distanceToSqr(p) < 16 && !p.isPassenger()) {
            require(p.startRiding(dragon), "You cannot mount from here.");
        } else if (mode == 3) {
            s.staying = true;
            dragon.getNavigation().stop();
            int radius = 5 + 2 * s.refinement(0, 1);
            if (dragon.distanceToSqr(p) < radius * radius) {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60 + 40 * s.refinement(0, 2), 0, false, false));
                practice(p, s, 0);
            }
        } else {
            s.staying = false;
            if (s.stage == 1 && dragon.hatchlingActionAge() >= 36) dragon.animateHatchling(DragonCompanion.GREET);
            dragon.getNavigation().moveTo(p, mode == 2 ? 1.65 : 1.15);
            if (apart) {
                prove(p, s, a, 0, 2);
                practice(p, s, 0);
            }
        }
        if (mode != 3 && !apart && s.refinement(0, 1) != 0)
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 28 + 24 * s.refinement(0, 2), 0, false, false));
        if (mode != 3 && !apart && s.refinement(0, 2) != 0) dragon.heal(2);
        if (s.refinement(0, 4) != 0 && !apart) dragon.heal(2);
        a.cooldown[0] = now(p) + 140 - 35 * s.refinement(0, 3);
        cue(p, DragonSounds.CALL, .65f, 1.05f);
        return mode == 3 ? "Your dragon settles to shelter you." : "Your dragon hears the call.";
    }

    private static String breath(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, int mode) {
        Vec3 aim = p.getLookAngle();
        Vec3 mouth = p.getEyePosition().add(aim.scale(.6));
        boolean charged = now(p) - a.chargedAt >= 110 - 30 * s.refinement(1, 5);
        double length = (mode == 1 ? 10 : 6) + 2 * s.refinement(1, 0);
        double width = (mode == 1 ? .92 : mode == 2 ? .52 : .7) - .10 * s.refinement(1, 1);
        List<LivingEntity> hits = targets(p, length).stream().filter(e ->
                e.getEyePosition().subtract(mouth).normalize().dot(aim) > width).toList();
        float strength = (mode == 1 && charged ? 8 : 4) + s.refinement(1, 4);
        for (LivingEntity enemy : hits) {
            if (mode == 2) {
                enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 65 + 20 * s.refinement(1, 2), 1 + s.refinement(1, 4)));
                enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 36, 0));
                if (enemy instanceof Mob mob) mob.setTarget(null);
            } else if (mode == 3) {
                Vec3 pull = p.position().subtract(enemy.position()).normalize();
                double force = .85 + .24 * s.refinement(1, 4);
                enemy.push(pull.x * force, .17 + .10 * s.refinement(1, 2), pull.z * force);
            } else {
                enemy.hurt(p.damageSources().playerAttack(p), strength);
                enemy.igniteForSeconds(2 + s.refinement(1, 2));
            }
        }
        if (mode == 3) {
            for (var item : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(length))) {
                if (item.position().subtract(mouth).normalize().dot(aim) > width && p.hasLineOfSight(item)) {
                    Vec3 pull = p.position().subtract(item.position()).normalize().scale(.75);
                    item.setDeltaMovement(pull.add(0, .14, 0));
                }
            }
        }
        if (mode == 1 && charged && !hits.isEmpty() || mode == 2 && nearWater(p.serverLevel(), p.blockPosition())
                || mode == 3 && hits.size() >= 2) prove(p, s, a, 1, mode);
        if (!hits.isEmpty()) practice(p, s, 1);
        a.chargedAt = now(p);
        a.cooldown[1] = now(p) + 90 - 18 * s.refinement(1, 3) - (mode == 1 ? 0 : 12 * s.refinement(1, 5));
        ParticleOptions particles = mode == 2 ? ParticleTypes.CLOUD : mode == 3 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SMALL_FLAME;
        for (int i = 1; i <= 10; i++) {
            Vec3 point = mouth.add(aim.scale(length * i / 10));
            if (p.serverLevel().getBlockState(BlockPos.containing(point)).isSolidRender(p.level(), BlockPos.containing(point))) break;
            double spread = .08 + i * (1 - width) * .22;
            p.serverLevel().sendParticles(particles, point.x, point.y, point.z, 5, spread, spread, spread, .06);
        }
        cue(p, mode == 2 ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.BLAZE_SHOOT, .78f, mode == 3 ? .59f : .91f);
        cue(p, DragonSounds.BREATH, .8f, mode == 3 ? .73f : mode == 2 ? 1.22f : .95f);
        gesture(p, a, 2, 13);
        return switch (mode) { case 1 -> charged ? "The bellows discharge at full pressure." : "The bellows vent early.";
            case 2 -> "A cloud of steam spills forward."; case 3 -> "The backdraft pulls inward."; default -> "Furnace Breath."; };
    }

    private static String wings(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, int mode) {
        require(!p.isPassenger() && !p.isInWater() && !p.isFallFlying(), "Wingbeat needs clear air.");
        boolean falling = p.getDeltaMovement().y < -.19 || p.fallDistance > 2;
        boolean grounded = p.onGround();
        if (mode == 2) require(grounded, "Set both feet on the ground to vault.");
        if (mode == 3) require(!grounded, "Crosswind starts in the air.");
        Vec3 look = p.getLookAngle();
        double span = .5 + s.refinement(2, 1) * .14 + s.refinement(2, 4) * .08 + (a.form == 2 ? .22 : 0);
        Vec3 push = mode == 3 ? new Vec3(-look.z, 0, look.x).normalize().scale(.95 + s.refinement(2, 4) * .25)
                : new Vec3(look.x, 0, look.z).normalize().scale(span);
        double rise = (mode == 2 ? .78 : grounded ? .40 : .16) + s.refinement(2, 2) * (mode == 2 ? .13 : .08);
        motion(p, push.add(0, rise, 0));
        a.glideMode = mode;
        a.glideOpenTicks = 0;
        a.glideEnd = now(p) + (mode == 1 ? 65 : mode == 2 ? 16 : 28) + 14 * s.refinement(2, 0);
        a.cooldown[2] = now(p) + 140 - 24 * s.refinement(2, 3);
        if (mode == 1 && falling || mode == 2 && p.getY() >= 95 || mode == 3 && !falling) prove(p, s, a, 2, mode);
        if (falling || !grounded || mode == 2) practice(p, s, 2);
        cue(p, DragonSounds.WING, .87f, mode == 3 ? 1.3f : 1.0f);
        cloud(p, ParticleTypes.CLOUD, 22, .55, .07);
        gesture(p, a, 1, 42);
        return mode == 3 ? "Crosswind. Turn the shoulder to choose the line." : "Wings open.";
    }

    private static String scales(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, int mode) {
        if (mode == 2 && a.impact > 0) {
            float force = a.impact;
            a.impact = 0;
            a.guardEnd = 0;
            for (LivingEntity enemy : targets(p, 3.3 + s.refinement(3, 4))) {
                Vec3 away = enemy.position().subtract(p.position()).normalize();
                enemy.push(away.x * .6, .3, away.z * .6);
                enemy.hurt(p.damageSources().playerAttack(p), Math.min(8, force));
            }
            prove(p, s, a, 3, 2);
            practice(p, s, 3);
            cloud(p, ParticleTypes.CRIT, 40, 1.45, .22);
            cue(p, SoundEvents.IRON_GOLEM_DAMAGE, .7f, .68f);
            return "Stored force released.";
        }
        if (mode == 3 && p.isOnFire()) {
            p.clearFire();
            prove(p, s, a, 3, 3);
            practice(p, s, 3);
            cloud(p, ParticleTypes.SMOKE, 25, .6, .15);
        }
        a.guardEnd = now(p) + 58 + 20 * s.refinement(3, 2);
        a.cooldown[3] = now(p) + 180 - 27 * s.refinement(3, 3);
        cue(p, DragonSounds.SCALES, .83f, .93f);
        cloud(p, ParticleTypes.WAX_ON, 20, .6, .08);
        gesture(p, a, 3, 40);
        return mode == 2 ? "Laminate raised. Cast again after absorbing a hit." : "Scales lock.";
    }

    static float guard(ServerPlayer p, Dragonborn.Activity a, Entity source, float damage) {
        if (a.guardEnd <= now(p) || damage <= 0) return damage;
        DragonResearch s = DragonResearch.load(p);
        int mode = mode(a, s, 3);
        boolean frontal = source != null && source.position().subtract(p.position()).normalize().dot(p.getLookAngle()) > .28;
        float blocked = mode == 1 && frontal ? .65f : mode == 3 ? .52f : .32f;
        blocked += s.refinement(3, 0) * .06f + s.refinement(3, 1) * .04f;
        if (mode != 2) {
            blocked += .06f * s.refinement(3, 5);
            if (s.refinement(3, 4) != 0 && source instanceof LivingEntity target && target instanceof Enemy)
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 28, 0));
        }
        if (mode == 1) prove(p, s, a, 3, 1);
        if (mode == 2) a.impact = Math.min(12, a.impact + damage * (blocked + .15f * s.refinement(3, 5)));
        if (mode == 3) a.guardEnd = 0;
        if (source != null) practice(p, s, 3);
        s.save(p);
        cue(p, SoundEvents.SHIELD_BLOCK, .55f, .95f);
        cloud(p, ParticleTypes.CRIT, 14, .55, .15);
        return damage * (1 - blocked);
    }

    private static String claws(ServerPlayer p, DragonResearch s, Dragonborn.Activity a, int mode) {
        Vec3 look = p.getLookAngle();
        double reach = 3.5 + s.refinement(4, 1) * 1.25;
        LivingEntity enemy = targets(p, reach).stream()
                .filter(e -> e.getEyePosition().subtract(p.getEyePosition()).normalize().dot(look) > .72)
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        var hit = p.pick(3.2 + s.refinement(4, 0) * .8, 0, false);
        boolean face = hit instanceof net.minecraft.world.phys.BlockHitResult block
                && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && block.getDirection().getAxis().isHorizontal();
        if (mode == 3) {
            require(p.onGround() && !p.isPassenger(), "Rake begins on solid ground.");
            a.rush = new Vec3(look.x, 0, look.z).normalize().scale(.7 + .15 * s.refinement(4, 0));
            a.rushEnd = now(p) + 9 + 4 * s.refinement(4, 2);
            a.raked.clear();
        } else if (face && (mode != 2 || enemy == null)) {
            require(!p.isPassenger(), "Dismount before taking a hold.");
            motion(p, new Vec3(look.x * .13, mode == 1 ? .48 : .33, look.z * .13));
            a.gripEnd = now(p) + 14 + 10 * s.refinement(4, 2);
            prove(p, s, a, 4, 1);
            practice(p, s, 4);
        } else {
            require(enemy != null, "Aim at a climbable face or a hostile creature.");
            if (mode == 2) {
                if (enemy.getDeltaMovement().horizontalDistance() > .015) prove(p, s, a, 4, 2);
                Vec3 pull = p.position().subtract(enemy.position()).normalize();
                enemy.push(pull.x * .8, .17, pull.z * .8);
                enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 36, 0));
            }
            enemy.hurt(p.damageSources().playerAttack(p), 4 + s.refinement(4, 4) * 2);
            practice(p, s, 4);
        }
        a.cooldown[4] = now(p) + 84 - 16 * s.refinement(4, 3) - 10 * s.refinement(4, 5);
        cue(p, DragonSounds.CLAW, .76f, mode == 3 ? 1.18f : 1.03f);
        gesture(p, a, 5, 15);
        return mode == 3 ? "Raking rush." : face ? "Talons catch." : "Clawgrip finds its mark.";
    }

    private static String bloodline(ServerPlayer p, DragonResearch s, Dragonborn.Activity a) {
        long now = now(p);
        require(now >= a.cooldown[6], "Your bloodline gift is recovering.");
        switch (a.form) {
            case 1 -> {
                require(p.onGround(), "Stand on solid ground to sound the stone.");
                var level = p.serverLevel();
                for (int x = -6; x <= 6; x += 2) for (int z = -6; z <= 6; z += 2) {
                    BlockPos at = p.blockPosition().offset(x, -2, z);
                    if (level.hasChunkAt(at) && (level.getBlockState(at).isAir() || level.getBlockState(at.below()).isAir()))
                        level.sendParticles(p, ParticleTypes.GLOW, false, at.getX() + .5, p.getY() + .1, at.getZ() + .5, 8, .16, .16, .16, .02);
                }
                for (LivingEntity enemy : targets(p, 7)) if (enemy.onGround()) {
                    enemy.hurt(p.damageSources().playerAttack(p), 7);
                    enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 66, 2));
                }
                cue(p, SoundEvents.GENERIC_EXPLODE.value(), .72f, .56f);
            }
            case 2 -> {
                require(!p.onGround() && !p.isPassenger() && p.getDeltaMovement().y < -.1, "Build downward speed for a pressure dive.");
                Vec3 look = p.getLookAngle();
                a.rush = new Vec3(look.x, -.8, look.z).scale(1.08);
                a.rushEnd = now + 24;
                a.raked.clear();
                a.glideEnd = 0;
                cue(p, SoundEvents.ENDER_DRAGON_FLAP, 1, 1.65f);
            }
            case 3 -> {
                require(p.onGround() && around(p.serverLevel(), p.blockPosition(), 5,
                        q -> p.serverLevel().getBlockState(q).is(BlockTags.LEAVES)), "Root shelter needs a living canopy.");
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                p.heal(6);
                for (LivingEntity ally : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6),
                        e -> e != p && (p.isAlliedTo(e) || e instanceof TamableAnimal t && t.isOwnedBy(p)
                                || e instanceof DragonCompanion d && d.belongsTo(p.getUUID())
                                || e instanceof ServerPlayer allyPlayer && DiplomacyManager.allied(p.getServer(), p.getUUID(), allyPlayer.getUUID()))))
                    ally.heal(7);
                cloud(p, ParticleTypes.HAPPY_VILLAGER, 58, 2.2, .13);
                cue(p, SoundEvents.AZALEA_LEAVES_PLACE, .9f, .58f);
            }
            case 4 -> {
                ItemStack raw = p.getMainHandItem();
                ItemStack ingot = raw.is(Items.RAW_IRON) ? new ItemStack(Items.IRON_INGOT)
                        : raw.is(Items.RAW_COPPER) ? new ItemStack(Items.COPPER_INGOT)
                        : raw.is(Items.RAW_GOLD) ? new ItemStack(Items.GOLD_INGOT) : ItemStack.EMPTY;
                require(!ingot.isEmpty(), "Hold raw iron, raw copper, or raw gold.");
                raw.shrink(1);
                if (!p.addItem(ingot)) p.drop(ingot, false);
                for (LivingEntity enemy : targets(p, 3)) enemy.igniteForSeconds(3);
                cloud(p, ParticleTypes.LAVA, 30, .7, .2);
                cue(p, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, 1, .61f);
            }
            case 5 -> {
                if (a.fold == null || now >= a.foldEnd) {
                    require(p.onGround(), "Set a fold point on stable ground.");
                    a.fold = p.position();
                    a.foldEnd = now + 400;
                    cloud(p, ParticleTypes.PORTAL, 60, .6, .17);
                    cue(p, SoundEvents.AMETHYST_BLOCK_RESONATE, .6f, .61f);
                    return "Fold point held for twenty seconds. Cast again within 24 blocks.";
                }
                Vec3 point = a.fold;
                Vec3 offset = point.subtract(p.position());
                require(offset.lengthSqr() <= 24 * 24 && p.serverLevel().hasChunkAt(BlockPos.containing(point))
                        && p.serverLevel().noCollision(p, p.getBoundingBox().move(offset)), "The fold point is blocked or out of reach.");
                cloud(p, ParticleTypes.PORTAL, 40, .6, .14);
                p.teleportTo(point.x, point.y, point.z);
                a.fold = null;
                cue(p, SoundEvents.ENDERMAN_TELEPORT, .9f, .66f);
            }
            default -> throw new IllegalArgumentException("Take your greater shape first.");
        }
        a.cooldown[6] = now + 200;
        gesture(p, a, 2, 20);
        return DragonCodex.FORMS.get(a.form - 1).power() + ".";
    }

    static void tick(ServerPlayer p, Dragonborn.Activity a, long time) {
        if (!p.isAlive() || p.isSpectator()) return;
        if (a.gesture != 0 && a.gestureEnd <= time) {
            a.gesture = 0;
            visual(p, a.form, 0);
        } else if (a.form != 0 && p.tickCount % 20 == 0) visual(p, a.form, a.gesture);
        if (a.glideEnd > time && !p.isPassenger() && !p.isFallFlying()) {
            var velocity = p.getDeltaMovement();
            if (a.glideMode == 1) {
                a.glideOpenTicks = Math.min(8, a.glideOpenTicks + 1);
                if (velocity.y < -.14) {
                    var look = p.getLookAngle();
                    var result = DragonWingPhysics.advanceDeployed(
                            true, !p.isShiftKeyDown(), false, a.glideOpenTicks,
                            velocity.x, velocity.y, velocity.z, look.x, look.y, look.z);
                    var controlled = result.motion();
                    motion(p, new Vec3(controlled.x(), controlled.y(), controlled.z()));
                    if (result.stabilized()) p.fallDistance = 0;
                }
            } else if (velocity.y < -.14) {
                double limit = -.16;
                var look = p.getLookAngle();
                double control = .019;
                motion(p, new Vec3(velocity.x * .92 + look.x * control, limit, velocity.z * .92 + look.z * control));
                p.fallDistance = 0;
            }
            if (p.isShiftKeyDown() && DragonResearch.load(p).refinement(2, 5) == 1) {
                a.glideEnd = 0;
                a.glideOpenTicks = 0;
            }
        }
        if (a.form != 0) {
            if (p.onGround()) a.lift = Math.min(liftCapacity(a.form), a.lift + 4);
            else if (a.lift > 0 && a.wingInput && a.wingInputAt + 7 > time && !p.isInWater() && !p.isFallFlying()
                    && !p.isPassenger() && a.rushEnd <= time && a.gripEnd <= time) {
                a.lift--;
                Vec3 velocity = p.getDeltaMovement(), look = p.getLookAngle();
                double speed = a.form == 2 ? .93 : .67;
                Vec3 horizontal = new Vec3(velocity.x * .91 + look.x * .088, 0, velocity.z * .91 + look.z * .088);
                if (horizontal.lengthSqr() > speed * speed) horizontal = horizontal.normalize().scale(speed);
                double sink = a.form == 2 ? -.075 : -.14;
                motion(p, horizontal.add(0, Math.max(velocity.y, sink), 0));
                p.fallDistance = 0;
                if (p.tickCount % 10 == 0) tell(p, "Wind reserve · " + a.lift * 100 / liftCapacity(a.form) + "%");
            }
        }
        if (a.gripEnd > time && p.horizontalCollision) {
            motion(p, new Vec3(0, Math.max(.035, p.getDeltaMovement().y), 0));
            p.fallDistance = 0;
        }
        if (a.rushEnd > time && a.rush != null) {
            if (p.horizontalCollision) a.rushEnd = 0;
            else motion(p, a.rush);
            if (a.rush.y < 0) p.fallDistance = 0;
            DragonResearch s = DragonResearch.load(p);
            for (LivingEntity enemy : targets(p, 2.1)) if (a.raked.add(enemy.getId())) {
                enemy.hurt(p.damageSources().playerAttack(p), a.rush.y < 0 ? 9 : 5 + 2 * s.refinement(4, 4));
                if (a.rush.y >= 0) {
                    if (a.raked.size() == 2) prove(p, s, a, 4, 3);
                    practice(p, s, 4);
                    s.save(p);
                }
            }
            if (a.rush.y < 0 && p.onGround()) {
                a.rushEnd = 0;
                cloud(p, ParticleTypes.POOF, 44, 1.8, .22);
                cue(p, SoundEvents.GENERIC_EXPLODE.value(), .62f, 1.5f);
            }
        }
    }

    private static List<LivingEntity> targets(ServerPlayer p, double radius) {
        String ownKingdom = KingdomMobAllegiance.kingdom(p.getServer(), p);
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e.isAlive() && e.distanceToSqr(p) < radius * radius && p.hasLineOfSight(e) && hostile(p, e, ownKingdom));
    }

    private static boolean hostile(ServerPlayer p, LivingEntity target, String ownKingdom) {
        if (!(target instanceof Mob) || p.isAlliedTo(target) || target instanceof DragonCompanion
                || target instanceof TamableAnimal animal && animal.isTame()) return false;
        String targetKingdom = KingdomMobAllegiance.kingdom(p.getServer(), target);
        if (targetKingdom.isEmpty()) return target instanceof Enemy;
        return !ownKingdom.isEmpty() && "HOSTILE".equals(DiplomacyManager.kingdomStatus(p.getServer(), ownKingdom, targetKingdom));
    }

    private static void motion(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    private static void cloud(ServerPlayer p, ParticleOptions options, int count, double spread, double speed) {
        p.serverLevel().sendParticles(options, p.getX(), p.getY() + .75, p.getZ(), count, spread, spread * .55, spread, speed);
    }

    private static void gesture(ServerPlayer p, Dragonborn.Activity a, int gesture, int ticks) {
        a.gesture = gesture;
        a.gestureEnd = now(p) + ticks;
        visual(p, a.form, gesture);
    }

    static net.minecraft.world.entity.EntityDimensions dimensions(int form) {
        float width = switch (form) { case 1 -> 1.63f; case 4 -> 1.45f; case 2, 5 -> 1.17f; default -> 1.32f; };
        return net.minecraft.world.entity.EntityDimensions.scalable(width, 1.95f).withEyeHeight(1.57f);
    }

    private static int liftCapacity(int form) { return form == 2 ? 156 : 76; }

    static void visual(ServerPlayer p, int form, int gesture) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new DragonPackets.Visual(p.getId(), form, gesture));
    }

    private DragonPowers() {}
}
