package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Client-side hit burst occurs when the first golden jet particles reach terrain. */
public final class DragonBreathV5Impact {
    private DragonBreathV5Impact() { }
    public static boolean hasArrived(int visualTicks, double distance) {
        return visualTicks >= DragonBreathV5Timing.travelTicks(distance);
    }
    public static void spillOnArrival(DragonCompanion dragon, ClientLevel level,
                                      BlockHitResult hit, Vec3 aim,
                                      DragonBreathEffects.Palette palette,
                                      CompanionBreath.Kind kind, boolean trained, int visualTicks) {
        if (kind == CompanionBreath.Kind.FIRE) {
            double distance = CompanionBreath.mouth(dragon).distanceTo(hit.getLocation());
            if (!hasArrived(visualTicks, distance)) return;
        }
        DragonBreathEffects.spill(dragon, level, hit, aim, palette, kind, trained);
    }
}
