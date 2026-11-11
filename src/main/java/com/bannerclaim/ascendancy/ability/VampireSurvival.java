package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Low-frequency server-owned Vampire survival and passive skill runtime.
 * World scans are limited to one local scan per Vampire every four seconds.
 * Sunlight penalties never apply in non-skylight dimensions, rain, or under roofs.
 */
public final class VampireSurvival {
    // Hold still in shadow to prime one skillful hunt. Releasing Shift does not
    // instantly cancel the prepared strike; it fades after six seconds.
    private static final Map<UUID,Long> STALKING=new HashMap<>();
    private static final Map<UUID,Long> PATIENT_READY=new HashMap<>();
    public static void clear(ServerPlayer player) {
        STALKING.remove(player.getUUID());PATIENT_READY.remove(player.getUUID());
    }
    public static boolean consumePreparedHunt(ServerPlayer player) {
        Long until=PATIENT_READY.remove(player.getUUID());
        return until!=null && until>=player.serverLevel().getGameTime();
    }

    public static boolean sunlight(ServerPlayer player) {
        return player.serverLevel().dimensionType().hasSkyLight()
                && player.serverLevel().isDay()
                && !player.serverLevel().isRaining()
                && !player.isInWater()
                && player.serverLevel().canSeeSky(player.blockPosition());
    }
    public static void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0) {
            // Falling often lasts less than an 80-tick passive refresh: check Soft Landing in flight.
            if (player.tickCount % 5 == 0 && !player.onGround() && player.getDeltaMovement().y < -0.3) {
                Progress p=Progress.load(player);
                if ("vampire".equals(p.primary) && p.unlocked.contains("soft_landing"))
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 35, 0, true, false));
            }
            return;
        }
        Progress p=Progress.load(player);
        if (!"vampire".equals(p.primary) || !player.isAlive()) return;
        boolean sun=sunlight(player);
        if(p.unlocked.contains("patient_hunter") && player.isShiftKeyDown() && !sun && p.blood>=20
                && player.getDeltaMovement().horizontalDistanceSqr()<.004) {
            long now=player.serverLevel().getGameTime();
            if(PATIENT_READY.getOrDefault(player.getUUID(),0L)<=now) {
                PATIENT_READY.remove(player.getUUID());
                Long start=STALKING.putIfAbsent(player.getUUID(),now);
                if(start!=null && now-start>=40) {
                    PATIENT_READY.put(player.getUUID(),now+120);
                    STALKING.remove(player.getUUID());
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Patient Hunter: ambush prepared (6 seconds)."),true);
                }
            }
        } else STALKING.remove(player.getUUID());
        if (p.blood < 30) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, p.blood < 10 ? 1 : 0, true, false));
        }
        if (sun) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 65, 0, true, false));
            if (p.blood < 30) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 65, 0, true, false));
            // The sun is a serious danger to exhausted Vampires, not instant death at noon.
            if (p.blood <= VampireBalance.SUN_DAMAGE_THRESHOLD && player.tickCount % 100 == 0)
                player.hurt(player.damageSources().onFire(), 1.0F);
        }
        if (player.tickCount % 80 == 0) {
            if (p.unlocked.contains("night_senses") && !sun)
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 180, 0, true, false));
            if (p.unlocked.contains("silent_predator") && player.isShiftKeyDown() && !sun && p.blood >= Math.max(24,30 - VampireAugments.veil(p.unlocked)/4))
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, VampireAugments.duration(p.unlocked,"silent_predator",90), 0, true, false));
            if (p.unlocked.contains("shared_senses") && VampireAbilities.isBonded(player)) {
                LivingEntity bonded=VampireAbilities.bondedTarget(player);
                // Unlike Night Senses this reveals the specific blood-bonded target
                // through terrain, allowing the caster to track its escape.
                if(bonded!=null && VampireAbilities.eligible(player,bonded))
                    bonded.addEffect(new MobEffectInstance(MobEffects.GLOWING,95,0,true,false));
            }
            if ("nightstalker".equals(p.archetype) && !sun && p.blood >= 25)
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 125, 0, true, false));
            if ("dreadlord".equals(p.archetype) && p.blood >= 60)
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 125, 0, true, false));
            if (p.unlocked.contains("heartbeat_tracking") || p.unlocked.contains("echoes_of_tomorrow")
                    || "sanguine_oracle".equals(p.archetype)) revealPrey(player,p);
        }
        // Sovereign Circulation converts an excess blood reserve into emergency
        // protection rather than simply stacking a second regeneration bonus.
        if(player.tickCount%100==0 && p.unlocked.contains("sovereign_circulation") &&
                !sun && p.blood>=95 && player.getHealth() < player.getMaxHealth()*.5f &&
                !player.hasEffect(MobEffects.ABSORPTION)) {
            p.blood-=6;
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,110,0,true,true));
            p.save(player);ProgressSync.send(player);
        }
        if (player.tickCount % 100 == 0 && VampireBalance.canRecover(p.blood, sun, player.getHealth() < player.getMaxHealth())) {
            int cost=VampireBalance.recoveryCost(p.unlocked.contains("sovereign_circulation"),
                    "blood_sovereign".equals(p.archetype));
            p.blood=VampireBalance.clamp(p.blood-cost);
            player.heal(VampireAugments.recovery(p.unlocked));
            p.save(player);
            ProgressSync.send(player);
        }
    }
    private static void revealPrey(ServerPlayer player, Progress p) {
        // Revelation is limited to enemy mobs, never players, tameables, or neutral creatures.
        // Glowing is only applied to a few wounded targets, avoiding large permanent entity updates.
        int marked=0;
        for (LivingEntity entity : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(player.blockPosition()).inflate(VampireAugments.reach(p.unlocked,"heartbeat_tracking",12)), e -> e instanceof Enemy && e.isAlive() && VampireAbilities.eligible(player,e))) {
            if (entity.getHealth() >= entity.getMaxHealth() && !p.unlocked.contains("echoes_of_tomorrow")
                    && !"sanguine_oracle".equals(p.archetype)) continue;
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false));
            if (++marked >= 4) break;
        }
    }
    private VampireSurvival() {}
}
