package com.bannerclaim;

import java.util.List;

/** Source-backed five-command v25.4 quick-wheel contract for player regiments.
 *  Not a recreation of unrecovered companion/Dragonborn wheel handlers.
 *  All server orders are already owner-checked by RegimentCommandBridge.
 */
public final class V254WheelContract {
    private V254WheelContract() {}

    public record Choice(String id, String label, List<String> serverOrders,
                         boolean cycleTargets, boolean enabled) {}

    private static final List<Choice> MAIN = List.of(
        new Choice("guard", "Guard", List.of("hold", "behavior_defensive"), false, true),
        new Choice("stay", "Stay", List.of("hold", "behavior_hold"), false, true),
        // A continuous-follow order needs a virtual/physical patrol-follow state,
        // not a move-to-current-player-position command. Keep this unavailable.
        new Choice("follow", "Follow (pending)", List.of(), false, false),
        new Choice("hunt", "Hunt", List.of("behavior_offensive", "attack"), false, true),
        new Choice("targets", "Targets", List.of(), true, true)
    );

    public static List<Choice> main() { return MAIN; }
    public static double sectorDegrees() { return 360.0D / MAIN.size(); }
    public static double angleDegrees(int index) {
        if (index < 0 || index >= MAIN.size())
            throw new IllegalArgumentException("Invalid quick-wheel sector " + index);
        return -90.0D + index * sectorDegrees();
    }
}
