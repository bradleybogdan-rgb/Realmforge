package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Kind;
import com.bannerclaim.ascendancy.dragonborn.CompanionBreath.Spill;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(
   modid = "bannerclaim",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public final class DragonBreathEffects {
   private static final double FRONT_SPEED = 9.0;
   static SpriteSet sprites;

   @SubscribeEvent
   public static void register(RegisterParticleProvidersEvent event) {
      event.registerSpriteSet(
         DragonEntities.BREATH_PLUME.get(),
         spriteSet -> {
            sprites = spriteSet;
            return (type, level, x, y, z, vx, vy, vz) -> new DragonBreathEffects.Plume(
                  level, new Vec3(x, y, z), new Vec3(vx, vy, vz), 0.58F, 11, 16759600, 12988936, 0.96F, true, true
               );
         }
      );
   }

   static void emit(DragonCompanion dragon, Kind kind, Vec3 aim, int ticks, boolean trained) {
      if (sprites != null && !(aim.lengthSqr() < 0.01) && dragon.level() instanceof ClientLevel level) {
         if (kind != Kind.POISON && kind != Kind.STORM) {
            DragonBreathFlowV5.emit(dragon, level, aim, ticks, trained, kind);
            DragonBreathV12Continuity.emit(dragon, level, aim, ticks, trained, kind);
            DragonBreathLightBridge.onBreath(dragon, level, aim, ticks, kind);

            DragonBreathEffects.Palette palette = switch (kind) {
               case FIRE -> new DragonBreathEffects.Palette(16772480, 16742416, 11019016);
               case POISON -> new DragonBreathEffects.Palette(14745494, 9164095, 3367227);
               case STORM -> new DragonBreathEffects.Palette(15400191, 7065599, 3755968);
            };
            Vec3 mouth = CompanionBreath.mouth(dragon);
            Vec3 side = CompanionBreath.crosswind(aim);
            Vec3 up = side.cross(aim);
            RandomSource random = dragon.getRandom();
            double front = Math.min(48.0, (double)ticks * 9.0);
            double width = trained ? 0.17 : 0.115;

            for (int index = 0; index < 7; index++) {
               int lane = (index + 1) % 7;
               double angle = (double)lane * Math.PI / 3.0 + (double)dragon.tickCount * 0.22;
               Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
               Vec3 direction = lane == 0 ? aim : aim.add(radial.scale(width * (lane % 2 == 0 ? 1.0 : 0.68))).normalize();
               direction = DragonBreathLayers.redirect(direction, aim, lane, kind);
               BlockHitResult hit = CompanionBreath.trace(dragon, mouth, mouth.add(direction.scale(front)));
               double length = mouth.distanceTo(hit.getLocation());
               int cells = Math.max(1, Mth.ceil(length / (lane == 0 ? 1.15 : 2.05)));
               if (lane == 0 || (dragon.tickCount + lane) % 2 == 0) {
                  for (int cell = 0; cell < cells; cell++) {
                     double distance = length * ((double)cell + 0.2 + random.nextDouble() * 0.6) / (double)cells;
                     Vec3 point = mouth.add(direction.scale(distance));
                     double surge = 0.86 + 0.25 * Math.sin(distance * 0.78 - (double)dragon.tickCount * 0.91);
                     double radius = (0.52 + Math.min(distance, 34.0) * width * (lane == 0 ? 0.64 : 0.57)) * surge;
                     boolean core = lane == 0;
                     Vec3 flow = direction.scale(0.35 + random.nextDouble() * 0.48);
                     if (!core) {
                        flow = flow.add(radial.scale(0.09));
                     }

                     DragonBreathLayers.emitFlow(
                        level,
                        point,
                        flow,
                        (float)radius,
                        core ? 7 : 9,
                        core ? palette.core : palette.edge,
                        core ? palette.edge : palette.fade,
                        core ? 1.0F : 0.98F,
                        true,
                        kind == Kind.FIRE,
                        lane,
                        kind
                     );
                     if ((cell + lane) % 5 == 0) {
                        SimpleParticleType accent = switch (kind) {
                           case FIRE -> ParticleTypes.SMALL_FLAME;
                           case POISON -> ParticleTypes.SPORE_BLOSSOM_AIR;
                           case STORM -> ParticleTypes.ELECTRIC_SPARK;
                        };
                        DragonBreathFlowV4.emitAccent(level, accent, point.x, point.y, point.z, flow.x, flow.y, flow.z, kind);
                     }
                  }
               }

               if (hit.getType() == Type.BLOCK && (lane == 0 || (dragon.tickCount + lane) % 4 == 0)) {
                  DragonBreathV5Impact.spillOnArrival(dragon, level, hit, aim, palette, kind, trained, ticks);
               }
            }
         } else {
            DragonBreathElementalV15.emit(dragon, level, aim, ticks, trained, kind);
            DragonBreathLightBridge.onBreath(dragon, level, aim, ticks, kind);
         }
      }
   }

   static void spill(
      DragonCompanion dragon, ClientLevel level, BlockHitResult hit, Vec3 incoming, DragonBreathEffects.Palette palette, Kind kind, boolean trained
   ) {
      Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
      Vec3 point = CompanionBreath.surface(hit);
      RandomSource random = dragon.getRandom();
      float size = trained ? 1.34F : 1.06F;
      plume(level, point.add(normal.scale(0.25)), normal.scale(0.1), size * 1.3F, 9, palette.core, palette.edge, 1.0F, true, kind == Kind.FIRE);

      for (Spill sample : CompanionBreath.spill(dragon, hit, incoming, trained)) {
         if ((sample.step() + dragon.tickCount) % 2 == 0) {
            Vec3 position = sample.position().add(normal.scale(0.26));
            Vec3 flow = sample.direction().scale(0.3 + random.nextDouble() * 0.22).add(normal.scale(0.025));
            plume(
               level,
               position,
               flow,
               size * (1.0F + (float)sample.step() * 0.06F),
               9 + random.nextInt(4),
               sample.step() <= 2 ? palette.core : palette.edge,
               palette.fade,
               0.96F,
               true,
               kind == Kind.FIRE
            );
            if (sample.step() >= 4 && random.nextInt(11) == 0) {
               int haze = kind == Kind.FIRE ? 4796972 : palette.fade;
               plume(level, position, new Vec3(0.0, 0.11, 0.0), size, 17, haze, haze, 0.24F, false, false);
            }
         }
      }
   }

   static void plume(
      ClientLevel level, Vec3 point, Vec3 velocity, float size, int lifetime, int color, int endColor, float opacity, boolean luminous, boolean flame
   ) {
      Minecraft.getInstance()
         .particleEngine
         .add(new DragonBreathEffects.Plume(level, point, velocity, size, lifetime, color, endColor, opacity, luminous, flame));
      DragonBreathEmbers.afterPlume(level, point, velocity, size, lifetime, color, endColor, opacity, luminous, flame);
   }

   private DragonBreathEffects() {
   }

   static record Palette(int core, int edge, int fade) {
   }

   static final class Plume extends TextureSheetParticle {
      private final float size;
      private final float opacity;
      private final float spin;
      private final int color;
      private final int endColor;
      private final boolean luminous;
      private final boolean flame;
      private final boolean ember;
      private final boolean groundFlame;
      private final boolean coreJet;
      private final boolean impactBurst;
      private final float flickerPhase;
      private final float flickerSpeed;
      private final double dirX;
      private final double dirY;
      private final double dirZ;
      private final float baseSpeed;
      private int landedAge;
      private final boolean electric = ElectricBreathVisual.active();

      Plume(ClientLevel var1, Vec3 var2, Vec3 var3, float var4, int var5, int var6, int var7, float var8, boolean var9, boolean var10) {
         super(var1, var2.x, var2.y, var2.z);
         this.landedAge = -1;
         this.size = var4;
         this.color = ElectricBreathVisual.tint(var6);
         this.endColor = ElectricBreathVisual.tint(var7);
         this.opacity = var8;
         this.luminous = var9;
         this.flame = var10;
         this.baseSpeed = (float)Math.sqrt(var3.lengthSqr());
         double var11 = this.baseSpeed > 1.0E-5F ? 1.0 / (double)this.baseSpeed : 0.0;
         this.dirX = var3.x * var11;
         this.dirY = var3.y * var11;
         this.dirZ = var3.z * var11;
         this.ember = var9 && !var10 && var4 <= 0.28F && var5 >= 50;
         this.groundFlame = var10 && var5 >= 10 && var3.lengthSqr() < 0.4;
         this.coreJet = var10 && !this.groundFlame && this.baseSpeed >= 0.58F && (var6 >>> 8 & 0xFF) >= 200;
         this.impactBurst = var10 && this.groundFlame && var4 >= 1.18F && this.baseSpeed <= 0.28F;
         this.flickerPhase = this.random.nextFloat() * (float) (Math.PI * 2);
         this.flickerSpeed = (this.groundFlame ? 0.22F : 0.28F) + this.random.nextFloat() * (this.groundFlame ? 0.18F : 0.2F);
         this.spin = (this.random.nextFloat() - 0.5F) * (this.ember ? 0.1F : (this.groundFlame ? 0.055F : (this.coreJet ? 0.12F : 0.18F)));
         this.roll = this.oRoll = this.random.nextFloat() * (float) (Math.PI * 2);
         this.setParticleSpeed(var3.x, var3.y, var3.z);
         if (this.ember) {
            this.setLifetime(300);
            this.gravity = 0.5F;
            this.friction = 0.975F;
         } else if (var10) {
            if (this.coreJet) {
               this.setLifetime(this.baseSpeed > 1.4F ? 26 + this.random.nextInt(7) : 20 + this.random.nextInt(8));
               this.gravity = this.baseSpeed > 1.4F ? 0.012F : 0.05F;
               this.friction = this.baseSpeed > 1.4F ? 0.988F : 0.91F;
            } else if (this.impactBurst) {
               this.setLifetime(28 + this.random.nextInt(8));
               this.gravity = -0.015F;
               this.friction = 0.83F;
            } else if (this.groundFlame) {
               this.setLifetime(24 + this.random.nextInt(10));
               this.gravity = -0.012F;
               this.friction = 0.81F;
            } else {
               this.setLifetime(this.baseSpeed > 1.4F ? 27 + this.random.nextInt(6) : (var5 <= 7 ? 17 : 20) + this.random.nextInt(6));
               this.gravity = this.baseSpeed > 1.4F ? 0.032F : 0.1F;
               this.friction = this.baseSpeed > 1.4F ? 0.981F : 0.89F;
            }
         } else {
            this.setLifetime(var5);
            this.gravity = -0.035F;
            this.friction = 0.91F;
         }

         this.hasPhysics = true;
         if (var5 >= 61 && var5 <= 73) {
            if (var5 < 70) {
               super.gravity = 0.026F;
               super.friction = 0.972F;
            } else {
               super.gravity = -0.012F;
               super.friction = 0.955F;
            }
         }

         this.setSize(0.12F, 0.12F);
         this.setSprite(
            ElectricBreathVisual.chooseSprite(
               DragonBreathEffects.sprites, this.random.nextInt(3) + (!var10 && !this.ember ? 0 : 3), 5, var3, var4, var5, var6, var9, var10, this.electric
            )
         );
         this.updateAppearance();
      }

      @Override
      public ParticleRenderType getRenderType() {
         return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
      }

      @Override
      protected int getLightColor(float var1) {
         return !this.luminous || this.ember && this.landedAge >= 0 ? super.getLightColor(var1) : 15728880;
      }

      @Override
      public void tick() {
         if (this.ember) {
            this.yd -= 0.014;
            this.xd *= 0.993;
            this.zd *= 0.993;
         } else if (this.coreJet) {
            if (this.age < 7) {
               this.xd = this.xd + this.dirX * 0.01;
               this.yd = this.yd + this.dirY * 0.01;
               this.zd = this.zd + this.dirZ * 0.01;
            } else if (this.age > 11) {
               this.yd -= 0.0045;
            }
         } else if (this.impactBurst) {
            this.yd = this.yd + 0.007 + Math.sin((double)((float)this.age + this.flickerPhase) * 0.34) * 0.0022;
            this.xd *= 0.965;
            this.zd *= 0.965;
         } else if (this.groundFlame) {
            this.yd = this.yd + 0.003 + Math.sin((double)((float)this.age + this.flickerPhase) * 0.3) * 0.0016;
            this.xd = this.xd + Math.sin((double)((float)this.age + this.flickerPhase) * 0.18) * 0.0022 + this.dirX * 0.0018;
            this.zd = this.zd + Math.cos((double)((float)this.age + this.flickerPhase) * 0.21) * 0.0022 + this.dirZ * 0.0018;
         } else if (this.flame && this.age > 7) {
            this.yd -= 0.004;
         }

         super.tick();
         if (this.flame && this.baseSpeed > 1.4F && this.onGround) {
            this.xd *= 0.68;
            this.zd *= 0.68;
         }

         if (this.ember && this.onGround) {
            if (this.landedAge < 0) {
               this.landedAge = this.age;
               this.lifetime = Math.min(this.lifetime, this.age + 13);
            }

            this.xd *= 0.45;
            this.zd *= 0.45;
            this.yd = 0.0;
         }

         this.oRoll = this.roll;
         this.roll = this.roll + this.spin;
         if (super.age == 16 && this.flame && this.baseSpeed > 1.4F && (int)(this.flickerPhase * 11.0F) % 3 == 0) {
            this.setSprite(ElectricBreathVisual.get(DragonBreathEffects.sprites, 8, 22, this.electric));
         }

         this.updateAppearance();
      }

      private void updateAppearance() {
         float var1 = Math.min(1.0F, (float)this.age / (float)Math.max(1, this.lifetime));
         float var2 = (float)Math.sin((double)((float)this.age * this.flickerSpeed + this.flickerPhase));
         if (this.ember) {
            float var12 = this.landedAge < 0 ? 1.0F : clamp(1.0F - (float)(this.age - this.landedAge) / 13.0F);
            float var16 = 1.0F - 0.42F * var1;
            this.quadSize = this.size * (0.9F + 0.16F * var2) * (0.68F + 0.32F * var12);
            this.setAlpha(this.opacity * var16 * var12);
            this.setColor(
               channel(this.color, this.endColor, 16, 0.7F * var1),
               channel(this.color, this.endColor, 8, 0.7F * var1),
               channel(this.color, this.endColor, 0, 0.7F * var1)
            );
         } else if (this.flame) {
            if (this.coreJet) {
               float var11 = smooth(clamp(var1 / 0.12F));
               float var15 = 1.0F - smooth(clamp((var1 - 0.66F) / 0.34F));
               float var19 = 0.52F + 0.38F * smooth(clamp((var1 - 0.05F) / 0.32F));
               float var22 = 1.0F + 0.03F * var2 + 0.02F * (float)Math.sin((double)this.age * 0.69 + (double)this.flickerPhase * 1.4);
               this.quadSize = this.size * var19 * (0.35F + 0.65F * var15) * var22;
               this.setAlpha(this.opacity * (0.76F + 0.24F * var11) * var15);
               float var25 = smooth(clamp(var1 * 0.58F));
               this.setColor(
                  channel(this.color, this.endColor, 16, var25), channel(this.color, this.endColor, 8, var25), channel(this.color, this.endColor, 0, var25)
               );
            } else if (this.impactBurst) {
               float var10 = smooth(clamp(var1 / 0.1F));
               float var14 = 1.0F - smooth(clamp((var1 - 0.58F) / 0.42F));
               float var18 = 0.62F + 0.62F * smooth(clamp(var1 / 0.4F));
               float var21 = 1.0F + 0.08F * var2 + 0.04F * (float)Math.sin((double)this.age * 0.82 + (double)this.flickerPhase * 1.7);
               this.quadSize = this.size * var18 * (0.38F + 0.62F * var14) * var21;
               this.setAlpha(this.opacity * (0.68F + 0.32F * var10) * var14);
               float var24 = smooth(clamp(var1 * 0.82F));
               this.setColor(
                  channel(this.color, this.endColor, 16, var24), channel(this.color, this.endColor, 8, var24), channel(this.color, this.endColor, 0, var24)
               );
            } else if (this.groundFlame) {
               float var9 = smooth(clamp(var1 / 0.11F));
               float var13 = 1.0F - smooth(clamp((var1 - 0.63F) / 0.37F));
               float var17 = 0.74F + 0.48F * smooth(clamp(var1 / 0.34F));
               float var20 = 1.0F + 0.095F * var2 + 0.05F * (float)Math.sin((double)this.age * 0.76 + (double)this.flickerPhase * 1.9);
               this.quadSize = this.size * var17 * (0.36F + 0.64F * var13) * var20;
               this.setAlpha(this.opacity * (0.6F + 0.4F * var9) * var13);
               float var23 = smooth(clamp(var1 * 0.78F));
               this.setColor(
                  channel(this.color, this.endColor, 16, var23), channel(this.color, this.endColor, 8, var23), channel(this.color, this.endColor, 0, var23)
               );
            } else {
               float var8 = smooth(clamp(var1 / 0.13F));
               float var4 = 1.0F - smooth(clamp((var1 - 0.56F) / 0.44F));
               float var5 = 0.67F + 0.42F * smooth(clamp(var1 / 0.35F));
               float var6 = 1.0F + 0.038F * var2 + 0.026F * (float)Math.sin((double)this.age * 0.77 + (double)this.flickerPhase * 1.8);
               this.quadSize = this.size * var5 * (0.34F + 0.66F * var4) * var6;
               this.setAlpha(this.opacity * (0.55F + 0.45F * var8) * var4);
               float var7 = smooth(clamp(var1 * 0.84F));
               this.setColor(
                  channel(this.color, this.endColor, 16, var7), channel(this.color, this.endColor, 8, var7), channel(this.color, this.endColor, 0, var7)
               );
            }
         } else {
            float var3 = 1.0F - smooth(clamp((var1 - 0.56F) / 0.44F));
            this.quadSize = this.size * (0.84F + var1 * 0.48F) * (0.62F + var3 * 0.38F);
            this.setAlpha(this.opacity * var3);
            this.setColor(
               channel(this.color, this.endColor, 16, var1), channel(this.color, this.endColor, 8, var1), channel(this.color, this.endColor, 0, var1)
            );
         }
      }

      private static float clamp(float var0) {
         return Math.max(0.0F, Math.min(1.0F, var0));
      }

      private static float smooth(float var0) {
         return var0 * var0 * (3.0F - 2.0F * var0);
      }

      private static float channel(int var0, int var1, int var2, float var3) {
         int var4 = var0 >> var2 & 0xFF;
         int var5 = var1 >> var2 & 0xFF;
         return ((float)var4 + (float)(var5 - var4) * var3) / 255.0F;
      }

      @Override
      public void render(VertexConsumer var1, Camera var2, float var3) {
         if ((this.flame || super.lifetime == 61) && this.baseSpeed > 1.4F) {
            super.roll = DragonBreathV10Sprites.projectedRoll(super.xd, super.yd, super.zd, var2, super.roll);
            super.oRoll = super.roll;
         }

         super.render(var1, var2, var3);
      }
   }
}
