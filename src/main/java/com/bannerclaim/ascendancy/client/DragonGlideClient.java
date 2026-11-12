package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.DragonGlidePhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Client movement prediction. Vanilla crouching replicates to the server; both
 * sides run identical pure motion rules so a glide does not rubber-band.
 * No artificial client-side teleportation and no unloaded chunk access.
 */
final class DragonGlideClient {
    private DragonGlideClient() {}
    static void tick(Minecraft mc) {
        var player=mc.player;
        if(player==null || ClientProgress.snapshot()==null
                || !"dragonborn".equals(ClientProgress.snapshot().primary()))return;
        Vec3 velocity=player.getDeltaMovement();
        boolean active=DragonGlidePhysics.eligible(
            true,ClientProgress.owns("db_wings"),player.isShiftKeyDown(),
            !player.onGround() && velocity.y < -0.05,
            player.isPassenger(),player.isInWater()||player.isInLava(),
            player.isFallFlying(),player.getAbilities().flying||player.isSpectator());
        if(!active)return;
        boolean grip=ClientProgress.owns("db_talons")&&player.horizontalCollision;
        Vec3 look=player.getLookAngle();
        var motion=DragonGlidePhysics.step(velocity.x,velocity.y,velocity.z,
            look.x,look.y,look.z,ClientProgress.owns("db_glide"),grip);
        if(!motion.active())return;
        player.setDeltaMovement(motion.x(),motion.y(),motion.z());
        if(DragonGlidePhysics.safeLanding(motion.y()))player.fallDistance=0;
    }
}
