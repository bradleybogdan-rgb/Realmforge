package com.bannerclaim.ascendancy.dragonborn;

import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Real world lighting through LambDynamicLights 4.5+ custom-behavior API.
 * Client-only and optional: this class is NEVER loaded unless LDL initializes its entrypoint.
 * Up to 9 sources per breathing dragon, not one source per fire particle.
 */
final class DragonBreathLdlLighting implements DragonBreathLightBridge.LightingSink {
    private static final int SOURCE_COUNT = 9;
    private static final double RANGE = 48.0;
    private static final double FRONT_SPEED = 3.1; // matches V5's visible jet arrival estimate
    private static final int MAX_ACTIVE_DRAGONS = 12;

    private final DynamicLightBehaviorManager manager;
    private final Map<DragonCompanion, LightRig> rigs = new WeakHashMap<>();
    private ClientLevel activeLevel;

    DragonBreathLdlLighting(DynamicLightBehaviorManager manager) { this.manager = manager; }

    @Override
    public void pulse(DragonCompanion dragon, ClientLevel level, Vec3 aim, int ticks) {
        if (dragon == null || level == null || aim.lengthSqr() < 0.01) return;
        if (activeLevel != level) {
            // A dimension change must not leave old client light sources active.
            for (LightRig rig : rigs.values()) removeRig(rig);
            rigs.clear();
            activeLevel = level;
        }
        long now = level.getGameTime();
        LightRig rig = rigs.get(dragon);
        if (rig == null || rig.isExpired()) {
            if (rig != null) removeRig(rig);
            // Bound lighting cost in battles containing several dragon companies.
            if (rigs.size() >= MAX_ACTIVE_DRAGONS) pruneExpired();
            if (rigs.size() >= MAX_ACTIVE_DRAGONS) return;
            rig = new LightRig(level, manager);
            rigs.put(dragon, rig);
        }
        Vec3 origin = CompanionBreath.mouth(dragon);
        Vec3 axis = aim.normalize();
        Vec3 limit = origin.add(axis.scale(RANGE));
        BlockHitResult hit = CompanionBreath.trace(dragon, origin, limit);
        Vec3 impact = hit.getLocation();
        double distance = Math.min(RANGE, Math.sqrt(impact.subtract(origin).lengthSqr()));
        boolean hasImpact = distance < RANGE - 0.75;
        String species = dragon.survivalSpecies();
        boolean lightning = "dragonsurvival:sea_dragon".equals(species);
        double front = lightning ? distance : Math.min(distance, Math.max(0.3, ticks * FRONT_SPEED));
        Vec3 side = CompanionBreath.crosswind(axis);
        if (side.lengthSqr() > 0.001) side = side.normalize();
        else side = new Vec3(1,0,0);
        boolean arrived = hasImpact && (lightning || ticks * FRONT_SPEED >= distance - 1.5);

        // Elemental variants have subtler world lighting than fire. Gas has a faint
        // luminescent haze, water has soft reflected light, while fire remains unchanged.
        String dragonType = species;
        int muzzle = "dragonsurvival:forest_dragon".equals(dragonType) ? 8
                   : "dragonsurvival:sea_dragon".equals(dragonType) ? 15 : 15;
        int midBeam = lightning ? 15 : Math.max(5, muzzle - 1);
        int impactLight = lightning ? 15 : muzzle;
        int lingeringLight = lightning ? 12 : Math.max(4, muzzle - 3);
        // Five regularly spaced moving sources keep the entire visible breath column lit.
        // The furthest stream light follows the *arrived* front, never teleporting to target.
        rig.update(0, origin, muzzle, now, lightning ? 4 : 7, lightning ? 2 : 4);
        for (int i = 1; i <= 5; i++) {
            double ratio = i / 5.0;
            Vec3 lightAt = origin.add(axis.scale(front * ratio));
            rig.update(i, lightAt, midBeam, now, lightning ? 4 : 7, lightning ? 2 : 4);
        }
        if (arrived) {
            rig.update(6, impact.add(0, 0.35, 0), impactLight, now, lightning ? 5 : 12, lightning ? 3 : 8);
            rig.update(7, impact.add(side.scale(1.6)).add(0, 0.4, 0), lingeringLight, now, 155, 45);
            rig.update(8, impact.add(side.scale(-1.6)).add(0, 0.4, 0), lingeringLight, now, 155, 45);
        }
    }

    private void removeRig(LightRig rig) {
        for (PointLight p : rig.sources) manager.remove(p);
    }
    private void pruneExpired() {
        var iterator = rigs.entrySet().iterator();
        while (iterator.hasNext()) {
            LightRig rig = iterator.next().getValue();
            if (rig.isExpired()) {removeRig(rig); iterator.remove();}
        }
    }

    private static final class LightRig {
        final PointLight[] sources = new PointLight[SOURCE_COUNT];
        final boolean[] registered = new boolean[SOURCE_COUNT];
        final DynamicLightBehaviorManager manager;
        LightRig(ClientLevel level, DynamicLightBehaviorManager manager) {
            this.manager = manager;
            for (int i=0;i<sources.length;i++) sources[i] = new PointLight(level);
        }
        void update(int index, Vec3 pos, int strength, long now, int duration, int fadeTicks) {
            sources[index].refresh(pos, strength, now, duration, fadeTicks);
            if (!registered[index]) { manager.add(sources[index]); registered[index] = true; }
        }
        boolean isExpired() {
            for (PointLight p : sources) if (!p.isRemoved()) return false;
            return true;
        }
    }

    static final class PointLight implements DynamicLightBehavior {
        private final ClientLevel level;
        private Vec3 position = new Vec3(0, 0, 0);
        private int luminance;
        private long expiryTick = Long.MIN_VALUE;
        private long fadeBeginTick = Long.MIN_VALUE;
        private long observedTick = Long.MIN_VALUE;
        private boolean dirty = true;
        PointLight(ClientLevel level) { this.level = level; }

        void refresh(Vec3 position, int brightness, long now, int lifetime, int fadeTicks) {
            this.position = position;
            this.luminance = Math.max(0, Math.min(15, brightness));
            this.expiryTick = now + lifetime;
            this.fadeBeginTick = Math.max(now, this.expiryTick - fadeTicks);
            this.dirty = true;
        }
        private double effectiveBrightness(long now) {
            if (luminance <= 0 || now >= expiryTick) return 0;
            if (now <= fadeBeginTick) return luminance;
            long total = Math.max(1L, expiryTick - fadeBeginTick);
            return luminance * (expiryTick - now) / (double) total;
        }
        @Override
        public double lightAtPos(BlockPos pos, double falloffRatio) {
            double brightness = effectiveBrightness(level.getGameTime());
            if (brightness <= 0) return 0;
            double dx = pos.getX()+0.5-position.x;
            double dy = pos.getY()+0.5-position.y;
            double dz = pos.getZ()+0.5-position.z;
            double dist = Math.sqrt(dx*dx + dy*dy + dz*dz);
            // Mildly broader falloff reaches grass/terrain under the high jet.
            // Still finite, fades out, and never mutates blocks.
            return Math.max(0.0, Math.min(15.0, brightness - dist * falloffRatio * 0.80));
        }
        @Override
        public BoundingBox getBoundingBox() {
            return new BoundingBox((int)Math.floor(position.x), (int)Math.floor(position.y), (int)Math.floor(position.z),
                    (int)Math.floor(position.x)+1, (int)Math.floor(position.y)+1, (int)Math.floor(position.z)+1);
        }
        @Override
        public boolean hasChanged() {
            long now = level.getGameTime();
            if (dirty || (luminance > 0 && observedTick != now && now >= fadeBeginTick)) {
                observedTick = now;
                dirty = false;
                return true;
            }
            return false;
        }
        @Override
        public boolean isRemoved() {
            return Minecraft.getInstance().level != level || level.getGameTime() >= expiryTick;
        }
    }
}
