package com.bannerclaim;

import java.util.Locale;

/** Presentation only: dimension IDs remain unchanged for saves, networking and matching. */
public final class DimensionNames {
    private DimensionNames() { }

    public static String display(String dimensionId) {
        if (dimensionId == null || dimensionId.isBlank()) return "Unknown";
        String path = dimensionId.substring(dimensionId.lastIndexOf(':') + 1);
        if (path.equals("overworld")) return "Overworld";
        if (path.equals("the_nether") || path.equals("nether")) return "Nether";
        if (path.equals("the_end") || path.equals("end")) return "End";
        StringBuilder result = new StringBuilder();
        for (String word : path.replace('_', ' ').replace('-', ' ').split(" +")) {
            if (word.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(word.substring(0, 1).toUpperCase(Locale.ROOT));
            if (word.length() > 1) result.append(word.substring(1));
        }
        return result.isEmpty() ? dimensionId : result.toString();
    }
}
