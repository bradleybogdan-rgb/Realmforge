package com.bannerclaim;

/**
 * Universal command-wheel layout: five main commands and the preexisting
 * eight-sector layout for its submenus. Dispatch is handled separately.
 */
public final class V251WheelLayout {
    private V251WheelLayout() {}
    private static boolean main(String page) { return "main".equals(page); }
    public static double sector(String page) { return main(page) ? 72.0D : 45.0D; }
    public static int hoverCount(String page) { return main(page) ? 5 : 8; }
    public static String base(String page) { return main(page) ? "base_5" : "base"; }
    public static String hover(int slot, String page) {
        return (main(page) ? "main_" : "inner_") + slot;
    }
}
