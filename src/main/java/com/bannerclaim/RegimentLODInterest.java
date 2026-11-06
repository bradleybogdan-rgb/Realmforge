package com.bannerclaim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;

/** No global scanning or outgoing packets until a client requests LOD snapshots. */
final class RegimentLODInterest {
    private RegimentLODInterest() {}
    private record Request(int flags,long expires){}
    private static final Map<UUID,Request> REQUESTS=new HashMap<>();
    private static MinecraftServer lastServer;
    static void accept(ServerPlayer player,RegimentLODInterestPayload packet){
        if(lastServer!=player.getServer()){REQUESTS.clear();lastServer=player.getServer();}
        int flags=packet.flags()&3;
        if(flags==0)REQUESTS.remove(player.getUUID());
        else REQUESTS.put(player.getUUID(),new Request(flags,player.getServer().getTickCount()+160L));
    }
    static boolean wants(ServerPlayer player,int flag){
        if(lastServer!=player.getServer()){REQUESTS.clear();lastServer=player.getServer();return false;}
        Request r=REQUESTS.get(player.getUUID());
        if(r==null)return false;
        if(r.expires()<player.getServer().getTickCount()){
            REQUESTS.remove(player.getUUID());return false;
        }
        return (r.flags()&flag)!=0;
    }
    static void clear(){REQUESTS.clear();lastServer=null;}
}
