package com.bannerclaim;

import com.bannerclaim.mixin.MobGoalSelectorAccessor;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Reversible, HYW-only removal of idle movement/look goals while BannerAI owns
 * a physical regiment member. Never edits targetSelector, attack goals, goals
 * for mounted riders/flight controllers, or entity NoAI. The removed Goal
 * instances are restored with their original priorities on unregister.
 *
 * ROLLBACK: change ENABLED to false (no migration or world data is involved).
 */
final class RegimentNativeGoalControl {
    private RegimentNativeGoalControl() {}
    static boolean ENABLED=true;
    static void setEnabled(boolean value){
        if(ENABLED && !value){
            for(Snapshot state:snapshots.values()){
                if(!state.entity().isAlive())continue;
                for(Removed goal:state.removed()){
                    state.selector().addGoal(goal.priority(),goal.goal());
                    restored++;
                }
            }
            snapshots.clear();
        }
        ENABLED=value;
    }
    private record Removed(int priority,Goal goal) {}
    private record Snapshot(Mob entity,GoalSelector selector,List<Removed> removed) {}
    private static final Map<UUID,Snapshot> snapshots=new HashMap<>();
    private static long suspended,restored;

    static long suspendedCount(){return suspended;}
    static long restoredCount(){return restored;}

    private static boolean redundantGoal(Goal goal){
        String name=goal.getClass().getSimpleName();
        // HYW self-patrol/home/follow and vanilla ambient looking are not orders.
        // Movement is owned exclusively by BannerAI; combat/defensive goals stay.
        return name.equals("PatrolGoal") || name.equals("FollowEntityGoal")
            || name.equals("ReturnToHomeGoal") || name.equals("RandomStrollGoal")
            || name.equals("RandomLookAroundGoal") || name.equals("LookAtPlayerGoal");
    }
    static void control(Mob mob){
        if(!ENABLED || !mob.isAlive())return;
        Snapshot existing=snapshots.get(mob.getUUID());
        if(existing!=null && existing.entity()==mob)return;
        if(existing!=null){
            // The same persistent UUID now belongs to a reloaded Mob instance.
            // Old Goal objects refer to the old instance and must not be attached.
            snapshots.remove(mob.getUUID());
        }
        if(mob.isPassenger() || MobUnitBridge.hasFlightController(mob)
            || mob.getBbWidth()>1.6 || mob.getBbHeight()>3.2)return;
        var entityId=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if(!"hundred_years_war".equals(entityId.getNamespace()))return;
        // Mounting and manning artillery are gameplay-critical HYW behaviors.
        // Never suspend their movement/crew goals even when not yet mounted.
        String path=entityId.getPath();
        if(path.contains("engineer") || path.contains("artillery")
            || path.contains("siege") || path.contains("cannon")
            || path.contains("horse") || path.contains("camel")
            || path.contains("lancer") || path.contains("mounted")
            || path.contains("cavalry"))return;
        GoalSelector goals=((MobGoalSelectorAccessor)mob).bannerclaim$getGoalSelector();
        List<Removed> removed=new ArrayList<>();
        // Copy before modifying: getAvailableGoals() can be a live collection.
        for(WrappedGoal wrapped:new ArrayList<>(goals.getAvailableGoals())){
            Goal goal=wrapped.getGoal();
            if(redundantGoal(goal)){
                removed.add(new Removed(wrapped.getPriority(),goal));
                goals.removeGoal(goal);
            }
        }
        // An empty snapshot is intentional: avoid scanning the same native
        // goal registry 20 times/second when HYW has no removable idle goals.
        snapshots.put(mob.getUUID(),new Snapshot(mob,goals,removed));
        suspended+=removed.size();
    }
    static void forget(UUID id){snapshots.remove(id);}
    static void release(ServerLevel level,UUID id){
        Snapshot state=snapshots.remove(id);
        if(state==null)return;
        Entity present=level.getEntity(id);
        if(present!=state.entity())return; // Already unloaded/replaced.
        for(Removed goal:state.removed()){
            state.selector().addGoal(goal.priority(),goal.goal());
            restored++;
        }
    }
    static void clearAll(){
        for(Snapshot state:snapshots.values())for(Removed goal:state.removed()){
            if(state.entity().isAlive())state.selector().addGoal(goal.priority(),goal.goal());
        }
        snapshots.clear();
        suspended=restored=0;
    }
}
