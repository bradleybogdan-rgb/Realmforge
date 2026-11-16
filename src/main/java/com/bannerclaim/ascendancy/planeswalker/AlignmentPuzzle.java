package com.bannerclaim.ascendancy.planeswalker;

import java.util.List;
import java.util.random.RandomGenerator;

/** Turning a ring also turns the next ring by two positions. */
public record AlignmentPuzzle(int inner, int middle, int outer, int turnsLeft) {
    public static final int TURN_BUDGET = 10;

    public static AlignmentPuzzle start(RandomGenerator random) {
        int inner = random.nextInt(4);
        int middle = random.nextInt(4);
        int outer = random.nextInt(4);
        return new AlignmentPuzzle(inner, middle, inner == 0 && middle == 0 && outer == 0 ? 1 : outer, TURN_BUDGET);
    }

    public AlignmentPuzzle turn(int ring) {
        if (turnsLeft <= 0) throw new IllegalStateException("No turns left");
        if (ring < 0 || ring > 2) throw new IllegalArgumentException("Invalid ring");
        int[] angles = {inner, middle, outer};
        angles[ring] = (angles[ring] + 1) % 4;
        int neighbour = (ring + 1) % angles.length;
        angles[neighbour] = (angles[neighbour] + 2) % 4;
        return new AlignmentPuzzle(angles[0], angles[1], angles[2], turnsLeft - 1);
    }

    public boolean aligned() {
        return inner == 0 && middle == 0 && outer == 0;
    }

    public List<String> positions() {
        return List.of(direction(inner), direction(middle), direction(outer));
    }

    private static String direction(int angle) {
        return switch (angle) {
            case 0 -> "N";
            case 1 -> "E";
            case 2 -> "S";
            default -> "W";
        };
    }
}
