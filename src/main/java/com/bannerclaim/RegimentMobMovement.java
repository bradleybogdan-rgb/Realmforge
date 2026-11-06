package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Movement adapter only: the shared regiment owns order, slot, route and tactical posture.
 * Native species controls remain the attack/animation/flight authority.
 */
final class RegimentMobMovement {
    private RegimentMobMovement(){}
    static void followFlying(ServerLevel level,Mob mob,double x,double z){
        MobUnitBridge.followRegimentSlot(level,mob,x,z);
    }
    static void followLarge(ServerLevel level,Mob mob,double x,double z,boolean refresh){
        BlockPos point=BlockPos.containing(x,mob.getY(),z);
        if(!level.hasChunkAt(point))return;
        int y=RegimentGroundHeight.near(level,point.getX(),point.getZ(),mob.getY());
        if(y==Integer.MIN_VALUE || Math.abs(y-mob.getY())>4.0)return;
        // Bounding boxes wider than the 1.4-block infantry grid must not be shoved
        // through nearby ranks; their native navigator is refreshed at most 1/20 ticks.
        // Still only one strategic route, target formation and tactical controller.
        if(refresh && mob.distanceToSqr(x,y,z)>1.5*1.5)
            mob.getNavigation().moveTo(x,y,z,1.0);
        if(mob.distanceToSqr(x,y,z)<1.5*1.5)mob.getNavigation().stop();
    }
}
