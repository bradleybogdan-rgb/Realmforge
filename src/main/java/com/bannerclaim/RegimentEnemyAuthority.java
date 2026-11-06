package com.bannerclaim;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Combat authorization adapter for *enlisted* ordinary/mixed-mod troops.
 * HYW troops remain authoritative for their own targets. No neutral/civilian
 * auto-aggro; players can only be attacked under separately authorized orders.
 */
final class RegimentEnemyAuthority {
    private RegimentEnemyAuthority(){}
    private static UUID owner(Entity e){
        UUID id=MobUnitBridge.owner(e);
        if(id==null && HywMobOrders.isHyw(e))id=HywMobOrders.owner(e);
        return id;
    }
    static LivingEntity nearest(ServerLevel level,Mob scout,java.util.Set<UUID> ownRoster){
        UUID ours=owner(scout);
        if(ours==null)return null;
        double best=18.0*18.0;
        LivingEntity chosen=null;
        // One bounded scan per regiment acquisition window, not one per soldier.
        for(LivingEntity other:level.getEntitiesOfClass(LivingEntity.class,
            new AABB(scout.getX()-18,scout.getY()-6,scout.getZ()-18,
                scout.getX()+18,scout.getY()+8,scout.getZ()+18),
            entity->entity.isAlive() && entity!=scout)){
            if(other instanceof Player || ownRoster.contains(other.getUUID())
                || scout.isAlliedTo(other))continue;
            UUID theirs=owner(other);
            // Missing HYW owner metadata is NOT permission to attack a soldier.
            if(theirs==null && HywMobOrders.isHyw(other))continue;
            if(theirs!=null && (ours.equals(theirs)
                || DiplomacyManager.alliedOwners(level.getServer(),ours,theirs)
                || !DiplomacyManager.hostileOwners(level.getServer(),ours,theirs)))continue;
            if(theirs==null && !(other instanceof Monster))continue;
            double distance=scout.distanceToSqr(other);
            if(distance<best){best=distance;chosen=other;}
        }
        return chosen;
    }
}
