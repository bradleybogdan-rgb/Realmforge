package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ClaimEvents;
import com.bannerclaim.DiplomacyManager;
import com.bannerclaim.KingdomMobAllegiance;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class Slipstream {
    public static final String ID = "planeswalker/farstrider/rift_step/slipstream";
    public static final String GAP_STUDY = "planeswalker_rift_step_gap";
    static final String EQUIPPED = "planeswalker_slipstream_equipped";
    private static final double PACE = .75;
    private static final int CHAIN_WINDOW = 30;
    private static final int WAKE_LIMIT = 8;
    private static final int PROJECTILE_LIMIT = 4;
    private static final Map<ServerPlayer, Flight> FLIGHTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Chain> CHAINS = new WeakHashMap<>();

    enum Upgrade {
        WAKE_DRAFT("wake_draft"), BANKED_MOMENTUM("banked_momentum"), SLIP_TURN("slip_turn"),
        AIR_CATCH("air_catch"), CHAIN_CURRENT("chain_current"), WIND_SHEAR("wind_shear");

        final String id;
        Upgrade(String slug) { this.id = ID + "/" + slug; }
    }

    public static List<String> upgradeNames() {
        return java.util.Arrays.stream(Upgrade.values()).map(upgrade -> upgrade.id.substring(ID.length() + 1)).toList();
    }

    private record Chain(ResourceKey<Level> dimension, long expiresAt) {}

    private static final class Flight {
        final ResourceKey<Level> dimension;
        final Vec3 initialDirection;
        final Vec3 entryVelocity;
        final float fallDistance;
        final double height;
        final boolean wasSprinting;
        final Set<String> upgrades;
        final Set<Integer> drafted = new HashSet<>();
        final Set<Integer> turned = new HashSet<>();
        Vec3 direction;
        double remaining;

        Flight(ServerPlayer player, Vec3 direction, double distance, Set<String> unlocked) {
            dimension = player.level().dimension();
            initialDirection = this.direction = direction;
            entryVelocity = player.getDeltaMovement();
            fallDistance = player.fallDistance;
            height = player.getY();
            wasSprinting = player.isSprinting();
            remaining = distance;
            upgrades = Set.copyOf(unlocked);
        }

        boolean allows(Upgrade upgrade) { return upgrades.contains(upgrade.id); }
    }

    public record Status(boolean gapStudy, boolean learned, boolean equipped, int studyPoints,
                         List<String> learnedNodes) {}

    public static Status status(Progress progress) {
        return new Status(progress.achievements.contains(GAP_STUDY), progress.unlocked.contains(ID),
                equipped(progress), progress.planar.studyPoints(), java.util.Arrays.stream(Upgrade.values())
                .map(upgrade -> upgrade.id).filter(progress.unlocked::contains).toList());
    }

    public static PlanarAlignment.Result configure(ServerPlayer player, String action, String node) {
        Progress progress = Progress.load(player);
        if (!Planeswalker.eligible(progress) || !Planeswalker.canMove(player))
            return new PlanarAlignment.Result(false, "Unlock Farstrider Rift Step first.");
        if (active(player) || PlanarAlignment.pointedAnchor(player) == null)
            return new PlanarAlignment.Result(false, "Look at a nearby wilderness lodestone while configuring Rift Step.");
        switch (action) {
            case "learn_slipstream" -> {
                if (!progress.achievements.contains(GAP_STUDY) || !progress.unlocked.add(ID))
                    return new PlanarAlignment.Result(false, "Rift Step across an open gap to qualify for Slipstream.");
            }
            case "equip_slipstream" -> {
                if (!progress.unlocked.contains(ID))
                    return new PlanarAlignment.Result(false, "Learn Slipstream before equipping it.");
                progress.unlocked.add(EQUIPPED);
                CHAINS.remove(player);
            }
            case "equip_base" -> {
                progress.unlocked.remove(EQUIPPED);
                CHAINS.remove(player);
            }
            case "learn_slipstream_node" -> {
                var definition = PlaneswalkerCatalog.bundled().nodes().get(node);
                boolean implemented = java.util.Arrays.stream(Upgrade.values()).anyMatch(upgrade -> upgrade.id.equals(node));
                if (!implemented || definition == null || !ID.equals(definition.parent())
                        || !progress.unlocked.contains(ID) || progress.planar.studyPoints() < definition.cost()
                        || !progress.unlocked.add(node)) {
                    return new PlanarAlignment.Result(false, "This upgrade requires Slipstream and an available study point.");
                }
                progress.planar = progress.planar.withStudyPoints(progress.planar.studyPoints() - definition.cost());
            }
            default -> throw new IllegalArgumentException("Unknown Slipstream action.");
        }
        progress.save(player);
        return new PlanarAlignment.Result(true, switch (action) {
            case "learn_slipstream" -> "Slipstream learned. Equip it here to glide with Rift Step.";
            case "equip_slipstream" -> "Slipstream equipped.";
            case "equip_base" -> "Base Rift Step equipped.";
            default -> PlaneswalkerCatalog.bundled().nodes().get(node).name() + " learned.";
        });
    }

    static boolean equipped(Progress progress) {
        return progress.unlocked.contains(ID) && progress.unlocked.contains(EQUIPPED);
    }

    static boolean active(ServerPlayer player) { return FLIGHTS.containsKey(player); }

    static boolean canChain(ServerPlayer player, long now) {
        var chain = CHAINS.get(player);
        if (chain == null) return false;
        if (now >= chain.expiresAt() || !chain.dimension().equals(player.level().dimension())) {
            CHAINS.remove(player);
            return false;
        }
        return true;
    }

    static void start(ServerPlayer player, Vec3 direction, double distance, Set<String> unlocked) {
        CHAINS.remove(player);
        FLIGHTS.put(player, new Flight(player, direction, distance, unlocked));
        tick(player);
    }

    static void consumeChain(ServerPlayer player) { CHAINS.remove(player); }

    public static void clear(ServerPlayer player) {
        FLIGHTS.remove(player);
        CHAINS.remove(player);
    }

    static void tick(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player);
        if (flight == null) return;
        if (!Planeswalker.canMove(player) || !flight.dimension.equals(player.level().dimension())
                || !Progress.hasPrimary(player, PlaneswalkerCatalog.CLASS_ID)) {
            clear(player);
            return;
        }

        double correction = flight.height - player.getY();
        if (Math.abs(correction) > .75) {
            clear(player);
            return;
        }
        double distance = Math.min(PACE, flight.remaining);
        Vec3 adjusted = new Vec3(player.getX(), flight.height, player.getZ());
        if (flight.allows(Upgrade.SLIP_TURN)) {
            Vec3 look = Planeswalker.heading(player);
            if (look.dot(flight.initialDirection) >= .65 && look.dot(flight.direction) < .9998) {
                Vec3 steered = flight.direction.add(look.scale(.19)).normalize();
                Vec3 landing = adjusted.add(steered.scale(flight.remaining));
                if (Planeswalker.canTraverse(player, landing) && Planeswalker.isSafeLanding(player, landing)) {
                    flight.direction = steered;
                    player.serverLevel().sendParticles(ParticleTypes.END_ROD, landing.x, landing.y + .1, landing.z,
                            2, .08, .04, .08, .005);
                }
            }
        }
        Vec3 destination = adjusted.add(flight.direction.scale(distance));
        if (!Planeswalker.canTraverse(player, destination)
                || (flight.remaining <= PACE && !Planeswalker.isSafeLanding(player, destination))) {
            finish(player, flight, false);
            return;
        }

        Vec3 from = player.position();
        player.teleportTo(destination.x, destination.y, destination.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.fallDistance = flight.fallDistance;
        flight.remaining -= distance;

        var level = player.serverLevel();
        level.sendParticles(ParticleTypes.CLOUD, from.x, from.y + .45, from.z, 4, .18, .20, .18, .015);
        if (flight.allows(Upgrade.WAKE_DRAFT)) wake(player, flight, from);
        if (flight.allows(Upgrade.WIND_SHEAR)) shear(player, flight, new AABB(from, destination).inflate(.45, 1.25, .45));
        if (flight.remaining < .001) finish(player, flight, true);
    }

    private static void finish(ServerPlayer player, Flight flight, boolean landed) {
        FLIGHTS.remove(player);
        boolean caught = landed && flight.allows(Upgrade.AIR_CATCH) && flight.entryVelocity.y < 0;
        Vec3 velocity = new Vec3(0, flight.entryVelocity.y, 0);
        if (caught) {
            velocity = Vec3.ZERO;
            player.fallDistance = 0;
        }
        if (landed && flight.wasSprinting && flight.allows(Upgrade.BANKED_MOMENTUM)) {
            Vec3 momentum = flight.direction.scale(Math.clamp(flight.entryVelocity.horizontalDistance(), .28, .52));
            velocity = velocity.add(momentum);
            player.setSprinting(true);
        }
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        if (landed && flight.allows(Upgrade.CHAIN_CURRENT)) {
            CHAINS.put(player, new Chain(player.level().dimension(), Planeswalker.time(player) + CHAIN_WINDOW));
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Chain Current ready: Rift Step across a gap."), true);
        }
    }

    private static void wake(ServerPlayer player, Flight flight, Vec3 origin) {
        if (flight.drafted.add(player.getId())) draft(player);
        if (flight.drafted.size() >= WAKE_LIMIT) return;
        for (ServerPlayer ally : player.serverLevel().getEntitiesOfClass(ServerPlayer.class,
                new AABB(origin, origin).inflate(2), candidate -> candidate != player && candidate.isAlive()
                    && !candidate.isSpectator() && (player.isAlliedTo(candidate)
                    || DiplomacyManager.allied(player.getServer(), player.getUUID(), candidate.getUUID())))) {
            if (!ClaimEvents.permitsWildernessRiftStep(player.serverLevel(), ally, ally.blockPosition())
                    || !flight.drafted.add(ally.getId())) continue;
            draft(ally);
            if (flight.drafted.size() >= WAKE_LIMIT) break;
        }
    }

    private static void draft(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false, true));
    }

    private static void shear(ServerPlayer player, Flight flight, AABB wake) {
        if (flight.turned.size() >= PROJECTILE_LIMIT) return;
        var level = player.serverLevel();
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, wake, candidate ->
                candidate.getOwner() instanceof Enemy && candidate.getDeltaMovement().lengthSqr() > .09
                        && !player.isAlliedTo(candidate.getOwner())
                        && !KingdomMobAllegiance.allied(player.getServer(), player, candidate.getOwner()))) {
            if (!ClaimEvents.permitsWildernessRiftStep(level, player, BlockPos.containing(projectile.position()))
                    || !flight.turned.add(projectile.getId())) continue;
            projectile.setDeltaMovement(projectile.getDeltaMovement().yRot(.28f));
            projectile.hurtMarked = true;
            if (flight.turned.size() >= PROJECTILE_LIMIT) break;
        }
    }

    private Slipstream() {}
}
