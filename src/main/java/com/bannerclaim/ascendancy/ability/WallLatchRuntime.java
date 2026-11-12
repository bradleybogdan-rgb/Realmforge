package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative indefinite wall grip. Recast Predator's Leap after its
 * real cooldown ends; never grant an automatic jump when letting go.
 */
public final class WallLatchRuntime {
    private record Grip(double anchorY) { }
    private static final Map<UUID,Grip> GRIPS = new HashMap<>();
    private static final Map<UUID,Long> SUPPRESS_UNTIL = new HashMap<>();
    public static void clear(ServerPlayer player) {
        GRIPS.remove(player.getUUID()); SUPPRESS_UNTIL.remove(player.getUUID());
    }
    public static boolean nextToWall(Player player) {
        if (player.horizontalCollision) return true;
        var bounds=player.getBoundingBox();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var displaced=bounds.move(direction.getStepX()*.16,0,direction.getStepZ()*.16);
            if (!player.level().noCollision(player,displaced)) return true;
        }
        return false;
    }
    /** A fresh leap releases the wall and prevents an immediate re-latch onto it. */
    public static void onLeaped(ServerPlayer player) {
        GRIPS.remove(player.getUUID());
        SUPPRESS_UNTIL.put(player.getUUID(),player.serverLevel().getGameTime()+12);
    }
    public static void tick(ServerPlayer player) {
        UUID id=player.getUUID();
        long now=player.serverLevel().getGameTime();
        Long suppressed=SUPPRESS_UNTIL.get(id);
        if(suppressed!=null&&now>=suppressed)SUPPRESS_UNTIL.remove(id);
        boolean valid=WallLatchPhysics.eligible(player.isShiftKeyDown(),!player.onGround(),
                nextToWall(player),player.isPassenger(),player.isInWater(),
                player.isAlive()&&!player.isFallFlying())
                &&now>=SUPPRESS_UNTIL.getOrDefault(id,0L);
        if(!valid){GRIPS.remove(id);return;}
        Progress p=Progress.load(player);
        if(!"vampire".equals(p.primary)||!p.unlocked.contains("mod_predators_leap__wall_latch")){
            GRIPS.remove(id);return;
        }
        Grip grip=GRIPS.get(id);
        if(grip==null) {
            grip=new Grip(player.getY());
            GRIPS.put(id,grip);
            player.serverLevel().playSound(null,player.blockPosition(),
                    SoundEvents.SPIDER_STEP,SoundSource.PLAYERS,.45f,.65f);
        }
        Vec3 motion=player.getDeltaMovement();
        player.setPos(player.getX(),grip.anchorY(),player.getZ());
        player.setDeltaMovement(motion.x*.25,WallLatchPhysics.verticalSpeed(0,0,motion.y),motion.z*.25);
        player.fallDistance=0;
        player.hurtMarked=true;
        if(player.tickCount%3==0)player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
    private WallLatchRuntime() { }
}
