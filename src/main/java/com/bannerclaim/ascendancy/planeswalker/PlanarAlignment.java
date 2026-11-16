package com.bannerclaim.ascendancy.planeswalker;

import com.bannerclaim.ClaimEvents;
import com.bannerclaim.ascendancy.planeswalker.AlignmentPuzzle.Crossing;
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
    private static final int EXPIRY = COOLDOWN;
    private static final double RANGE = 4.5;
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();

    private record Session(java.util.UUID id, ResourceKey<Level> dimension, BlockPos anchor, long expiresAt, AlignmentPuzzle puzzle) {}

    public record View(String id, AlignmentPuzzle chart, long ticksLeft) {}
    public record Result(boolean success, String message) {}

    public static View view(ServerPlayer player) {
        Session session = current(player);
        return session == null ? null : new View(session.id().toString(), session.puzzle(), session.expiresAt() - time(player));
    }

    public static AlignmentPuzzle practice() {
        return AlignmentPuzzle.start(java.util.concurrent.ThreadLocalRandom.current());
    }

    public static Result startPuzzle(ServerPlayer player) {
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
                resources.lockUntil()), progress.planar.stepReadyAt(), now + COOLDOWN,
                progress.planar.studyPoints(), progress.planar.crossing());
        progress.save(player);
        Session session = new Session(java.util.UUID.randomUUID(), player.level().dimension(), anchor, now + EXPIRY,
                practice());
        SESSIONS.put(player, session);
        return new Result(true, "Match the cairn on the Overworld and Nether charts, then the fracture on the Nether and End charts.");
    }

    public static Result shift(ServerPlayer player, String id, int revision, int sheet, int x, int z) {
        Session session = current(player);
        if (!matches(session, id, revision)) return stale();
        var puzzle = session.puzzle().shift(sheet, x, z);
        SESSIONS.put(player, new Session(session.id(), session.dimension(), session.anchor(), session.expiresAt(), puzzle));
        return new Result(true, puzzle.aligned() ? "Charts aligned. Choose which bank to stabilize." : "");
    }

    public static Result seal(ServerPlayer player, String id, int revision, Crossing crossing) {
        Session session = current(player);
        if (!matches(session, id, revision)) return stale();
        if (crossing == null || !session.puzzle().aligned())
            return new Result(false, "Match both survey marks and choose a bank before sealing.");
        SESSIONS.remove(player);
        Progress progress = Progress.load(player);
        var state = progress.planar;
        var next = state.resources().changeInstability(state.resources().charge(), -25, time(player));
        progress.planar = state.withResources(next).withCrossing(crossing);
        boolean first = progress.achievements.add(Planeswalker.FIRST_ALIGNMENT);
        boolean study = progress.achievements.contains(Slipstream.GAP_STUDY) && progress.planar.studyPoints() < 6;
        if (study) progress.planar = progress.planar.withStudyPoints(progress.planar.studyPoints() + 1);
        progress.save(player);
        String message = crossing.label() + " stabilized. ";
        if (first) message += "First Alignment recorded. Unlock Rift Step in the Ascendancy Atlas.";
        else if (study) message += "Instability reduced and one Slipstream study point earned.";
        else message += "Instability reduced by up to 25.";
        return new Result(true, message);
    }

    public static Result cancel(ServerPlayer player, String id, int revision) {
        if (!matches(current(player), id, revision)) return stale();
        clear(player);
        return new Result(true, "Alignment ended. The charge spent to start it is already committed.");
    }

    private static boolean matches(Session session, String id, int revision) {
        return session != null && session.id().toString().equals(id) && session.puzzle().revision() == revision;
    }

    private static Result stale() {
        return new Result(false, "The chart session changed or ended. Review the current chart.");
    }

    public static int start(ServerPlayer player) {
        var result = startPuzzle(player);
        if (!result.success()) return tell(player, result);
        tell(player, result);
        return show(player);
    }

    public static int show(ServerPlayer player) {
        var view = view(player);
        if (view == null) return tell(player, stale());
        var layers = view.chart().layers();
        return tell(player, new Result(true,
                "Cairn (Overworld / Nether): " + mark(layers.get(0), "cairn") + " / " + mark(layers.get(1), "cairn")
                + ". Fracture (Nether / End): " + mark(layers.get(1), "fracture") + " / " + mark(layers.get(2), "fracture")
                + ". Use align shift <sheet: 1 Nether, 2 End> <x> <z> (-2..2 from chart origin), then align seal <near|far>."));
    }

    private static String mark(AlignmentPuzzle.Layer layer, String kind) {
        var pos = layer.landmark(kind);
        return "(" + pos.x() + ", " + pos.z() + ")";
    }

    public static int shift(ServerPlayer player, int sheet, int x, int z) {
        var view = view(player);
        if (view == null) return tell(player, stale());
        var result = shift(player, view.id(), view.chart().revision(), sheet, x, z);
        if (!result.success()) return tell(player, result);
        return show(player);
    }

    public static int seal(ServerPlayer player, String bank) {
        var view = view(player);
        if (view == null) return tell(player, stale());
        return tell(player, seal(player, view.id(), view.chart().revision(), Crossing.fromId(bank)));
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

    private static int tell(ServerPlayer player, Result result) {
        player.sendSystemMessage(Component.literal(result.message()));
        return result.success() ? 1 : 0;
    }

    private PlanarAlignment() {}
}
