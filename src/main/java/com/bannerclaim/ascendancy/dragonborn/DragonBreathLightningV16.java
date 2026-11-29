package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class DragonBreathLightningV16 {
   private static final int ATLAS_LAST = 22;
   private static final double REACH = 48.0;
   private static final Map<DragonCompanion, DragonBreathLightningV16.Bolt> ACTIVE = new WeakHashMap<DragonCompanion, DragonBreathLightningV16.Bolt>();
   private static final Map<DragonCompanion, Long> GROUND_PULSE = new WeakHashMap<DragonCompanion, Long>();
   private static final Map<DragonCompanion, DragonBreathLightningV16.Residue> GROUND_ARCS = new WeakHashMap<DragonCompanion, DragonBreathLightningV16.Residue>();

   private DragonBreathLightningV16() {
   }

   public static void emit(DragonCompanion var0, ClientLevel var1, Vec3 var2, int var3) {
      if (var0 != null && var1 != null && var2 != null && !(var2.lengthSqr() < 0.01)) {
         SpriteSet var4 = DragonBreathEffects.sprites;
         if (var4 != null) {
            Vec3 var5 = CompanionBreath.mouth(var0);
            Vec3 var6 = var2.normalize();
            BlockHitResult var7 = CompanionBreath.trace(var0, var5, var5.add(var6.scale(48.0)));
            Vec3 var8 = var7.getLocation();
            boolean var9 = var7.getType() == Type.BLOCK;
            double var10 = intensity(var3);
            DragonBreathLightningV16.Bolt var12 = ACTIVE.get(var0);
            if (var12 == null || !var12.isAlive() || var12.clientLevel() != var1) {
               var12 = new DragonBreathLightningV16.Bolt(var1, var5, var8, var4);
               Minecraft.getInstance().particleEngine.add(var12);
               ACTIVE.put(var0, var12);
            }

            var12.refresh(var5, var8, var3, var10);
            pulseVisibleTrunk(var1, var5, var8, var4, (float)var10, var3);
            if (var9) {
               long var13 = var1.getGameTime();
               Long var15 = GROUND_PULSE.get(var0);
               if (var15 == null || var13 < var15 || var13 - var15 >= 8L) {
                  GROUND_PULSE.put(var0, var13);
                  Minecraft.getInstance().particleEngine.add(new DragonBreathLightningV16.Residue(var1, var8, var4, false, (float)var10));
                  DragonBreathLightningV16.Residue var16 = GROUND_ARCS.get(var0);
                  if (var16 != null && var16.isAlive() && var16.clientLevel() == var1 && !(var16.distanceSqr(var8) > 16.0)) {
                     var16.refreshGround(var8.add(0.0, 0.035, 0.0), (float)var10);
                  } else {
                     var16 = new DragonBreathLightningV16.Residue(var1, var8.add(0.0, 0.035, 0.0), var4, true, (float)var10);
                     Minecraft.getInstance().particleEngine.add(var16);
                     GROUND_ARCS.put(var0, var16);
                  }
               }
            }
         }
      }
   }

   private static void pulseVisibleTrunk(ClientLevel level, Vec3 from, Vec3 end,
                                         SpriteSet sprites, float strength, int ticks) {
        Vec3 delta=end.subtract(from);
        double length=Math.sqrt(delta.lengthSqr());
        if(length<.2) return;
        Vec3 axis=delta.scale(1.0/length);
        Vec3 side=CompanionBreath.crosswind(axis).normalize();
        if(side.lengthSqr()<.001) side=new Vec3(1,0,0);
        Vec3 up=axis.cross(side).normalize();
        int steps=Math.min(112,Math.max(1,(int)Math.ceil(length/.52)));
        double phase=level.getGameTime()*1.37 + ticks*.21;
        for(int i=0;i<=steps;i++) {
            double t=i/(double)steps;
            double envelope=Math.sin(Math.PI*t);
            double bend=Math.sin(i*1.69+phase)*.17 + Math.cos(i*.91+phase*1.3)*.11;
            Vec3 pos=from.add(axis.scale(t*length))
               .add(side.scale(envelope*bend))
               .add(up.scale(envelope*.11*Math.sin(i*2.19+phase)));
            // Slightly larger blue halo every other segment, compact bright white
            // segments at all positions. Both use the proven vanilla billboard path.
            if(i%2==0) Minecraft.getInstance().particleEngine.add(
                new TrunkSparkV18(level,pos,sprites.get(20,ATLAS_LAST),
                    .56f+.38f*strength, .70f, .70f, .91f, 1f));
            Minecraft.getInstance().particleEngine.add(
                new TrunkSparkV18(level,pos,sprites.get(19,ATLAS_LAST),
                    .24f+.27f*strength, 1f, .91f, .99f, 1f));
        }
    }

   static final class TrunkSparkV18 extends TextureSheetParticle {
        TrunkSparkV18(ClientLevel level, Vec3 at,
                   net.minecraft.client.renderer.texture.TextureAtlasSprite texture,
                   float radius, float alpha, float red,float green,float blue) {
            super(level, at.x, at.y, at.z);
            this.hasPhysics=false;
            this.setLifetime(3);
            this.quadSize=radius;
            this.setSprite(texture);
            this.setAlpha(alpha);
            this.rCol=red;this.gCol=green;this.bCol=blue;
        }
        @Override public ParticleRenderType getRenderType() {return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override protected int getLightColor(float partial) {return 15728880;}
        @Override public void tick() {super.tick(); if (age>1) this.setAlpha(.35f);}
    }


   static double intensity(int var0) {
      return 0.24 + 0.76 * Math.min(1.0, (double)Math.max(0, var0 - 1) / 30.0);
   }

   static void ribbon(VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, TextureAtlasSprite var5, float var6, float var7, float var8, float var9) {
      Vec3 var10 = var3.subtract(var2).normalize();
      Vec3 var11 = var2.add(var3).scale(0.5);
      Vec3 var12 = var1.subtract(var11);
      Vec3 var13 = var10.cross(var12).normalize();
      if (var13.lengthSqr() < 0.001) {
         var13 = var10.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
      }

      if (var13.lengthSqr() < 0.001) {
         var13 = new Vec3(1.0, 0.0, 0.0);
      }

      Vec3 var14 = var13.scale((double)var4 * 0.5);
      Vec3 var15 = var2.add(var14).subtract(var1);
      Vec3 var16 = var2.subtract(var14).subtract(var1);
      Vec3 var17 = var3.subtract(var14).subtract(var1);
      Vec3 var18 = var3.add(var14).subtract(var1);
      float var19 = var5.getU0();
      float var20 = var5.getU1();
      float var21 = var5.getV0();
      float var22 = var5.getV1();
      vertex(var0, var15, var19, var21, var6, var7, var8, var9);
      vertex(var0, var16, var19, var22, var6, var7, var8, var9);
      vertex(var0, var17, var20, var22, var6, var7, var8, var9);
      vertex(var0, var18, var20, var21, var6, var7, var8, var9);
      vertex(var0, var18, var20, var21, var6, var7, var8, var9);
      vertex(var0, var17, var20, var22, var6, var7, var8, var9);
      vertex(var0, var16, var19, var22, var6, var7, var8, var9);
      vertex(var0, var15, var19, var21, var6, var7, var8, var9);
   }

   static void solidRibbon(
      VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, TextureAtlasSprite var5, float var6, float var7, float var8, float var9
   ) {
      Vec3 var10 = var3.subtract(var2).normalize();
      Vec3 var11 = var2.add(var3).scale(0.5);
      Vec3 var12 = var10.cross(var1.subtract(var11)).normalize();
      if (var12.lengthSqr() < 0.001) {
         var12 = var10.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
      }

      if (var12.lengthSqr() < 0.001) {
         var12 = new Vec3(1.0, 0.0, 0.0);
      }

      Vec3 var13 = var12.scale((double)var4 * 0.5);
      Vec3 var14 = var2.add(var13).subtract(var1);
      Vec3 var15 = var2.subtract(var13).subtract(var1);
      Vec3 var16 = var3.subtract(var13).subtract(var1);
      Vec3 var17 = var3.add(var13).subtract(var1);
      float var18 = (var5.getU0() + var5.getU1()) * 0.5F;
      float var19 = (var5.getV0() + var5.getV1()) * 0.5F;
      vertex(var0, var14, var18, var19, var6, var7, var8, var9);
      vertex(var0, var15, var18, var19, var6, var7, var8, var9);
      vertex(var0, var16, var18, var19, var6, var7, var8, var9);
      vertex(var0, var17, var18, var19, var6, var7, var8, var9);
      vertex(var0, var17, var18, var19, var6, var7, var8, var9);
      vertex(var0, var16, var18, var19, var6, var7, var8, var9);
      vertex(var0, var15, var18, var19, var6, var7, var8, var9);
      vertex(var0, var14, var18, var19, var6, var7, var8, var9);
   }

   private static void vertex(VertexConsumer var0, Vec3 var1, float var2, float var3, float var4, float var5, float var6, float var7) {
      var0.addVertex((float)var1.x, (float)var1.y, (float)var1.z)
         .setUv(var2, var3)
         .setColor((int)(var4 * 255.0F), (int)(var5 * 255.0F), (int)(var6 * 255.0F), (int)(var7 * 255.0F))
         .setLight(15728880);
   }

   static final class Bolt extends TextureSheetParticle {
      private final SpriteSet atlas;
      private Vec3 source;
      private Vec3 target;
      private double power;
      private int channelTicks;
      private long lastRefresh;
      private final long seed;

      Bolt(ClientLevel var1, Vec3 var2, Vec3 var3, SpriteSet var4) {
         super(var1, var2.x, var2.y, var2.z);
         this.atlas = var4;
         this.source = var2;
         this.target = var3;
         this.seed = ThreadLocalRandom.current().nextLong();
         this.power = 0.25;
         this.lastRefresh = var1.getGameTime();
         this.hasPhysics = false;
         this.setLifetime(8);
         this.setSprite(var4.get(19, 35));
         this.setSize(0.02F, 0.02F);
      }

      ClientLevel clientLevel() {
         return this.level;
      }

      void refresh(Vec3 var1, Vec3 var2, int var3, double var4) {
         this.xo = this.x;
         this.yo = this.y;
         this.zo = this.z;
         this.x = var1.x;
         this.y = var1.y;
         this.z = var1.z;
         this.source = var1;
         this.target = var2;
         this.channelTicks = var3;
         this.power = var4;
         this.age = 0;
         this.lastRefresh = this.level.getGameTime();
      }

      @Override
      public AABB getRenderBoundingBox(float var1) {
         return this.source != null && this.target != null ? new AABB(this.source, this.target).inflate(7.0) : super.getRenderBoundingBox(var1);
      }

      @Override
      public ParticleRenderType getRenderType() {
         return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
      }

      @Override
      protected int getLightColor(float var1) {
         return 15728880;
      }

      @Override
      public void tick() {
         if (this.level.getGameTime() - this.lastRefresh > 4L) {
            this.remove();
         } else {
            super.tick();
         }
      }

      @Override
      public void render(VertexConsumer var1, Camera var2, float var3) {
         DragonLightningV19Visual.renderBolt(
            var1, var2, this.source, this.target, this.power, this.channelTicks, this.atlas, this.seed, this.level.getGameTime()
         );
      }

      private static double hash(int var0, long var1, long var3) {
         long var5 = var3 ^ (long)var0 * -7046029254386353131L ^ var1 * -4658895280553007687L;
         var5 ^= var5 >>> 30;
         var5 *= -4658895280553007687L;
         var5 ^= var5 >>> 27;
         return (double)(var5 >>> 11 & 9007199254740991L) / 9.007199E15F;
      }
   }

   static final class Residue extends TextureSheetParticle {
      final boolean ground;
      final float strength;

      Residue(ClientLevel var1, Vec3 var2, SpriteSet var3, boolean var4, float var5) {
         super(var1, var2.x, var2.y, var2.z);
         this.ground = var4;
         this.strength = var5;
         this.hasPhysics = false;
         this.setLifetime(var4 ? 200 : 9);
         this.setSprite(var3.get(var4 ? 22 : 21, 35));
         this.quadSize = var4 ? 2.0F + var5 * 2.0F : 1.3F + var5 * 1.3F;
         this.setAlpha(var4 ? 0.74F : 1.0F);
      }

      ClientLevel clientLevel() {
         return this.level;
      }

      double distanceSqr(Vec3 var1) {
         double var2 = this.x - var1.x;
         double var4 = this.y - var1.y;
         double var6 = this.z - var1.z;
         return var2 * var2 + var4 * var4 + var6 * var6;
      }

      void refreshGround(Vec3 var1, float var2) {
         if (this.ground) {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.x = var1.x;
            this.y = var1.y;
            this.z = var1.z;
            this.age = 0;
            this.quadSize = 2.0F + var2 * 2.0F;
         }
      }

      @Override
      public ParticleRenderType getRenderType() {
         return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
      }

      @Override
      protected int getLightColor(float var1) {
         return 15728880;
      }

      @Override
      public void tick() {
         super.tick();
         float var1 = (float)this.age / (float)Math.max(1, this.lifetime);
         this.setAlpha((this.ground ? 0.7F : 1.0F) * (this.ground ? 1.0F - 0.72F * var1 : (1.0F - var1) * (1.0F - var1)));
         if (!this.ground) {
            this.quadSize *= 1.045F;
         }
      }

      @Override
      public void render(VertexConsumer var1, Camera var2, float var3) {
         if (!this.ground) {
            super.render(var1, var2, var3);
         } else {
            DragonLightningV19Visual.renderGround(
               var1, var2, new Vec3(this.x, this.y, this.z), DragonBreathEffects.sprites, this.strength, this.alpha, this.age, this.lifetime
            );
         }
      }

      @Override
      public AABB getRenderBoundingBox(float var1) {
         return new AABB(new Vec3(this.x + -6.0, this.y + -1.0, this.z + -6.0), new Vec3(this.x + 6.0, this.y + 2.0, this.z + 6.0));
      }
   }

   static final class TrunkSpark extends TextureSheetParticle {
      TrunkSpark(ClientLevel var1, Vec3 var2, TextureAtlasSprite var3, float var4, float var5, float var6, float var7, float var8) {
         super(var1, var2.x, var2.y, var2.z);
         this.hasPhysics = false;
         this.setLifetime(3);
         this.quadSize = var4;
         this.setSprite(var3);
         this.setAlpha(var5);
         this.rCol = var6;
         this.gCol = var7;
         this.bCol = var8;
      }

      @Override
      public ParticleRenderType getRenderType() {
         return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
      }

      @Override
      protected int getLightColor(float var1) {
         return 15728880;
      }

      @Override
      public void tick() {
         super.tick();
         if (this.age > 1) {
            this.setAlpha(0.35F);
         }
      }
   }
}
