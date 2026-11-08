package com.bannerclaim;

/** Fluid-regiment leader pacing. Actual centerline obstruction is still
 * checked by BannerAI; a few delayed bodies never stall a traversable route. */
final class RegimentCohesionAdvance {
    private RegimentCohesionAdvance() {}
    static double fraction(int checked,int behind,int stalled){
        if(checked<3)return 1.0;
        if(stalled*4>=checked*3)return .84;
        if(behind*4>=checked*3)return .87;
        if(stalled*3>=checked)return .90;
        if(behind*3>=checked*2)return .92;
        if(behind*2>=checked)return .95;
        if(behind*3>=checked)return .98;
        return 1.0;
    }
}