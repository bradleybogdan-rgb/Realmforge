package com.bannerclaim.ascendancy.ability;

import com.bannerclaim.ascendancy.network.VampireAbilityHudPayload;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One bounded HUD sample for a player. Uses the same persisted cooldowns and
 * live controllers that decide casts and active effects. 10-tick heartbeat plus
 * the normal immediate progress-sync path keep multiplayer overlays current.
 */
public final class VampireAbilityHudServer {
    private static int base(String id) {
        var advanced=VampireAdvancedBalance.get(id);
        if(advanced!=null)return advanced.cooldownTicks();
        return switch(id) {
            case "hunt_mark" -> 160;
            case "blood_scent" -> 200;
            case "graveguard" -> 260;
            case "heart_rupture" -> 240;
            case "shadow_anchor" -> 300;
            case "fatebound" -> 240;
            default -> 0; // No invented cooldown for continuously held powers.
        };
    }
    private static void add(List<VampireAbilityHudPayload.Cooldown> list,Progress p,
                            String id,long now,long began,int base) {
        if(base<=0 || !p.unlocked.contains(id))return;
        int total=VampireAugments.cooldown(p.unlocked,id,base);
        int remain=VampireHudMath.remaining(now,began,total);
        if(remain>0)list.add(new VampireAbilityHudPayload.Cooldown(id,remain,total));
    }
    /** Heartbeat only for Vampires; avoid packets for other origins. */
    public static void tick(ServerPlayer player) {
        Progress progress=Progress.load(player);
        if("vampire".equals(progress.primary))send(player,progress);
    }
    public static void send(ServerPlayer player) {
        send(player,Progress.load(player));
    }
    private static void send(ServerPlayer player,Progress progress) {
        if(!"vampire".equals(progress.primary)) {
            PacketDistributor.sendToPlayer(player,new VampireAbilityHudPayload(
                    (byte)0,0,0,0,0,List.of()));
            return;
        }
        long game=player.serverLevel().getGameTime();
        long server=player.getServer().getTickCount();
        var active=VampireBatArtsRuntime.meter(player,progress);
        List<VampireAbilityHudPayload.Cooldown> cooldowns=new ArrayList<>();
        add(cooldowns,progress,"predators_leap",game,progress.lastLeapTick,80);
        add(cooldowns,progress,"mesmerize",game,progress.lastMesmerizeTick,160);
        add(cooldowns,progress,"mist_form",game,progress.lastMistTick,400);
        // Advanced and reconstructed skills share the persisted signature map,
        // but use their original base durations from the actual cast gates.
        progress.signatureCooldowns.forEach((id,began)->
                add(cooldowns,progress,id,server,began,base(id)));
        // While Veil is active, Bat Arts is a FREE form toggle despite the
        // original activation cooldown; do not label it unavailable on the HUD.
        if(active.mode()==3)
            cooldowns.removeIf(c->"bat_form".equals(c.abilityId()));
        cooldowns.sort(Comparator.comparingDouble(
                (VampireAbilityHudPayload.Cooldown c)->(double)c.remaining()/c.total())
                .reversed());
        if(cooldowns.size()>12)cooldowns.subList(12,cooldowns.size()).clear();
        PacketDistributor.sendToPlayer(player,new VampireAbilityHudPayload(
                active.mode(),active.remaining(),active.total(),
                active.current(),active.capacity(),List.copyOf(cooldowns),
                active.mode()==0?VampireManeuvers.meter(player):null));
    }
    private VampireAbilityHudServer(){}
}
