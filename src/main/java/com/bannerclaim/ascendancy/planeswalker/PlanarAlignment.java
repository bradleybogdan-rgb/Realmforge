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

    private record Session(java.util.UUID id, ResourceKey<Level> dimension, BlockPos anchor, long expiresAt, AlignmentPuzzle puzzle) {}

    public record View(String id, int revision, int inner, int middle, int outer, int turnsLeft) {}
    public record Result(boolean success, String message) {}

    public static View view(ServerPlayer player) {
        Session session = current(player);
        if (session == null) return null;
        var puzzle = session.puzzle();
        return new View(session.id().toString(), AlignmentPuzzle.TURN_BUDGET - puzzle.turnsLeft(),
                puzzle.inner(), puzzle.middle(), puzzle.outer(), puzzle.turnsLeft());
    }

    public static Result interact(ServerPlayer player, String operation, int ring, String id, int revision) {
        if (operation.equals("start")) return startPuzzle(player);
        View view = view(player);
        if (view == null || !view.id().equals(id) || view.revision() != revision) {
            return new Result(false, "The alignment changed. Review the current rings and try again.");
        }
        return switch (operation) {
            case "turn" -> turnRing(player, ring);
            case "seal" -> sealPuzzle(player);
            case "cancel" -> {
                clear(player);
                yield new Result(true, "Alignment ended. The charge spent to start it is already committed.");
            }
            default -> throw new IllegalArgumentException("Unknown Alignment action.");
        };
    }

    public static int start(ServerPlayer player) { return tell(player, startPuzzle(player)); }
    public static int turn(ServerPlayer player, int ring) { return tell(player, turnRing(player, ring)); }
    public static int seal(ServerPlayer player) { return tell(player, sealPuzzle(player)); }

    private static Result startPuzzle(ServerPlayer player) {
        Progress progress = Progress.load(player);
        long now = time(player);
        if (!available(player, progress)) return new Result(false, "Alignment requires the Farstrider trial.");
        if (now < progress.planar.alignmentReadyAt() || now < progress.planar.resources().lockUntil()
                || progress.planar.resources().charge() < COST) {
            return new Result(false, "Alignment is cooling down or needs 10 Planar Charge.");
        }
        var anchor = pointedAnchor(player);
        if (anchor == null) {
            return new Result(false, "Look at a nearby lodestone in the wilderness to start Alignment.");
        }
        var resources = progress.planar.resources();
        progress.planar = new PlanarState(new PlanarResources(resources.charge() - COST, resources.instability(),
                resources.lockUntil()), progress.planar.stepReadyAt(), now + COOLDOWN, progress.planar.studyPoints());
        progress.save(player);
        Session session = new Session(java.util.UUID.randomUUID(), player.level().dimension(), anchor, now + EXPIRY,
                AlignmentPuzzle.start(java.util.concurrent.ThreadLocalRandom.current()));
        SESSIONS.put(player, session);
        return prompt(session.puzzle(), "Align all rings north. Each turn rotates the next ring twice.");
    }

    private static Result turnRing(ServerPlayer player, int ring) {
        Session session = current(player);
        if (session == null) return new Result(false, "Start Alignment at a nearby lodestone.");
        if (session.puzzle().turnsLeft() == 0) return new Result(false, "No turns remain. Seal the alignment.");
        var puzzle = session.puzzle().turn(ring);
        SESSIONS.put(player, new Session(session.id(), session.dimension(), session.anchor(), session.expiresAt(), puzzle));
        return prompt(puzzle, "Alignment");
    }

    private static Result sealPuzzle(ServerPlayer player) {
        Session session = current(player);
        if (session == null) return new Result(false, "Start Alignment at a nearby lodestone.");
        SESSIONS.remove(player);
        Progress progress = Progress.load(player);
        boolean success = session.puzzle().aligned();
        var state = progress.planar;
        var next = state.resources().changeInstability(state.resources().charge(), success ? -25 : 12, time(player));
        progress.planar = state.withResources(next);
        boolean first = success && progress.achievements.add(Planeswalker.FIRST_ALIGNMENT);
        boolean study = success && progress.achievements.contains(Slipstream.GAP_STUDY)
                && progress.planar.studyPoints() < 6;
        if (study) progress.planar = progress.planar.withStudyPoints(progress.planar.studyPoints() + 1);
        progress.save(player);
        if (first) return new Result(true, "First Alignment recorded. Unlock Rift Step in the Ascendancy Atlas.");
        if (study) return new Result(true, "Alignment complete. Instability reduced and one Slipstream study point earned.");
        return new Result(success, success ? "Alignment complete. Instability reduced by up to 25."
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

    static BlockPos pointedAnchor(ServerPlayer player) {
        var eye = player.getEyePosition();
        if (!Planeswalker.allChunksLoaded(player.serverLevel(), new AABB(eye, eye.add(player.getLookAngle().scale(RANGE))))) return null;
        var hit = player.pick(RANGE, 1, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && validAnchor(player, player.level().dimension(), block.getBlockPos())) return block.getBlockPos();
        return null;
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

    private static Result prompt(AlignmentPuzzle puzzle, String message) {
        return new Result(true, message + " Inner/Middle/Outer: " + String.join(" / ", puzzle.positions())
                + ". Turns left: " + puzzle.turnsLeft()
                + ". /ascendancy planeswalker align turn <0..2> or align seal");
    }

    private static int tell(ServerPlayer player, Result result) {
        player.sendSystemMessage(Component.literal(result.message()));
        return result.success() ? 1 : 0;
    }

    private PlanarAlignment() {}
}
