package com.bannerclaim;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Read-only adapter for the actual HYW 0.7.1r command state. Do not send vanilla
 * entities to HYW's BaseCombatEntity-only packets / formation methods.
 * Cached reflection is used so an optional HYW API revision cannot crash mod loading.
 */
final class HywMobOrders {
    enum Kind { HOLD, MOVE, ATTACK_MOVE, ATTACK, FOLLOW, PATROL, RALLY }
    record Order(Kind kind, BlockPos position, LivingEntity enemy, Entity follow) {}

    private static boolean initialized;
    private static Class<?> combat;
    private static Method commandedGoal, isHolding, moveOnly, attackMove, target, follow, patrol, getOwner;
    private static boolean warned;
    private HywMobOrders() {}

    static boolean isHyw(Entity entity) {
        init();
        return combat != null && combat.isInstance(entity);
    }

    private static void init() {
        if (initialized) return;
        initialized = true;
        try {
            combat=Class.forName("ydmsama.hundred_years_war.main.entity.entities.BaseCombatEntity");
            commandedGoal=combat.getMethod("getCurrentCommandedGoal");
            isHolding=combat.getMethod("isHolding");
            moveOnly=combat.getMethod("shouldMoveOnly");
            attackMove=combat.getMethod("isMoveAttackCommandActive");
            target=combat.getMethod("getHywTarget");
            follow=combat.getMethod("getActiveFollowTargetEntity");
            patrol=combat.getMethod("getPatrolPoints");
            getOwner=combat.getMethod("getOwnerUUID");
        } catch (ReflectiveOperationException | LinkageError problem) {
            combat = null;
            if (!warned) {
                BannerClaim.LOGGER.warn("HYW unit order mirroring unavailable: {}",problem.toString());
                warned = true;
            }
        }
    }

    static UUID owner(Entity entity){
        if(!isHyw(entity))return null;
        try{return (UUID)getOwner.invoke(entity);}
        catch(ReflectiveOperationException | ClassCastException | LinkageError error){return null;}
    }

    static Order order(Entity entity) {
        if (!isHyw(entity)) return null;
        try {
            LivingEntity enemy=(LivingEntity)target.invoke(entity);
            Entity followEntity=(Entity)follow.invoke(entity);
            Object prioritized=commandedGoal.invoke(entity);
            Object goal=prioritized==null?null:field(prioritized,"goal");
            String name=goal==null?"":goal.getClass().getSimpleName();
            BlockPos point=goal==null?null:(BlockPos)field(goal,"targetPos");
            boolean strictMove=Boolean.TRUE.equals(moveOnly.invoke(entity));
            boolean aggressive=Boolean.TRUE.equals(attackMove.invoke(entity));
            // An explicit F4 attack order takes precedence over local wandering.
            if (name.contains("Attack") && enemy!=null && !strictMove)
                return new Order(Kind.ATTACK,null,enemy,null);
            if (followEntity!=null && followEntity.isAlive())
                return new Order(Kind.FOLLOW,followEntity.blockPosition(),null,followEntity);
            if (Boolean.TRUE.equals(isHolding.invoke(entity)) && point==null)
                return new Order(Kind.HOLD,entity.blockPosition(),null,null);
            if (point!=null)
                return new Order(aggressive?Kind.ATTACK_MOVE:Kind.MOVE,point,
                    strictMove?null:enemy,null);
            Object route=patrol.invoke(entity);
            if (route instanceof List<?> steps && !steps.isEmpty() && steps.get(0) instanceof BlockPos p)
                return new Order(Kind.PATROL,p,null,null);
            if (enemy!=null && !strictMove)
                return new Order(Kind.ATTACK,null,enemy,null);
            // Ordinary HYW formation or return movement: stay with the commander.
            return new Order(Kind.RALLY,entity.blockPosition(),null,null);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError error) {
            if (!warned) {
                BannerClaim.LOGGER.warn("HYW mob order adapter failed; using position follow: {}",error.toString());
                warned = true;
            }
            return new Order(Kind.RALLY,entity.blockPosition(),null,null);
        }
    }

    private static Object field(Object from,String name) throws ReflectiveOperationException {
        for (Class<?> type=from.getClass();type!=null;type=type.getSuperclass()) {
            try {
                Field field=type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(from);
            } catch (NoSuchFieldException ignored) { }
        }
        return null;
    }
}
