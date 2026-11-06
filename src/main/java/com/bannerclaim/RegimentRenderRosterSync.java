package com.bannerclaim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Inexpensive client-only membership snapshots; independent of HYW and AI ticks. */
public final class RegimentRenderRosterSync {
    private static final Map<UUID,List<UUID>> LAST=new HashMap<>();
    private static final Map<UUID,Long> SENT=new HashMap<>();
    private RegimentRenderRosterSync(){}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        long now=event.getServer().overworld().getGameTime();
        if(now%40!=0)return;
        LAST.keySet().removeIf(id->event.getServer().getPlayerList().getPlayer(id)==null);
        SENT.keySet().retainAll(LAST.keySet());
        for(ServerPlayer player:event.getServer().getPlayerList().getPlayers()){
            List<UUID> ids=BannerAI.renderSoldierIds(player.serverLevel(),player.position(),192.0,RegimentRenderRosterPayload.MAX);
            List<UUID> prior=LAST.get(player.getUUID());
            if(prior!=null && prior.equals(ids) && now-SENT.getOrDefault(player.getUUID(),0L)<200)continue;
            PacketDistributor.sendToPlayer(player,new RegimentRenderRosterPayload(ids));
            LAST.put(player.getUUID(),ids);
            SENT.put(player.getUUID(),now);
        }
    }
    static void clear(){LAST.clear();SENT.clear();}
}
