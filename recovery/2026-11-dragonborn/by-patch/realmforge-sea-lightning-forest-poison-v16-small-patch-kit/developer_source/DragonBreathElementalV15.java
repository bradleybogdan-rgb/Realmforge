package com.bannerclaim.ascendancy.dragonborn;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Client-only water and gas visual emitters for Realmforge Dragonborn.
 * V16: forest POISON uses more opaque billowing gas; sea STORM routes to instantaneous
 * lightning mesh geometry, no traveling storm particle spray.
 * No damage, targeting, or status logic is changed here.
 */
public final class DragonBreathElementalV15 {
    private static final double TAU = Math.PI * 2.0;
    private static final double RANGE = 48.0;
    private static final double FRONT_SPEED = 3.1;
    private DragonBreathElementalV15() {}

    public static void emit(DragonCompanion dragon, ClientLevel level, Vec3 aim,
                            int ticks, boolean trained, CompanionBreath.Kind kind) {
        if (dragon == null || level == null || aim.lengthSqr() < 0.01 || ticks <= 0) return;
        if (kind == CompanionBreath.Kind.STORM) {
            DragonBreathLightningV16.emit(dragon, level, aim, ticks);
            return;
        }
        // V16 corrects the elemental species mapping: POISON belongs to forest dragons.
        if (kind != CompanionBreath.Kind.POISON) return;
        final boolean water = false;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Vec3 axis = aim.normalize();
        Vec3 mouth = CompanionBreath.mouth(dragon);
        Vec3 side = CompanionBreath.crosswind(axis).normalize();
        if (side.lengthSqr() < 0.001) side = new Vec3(1, 0, 0);
        Vec3 up = side.cross(axis).normalize();
        double rhythm = Math.sin(dragon.tickCount * (water ? 0.23 : 0.17) + (water ? 0.2 : 1.0));
        double slow = Math.sin(dragon.tickCount * .071 + (water ? 0.4 : 1.7));
        int count = (water ? 40 : 44) + (int)Math.round(3.3 * rhythm + 2.0 * slow);

        for (int i = 0; i < count; i++) {
            boolean core = i < (water ? count * 0.62 : count * 0.43);
            double angle = rnd.nextDouble() * TAU;
            Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double radius = core ? (water ? 0.11 : 0.20) + rnd.nextDouble() * .17
                                 : (water ? 0.26 : 0.50) + rnd.nextDouble() * (water ? .36 : .55);
            double nozzle = (i + rnd.nextDouble()) / count * (water ? 3.1 : 2.5);
            Vec3 pos = mouth.add(axis.scale(nozzle)).add(radial.scale(radius * Math.sqrt(rnd.nextDouble())));
            double divergence = core ? (water ? .016 : .038) + rnd.nextDouble() * .022
                                     : (water ? .055 : .105) + rnd.nextDouble() * .075;
            Vec3 dir = axis.add(radial.scale(divergence)).normalize();
            double speed = core ? (water ? 3.48 : 2.43) + rnd.nextDouble() * (water ? .48 : .43)
                                : (water ? 2.68 : 1.72) + rnd.nextDouble() * (water ? .60 : .45);
            Vec3 vel = dir.scale(speed);
            if (water) {
                int bright = core ? (rnd.nextBoolean() ? 0xC6F8FF : 0x73DEF6)
                                  : (rnd.nextBoolean() ? 0x4BB8E5 : 0x2376C7);
                int finish = core ? 0x56C7EC : 0x2766AF;
                float size = core ? 0.92f + rnd.nextFloat() * 0.42f : 0.78f + rnd.nextFloat() * .37f;
                // 61 = directional water stream; 62 = spray edge, independent of fire particles.
                DragonBreathEffects.plume(level,pos,vel,size,core ? 61 : 62,
                                          bright,finish,core ? .95f : .83f,false,false);
            } else {
                int color = core ? (rnd.nextBoolean() ? 0xB9DC67 : 0x86B94C)
                                 : (rnd.nextBoolean() ? 0x658B32 : 0x476E28);
                int fade = core ? 0x719342 : 0x314C24;
                float size = core ? 1.15f+rnd.nextFloat()*.55f : 1.30f+rnd.nextFloat()*.74f;
                // 71 = forward gas curl; 72 = thick diffuse, opaque-ish billow.
                DragonBreathEffects.plume(level,pos,vel,size,core ? 71 : 72,
                                          color,fade,core ? .985f : .95f,false,false);
            }
        }

        // A collision-rim forms only when the traveling front actually approaches terrain.
        BlockHitResult hit = CompanionBreath.trace(dragon,mouth,mouth.add(axis.scale(RANGE)));
        Vec3 surface = hit.getLocation();
        double distance = Math.min(RANGE,Math.sqrt(surface.subtract(mouth).lengthSqr()));
        double front = ticks * FRONT_SPEED;
        if (distance <= 3.0 || distance >= RANGE-.75 || front < distance - 3.0) return;
        int burst = water ? 19 : 23;
        for(int i=0;i<burst;i++) {
            double angle = rnd.nextDouble()*TAU;
            Vec3 radial=side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double shift = 0.20+rnd.nextDouble() * (water ? 1.65 : 2.40);
            Vec3 where=surface.add(axis.scale(-shift))
                              .add(radial.scale((water ? .42 : .88)+rnd.nextDouble()*(water ? 1.65 : 2.3)));
            Vec3 vel = (water ? new Vec3(0,.18+rnd.nextDouble()*.34,0) : new Vec3(0,.04+rnd.nextDouble()*.10,0))
                              .add(radial.scale((water ? .23 : .10)+rnd.nextDouble()*(water ? .25 : .09)));
            if (water) {
                DragonBreathEffects.plume(level,where,vel,.85f+rnd.nextFloat()*.70f,63,
                                          0x79DDF5,0x126FC0,.84f,false,false);
            } else {
                DragonBreathEffects.plume(level,where,vel,1.05f+rnd.nextFloat()*.89f,73,
                                          0xA5CF56,0x476624,.95f,false,false);
            }
        }
    }
}
