package com.bannerclaim;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Battlefield general's shared perception and regiment-level orders.
 *
 * Every registered regiment surveys ALL legal hostile bodies inside its own
 * physical battlefield, using several actual HYW soldiers as observers.
 * Reports are shared with allied regiments in the SAME battlefield only.
 * The general chooses ONE enemy force (or lone threat) for each AI regiment;
 * BannerAI then handles member-level fighting within that assigned force.
 *
 * No target is invented from a virtual simulation, no global world scan,
 * no block-penetrating sight and no entity teleportation. Called at the
 * existing 40-tick whole-battlefield scheduler cadence.
 */
final class RegimentBattlefieldGeneral {
    private RegimentBattlefieldGeneral(){}

    static final double SIGHT_RADIUS = BattlefieldMath.ENTRY_RADIUS;
    private static final double SIGHT_RADIUS_SQ = SIGHT_RADIUS * SIGHT_RADIUS;

    /** Only actual entities, never virtual strength or generated stand-ins. */
    static final class Force {
        final String key;
        final UUID owner;
        final List<UUID> roster;
        final boolean aiControlled,retreating,siegeObjective;
        Force(String key,UUID owner,Collection<UUID> roster,
                boolean aiControlled,boolean retreating,boolean siegeObjective){
            this.key=key;this.owner=owner;this.roster=List.copyOf(roster);
            this.aiControlled=aiControlled;this.retreating=retreating;
            this.siegeObjective=siegeObjective;
        }
    }

    static final class Contact {
        final String key;
        final Set<UUID> members=new LinkedHashSet<>();
        final double x,z;
        final boolean regiment;
        Contact(String key,LivingEntity observed,boolean regiment){
            this.key=key;this.regiment=regiment;
            this.x=observed.getX();this.z=observed.getZ();
        }
    }

    static final class SightReport {
        final Map<String,Map<String,Contact>> seenByRegiment=new LinkedHashMap<>();
        final Map<String,String> assignedEnemyForces=new LinkedHashMap<>();
        int observedHostileBodies,visibleHostileBodies,regimentsAssigned;
    }

    private static List<Mob> living(ServerLevel level,Force force){
        List<Mob> found=new ArrayList<>(force.roster.size());
        for(UUID id:force.roster){
            Entity entity=level.getEntity(id);
            if(entity instanceof Mob mob && mob.isAlive())found.add(mob);
        }
        return found;
    }

    /** Every other force's soldiers are still independent legal entities. */
    private static boolean hostile(MinecraftServer server,Mob scout,LivingEntity candidate){
        if(candidate==scout || !candidate.isAlive() || scout.isAlliedTo(candidate))return false;
        if(KingdomMobAllegiance.affiliated(server,candidate))
            return KingdomMobAllegiance.hostile(server,scout,candidate);
        return candidate instanceof Monster;
    }

    /** Actual block-ray sight; a fort wall and closed doorway block intelligence. */
    private static boolean visible(ServerLevel level,Mob observer,LivingEntity candidate){
        if(observer.distanceToSqr(candidate)>SIGHT_RADIUS_SQ)return false;
        if(!level.hasChunkAt(candidate.blockPosition()))return false;
        return level.clip(new ClipContext(observer.getEyePosition(),
            candidate.getEyePosition(),ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,observer)).getType()==HitResult.Type.MISS;
    }

    /** Four spread-out physical observers, not just the regiment leader. */
    private static boolean seenBy(ServerLevel level,List<Mob> scouts,LivingEntity enemy){
        int n=scouts.size();
        if(n==0)return false;
        for(int i=0;i<Math.min(4,n);i++){
            Mob scout=scouts.get(n==1?0:(i*(n-1))/Math.min(3,n-1));
            if(visible(level,scout,enemy))return true;
        }
        return false;
    }

    /**
     * Read-only sight report for the AI general. The same candidate collection
     * is shared by all regiments in the zone (one entity query per battlefield).
     * Membership is NOT inferred from species: all ownership is live diplomacy.
     */
    static SightReport observe(ServerLevel level,int centerX,int centerZ,
            Collection<Force> forces) {
        SightReport result=new SightReport();
        MinecraftServer server=level.getServer();
        Map<String,List<Mob>> observers=new LinkedHashMap<>();
        Map<UUID,String> forceOf=new HashMap<>();
        for(Force force:forces){
            observers.put(force.key,living(level,force));
            for(UUID id:force.roster)forceOf.put(id,force.key);
        }
        var bounds=new AABB(centerX-SIGHT_RADIUS,level.getMinBuildHeight(),centerZ-SIGHT_RADIUS,
            centerX+SIGHT_RADIUS,level.getMaxBuildHeight(),centerZ+SIGHT_RADIUS);
        List<LivingEntity> candidates=level.getEntitiesOfClass(LivingEntity.class,bounds,
            entity->entity.isAlive() && !entity.isSpectator());
        // Unaffiliated animals, neutrals and civilian villagers are never
        // promoted to enemies by location or by their entity type namespace.
        for(Force force:forces){
            Map<String,Contact> sightings=new LinkedHashMap<>();
            List<Mob> scouts=observers.get(force.key);
            if(scouts.isEmpty()){
                result.seenByRegiment.put(force.key,sightings);
                continue;
            }
            Mob authority=scouts.get(0);
            for(LivingEntity enemy:candidates){
                if(!hostile(server,authority,enemy))continue;
                result.observedHostileBodies++;
                if(!seenBy(level,scouts,enemy))continue;
                result.visibleHostileBodies++;
                String opposingForce=forceOf.get(enemy.getUUID());
                boolean wholeRegiment=opposingForce!=null && !opposingForce.equals(force.key);
                String key=wholeRegiment?opposingForce:"unit:"+enemy.getUUID();
                Contact contact=sightings.computeIfAbsent(key,
                    unused->new Contact(key,enemy,wholeRegiment));
                if(wholeRegiment){
                    // Spotting one soldier identifies the physical formation;
                    // engagement remains limited to its living, lawful targets.
                    for(Force other:forces)if(other.key.equals(opposingForce))
                        contact.members.addAll(other.roster);
                }else contact.members.add(enemy.getUUID());
            }
            result.seenByRegiment.put(force.key,sightings);
        }
        return result;
    }

    /**
     * The AI general, not soldiers' free-roaming target selectors, chooses
     * opposing regiments. Allied scouts contribute observations. Reassigning
     * is bounded to the existing battlefield refresh, not every entity tick.
     */
    static SightReport command(ServerLevel level,int x,int z,Collection<Force> forces){
        SightReport report=observe(level,x,z,forces);
        MinecraftServer server=level.getServer();
        Map<String,Integer> commitments=new HashMap<>();
        for(Force own:forces){
            if(!own.aiControlled)continue; // Human staff retain their orders.
            if(own.retreating){
                BannerAI.generalAssignment(own.key,List.of(),null,false);
                continue;
            }
            List<Mob> members=living(level,own);
            if(members.isEmpty())continue;
            Mob scout=members.get(0);
            // A report belongs to the allied military side, but never grants
            // permission to attack a neutral target after diplomacy changes.
            Map<String,Contact> available=new LinkedHashMap<>();
            for(Force spotter:forces){
                if(!spotter.owner.equals(own.owner)
                    && !DiplomacyManager.alliedOwners(server,own.owner,spotter.owner))continue;
                for(Contact reportContact:report.seenByRegiment
                    .getOrDefault(spotter.key,Map.of()).values())
                    available.putIfAbsent(reportContact.key,reportContact);
            }
            Contact chosen=null;
            double best=Double.POSITIVE_INFINITY;
            for(Contact contact:available.values()){
                // Recheck permission from the receiving regiment's own side.
                Entity target=null;
                for(UUID id:contact.members){
                    Entity candidate=level.getEntity(id);
                    if(candidate instanceof LivingEntity living && hostile(server,scout,living)){
                        target=candidate;break;
                    }
                }
                if(target==null)continue;
                double distance=Math.hypot(scout.getX()-contact.x,scout.getZ()-contact.z);
                double score=distance + commitments.getOrDefault(contact.key,0)*14.0
                    + (contact.regiment?0:16.0);
                if(score<best){best=score;chosen=contact;}
            }
            if(chosen==null){
                BannerAI.generalAssignment(own.key,List.of(),null,false);
                continue;
            }
            commitments.merge(chosen.key,1,Integer::sum);
            report.assignedEnemyForces.put(own.key,chosen.key);
            // The general orders the FORMATION toward the enemy formation.
            // An active siege-banner objective still takes positional priority.
            BannerAI.generalAssignment(own.key,chosen.members,
                new Vec3(chosen.x,scout.getY(),chosen.z),!own.siegeObjective);
            report.regimentsAssigned++;
        }
        return report;
    }
}
