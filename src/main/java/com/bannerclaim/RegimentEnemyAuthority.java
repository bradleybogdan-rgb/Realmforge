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
    static LivingEntity nearest(ServerLevel level,Mob scout,java.util.Set<UUID> ownRoster){
        return nearest(level,scout,ownRoster,18,false);
    }
    /** One bounded query PER regiment, not per soldier. Campaign regiments
     * use this for an offensive combat commitment or defensive ally rescue.
     * This is physical tactical detection, separate from virtual kingdom
     * intelligence and the battlefield membership boundary. */
    static LivingEntity nearest(ServerLevel level,Mob scout,java.util.Set<UUID> ownRoster,
                                double radius,boolean onlyAggressors){
        if(!KingdomMobAllegiance.affiliated(level.getServer(),scout))return null;
        double best=radius*radius;
        LivingEntity chosen=null;
        for(LivingEntity other:level.getEntitiesOfClass(LivingEntity.class,
            new AABB(scout.getX()-radius,scout.getY()-12,scout.getZ()-radius,
                scout.getX()+radius,scout.getY()+12,scout.getZ()+radius),
            entity->entity.isAlive() && entity!=scout)){
            if(other instanceof Player || ownRoster.contains(other.getUUID())
                || scout.isAlliedTo(other))continue;
            // Existing diplomatic authorization remains authoritative.
            if(KingdomMobAllegiance.affiliated(level.getServer(),other)){
                if(!KingdomMobAllegiance.hostile(level.getServer(),scout,other))continue;
            }else if(!(other instanceof Monster))continue;
            if(onlyAggressors){
                if(!(other instanceof Mob enemy))continue;
                LivingEntity victim=enemy.getTarget();
                // Defensive behavior may respond to attackers of ANY allied
                // regiment, not just attackers of the current formation.
                if(victim==null||!victim.isAlive()
                    ||!(ownRoster.contains(victim.getUUID())
                        ||MobUnitBridge.allies(level.getServer(),scout,victim)))continue;
            }
            double distance=scout.distanceToSqr(other);
            if(distance<best){best=distance;chosen=other;}
        }
        return chosen;
    }
}
