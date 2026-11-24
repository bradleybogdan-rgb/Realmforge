package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ClaimEvents;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

public final class Planeswalker {
    public static final String FIRST_ALIGNMENT = "planeswalker_first_alignment";
    private static final int STEP_SAMPLES = 24;
    private static final double SAMPLE_DISTANCE = .25;
    private static final int RECOVERY_INTERVAL = 20;
    private static final int REJECTED_STEP_DELAY = 5;
    private record Landing(Vec3 position, boolean crossesGap) {}

    /** Explicit operator opt-in for the vertical-slice test. The final Calling requires the discovery ritual. */
    public static boolean beginTrial(ServerPlayer player) {
        Progress progress = Progress.load(player);
        if (!player.isAlive() || player.isSpectator() || !progress.primary.isEmpty()
                || !progress.secondary.isEmpty() || !progress.archetype.isEmpty()) return false;
        PlaneswalkerCatalog.bundled();
        progress.primary = PlaneswalkerCatalog.CLASS_ID;
        progress.archetype = PlaneswalkerCatalog.FARSTRIDER;
        progress.planar = PlanarState.INITIAL;
        progress.save(player);
        ProgressSync.send(player);
        display(player, progress, "Farstrider trial started");
        return true;
    }

    public static boolean unlockRiftStep(ServerPlayer player) {
        Progress progress = Progress.load(player);
        if (!player.isAlive() || player.isSpectator() || !PlaneswalkerCatalog.CLASS_ID.equals(progress.primary)
                || !PlaneswalkerCatalog.FARSTRIDER.equals(progress.archetype)
                || !progress.achievements.contains(FIRST_ALIGNMENT)
                || !progress.unlocked.add(PlaneswalkerCatalog.RIFT_STEP)) return false;
        progress.save(player);
        ProgressSync.send(player);
        return true;
    }

    public static boolean castRiftStep(ServerPlayer player) {
        Progress progress = Progress.load(player);
        if (!eligible(progress)) {
            player.displayClientMessage(Component.literal("Rift Step requires the Farstrider trial."), true);
            return false;
        }
        long now = time(player);
        PlanarState state = progress.planar;
        boolean slipstream = Slipstream.equipped(progress);
        boolean chained = slipstream && Slipstream.canChain(player, now);
        if (Slipstream.active(player) || (now < state.stepReadyAt() && !chained) || !state.resources().canCast(now)) {
            display(player, progress, "Rift Step is unavailable");
            return false;
        }
        if (!canMove(player)) {
            display(player, progress, "You cannot Rift Step in your current state");
            return false;
        }

        ServerLevel level = player.serverLevel();
        Vec3 origin = player.position();
        Vec3 heading = heading(player);
        if (heading.equals(Vec3.ZERO)) {
            display(player, progress, "Look toward a landing");
            return false;
        }
        Landing landing = findArrival(level, player, origin, heading, state.crossing());
        if (landing == null || (chained && !landing.crossesGap())) {
            if (!chained) {
                progress.planar = new PlanarState(state.resources(), now + REJECTED_STEP_DELAY,
                        state.alignmentReadyAt(), state.studyPoints(), state.crossing());
                progress.save(player);
            }
            display(player, progress, chained ? "Chain Current needs a safe landing across open air" : "No safe unclaimed landing ahead");
            return false;
        }

        PlanarResources next = state.resources().spendStep(now);
        progress.planar = new PlanarState(next, now + PlanarResources.STEP_COOLDOWN,
                state.alignmentReadyAt(), state.studyPoints(), state.crossing());
        Vec3 arrival = landing.position();
        if (slipstream && !chained) {
            progress.save(player);
            Slipstream.start(player, heading, origin.distanceTo(arrival), progress.unlocked);
            level.playSound(null, BlockPos.containing(origin), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, .7f, 1.25f);
            display(player, progress, next.lockUntil() > now ? "Planar rupture: new casts locked" : "Slipstream");
            return true;
        }

        Vec3 velocity = player.getDeltaMovement();
        float fallDistance = player.fallDistance;
        player.teleportTo(arrival.x, arrival.y, arrival.z);
        if (chained) {
            Slipstream.consumeChain(player);
            if (progress.unlocked.contains(Slipstream.Upgrade.AIR_CATCH.id) && velocity.y < 0) {
                velocity = new Vec3(velocity.x, 0, velocity.z);
                fallDistance = 0;
            }
        }
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        player.fallDistance = fallDistance;

        boolean mastered = landing.crossesGap() && progress.achievements.add(Slipstream.GAP_STUDY);
        progress.save(player);
        level.sendParticles(ParticleTypes.PORTAL, origin.x, origin.y + 1, origin.z, 18, .25, .35, .25, .08);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, arrival.x, arrival.y + 1, arrival.z, 18, .25, .35, .25, .08);
        level.playSound(null, BlockPos.containing(arrival), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, .65f, 1.25f);
        display(player, progress, next.lockUntil() > now ? "Planar rupture: casting locked"
                : chained ? "Chain Current" : mastered ? "Gap study complete: visit a lodestone to learn Slipstream" : "Rift Step");
        return true;
    }

    static long time(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }

    static boolean eligible(Progress progress) {
        return PlaneswalkerCatalog.CLASS_ID.equals(progress.primary)
                && PlaneswalkerCatalog.FARSTRIDER.equals(progress.archetype)
                && progress.unlocked.contains(PlaneswalkerCatalog.RIFT_STEP);
    }

    static Vec3 heading(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0, look.z);
        return horizontal.lengthSqr() < 1.0e-4 ? Vec3.ZERO : horizontal.normalize();
    }

    static boolean canMove(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
                && !player.isSleeping() && !player.isFallFlying() && !player.isSwimming()
                && !player.isInWaterOrBubble() && !player.isInLava() && !player.isOnFire();
    }

    private static Landing findArrival(ServerLevel level, ServerPlayer player, Vec3 origin, Vec3 heading,
                                       AlignmentPuzzle.Crossing crossing) {
        AABB start = player.getBoundingBox();
        if (!safeVolume(level, player, start)) return null;
        Landing arrival = null;
        int gapSamples = 0;
        boolean crossedGap = false;
        for (int i = 1; i <= STEP_SAMPLES; i++) {
            Vec3 offset = heading.scale(i * SAMPLE_DISTANCE);
            AABB volume = start.move(offset);
            if (!safeVolume(level, player, volume)) break;
            Vec3 candidate = origin.add(offset);
            if (safeFooting(level, player, volume)) {
                if (i >= 4) {
                    arrival = new Landing(candidate, crossedGap);
                    if (crossedGap && crossing == AlignmentPuzzle.Crossing.NEAR) return arrival;
                }
            }
            if (hasFootSupport(level, volume)) gapSamples = 0;
            else if (++gapSamples >= 4) crossedGap = true;
        }
        return arrival;
    }

    private static boolean hasFootSupport(ServerLevel level, AABB volume) {
        BlockPos support = BlockPos.containing((volume.minX + volume.maxX) * .5, volume.minY - .01,
                (volume.minZ + volume.maxZ) * .5);
        return !level.getBlockState(support).getCollisionShape(level, support).isEmpty();
    }

    static boolean canTraverse(ServerPlayer player, Vec3 destination) {
        AABB start = player.getBoundingBox();
        Vec3 delta = destination.subtract(player.position());
        int samples = Math.max(1, Mth.ceil(delta.length() / SAMPLE_DISTANCE));
        for (int i = 0; i <= samples; i++) {
            if (!safeVolume(player.serverLevel(), player, start.move(delta.scale((double)i / samples)))) return false;
        }
        return true;
    }

    static boolean isSafeLanding(ServerPlayer player, Vec3 destination) {
        return safeFooting(player.serverLevel(), player, player.getBoundingBox().move(destination.subtract(player.position())));
    }

    public static void clear(ServerPlayer player) {
        PlanarAlignment.clear(player);
        Slipstream.clear(player);
    }

    private static boolean safeVolume(ServerLevel level, ServerPlayer player, AABB box) {
        if (!level.getWorldBorder().isWithinBounds(box)
                || box.minY < level.getMinBuildHeight() + 1 || box.maxY >= level.getMaxBuildHeight()) return false;
        int minX = Mth.floor(box.minX), maxX = Mth.floor(box.maxX);
        int minZ = Mth.floor(box.minZ), maxZ = Mth.floor(box.maxZ);
        // Collision queries also examine blocks immediately outside the moving body.
        if (!allChunksLoaded(level, box.inflate(1, 0, 1))) return false;
        int bottom = Mth.floor(box.minY);
        int top = Mth.floor(box.maxY);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!ClaimEvents.permitsWildernessRiftStep(level, player, new BlockPos(x, bottom, z))) return false;
                for (int y = bottom; y <= top; y++) {
                    var pos = new BlockPos(x, y, z);
                    var block = level.getBlockState(pos);
                    if (!block.getFluidState().isEmpty() || block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE)
                            || block.is(Blocks.POWDER_SNOW) || block.is(Blocks.SWEET_BERRY_BUSH)
                            || block.is(Blocks.WITHER_ROSE) || block.is(Blocks.NETHER_PORTAL)
                            || block.is(Blocks.END_PORTAL) || block.is(Blocks.END_GATEWAY)) return false;
                }
            }
        }
        return level.noCollision(player, box) && level.getEntityCollisions(player, box).isEmpty();
    }

    static boolean allChunksLoaded(ServerLevel level, AABB volume) {
        for (int x = Mth.floor(volume.minX) >> 4; x <= Mth.floor(volume.maxX) >> 4; x++) {
            for (int z = Mth.floor(volume.minZ) >> 4; z <= Mth.floor(volume.maxZ) >> 4; z++) {
                if (!level.hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    private static boolean safeFooting(ServerLevel level, ServerPlayer player, AABB box) {
        int below = Mth.floor(box.minY - .01);
        if (Math.abs(box.minY - (below + 1.0)) > .05) return false;
        for (int x = Mth.floor(box.minX); x <= Mth.floor(Math.nextDown(box.maxX)); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(Math.nextDown(box.maxZ)); z++) {
                BlockPos pos = new BlockPos(x, below, z);
                var floor = level.getBlockState(pos);
                if (!floor.isFaceSturdy(level, pos, Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)
                        || floor.is(Blocks.CACTUS) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                        || !floor.getFluidState().isEmpty() || !ClaimEvents.permitsWildernessRiftStep(level, player, pos))
                    return false;
            }
        }
        return true;
    }

    public static void tick(ServerPlayer player) {
        Slipstream.tick(player);
        if (player.tickCount % RECOVERY_INTERVAL != 0 || !player.isAlive() || player.isSpectator()
                || !Progress.hasPrimary(player, PlaneswalkerCatalog.CLASS_ID)) return;
        Progress progress = Progress.load(player);
        var state = progress.planar;
        long now = player.getServer().overworld().getGameTime();
        if (now >= state.resources().lockUntil()) {
            boolean resting = player.onGround() && !player.isSprinting() && !player.isOnFire()
                    && player.hurtTime == 0 && now >= state.stepReadyAt();
            var next = state.resources().recover(resting);
            if (!next.equals(state.resources())) {
                progress.planar = state.withResources(next);
                progress.save(player);
            }
        }
        display(player, progress, null);
    }

    private static void display(ServerPlayer player, Progress progress, String feedback) {
        var meters = progress.planar.resources();
        String status = "Planar Charge " + meters.charge() + "/100 | Instability " + meters.instability() + "/100 ("
                + meters.band().name().toLowerCase(Locale.ROOT) + ")";
        long now = player.getServer().overworld().getGameTime();
        long ticks = Math.max(progress.planar.stepReadyAt(), meters.lockUntil()) - now;
        if (ticks > 0) status += " | Ready in " + (ticks / 20 + (ticks % 20 == 0 ? 0 : 1)) + "s";
        player.displayClientMessage(Component.literal(feedback == null ? status : feedback + " | " + status), true);
    }

    private Planeswalker() {}
}
