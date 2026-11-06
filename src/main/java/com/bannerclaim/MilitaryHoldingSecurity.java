package com.bannerclaim;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Shared 12-chunk military blockade: physical and virtual regiments count,
 * but foreign territory ownership alone does not prevent administration. */
final class MilitaryHoldingSecurity {
    private MilitaryHoldingSecurity() {}
    static final long BLOCKADE_RADIUS_SQ=192L*192L;
    static boolean isBlockaded(MinecraftServer server,UUID holdingOwner,String dimension,int x,int z){
        return NpcKingdomManager.hostileNpcStrengthNear(server,holdingOwner,dimension,x,z,BLOCKADE_RADIUS_SQ)>0
            ||PatrolManager.hostilePlayerStrengthNear(server,holdingOwner,dimension,x,z,BLOCKADE_RADIUS_SQ)>0;
    }
    static void requireSecure(MinecraftServer server,UUID holdingOwner,String dimension,int x,int z){
        if(isBlockaded(server,holdingOwner,dimension,x,z))
            throw new IllegalArgumentException("Holding administration is blockaded by hostile troops within 12 chunks");
    }
}
