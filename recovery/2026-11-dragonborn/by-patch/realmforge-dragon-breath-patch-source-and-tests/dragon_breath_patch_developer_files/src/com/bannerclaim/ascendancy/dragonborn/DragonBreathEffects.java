package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.phys.Vec3;

// Build-only outer skeleton. The original DragonBreathEffects.class is kept intact.
public final class DragonBreathEffects {
    private static SpriteSet sprites;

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
        private final float flickerPhase;
        private final float flickerSpeed;
        private int landedAge = -1;

        Plume(ClientLevel level, Vec3 point, Vec3 velocity, float size, int lifetime,
              int color, int endColor, float opacity, boolean luminous, boolean flame) {
            super(level, point.x, point.y, point.z);
            this.size = size;
            this.color = color;
            this.endColor = endColor;
            this.opacity = opacity;
            this.luminous = luminous;
            this.flame = flame;
            this.ember = luminous && !flame && size <= 0.28f && lifetime >= 50;
            this.groundFlame = flame && lifetime >= 10 && velocity.lengthSqr() < 0.40;
            this.flickerPhase = random.nextFloat() * 6.2831855f;
            this.flickerSpeed = 0.28f + random.nextFloat() * 0.21f;
            this.spin = (random.nextFloat() - 0.5f) * (ember ? 0.13f : groundFlame ? 0.075f : 0.23f);
            this.roll = this.oRoll = random.nextFloat() * 6.2831855f;
            this.setParticleSpeed(velocity.x, velocity.y, velocity.z);
            if (ember) {
                // Remaining suspended embers survive after the breath has stopped.
                this.setLifetime(300);
                this.gravity = 0.50f;
                this.friction = 0.975f;
            } else if (flame) {
                int spread = groundFlame ? 7 : 5;
                this.setLifetime((groundFlame ? 22 : lifetime <= 7 ? 16 : 19) + random.nextInt(spread));
                this.gravity = groundFlame ? -0.02f : 0.16f;
                this.friction = groundFlame ? 0.78f : 0.87f;
            } else {
                this.setLifetime(lifetime);
                this.gravity = -0.035f;
                this.friction = 0.91f;
            }
            this.hasPhysics = true;
            this.setSize(0.12f, 0.12f);
            // Ember particles borrow the smallest fire textures, smoke uses smoke sprites.
            this.setSprite(sprites.get(random.nextInt(3) + (flame || ember ? 3 : 0), 5));
            this.updateAppearance();
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            // Glowing embers dim naturally as they cool on the ground.
            if (luminous && (!ember || landedAge < 0)) return 15728880;
            return super.getLightColor(partialTick);
        }

        @Override
        public void tick() {
            if (ember) {
                // Do not kill cinders on ability-release. Let gravity/collisions govern them.
                this.yd -= 0.014;
                this.xd *= 0.993;
                this.zd *= 0.993;
            } else if (groundFlame) {
                // No looping keyframe reset: slowly rising, irregular flicker.
                this.yd += 0.004 + Math.sin((age + flickerPhase) * 0.37) * 0.0018;
                this.xd += Math.sin((age + flickerPhase) * 0.19) * 0.0025;
                this.zd += Math.cos((age + flickerPhase) * 0.23) * 0.0025;
            } else if (flame && age > 6) {
                this.yd -= 0.006;
            }
            super.tick();
            if (ember && this.onGround) {
                if (landedAge < 0) {
                    landedAge = age;
                    this.lifetime = Math.min(this.lifetime, age + 13);
                }
                this.xd *= 0.45;
                this.zd *= 0.45;
                this.yd = 0;
            }
            this.oRoll = this.roll;
            this.roll += this.spin;
            this.updateAppearance();
        }

        private void updateAppearance() {
            float t = Math.min(1.0f, age / (float) Math.max(1, lifetime));
            float shimmer = (float)Math.sin(age * flickerSpeed + flickerPhase);
            if (ember) {
                // Almost invisible while hot embers fall; they smolder, then fizzle on landing.
                float landingFade = landedAge < 0 ? 1.0f : clamp(1.0f - (age - landedAge) / 13f);
                float heatFade = 1.0f - 0.42f * t;
                this.quadSize = size * (0.90f + 0.16f * shimmer) * (0.68f + 0.32f * landingFade);
                this.setAlpha(opacity * heatFade * landingFade);
                this.setColor(channel(color, endColor, 16, 0.70f * t),
                              channel(color, endColor, 8, 0.70f * t),
                              channel(color, endColor, 0, 0.70f * t));
                return;
            }
            if (flame) {
                // A continuous envelope: bloom, nonperiodic flicker, then contract/fade.
                float birth = smooth(clamp(t / 0.13f));
                float fade = 1f - smooth(clamp((t - 0.54f) / 0.46f));
                float expansion = 0.73f + 0.42f * smooth(clamp(t / 0.35f));
                float pulse = 1.0f + (groundFlame ? 0.105f : 0.045f) * shimmer
                                  + 0.03f * (float)Math.sin(age * 0.77 + flickerPhase * 1.8);
                this.quadSize = size * expansion * (0.40f + 0.60f * fade) * pulse;
                this.setAlpha(opacity * (0.50f + 0.50f * birth) * fade);
                float thermal = smooth(clamp(t * 0.90f));
                this.setColor(channel(color, endColor, 16, thermal),
                              channel(color, endColor, 8, thermal),
                              channel(color, endColor, 0, thermal));
                return;
            }
            // Non-fire breath and smoke retain their original palette, with smooth fade-out.
            float fade = 1f - smooth(clamp((t - 0.56f) / 0.44f));
            this.quadSize = size * (0.84f + t * 0.48f) * (0.62f + fade * 0.38f);
            this.setAlpha(opacity * fade);
            this.setColor(channel(color, endColor, 16, t),
                          channel(color, endColor, 8, t),
                          channel(color, endColor, 0, t));
        }

        private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
        private static float smooth(float v) { return v * v * (3f - 2f * v); }
        private static float channel(int first, int last, int shift, float t) {
            int a = (first >> shift) & 255;
            int b = (last >> shift) & 255;
            return (a + (b - a) * t) / 255f;
        }
    }
}
