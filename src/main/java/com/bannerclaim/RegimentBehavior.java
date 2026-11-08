package com.bannerclaim;

import java.util.Locale;

/** Saved player-regiment behavior, independent of marching orders, formation,
 * unit role and kingdom diplomacy. New and legacy regiments default OFFENSIVE.
 * Only the regiment-wide commander may issue pursuit, never a new per-unit AI. */
enum RegimentBehavior {
    HOLD, DEFENSIVE, OFFENSIVE;
    static RegimentBehavior read(String value){
        if(value==null)return OFFENSIVE;
        try{return valueOf(value.toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException ignored){return OFFENSIVE;}
    }
    static boolean mayPursue(RegimentBehavior behavior,boolean ordinaryMarching,
                              boolean explicitAttackMove,boolean threatened,
                              boolean alreadyPursuing){
        if(behavior==HOLD)return false;
        if(explicitAttackMove)return true;
        if(behavior==DEFENSIVE)return threatened||alreadyPursuing;
        // Normal MOVE follows its route; Attack Move can deviate while marching.
        return !ordinaryMarching||explicitAttackMove||alreadyPursuing;
    }
    static int leashBlocks(){return 128;}
}
