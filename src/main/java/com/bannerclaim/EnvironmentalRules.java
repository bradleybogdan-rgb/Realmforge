package com.bannerclaim;
/** Pure classification used by actual, confirmed block mutations. */
final class EnvironmentalRules {
    static boolean damage(boolean beforeAir,boolean beforeHazard,boolean afterHazard,boolean sameBlock,boolean simpleAction,boolean ownTnt,boolean attributed){
        if(!attributed)return false;
        return afterHazard&&!beforeHazard||!simpleAction&&!beforeAir&&!beforeHazard&&!ownTnt&&!sameBlock;
    }
    private EnvironmentalRules() {}
}
