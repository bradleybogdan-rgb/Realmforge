package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.BatArtsVisualPayload;
import com.bannerclaim.ascendancy.network.BatDiveBurstPayload;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server authority for three mutually exclusive Bat Form modifiers:
 * inertia Slam, tame virtual Swarm groups, and a fixed-area Veil.
 * Client packets are cosmetic only; no fake mobs or per-bat AI are spawned.
 */
public final class VampireBatArtsRuntime {
    private static final int MAX_PICKUPS=3;
    private static final String SAVED_SWARM_COUNT="realmforge_tame_bat_swarms";
    private static final String CAPTIVE_TAG="realmforge_bat_slam_captive";
    private static final String PREV_AI="realmforge_slam_previous_ai";
    private static final String PREV_GRAVITY="realmforge_slam_previous_gravity";
    private record Captive(Mob mob,boolean hadNoAi,boolean hadNoGravity) {}
    private static final class Slam {
        final long started;
        final List<Captive> caught=new ArrayList<>();
        double speed;
        Slam(long started){this.started=started;}
    }
    private static final class Swarm {
        Vec3 point;
        UUID targetId;
        long nextBite;
        Swarm(Vec3 point){this.point=point;}
    }
    private record Court(List<Swarm> groups,
                         net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {}
    private record Veil(Vec3 center,long ends,
                        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {}
    private static final Map<UUID,Slam> SLAMS=new HashMap<>();
    private static final Map<UUID,Court> COURTS=new HashMap<>();
    private static final Map<UUID,Veil> VEILS=new HashMap<>();
    private static final Map<UUID,Boolean> SLAM_SPENT=new HashMap<>();
    /** One audio budget for the whole player's flock, not one per bat/group. */
    private static final Map<UUID,Long> LAST_BITE_CUE=new HashMap<>();

    public static boolean slamming(ServerPlayer p){return SLAMS.containsKey(p.getUUID());}
    public static boolean hasSwarm(ServerPlayer p){return COURTS.containsKey(p.getUUID());}
    public static boolean hasVeil(ServerPlayer p){return VEILS.containsKey(p.getUUID());}
    /** Remaining storm lifetime, not the unrelated Bat Arts cooldown. */
    public static int veilRemaining(ServerPlayer p) {
        Veil veil=VEILS.get(p.getUUID());
        if(veil==null||veil.dimension()!=p.level().dimension())return 0;
        return (int)Math.max(0,Math.min(1400,veil.ends()-p.serverLevel().getGameTime()));
    }
    /** Restrict transformation to the actual 2x2-chunk effect area. */
    public static boolean insideVeil(ServerPlayer p) {
        Veil veil=VEILS.get(p.getUUID());
        int remaining=veilRemaining(p);
        return veil!=null && VampireVeilRules.toggleAllowed(
                veil.dimension()==p.level().dimension(),p.isAlive(),remaining,
                VampireVeilRules.within(p.getX(),p.getY(),p.getZ(),
                        veil.center().x,veil.center().y,veil.center().z));
    }

    /** Compact server-owned HUD snapshot. Mode: 0 idle, 1 Slam, 2 Swarm, 3 Veil.
     * Durations and summon counts are sampled from actual live controllers,
     * never inferred from cosmetic client animation packets.
     */
    public record Meter(byte mode,int remaining,int total,int current,int capacity) { }
    public static Meter meter(ServerPlayer player,Progress progress) {
        UUID id=player.getUUID();
        long now=player.serverLevel().getGameTime();
        Slam slam=SLAMS.get(id);
        if(slam!=null) {
            int total=BatSlamPhysics.boostTicks(
                    VampireAugments.level(progress.unlocked,"bat_form","duration"));
            int remaining=Math.max(0,total-(int)Math.max(0,now-slam.started));
            return new Meter((byte)1,remaining,total,0,0);
        }
        Court court=COURTS.get(id);
        if(court!=null) {
            int capacity=BatSlamPhysics.swarmCount(
                    VampireAugments.level(progress.unlocked,"bat_form","reach"));
            return new Meter((byte)2,0,0,Math.min(5,court.groups().size()),capacity);
        }
        Veil veil=VEILS.get(id);
        if(veil!=null) {
            int total=BatSlamPhysics.veilTicks(
                    VampireAugments.level(progress.unlocked,"bat_form","duration"));
            int remaining=(int)Math.max(0,Math.min(total,veil.ends()-now));
            return new Meter((byte)3,remaining,total,0,0);
        }
        return new Meter((byte)0,0,0,0,0);
    }

    private static void play(ServerPlayer player,net.minecraft.sounds.SoundEvent sound,float volume,float pitch){
        player.serverLevel().playSound(null,player.blockPosition(),sound,SoundSource.PLAYERS,volume,pitch);
    }
    private static void visual(ServerPlayer owner,byte kind,int index,Vec3 at,int flags,int life) {
        if(!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return;
        var packet=new BatArtsVisualPayload(owner.getId(),kind,(byte)index,
                at.x,at.y,at.z,(byte)flags,life);
        for(ServerPlayer viewer:owner.serverLevel().players())
            if(viewer==owner||viewer.distanceToSqr(at)<96*96)
                PacketDistributor.sendToPlayer(viewer,packet);
    }
    public static String summon(ServerPlayer owner,Progress p) {
        dismissSwarm(owner);
        int ranks=VampireAugments.level(p.unlocked,"bat_form","reach");
        int count=BatSlamPhysics.swarmCount(ranks);
        List<Swarm> groups=new ArrayList<>(count);
        for(int i=0;i<count;i++)groups.add(new Swarm(owner.getEyePosition()));
        COURTS.put(owner.getUUID(),new Court(groups,owner.level().dimension()));
        owner.getPersistentData().putInt(SAVED_SWARM_COUNT,count);
        VampireAudio.swarmSummon(owner);
        owner.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                owner.getX(),owner.getY()+1,owner.getZ(),36,1.1,1.0,1.1,.07);
        for(int i=0;i<count;i++)visual(owner,(byte)1,i,owner.getEyePosition(),0,18);
        return "Swarm: "+count+" loyal bat "+(count==1?"flock":"flocks")+" summoned. Hold Sneak to form a defensive wall; cast again to dismiss.";
    }
    public static void dismissSwarm(ServerPlayer player) {
        stopSwarm(player,true);
    }
    private static void stopSwarm(ServerPlayer player,boolean forget) {
        Court court=COURTS.remove(player.getUUID());
        LAST_BITE_CUE.remove(player.getUUID());
        if(forget)player.getPersistentData().remove(SAVED_SWARM_COUNT);
        if(court!=null&&forget)VampireAudio.swarmDismiss(player);
        if(court!=null)for(int i=0;i<court.groups().size();i++)
            visual(player,(byte)1,i,court.groups().get(i).point,0,0);
    }
    /** Preserve loyal flocks through player clone/death, like tame companions. */
    public static void copySavedSwarm(net.minecraft.world.entity.player.Player previous,
                                      net.minecraft.world.entity.player.Player replacement) {
        int count=previous.getPersistentData().getInt(SAVED_SWARM_COUNT);
        if(count>0)replacement.getPersistentData().putInt(SAVED_SWARM_COUNT,
                Math.max(1,Math.min(5,count)));
    }
    private static void recoverSwarm(ServerPlayer owner,int count) {
        List<Swarm> groups=new ArrayList<>(count);
        for(int i=0;i<count;i++)groups.add(new Swarm(owner.getEyePosition()));
        COURTS.put(owner.getUUID(),new Court(groups,owner.level().dimension()));
        // Tame swarms survive reconnects without a second cast or duplicate cost.
    }
    public static String veil(ServerPlayer p,Progress progress) {
        removeVeil(p);
        long now=p.serverLevel().getGameTime();
        int ranks=VampireAugments.level(progress.unlocked,"bat_form","duration");
        int ticks=BatSlamPhysics.veilTicks(ranks);
        Veil active=new Veil(p.position(),now+ticks,p.level().dimension());
        VEILS.put(p.getUUID(),active);
        VampireAudio.veilStart(p,active.center);
        p.serverLevel().sendParticles(ParticleTypes.GUST_EMITTER_LARGE,
                active.center.x,active.center.y+1.4,active.center.z,4,2,1,2,.04);
        visual(p,(byte)2,0,active.center,0,48);
        return "Veil: an enormous bat vortex engulfs a 32-block-wide zone for "+ticks/20+" seconds.";
    }
    public static void removeVeil(ServerPlayer p) {
        Veil veil=VEILS.remove(p.getUUID());
        if(veil!=null) {
            // Only the disguise ends here. The normal cooldown is untouched,
            // and it is never possible to stay in bat form beyond Veil expiry.
            VampireAdvanced.stopVeilBat(p);
            VampireAudio.veilEnd(p,veil.center);
            visual(p,(byte)2,0,veil.center,0,0);
        }
    }
    public static void clear(ServerPlayer p) {
        releaseSlam(p);
        stopSwarm(p,false);
        removeVeil(p);
        SLAM_SPENT.remove(p.getUUID());
    }
    private static void restore(Captive c) {
        if(!c.mob.isRemoved()){
            c.mob.setNoAi(c.hadNoAi);
            c.mob.setNoGravity(c.hadNoGravity);
            c.mob.getPersistentData().remove(CAPTIVE_TAG);
            c.mob.getPersistentData().remove(PREV_AI);
            c.mob.getPersistentData().remove(PREV_GRAVITY);
        }
    }
    /** A crash mid-Slam must not leave a creature with AI or gravity disabled. */
    public static void recoverOrphanedCaptive(net.minecraft.world.entity.Entity entity) {
        if(!(entity instanceof Mob mob)||!mob.getPersistentData().getBoolean(CAPTIVE_TAG))return;
        mob.setNoAi(mob.getPersistentData().getBoolean(PREV_AI));
        mob.setNoGravity(mob.getPersistentData().getBoolean(PREV_GRAVITY));
        mob.getPersistentData().remove(CAPTIVE_TAG);
        mob.getPersistentData().remove(PREV_AI);
        mob.getPersistentData().remove(PREV_GRAVITY);
    }
    public static void releaseSlam(ServerPlayer player) {
        Slam slam=SLAMS.remove(player.getUUID());
        if(slam!=null)for(Captive c:slam.caught)restore(c);
        SLAM_SPENT.remove(player.getUUID());
    }
    /** Returns true only when a confirmed obstacle or large enemy has caused impact.
     * Caller must then end Bat Form; releaseSlam restores every captive on cancellation.
     */
    public static boolean tickSlam(ServerPlayer p,int climb,float yaw) {
        UUID owner=p.getUUID();
        Slam slam=SLAMS.get(owner);
        long now=p.serverLevel().getGameTime();
        if(slam==null) {
            if(climb>=0||p.onGround()||SLAM_SPENT.containsKey(owner))return false;
            slam=new Slam(now);
            SLAMS.put(owner,slam);
            SLAM_SPENT.put(owner,true);
            VampireAudio.slamBuild(p,.22f);
        }
        Progress tuning=Progress.load(p);
        int ranks=VampireAugments.level(tuning.unlocked,"bat_form","duration");
        int controlRank=VampireAugments.level(tuning.unlocked,"bat_form","control");
        int catchRank=VampireAugments.level(tuning.unlocked,"bat_form","reach");
        int elapsed=(int)Math.max(0,now-slam.started);
        if(elapsed>=BatSlamPhysics.boostTicks(ranks)){
            // The boost has a fixed active window, not indefinite high-speed flight.
            releaseSlam(p);
            SLAM_SPENT.put(owner,true);
            return false;
        }
        if(elapsed>2&&(p.horizontalCollision||p.verticalCollision||p.onGround())) {
            impact(p,slam);return true;
        }
        // Passing through an enemy below humanoid size captures it without an immediate explosion.
        for(LivingEntity candidate:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(.36*(1+.08*catchRank),.32*(1+.08*catchRank),.36*(1+.08*catchRank)),
                e->VampireBloodwebRuntime.hostile(p,e))) {
            if(!(candidate instanceof Mob mob)||!candidate.isAlive())continue;
            if(slam.caught.stream().anyMatch(c->c.mob==mob))continue;
            boolean canCarry=mob.getBbWidth()<=1.2 && mob.getBbHeight()<=2.25
                    && mob.getMaxHealth()<=60 && !mob.isPassenger() && !mob.isVehicle();
            if(canCarry&&slam.caught.size()<MAX_PICKUPS) {
                slam.caught.add(new Captive(mob,mob.isNoAi(),mob.isNoGravity()));
                mob.getPersistentData().putBoolean(CAPTIVE_TAG,true);
                mob.getPersistentData().putBoolean(PREV_AI,mob.isNoAi());
                mob.getPersistentData().putBoolean(PREV_GRAVITY,mob.isNoGravity());
                mob.setNoAi(true);mob.setNoGravity(true);mob.setDeltaMovement(Vec3.ZERO);
                // Notify the caster immediately so client prediction applies carry drag
                // on the very next tick instead of waiting for the 5-tick heartbeat.
                visual(p,(byte)3,0,p.position(),slam.caught.size(),14);
                VampireAudio.slamPickup(p);
            } else if(!canCarry||slam.caught.size()>=MAX_PICKUPS) {
                impact(p,slam);return true; // Large targets and full hands are obstacles.
            }
        }
        Vec3 before=p.getDeltaMovement();
        double[] step=BatSlamPhysics.step(before.x,before.y,before.z,
                yaw,p.getXRot(),elapsed,slam.caught.size(),climb<0,controlRank);
        p.setDeltaMovement(step[0],step[1],step[2]);
        p.hurtMarked=true;p.fallDistance=0;
        slam.speed=BatSlamPhysics.speed(step[0],step[1],step[2]);
        moveCaptives(p,slam);
        if(now%2==0)VampireArtFx.slamTrail(p.serverLevel(),p.position(),p.getDeltaMovement(),
                BatSlamPhysics.trailDensity(slam.speed));
        if(now%16==0)
            VampireAudio.slamBuild(p,(float)Math.min(1,slam.speed/BatSlamPhysics.TOP_SPEED));
        if(now%5==0)visual(p,(byte)3,0,p.position(),slam.caught.size(),14);
        return false;
    }
    private static void moveCaptives(ServerPlayer p,Slam slam) {
        Vec3 look=p.getLookAngle();
        for(int i=0;i<slam.caught.size();i++){
            Captive c=slam.caught.get(i);
            Mob mob=c.mob;
            if(!mob.isAlive()||mob.level()!=p.level()){restore(c);slam.caught.remove(i--);continue;}
            double theta=i*2.4+p.tickCount*.14;
            Vec3 desired=p.position().add(-look.x*.3+Math.cos(theta)*.42,
                    .35+(i%2)*.7,-look.z*.3+Math.sin(theta)*.42);
            Vec3 shift=desired.subtract(mob.position());
            if(p.serverLevel().noCollision(mob,mob.getBoundingBox().move(shift))) {
                mob.setPos(desired.x,desired.y,desired.z);
                mob.setDeltaMovement(Vec3.ZERO);mob.hurtMarked=true;mob.fallDistance=0;
            } else {restore(c);slam.caught.remove(i--);}
        }
    }
    private static void impact(ServerPlayer p,Slam slam) {
        SLAMS.remove(p.getUUID());
        Vec3 center=p.position();
        int rank=VampireAugments.level(Progress.load(p).unlocked,"bat_form","force");
        double force=Math.max(BatSlamPhysics.IMPULSE,slam.speed);
        int i=0;
        for(Captive c:slam.caught){
            restore(c);
            if(!c.mob.isAlive()||c.mob.level()!=p.level())continue;
            double angle=i++*2.399963229728653+p.getYRot()*.0174532925;
            double burst=BatSlamPhysics.shock(force,0,rank)*1.15;
            c.mob.setDeltaMovement(Math.cos(angle)*burst,.65+burst*.13,Math.sin(angle)*burst);
            c.mob.hurtMarked=true;
        }
        for(LivingEntity enemy:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(center,center).inflate(BatSlamPhysics.RADIUS,4,BatSlamPhysics.RADIUS),
                entity->VampireBloodwebRuntime.hostile(p,entity))) {
            if(slam.caught.stream().anyMatch(c->c.mob==enemy))continue;
            Vec3 offset=enemy.position().subtract(center);
            double d=Math.sqrt(offset.x*offset.x+offset.z*offset.z);
            if(d>BatSlamPhysics.RADIUS||!p.hasLineOfSight(enemy))continue;
            double burst=BatSlamPhysics.shock(force,d,rank);
            double angle=d>.01?Math.atan2(offset.z,offset.x):p.getYRot()*.0174532925;
            enemy.push(Math.cos(angle)*burst,.42+burst*.12,Math.sin(angle)*burst);
            enemy.hurtMarked=true;
        }
        VampireAudio.slamImpact(p);
        VampireArtFx.nightDive(p.serverLevel(),center,p.serverLevel().getGameTime());
        BlockPos at=p.blockPosition().below();
        BlockState blocks=p.serverLevel().getBlockState(at);
        if(blocks.isAir())blocks=p.serverLevel().getBlockState(at.below());
        if(!blocks.isAir())p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,blocks),
                center.x,center.y+.25,center.z,95,1.7,.45,1.7,.28);
        p.serverLevel().sendParticles(ParticleTypes.EXPLOSION,center.x,center.y+.35,center.z,
                8,2,.3,2,.05);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new BatDiveBurstPayload(
                p.getId(),center.x,center.y+.65,center.z));
    }

    /** One controller per owner, capped at five billboard flocks, no pathfinding bat entities. */
    public static void tick(ServerPlayer p) {
        UUID owner=p.getUUID();
        Progress progress=Progress.load(p);
        if(!p.isAlive()||!"vampire".equals(progress.primary)) {
            if(!"vampire".equals(progress.primary))p.getPersistentData().remove(SAVED_SWARM_COUNT);
            clear(p);return;
        }
        Court court=COURTS.get(owner);
        if(court==null&&progress.unlocked.contains("mod_bat_form__echo_locator")){
            int saved=p.getPersistentData().getInt(SAVED_SWARM_COUNT);
            if(saved>0) {
                recoverSwarm(p,Math.min(BatSlamPhysics.swarmCount(
                        VampireAugments.level(progress.unlocked,"bat_form","reach")),
                        Math.max(1,Math.min(5,saved))));
                court=COURTS.get(owner);
            }
        }
        if(court!=null) {
            if(court.dimension()!=p.level().dimension()
                    ||!progress.unlocked.contains("mod_bat_form__echo_locator")){
                stopSwarm(p,!progress.unlocked.contains("mod_bat_form__echo_locator"));
            }else tickCourt(p,court);
        }
        Veil veil=VEILS.get(owner);
        if(veil!=null) {
            if(veil.dimension()!=p.level().dimension()
                    ||p.serverLevel().getGameTime()>=veil.ends()
                    ||!progress.unlocked.contains("mod_bat_form__decoy_flock")) {
                removeVeil(p);
            } else {
                // Leaving the square or its vertical envelope reforms the
                // player, but the field persists for its original remaining time.
                if(!insideVeil(p))VampireAdvanced.stopVeilBat(p);
                tickVeil(p,veil);
            }
        }
    }
    /** Shared inexpensive flock steering, avoiding hard wall clipping without
     * giving every bat its own pathfinding brain.
     */
    private static Vec3 moveFlock(ServerPlayer owner,Vec3 from,Vec3 destination,boolean wall){
        Vec3 delta=destination.subtract(from);
        double max=wall?.52:.48;
        Vec3 candidate=delta.length()<=max?destination:from.add(delta.normalize().scale(max));
        if(owner.serverLevel().noCollision(owner,new AABB(candidate,candidate).inflate(.3,.35,.3)))
            return candidate;
        Vec3 higher=candidate.add(0,.70,0);
        if(owner.serverLevel().noCollision(owner,new AABB(higher,higher).inflate(.3,.35,.3)))
            return higher;
        Vec3 side=new Vec3(-delta.z,0,delta.x);
        if(side.lengthSqr()>.01){
            side=side.normalize().scale(.5);
            for(Vec3 attempt:List.of(from.add(side),from.subtract(side))){
                if(owner.serverLevel().noCollision(owner,new AABB(attempt,attempt).inflate(.3,.35,.3)))
                    return attempt;
            }
        }
        return from;
    }
    private static void tickCourt(ServerPlayer p,Court court) {
        long now=p.serverLevel().getGameTime();
        boolean wall=p.isShiftKeyDown();
        Progress progress=Progress.load(p);
        double liftScale=1+.10*VampireAugments.level(
                progress.unlocked,"bat_form","control");
        int biteDelay=Math.max(8,12-VampireAugments.level(progress.unlocked,"bat_form","duration"));
        float biteDamage=.5f*(1+.05f*VampireAugments.level(progress.unlocked,"bat_form","force"));
        if(wall&&now%30==0)VampireAudio.swarmWall(p);
        int n=court.groups().size();
        Vec3 look=p.getLookAngle();
        Vec3 horizontal=new Vec3(look.x,0,look.z);
        if(horizontal.lengthSqr()<.001)horizontal=new Vec3(0,0,1);
        horizontal=horizontal.normalize();
        Vec3 right=new Vec3(-horizontal.z,0,horizontal.x);
        LivingEntity quarry=null;
        if(!wall){
            for(LivingEntity e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    p.getBoundingBox().inflate(13),v->VampireBloodwebRuntime.hostile(p,v))){
                if(quarry==null||p.distanceToSqr(e)<p.distanceToSqr(quarry))quarry=e;
            }
        }
        for(int i=0;i<n;i++) {
            Swarm group=court.groups().get(i);
            Vec3 goal;
            int pose;
            if(wall) {
                goal=p.getEyePosition().add(horizontal.scale(2.0))
                        .add(right.scale((i-(n-1)*.5)*1.35));
                pose=1;
            }else if(quarry!=null) {
                double spin=now*.08+i*2*Math.PI/n;
                goal=quarry.position().add(Math.cos(spin)*.64,
                        quarry.getBbHeight()*.55+Math.sin(spin*1.1)*.38,
                        Math.sin(spin)*.64);
                pose=2;group.targetId=quarry.getUUID();
            }else {
                double spin=now*.045+i*2*Math.PI/n;
                goal=p.position().add(Math.cos(spin)*1.8,
                        1.1+Math.sin(spin*1.5)*.28,Math.sin(spin)*1.8);
                pose=0;group.targetId=null;
            }
            group.point=moveFlock(p,group.point,goal,wall);
            if(wall) {
                // Defensive flutter wall creates space without attacking friends.
                for(LivingEntity foe:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(group.point,group.point).inflate(.85,1.1,.85),
                        e->VampireBloodwebRuntime.hostile(p,e))) {
                    Vec3 away=foe.position().subtract(p.position());
                    if(away.horizontalDistanceSqr()>.01)
                        foe.push(away.x*.08*liftScale,.035*liftScale,
                                away.z*.08*liftScale);
                }
            }else if(quarry!=null&&now>=group.nextBite
                    &&group.point.distanceToSqr(quarry.position().add(0,quarry.getBbHeight()*.5,0))<3.6){
                group.nextBite=now+biteDelay;
                if(quarry.hurt(p.damageSources().playerAttack(p),biteDamage)) {
                    long last=LAST_BITE_CUE.getOrDefault(p.getUUID(),-1000000L);
                    if(now-last>=10){
                        VampireAudio.swarmBite(p,quarry.position());
                        LAST_BITE_CUE.put(p.getUUID(),now);
                    }
                    p.heal(.45f); // real damage landed, no free regeneration when idle
                    p.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                            quarry.getX(),quarry.getY()+quarry.getBbHeight()*.5,quarry.getZ(),
                            3,.32,.3,.32,.025);
                }
            }
            if(now%5==0)visual(p,(byte)1,i,group.point,pose,16);
        }
        // Multiple attacking groups lift the same prey faster and carry it away from owner.
        if(quarry!=null) {
            int attackers=0;
            for(Swarm group:court.groups())
                if(group.point.distanceToSqr(quarry.position().add(0,quarry.getBbHeight()*.5,0))<6.25)attackers++;
            if(attackers>0) {
                Vec3 away=quarry.position().subtract(p.position());
                Vec3 horizontalAway=new Vec3(away.x,0,away.z);
                if(horizontalAway.lengthSqr()>.01)horizontalAway=horizontalAway.normalize();
                quarry.push(horizontalAway.x*(.018*attackers)*liftScale,
                        .028*attackers*liftScale,
                        horizontalAway.z*(.018*attackers)*liftScale);
                quarry.hurtMarked=true;
            }
        }
        if(now%80==0)VampireAudio.swarmAmbient(p);
    }
    private static void tickVeil(ServerPlayer p,Veil veil) {
        long tick=p.serverLevel().getGameTime();
        Vec3 c=veil.center();
        Progress tuning=Progress.load(p);
        int reachRank=VampireAugments.level(tuning.unlocked,"bat_form","reach");
        int forceRank=VampireAugments.level(tuning.unlocked,"bat_form","force");
        int controlRank=VampireAugments.level(tuning.unlocked,"bat_form","control");
        // Every five ticks, rather than querying entities or pushing them twenty
        // times a second. Each pulse is now approximately 4–5x stronger.
        if(VampireHudMath.veilPulse(tick)) {
            for(LivingEntity entity:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    new AABB(c,c).inflate(16,10,16),
                    e->VampireAbilities.eligible(p,e))) {
                if(tick%20==0) {
                    int linger=45+5*controlRank;
                    entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,linger,0,false,true));
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,linger,1,false,true));
                }
                double angle=p.getRandom().nextDouble()*2*Math.PI;
                double edge=Math.min(1,Math.max(
                        Math.abs(entity.getX()-c.x),Math.abs(entity.getZ()-c.z))/16.);
                double strength=(.48+.24*p.getRandom().nextDouble())
                        *(1+.08*reachRank*edge)*(1+.05*forceRank);
                entity.push(Math.cos(angle)*strength,
                        .10+p.getRandom().nextDouble()*.16,
                        Math.sin(angle)*strength);
                entity.hurtMarked=true;
            }
            // The particles remain decoupled from individual creature checks.
            for(int i=0;i<16;i++){
                double a=i*2.399963229728653+tick*.08;
                double radius=3+(i%5)*2.9;
                double x=c.x+Math.cos(a)*radius,z=c.z+Math.sin(a)*radius;
                double y=c.y+1.3+(i%4)*1.3;
                p.serverLevel().sendParticles(ParticleTypes.GUST,x,y,z,1,.05,.2,.05,.04);
            }
            p.serverLevel().sendParticles(ParticleTypes.CLOUD,c.x,c.y+1.2,c.z,
                    12,12,3,12,.025);
        }
        if(tick%25==0)visual(p,(byte)2,0,c,0,55);
        if(tick%80==0)VampireAudio.veilLoop(p,c);
    }
    private VampireBatArtsRuntime(){}
}
