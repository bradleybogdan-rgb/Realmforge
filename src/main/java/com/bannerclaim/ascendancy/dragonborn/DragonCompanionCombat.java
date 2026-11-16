package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

final class DragonCompanionCombat {
   static final int EMPOWERMENT = 3;
   private static final int BREATH_CAST_RANGE = 42;
   private static final int BOLT_CAST_RANGE = 72;
   private static final int CLOSE_CAST_RANGE = 26;
   private static final List<DragonCompanionCombat.Power> SUPPORT = List.<DragonCompanionCombat.Power>of(
      DragonCompanionCombat.Power.FRIENDLY_FIRE,
      DragonCompanionCombat.Power.HUNTER,
      DragonCompanionCombat.Power.INSPIRATION,
      DragonCompanionCombat.Power.SOUL_REVELATION,
      DragonCompanionCombat.Power.SEA_EYES,
      DragonCompanionCombat.Power.SUN_BREATH
   );
   private static final List<DragonCompanionCombat.Power> ATTACK = List.<DragonCompanionCombat.Power>of(
      DragonCompanionCombat.Power.FOREST_BREATH,
      DragonCompanionCombat.Power.NETHER_BREATH,
      DragonCompanionCombat.Power.STORM_BREATH,
      DragonCompanionCombat.Power.FURNACE_HEAT,
      DragonCompanionCombat.Power.SPIKE,
      DragonCompanionCombat.Power.FIRE_BALL,
      DragonCompanionCombat.Power.BALL_LIGHTNING
   );
   private static final List<DragonCompanionCombat.Power> SPINS = List.<DragonCompanionCombat.Power>of(
      DragonCompanionCombat.Power.FOREST_SPIN, DragonCompanionCombat.Power.CAVE_SPIN, DragonCompanionCombat.Power.SEA_SPIN
   );
   private final List<DragonCompanionCombat.Bolt> bolts = new ArrayList<DragonCompanionCombat.Bolt>();
   private final EnumMap<DragonCompanionCombat.Power, Long> readyAt = new EnumMap<DragonCompanionCombat.Power, Long>(DragonCompanionCombat.Power.class);
   private DragonCompanionCombat.Cast cast;
   private long breathEnds;
   private Vec3 aim;
   private long nextCast;
   private long nextAirborneBite;
   private final DragonBreathHazards hazards = new DragonBreathHazards();
   private double mana = 6.0;
   private int lastAttack;

   static boolean supported(String id) {
      for (DragonCompanionCombat.Power power : DragonCompanionCombat.Power.values()) {
         if (power != DragonCompanionCombat.Power.BASIC_BREATH && power.id.equals(id)) {
            return true;
         }
      }

      return false;
   }

   static boolean spin(String id) {
      return SPINS.stream().anyMatch(power -> power.id.equals(id));
   }

   void cancel(DragonCompanion dragon) {
      this.cast = null;
      this.breathEnds = 0L;
      this.aim = null;
      dragon.combatAnimation(0);
   }

   boolean casting() {
      return this.cast != null;
   }

   void tick(DragonCompanion dragon, ServerLevel level) {
      long now = level.getGameTime();
      this.hazards.tick(dragon, level, now);
      this.tickBolts(dragon, level, now);
      if (dragon.combatAnimation() == 4 && now >= dragon.orders.boostUntil) {
         dragon.combatAnimation(0);
      }

      this.mana = Math.min((double)(6 + dragon.skillTotal("_magic")), this.mana + 0.035 + 0.005 * (double)dragon.skillTotal("_magic"));
      if (!dragon.isVehicle() && dragon.stage() != 0 && dragon.isAlive()) {
         LivingEntity enemy = dragon.getTarget();
         boolean fighting = enemy != null
            && enemy.isAlive()
            && (dragon.orders.eligible(dragon, enemy, level) || DragonWarOrders.canAttack(dragon, enemy, level));
         if (this.cast != null) {
            if (this.cast.power() != DragonCompanionCombat.Power.BASIC_BREATH && dragon.skill(this.cast.power().id) < this.cast.rank()) {
               this.cancel(dragon);
            } else if (this.breathEnds != 0L) {
               if (now >= this.breathEnds) {
                  this.cancel(dragon);
                  this.nextCast = now + 18L;
               } else {
                  this.channel(dragon, level, now);
               }
            } else if (fighting
               && this.cast.target() == enemy
               && dragon.skill(this.cast.power().id) >= this.cast.rank()
               && dragon.hasLineOfSight(enemy)
               && !(dragon.distanceToSqr(enemy) > (double)square(castRange(this.cast.power())))) {
               if (now >= this.cast.release()) {
                  this.release(dragon, level, now);
               }
            } else {
               this.cancel(dragon);
            }
         } else if (fighting) {
            if (dragon.orders.airborne && now >= this.nextAirborneBite && dragon.isWithinMeleeAttackRange(enemy) && dragon.hasLineOfSight(enemy)) {
               dragon.swing(InteractionHand.MAIN_HAND);
               dragon.doHurtTarget(enemy);
               this.nextAirborneBite = now + 20L;
            }

            if (dragon.getLastHurtMobTimestamp() != this.lastAttack) {
               this.lastAttack = dragon.getLastHurtMobTimestamp();
               int rank = dragon.skill(DragonCompanionCombat.Power.BURN.id);
               if (rank > 0 && dragon.getLastHurtMob() == enemy && this.ready(DragonCompanionCombat.Power.BURN, now)) {
                  enemy.igniteForSeconds((float)(1 + rank));
                  this.readyAt.put(DragonCompanionCombat.Power.BURN, now + (long)DragonCompanionCombat.Power.BURN.cooldown);
               }
            }

            if (now >= this.nextCast && dragon.tickCount % 5 == 0 && dragon.hasLineOfSight(enemy)) {
               double distance = dragon.distanceToSqr(enemy);
               if (!(distance > (double)square(72))) {
                  for (DragonCompanionCombat.Power power : SUPPORT) {
                     if (distance <= (double)square(26) && dragon.skill(power.id) > 0 && this.ready(power, now) && !allies(dragon, level, power).isEmpty()) {
                        this.start(dragon, enemy, power, now, 3);
                        return;
                     }
                  }

                  if (distance >= 49.0 && distance <= 484.0) {
                     for (DragonCompanionCombat.Power spin : SPINS) {
                        if (dragon.skill(spin.id) > 0 && this.ready(spin, now)) {
                           this.spend(spin, now);
                           dragon.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 35, 1));
                           dragon.orders.boostUntil = now + 22L;
                           this.nextCast = dragon.orders.boostUntil;
                           if (dragon.orders.airborne) {
                              dragon.combatAnimation(4);
                           }

                           if (!dragon.orders.airborne) {
                              dragon.getNavigation().moveTo(enemy, 1.65);
                           }

                           level.sendParticles(ParticleTypes.CLOUD, dragon.getX(), dragon.getY() + 0.5, dragon.getZ(), 15, 0.4, 0.2, 0.4, 0.1);
                           dragon.playSound(SoundEvents.PHANTOM_FLAP, 1.0F, 0.85F);
                           return;
                        }
                     }
                  }

                  for (DragonCompanionCombat.Power powerx : ATTACK) {
                     if (distance <= (double)square(castRange(powerx)) && dragon.skill(powerx.id) > 0 && this.ready(powerx, now)) {
                        this.start(dragon, enemy, powerx, now, 1);
                        return;
                     }
                  }

                  if (distance <= (double)square(42) && this.ready(DragonCompanionCombat.Power.BASIC_BREATH, now)) {
                     this.start(dragon, enemy, DragonCompanionCombat.Power.BASIC_BREATH, now, 1);
                  }
               }
            }
         }
      } else {
         if (this.cast != null) {
            this.cancel(dragon);
         }
      }
   }

   private static int castRange(DragonCompanionCombat.Power power) {
      if (breath(power)) {
         return 42;
      } else {
         return SUPPORT.contains(power) ? 26 : 72;
      }
   }

   private static int square(int distance) {
      return distance * distance;
   }

   private boolean ready(DragonCompanionCombat.Power power, long now) {
      return this.mana >= (double)power.cost && now >= this.readyAt.getOrDefault(power, Long.valueOf(0L));
   }

   private void spend(DragonCompanionCombat.Power power, long now) {
      this.mana = this.mana - (double)power.cost;
      this.readyAt.put(power, now + (long)power.cooldown);
      this.nextCast = now + 15L;
   }

   private void start(DragonCompanion dragon, LivingEntity enemy, DragonCompanionCombat.Power power, long now, int animation) {
      this.spend(power, now);
      this.cast = new DragonCompanionCombat.Cast(power, enemy, dragon.skill(power.id), now + (long)power.windup);
      dragon.combatAnimation(animation);
      dragon.playSound(DragonSounds.CALL, 1.8F, 0.77F);
   }

   private void release(DragonCompanion dragon, ServerLevel level, long now) {
      DragonCompanionCombat.Cast shot = this.cast;
      if (SUPPORT.contains(shot.power())) {
         for (LivingEntity ally : allies(dragon, level, shot.power())) {
            buff(level, ally, shot.power(), shot.rank());
         }

         dragon.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 0.85F);
      } else {
         if (breath(shot.power())) {
            this.aim = breathTargetPoint(dragon, shot.target()).subtract(CompanionBreath.mouth(dragon)).normalize();
            this.breathEnds = DragonBreathV5Timing.extendEnd(
               now + (long)(shot.power() == DragonCompanionCombat.Power.BASIC_BREATH ? 32 : 48), dragon, this.aim, breathKind(dragon, this.cast.power())
            );
            dragon.breathAim(this.aim);
            dragon.combatAnimation(breathKind(dragon, shot.power()).animation(shot.power() != DragonCompanionCombat.Power.BASIC_BREATH));
            this.channel(dragon, level, now);
            return;
         }

         this.launch(dragon, shot, now);
      }

      this.cancel(dragon);
      this.nextCast = now + 20L;
   }

   private static List<LivingEntity> allies(DragonCompanion dragon, ServerLevel level, DragonCompanionCombat.Power power) {
      return level.<LivingEntity>getEntitiesOfClass(
         LivingEntity.class,
         dragon.getBoundingBox().inflate(10.0),
         entity -> entity != dragon
               && entity.isAlive()
               && dragon.distanceToSqr(entity) <= 100.0
               && dragon.hasLineOfSight(entity)
               && KingdomMobAllegiance.allied(level.getServer(), dragon, entity)
               && (power != DragonCompanionCombat.Power.SEA_EYES || entity.isInWater())
               && (power != DragonCompanionCombat.Power.SUN_BREATH || entity.getHealth() < entity.getMaxHealth())
               && (power != DragonCompanionCombat.Power.FRIENDLY_FIRE || entity.isOnFire() || entity.isInLava())
      );
   }

   private static void buff(ServerLevel level, LivingEntity ally, DragonCompanionCombat.Power power, int rank) {
      switch (power) {
         case HUNTER:
            effect(ally, "hunter", MobEffects.DAMAGE_BOOST, 240 + 80 * rank, Math.min(1, rank - 1));
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 140, 0));
            break;
         case INSPIRATION:
            ally.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 340 + 80 * rank, Math.min(1, rank - 1)));
            break;
         case FRIENDLY_FIRE:
            ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 420 + 100 * rank));
            break;
         case SOUL_REVELATION:
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 180 + 60 * rank));
            break;
         case SEA_EYES:
            effect(ally, "water_vision", MobEffects.NIGHT_VISION, 300 + 100 * rank, 0);
            ally.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 300 + 100 * rank));
            break;
         case SUN_BREATH:
            ally.heal((float)(2 + rank));
      }

      level.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 0.75, ally.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
   }

   private static boolean breath(DragonCompanionCombat.Power power) {
      return power == DragonCompanionCombat.Power.BASIC_BREATH
         || power == DragonCompanionCombat.Power.FOREST_BREATH
         || power == DragonCompanionCombat.Power.NETHER_BREATH
         || power == DragonCompanionCombat.Power.STORM_BREATH
         || power == DragonCompanionCombat.Power.FURNACE_HEAT;
   }

   private static Kind breathKind(DragonCompanion dragon, DragonCompanionCombat.Power power) {
      return switch (power) {
         case BASIC_BREATH -> {
            String var2 = dragon.survivalSpecies();
            switch (var2) {
               case "dragonsurvival:forest_dragon":
                  yield Kind.POISON;
               case "dragonsurvival:sea_dragon":
                  yield Kind.STORM;
               default:
                  yield Kind.FIRE;
            }
         }
         case FOREST_BREATH -> Kind.POISON;
         default -> Kind.FIRE;
         case STORM_BREATH -> Kind.STORM;
      };
   }

   private void channel(DragonCompanion dragon, ServerLevel level, long now) {
      DragonBreathStormV16.channelSound(dragon, now - this.cast.release(), breathKind(dragon, this.cast.power()));
      Vec3 mouth = CompanionBreath.mouth(dragon);
      LivingEntity target = this.cast.target();
      Vec3 targetPoint = breathTargetPoint(dragon, target);
      if (target.isAlive() && targetPoint.distanceToSqr(mouth) <= 2304.0) {
         Vec3 desired = targetPoint.subtract(mouth).normalize();
         this.aim = this.aim.lerp(desired, 0.23).normalize();
      }

      if (now % 2L == 0L) {
         dragon.breathAim(this.aim);
      }

      if (DragonBreathV5Timing.pulseAge(now - this.cast.release(), dragon, this.aim, breathKind(dragon, this.cast.power())) % 12L == 0L) {
         Kind kind = breathKind(dragon, this.cast.power());
         List<BlockHitResult> impacts = DragonBreathStormV16.impacts(dragon, mouth, this.aim, kind);
         boolean trained = this.cast.power() != DragonCompanionCombat.Power.BASIC_BREATH;

         for (BlockHitResult impact : impacts) {
            this.hazards.deposit(dragon, impact, this.aim, kind, trained, this.cast.target().getUUID(), now);
         }

         List<Vec3> surfaces = impacts.stream().<Vec3>map(CompanionBreath::surface).toList();
         double reach = 51.25;
         AABB area = new AABB(mouth, mouth.add(this.aim.scale(48.0))).inflate(reach * 0.34);

         for (LivingEntity enemy : level.<LivingEntity>getEntitiesOfClass(LivingEntity.class, area, entity -> this.breathTarget(dragon, entity, level))) {
            Vec3 center = enemy.getBoundingBox().getCenter();
            boolean inStream = DragonBreathStormV16.inBeam(center.subtract(mouth), this.aim, kind)
               && CompanionBreath.trace(dragon, mouth, center).getType() == Type.MISS;
            if ((
                  inStream
                     || !surfaces.stream()
                        .noneMatch(
                           point -> point.distanceToSqr(enemy.position().add(0.0, 0.35, 0.0)) <= 10.5625
                                 && CompanionBreath.trace(dragon, point, center).getType() == Type.MISS
                        )
               )
               && enemy.hurt(
                  level.damageSources().indirectMagic(dragon, dragon),
                  DragonBreathStormV16.amplify((1.25F + 0.7F * (float)this.cast.rank()) * 3.0F, kind, now - this.cast.release())
               )
               && this.cast.rank() != 0) {
               switch (kind) {
                  case POISON:
                     effect(enemy, "drain", MobEffects.POISON, 60 + 20 * this.cast.rank(), 0);
                     break;
                  case STORM:
                     effect(enemy, "charged", MobEffects.MOVEMENT_SLOWDOWN, 60 + 20 * this.cast.rank(), 0);
                     break;
                  case FIRE:
                     enemy.igniteForSeconds((float)(2 + this.cast.rank()));
               }
            }
         }

         dragon.playSound(DragonBreathStormV16.pulseSound(kind), 0.16F, kind == Kind.STORM ? 1.7F : 0.8F);
      }
   }

   private static Vec3 breathTargetPoint(DragonCompanion dragon, LivingEntity target) {
      return dragon.distanceToSqr(target) < 9.0 ? target.getBoundingBox().getCenter() : target.getEyePosition();
   }

   private boolean breathTarget(DragonCompanion dragon, LivingEntity entity, ServerLevel level) {
      return dragon.orders.eligible(dragon, entity, level)
         || DragonWarOrders.canAttack(dragon, entity, level)
            && (entity == this.cast.target() || entity instanceof Enemy || !KingdomMobAllegiance.kingdom(level.getServer(), entity).isBlank());
   }

   private void launch(DragonCompanion dragon, DragonCompanionCombat.Cast shot, long now) {
      Vec3 origin = dragon.getEyePosition();
      Vec3 delta = shot.target().getEyePosition().subtract(origin);
      double speed = shot.power() == DragonCompanionCombat.Power.SPIKE ? 2.35 : 1.65;
      Vec3 aim = delta.add(shot.target().getDeltaMovement().scale(Math.min(5.0, delta.length() / speed) * 0.6));
      int count = shot.power() == DragonCompanionCombat.Power.SPIKE ? shot.rank() : 1;

      for (int i = 0; i < count; i++) {
         float spread = ((float)i - (float)(count - 1) * 0.5F) * 0.055F;
         Vec3 velocity = aim.normalize().yRot(spread).scale(speed);
         this.bolts.add(new DragonCompanionCombat.Bolt(shot.power(), shot.target(), shot.rank(), origin, velocity, now + 66L));
      }

      dragon.playSound(shot.power() == DragonCompanionCombat.Power.SPIKE ? SoundEvents.ARROW_SHOOT : DragonSounds.BREATH, 1.0F, 0.85F);
   }

   private void tickBolts(DragonCompanion dragon, ServerLevel level, long now) {
      ListIterator<DragonCompanionCombat.Bolt> iterator = this.bolts.listIterator();

      while (iterator.hasNext()) {
         DragonCompanionCombat.Bolt bolt = iterator.next();
         Vec3 start = bolt.position();
         Vec3 end = start.add(bolt.velocity());
         if (now < bolt.expires() && level.hasChunkAt(BlockPos.containing(end))) {
            BlockHitResult block = level.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, dragon));
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(
               level,
               dragon,
               start,
               block.getLocation(),
               new AABB(start, block.getLocation()).inflate(0.35),
               entity -> entity instanceof LivingEntity && entity.isAlive(),
               0.25F
            );
            Vec3 finish = hit == null ? block.getLocation() : hit.getLocation();

            ParticleOptions particle = switch (bolt.power()) {
               case SPIKE -> ParticleTypes.CRIT;
               case FIRE_BALL -> ParticleTypes.SOUL_FIRE_FLAME;
               default -> ParticleTypes.ELECTRIC_SPARK;
            };

            for (int step = 1; step <= 4; step++) {
               Vec3 point = start.lerp(finish, (double)step / 4.0);
               level.sendParticles(particle, point.x, point.y, point.z, 3, 0.08, 0.08, 0.08, 0.015);
            }

            if (hit != null) {
               LivingEntity enemy = (LivingEntity)hit.getEntity();
               if (dragon.orders.eligible(dragon, enemy, level) || enemy == bolt.target() && DragonWarOrders.canAttack(dragon, enemy, level)) {
                  impact(dragon, level, bolt, enemy);
               }

               iterator.remove();
            } else if (block.getType() != Type.MISS) {
               iterator.remove();
            } else {
               iterator.set(new DragonCompanionCombat.Bolt(bolt.power(), bolt.target(), bolt.rank(), end, bolt.velocity(), bolt.expires()));
            }
         } else {
            iterator.remove();
         }
      }
   }

   private static void impact(DragonCompanion dragon, ServerLevel level, DragonCompanionCombat.Bolt bolt, LivingEntity enemy) {
      if (enemy.hurt(level.damageSources().indirectMagic(dragon, dragon), (3.0F + 1.6F * (float)bolt.rank()) * 3.0F)) {
         if (bolt.power() == DragonCompanionCombat.Power.FIRE_BALL) {
            enemy.igniteForSeconds((float)(3 + bolt.rank()));
         }

         if (bolt.power() == DragonCompanionCombat.Power.BALL_LIGHTNING) {
            effect(enemy, "charged", MobEffects.MOVEMENT_SLOWDOWN, 100, 1);
         }
      }

      if (bolt.power() != DragonCompanionCombat.Power.SPIKE) {
         for (LivingEntity nearby : level.<LivingEntity>getEntitiesOfClass(
            LivingEntity.class,
            enemy.getBoundingBox().inflate(3.0),
            candidate -> candidate != enemy
                  && candidate.distanceToSqr(enemy) <= 9.0
                  && dragon.orders.eligible(dragon, candidate, level)
                  && dragon.hasLineOfSight(candidate)
         )) {
            nearby.hurt(level.damageSources().indirectMagic(dragon, dragon), (float)((1 + bolt.rank()) * 3));
            if (bolt.power() == DragonCompanionCombat.Power.BALL_LIGHTNING) {
               effect(nearby, "charged", MobEffects.MOVEMENT_SLOWDOWN, 60, 0);
            }
         }
      }
   }

   private static void effect(LivingEntity target, String name, Holder<MobEffect> fallback, int duration, int amplifier) {
      ResourceLocation id = ResourceLocation.fromNamespaceAndPath("dragonsurvival", name);
      Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.getHolder(id).<Holder<MobEffect>>map(holder -> (Holder<MobEffect>)holder).orElse(fallback);
      target.addEffect(new MobEffectInstance(effect, duration, amplifier));
   }

   private static record Bolt(DragonCompanionCombat.Power power, LivingEntity target, int rank, Vec3 position, Vec3 velocity, long expires) {
   }

   private static record Cast(DragonCompanionCombat.Power power, LivingEntity target, int rank, long release) {
   }

   private static enum Power {
      BASIC_BREATH(105, 9, 0),
      FOREST_BREATH(100, 18, 2),
      NETHER_BREATH(100, 18, 2),
      STORM_BREATH(100, 18, 2),
      SPIKE(75, 5, 2),
      FIRE_BALL(140, 24, 3),
      BALL_LIGHTNING(200, 24, 3),
      HUNTER(480, 28, 3),
      INSPIRATION(500, 24, 3),
      FRIENDLY_FIRE(500, 24, 3),
      SOUL_REVELATION(500, 24, 3),
      SEA_EYES(420, 12, 2),
      SUN_BREATH(320, 18, 2),
      FURNACE_HEAT(160, 16, 2),
      FOREST_SPIN(100, 0, 1),
      CAVE_SPIN(100, 0, 1),
      SEA_SPIN(100, 0, 1),
      BURN(35, 0, 0);

      final String id = "dragonsurvival:" + this.name().toLowerCase(Locale.ROOT);
      final int cooldown;
      final int windup;
      final int cost;

      private Power(int cooldown, int windup, int cost) {
         this.cooldown = cooldown;
         this.windup = windup;
         this.cost = cost;
      }
   }
}
