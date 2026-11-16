package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ClaimEvents;
import com.bannerclaim.ascendancy.progression.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

import java.util.Map;
import java.util.WeakHashMap;

public final class PlanarAlignment {
    private static final int COST = 10;
    private static final int COOLDOWN = 1200;
    private static final int EXPIRY = 600;
    private static final double RANGE = 4.5;
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();

    private record Session(ResourceKey<Level> dimension, BlockPos anchor, long expiresAt, AlignmentPuzzle puzzle) {}

    public static int start(ServerPlayer player) {
        Progress progress = Progress.load(player);
        long now = time(player);
        if (!available(player, progress)) return reply(player, false, "Alignment requires the Farstrider trial.");
        if (now < progress.planar.alignmentReadyAt() || now < progress.planar.resources().lockUntil()
                || progress.planar.resources().charge() < COST) {
            return reply(player, false, "Alignment is cooling down or needs 10 Planar Charge.");
        }
        var eye = player.getEyePosition();
        if (!Planeswalker.allChunksLoaded(player.serverLevel(), new AABB(eye, eye.add(player.getLookAngle().scale(RANGE))))) {
            return reply(player, false, "Alignment needs a loaded lodestone.");
        }
        var hit = player.pick(RANGE, 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK
                || !validAnchor(player, player.level().dimension(), block.getBlockPos())) {
            return reply(player, false, "Look at a nearby lodestone in the wilderness to start Alignment.");
        }
        var resources = progress.planar.resources();
        progress.planar = new PlanarState(new PlanarResources(resources.charge() - COST, resources.instability(),
                resources.lockUntil()), progress.planar.stepReadyAt(), now + COOLDOWN);
        progress.save(player);
        Session session = new Session(player.level().dimension(), block.getBlockPos(), now + EXPIRY,
                AlignmentPuzzle.start(java.util.concurrent.ThreadLocalRandom.current()));
        SESSIONS.put(player, session);
        return prompt(player, session.puzzle(), "Align all rings north. Each turn rotates the next ring twice.");
    }

    public static int turn(ServerPlayer player, int ring) {
        Session session = current(player);
        if (session == null) return reply(player, false, "Start Alignment at a nearby lodestone.");
        if (session.puzzle().turnsLeft() == 0) return reply(player, false, "No turns remain. Seal the alignment.");
        var puzzle = session.puzzle().turn(ring);
        SESSIONS.put(player, new Session(session.dimension(), session.anchor(), session.expiresAt(), puzzle));
        return prompt(player, puzzle, "Alignment");
    }

    public static int seal(ServerPlayer player) {
        Session session = current(player);
        if (session == null) return reply(player, false, "Start Alignment at a nearby lodestone.");
        SESSIONS.remove(player);
        Progress progress = Progress.load(player);
        boolean success = session.puzzle().aligned();
        var state = progress.planar;
        var next = state.resources().changeInstability(state.resources().charge(), success ? -25 : 12, time(player));
        progress.planar = new PlanarState(next, state.stepReadyAt(), state.alignmentReadyAt());
        progress.save(player);
        return reply(player, success, success ? "Alignment complete. Instability reduced by up to 25."
                : "Alignment failed. Instability increased.");
    }

    public static void clear(ServerPlayer player) {
        SESSIONS.remove(player);
    }

    private static Session current(ServerPlayer player) {
        Session session = SESSIONS.get(player);
        if (session == null) return null;
        if (time(player) >= session.expiresAt() || !available(player, Progress.load(player))
                || !validAnchor(player, session.dimension(), session.anchor())) {
            clear(player);
            return null;
        }
        return session;
    }

    private static boolean available(ServerPlayer player, Progress progress) {
        return player.isAlive() && !player.isSpectator()
                && PlaneswalkerCatalog.CLASS_ID.equals(progress.primary)
                && PlaneswalkerCatalog.FARSTRIDER.equals(progress.archetype);
    }

    private static boolean validAnchor(ServerPlayer player, ResourceKey<Level> dimension, BlockPos anchor) {
        var level = player.serverLevel();
        if (!level.dimension().equals(dimension) || !level.getWorldBorder().isWithinBounds(anchor)
                || player.getEyePosition().distanceToSqr(anchor.getCenter()) > RANGE * RANGE
                || !Planeswalker.allChunksLoaded(level, new AABB(player.getEyePosition(), anchor.getCenter()))
                || !level.getBlockState(anchor).is(Blocks.LODESTONE)
                || !ClaimEvents.permitsWildernessRiftStep(level, player, anchor)
                || !ClaimEvents.permitsWildernessRiftStep(level, player, player.blockPosition())) return false;
        var hit = level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), anchor.getCenter(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(anchor);
    }

    private static long time(ServerPlayer player) {
        return player.getServer().overworld().getGameTime();
    }

    private static int prompt(ServerPlayer player, AlignmentPuzzle puzzle, String message) {
        return reply(player, true, message + " Inner/Middle/Outer: " + String.join(" / ", puzzle.positions())
                + ". Turns left: " + puzzle.turnsLeft()
                + ". /ascendancy planeswalker align turn <0..2> or align seal");
    }

    private static int reply(ServerPlayer player, boolean success, String message) {
        player.sendSystemMessage(Component.literal(message));
        return success ? 1 : 0;
    }

    private PlanarAlignment() {}
}
