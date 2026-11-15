package com.bannerclaim.ascendancy.dragonborn;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;

/** Server-safe storm crackling audio. Does not load client renderer classes. */
public final class DragonBreathStormV16 {
    private DragonBreathStormV16() {}
    public static java.util.List<BlockHitResult> impacts(DragonCompanion dragon,Vec3 mouth,Vec3 aim,CompanionBreath.Kind kind) {
        if (kind == CompanionBreath.Kind.STORM)
            return java.util.List.of(CompanionBreath.trace(dragon,mouth,mouth.add(aim.normalize().scale(48.0))));
        return CompanionBreath.impacts(dragon,mouth,aim);
    }
    public static boolean inBeam(Vec3 relative, Vec3 aim, CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.STORM) return CompanionBreath.inCone(relative,aim);
        double along=relative.x*aim.x+relative.y*aim.y+relative.z*aim.z;
        if (along < 0 || along>48) return false;
        double sideways=Math.max(0,relative.lengthSqr()-along*along);
        // Narrow electrical channel, not the old fire/poison cone.
        return sideways <= 4.0;
    }
    public static float amplify(float damage, CompanionBreath.Kind kind, long channelAge) {
        if (kind != CompanionBreath.Kind.STORM) return damage;
        return damage * (1f + .65f * (float)Math.min(1.0,Math.max(0,channelAge)/30.0));
    }
    public static SoundEvent pulseSound(CompanionBreath.Kind kind) {
        return kind == CompanionBreath.Kind.STORM ? SoundEvents.LIGHTNING_BOLT_IMPACT : SoundEvents.FIRECHARGE_USE;
    }
    public static void channelSound(DragonCompanion dragon,long age,CompanionBreath.Kind kind) {
        if (kind != CompanionBreath.Kind.STORM || dragon == null || age < 0) return;
        if (age == 0) dragon.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.15f, 1.18f);
        else if (age % 8 == 0) dragon.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, .40f, 1.0f+(age%5)*.06f);
    }
}
