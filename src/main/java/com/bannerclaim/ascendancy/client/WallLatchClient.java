package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.WallLatchPhysics;
import com.bannerclaim.ascendancy.ability.WallLatchRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Local predicted grip. The Minecraft client owns ordinary player movement;
 * server-side velocity changes alone won't hold the player on a wall.
 */
final class WallLatchClient {
    private static boolean attached;
    private static int suppressUntil;
    private static double anchorY;
    static void tick(Minecraft mc) {
        var player=mc.player;
        if(player==null||mc.screen!=null||ClientProgress.snapshot()==null
                ||!"vampire".equals(ClientProgress.snapshot().primary())) {
            attached=false;suppressUntil=0;return;
        }
        Vec3 motion=player.getDeltaMovement();
        // After a freshly cast leap, do not grab the same wall while the
        // launching impulse is still active, even if Sneak is held down.
        if(motion.horizontalDistance()>.62||motion.y>.42) {
            attached=false;
            suppressUntil=player.tickCount+12;
            return;
        }
        if(player.tickCount<suppressUntil){attached=false;return;}
        boolean valid=WallLatchPhysics.eligible(player.isShiftKeyDown(),!player.onGround(),
                WallLatchRuntime.nextToWall(player),player.isPassenger(),player.isInWater(),
                ClientProgress.owns("mod_predators_leap__wall_latch")&&!player.isFallFlying());
        if(!valid){attached=false;return;}
        if(!attached) {
            attached=true;
            anchorY=player.getY();
        }
        player.setPos(player.getX(),anchorY,player.getZ());
        player.setDeltaMovement(motion.x*.25,WallLatchPhysics.verticalSpeed(0,0,motion.y),motion.z*.25);
        player.fallDistance=0;
    }
    private WallLatchClient() { }
}
