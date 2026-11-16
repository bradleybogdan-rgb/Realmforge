package com.bannerclaim.ascendancy.dragonborn;

import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior.BoundingBox;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class DragonBreathLdlLighting implements DragonBreathLightBridge.LightingSink {
   private static final int SOURCE_COUNT = 9;
   private static final double RANGE = 48.0;
   private static final double FRONT_SPEED = 3.1;
   private static final int MAX_ACTIVE_DRAGONS = 12;
   private final DynamicLightBehaviorManager manager;
   private final Map<DragonCompanion, DragonBreathLdlLighting.LightRig> rigs = new WeakHashMap<DragonCompanion, DragonBreathLdlLighting.LightRig>();
   private ClientLevel activeLevel;

   DragonBreathLdlLighting(DynamicLightBehaviorManager var1) {
      this.manager = var1;
   }

   @Override
   public void pulse(DragonCompanion var1, ClientLevel var2, Vec3 var3, int var4) {
      if (var1 != null && var2 != null && !(var3.lengthSqr() < 0.01)) {
         if (this.activeLevel != var2) {
            for (DragonBreathLdlLighting.LightRig var6 : this.rigs.values()) {
               this.removeRig(var6);
            }

            this.rigs.clear();
            this.activeLevel = var2;
         }

         long var31 = var2.getGameTime();
         DragonBreathLdlLighting.LightRig var7 = this.rigs.get(var1);
         if (var7 == null || var7.isExpired()) {
            if (var7 != null) {
               this.removeRig(var7);
            }

            if (this.rigs.size() >= 12) {
               this.pruneExpired();
            }

            if (this.rigs.size() >= 12) {
               return;
            }

            var7 = new DragonBreathLdlLighting.LightRig(var2, this.manager);
            this.rigs.put(var1, var7);
         }

         Vec3 var8 = CompanionBreath.mouth(var1);
         Vec3 var9 = var3.normalize();
         Vec3 var10 = var8.add(var9.scale(48.0));
         BlockHitResult var11 = CompanionBreath.trace(var1, var8, var10);
         Vec3 var12 = var11.getLocation();
         double var13 = Math.min(48.0, Math.sqrt(var12.subtract(var8).lengthSqr()));
         boolean var15 = var13 < 47.25;
         String var16 = var1.survivalSpecies();
         boolean var17 = "dragonsurvival:sea_dragon".equals(var16);
         double var18 = var17 ? var13 : Math.min(var13, Math.max(0.3, (double)var4 * 3.1));
         Vec3 var20 = CompanionBreath.crosswind(var9);
         if (var20.lengthSqr() > 0.001) {
            var20 = var20.normalize();
         } else {
            var20 = new Vec3(1.0, 0.0, 0.0);
         }

         boolean var21 = var15 && (var17 || (double)var4 * 3.1 >= var13 - 1.5);
         int var23 = "dragonsurvival:forest_dragon".equals(var16) ? 8 : ("dragonsurvival:sea_dragon".equals(var16) ? 15 : 15);
         int var24 = var17 ? 15 : Math.max(5, var23 - 1);
         int var25 = var17 ? 15 : var23;
         int var26 = var17 ? 12 : Math.max(4, var23 - 3);
         var7.update(0, var8, var23, var31, var17 ? 4 : 7, var17 ? 2 : 4);

         for (int var27 = 1; var27 <= 5; var27++) {
            double var28 = (double)var27 / 5.0;
            Vec3 var30 = var8.add(var9.scale(var18 * var28));
            var7.update(var27, var30, var24, var31, var17 ? 4 : 7, var17 ? 2 : 4);
         }

         if (var21) {
            var7.update(6, var12.add(0.0, 0.35, 0.0), var25, var31, var17 ? 5 : 12, var17 ? 3 : 8);
            var7.update(7, var12.add(var20.scale(1.6)).add(0.0, 0.4, 0.0), var26, var31, 155, 45);
            var7.update(8, var12.add(var20.scale(-1.6)).add(0.0, 0.4, 0.0), var26, var31, 155, 45);
         }
      }
   }

   private void removeRig(DragonBreathLdlLighting.LightRig var1) {
      for (DragonBreathLdlLighting.PointLight var5 : var1.sources) {
         this.manager.remove(var5);
      }
   }

   private void pruneExpired() {
      Iterator var1 = this.rigs.entrySet().iterator();

      while (var1.hasNext()) {
         DragonBreathLdlLighting.LightRig var2 = (DragonBreathLdlLighting.LightRig)((Entry)var1.next()).getValue();
         if (var2.isExpired()) {
            this.removeRig(var2);
            var1.remove();
         }
      }
   }

   private static final class LightRig {
      final DragonBreathLdlLighting.PointLight[] sources = new DragonBreathLdlLighting.PointLight[9];
      final boolean[] registered = new boolean[9];
      final DynamicLightBehaviorManager manager;

      LightRig(ClientLevel var1, DynamicLightBehaviorManager var2) {
         this.manager = var2;

         for (int var3 = 0; var3 < this.sources.length; var3++) {
            this.sources[var3] = new DragonBreathLdlLighting.PointLight(var1);
         }
      }

      void update(int var1, Vec3 var2, int var3, long var4, int var6, int var7) {
         this.sources[var1].refresh(var2, var3, var4, var6, var7);
         if (!this.registered[var1]) {
            this.manager.add(this.sources[var1]);
            this.registered[var1] = true;
         }
      }

      boolean isExpired() {
         for (DragonBreathLdlLighting.PointLight var4 : this.sources) {
            if (!var4.isRemoved()) {
               return false;
            }
         }

         return true;
      }
   }

   static final class PointLight implements DynamicLightBehavior {
      private final ClientLevel level;
      private Vec3 position = new Vec3(0.0, 0.0, 0.0);
      private int luminance;
      private long expiryTick = Long.MIN_VALUE;
      private long fadeBeginTick = Long.MIN_VALUE;
      private long observedTick = Long.MIN_VALUE;
      private boolean dirty = true;

      PointLight(ClientLevel var1) {
         this.level = var1;
      }

      void refresh(Vec3 var1, int var2, long var3, int var5, int var6) {
         this.position = var1;
         this.luminance = Math.max(0, Math.min(15, var2));
         this.expiryTick = var3 + (long)var5;
         this.fadeBeginTick = Math.max(var3, this.expiryTick - (long)var6);
         this.dirty = true;
      }

      private double effectiveBrightness(long var1) {
         if (this.luminance <= 0 || var1 >= this.expiryTick) {
            return 0.0;
         } else if (var1 <= this.fadeBeginTick) {
            return (double)this.luminance;
         } else {
            long var3 = Math.max(1L, this.expiryTick - this.fadeBeginTick);
            return (double)((long)this.luminance * (this.expiryTick - var1)) / (double)var3;
         }
      }

      public double lightAtPos(BlockPos var1, double var2) {
         double var4 = this.effectiveBrightness(this.level.getGameTime());
         if (var4 <= 0.0) {
            return 0.0;
         } else {
            double var6 = (double)var1.getX() + 0.5 - this.position.x;
            double var8 = (double)var1.getY() + 0.5 - this.position.y;
            double var10 = (double)var1.getZ() + 0.5 - this.position.z;
            double var12 = Math.sqrt(var6 * var6 + var8 * var8 + var10 * var10);
            return Math.max(0.0, Math.min(15.0, var4 - var12 * var2 * 0.8));
         }
      }

      public BoundingBox getBoundingBox() {
         return new BoundingBox(
            (int)Math.floor(this.position.x),
            (int)Math.floor(this.position.y),
            (int)Math.floor(this.position.z),
            (int)Math.floor(this.position.x) + 1,
            (int)Math.floor(this.position.y) + 1,
            (int)Math.floor(this.position.z) + 1
         );
      }

      public boolean hasChanged() {
         long var1 = this.level.getGameTime();
         if (!this.dirty && (this.luminance <= 0 || this.observedTick == var1 || var1 < this.fadeBeginTick)) {
            return false;
         } else {
            this.observedTick = var1;
            this.dirty = false;
            return true;
         }
      }

      public boolean isRemoved() {
         return Minecraft.getInstance().level != this.level || this.level.getGameTime() >= this.expiryTick;
      }
   }
}
