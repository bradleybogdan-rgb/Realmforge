package com.bannerclaim;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Set;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Animal;
import com.bannerclaim.mixin.MobGoalSelectorAccessor;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Real vanilla entity companions, not HYW BaseCombatEntity impostors.
 * The read-only HYW order adapter mirrors F4 commands issued to their company's
 * HYW soldiers (move, attack-move, hold, follow, attack, patrol, formation rally).
 * All-mob companies obey their existing Xaero/War Council strategic route.
 */
public final class MobUnitBridge {
    private static final String OWNER="BannerClaimMobOwner";
    private static final String PATROL=PatrolManager.ENTITY_PATROL;
    /** Only one small order/selection per player/company; never world-wide tracking. */
    private static final Map<UUID,UUID> SELECTED=new HashMap<>();
    private static final Map<UUID,Long> LAST_ACK=new HashMap<>();
    private static final Map<UUID,DirectOrder> ORDERS=new HashMap<>();
    private static final Map<UUID,BlockPos> MOVEMENT=new HashMap<>();
    /** Avoid per-tick iteration over walking troops that use native navigation. */
    private static final Set<UUID> FLYING_ORDERS=new HashSet<>();
    private static final Map<UUID,Integer> BLOCKED_FLIGHT_TICKS=new HashMap<>();
    /** Last successful commanded dragon strike, scoped to enlisted dragons only. */
    private static final Map<UUID,Long> DRAGON_STRIKE_TICK=new HashMap<>();
    private static final Map<UUID,HywMobOrders.Kind> MOVEMENT_MODE=new HashMap<>();
    private static final Map<UUID,UUID> TARGETS=new HashMap<>();
    /** Per-soldier F4 commands work for all-mob squads and mixed companies alike. */
    private static final Map<UUID,Deque<DirectOrder>> UNIT_ORDERS=new HashMap<>();
    /** Individual F4 formation preferences, never applied to unrelated wild mobs. */
    private static final Map<UUID,FormationPrefs> FORMATIONS=new HashMap<>();
    /** Offsets remain relative to a moving FOLLOW target. */
    private static final Map<UUID,BlockPos> FOLLOW_OFFSETS=new HashMap<>();
    private record FormationPrefs(String shape,int spacing,float facing,boolean lockedFacing) {
        FormationPrefs withShape(String value){return new FormationPrefs(MobFormationLayout.normalize(value),spacing,facing,lockedFacing);}
        FormationPrefs withSpacing(int value){return new FormationPrefs(shape,Math.clamp(value,2,32),facing,lockedFacing);}
        FormationPrefs withFacing(float value){return new FormationPrefs(shape,spacing,value,true);}
    }
    private static FormationPrefs formation(UUID id){return FORMATIONS.getOrDefault(id,new FormationPrefs("tight",3,0,false));}

    private static final Set<Mob> GOAL_INSTALLED=Collections.newSetFromMap(new WeakHashMap<>());
    static BlockPos movementGoal(Mob mob){return MOVEMENT.get(mob.getUUID());}
    static HywMobOrders.Kind movementMode(Mob mob){return MOVEMENT_MODE.get(mob.getUUID());}
    static LivingEntity commandedTarget(Mob mob){return commandedLiving(mob,false);}
    static LivingEntity commandedFollow(Mob mob){return commandedLiving(mob,true);}
    static BlockPos followPosition(Mob mob,LivingEntity followed) {
        BlockPos offset=FOLLOW_OFFSETS.getOrDefault(mob.getUUID(),BlockPos.ZERO);
        return followed.blockPosition().offset(offset);
    }
    private static LivingEntity commandedLiving(Mob mob,boolean allowAllies){
        UUID id=TARGETS.get(mob.getUUID());
        if(id==null || !(mob.level() instanceof ServerLevel level))return null;
        Entity entity=level.getEntity(id);
        if(!(entity instanceof LivingEntity living)||!living.isAlive())return null;
        if(allowAllies)return living;
        // A stale F4 order must not override a newly negotiated peace or a
        // newly shared liege. Neutral kingdom members are not enemies either.
        if(Boolean.FALSE.equals(PatrolManager.targetPolicyDecision(mob,living)))return null;
        return !KingdomMobAllegiance.affiliated(level.getServer(),entity)
            ||KingdomMobAllegiance.hostile(level.getServer(),mob,entity)
            ?living:null;
    }
    /** Threat acquisition for ordered attacks, never aggressive toward neutral civilians. */
    static LivingEntity nearbyEnemy(Mob mob){
        if(!(mob.level() instanceof ServerLevel level))return null;
        LivingEntity best=null;
        double nearest=16.0*16.0;
        for(LivingEntity candidate:level.getEntitiesOfClass(LivingEntity.class,
            mob.getBoundingBox().inflate(16.0),other->other!=mob && other.isAlive())) {
            if(allies(level.getServer(),mob,candidate))continue;
            // Species and mod namespace do not determine kingdom allegiance.
            // An owned/tagged zombie, HYW soldier or custom hostile mob is
            // only a valid automatic target when its kingdom is an enemy.
            boolean affiliated=KingdomMobAllegiance.affiliated(level.getServer(),candidate);
            boolean enemy=affiliated
                ?KingdomMobAllegiance.hostile(level.getServer(),mob,candidate)
                : candidate instanceof Monster;
            // Custom policies can add wild neutral mobs, but never create an
            // enemy out of a non-hostile NPC kingdom subject or neutral ally.
            if(affiliated && !enemy)continue;
            Boolean policy=PatrolManager.targetPolicyDecision(mob,candidate);
            if(Boolean.FALSE.equals(policy) || policy==null && !enemy)continue;
            double d=mob.distanceToSqr(candidate);
            if(d<nearest){nearest=d;best=candidate;}
        }
        return best;
    }
    /** Only enlisted mobs lacking native melee attributes receive the existing real
     * fallback melee goal. Targets remain diplomacy-authorized by their regiment. */
    static void setRegimentFallbackAttack(Mob mob,LivingEntity enemy){
        if(owner(mob)==null || enemy==null
            || Boolean.FALSE.equals(PatrolManager.targetPolicyDecision(mob,enemy))
            || allies(mob.getServer(),mob,enemy)
            ||KingdomMobAllegiance.affiliated(mob.getServer(),enemy)
                &&!KingdomMobAllegiance.hostile(mob.getServer(),mob,enemy))return;
        setMovement(mob,HywMobOrders.Kind.ATTACK,mob.blockPosition(),enemy.getUUID());
        installGoal(mob);
    }
    static void setAttackMoveTarget(Mob mob,LivingEntity enemy){
        if(enemy==null)TARGETS.remove(mob.getUUID());
        else TARGETS.put(mob.getUUID(),enemy.getUUID());
    }
    private static void setMovement(Mob mob,HywMobOrders.Kind kind,BlockPos position,UUID targetId){
        UUID id=mob.getUUID();
        if(position==null){MOVEMENT.remove(id);FLYING_ORDERS.remove(id);BLOCKED_FLIGHT_TICKS.remove(id);MOVEMENT_MODE.remove(id);TARGETS.remove(id);return;}
        MOVEMENT.put(id,position);MOVEMENT_MODE.put(id,kind);
        if(hasFlightController(mob))FLYING_ORDERS.add(id);
        else FLYING_ORDERS.remove(id);
        if(targetId==null)TARGETS.remove(id);else TARGETS.put(id,targetId);
    }
    private record DirectOrder(HywMobOrders.Kind kind, BlockPos point, UUID targetId) {}

    /** Larger flyers are commanded to hold station *above* the map marker. */
    static double flightTargetY(Mob mob,BlockPos destination) {
        boolean dragon=mob instanceof EnderDragon;
        double clearance=dragon?18.0:9.0;
        double base=destination.getY()+(dragon?18.0:7.0);
        if(mob.level() instanceof ServerLevel level && level.hasChunkAt(destination))
            base=Math.max(base,level.getHeight(Heightmap.Types.WORLD_SURFACE,
                destination.getX(),destination.getZ())+clearance);
        return base;
    }
    static boolean hasFlightController(Mob mob) {
        return mob instanceof FlyingMob || mob instanceof Bat || mob instanceof EnderDragon
            || mob instanceof WitherBoss || mob.getNavigation() instanceof FlyingPathNavigation;
    }

    /**
     * Flight orders use a server-authoritative displacement rather than vanilla
     * GhastMoveControl/DragonPhase navigation, which can ignore distant F4 orders.
     * Only currently ordered, loaded, recruited mob IDs are visited; no entity scan.
     * Called after the world's entity ticks to override native random flight.
     */
    static void tickFlight(MinecraftServer server) {
        if(FLYING_ORDERS.isEmpty())return;
        // Levels contain at most the dimensions active on this server. Do not
        // force a faraway chunk to load just to execute a physical order.
        for(UUID id:List.copyOf(FLYING_ORDERS)) {
            BlockPos point=MOVEMENT.get(id);
            HywMobOrders.Kind kind=MOVEMENT_MODE.get(id);
            if(kind==null || point==null)continue;
            for(ServerLevel level:server.getAllLevels()) {
                Entity candidate=level.getEntity(id);
                if(!(candidate instanceof Mob mob))continue;
                if(!hasFlightController(mob)||!mob.isAlive()||owner(mob)==null||patrolId(mob)==null)break;
                // One movement authority per regiment; the production adapter owns flight slots.
                if(BannerAI.formationManages(mob))break;
                // Dragon combat is phase-driven, not an ordinary melee Goal.
                // Acquire nearby threats during attack-move even if no native
                // dragon AI ever establishes mob.getTarget().
                if(mob instanceof EnderDragon && kind==HywMobOrders.Kind.ATTACK_MOVE
                    && (mob.getTarget()==null || !mob.getTarget().isAlive())) {
                    LivingEntity threat=nearbyEnemy(mob);
                    if(threat!=null)mob.setTarget(threat);
                }
                // A mob's own attack animation/abilities get priority when it
                // has a real enemy. Move/hold/follow must otherwise be obeyed.
                if((kind==HywMobOrders.Kind.ATTACK || kind==HywMobOrders.Kind.ATTACK_MOVE)
                    && mob.getTarget()!=null && mob.getTarget().isAlive()) {
                    // At a distance, keep closing instead of allowing Ghast random
                    // flight or dragon circling to overrule a direct attack order.
                    LivingEntity enemy=mob.getTarget();
                    if(mob instanceof EnderDragon dragon) {
                        steerDragonAttack(level,dragon,enemy);
                    } else if(mob.distanceToSqr(enemy)>20.0*20.0)
                        steerFlight(level,mob,enemy.blockPosition(),kind);
                    break; // Near the target, preserve species-specific attack AI.
                }
                if(kind==HywMobOrders.Kind.FOLLOW) {
                    LivingEntity follow=commandedFollow(mob);
                    if(follow!=null)point=followPosition(mob,follow);
                }
                steerFlight(level,mob,point,kind);
                break;
            }
        }
    }
    /**
     * Vanilla EnderDragon does not have an ordinary Mob melee Goal. Its native
     * combat is phase-driven and its contact hitboxes are not a dependable
     * commanded attack, especially while we force the HOVERING phase for F4.
     * Give recruited dragons a bounded, server-side dive and contact strike.
     * Other mobs retain their normal attack goals and damage implementations.
     */
    private static void steerDragonAttack(ServerLevel level,EnderDragon dragon,LivingEntity enemy) {
        if(!enemy.isAlive() || allies(level.getServer(),dragon,enemy))return;
        // Target the actual combatant, NOT the safe cruising altitude 18 blocks
        // above its block position. Approach its upper body for an aerial strike.
        Vec3 target=enemy.position().add(0,Math.min(2.5,enemy.getBbHeight()*0.75),0);
        steerFlight(level,dragon,enemy.blockPosition(),HywMobOrders.Kind.ATTACK,target);
        double reach=4.0+enemy.getBbWidth()*0.5;
        if(dragon.position().distanceToSqr(target)>reach*reach)return;
        long now=level.getGameTime();
        UUID id=dragon.getUUID();
        if(now-DRAGON_STRIKE_TICK.getOrDefault(id,-1000L)<20L)return;
        // Never damage a protected ally, including when target ownership
        // changed during approach. This is a deliberate F4 strike, not AOE.
        if(!enemy.hurt(dragon.damageSources().mobAttack(dragon),12.0f))return;
        DRAGON_STRIKE_TICK.put(id,now);
    }
    static void followRegimentSlot(ServerLevel level,Mob mob,double x,double z) {
        BlockPos point=BlockPos.containing(x,mob.getY(),z);
        if(!level.hasChunkAt(point))return;
        // Use existing species-aware flight steering; no per-mob world path search.
        steerFlight(level,mob,point,HywMobOrders.Kind.MOVE);
    }
    private static void steerFlight(ServerLevel level,Mob mob,BlockPos point,HywMobOrders.Kind kind) {
        steerFlight(level,mob,point,kind,null);
    }
    private static void steerFlight(ServerLevel level,Mob mob,BlockPos point,HywMobOrders.Kind kind,Vec3 attackPosition) {
        boolean dragon=mob instanceof EnderDragon;
        // HOVERING prevents the dragon's circling/landing manager from choosing
        // a different flight path every tick. It does not alter dragon anatomy.
        if(dragon) {
            EnderDragon entity=(EnderDragon)mob;
            entity.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
            // The hover phase remembers its *first* position as a target.
            // Refresh it so it does not pull a commanded dragon backwards.
            entity.getPhaseManager().getPhase(EnderDragonPhase.HOVERING).begin();
        }
        // Ghast/Bat random-flight goals may also have issued a destination;
        // neutralize them before applying explicit command motion.
        mob.getNavigation().stop();
        mob.getMoveControl().setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),0.0);
        double x=point.getX()+0.5,z=point.getZ()+0.5;
        double cruiseY=flightTargetY(mob,point);
        Vec3 target=attackPosition!=null?attackPosition:new Vec3(x,cruiseY,z);
        Vec3 offset=target.subtract(mob.position());
        // Arrive and hold at the *same* height used by the queued-order logic.
        if(offset.lengthSqr()<9.0) {
            mob.setDeltaMovement(Vec3.ZERO);
            mob.hasImpulse=true;
            return;
        }
        // Look ahead only inside loaded chunks. Maintain sufficient altitude
        // over forests and hills so long-distance orders don't get trapped in
        // treetops or silently fail a Ghast collision/path search.
        Vec3 horizontal=new Vec3(offset.x,0,offset.z);
        if(horizontal.lengthSqr()>1.0) {
            Vec3 ahead=mob.position().add(horizontal.normalize().scale(Math.min(12.0,horizontal.length())));
            BlockPos aheadBlock=BlockPos.containing(ahead);
            if(!level.hasChunkAt(aheadBlock)){
                mob.setDeltaMovement(Vec3.ZERO);
                return;
            }
            int surface=level.getHeight(Heightmap.Types.WORLD_SURFACE,aheadBlock.getX(),aheadBlock.getZ());
            double clearance=dragon?18.0:9.0;
            // Only ascend above terrain while travelling. At the actual marker,
            // descend to the stable requested holding altitude.
            if(attackPosition==null && horizontal.lengthSqr()>10.0*10.0) {
                double safeY=Math.max(cruiseY,surface+clearance);
                // Climb above the tree line before committing to a long
                // horizontal run. A ghast hitting spruce leaves otherwise
                // stays stationary even though its F4 order was accepted.
                if(mob.getY()<safeY-1.5)
                    target=new Vec3(mob.getX(),safeY,mob.getZ());
                else target=new Vec3(x,safeY,z);
            }
        }
        Vec3 direction=target.subtract(mob.position());
        if(direction.lengthSqr()<0.0001)return;
        double speed=dragon?0.58:mob instanceof net.minecraft.world.entity.monster.Ghast?0.34:0.30;
        Vec3 travel=direction.normalize().scale(Math.min(speed,direction.length()));
        // Clamp motion to the next loaded chunk, never teleport or load chunks.
        BlockPos next=BlockPos.containing(mob.position().add(travel));
        if(!level.hasChunkAt(next))return;
        mob.setDeltaMovement(Vec3.ZERO);
        Vec3 before=mob.position();
        mob.move(MoverType.SELF,travel);
        mob.setDeltaMovement(Vec3.ZERO);
        if(mob.position().distanceToSqr(before)<0.0004){
            int blocked=BLOCKED_FLIGHT_TICKS.merge(mob.getUUID(),1,Integer::sum);
            if(blocked==100 || blocked%200==0)
                BannerClaim.LOGGER.warn("Recruited F4 flyer {} ({}) cannot advance toward {} in {}; check terrain/collision and loaded chunks",
                    mob.getUUID(),mob.getType(),point,level.dimension().location());
        } else BLOCKED_FLIGHT_TICKS.remove(mob.getUUID());
        if(horizontal.lengthSqr()>1.0){
            float yaw=(float)(Math.atan2(-offset.x,offset.z)*180.0/Math.PI);
            // The dragon's model faces opposite the standard Mob yaw convention.
            // Rotation only: actual commanded velocity remains toward destination.
            if(dragon)yaw+=180.0f;
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }
        mob.hasImpulse=true;
    }
    static void clearSession(){SELECTED.clear();LAST_ACK.clear();ORDERS.clear();MOVEMENT.clear();FLYING_ORDERS.clear();BLOCKED_FLIGHT_TICKS.clear();DRAGON_STRIKE_TICK.clear();MOVEMENT_MODE.clear();TARGETS.clear();UNIT_ORDERS.clear();FORMATIONS.clear();FOLLOW_OFFSETS.clear();GOAL_INSTALLED.clear();}
    static void clearCompanyOrder(UUID company){
        ORDERS.remove(company);
        SELECTED.values().removeIf(company::equals);
    }
    private static boolean hasStaff(ServerPlayer player,InteractionHand hand) {
        ResourceLocation id=BuiltInRegistries.ITEM.getKey(player.getItemInHand(hand).getItem());
        return id!=null && id.toString().equals("hundred_years_war:command_staff");
    }
    private static UUID patrolId(Entity entity) {
        return entity.getPersistentData().hasUUID(PATROL)
            ? entity.getPersistentData().getUUID(PATROL):null;
    }
    @SubscribeEvent public static void selectWithStaff(PlayerInteractEvent.EntityInteract event) {
        if(!(event.getEntity() instanceof ServerPlayer player)||!hasStaff(player,event.getHand()))return;
        Entity target=event.getTarget();
        UUID selected=SELECTED.get(player.getUUID());
        UUID company=patrolId(target);
        if(target instanceof Mob && player.getUUID().equals(owner(target)) && company!=null) {
            if(player.isShiftKeyDown() && company.equals(selected)) {
                SELECTED.remove(player.getUUID());
                ORDERS.remove(company);
                player.sendSystemMessage(Component.literal("HYW staff: mob regiment deselected; direct orders cleared. Mixed mobs resume mirroring their HYW squad."));
            } else {
                SELECTED.put(player.getUUID(),company);
                player.sendSystemMessage(Component.literal("HYW staff: selected mob regiment. Right-click ground to move, sneak-right-click ground to hold, or right-click a target to attack/follow. Sneak-click a selected mob to deselect."));
            }
            event.setCanceled(true);
        } else if(selected!=null && target instanceof LivingEntity living && !HywMobOrders.isHyw(target)) {
            if(!isActiveSelection(player,selected)) {SELECTED.remove(player.getUUID());return;}
            boolean friendly=player.getUUID().equals(affiliation(living)) ||
                (affiliation(living)!=null && DiplomacyManager.alliedOwners(player.server,player.getUUID(),affiliation(living)));
            ORDERS.put(selected,new DirectOrder(friendly?HywMobOrders.Kind.FOLLOW:HywMobOrders.Kind.ATTACK,
                living.blockPosition(),living.getUUID()));
            player.sendSystemMessage(Component.literal("Mob regiment: "+(friendly?"follow":"attack")+" order issued."));
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void commandWithStaff(PlayerInteractEvent.RightClickBlock event) {
        if(!(event.getEntity() instanceof ServerPlayer player)||!hasStaff(player,event.getHand()))return;
        UUID company=SELECTED.get(player.getUUID());
        if(company==null)return;
        if(!isActiveSelection(player,company)){SELECTED.remove(player.getUUID());ORDERS.remove(company);return;}
        boolean hold=player.isShiftKeyDown();
        ORDERS.put(company,new DirectOrder(hold?HywMobOrders.Kind.HOLD:HywMobOrders.Kind.MOVE,
            event.getPos().relative(event.getFace()==null?net.minecraft.core.Direction.UP:event.getFace()),null));
        player.sendSystemMessage(Component.literal("Mob regiment: "+(hold?"hold":"move")+" order issued."));
        // Do not cancel the block click: HYW must still process orders for
        // its own selected soldiers when a mixed company is commanded.
    }
    /** Called only from a validated NeoForge server packet, never from client-owned AI state. */
    static void applyF4(ServerPlayer player,MobF4OrderPayload payload) {
        if(payload.ids().size()>40)return;
        String verb=payload.command().toLowerCase(java.util.Locale.ROOT);
        boolean formChange=verb.startsWith("form_");
        if(!formChange && !Set.of("hold","guard","cancel","move","attack_move","patrol","attack","follow","spacing","facing").contains(verb))return;
        if(formChange && !(Set.of("none","tight","loose","line","line_loose","circle","wedge","dragged")
            .contains(verb.substring(5))))return;
        if(verb.equals("spacing") && (payload.targetId()<1 || payload.targetId()>32))return;
        if(verb.equals("facing") && !Float.isFinite(Float.intBitsToFloat(payload.targetId())))return;
        ServerLevel level=player.serverLevel();
        Entity target=payload.targetId()<0?null:level.getEntity(payload.targetId());
        Set<UUID> seen=new HashSet<>();
        // Stable selected-unit ordering ensures every command produces the same
        // shape without trusting client-supplied individual formation positions.
        List<UUID> roster=payload.ids().stream().distinct().sorted().toList();
        double avgX=0,avgZ=0,maxWidth=2;
        int count=0;
        for(UUID id:roster){
            Entity member=level.getEntity(id);
            if(member instanceof Mob mob && member.isAlive() && player.getUUID().equals(owner(member))
                && patrolId(member)!=null && PatrolManager.isActiveRecruitedUnit(player.server,id,player.getUUID())){
                avgX+=mob.getX();avgZ+=mob.getZ();count++;
                maxWidth=Math.max(maxWidth,Math.min(24.0,mob.getBbWidth()+2.0));
            }
        }
        if(count>0){avgX/=count;avgZ/=count;}
        int accepted=0;
        int unavailable=0, unowned=0, unregistered=0, invalidOrder=0;
        for(UUID id:payload.ids()) {
            if(!seen.add(id))continue;
            Entity entity=level.getEntity(id);
            if(!(entity instanceof Mob mob)||!entity.isAlive()){unavailable++;continue;}
            if(!player.getUUID().equals(owner(entity))){unowned++;continue;}
            if(patrolId(entity)==null || !PatrolManager.isActiveRecruitedUnit(player.server,id,player.getUUID())){
                unregistered++;continue;
            }
            if(formChange){
                FORMATIONS.put(id,formation(id).withShape(verb.substring(5)));
                accepted++;continue;
            }
            if(verb.equals("spacing")){
                FORMATIONS.put(id,formation(id).withSpacing(payload.targetId()));
                accepted++;continue;
            }
            if(verb.equals("facing")){
                FORMATIONS.put(id,formation(id).withFacing(Float.intBitsToFloat(payload.targetId())));
                accepted++;continue;
            }
            if(verb.equals("cancel")) {UNIT_ORDERS.remove(id);FOLLOW_OFFSETS.remove(id);setMovement(mob,null,null,null);accepted++;continue;}
            HywMobOrders.Kind kind=switch(verb) {
                case "hold","guard"->HywMobOrders.Kind.HOLD;
                case "attack_move"->HywMobOrders.Kind.ATTACK_MOVE;
                case "patrol"->HywMobOrders.Kind.PATROL;
                case "attack"->HywMobOrders.Kind.ATTACK;
                case "follow"->HywMobOrders.Kind.FOLLOW;
                default->HywMobOrders.Kind.MOVE;
            };
            if((kind==HywMobOrders.Kind.ATTACK || kind==HywMobOrders.Kind.FOLLOW)
                && (!(target instanceof LivingEntity living)||!living.isAlive())){invalidOrder++;continue;}
            if(kind==HywMobOrders.Kind.ATTACK && (target==mob||allies(player.server,mob,target))){invalidOrder++;continue;}
            if(kind==HywMobOrders.Kind.FOLLOW && target==mob){invalidOrder++;continue;}
            BlockPos destination=kind==HywMobOrders.Kind.HOLD?mob.blockPosition():payload.pos();
            if((kind==HywMobOrders.Kind.MOVE || kind==HywMobOrders.Kind.ATTACK_MOVE
                || kind==HywMobOrders.Kind.FOLLOW) && count>1){
                FormationPrefs prefs=formation(id);
                String shape=prefs.shape();
                double step=Math.max(maxWidth,prefs.spacing());
                if(shape.equals("loose") || shape.equals("line_loose"))step*=1.7;
                int index=roster.indexOf(id);
                MobFormationLayout.Slot slot=MobFormationLayout.slot(shape,index,roster.size(),step);
                double direction=prefs.lockedFacing()?prefs.facing():
                    Math.toDegrees(Math.atan2(-(payload.pos().getX()-avgX),payload.pos().getZ()-avgZ));
                double[] delta=MobFormationLayout.rotate(slot,direction);
                if(kind==HywMobOrders.Kind.FOLLOW)
                    FOLLOW_OFFSETS.put(id,BlockPos.containing(delta[0],0,delta[1]));
                else destination=BlockPos.containing(payload.pos().getX()+delta[0],payload.pos().getY(),payload.pos().getZ()+delta[1]);
            } else if(kind!=HywMobOrders.Kind.FOLLOW)FOLLOW_OFFSETS.remove(id);
            // HYW accepts distant move targets, even if their chunks are not
            // currently loaded. The mob pathing goal uses loaded waypoints.
            if(kind!=HywMobOrders.Kind.FOLLOW && kind!=HywMobOrders.Kind.ATTACK
                && mob.distanceToSqr(destination.getX()+0.5,destination.getY(),destination.getZ()+0.5)>256.0*256.0){invalidOrder++;continue;}
            DirectOrder command=new DirectOrder(kind,destination,
                kind==HywMobOrders.Kind.ATTACK||kind==HywMobOrders.Kind.FOLLOW?target.getUUID():null);
            Deque<DirectOrder> queue=UNIT_ORDERS.computeIfAbsent(id,ignored->new ArrayDeque<>());
            if(!payload.queue())queue.clear();
            if(queue.size()<8){
                queue.addLast(command);
                accepted++;
                // Apply immediately, not at the next 40-tick strategic update.
                if(!payload.queue() || queue.size()==1){
                    if(kind==HywMobOrders.Kind.MOVE)mob.setTarget(null);
                    BlockPos initial=(kind==HywMobOrders.Kind.ATTACK || kind==HywMobOrders.Kind.FOLLOW)
                        ?(kind==HywMobOrders.Kind.FOLLOW
                            ?target.blockPosition().offset(FOLLOW_OFFSETS.getOrDefault(id,BlockPos.ZERO))
                            :target.blockPosition()):destination;
                    setMovement(mob,kind,initial,command.targetId());
                    installGoal(mob);
                }
            }
        }
        // The acknowledgement distinguishes a missing HYW client hook from a mob AI problem.
        if(!payload.ids().isEmpty()) {
            String acknowledgement="Mob F4: "+accepted+"/"+seen.size()+" units accepted "+verb.replace('_',' ');
            if(accepted==0 && !seen.isEmpty())
                acknowledgement+=" (not loaded "+unavailable+", not owned "+unowned+
                    ", not deployed "+unregistered+", invalid order "+invalidOrder+")";
            player.displayClientMessage(Component.literal(acknowledgement),true);
            long now=level.getGameTime();
            if(now-LAST_ACK.getOrDefault(player.getUUID(),-1000L)>=100L){
                LAST_ACK.put(player.getUUID(),now);
                player.sendSystemMessage(Component.literal(acknowledgement));
            }
        }
    }
    private static HywMobOrders.Order f4Order(ServerLevel level,Mob mob) {
        Deque<DirectOrder> queue=UNIT_ORDERS.get(mob.getUUID());
        if(queue==null)return null;
        int patrolRotations=0;
        while(!queue.isEmpty()) {
            DirectOrder direct=queue.peekFirst();
            HywMobOrders.Order order=directOrder(level,direct);
            boolean arrived=(direct.kind()==HywMobOrders.Kind.MOVE || direct.kind()==HywMobOrders.Kind.ATTACK_MOVE
                    || direct.kind()==HywMobOrders.Kind.PATROL)
                && (hasFlightController(mob)
                    ? mob.distanceToSqr(direct.point().getX()+0.5,flightTargetY(mob,direct.point()),direct.point().getZ()+0.5)<9.0
                    : mob.distanceToSqr(direct.point().getCenter())<5.0);
            if(direct.kind()==HywMobOrders.Kind.ATTACK_MOVE && mob.getTarget()!=null && mob.getTarget().isAlive())
                arrived=false;
            if(direct.kind()==HywMobOrders.Kind.PATROL && arrived) {
                if(queue.size()>1 && ++patrolRotations<queue.size()){
                    queue.addLast(queue.removeFirst());continue;
                }
                return order; // One patrol point behaves like a guard post.
            }
            if(order==null) {queue.removeFirst();continue;}
            if(arrived) {
                queue.removeFirst();
                if(queue.isEmpty()) {
                    // A completed move becomes a guard order; do not let vanilla
                    // wandering immediately reclaim the soldier.
                    queue.addLast(new DirectOrder(HywMobOrders.Kind.HOLD,direct.point(),null));
                    return new HywMobOrders.Order(HywMobOrders.Kind.HOLD,direct.point(),null,null);
                }
                continue;
            }
            return order;
        }
        UNIT_ORDERS.remove(mob.getUUID());
        return null;
    }
    /** A HYW dragged line is a separate server-authoritative F4 formation order. */
    static void applyDraggedFormation(ServerPlayer player,MobF4DragPayload request){
        if(request.ids().size()>40 || request.start()==null || request.end()==null)return;
        if(!Float.isFinite(request.facing()))return;
        if(request.start().distSqr(request.end())>256.0*256.0)return;
        ServerLevel level=player.serverLevel();
        List<UUID> ids=request.ids().stream().distinct().sorted().toList();
        int accepted=0;
        for(int index=0;index<ids.size();index++){
            UUID id=ids.get(index);
            Entity entity=level.getEntity(id);
            if(!(entity instanceof Mob mob) || !entity.isAlive() ||
                !player.getUUID().equals(owner(entity)) || patrolId(entity)==null ||
                !PatrolManager.isActiveRecruitedUnit(player.server,id,player.getUUID()))continue;
            double portion=ids.size()==1?0.5:(double)index/(ids.size()-1);
            BlockPos target=BlockPos.containing(
                request.start().getX()*(1-portion)+request.end().getX()*portion,
                request.start().getY()*(1-portion)+request.end().getY()*portion,
                request.start().getZ()*(1-portion)+request.end().getZ()*portion);
            if(mob.distanceToSqr(target.getCenter())>256.0*256.0)continue;
            FORMATIONS.put(id,formation(id).withShape("dragged").withFacing(request.facing()));
            Deque<DirectOrder> orders=UNIT_ORDERS.computeIfAbsent(id,ignored->new ArrayDeque<>());
            if(!request.queue())orders.clear();
            if(orders.size()>=8)continue;
            orders.addLast(new DirectOrder(HywMobOrders.Kind.MOVE,target,null));
            if(!request.queue()||orders.size()==1){
                mob.setTarget(null);
                setMovement(mob,HywMobOrders.Kind.MOVE,target,null);
                installGoal(mob);
            }
            accepted++;
        }
        if(!ids.isEmpty())player.displayClientMessage(
            Component.literal("Mob F4: "+accepted+"/"+ids.size()+" units accepted dragged formation"),true);
    }

    private static boolean isActiveSelection(ServerPlayer player,UUID company) {
        // Validate against live, server-owned company soldiers before accepting any command.
        for(Entity entity:player.serverLevel().getAllEntities()) {
            if(company.equals(patrolId(entity)) && player.getUUID().equals(owner(entity)) && entity.isAlive())return true;
        }
        return false;
    }
    private MobUnitBridge() { }

    static void enlist(ServerLevel level,Mob mob,UUID owner){
        mob.getPersistentData().putUUID(OWNER,owner);
        KingdomMobAllegiance.markOwnerRealm(level.getServer(),mob,owner);
        var player=level.getServer().getPlayerList().getPlayer(owner);
        if(player!=null){
            PlayerTeam team=level.getScoreboard().getPlayersTeam(player.getScoreboardName());
            if(team!=null)level.getScoreboard().addPlayerToTeam(mob.getScoreboardName(),team);
        }
        mob.setPersistenceRequired();
        installGoal(mob);
    }
    private static void installGoal(Mob mob){
        if(GOAL_INSTALLED.add(mob))
            ((MobGoalSelectorAccessor)mob).bannerclaim$getGoalSelector()
                .addGoal(0,new MobRegimentCommandGoal(mob));
    }
    @SubscribeEvent public static void restoreRecruitedGoal(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Mob mob
            && owner(mob)!=null && patrolId(mob)!=null)installGoal(mob);
    }
    static void release(Entity entity){
        MOVEMENT.remove(entity.getUUID());
        FLYING_ORDERS.remove(entity.getUUID());
        BLOCKED_FLIGHT_TICKS.remove(entity.getUUID());
        DRAGON_STRIKE_TICK.remove(entity.getUUID());
        MOVEMENT_MODE.remove(entity.getUUID());
        TARGETS.remove(entity.getUUID());
        UNIT_ORDERS.remove(entity.getUUID());
        FORMATIONS.remove(entity.getUUID());
        FOLLOW_OFFSETS.remove(entity.getUUID());
        if(entity instanceof Mob mob)GOAL_INSTALLED.remove(mob);
        if(entity.getPersistentData().hasUUID(OWNER)) {
            entity.level().getScoreboard().removePlayerFromTeam(entity.getScoreboardName());
        }
    }
    static UUID owner(Entity entity){
        return entity!=null&&entity.getPersistentData().hasUUID(OWNER)
            ? entity.getPersistentData().getUUID(OWNER):null;
    }
    static boolean allies(MinecraftServer server,Entity first,Entity second){
        return KingdomMobAllegiance.allied(server,first,second);
    }
    /** Compatibility API for existing F4 and staff commands. ALL combat
     * decisions themselves use kingdom-level KingdomMobAllegiance. */
    static UUID affiliation(Entity entity){
        return KingdomMobAllegiance.owner(entity);
    }
    /** Physical target changes for all affiliated mobs regardless of which
     * mod registered their EntityType. Explicit player orders cannot convert a
     * neutral or allied kingdom into a lawful combat target. */
    @SubscribeEvent public static void target(LivingChangeTargetEvent event){
        if(!(event.getEntity() instanceof Mob mob)||mob.level().isClientSide())return;
        if(!(event.getNewAboutToBeSetTarget() instanceof LivingEntity other))return;
        MinecraftServer server=mob.getServer();
        if(server==null||!KingdomMobAllegiance.affiliated(server,mob))return;
        // Stationary ranks do not chase every hostile contact merely because
        // it was detected. The regiment controls the approach; HYW retains
        // native combat once opponents reach the appropriate defense distance.
        if(!BannerAI.allowsNativeTarget(mob,other)){
            event.setCanceled(true);return;
        }
        Boolean targetPolicy=PatrolManager.targetPolicyDecision(mob,other);
        if(KingdomMobAllegiance.affiliated(server,other)){
            if(!KingdomMobAllegiance.hostile(server,mob,other)
                || Boolean.FALSE.equals(targetPolicy))
                event.setCanceled(true);
            return;
        }
        if(targetPolicy!=null){
            if(!targetPolicy)event.setCanceled(true);
            return;
        }
        // All enlisted troops (not every wild mob) retain the preexisting
        // restriction against unsolicited attacks on nonmonster civilians.
        if(owner(mob)!=null && !(other instanceof Monster)
            &&mob.getLastHurtByMob()!=other)event.setCanceled(true);
    }

    static void tick(ServerLevel level,UUID owner,Collection<UUID> ids,int destinationX,int destinationZ,boolean marching){
        // Only scan the ten deployed company slots. Never scan the whole world or
        // tick more than PatrolManager's existing server cadence (40 ticks).
        List<Mob> troops=new ArrayList<>(10);
        Entity leader=null;
        for(UUID id:ids){
            Entity entity=level.getEntity(id);
            if(entity==null||!entity.isAlive())continue;
            if(leader==null && HywMobOrders.isHyw(entity))leader=entity;
            if(entity instanceof Mob mob && owner.equals(owner(entity)))troops.add(mob);
        }
        // The command staff can also command an all-mob company with no HYW lead.
        // In a mixed company a direct staff order for mobs takes precedence; F4
        // commands on HYW soldiers still control their native AI independently.
        DirectOrder direct=null;
        if(!troops.isEmpty()) {
            UUID company=patrolId(troops.get(0));
            if(company!=null)direct=ORDERS.get(company);
        }
        HywMobOrders.Order command=direct==null ? bestHywOrder(level,ids) : directOrder(level,direct);
        if(command==null && leader!=null)command=HywMobOrders.order(leader);
        int index=0;
        for(Mob mob:troops){
            // F4 individual selection overrides company/staff orders for this mob only.
            HywMobOrders.Order unitCommand=f4Order(level,mob);
            HywMobOrders.Order activeCommand=unitCommand!=null?unitCommand:command;
            LivingEntity current=mob.getTarget();
            if(current!=null&&KingdomMobAllegiance.affiliated(level.getServer(),current)
                &&!KingdomMobAllegiance.hostile(level.getServer(),mob,current))
                mob.setTarget(null);
            if(activeCommand!=null){
                switch(activeCommand.kind()){
                    case HOLD -> {
                        // Hold the ground but retain defensive combat targeting.
                        if(activeCommand.position()!=null)
                            setMovement(mob,HywMobOrders.Kind.HOLD,activeCommand.position(),null);
                    }
                    case ATTACK -> {
                        attack(level,mob,activeCommand.enemy());
                        if(activeCommand.enemy()!=null)setMovement(mob,HywMobOrders.Kind.ATTACK,
                            activeCommand.enemy().blockPosition(),activeCommand.enemy().getUUID());
                    }
                    case FOLLOW -> {
                        if(activeCommand.follow()!=null && activeCommand.follow().isAlive()){
                            BlockPos followPoint=activeCommand.follow() instanceof LivingEntity living
                                ?followPosition(mob,living):activeCommand.follow().blockPosition();
                            setMovement(mob,HywMobOrders.Kind.FOLLOW,followPoint,activeCommand.follow().getUUID());
                            moveNear(level,mob,followPoint.getX(),followPoint.getY(),followPoint.getZ(),unitCommand!=null?-1:index);
                        }
                    }
                    case MOVE, ATTACK_MOVE, PATROL -> {
                        if(activeCommand.enemy()!=null && !allies(level.getServer(),mob,activeCommand.enemy()))
                            attack(level,mob,activeCommand.enemy());
                        else if(activeCommand.kind()==HywMobOrders.Kind.MOVE)mob.setTarget(null);
                        if(mob.getTarget()==null || !mob.getTarget().isAlive()){
                            BlockPos p=activeCommand.position();
                            if(p!=null){
                                // Stay close to the HYW group; do not run dozens of
                                // blocks ahead of their formation target.
                                double x=p.getX(),y=p.getY(),z=p.getZ();
                                if(unitCommand==null && leader!=null && leader.distanceToSqr(x,y,z)>144){
                                    x=leader.getX();y=leader.getY();z=leader.getZ();
                                }
                                moveNear(level,mob,x,y,z,unitCommand!=null?-1:index);
                                setMovement(mob,activeCommand.kind(),BlockPos.containing(x,y,z),
                                    activeCommand.kind()==HywMobOrders.Kind.ATTACK_MOVE && mob.getTarget()!=null
                                        ? mob.getTarget().getUUID():null);
                            }
                        }
                    }
                    case RALLY -> {
                        if(mob.getTarget()==null||!mob.getTarget().isAlive())
                            moveNear(level,mob,leader.getX(),leader.getY(),leader.getZ(),index);
                    }
                }
            } else if(leader!=null) {
                // HYW formation holds, falls back, or is between orders.
                if(mob.getTarget()==null||!mob.getTarget().isAlive())
                    moveNear(level,mob,leader.getX(),leader.getY(),leader.getZ(),index);
            } else if(marching && (mob.getTarget()==null||!mob.getTarget().isAlive())) {
                // A ten-mob company has no HYW combatant to mirror, but obeys
                // the same virtual-company destination and attack priorities.
                double cruiseY=mob.getY()-(mob instanceof net.minecraft.world.entity.FlyingMob ||
                    mob instanceof net.minecraft.world.entity.ambient.Bat?5.0:0.0);
                moveNear(level,mob,destinationX,cruiseY,destinationZ,index);
            }
            if(activeCommand==null && leader==null && !marching)
                setMovement(mob,null,null,null);
            index++;
        }
    }
    /** Prefer an explicitly commanded HYW soldier over a currently idle squadmate. */
    private static HywMobOrders.Order bestHywOrder(ServerLevel level,Collection<UUID> ids) {
        HywMobOrders.Order best=null;
        int bestRank=-1;
        for(UUID id:ids) {
            Entity member=level.getEntity(id);
            if(member==null||!HywMobOrders.isHyw(member))continue;
            HywMobOrders.Order order=HywMobOrders.order(member);
            if(order==null)continue;
            int rank=switch(order.kind()) {
                case ATTACK -> 6;
                case FOLLOW -> 5;
                case MOVE,ATTACK_MOVE -> 4;
                case PATROL -> 3;
                case HOLD -> 2;
                case RALLY -> 1;
            };
            if(rank>bestRank) {bestRank=rank;best=order;}
        }
        return best;
    }
    private static HywMobOrders.Order directOrder(ServerLevel level,DirectOrder order) {
        Entity target=order.targetId()==null?null:level.getEntity(order.targetId());
        LivingEntity enemy=order.kind()==HywMobOrders.Kind.ATTACK && target instanceof LivingEntity living ? living:null;
        if(order.kind()==HywMobOrders.Kind.ATTACK && (enemy==null || !enemy.isAlive()))return null;
        if(order.kind()==HywMobOrders.Kind.FOLLOW && (target==null||!target.isAlive()))return null;
        return new HywMobOrders.Order(order.kind(),order.point(),enemy,target);
    }
    private static void attack(ServerLevel level,Mob mob,LivingEntity enemy){
        if(enemy==null||!enemy.isAlive()
            || Boolean.FALSE.equals(PatrolManager.targetPolicyDecision(mob,enemy))
            || allies(level.getServer(),mob,enemy)
            ||KingdomMobAllegiance.affiliated(level.getServer(),enemy)
                &&!KingdomMobAllegiance.hostile(level.getServer(),mob,enemy))return;
        mob.setTarget(enemy);
        // Preserve native melee/ranged/creeper/Ghast/guardian abilities. Passive
        // animals have no combat goals; their controlled attacks are handled by
        // MobRegimentCommandGoal with a bounded cooldown.
        if(mob.distanceToSqr(enemy)>9.0)
            navigate(level,mob,enemy.getX(),enemy.getY(),enemy.getZ());
    }
    private static void moveNear(ServerLevel level,Mob mob,double x,double y,double z,int index){
        if(BannerAI.manages(mob))return;
        double nx=index<0?x:x+((index%5)-2)*2.0;
        double nz=index<0?z:z+((index/5)+1)*2.0;
        if(mob.distanceToSqr(nx,y,nz)>16.0)navigate(level,mob,nx,y,nz);
    }
    private static void navigate(ServerLevel level,Mob mob,double x,double y,double z){
        if(BannerAI.manages(mob))return;
        BlockPos position=BlockPos.containing(x,y,z);
        if(level.hasChunkAt(position)) {
            // Keep the full destination; the per-tick flight controller handles
            // air movement independently of ground navigation.
            MOVEMENT.put(mob.getUUID(),position);
            // Provide immediate feedback, then the temporary movement goal
            // maintains this order between the 40-tick strategic updates.
            if(!hasFlightController(mob) && (mob.getTarget()==null || mob instanceof Animal)
                && mob.distanceToSqr(x,y,z)>4.0)
                mob.getNavigation().moveTo(x,y,z,1.05);
        }
    }
}
