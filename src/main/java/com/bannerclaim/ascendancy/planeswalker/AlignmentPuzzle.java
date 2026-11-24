package com.bannerclaim.ascendancy.planeswalker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/** Three echoes of one crossing chart. Matching survey marks register the sheets. */
public record AlignmentPuzzle(List<Layer> layers, int revision) {
    public static final int SHIFT_LIMIT = 2;
    public static final int BOARD_SIZE = 11;

    public enum Crossing {
        NEAR, FAR;

        public String id() { return name().toLowerCase(Locale.ROOT); }
        public String label() { return this == NEAR ? "Near Bank" : "Far Bank"; }

        public static Crossing fromId(String id) {
            for (Crossing crossing : values()) {
                if (crossing.id().equals(id)) return crossing;
            }
            return null;
        }
    }

    public record Point(int x, int z) {}
    public record Feature(String kind, int x, int z) {}
    public record Layer(Point offset, List<Feature> features) {
        Point landmark(String kind) {
            Feature mark = features.stream().filter(feature -> feature.kind().equals(kind)).findFirst().orElseThrow();
            return new Point(mark.x() + offset.x(), mark.z() + offset.z());
        }
    }

    public AlignmentPuzzle {
        layers = List.copyOf(layers);
    }

    public static AlignmentPuzzle start(RandomGenerator random) {
        int nearRow = random.nextBoolean() ? 3 : 7;
        int farRow = BOARD_SIZE - 1 - nearRow;
        boolean westward = random.nextBoolean();
        int approach = westward ? 8 : 2;
        int edge = westward ? 6 : 4;
        int near = westward ? 4 : 6;
        int far = westward ? 2 : 8;
        int cairn = random.nextInt(3, 8);
        int fracture = random.nextInt(3, 8);
        return new AlignmentPuzzle(List.of(
                new Layer(new Point(0, 0), List.of(
                        new Feature("cairn", cairn, 5),
                        new Feature("approach", approach, nearRow), new Feature("approach", (approach + edge) / 2, nearRow),
                        new Feature("approach", edge, nearRow),
                        new Feature("approach", approach, farRow), new Feature("approach", (approach + edge) / 2, farRow),
                        new Feature("approach", edge, farRow))),
                new Layer(scramble(random), List.of(
                        new Feature("cairn", cairn, 5), new Feature("fracture", fracture, 4),
                        new Feature("gap", 5, nearRow), new Feature("gap", 5, farRow),
                        new Feature("gap", near, farRow), new Feature("gap", (near + far) / 2, farRow))),
                new Layer(scramble(random), List.of(
                        new Feature("fracture", fracture, 4), new Feature("near", near, nearRow),
                        new Feature("far", far, farRow)))), 0);
    }

    private static Point scramble(RandomGenerator random) {
        int x = random.nextInt(-SHIFT_LIMIT, SHIFT_LIMIT + 1);
        int z = random.nextInt(-SHIFT_LIMIT, SHIFT_LIMIT + 1);
        return new Point(x, x == 0 && z == 0 ? 1 : z);
    }

    public AlignmentPuzzle shift(int sheet, int x, int z) {
        if (sheet < 1 || sheet >= layers.size() || !validOffset(x) || !validOffset(z)) {
            throw new IllegalArgumentException("Invalid chart position.");
        }
        var old = layers.get(sheet);
        var offset = new Point(x, z);
        if (old.offset().equals(offset)) return this;
        var next = new ArrayList<>(layers);
        next.set(sheet, new Layer(offset, old.features()));
        return new AlignmentPuzzle(next, revision + 1);
    }

    private static boolean validOffset(int value) {
        return value >= -SHIFT_LIMIT && value <= SHIFT_LIMIT;
    }

    public boolean aligned() {
        return layers.get(0).landmark("cairn").equals(layers.get(1).landmark("cairn"))
                && layers.get(1).landmark("fracture").equals(layers.get(2).landmark("fracture"));
    }
}
