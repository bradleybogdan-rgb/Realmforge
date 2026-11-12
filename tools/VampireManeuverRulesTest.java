import com.bannerclaim.ascendancy.ability.VampireManeuverRules;

public final class VampireManeuverRulesTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(!VampireManeuverRules.onBeat(17, 4, 22), "Control cannot skip the windup");
        check(!VampireManeuverRules.onBeat(18, 0, 11), "A broken gaze needs pressure");
        check(VampireManeuverRules.onBeat(18, 0, 12), "The first beat is valid");
        check(VampireManeuverRules.onBeat(26, 0, 22), "The last base beat is valid");
        check(!VampireManeuverRules.onBeat(27, 0, 22), "The base beat window closes");
        check(VampireManeuverRules.onBeat(34, 4, 22), "Control widens the release window");
        check(!VampireManeuverRules.onBeat(35, 12, 22), "The release window stays bounded");
        check(VampireManeuverRules.segmentParameter(-3, 2, 0, 10, 0, 0) == 0, "Start cap");
        check(VampireManeuverRules.segmentParameter(12, 2, 0, 10, 0, 0) == 1, "End cap");
        check(VampireManeuverRules.segmentParameter(5, 2, 0, 10, 0, 0) == .5, "Line center");
        check(VampireManeuverRules.segmentParameter(5, 2, 0, 0, 0, 0) == 0, "Collapsed line");
        check(!VampireManeuverRules.crossedForecast(1, 0), "A short shuffle cannot change fate");
        check(!VampireManeuverRules.crossedForecast(4, -.8), "Backpedaling stays in the forecast");
        check(VampireManeuverRules.crossedForecast(4, .2), "A lateral escape changes the forecast");
        System.out.println("Vampire maneuvers: 14 timing and geometry assertions passed");
    }
}
