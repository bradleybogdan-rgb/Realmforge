package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.RegimentRouteMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

final class DragonWarOrders {
   String mode = "follow";
   String hunt = "off";
   BlockPos anchor;
   boolean airborne;
   long boostUntil;
   private final ArrayList<BlockPos> route = new ArrayList<BlockPos>();
   private int routeIndex;
   private boolean looping;
   private UUID orderedTarget;
   private BlockPos patrolReturn;
   private static final int HUNT_RANGE = 72;
   private static final int HUNT_LEASH = 126;
   private static final double COMBAT_ORBIT_RADIUS = 26.0;
   private static final double COMBAT_ALTITUDE = 18.0;
   private static final double PATROL_ALTITUDE = 14.0;
   private static final double RETREAT_RADIUS = 20.0;

   void command(DragonCompanion dragon, String action, BlockPos point, String selected) {
      dragon.combat.cancel(dragon);
      this.boostUntil = 0L;
      this.route.clear();
      this.looping = false;
      this.orderedTarget = null;
      this.patrolReturn = null;
      switch (action) {
         case "fly":
            this.airborne = true;
            this.mode = "hold";
            this.anchor = point;
            this.hunt = "enemies";
            break;
         case "land":
            this.airborne = false;
            this.mode = "hold";
            this.hunt = "off";
            this.anchor = null;
            break;
         case "follow":
            this.mode = "follow";
            this.airborne = false;
            this.hunt = "off";
            this.anchor = null;
            break;
         case "hold":
            this.mode = "hold";
            this.hunt = "off";
            this.anchor = point;
            break;
         case "move":
         case "attack_move":
            this.mode = action;
            this.anchor = point;
            this.hunt = action.equals("attack_move") ? "enemies" : "off";
            this.route.add(dragon.blockPosition());
            this.route.add(point);
            this.routeIndex = 1;
            break;
         case "hunt":
            this.mode = "hold";
            this.airborne = true;
            this.hunt = selected;
            this.anchor = point;
      }

      dragon.setTarget(null);
      dragon.getNavigation().stop();
      dragon.setNoGravity(this.airborne);
      if (!this.airborne) {
         dragon.setDeltaMovement(Vec3.ZERO);
      }
   }

   boolean queueWaypoint(DragonCompanion dragon, BlockPos point) {
      if (this.route.isEmpty()) {
         this.command(dragon, "move", point, "off");
         return true;
      } else if (this.route.size() >= 32) {
         return false;
      } else {
         this.route.add(point);
         this.looping = false;
         if (this.mode.equals("hold")) {
            this.arrive(dragon);
         }

         return true;
      }
   }

   boolean closeRoute(DragonCompanion dragon, BlockPos point) {
      if (this.route.isEmpty()) {
         return false;
      } else {
         BlockPos origin = this.route.getFirst();
         if (!RegimentRouteMath.isLoopClosure(origin.getX(), origin.getZ(), point.getX(), point.getZ(), this.route.size())) {
            return false;
         } else {
            this.looping = true;
            if (this.mode.equals("hold")) {
               this.arrive(dragon);
            }

            return true;
         }
      }
   }

   private void arrive(DragonCompanion dragon) {
      int next = RegimentRouteMath.next(this.routeIndex, this.route.size(), this.looping);
      if (next >= 0) {
         this.routeIndex = next;
         this.anchor = this.route.get(next);
         if (this.mode.equals("hold")) {
            this.mode = this.hunt.equals("enemies") ? "attack_move" : "move";
         }
      } else if (this.patrolReturn != null && !this.patrolReturn.equals(this.anchor)) {
         BlockPos returnPoint = this.patrolReturn;
         this.patrolReturn = this.anchor;
         this.anchor = returnPoint;
      } else {
         this.mode = "hold";
         this.orderedTarget = null;
      }

      dragon.getNavigation().stop();
   }

   private boolean rf$oldTick(DragonCompanion dragon, ServerLevel level) {
      if (this.mode.equals("follow")) {
         return false;
      } else {
         if (this.anchor == null) {
            this.anchor = dragon.blockPosition();
         }

         LivingEntity var10000;
         label199: {
            if (level.getEntity(this.orderedTarget == null ? dragon.getUUID() : this.orderedTarget) instanceof LivingEntity living
               && living != dragon
               && living.isAlive()
               && dragon.distanceToSqr(living) < 65536.0) {
               var10000 = living;
               break label199;
            }

            var10000 = null;
         }

         LivingEntity ordered = var10000;
         if ((!this.mode.equals("attack") || ordered != null && canAttack(dragon, ordered, level)) && (!this.mode.equals("escort") || ordered != null)) {
            if (this.mode.equals("escort") || this.mode.equals("attack")) {
               this.anchor = ordered.blockPosition();
            }

            Vec3 center = Vec3.atCenterOf(this.anchor);
            if (dragon.tickCount % 10 == 0) {
               LivingEntity currentTarget = dragon.getTarget();
               LivingEntity target = this.mode.equals("attack")
                  ? ordered
                  : (
                     this.hunt.equals("off")
                        ? null
                        : (
                           dragon.combat.casting()
                                 && currentTarget != null
                                 && this.eligible(dragon, currentTarget, level)
                                 && currentTarget.distanceToSqr(center) < 16384.0
                              ? currentTarget
                              : level.<LivingEntity>getEntitiesOfClass(
                                    LivingEntity.class,
                                    dragon.getBoundingBox().inflate(128.0),
                                    e -> dragon.distanceToSqr(e) <= 16384.0 && e.distanceToSqr(center) < 16384.0 && this.eligible(dragon, e, level)
                                 )
                                 .stream()
                                 .min(Comparator.comparingDouble(dragon::distanceToSqr))
                                 .orElse(null)
                        )
                  );
               dragon.setTarget(target);
            }

            LivingEntity target = dragon.getTarget();
            if (target != null && target != ordered && (!this.eligible(dragon, target, level) || target.distanceToSqr(center) >= 16384.0)) {
               dragon.setTarget(null);
               target = null;
            }

            boolean moving = this.mode.equals("move") || this.mode.equals("patrol") || this.mode.equals("attack_move");
            if (!this.airborne) {
               if (target == null && (moving || this.mode.equals("escort")) && dragon.tickCount % 10 == 0) {
                  if (center.distanceToSqr(dragon.position()) < (double)(this.mode.equals("escort") ? 9 : 4)) {
                     if (moving) {
                        this.arrive(dragon);
                     } else {
                        dragon.getNavigation().stop();
                     }
                  } else {
                     dragon.getNavigation().moveTo(center.x, (double)this.anchor.getY(), center.z, 1.0);
                  }
               }

               return true;
            } else {
               double angle = (double)dragon.tickCount * 0.043;
               Vec3 destination;
               if (target != null) {
                  destination = combatWaypoint(dragon, target);
               } else if (moving) {
                  destination = center.add(0.0, 14.0, 0.0);
               } else {
                  destination = center.add(Math.cos(angle) * 9.0, 14.0, Math.sin(angle) * 9.0);
               }

               if (moving && target == null && dragon.position().subtract(destination).horizontalDistanceSqr() < 4.0) {
                  this.arrive(dragon);
               }

               BlockPos column = BlockPos.containing(destination);
               if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) {
                  destination = dragon.position();
               }

               BlockPos current = dragon.blockPosition();
               int ceiling = Math.max(
                  level.getHeight(Types.MOTION_BLOCKING, current.getX(), current.getZ()),
                  level.getHeight(Types.MOTION_BLOCKING, BlockPos.containing(destination).getX(), BlockPos.containing(destination).getZ())
               );
               Vec3 horizontalOffset = new Vec3(destination.x - dragon.getX(), 0.0, destination.z - dragon.getZ());
               BlockPos ahead = BlockPos.containing(dragon.position().add(horizontalOffset.normalize().scale(Math.min(8.0, horizontalOffset.length()))));
               if (level.hasChunkAt(ahead)) {
                  ceiling = Math.max(ceiling, level.getHeight(Types.MOTION_BLOCKING, ahead.getX(), ahead.getZ()));
               }

               double altitude = Math.clamp(
                  Math.max(destination.y, (double)(ceiling + 8)), (double)(level.getMinBuildHeight() + 6), (double)(level.getMaxBuildHeight() - 3)
               );
               double speed = level.getGameTime() < this.boostUntil && target != null ? 0.8 : 0.54;
               Vec3 horizontalVelocity = horizontalOffset.normalize().scale(Math.min(horizontalOffset.length() * 0.105, speed));
               double climb = Math.clamp((altitude - dragon.getY()) * 0.14, -0.3, 0.46);
               Vec3 velocity = new Vec3(horizontalVelocity.x, climb, horizontalVelocity.z);
               boolean retreating = target != null && dragon.position().subtract(target.position()).horizontalDistanceSqr() < 400.0;
               if (dragon.combat.casting() && !retreating) {
                  velocity = velocity.multiply(0.58, 1.0, 0.58);
               }

               if (dragon.horizontalCollision) {
                  velocity = new Vec3(0.0, 0.46, 0.0);
               }

               dragon.setDeltaMovement(dragon.getDeltaMovement().lerp(velocity, 0.26));
               Vec3 facing = dragon.combat.casting() && target != null ? target.position().subtract(dragon.position()) : velocity;
               if (facing.horizontalDistanceSqr() > 0.002) {
                  float yaw = (float)(Math.atan2(-facing.x, facing.z) * 180.0 / Math.PI);
                  dragon.setYRot(Mth.approachDegrees(dragon.getYRot(), yaw, dragon.combat.casting() ? 8.0F : 14.0F));
                  dragon.setYBodyRot(dragon.getYRot());
                  dragon.setYHeadRot(dragon.getYRot());
               }

               return true;
            }
         } else {
            dragon.setTarget(null);
            this.arrive(dragon);
            return true;
         }
      }
   }

   private static Vec3 combatWaypoint(DragonCompanion dragon, LivingEntity target) {
      Vec3 radial = new Vec3(dragon.getX() - target.getX(), 0.0, dragon.getZ() - target.getZ());
      double distance = radial.length();
      Vec3 outward = distance < 0.01 ? Vec3.directionFromRotation(0.0F, dragon.getYRot()).reverse() : radial.scale(1.0 / distance);
      double lead = Math.clamp((distance - 20.0) / 6.0, 0.0, 1.0) * 0.32;
      return target.position().add(outward.yRot((float)lead).scale(26.0)).add(0.0, 18.0, 0.0);
   }

   static boolean canAttack(DragonCompanion dragon, LivingEntity target, ServerLevel level) {
      return DragonGameplayV21.targetAllowed(dragon, target, level);
   }

   boolean eligible(DragonCompanion dragon, LivingEntity target, ServerLevel level) {
      return DragonGameplayV21.targetAllowed(dragon, target, level);
   }

   void travel(DragonCompanion dragon) {
      dragon.move(MoverType.SELF, dragon.getDeltaMovement());
   }

   CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      tag.putString("Mode", this.mode);
      tag.putString("Hunt", this.hunt);
      tag.putBoolean("Flying", this.airborne);
      if (this.anchor != null) {
         tag.putLong("Anchor", this.anchor.asLong());
      }

      if (this.orderedTarget != null) {
         tag.putUUID("Target", this.orderedTarget);
      }

      if (this.patrolReturn != null) {
         tag.putLong("PatrolReturn", this.patrolReturn.asLong());
      }

      if (!this.route.isEmpty()) {
         tag.putLongArray("Route", this.route.stream().mapToLong(BlockPos::asLong).toArray());
         tag.putInt("RouteIndex", this.routeIndex);
         tag.putBoolean("RouteLoop", this.looping);
      }

      return tag;
   }

   void load(CompoundTag tag) {
      if (!tag.isEmpty()) {
         this.mode = tag.getString("Mode");
         this.hunt = tag.getString("Hunt");
         this.airborne = tag.getBoolean("Flying");
         if (tag.contains("Anchor")) {
            this.anchor = BlockPos.of(tag.getLong("Anchor"));
         }

         if (tag.hasUUID("Target")) {
            this.orderedTarget = tag.getUUID("Target");
         }

         if (tag.contains("PatrolReturn")) {
            this.patrolReturn = BlockPos.of(tag.getLong("PatrolReturn"));
         }

         this.route.clear();
         Arrays.stream(tag.getLongArray("Route")).limit(32L).<BlockPos>mapToObj(BlockPos::of).forEach(this.route::add);
         this.routeIndex = Math.clamp((long)tag.getInt("RouteIndex"), 0, Math.max(0, this.route.size() - 1));
         this.looping = tag.getBoolean("RouteLoop");
      }
   }

   boolean tick(DragonCompanion var1, ServerLevel var2) {
      return DragonGameplayV21.specialTick(this, var1, var2) ? true : this.rf$oldTick(var1, var2);
   }
}
