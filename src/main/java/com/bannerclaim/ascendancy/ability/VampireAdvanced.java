package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.bannerclaim.ascendancy.network.BatDiveBurstPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;

/** Server-only advanced blood arts. Never targets players or pet/kingdom troops offensively.
 * A selected spell/ability on the client is NEVER proof of an unlocked Vampire node.
 * Temporary visuals and camera links are cleaned up on expiry or disconnect.
 * No permanent mind control, teleport-through-wall, or world-block edits.
 */
public final class VampireAdvanced {
    private record ShadowMark(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                              Vec3 position, long expires) { }
    private record Ward(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                        Vec3 position, long expires, List<Display.BlockDisplay> effigies) { }
    private record Sigil(UUID victim,long expires) { }
    private record BatShape(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                            long began,long expires,boolean hadNoGravity,boolean hadMayfly,
                            boolean hadFlying,boolean hadInvisibility) { }
    private record BatInput(byte forward,byte strafe,byte climb,float yaw,long received) { }
    private record Possession(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                              Mob puppet, LivingEntity previousTarget, Vec3 body, long expires) { }
    private static final Map<UUID,ShadowMark> ANCHORS=new HashMap<>();
    private static final Map<UUID,Ward> WARDS=new HashMap<>();
    private static final Map<UUID,BatShape> BAT_SHAPES=new HashMap<>();
    private static final Map<UUID,BatInput> BAT_INPUTS=new HashMap<>();
    /** Tracks Veil's optional disguise separately from the original Bat Arts flight.
     * It never owns a second storm, blood cost, or cooldown.
     */
    private static final Set<UUID> VEIL_BATS=new HashSet<>();

    private static final Map<UUID,Possession> POSSESSIONS=new HashMap<>();
    private static final Map<UUID,Long> POSSESSION_LAST_STEER=new HashMap<>();
    private static final Map<UUID,Long> GLAMOURS=new HashMap<>();
    private static final Map<UUID,Sigil> SIGILS=new HashMap<>();
    private static final Map<UUID,Long> CRUCIBLES=new HashMap<>();
    private static final Map<UUID,Long> CRUCIBLE_STRIKES=new HashMap<>();
    private static final Map<UUID,Long> OMENS=new HashMap<>();
    private static final Map<UUID,Long> OMEN_RESPONSES=new HashMap<>();
    private static final Map<UUID,Long> AMBUSH_STRIKES=new HashMap<>();
    private static final Map<UUID,Long> DREAD_AURAS=new HashMap<>();
    private static void finishPossession(ServerPlayer player) {
        Possession held=POSSESSIONS.remove(player.getUUID());
        POSSESSION_LAST_STEER.remove(player.getUUID());
        if(held==null)return;
        // Never leave the camera following a target after control expires, damage, logout or death.
        player.connection.send(new ClientboundSetCameraPacket(player));
        VampireBloodwebRuntime.onPossessionEnded(player);
        if(held.puppet().isAlive() && held.previousTarget()!=null && held.previousTarget().isAlive())
            held.puppet().setTarget(held.previousTarget());
    }
    private static void finishBat(ServerPlayer player){finishBat(player,false);}
    private static void finishBat(ServerPlayer player,boolean landedFromDive) {
        BatShape form=BAT_SHAPES.remove(player.getUUID());
        boolean wasVeiled=VEIL_BATS.remove(player.getUUID());
        BAT_INPUTS.remove(player.getUUID());
        VampireBatArtsRuntime.releaseSlam(player);
        if(form==null)return;
        VampireAudio.reform(player,wasVeiled);
        player.setNoGravity(form.hadNoGravity());
        player.getAbilities().mayfly=form.hadMayfly();
        player.getAbilities().flying=form.hadFlying();
        player.onUpdateAbilities();
        player.fallDistance=0;
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                player.getX(),player.getY()+.9,player.getZ(),22,.65,.9,.65,.045);
        if(!form.hadInvisibility()&&!GLAMOURS.containsKey(player.getUUID()))
            player.removeEffect(MobEffects.INVISIBILITY);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,new com.bannerclaim.ascendancy.network.BatFormStatePayload(player.getId(),false));
        // Only confirmed obstacle collisions emit a Slam shockwave.
    }
    /** The original transformation visuals/flight are reused for Veil's caster,
     * including animation for nearby clients. The exact remaining storm lifetime
     * is used instead of the ordinary Bat Form 190-tick timer.
     */
    private static void enterBat(ServerPlayer player,int duration,boolean fromVeil) {
        if(duration<=0 || BAT_SHAPES.containsKey(player.getUUID()))return;
        var abilities=player.getAbilities();
        long started=player.serverLevel().getGameTime();
        BAT_SHAPES.put(player.getUUID(),new BatShape(player.level().dimension(),
                started,started+duration,player.isNoGravity(),
                abilities.mayfly,abilities.flying,player.hasEffect(MobEffects.INVISIBILITY)));
        if(fromVeil)VEIL_BATS.add(player.getUUID());
        VampireAudio.transform(player,fromVeil);
        abilities.mayfly=true;abilities.flying=false;
        player.onUpdateAbilities();player.setNoGravity(true);
        player.fallDistance=0;
        effect(player,MobEffects.NIGHT_VISION,duration,0);
        effect(player,MobEffects.INVISIBILITY,duration,0);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,new com.bannerclaim.ascendancy.network.BatFormStatePayload(
                        player.getId(),true));
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                player.getX(),player.getY()+1,player.getZ(),44,.8,1,.8,.07);
    }
    /** Only a Veil-owned disguise can be ended by the vortex controller. */
    public static void stopVeilBat(ServerPlayer player) {
        if(VEIL_BATS.contains(player.getUUID()))finishBat(player,false);
    }
    /** Inputs contain intent, never untrusted player positions or impulses. */
    public static void steerBat(ServerPlayer player,byte forward,byte strafe,byte climb,float yaw) {
        if(!BAT_SHAPES.containsKey(player.getUUID())||!Float.isFinite(yaw)
                ||forward<-1||forward>1||strafe<-1||strafe>1||climb<-1||climb>1)return;
        BAT_INPUTS.put(player.getUUID(),new BatInput(forward,strafe,climb,yaw,
                player.serverLevel().getGameTime()));
    }
    public static boolean hasWard(ServerPlayer player){return WARDS.containsKey(player.getUUID());}
    private static void finishWard(ServerPlayer player){finishWard(player,false);}
    private static void finishWard(ServerPlayer player,boolean expiredNaturally) {
        Ward ward=WARDS.remove(player.getUUID());
        if(ward!=null&&expiredNaturally)VampireBloodwebRuntime.onWardReleased(player,ward.position());
        if(ward!=null)for(Display.BlockDisplay display:ward.effigies())
            if(!display.isRemoved())display.discard();
    }
    /** Prevent stale temporary visuals surviving a crash or chunk reload.
     * Called at entity join on the logical server. Newly-created displays are
     * registered in runtime maps before being added to the world.
     */
    public static boolean isKnownTemporary(Entity entity) {
        if(entity.getTags().contains("realmforge_ephemeral_bat"))return false;
        if(entity.getTags().contains("realmforge_ephemeral_hemal_construct"))
            return WARDS.values().stream().anyMatch(v->v.effigies().contains(entity));
        return true;
    }
    public static void clear(ServerPlayer player) {
        ANCHORS.remove(player.getUUID()); finishWard(player);finishPossession(player);finishBat(player);
        VampireBatArtsRuntime.clear(player);
        GLAMOURS.remove(player.getUUID());SIGILS.remove(player.getUUID());CRUCIBLES.remove(player.getUUID());
        CRUCIBLE_STRIKES.remove(player.getUUID());OMENS.remove(player.getUUID());
        OMEN_RESPONSES.remove(player.getUUID());AMBUSH_STRIKES.remove(player.getUUID());
        DREAD_AURAS.remove(player.getUUID());
        VampireMasteryRuntime.clear(player);
    }
    /** Damage to the exposed player's real body immediately breaks the camera link. */
    public static void onDamaged(ServerPlayer player) {
        finishPossession(player);
        // A glamour breaks when struck; Mist Form remains a distinct escape skill.
        if(GLAMOURS.remove(player.getUUID())!=null) {
            player.removeEffect(MobEffects.INVISIBILITY);
            VampireArtFx.sprite(player,6,player,0);
        }
        Long until=OMENS.get(player.getUUID());
        long now=player.serverLevel().getGameTime();
        if(until!=null && now<until && now>=OMEN_RESPONSES.getOrDefault(player.getUUID(),-1000000L)+100) {
            OMEN_RESPONSES.put(player.getUUID(),now);
            // Prophetic escape: the FIRST successful hit grants a short response window.
            effect(player,MobEffects.ABSORPTION,75,0);
            effect(player,MobEffects.MOVEMENT_SPEED,55,1);
        }
    }
    /** Attacks can trigger a conditional bloodcraft mutation or a backstab,
     * unlike generic always-on melee-strength potion bonuses.
     */
    public static void onStrike(ServerPlayer player, LivingEntity victim) {
        if(!enemyOf(player,victim))return;
        long now=player.serverLevel().getGameTime();
        Long expires=CRUCIBLES.get(player.getUUID());
        if(expires!=null && now<expires &&
                now>=CRUCIBLE_STRIKES.getOrDefault(player.getUUID(),-1000000L)+20) {
            Progress progress=Progress.load(player);
            if(progress.blood>=2) {
                progress.blood-=2;progress.save(player);ProgressSync.send(player);
                CRUCIBLE_STRIKES.put(player.getUUID(),now);
                effect(victim,MobEffects.WITHER,75,0);
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        victim.getX(),victim.getY()+.7,victim.getZ(),9,.35,.35,.35,.02);
            }
        }
        Progress p=Progress.load(player);
        if("nightstalker".equals(p.archetype) && player.isShiftKeyDown() &&
                now>=AMBUSH_STRIKES.getOrDefault(player.getUUID(),-1000000L)+60) {
            Vec3 behind=player.position().subtract(victim.position());
            if(behind.horizontalDistanceSqr()>.01 &&
                    victim.getLookAngle().dot(behind.normalize())<-.4) {
                AMBUSH_STRIKES.put(player.getUUID(),now);
                effect(victim,MobEffects.MOVEMENT_SLOWDOWN,50,1);
                p.blood=Math.min(100,p.blood+1);p.save(player);ProgressSync.send(player);
            }
        }
    }

    /** Client steering of a possessed hostile. Movement is pathfinding, never teleporting,
     * and the target mob is resolved from server-only state rather than a client-sent ID.
     */
    public static void steerPossessed(ServerPlayer player,float yaw,int forward,int strafe) {
        Possession possession=POSSESSIONS.get(player.getUUID());
        if(possession==null || !player.isAlive() ||
                player.serverLevel().getGameTime()>=possession.expires() ||
                possession.dimension()!=player.level().dimension() ||
                !possession.puppet().isAlive() || !enemyOf(player,possession.puppet()) ||
                possession.puppet().position().distanceToSqr(possession.body())>18*18)return;
        // Rate-limit actual server ticks, not client tick modulo, which need not align.
        long serverTick=player.serverLevel().getGameTime();
        if(serverTick<POSSESSION_LAST_STEER.getOrDefault(player.getUUID(),-1000000L)+3)return;
        POSSESSION_LAST_STEER.put(player.getUUID(),serverTick);
        double[] motion=PossessionSteering.direction(yaw,forward,strafe);
        if(motion[0]==0 && motion[1]==0)return;
        Mob mob=possession.puppet();
        mob.getNavigation().moveTo(mob.getX()+motion[0]*4,mob.getY(),
                mob.getZ()+motion[1]*4,1.04);
    }

    /** Runtime state is session-bound: no forced gamemode changes or persistent owned mobs. */
    public static void tick(ServerPlayer player) {
        long now=player.serverLevel().getGameTime();
        VampireMasteryRuntime.tick(player);
        VampireBatArtsRuntime.tick(player);
        var bat=BAT_SHAPES.get(player.getUUID());
        if(bat!=null) {
            BatInput input=BAT_INPUTS.get(player.getUUID());
            boolean fresh=input!=null&&now-input.received()<=10;
            if(now>=bat.expires()||player.level().dimension()!=bat.dimension()
                    ||!player.isAlive()||player.isPassenger()||player.isInWater())finishBat(player);
            else {
                boolean slamOwned=!VEIL_BATS.contains(player.getUUID())
                        &&Progress.load(player).unlocked.contains("mod_bat_form__night_dive");
                byte climb=(byte)(fresh?input.climb():0);
                float yaw=fresh?input.yaw():player.getYRot();
                boolean impact=slamOwned&&VampireBatArtsRuntime.tickSlam(player,climb,yaw);
                if(impact)finishBat(player,false);
                else if(!VEIL_BATS.contains(player.getUUID())
                        &&!VampireBatArtsRuntime.slamming(player)
                        &&now-bat.began()>3&&climb<0
                        &&(player.onGround()||player.verticalCollision))finishBat(player,false);
                else {
                    player.setNoGravity(true);
                    if(!VampireBatArtsRuntime.slamming(player)) {
                        Vec3 old=player.getDeltaMovement();
                        double[] motion=BatFlightPhysics.step(old.x,old.y,old.z,
                                fresh?input.forward():0,fresh?input.strafe():0,climb,yaw);
                        if(player.horizontalCollision){motion[0]*=.5;motion[2]*=.5;}
                        player.setDeltaMovement(motion[0],motion[1],motion[2]);
                    }
                    player.hurtMarked=true;player.fallDistance=0;
                    if(player.tickCount%3==0)
                        player.connection.send(new ClientboundSetEntityMotionPacket(player));
                    if(player.tickCount%20==0)
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                                player,new com.bannerclaim.ascendancy.network.BatFormStatePayload(
                                        player.getId(),true));
                    if(player.tickCount%5==0)
                        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                                player.getX(),player.getY()+.75,player.getZ(),
                                3,.3,.3,.3,.008);
                }
            }
        }
        var possession=POSSESSIONS.get(player.getUUID());
        if(possession!=null) {
            if(now>=possession.expires() || player.level().dimension()!=possession.dimension()
                    || !player.isAlive() || !possession.puppet().isAlive()
                    || !enemyOf(player,possession.puppet())
                    || possession.puppet().level()!=player.level()
                    || possession.puppet().position().distanceToSqr(possession.body())>18*18
                    || player.distanceToSqr(possession.body())>6*6) finishPossession(player);
            else {
                // Anchor the vulnerable body, rather than letting its movement be mistaken
                // for direct creature steering. The player observes its commanded puppet.
                player.setDeltaMovement(Vec3.ZERO);
                if(player.distanceToSqr(possession.body())>.75*.75)
                    player.teleportTo(possession.body().x,possession.body().y,possession.body().z);
                if(player.tickCount%12==0)
                    VampireArtFx.tether(player.serverLevel(),player.getEyePosition(),
                            possession.puppet().getEyePosition(),true);
                if(player.tickCount%36==0)
                    VampireArtFx.sprite(player,7,possession.puppet(),45);
            }
        }
        Sigil inscribed=SIGILS.get(player.getUUID());
        if(inscribed!=null){
            Entity entity=player.serverLevel().getEntity(inscribed.victim());
            if(now>=inscribed.expires()||!(entity instanceof LivingEntity marked)
                    ||!enemyOf(player,marked))SIGILS.remove(player.getUUID());
            else if(player.tickCount%8==0) {
                VampireArtFx.sigil(player.serverLevel(),marked,now);
                if(player.tickCount%24==0)VampireArtFx.sprite(player,2,marked,45);
                if(player.tickCount%24==0){
                    for(LivingEntity encroaching:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            marked.getBoundingBox().inflate(2.6),e->e!=marked&&enemyOf(player,e)))
                        effect(encroaching,MobEffects.MOVEMENT_SLOWDOWN,30,0);
                }
            }
        }
        ShadowMark planted=ANCHORS.get(player.getUUID());
        if(planted!=null&&player.tickCount%12==0&&planted.dimension()==player.level().dimension()
                &&now<planted.expires())
            {
                VampireArtFx.anchor(player.serverLevel(),planted.position(),now);
                if(player.tickCount%36==0)VampireArtFx.sprite(player,4,null,planted.position(),45);
            }
        if (player.tickCount % 20 != 0) return;
        // Borrowed Face is infiltration: hostile minds repeatedly forget the caster,
        // instead of simply offering Mist Form's mobility and damage resistance.
        Long glamour=GLAMOURS.get(player.getUUID());
        if(glamour!=null) {
            if(now>=glamour || !player.isAlive()) {
                GLAMOURS.remove(player.getUUID());
                VampireArtFx.sprite(player,6,player,0);
            }
            else {
                VampireArtFx.glamour(player.serverLevel(),player.position(),now);
                VampireArtFx.sprite(player,6,player,45);
                for(LivingEntity enemy:nearby(player,7,10))
                    if(enemy instanceof Mob mob && mob.getTarget()==player)mob.setTarget(null);
            }
        }
        // Empty Throne retains a limited suppressive aura after the initial
        // shockwave. It suppresses only mobs currently attacking the caster.
        Long dread=DREAD_AURAS.get(player.getUUID());
        if(dread!=null) {
            if(now>=dread)DREAD_AURAS.remove(player.getUUID());
            else for(LivingEntity enemy:nearby(player,7,9)) {
                if(enemy instanceof Mob mob && mob.getTarget()==player) {
                    mob.setTarget(null);
                    effect(mob,MobEffects.MOVEMENT_SLOWDOWN,32,0);
                }
            }
        }
        Ward ward=WARDS.get(player.getUUID());
        if(ward==null)return;
        if(now>=ward.expires() || player.level().dimension()!=ward.dimension() || !player.isAlive()
                || ward.effigies().stream().anyMatch(Entity::isRemoved)) {
            finishWard(player,player.isAlive() && player.level().dimension()==ward.dimension() && now>=ward.expires());return;
        }
        // The construct is a visible, stationary blood effigy, with a real area-control effect.
        Progress mastery=Progress.load(player);
        double safeRadius=mastery.unlocked.contains("ca_construct_1")?5.5:4.5;
        double hostileRadius=mastery.unlocked.contains("ca_heart_foundry")?4.5:3.5;
        if (player.position().distanceToSqr(ward.position()) <= safeRadius * safeRadius)
            effect(player,MobEffects.DAMAGE_RESISTANCE,35,0);
        for(LivingEntity mob:player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(ward.position(),ward.position()).inflate(hostileRadius),e->enemyOf(player,e))) {
            if(mastery.unlocked.contains("mod_hemal_construct__sentry") && now%40==0)
                effect(mob,MobEffects.WITHER,45,0);
            effect(mob,MobEffects.WEAKNESS,40,0);
            // Blood ward repels a hostile that breaches the construct's innermost ring.
            if(mob.position().distanceToSqr(ward.position())<=1.7*1.7) {
                Vec3 push=mob.position().subtract(ward.position());
                if(push.horizontalDistanceSqr()>.01)
                    mob.push(push.x*.14, .10, push.z*.14);
            }
        }
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                ward.position().x,ward.position().y+0.6,ward.position().z,14,1.1,.8,1.1,.02);
    }

    private static boolean hostile(LivingEntity entity) {
        return entity.isAlive() && entity instanceof Enemy
                && !(entity instanceof EnderDragon) && !(entity instanceof WitherBoss);
    }
    /** Kingdom affiliation wins over hostile entity classification and vanilla scoreboard teams.
     * A kingdom soldier is only attackable when diplomacy declares an actual war.
     */
    private static boolean enemyOf(ServerPlayer player, LivingEntity victim) {
        if (!VampireAbilities.eligible(player,victim) || victim instanceof EnderDragon
                || victim instanceof WitherBoss) return false;
        String realm = KingdomMobAllegiance.kingdom(player.getServer(), victim);
        if (realm.isEmpty()) return victim instanceof Enemy; // unaffiliated vanilla monster
        String ours = KingdomMobAllegiance.kingdom(player.getServer(), player);
        return !ours.isEmpty() && "HOSTILE".equals(DiplomacyManager.kingdomStatus(player.getServer(), ours, realm));
    }
    private static boolean consentsAsAlly(ServerPlayer donor, ServerPlayer recipient) {
        if (donor.isAlliedTo(recipient)) return true;
        String a = KingdomMobAllegiance.kingdom(donor.getServer(), donor);
        String b = KingdomMobAllegiance.kingdom(donor.getServer(), recipient);
        return !a.isEmpty() && !b.isEmpty() &&
                (a.equals(b) || "ALLY".equals(DiplomacyManager.kingdomStatus(donor.getServer(), a, b)));
    }
    private static List<LivingEntity> nearby(ServerPlayer player, double radius, int cap) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(player.blockPosition()).inflate(radius), e -> enemyOf(player, e)).stream()
                .filter(player::hasLineOfSight)
                .sorted(Comparator.comparingDouble(player::distanceToSqr))
                .limit(cap).toList();
    }
    private static LivingEntity aimedEnemy(ServerPlayer player, double range) {
        LivingEntity victim = VampireAbilities.aimedAt(player, range);
        return victim != null && enemyOf(player, victim) ? victim : null;
    }
    private static void effect(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> kind,
                               int ticks, int amplifier) {
        entity.addEffect(new MobEffectInstance(kind, ticks, amplifier, false, true));
    }
    /** Called from the existing secured /ascendancy cast command. */
    public static String cast(ServerPlayer player, Progress p, String id, long now) {
        if(VampireMasteryRuntime.isPower(id))return VampireMasteryRuntime.cast(player,p,id,now);
        VampireAdvancedBalance.Power power = VampireAdvancedBalance.get(id);
        if (power == null) return "Unknown Vampire blood art.";
        if("body_possession".equals(id) && POSSESSIONS.containsKey(player.getUUID())) {
            finishPossession(player);
            return "Body Possession released; your own sight returns.";
        }
        if (!"vampire".equals(p.primary) || !p.unlocked.contains(id)) return "Unlock " + id.replace('_', ' ') + " first.";
        if("bat_form".equals(id)&&BAT_SHAPES.containsKey(player.getUUID())){
            boolean veiled=VEIL_BATS.contains(player.getUUID());
            finishBat(player,false);
            ProgressSync.send(player);
            return veiled
                    ? "Veil: human form restored. Recast within the vortex to become bats again."
                    : "Bat Arts: your flock reforms into your body.";
        }
        if("bat_form".equals(id)&&VampireBatArtsRuntime.hasSwarm(player)){
            VampireBatArtsRuntime.dismissSwarm(player);
            return "Swarm dismissed; the loyal bats retreat into shadow.";
        }
        if("bat_form".equals(id)&&VampireBatArtsRuntime.hasVeil(player)){
            // Repeated activation during the existing storm is free, even when
            // Bat Arts' regular cast cooldown has not yet recovered.
            if(!VampireBatArtsRuntime.insideVeil(player))
                return "Return inside Veil's 32-block storm to become bats again.";
            int remaining=VampireBatArtsRuntime.veilRemaining(player);
            if(remaining<=0)return "The Veil has faded.";
            enterBat(player,remaining,true);
            ProgressSync.send(player);
            return "Veil: bat-swarm form restored for the remaining "
                    +((remaining+19)/20)+" seconds. Recast to return to human form.";
        }
        if(VampireMasteryRuntime.isCoronated(player) && "bat_form".equals(id))
            return "The siege stance seals your Bat Form.";
        if (!power.archetype().isEmpty() && !power.archetype().equals(p.archetype))
            return "Only the " + power.archetype().replace('_', ' ') + " bloodline can wield this power.";
        if ("body_possession".equals(id) && POSSESSIONS.containsKey(player.getUUID())) {
            finishPossession(player);
            return "Body Possession released; camera restored.";
        }
        if (!VampireAdvancedBalance.ready(now, p.signatureCooldowns.getOrDefault(id, -1000000L), VampireAugments.cooldown(p.unlocked,id,power.cooldownTicks())))
            return "This blood art is still recovering.";
        if (p.blood < VampireAugments.bloodCost(p.unlocked,id,power.bloodCost()))
            return "Requires " + power.bloodCost() + " blood.";

        // Validate targets BEFORE charging blood or starting cooldowns.
        LivingEntity victim = null;
        List<LivingEntity> crowd = List.of();
        ServerPlayer recipient = null;
        int transfer = 0;
        switch (id) {
            case "body_possession" -> {
                victim = aimedEnemy(player, VampireAugments.reach(p.unlocked,id,8));
                if (!(victim instanceof Mob)) return "Aim at a hostile mob within 8 blocks to dominate it.";
                // Requires a second independent hostile; no friendly fire or PvP targets.
                if (nearby(player, 11, 12).size() < 2)
                    return "Dominion requires another hostile creature for your puppet to fight.";
            }
            case "uninvited" -> {
                ShadowMark mark=ANCHORS.get(player.getUUID());
                if(mark==null||mark.dimension()!=player.level().dimension()
                        || player.serverLevel().getGameTime()>mark.expires()) return "Place a Shadow Anchor in this dimension first.";
                if(player.position().distanceToSqr(mark.position())>32*32) return "Your anchor is too far away (maximum 32 blocks).";
                if(player.isPassenger()) return "Dismount before returning to your shadow.";
                Vec3 offset=mark.position().subtract(player.position());
                if(!player.serverLevel().noCollision(player,player.getBoundingBox().move(offset)))
                    return "Your shadow anchor is obstructed; the return cannot be completed safely.";
            }
            case "bat_form" -> {
                if(player.isPassenger()) return "Dismount before entering Bat Form.";
            }
            case "blood_sigils" -> {
                victim = aimedEnemy(player, VampireAugments.reach(p.unlocked,id,9));
                if (victim == null) return "Aim at a visible hostile creature within 9 blocks.";
            }
            case "apex_pursuit" -> {
                if (player.isPassenger()) return "Dismount before pursuing your prey.";
                victim = aimedEnemy(player, VampireAugments.reach(p.unlocked,id,
                        p.unlocked.contains("ns_pursuit_2")?16:14));
                if (victim == null) return "Aim at a visible hostile creature within 14 blocks.";
            }
            case "crimson_dominion" -> {
                crowd = nearby(player, VampireAugments.reach(p.unlocked,id,8), 8);
                if (crowd.isEmpty()) return "No visible enemies to bind in your crimson domain.";
            }
            case "dominion_of_will" -> {
                crowd = nearby(player, VampireAugments.reach(p.unlocked,id,10), p.unlocked.contains("empty_throne") ? 8 : 5);
                if (crowd.isEmpty()) return "No visible enemy minds to overwhelm.";
            }
            case "echoes_of_tomorrow" -> {
                crowd = nearby(player, VampireAugments.reach(p.unlocked,id,16), 8);
                if (crowd.isEmpty()) return "No imminent hostile movements to foresee.";
            }
            case "royal_tribute" -> {
                // Consent and allegiance are both required; never transfer blood to enemies or
                // unsuspecting players. No exchange rate or duplication: donor blood == received blood.
                for (ServerPlayer other : player.serverLevel().players()) {
                    if (other == player || !other.isAlive() || !other.isShiftKeyDown()
                            || !consentsAsAlly(player, other) || player.distanceToSqr(other) > 6 * 6) continue;
                    Progress their = Progress.load(other);
                    if (!"vampire".equals(their.primary)) continue;
                    int amount = VampireAdvancedBalance.transferable(p.blood, their.blood);
                    if (amount > transfer) { transfer = amount; recipient = other; }
                }
                if (recipient == null || transfer == 0)
                    return "A nearby allied Vampire must crouch to accept tribute (you must retain 20 blood).";
            }
            default -> { }
        }

        // Resource and cooldown commits happen only once an actual effect is available.
        p.blood -= VampireAugments.bloodCost(p.unlocked,id,power.bloodCost());
        p.signatureCooldowns.put(id, now);
        String batMessage=null;
        switch (id) {
            case "bat_form" -> {
                // Exclusive behavioral modifiers: Swarm summons followers;
                // Veil creates a stationary storm; Slam retains flying form.
                if(p.unlocked.contains("mod_bat_form__echo_locator")){
                    batMessage=VampireBatArtsRuntime.summon(player,p);
                }else if(p.unlocked.contains("mod_bat_form__decoy_flock")){
                    batMessage=VampireBatArtsRuntime.veil(player,p);
                    // First cast creates the vortex and transforms its caster.
                    // Later casts only flip this form and spend zero blood.
                    enterBat(player,VampireBatArtsRuntime.veilRemaining(player),true);
                }else{
                    int duration=VampireAugments.duration(p.unlocked,id,190);
                    enterBat(player,duration,false);
                }
            }
            case "borrowed_face" -> {
                int duration=VampireAugments.duration(p.unlocked,id,170);
                GLAMOURS.put(player.getUUID(),player.serverLevel().getGameTime()+duration);
                effect(player,MobEffects.INVISIBILITY,duration,0);
                effect(player,MobEffects.WEAKNESS,duration,0);
                for(LivingEntity enemy:nearby(player,6,8))if(enemy instanceof Mob mob)mob.setTarget(null);
            }
            case "body_possession" -> {
                LivingEntity puppet=victim;
                LivingEntity orderTarget=nearby(player,11,12).stream().filter(e->e!=puppet).findFirst().orElse(null);
                if(puppet instanceof Mob mob && orderTarget!=null) {
                    LivingEntity previous=mob.getTarget();
                    mob.setTarget(orderTarget);
                    effect(mob,MobEffects.DAMAGE_BOOST,VampireAugments.duration(p.unlocked,id,120),0);
                    effect(mob,MobEffects.MOVEMENT_SPEED,VampireAugments.duration(p.unlocked,id,120),0);
                    int duration=VampireAugments.duration(p.unlocked,id,120);
                    effect(player,MobEffects.MOVEMENT_SLOWDOWN,duration,4);
                    effect(player,MobEffects.WEAKNESS,duration,1);
                    finishPossession(player);
                    POSSESSIONS.put(player.getUUID(),new Possession(player.level().dimension(),mob,
                            previous,player.position(),player.serverLevel().getGameTime()+duration));
                    // A camera packet changes only the player's view. Unlike setCamera(),
                    // it does not teleport the vulnerable body to the possessed mob.
                    player.connection.send(new ClientboundSetCameraPacket(mob));
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Possessing a hostile: WASD to steer; recast or take damage to end."),true);
                }
            }
            case "shadow_anchor" -> {
                ANCHORS.put(player.getUUID(),new ShadowMark(player.level().dimension(),
                        player.position(),player.serverLevel().getGameTime()+1200));
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(),player.getY(),player.getZ(),20,.7,.3,.7,.02);
            }
            case "uninvited" -> {
                ShadowMark mark=ANCHORS.remove(player.getUUID());
                for(LivingEntity enemy:nearby(player,4,8))
                    effect(enemy,MobEffects.MOVEMENT_SLOWDOWN,VampireAugments.duration(p.unlocked,id,60),1);
                player.teleportTo(mark.position().x,mark.position().y,mark.position().z);
                effect(player,MobEffects.DAMAGE_RESISTANCE,60,0);
            }
            case "hemal_construct" -> {
                finishWard(player);
                // Non-interactive 3-D display blocks form a blood altar: no
                // equipment, item drops, block placement, or loot duplication.
                Vec3 site=player.position();
                List<Display.BlockDisplay> effigies=new java.util.ArrayList<>();
                double[][] pieces={{0,0,0},{-.75,.65,0},{.75,.65,0},{0,1.0,0}};
                String[] materials={"minecraft:nether_wart_block","minecraft:red_stained_glass",
                        "minecraft:red_stained_glass","minecraft:crying_obsidian"};
                for(int i=0;i<pieces.length;i++) {
                    Display.BlockDisplay display=new Display.BlockDisplay(EntityType.BLOCK_DISPLAY,player.serverLevel());
                    CompoundTag data=new CompoundTag();
                    CompoundTag state=new CompoundTag();state.putString("Name",materials[i]);
                    data.put("block_state",state);
                    display.load(data);
                    display.setPos(site.x+pieces[i][0],site.y+pieces[i][1],site.z+pieces[i][2]);
                    display.addTag("realmforge_ephemeral_hemal_construct");
                    effigies.add(display);
                }
                // Declare ownership before addFreshEntity fires EntityJoinLevelEvent.
                WARDS.put(player.getUUID(),new Ward(player.level().dimension(),site,
                        player.serverLevel().getGameTime()+VampireAugments.duration(p.unlocked,id,180),
                        List.copyOf(effigies)));
                for(Display.BlockDisplay display:effigies)player.serverLevel().addFreshEntity(display);
                effect(player,MobEffects.ABSORPTION,VampireAugments.duration(p.unlocked,id,180),0);
            }
            case "blood_sigils" -> {
                SIGILS.put(player.getUUID(),new Sigil(victim.getUUID(),
                        player.serverLevel().getGameTime()+VampireAugments.duration(p.unlocked,id,140)));
                effect(victim, MobEffects.GLOWING, VampireAugments.duration(p.unlocked,id,140), 0);
                effect(victim, MobEffects.MOVEMENT_SLOWDOWN, VampireAugments.duration(p.unlocked,id,100), 1);
                effect(victim, MobEffects.WITHER, VampireAugments.duration(p.unlocked,id,80), 0);
                if (p.unlocked.contains("crimson_threads")) {
                    int spread = 0;
                    for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            victim.getBoundingBox().inflate(4.0), e -> enemyOf(player, e))) {
                        if (other == victim || !victim.hasLineOfSight(other)) continue;
                        effect(other, MobEffects.MOVEMENT_SLOWDOWN, 70, 0);
                        effect(other, MobEffects.WITHER, 50, 0);
                        if (++spread >= 3) break;
                    }
                }
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        victim.getX(), victim.getY() + 0.8, victim.getZ(), 18, .4, .5, .4, .06);
            }
            case "apex_pursuit" -> {
                Vec3 direction = victim.position().subtract(player.position()).normalize();
                Vec3 momentum = player.getDeltaMovement();
                player.setDeltaMovement(momentum.x * .2 + direction.x * 1.45,
                        Math.max(.32, direction.y * .5 + .4), momentum.z * .2 + direction.z * 1.45);
                player.hurtMarked = true;
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                effect(victim, MobEffects.GLOWING, VampireAugments.duration(p.unlocked,id,140), 0);
                effect(player, MobEffects.MOVEMENT_SPEED,
                        p.unlocked.contains("ns_pursuit_3")?140:100, 1);
                if (p.unlocked.contains("between_heartbeats")) {
                    effect(player, MobEffects.INVISIBILITY, 50, 0);
                    effect(player, MobEffects.DAMAGE_BOOST, 70, 0);
                }
            }
            case "crimson_dominion" -> {
                for (LivingEntity enemy : crowd) {
                    if(p.unlocked.contains("bs_command_3") && enemy instanceof Mob mob && mob.getTarget()==player)
                        mob.setTarget(null);
                    effect(enemy, MobEffects.MOVEMENT_SLOWDOWN, 120, 1);
                    effect(enemy, MobEffects.WEAKNESS, 120, 1);
                    effect(enemy, MobEffects.GLOWING, 120, 0);
                }
                effect(player, MobEffects.DAMAGE_RESISTANCE, 120, 0);
                if (p.unlocked.contains("royal_tribute")) player.heal(Math.min(4, crowd.size()));
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(), player.getY() + 1, player.getZ(), 36, 3, 1, 3, .02);
            }
            case "dominion_of_will" -> {
                if(p.unlocked.contains("empty_throne"))
                    DREAD_AURAS.put(player.getUUID(),player.serverLevel().getGameTime()+120);
                for (LivingEntity enemy : crowd) {
                    effect(enemy, MobEffects.MOVEMENT_SLOWDOWN,
                            p.unlocked.contains("empty_throne") ? 180 : 120, 2);
                    effect(enemy, MobEffects.WEAKNESS,
                            p.unlocked.contains("empty_throne") ? 180 : 120, 1);
                    if (enemy instanceof Mob mob) mob.setTarget(null); // temporary aggression break, not permanent allegiance
                    if (p.unlocked.contains("dl_terror_3"))effect(enemy,MobEffects.BLINDNESS,45,0);
                }
                effect(player, MobEffects.DAMAGE_BOOST, 140, 0);
                if (p.unlocked.contains("empty_throne")) effect(player, MobEffects.DAMAGE_RESISTANCE, 140, 0);
            }
            case "living_crucible" -> {
                effect(player, MobEffects.ABSORPTION, 200, 1);
                effect(player, MobEffects.REGENERATION, 120, 0);
                effect(player, MobEffects.DAMAGE_BOOST, 200, 0);
                player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE,
                        player.getX(), player.getY() + 1, player.getZ(), 25, .6, .7, .6, .03);
            }
            case "echoes_of_tomorrow" -> {
                OMENS.put(player.getUUID(),player.serverLevel().getGameTime()+
                        VampireAugments.duration(p.unlocked,id,180));
                for (LivingEntity enemy : crowd) effect(enemy, MobEffects.GLOWING, 180, 0);
                effect(player, MobEffects.MOVEMENT_SPEED, 140, 1);
                effect(player, MobEffects.DAMAGE_RESISTANCE, 120, 0);
            }
            case "royal_tribute" -> {
                Progress their = Progress.load(recipient);
                their.blood = VampireBalance.clamp(their.blood + transfer);
                p.blood -= transfer;
                their.save(recipient);
                ProgressSync.send(recipient);
                recipient.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "A Blood Sovereign grants you " + transfer + " blood."), true);
            }
            default -> { }
        }
        p.save(player);
        ProgressSync.send(player);
        VampireBloodwebRuntime.afterCast(player,p,id,victim,player.position());
        return switch (id) {
            case "bat_form" -> batMessage!=null?batMessage:
                    "Bat Form: fly with WASD and Jump. Hold Sneak to accelerate a Slam if selected; recast to reform.";
            case "borrowed_face" -> "Borrowed Face: your glamour hides you from hostile eyes.";
            case "body_possession" -> "Body Possession: watch through a commanded hostile while your real body remains exposed; damage breaks the trance.";
            case "shadow_anchor" -> "Shadow Anchor: a return point is bound for sixty seconds.";
            case "uninvited" -> "Uninvited: returned to your anchored shadow.";
            case "hemal_construct" -> "Hemal Construct: a visible blood ward effigy repels close enemies and shelters its caster.";
            case "blood_sigils" -> "Blood Sigils: your target is marked with wasting blood.";
            case "apex_pursuit" -> "Apex Pursuit: launch toward your marked quarry.";
            case "crimson_dominion" -> "Crimson Dominion: " + crowd.size() + " hostile creatures bound within your court.";
            case "dominion_of_will" -> "Dominion of Will: " + crowd.size() + " enemies stagger under your command.";
            case "living_crucible" -> "Living Crucible: your flesh becomes a blood-forged bulwark.";
            case "echoes_of_tomorrow" -> "Echoes of Tomorrow: " + crowd.size() + " hostile intentions revealed.";
            case "royal_tribute" -> "Royal Tribute: transferred " + transfer + " blood to " + recipient.getName().getString() + ".";
            default -> "Blood art activated.";
        };
    }

    /** Conditional reactive curse: never charges for a harmless environment hit or friendly attacker. */
    public static void fatebound(ServerPlayer player, Entity attacker) {
        if (!(attacker instanceof LivingEntity living) || !enemyOf(player, living)) return;
        Progress p = Progress.load(player);
        if (!"vampire".equals(p.primary) || !"sanguine_oracle".equals(p.archetype)
                || !p.unlocked.contains("fatebound") || p.blood < 8) return;
        long now = player.getServer().getTickCount();
        if (!VampireAdvancedBalance.ready(now, p.signatureCooldowns.getOrDefault("fatebound", -1000000L), 240)) return;
        p.blood -= 8;
        p.signatureCooldowns.put("fatebound", now);
        p.save(player);
        effect(living, MobEffects.WEAKNESS, 120, 1);
        effect(living, MobEffects.MOVEMENT_SLOWDOWN, 120, 1);
        effect(living, MobEffects.GLOWING, 120, 0);
        ProgressSync.send(player);
    }
    private VampireAdvanced() { }
}
