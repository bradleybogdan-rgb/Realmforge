package com.bannerclaim;

import net.minecraft.world.level.Level;

/** Small, bounded exception for a follower descending toward its already
 * descending regiment. Does not choose a route or override block collision. */
final class RegimentDescentRecovery {
    static final double MAX_DROP=24.0;
    private RegimentDescentRecovery(){}

    static boolean allowed(double soldierFeet,int landing,double centerFeet){
        if(landing==Integer.MIN_VALUE || !Double.isFinite(soldierFeet)
                || !Double.isFinite(centerFeet))return false;
        return descentAllowed(soldierFeet,landing,centerFeet);
    }

    static boolean descentAllowed(double soldierFeet,double landing,double centerFeet){
        return RegimentDescentLimits.allowed(soldierFeet,landing,centerFeet);
    }

    static int lowerLanding(Level level,int x,int z,double soldierFeet,double centerFeet){
        if(!Double.isFinite(soldierFeet)||!Double.isFinite(centerFeet)
                || centerFeet>=soldierFeet-3.0 || !level.hasChunk(x>>4,z>>4))
            return Integer.MIN_VALUE;
        // First look directly at the formation's current level (cheap in open
        // terrain); allow small vertical differences when stepping off a ledge.
        int below=RegimentGroundHeight.near(level,x,z,centerFeet);
        return allowed(soldierFeet,below,centerFeet)?below:Integer.MIN_VALUE;
    }
}
