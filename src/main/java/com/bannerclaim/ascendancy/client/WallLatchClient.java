package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ability.WallLatchPhysics;
import com.bannerclaim.ascendancy.ability.WallLatchRuntime;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Local predicted grip. The Minecraft client owns ordinary player movement;
 * server-side velocity changes alone won't hold the player on a wall.
 */
final class WallLatchClient {
    private static boolean attached;
    private static int elapsed;
    private static int regripCooldown;
    private static double anchorY;
    static void tick(Minecraft mc) {
        var player=mc.player;
        if(player==null || mc.screen!=null || ClientProgress.snapshot()==null ||
                !"vampire".equals(ClientProgress.snapshot().primary())) {
            attached=false; elapsed=0;regripCooldown=0;return;
        }
        boolean valid=WallLatchPhysics.eligible(player.isShiftKeyDown(),!player.onGround(),
                WallLatchRuntime.nextToWall(player),player.isPassenger(),player.isInWater(),
                ClientProgress.owns("mod_predators_leap__wall_latch") && ClientProgress.snapshot().blood()>0
                    && !player.isFallFlying());
        int ranks=VampireAugments.level(ClientProgress.unlockedSet(),"predators_leap","duration");
        if(!valid) {
            if(attached){
                regripCooldown=40;
                if(!player.isShiftKeyDown()&&!player.onGround()){
                    Vec3 v=player.getDeltaMovement(),away=player.getLookAngle();
                    player.setDeltaMovement(v.x-away.x*.28,Math.max(v.y,.39),v.z-away.z*.28);
                }
            } else if(regripCooldown>0)regripCooldown--;
            attached=false; elapsed=0;return;
        }
        if(!attached) {
            attached=true;
            anchorY=player.getY();
            elapsed=regripCooldown>0?WallLatchPhysics.holdTicks(ranks):0;
        }
        regripCooldown=0;
        Vec3 motion=player.getDeltaMovement();
        boolean holding=elapsed<WallLatchPhysics.holdTicks(ranks);
        if(holding)player.setPos(player.getX(),anchorY,player.getZ());
        double y=holding?0:WallLatchPhysics.verticalSpeed(elapsed,ranks,motion.y);
        elapsed++;
        player.setDeltaMovement(motion.x*.72,y,motion.z*.72);
        player.fallDistance=0;
    }
    private WallLatchClient() { }
}
