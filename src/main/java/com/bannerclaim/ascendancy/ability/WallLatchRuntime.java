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

/** Server-authoritative Wall Latch, with matching local player prediction.
 * Pinning the Y position during the stationary hold is necessary: modifying
 * vertical velocity alone doesn't stop Minecraft applying gravity next tick.
 */
public final class WallLatchRuntime {
    private record Grip(long began, double anchorY, boolean exhausted) { }
    private static final Map<UUID,Grip> GRIPS = new HashMap<>();
    private static final Map<UUID,Long> REGRIP_AFTER = new HashMap<>();
    public static void clear(ServerPlayer player) {
        GRIPS.remove(player.getUUID()); REGRIP_AFTER.remove(player.getUUID());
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
    public static void tick(ServerPlayer player) {
        UUID id=player.getUUID();
        long now=player.serverLevel().getGameTime();
        boolean candidate=WallLatchPhysics.eligible(player.isShiftKeyDown(),!player.onGround(),
                nextToWall(player),player.isPassenger(),player.isInWater(),
                player.isAlive() && !player.isFallFlying());
        if(!candidate) { release(player,now);return; }
        Progress p=Progress.load(player);
        if(!"vampire".equals(p.primary)||!p.unlocked.contains("mod_predators_leap__wall_latch")||p.blood<=0) {
            release(player,now);return;
        }
        int ranks=VampireAugments.level(p.unlocked,"predators_leap","duration");
        Grip grip=GRIPS.get(id);
        if(grip==null) {
            boolean tired=now<REGRIP_AFTER.getOrDefault(id,-1L);
            grip=new Grip(tired?now-WallLatchPhysics.holdTicks(ranks):now,player.getY(),tired);
            GRIPS.put(id,grip);
            if(!tired)player.serverLevel().playSound(null,player.blockPosition(),
                    SoundEvents.SPIDER_STEP,SoundSource.PLAYERS,.45f,.65f);
        }
        boolean holding=now-grip.began()<WallLatchPhysics.holdTicks(ranks);
        Vec3 motion=player.getDeltaMovement();
        if(holding) {
            // Keep X/Z movement possible while gripping, but prevent any gravity drift.
            player.setPos(player.getX(),grip.anchorY(),player.getZ());
        }
        double y=holding?0:WallLatchPhysics.verticalSpeed(now-grip.began(),ranks,motion.y);
        player.setDeltaMovement(motion.x*.72,y,motion.z*.72);
        player.fallDistance=0;
        player.hurtMarked=true;
        if(player.tickCount%3==0) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
    private static void release(ServerPlayer player,long now) {
        UUID id=player.getUUID();Grip previous=GRIPS.remove(id);
        if(previous!=null){
            REGRIP_AFTER.put(id,now+40);
            // An intentional Shift release kicks away from the wall; walking out of
            // wall range while still crouched never grants free vertical movement.
            if(!player.isShiftKeyDown()&&!player.onGround()){
                Vec3 v=player.getDeltaMovement(),away=player.getLookAngle();
                player.setDeltaMovement(v.x-away.x*.28,Math.max(v.y,.39),v.z-away.z*.28);
                player.hurtMarked=true;player.connection.send(new ClientboundSetEntityMotionPacket(player));
            }
        }
        if(now>=REGRIP_AFTER.getOrDefault(id,0L))REGRIP_AFTER.remove(id);
    }
    private WallLatchRuntime() { }
}
