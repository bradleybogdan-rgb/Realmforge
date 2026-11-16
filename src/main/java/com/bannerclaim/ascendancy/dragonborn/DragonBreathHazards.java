package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Spill;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

final class DragonBreathHazards {
   static final int DURATION = 200;
   private static final int MAX_PATCHES = 96;
   private final Map<BlockPos, DragonBreathHazards.Patch> patches = new LinkedHashMap<BlockPos, DragonBreathHazards.Patch>();

   void deposit(DragonCompanion dragon, BlockHitResult impact, Vec3 aim, Kind kind, boolean trained, UUID target, long now) {
      if (impact.getDirection() == Direction.UP) {
         this.add(CompanionBreath.surface(impact), kind, target, now);

         for (Spill sample : CompanionBreath.spill(dragon, impact, aim, trained)) {
            BlockPos cell = BlockPos.containing(sample.position());
            if (Math.floorMod(cell.getX() * 17 + cell.getZ() * 31, 5) < 2) {
               this.add(sample.position(), kind, target, now);
            }
         }
      }
   }

   private void add(Vec3 point, Kind kind, UUID target, long now) {
      BlockPos cell = BlockPos.containing(point);
      if (this.patches.containsKey(cell) || this.patches.size() < 96) {
         this.patches
            .put(cell, new DragonBreathHazards.Patch(new Vec3((double)cell.getX() + 0.5, point.y, (double)cell.getZ() + 0.5), kind, target, now + 200L));
      }
   }

   void tick(DragonCompanion dragon, ServerLevel level, long now) {
      if (!this.patches.isEmpty()) {
         this.patches.values().removeIf(patchx -> now >= patchx.expires());
         if (now % 5L == 0L) {
            HashSet<UUID> affected = new HashSet<UUID>();

            for (Entry<BlockPos, DragonBreathHazards.Patch> entry : this.patches.entrySet()) {
               DragonBreathHazards.Patch patch = entry.getValue();
               Vec3 point = patch.point();
               if (level.hasChunkAt(entry.getKey()) && !level.getBlockState(entry.getKey()).isSolidRender(level, entry.getKey())) {
                  SimpleParticleType particle = switch (patch.kind()) {
                     case FIRE -> ParticleTypes.FLAME;
                     case POISON -> ParticleTypes.SPORE_BLOSSOM_AIR;
                     case STORM -> ParticleTypes.ELECTRIC_SPARK;
                  };
                  level.sendParticles(
                     particle, point.x, point.y + 0.12, point.z, DragonStormGroundAudioV19.particleCount(patch.kind()), 0.26, 0.11, 0.26, 0.018
                  );
                  DragonStormGroundAudioV19.onPatch(level, point, patch.kind(), now);
                  if (patch.kind() == Kind.FIRE && now % 5L == 0L) {
                     level.sendParticles(DragonEntities.BREATH_PLUME.get(), point.x, point.y + 0.2, point.z, 0, 0.0, 0.12, 0.0, 0.75);
                     level.sendParticles(ParticleTypes.SMOKE, point.x, point.y + 0.27, point.z, 1, 0.17, 0.08, 0.17, 0.018);
                  }

                  if (now % 10L == 0L) {
                     AABB area = new AABB(point.x - 0.68, point.y - 0.22, point.z - 0.68, point.x + 0.68, point.y + 1.05, point.z + 0.68);

                     for (LivingEntity enemy : level.<LivingEntity>getEntitiesOfClass(LivingEntity.class, area)) {
                        if (eligible(dragon, enemy, level, patch.target())
                           && !affected.contains(enemy.getUUID())
                           && CompanionBreath.trace(dragon, point, enemy.getBoundingBox().getCenter()).getType() == Type.MISS) {
                           affected.add(enemy.getUUID());
                           switch (patch.kind()) {
                              case FIRE:
                                 enemy.igniteForSeconds(2.0F);
                                 break;
                              case POISON:
                                 enemy.addEffect(new MobEffectInstance(MobEffects.POISON, 40), dragon);
                                 break;
                              case STORM:
                                 enemy.hurt(level.damageSources().indirectMagic(dragon, dragon), 2.0F);
                                 enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30), dragon);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean eligible(DragonCompanion dragon, LivingEntity enemy, ServerLevel level, UUID target) {
      return dragon.orders.eligible(dragon, enemy, level)
         || DragonWarOrders.canAttack(dragon, enemy, level)
            && (enemy.getUUID().equals(target) || enemy instanceof Enemy || !KingdomMobAllegiance.kingdom(level.getServer(), enemy).isBlank());
   }

   private static record Patch(Vec3 point, Kind kind, UUID target, long expires) {
   }
}
