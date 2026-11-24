package com.bannerclaim;

import java.util.UUID;

/** Pure server authorization boundary for v25.4 target-policy commands.
 * The caller still validates the entity registry and owns persistence.
 */
public final class RegimentTargetOrderGate {
    private RegimentTargetOrderGate() {}

    public static boolean maySetMode(UUID requester, UUID regimentOwner,
                                     int survivors, String mode) {
        return requester != null && requester.equals(regimentOwner)
            && survivors > 0 && RegimentTargetPolicy.validMode(mode);
    }

    public static boolean mayEditRule(UUID requester, UUID regimentOwner,
                                      int survivors, String currentMode, String rule,
                                      boolean registered, boolean miscellaneous,
                                      int savedRuleCount, boolean replacingExisting) {
        return maySetMode(requester, regimentOwner, survivors, "custom")
            && "custom".equals(currentMode)
            && RegimentTargetPolicy.validRule(rule)
            && registered && !miscellaneous
            && savedRuleCount >= 0
            && (savedRuleCount < 2048 || replacingExisting);
    }
}
