package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class DragonCompanion extends PathfinderMob implements OwnableEntity {
   static final int HATCH = 1;
   static final int FEED = 2;
   static final int GREET = 3;
   private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.<Integer>defineId(DragonCompanion.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> HATCHLING_SIGNAL = SynchedEntityData.<Integer>defineId(DragonCompanion.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> HATCHLING_REST = SynchedEntityData.<Boolean>defineId(DragonCompanion.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<String> SPECIES = SynchedEntityData.<String>defineId(DragonCompanion.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<String> BODY = SynchedEntityData.<String>defineId(DragonCompanion.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<Float> GROWTH = SynchedEntityData.<Float>defineId(DragonCompanion.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.<Optional<UUID>>defineId(
      DragonCompanion.class, EntityDataSerializers.OPTIONAL_UUID
   );
   private static final EntityDataAccessor<CompoundTag> SKIN = SynchedEntityData.<CompoundTag>defineId(
      DragonCompanion.class, EntityDataSerializers.COMPOUND_TAG
   );
   private static final EntityDataAccessor<Integer> COMBAT_ANIMATION = SynchedEntityData.<Integer>defineId(DragonCompanion.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Vector3f> BREATH_AIM = SynchedEntityData.<Vector3f>defineId(DragonCompanion.class, EntityDataSerializers.VECTOR3);
   private Vec3 visualBreathAim;
   private int visualBreathTicks;
   private float breathPose;
   private float previousBreathPose;
   final DragonCompanionCombat combat = new DragonCompanionCombat();
   private double preciseGrowth;
   private CompoundTag skills = new CompoundTag();
   private int lastDefense;
   final DragonWarOrders orders = new DragonWarOrders();
   private int combatXp;
   private UUID keeper;
   private float forward;
   private float strafe;
   private boolean sprint;
   private long inputAt;
   private int idleTicks;
   public boolean rfSaddled;
   private static final EntityDataAccessor RF_TARGET_NEUTRAL = SynchedEntityData.<Boolean>defineId(DragonCompanion.class, EntityDataSerializers.BOOLEAN);

   public DragonCompanion(EntityType<? extends PathfinderMob> type, Level level) {
      super(type, level);
      this.setPersistenceRequired();
   }

   public static Builder attributes() {
      return createMobAttributes()
         .add(Attributes.MAX_HEALTH, 36.0)
         .add(Attributes.MOVEMENT_SPEED, 0.27)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.45)
         .add(Attributes.STEP_HEIGHT, 3.0)
         .add(Attributes.ATTACK_DAMAGE, 3.0)
         .add(Attributes.ARMOR, 0.0);
   }

   @Override
   protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(STAGE, 0);
      builder.define(HATCHLING_SIGNAL, 0);
      builder.define(HATCHLING_REST, false);
      builder.define(SPECIES, "");
      builder.define(BODY, "");
      builder.define(GROWTH, 0.0F);
      builder.define(OWNER, Optional.<UUID>empty());
      builder.define(SKIN, new CompoundTag());
      builder.define(COMBAT_ANIMATION, 0);
      builder.define(BREATH_AIM, new Vector3f(0.0F, 0.0F, 1.0F));
      builder.define(RF_TARGET_NEUTRAL, Boolean.FALSE);
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> field) {
      super.onSyncedDataUpdated(field);
      if (STAGE.equals(field)) {
         this.refreshDimensions();
      }
   }

   @Override
   public EntityDimensions getDefaultDimensions(Pose pose) {
      return switch (this.stage()) {
         case 0 -> EntityDimensions.scalable(1.65F, 1.95F);
         case 1 -> EntityDimensions.scalable(2.34F, 2.7F);
         case 2 -> EntityDimensions.scalable(2.73F, 3.3F);
         default -> EntityDimensions.scalable(4.05F, 4.5F);
      };
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 7.0F));
      this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true) {
         @Override
         public boolean canUse() {
            return !DragonCompanion.this.orders.airborne && super.canUse();
         }

         @Override
         public boolean canContinueToUse() {
            return !DragonCompanion.this.orders.airborne && super.canContinueToUse();
         }
      });
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      return false;
   }

   @Override
   public boolean canUsePortal(boolean allowPassengers) {
      return false;
   }

   public int stage() {
      return this.entityData.<Integer>get(STAGE);
   }

   public boolean followingOwner() {
      return this.orders.mode.equals("follow");
   }

   void stage(int value) {
      this.entityData.set(STAGE, value);
   }

   void keeper(UUID player) {
      this.keeper = player;
      this.entityData.set(OWNER, Optional.<UUID>ofNullable(player));
   }

   public boolean belongsTo(UUID player) {
      return player.equals(this.getOwnerUUID());
   }

   @Override
   public UUID getOwnerUUID() {
      return this.entityData.<Optional<UUID>>get(OWNER).orElse(null);
   }

   String survivalSpecies() {
      return this.entityData.<String>get(SPECIES);
   }

   void survivalSpecies(String species) {
      this.entityData.set(SPECIES, species);
   }

   String survivalBody() {
      return this.entityData.<String>get(BODY);
   }

   void survivalBody(String body) {
      this.entityData.set(BODY, body);
   }

   CompoundTag survivalSkin() {
      return this.entityData.<CompoundTag>get(SKIN);
   }

   void survivalSkin(CompoundTag skin) {
      this.entityData.set(SKIN, skin.copy());
   }

   double survivalGrowth() {
      return this.level().isClientSide() ? (double)this.entityData.<Float>get(GROWTH).floatValue() : this.preciseGrowth;
   }

   void survivalGrowth(double growth) {
      this.preciseGrowth = growth;
      this.entityData.set(GROWTH, (float)growth);
   }

   int skill(String id) {
      return this.skills.getInt(id);
   }

   void combatAnimation(int animation) {
      this.entityData.set(COMBAT_ANIMATION, animation);
   }

   int combatAnimation() {
      return this.entityData.<Integer>get(COMBAT_ANIMATION);
   }

   void breathAim(Vec3 aim) {
      this.entityData.set(BREATH_AIM, new Vector3f((float)aim.x, (float)aim.y, (float)aim.z));
   }

   Vec3 breathAim() {
      Vector3f direction = this.entityData.<Vector3f>get(BREATH_AIM);
      return new Vec3((double)direction.x, (double)direction.y, (double)direction.z);
   }

   float breathPose(float partialTick) {
      return Mth.lerp(partialTick, this.previousBreathPose, this.breathPose);
   }

   @Override
   public void tick() {
      super.tick();
      if (this.level() instanceof ServerLevel server && this.getOwnerUUID() != null) {
         this.combat.tick(this, server);
      }

      if (this.level().isClientSide()) {
         Kind kind = CompanionBreath.kind(this.combatAnimation());
         this.previousBreathPose = this.breathPose;
         this.breathPose = Mth.approach(this.breathPose, kind == null ? 0.0F : 1.0F, 0.25F);
         if (kind != null && this.isAlive()) {
            Vec3 aim = this.breathAim();
            this.visualBreathAim = this.visualBreathAim == null ? aim : this.visualBreathAim.lerp(aim, 0.6).normalize();
            DragonBreathEffects.emit(this, kind, this.visualBreathAim, ++this.visualBreathTicks, CompanionBreath.trained(this.combatAnimation()));
         } else {
            this.visualBreathAim = null;
            this.visualBreathTicks = 0;
         }
      }

      DragonGameplayV21.tick(this);
   }

   int skillTotal(String suffix) {
      return this.skills.getAllKeys().stream().filter(id -> id.endsWith(suffix)).mapToInt(this.skills::getInt).sum();
   }

   int combatXp() {
      return this.combatXp;
   }

   int combatLevel() {
      return 1 + this.combatXp / 100;
   }

   public void awardCombatXp(int xp) {
      this.combatXp = Math.clamp((long)(this.combatXp + xp), 0, 9900);
   }

   boolean flyingOnOrder() {
      return this.isNoGravity();
   }

   int skillSpend() {
      return this.skills.getAllKeys().stream().mapToInt(this.skills::getInt).sum();
   }

   CompoundTag skillRanks() {
      return this.skills.copy();
   }

   void train(String id, int change) {
      int rank = this.skill(id) + change;
      if (rank == 0) {
         this.skills.remove(id);
      } else {
         this.skills.putInt(id, rank);
      }

      this.refreshTraining();
   }

   private void refreshTraining() {
      double speed = (double)this.skills.getAllKeys().stream().filter(id -> id.endsWith("_athletics")).mapToInt(this.skills::getInt).sum();
      double damage = (double)this.skills.getAllKeys().stream().filter(id -> id.endsWith("_claws_and_teeth")).mapToInt(this.skills::getInt).sum();
      this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.27 + 0.012 * speed);
      this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3.0 + damage);
      this.getAttribute(Attributes.ARMOR).setBaseValue((double)(2 * this.skill("dragonsurvival:sturdy_skin")));
   }

   int hatchlingSignal() {
      return this.entityData.<Integer>get(HATCHLING_SIGNAL);
   }

   boolean hatchlingResting() {
      return this.entityData.<Boolean>get(HATCHLING_REST);
   }

   int hatchlingActionAge() {
      return this.hatchlingSignal() == 0 ? Integer.MAX_VALUE : (int)(this.level().getGameTime() - (long)(this.hatchlingSignal() >>> 3) & 536870911L);
   }

   void animateHatchling(int action) {
      this.entityData.set(HATCHLING_SIGNAL, (int)(this.level().getGameTime() << 3) | action);
      this.idleTicks = 0;
      this.entityData.set(HATCHLING_REST, false);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag data) {
      super.addAdditionalSaveData(data);
      data.putInt("Stage", this.stage());
      if (this.keeper != null) {
         data.putUUID("Keeper", this.keeper);
      }

      data.putString("SurvivalSpecies", this.survivalSpecies());
      data.putString("SurvivalBody", this.survivalBody());
      data.putDouble("SurvivalGrowth", this.survivalGrowth());
      if (!this.survivalSkin().isEmpty()) {
         data.put("SurvivalSkin", this.survivalSkin().copy());
      }

      data.put("CompanionSkills", this.skills.copy());
      data.put("WarOrders", this.orders.save());
      data.putInt("CombatXp", this.combatXp);
      data.putBoolean("RFSaddle", this.rfSaddled);
      data.putBoolean("RFTargetNeutral", this.rfTargetNeutral());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag data) {
      super.readAdditionalSaveData(data);
      this.stage(Math.clamp((long)data.getInt("Stage"), 0, 3));
      this.keeper(data.hasUUID("Keeper") ? data.getUUID("Keeper") : null);
      this.survivalSpecies(data.getString("SurvivalSpecies"));
      this.survivalBody(data.getString("SurvivalBody"));
      this.survivalGrowth(data.getDouble("SurvivalGrowth"));
      this.survivalSkin(data.getCompound("SurvivalSkin"));
      this.skills = data.getCompound("CompanionSkills");
      this.orders.load(data.getCompound("WarOrders"));
      this.combatXp = Math.clamp((long)data.getInt("CombatXp"), 0, 9900);
      this.setNoGravity(this.orders.airborne);
      if (!this.skills.isEmpty()) {
         this.refreshTraining();
      }

      this.rfSaddled = data.getBoolean("RFSaddle");
      this.rfTargetNeutral(data.getBoolean("RFTargetNeutral"));
   }

   private InteractionResult rf$oldMobInteract(Player player, InteractionHand hand) {
      if (!this.belongsTo(player.getUUID())) {
         return InteractionResult.PASS;
      } else {
         if (player instanceof ServerPlayer serverPlayer) {
            Dragonborn.interact(serverPlayer, this);
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide());
      }
   }

   @Override
   public void die(DamageSource source) {
      super.die(source);
      if (this.level() instanceof ServerLevel level && this.keeper != null) {
         Dragonborn.companionDied(level, this.keeper, this.getUUID());
      }
   }

   void input(ServerPlayer rider, float forward, float strafe, boolean sprint) {
      if (rider.getVehicle() == this && this.belongsTo(rider.getUUID()) && this.stage() == 3) {
         this.forward = forward;
         this.strafe = strafe;
         this.sprint = sprint;
         this.inputAt = this.level().getGameTime();
      }
   }

   @Override
   protected void customServerAiStep() {
      if (this.level() instanceof ServerLevel level) {
         if (this.stage() == 0) {
            this.getNavigation().stop();
         } else {
            if (this.tickCount % 20 == 0 && DragonSurvivalBridge.enabled()) {
               if (this.survivalSpecies().isBlank()) {
                  DragonSurvivalBridge.initialize(this, "dragonsurvival:forest_dragon", this.stage());
               }

               int previous = this.stage();
               DragonSurvivalBridge.advance(this, 20);
               if (previous != this.stage() && this.keeper != null) {
                  ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.keeper);
                  if (owner != null) {
                     Dragonborn.recordGrowth(owner, this);
                  }
               }
            }

            if (this.stage() == 1) {
               boolean canRest = this.onGround()
                  && !this.isInWater()
                  && this.isAlive()
                  && this.hurtTime == 0
                  && this.getNavigation().isDone()
                  && this.getDeltaMovement().horizontalDistanceSqr() < 4.0E-4
                  && this.hatchlingActionAge() >= 36;
               this.idleTicks = canRest ? Math.min(180, this.idleTicks + 1) : 0;
               this.entityData.set(HATCHLING_REST, this.idleTicks >= 150);
            }

            if (this.keeper == null || !this.orders.tick(this, level)) {
               if (this.getFirstPassenger() instanceof ServerPlayer rider && this.belongsTo(rider.getUUID())) {
                  this.getNavigation().stop();
                  this.setYRot(rider.getYRot());
                  this.setYBodyRot(rider.getYRot());
                  this.setYHeadRot(rider.getYRot());
                  DragonResearch state = DragonResearch.load(rider);
                  float speed = state.modulation[0] == 1 ? (this.sprint ? 0.33F : 0.26F) : 0.21F;
                  speed += 0.04F * (float)state.refinement(0, 5);
                  this.setSpeed(speed);
                  Dragonborn.riding(rider, state);
                  return;
               }

               ServerPlayer owner = this.keeper == null ? null : level.getServer().getPlayerList().getPlayer(this.keeper);
               if (owner != null && owner.level() == level && this.tickCount % 10 == 0) {
                  DragonResearch state = DragonResearch.load(owner);
                  if (this.getUUID().equals(state.companion) && !state.staying && !(this.distanceToSqr(owner) < 256.0)) {
                     if (this.getTarget() == null && this.distanceToSqr(owner) < 1600.0) {
                        this.getNavigation().moveTo(owner, 1.18);
                     }
                  } else {
                     if (state.staying) {
                        this.setTarget(null);
                     }

                     if (this.getTarget() == null) {
                        this.getNavigation().stop();
                     }
                  }

                  if (!state.staying && this.stage() > 1 && this.distanceToSqr(owner) < 1024.0 && owner.getLastHurtByMobTimestamp() != this.lastDefense) {
                     this.lastDefense = owner.getLastHurtByMobTimestamp();
                     LivingEntity attacker = owner.getLastHurtByMob();
                     if (attacker instanceof Enemy
                        && attacker.isAlive()
                        && this.hasLineOfSight(attacker)
                        && KingdomMobAllegiance.kingdom(level.getServer(), attacker).isBlank()) {
                        this.setTarget(attacker);
                     }
                  }

                  if (this.distanceToSqr(owner) >= 1024.0) {
                     this.setTarget(null);
                  }
               }
            }
         }
      }
   }

   @Override
   public void travel(Vec3 movement) {
      if (this.orders.airborne) {
         if (!this.level().isClientSide()) {
            this.orders.travel(this);
         }
      } else {
         if (this.level() instanceof ServerLevel level && this.getFirstPassenger() instanceof ServerPlayer rider && this.belongsTo(rider.getUUID())) {
            boolean fresh = this.inputAt + 8L >= level.getGameTime();
            super.travel(fresh ? new Vec3((double)(this.strafe * 0.6F), 0.0, (double)this.forward) : Vec3.ZERO);
            return;
         }

         super.travel(movement);
      }
   }

   public boolean rfTargetNeutral() {
      return this.entityData.<Boolean>get(RF_TARGET_NEUTRAL);
   }

   public void rfTargetNeutral(boolean var1) {
      this.entityData.set(RF_TARGET_NEUTRAL, var1);
   }

   @Override
   protected InteractionResult mobInteract(Player var1, InteractionHand var2) {
      InteractionResult var3 = DragonGameplayV21.interact(this, var1, var2);
      return var3 != InteractionResult.PASS ? var3 : this.rf$oldMobInteract(var1, var2);
   }
}
