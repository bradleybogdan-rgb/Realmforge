package com.bannerclaim;

import net.minecraft.util.StringRepresentable;

/** Nine physical segments of a three-wide, three-high large questboard. */
public enum NoticeBoardPart implements StringRepresentable {
    BOTTOM_LEFT("bottom_left", 0, 0), BOTTOM_CENTER("bottom_center", 1, 0), BOTTOM_RIGHT("bottom_right", 2, 0),
    MIDDLE_LEFT("middle_left", 0, 1), MIDDLE_CENTER("middle_center", 1, 1), MIDDLE_RIGHT("middle_right", 2, 1),
    TOP_LEFT("top_left", 0, 2), TOP_CENTER("top_center", 1, 2), TOP_RIGHT("top_right", 2, 2);

    private final String name;
    public final int column, height;

    NoticeBoardPart(String name, int column, int height) {
        this.name = name;
        this.column = column;
        this.height = height;
    }

    @Override public String getSerializedName() { return name; }

    public static NoticeBoardPart at(int column, int height) {
        for (NoticeBoardPart part : values())
            if (part.column == column && part.height == height) return part;
        throw new IllegalArgumentException("Invalid noticeboard segment");
    }
}
