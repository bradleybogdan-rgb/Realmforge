package com.bannerclaim;

/**
 * Guard stationary formations against native out-of-range pursuit.
 * Only the front rank can leave formation to pursue nearby melee threats;
 * rear-rank melee troops respond when enemies reach contact distance.
 * Ranged units retain their normal ability to shoot from nearby positions.
 * Moving, attack-move, and routed regiments keep full native target behavior.
 */
final class RegimentStationaryTargetPolicy {
    private RegimentStationaryTargetPolicy(){}
    static final double FRONT_MELEE_RANGE=12.0;
    static final double REAR_MELEE_RANGE=4.0;
    static final double RANGED_DEFENSE_RANGE=32.0;

    static boolean allows(boolean marching,boolean attackMove,boolean routed,
            boolean ranged,boolean frontline,double distanceSq){
        if(marching||attackMove||routed)return true;
        double radius=ranged?RANGED_DEFENSE_RANGE:
            frontline?FRONT_MELEE_RANGE:REAR_MELEE_RANGE;
        return distanceSq<=radius*radius;
    }
}
