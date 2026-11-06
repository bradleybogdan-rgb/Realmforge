package com.bannerclaim;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * High-priority command movement for recruited vanilla entities. Active MOVE
 * and HOLD orders preempt vanilla random stroll, tempt, follow and panic goals.
 * Explicit attacks yield to a species' original combat goals whenever possible.
 */
final class MobRegimentCommandGoal extends Goal {
    private final Mob mob;
    private int navigationCooldown;
    private int attackCooldown;
    private int acquireCooldown;

    MobRegimentCommandGoal(Mob mob) {
        this.mob=mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }
    @Override public boolean canUse() {return shouldRun();}
    @Override public boolean canContinueToUse() {return shouldRun();}

    private boolean shouldRun() {
        // Central regiment locomotion owns all movement except the existing
        // fallback melee case. Reject other native goals before expensive
        // order-state lookups on every soldier's goal-scheduler tick.
        if(BannerAI.manages(mob)){
            if(!BannerAI.isNativeCombatant(mob) || !hasNoNativeAttack())return false;
            HywMobOrders.Kind shared=MobUnitBridge.movementMode(mob);
            return MobUnitBridge.movementGoal(mob)!=null && shared!=null
                && (shared==HywMobOrders.Kind.ATTACK || shared==HywMobOrders.Kind.ATTACK_MOVE);
        }
        if(MobUnitBridge.movementGoal(mob)==null)return false;
        HywMobOrders.Kind kind=MobUnitBridge.movementMode(mob);
        if(kind==null)return false;
        // Monsters use their normal melee/ranged/ability goals when ordered to
        // attack. We steer passive creatures ourselves because they have no AI
        // attack goals. MOVE/HOLD never yield to native roaming or hostile chase.
        // GUARD/HOLD must allow a species' combat AI to defend the post.
        // Passive/unsupported mobs retain our fallback attack handler.
        return (kind!=HywMobOrders.Kind.ATTACK && kind!=HywMobOrders.Kind.ATTACK_MOVE
                && kind!=HywMobOrders.Kind.HOLD)
            || hasNoNativeAttack() || mob.getTarget()==null;
    }
    private boolean hasNoNativeAttack(){
        return MobUnitBridge.owner(mob)!=null && mob.getAttribute(Attributes.ATTACK_DAMAGE)==null;
    }
    @Override public void start() {navigationCooldown=0;attackCooldown=0;acquireCooldown=0;}
    @Override public void stop() {BannerPathNavigation.stop(mob);}
    @Override public void tick() {
        BlockPos destination=MobUnitBridge.movementGoal(mob);
        HywMobOrders.Kind kind=MobUnitBridge.movementMode(mob);
        if(destination==null || kind==null)return;
        if(kind==HywMobOrders.Kind.MOVE && mob.getTarget()!=null)
            mob.setTarget(null); // no vanilla aggro may override a strict order
        LivingEntity following=kind==HywMobOrders.Kind.FOLLOW?MobUnitBridge.commandedFollow(mob):null;
        if(following!=null)destination=MobUnitBridge.followPosition(mob,following);
        LivingEntity enemy=MobUnitBridge.commandedTarget(mob);
        if(kind==HywMobOrders.Kind.ATTACK_MOVE && --acquireCooldown<=0){
            acquireCooldown=20;
            // No permanent forced aggro: resume travel once a threat dies.
            if(enemy==null){
                enemy=MobUnitBridge.nearbyEnemy(mob);
                MobUnitBridge.setAttackMoveTarget(mob,enemy);
            }
        }
        if(enemy!=null && (kind==HywMobOrders.Kind.ATTACK || kind==HywMobOrders.Kind.ATTACK_MOVE)) {
            destination=enemy.blockPosition();
            mob.setTarget(enemy);
            if(hasNoNativeAttack() && mob.distanceToSqr(enemy)<9.0 && --attackCooldown<=0){
                attackCooldown=20;
                int bonus=mob.getPersistentData().getInt("BannerClaimMobMeleeBonus");
                if(bonus>0 && mob.getAttribute(Attributes.ATTACK_DAMAGE)==null)
                    enemy.hurt(mob.damageSources().mobAttack(mob),(float)bonus);
                else enemy.hurt(mob.damageSources().mobAttack(mob),1.0f);
            }
        }
        // While enlisted, melee fallback may strike but never issue independent A*.
        if(BannerAI.manages(mob))return;
        boolean flying=MobUnitBridge.hasFlightController(mob);
        double targetY=flying?MobUnitBridge.flightTargetY(mob,destination):destination.getY();
        double dxFinal=destination.getX()+0.5-mob.getX();
        double dzFinal=destination.getZ()+0.5-mob.getZ();
        double distance=dxFinal*dxFinal+dzFinal*dzFinal+
            Math.pow(targetY-mob.getY(),2);
        // Flight movement is enforced after entity ticks; native movement
        // controls and pathfinders must not fight the server steering here.
        if(flying)return;
        // A completed HOLD/MOVE stays physically posted instead of resuming a
        // random stroll on the next AI tick.
        if(distance<=6.25){
            BannerPathNavigation.stop(mob);
            if(flying)mob.getMoveControl().setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),0);
            return;
        }
        // BannerPath replaces vanilla path queries for company-controlled ground mobs.
        BannerPathNavigation.tick(mob,destination);

    }
}
