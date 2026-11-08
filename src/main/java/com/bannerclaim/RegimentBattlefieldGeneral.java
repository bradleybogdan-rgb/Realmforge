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
 * ONE commander surveys the whole battlefield on the existing 40-tick
 * zone scheduler. Actual soldiers act as eye positions, not AI planners:
 * the commander pools allied sight, discovers every visible legal threat,
 * assigns an enemy force to each NPC regiment, and distributes soldier
 * attack targets. BannerAI only executes orders, formation and locomotion.
 *
 * No target is invented from a virtual simulation, no global world scan,
 * no block-penetrating sight and no entity teleportation. Called at the
 * existing 40-tick whole-battlefield scheduler cadence.
 */
final class RegimentBattlefieldGeneral {
    private RegimentBattlefieldGeneral(){}

    // The field is 8 chunks in radius, thus two opposite edges are 16
    // chunks apart. An unblocked field-wide view may span that diameter.
    static final int MAX_ROUTE_SEARCHES_PER_TICK=4;
    private static int routeCursor;
    private static long routedSearchSlices;
    private static int pendingRouteSearches;

    /**
     * All battlefield paths advance through ONE global bounded scheduler.
     * A* still computes one terrain-safe formation centerline per different
     * destination, not one per soldier. At most four 80-node search slices
     * run per server tick, regardless of battlefield or regiment count.
     * Round-robin avoids starving a rear regiment during large sieges.
     */
    static void advancePaths(java.util.List<RegimentSharedTerrainPlanner.Search> searches){
        pendingRouteSearches=searches.size();
        if(searches.isEmpty())return;
        int count=Math.min(MAX_ROUTE_SEARCHES_PER_TICK,searches.size());
        int start=Math.floorMod(routeCursor,searches.size());
        for(int i=0;i<count;i++){
            var search=searches.get((start+i)%searches.size());
            if(!search.complete){search.tick();routedSearchSlices++;}
        }
        routeCursor=(start+count)%searches.size();
    }

    static String pathBudgetStatus(){
        return ",battlefield_path_searches_pending="+pendingRouteSearches
            +",battlefield_path_slices="+routedSearchSlices
            +",battlefield_max_searches_per_tick="+MAX_ROUTE_SEARCHES_PER_TICK;
    }

    static final double SIGHT_RADIUS = BattlefieldMath.ENTRY_RADIUS*2;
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
        final Map<String,Map<String,Contact>> seenBySide=new LinkedHashMap<>();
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
        // Never force-load unobserved intermediate chunks just to find an
        // enemy. The real physical battlefield is the only source of sight.
        Vec3 from=observer.getEyePosition(),to=candidate.getEyePosition();
        int checks=Math.max(1,(int)Math.ceil(from.distanceTo(to)/4.0));
        for(int i=0;i<=checks;i++){
            double t=i/(double)checks;
            int cx=(int)Math.floor(from.x+(to.x-from.x)*t)>>4;
            int cz=(int)Math.floor(from.z+(to.z-from.z)*t)>>4;
            if(!level.hasChunk(cx,cz))return false;
        }
        return level.clip(new ClipContext(from,
            to,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,observer)).getType()==HitResult.Type.MISS;
    }

    /**
     * Shared visibility through real eyes: sample several members of EVERY
     * allied force. No regiment performs detection or runs a target scan.
     * A wall blocks the report even if the opponent is inside the battlezone.
     */
    private static boolean seenBy(ServerLevel level,List<Mob> sharedObservers,LivingEntity enemy){
        for(Mob eye:sharedObservers)
            if(visible(level,eye,enemy))return true;
        return false;
    }

    /**
     * ONE entity query and ONE side-level report per distinct commander side.
     * An allied regiment contributes physical sight, but does not own the
     * detection logic. Reports cover every enemy visible anywhere in the zone,
     * not just those close to one regiment's virtual center.
     */
    static SightReport observe(ServerLevel level,int centerX,int centerZ,
            Collection<Force> forces) {
        SightReport result=new SightReport();
        MinecraftServer server=level.getServer();
        Map<String,List<Mob>> loaded=new LinkedHashMap<>();
        Map<UUID,String> forceOf=new HashMap<>();
        for(Force force:forces){
            loaded.put(force.key,living(level,force));
            for(UUID id:force.roster)forceOf.put(id,force.key);
        }
        // Only targets physically inside this battlefield can be reported.
        // The 256-block sight reach above covers the diameter, not extra zones.
        double field=BattlefieldMath.ENTRY_RADIUS;
        var bounds=new AABB(centerX-field,level.getMinBuildHeight(),centerZ-field,
            centerX+field,level.getMaxBuildHeight(),centerZ+field);
        List<LivingEntity> candidates=level.getEntitiesOfClass(LivingEntity.class,bounds,
            entity->entity.isAlive() && !entity.isSpectator());
        Set<UUID> processedOwners=new HashSet<>();
        for(Force own:forces){
            if(!processedOwners.add(own.owner))continue;
            List<Mob> eyes=new ArrayList<>();
            for(Force ally:forces)if(ally.owner.equals(own.owner)
                ||DiplomacyManager.alliedOwners(server,own.owner,ally.owner)){
                List<Mob> troops=loaded.get(ally.key);
                int n=troops.size();
                // Three representative soldiers from EACH allied formation.
                for(int i=0;i<Math.min(3,n);i++)
                    eyes.add(troops.get(n==1?0:(i*(n-1))/Math.min(2,n-1)));
            }
            Map<String,Contact> sightings=new LinkedHashMap<>();
            if(!eyes.isEmpty())for(LivingEntity enemy:candidates){
                // The legal target must be hostile to THIS commander's side.
                // Civilians, allied troops and spectators are not enemies.
                boolean legal=false;
                for(Mob eye:eyes)if(hostile(server,eye,enemy)){legal=true;break;}
                if(!legal)continue;
                result.observedHostileBodies++;
                if(!seenBy(level,eyes,enemy))continue;
                result.visibleHostileBodies++;
                String opposingForce=forceOf.get(enemy.getUUID());
                boolean wholeRegiment=opposingForce!=null
                    && !loaded.getOrDefault(opposingForce,List.of()).isEmpty();
                String key=wholeRegiment?opposingForce:"unit:"+enemy.getUUID();
                Contact contact=sightings.computeIfAbsent(key,
                    ignored->new Contact(key,enemy,wholeRegiment));
                if(wholeRegiment){
                    // A visible member exposes its regiment identity. Other
                    // members still require direct line-of-sight to be attacked.
                    for(Force opposing:forces)if(opposing.key.equals(opposingForce)){
                        contact.members.addAll(opposing.roster);
                        break;
                    }
                }else contact.members.add(enemy.getUUID());
            }
            result.seenBySide.put(own.owner.toString(),sightings);
        }
        return result;
    }

    /** The commander also assigns LOCAL attack targets; soldiers never scan. */
    private static void distributeTargets(ServerLevel level,List<Mob> soldiers,Contact contact){
        MinecraftServer server=level.getServer();
        for(Mob soldier:soldiers){
            LivingEntity picked=null;
            double best=24.0*24.0;
            if(contact!=null)for(UUID enemyId:contact.members){
                Entity candidate=level.getEntity(enemyId);
                if(!(candidate instanceof LivingEntity living)
                    ||!hostile(server,soldier,living))continue;
                double distance=soldier.distanceToSqr(living);
                if(distance<best && visible(level,soldier,living)){
                    picked=living;best=distance;
                }
            }
            if(soldier.getTarget()!=picked)soldier.setTarget(picked);
            if(picked!=null && soldier.getAttribute(
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==null)
                MobUnitBridge.setRegimentFallbackAttack(soldier,picked);
        }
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
            if(!own.aiControlled)continue; // Player commands are never overwritten.
            List<Mob> members=living(level,own);
            if(members.isEmpty())continue;
            if(own.retreating){
                BannerAI.generalAssignment(own.key,List.of(),null,false);
                distributeTargets(level,members,null);
                continue;
            }
            // Every regiment on one allied side reads the SAME commander's
            // battlefield report; none performs its own independent scan.
            Map<String,Contact> available=report.seenBySide
                .getOrDefault(own.owner.toString(),Map.of());
            Contact chosen=null;
            double best=Double.POSITIVE_INFINITY;
            for(Contact contact:available.values()){
                // Authorization is rechecked against this regiment's own side.
                Entity target=null;
                for(UUID id:contact.members){
                    Entity candidate=level.getEntity(id);
                    if(candidate instanceof LivingEntity living
                        && hostile(server,members.get(0),living)){
                        target=candidate;break;
                    }
                }
                if(target==null)continue;
                double distance=Math.hypot(members.get(0).getX()-contact.x,
                    members.get(0).getZ()-contact.z);
                double score=distance + commitments.getOrDefault(contact.key,0)*14.0
                    + (contact.regiment?0:16.0);
                if(score<best){best=score;chosen=contact;}
            }
            if(chosen==null){
                BannerAI.generalAssignment(own.key,List.of(),null,false);
                distributeTargets(level,members,null);
                continue;
            }
            commitments.merge(chosen.key,1,Integer::sum);
            report.assignedEnemyForces.put(own.key,chosen.key);
            // First authorize the whole enemy force, THEN issue local target
            // orders so the ordinary target-change permission hook accepts it.
            BannerAI.generalAssignment(own.key,chosen.members,
                new Vec3(chosen.x,members.get(0).getY(),chosen.z),
                !own.siegeObjective);
            distributeTargets(level,members,chosen);
            report.regimentsAssigned++;
        }
        return report;
    }
}
