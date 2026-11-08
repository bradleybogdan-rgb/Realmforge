package com.bannerclaim;

/**
 * Shared regiment center speed governor. Physical stragglers can slow the
 * formation, but must not deadlock the entire unit while a validated center
 * route still exists. This policy does not move or teleport any soldier.
 */
final class RegimentCohesionAdvance {
    private RegimentCohesionAdvance() {}

    static double fraction(int checked,int behind,int stalled) {
        if(checked<3)return 1.0;
        // Actual route obstruction is checked by BannerAI every movement
        // tick. Do not convert lagging formation slots into a path failure.
        // Even widespread temporary congestion only slows the center.
        if(stalled*4>=checked*3)return .28;
        if(behind*4>=checked*3)return .38;
        if(stalled*3>=checked)return .46;
        if(behind*3>=checked*2)return .55;
        if(behind*2>=checked)return .72;
        if(behind*3>=checked)return .85;
        return 1.0;
    }
}
