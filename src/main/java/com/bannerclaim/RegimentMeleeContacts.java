package com.bannerclaim;

import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;

/** Shared lightweight melee-contact policy for Regiment Lab and deployed companies.
 * This class NEVER chooses diplomatic enemies or performs attacks. Mob-specific
 * combat goals remain authoritative for actual attacks and special abilities.
 */
final class RegimentMeleeContacts {
    private RegimentMeleeContacts() {}
    static final double CONTACT_RADIUS = 4.0;
    static final double HEIGHT_TOLERANCE = 2.6;
    static final int NAVIGATION_REFRESH_TICKS = 5;
    static boolean viable(Mob soldier, Mob enemy) {
        return soldier != enemy && soldier.isAlive() && enemy != null && enemy.isAlive()
            && soldier.level() == enemy.level()
            && Math.abs(soldier.getY()-enemy.getY()) <= HEIGHT_TOLERANCE;
    }
    static boolean inContact(Mob soldier, Mob enemy) {
        return viable(soldier,enemy) && soldier.distanceToSqr(enemy) <= CONTACT_RADIUS*CONTACT_RADIUS;
    }
    /** Any HYW-native combatant may target a LivingEntity (including players),
     * not just other mobs. This is the very same physical contact envelope. */
    static boolean inNativeContact(Mob soldier, LivingEntity enemy) {
        return enemy!=null && enemy!=soldier && soldier.isAlive() && enemy.isAlive()
            && soldier.level()==enemy.level()
            && Math.abs(soldier.getY()-enemy.getY())<=HEIGHT_TOLERANCE
            && soldier.distanceToSqr(enemy)<=CONTACT_RADIUS*CONTACT_RADIUS;
    }
    static boolean refreshNavigation(int tick, int soldierSlot) {
        return Math.floorMod(tick, NAVIGATION_REFRESH_TICKS) == Math.floorMod(soldierSlot, NAVIGATION_REFRESH_TICKS);
    }
    /** Shared engagement policy. Targets in production are chosen by the owning
     * mod's diplomacy/combat goals; the Lab supplies enemies from its own hostile
     * scenario. Never infer hostility merely from proximity. */
    static boolean nativeEngaged(Mob soldier) {
        return soldier.getTarget()!=null && soldier.getTarget().isAlive();
    }
    static boolean nativeContact(Mob soldier) {
        return inNativeContact(soldier,soldier.getTarget());
    }
    static <T extends Mob> T labContactTarget(Mob soldier, Index<T> enemies, T preferred,
                                               boolean permitted) {
        return permitted ? enemies.nearest(soldier,CONTACT_RADIUS,preferred) : null;
    }
    /** Tiny spatial hash rebuilt once per regiment pass, never a per-soldier A* search. */
    static final class Index<T extends Mob> {
        private static final double CELL = 4.0;
        private final Map<Long,List<T>> buckets = new HashMap<>();
        private final Set<UUID> authorizedIds = new HashSet<>();
        private int population;
        Index(Collection<? extends T> mobs) {
            for(T mob:mobs){
                if(!mob.isAlive())continue;
                int x=Mth.floor(mob.getX()/CELL),z=Mth.floor(mob.getZ()/CELL);
                buckets.computeIfAbsent(key(x,z),k->new ArrayList<>()).add(mob);
                authorizedIds.add(mob.getUUID());
                population++;
            }
        }
        int population(){return population;}
        /** Early-out 3D proximity test. The old Lab morale check compared every
         * soldier against every enemy; this reuses the existing contact buckets. */
        boolean anyNear(Collection<? extends Mob> soldiers,double radius){
            if(population==0)return false;
            double limit=radius*radius;
            int cells=Math.max(1,(int)Math.ceil(radius/CELL));
            for(Mob soldier:soldiers){
                if(!soldier.isAlive())continue;
                int x=Mth.floor(soldier.getX()/CELL),z=Mth.floor(soldier.getZ()/CELL);
                for(int ox=-cells;ox<=cells;ox++)for(int oz=-cells;oz<=cells;oz++){
                    List<T> candidates=buckets.get(key(x+ox,z+oz));
                    if(candidates==null)continue;
                    for(T enemy:candidates){
                        if(enemy.level()==soldier.level() && enemy.isAlive()
                            && soldier.distanceToSqr(enemy)<limit)return true;
                    }
                }
            }
            return false;
        }
        T nearest(Mob soldier,double radius,T preferred){
            double best=radius*radius;
            T chosen=null;
            // Keep an existing target unless a meaningful improvement is found.
            if(preferred!=null && authorizedIds.contains(preferred.getUUID())
                && viable(soldier,preferred)){
                double d=soldier.distanceToSqr(preferred);
                if(d<=best){chosen=preferred;best=d*0.90;}
            }
            int x=Mth.floor(soldier.getX()/CELL),z=Mth.floor(soldier.getZ()/CELL);
            int cells=(int)Math.ceil(radius/CELL);
            for(int ox=-cells;ox<=cells;ox++)for(int oz=-cells;oz<=cells;oz++){
                List<T> candidates=buckets.get(key(x+ox,z+oz));
                if(candidates==null)continue;
                for(T enemy:candidates){
                    if(!viable(soldier,enemy))continue;
                    double d=soldier.distanceToSqr(enemy);
                    if(d<best){best=d;chosen=enemy;}
                }
            }
            return chosen;
        }
        /** Assign a small number of melee attackers per opponent before piling onto
         * an already-claimed target. The index is shared for the regiment frame;
         * this does NOT change native HYW target authority. */
        T nearestBalanced(Mob soldier,double radius,T preferred,Map<UUID,Integer> assigned){
            double maxDistanceSq=radius*radius;
            double best=Double.POSITIVE_INFINITY;
            T selected=null;
            int x=Mth.floor(soldier.getX()/CELL),z=Mth.floor(soldier.getZ()/CELL);
            int cells=(int)Math.ceil(radius/CELL);
            for(int ox=-cells;ox<=cells;ox++)for(int oz=-cells;oz<=cells;oz++){
                List<T> candidates=buckets.get(key(x+ox,z+oz));
                if(candidates==null)continue;
                for(T enemy:candidates){
                    if(!viable(soldier,enemy))continue;
                    double distSq=soldier.distanceToSqr(enemy);
                    if(distSq>maxDistanceSq)continue;
                    int commitments=assigned.getOrDefault(enemy.getUUID(),0);
                    // Prefer nearby targets, but distribute attackers when distance
                    // is comparable. Existing target receives mild hysteresis.
                    double score=distSq+Math.min(4,commitments)*1.25;
                    if(enemy==preferred && authorizedIds.contains(enemy.getUUID()))score-=0.9;
                    if(score<best){best=score;selected=enemy;}
                }
            }
            if(selected!=null)assigned.merge(selected.getUUID(),1,Integer::sum);
            return selected;
        }
        private static long key(int x,int z){return ((long)x<<32) ^ (z&0xffffffffL);}
    }
}
