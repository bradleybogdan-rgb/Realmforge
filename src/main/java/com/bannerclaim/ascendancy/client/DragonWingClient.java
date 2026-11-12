package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Predicts the same per-tick DragonWingPhysics result used by the server.
 * This prevents waiting for late velocity corrections during a bank/dive.
 * Never teleports the player and never edits blocks.
 */
final class DragonWingClient {
    private static DragonWingPhysics.Mode previous=DragonWingPhysics.Mode.FOLDED;
    private DragonWingClient(){}
    static void tick(Minecraft mc){
        var player=mc.player;
        if(player==null || ClientProgress.snapshot()==null ||
                !"dragonborn".equals(ClientProgress.snapshot().primary())){
            previous=DragonWingPhysics.Mode.FOLDED;
            return;
        }
        Vec3 movement=player.getDeltaMovement();
        boolean wet=player.isInWaterOrBubble()||player.isInLava();
        boolean flying=player.isFallFlying()||player.getAbilities().flying;
        boolean canWing=DragonWingPhysics.canDeploy(true,ClientProgress.owns("db_wings"),
            player.onGround(),wet,flying,player.isPassenger(),player.isSpectator());
        // Claws must not secretly depend on wings being purchased first.
        boolean grip=ClientProgress.owns("db_talons")&&player.isShiftKeyDown()
            &&player.horizontalCollision && !player.onGround() && !wet && !flying
            && !player.isPassenger() && !player.isSpectator() && movement.y<0;
        if(!canWing&&!grip){previous=DragonWingPhysics.Mode.FOLDED;return;}
        boolean falling=movement.y< -0.075;
        boolean manual=canWing&&player.isShiftKeyDown();
        boolean gliding=canWing&&ClientProgress.owns("db_glide")
            &&movement.horizontalDistanceSqr()>0.03;
        if(!grip&&!falling){previous=DragonWingPhysics.Mode.FOLDED;return;}
        if(!grip&&!manual&&!gliding){previous=DragonWingPhysics.Mode.FOLDED;return;}
        Vec3 look=player.getLookAngle();
        var next=DragonWingPhysics.advance(manual||gliding,gliding,grip,
            movement.x,movement.y,movement.z,look.x,look.y,look.z);
        if(!next.stabilized()){previous=DragonWingPhysics.Mode.FOLDED;return;}
        player.setDeltaMovement(next.motion().x(),next.motion().y(),next.motion().z());
        player.fallDistance=0;
        // Minimal visual anticipation; the final animated wing rig comes later.
        if(next.mode()==DragonWingPhysics.Mode.GLIDING && player.tickCount%12==0 && mc.level!=null)
            mc.level.addParticle(ParticleTypes.CLOUD,
                player.getX(),player.getY()+0.5,player.getZ(),0.0,-0.012,0.0);
        previous=next.mode();
    }
}
