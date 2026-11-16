package com.bannerclaim;

/** Standalone Java 21 regression for recovered v25.4 five-sector layout. */
public final class V251WheelLayoutAudit {
    private V251WheelLayoutAudit() {}
    private static int assertions;
    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        check(V251WheelLayout.hoverCount("main") == 5, "main hover count");
        check(V251WheelLayout.sector("main") == 72.0D, "main sector angle");
        check(V251WheelLayout.base("main").equals("base_5"), "main texture");
        check(V251WheelLayout.hover(0, "main").equals("main_0"), "first main hover");
        check(V251WheelLayout.hover(4, "main").equals("main_4"), "last main hover");
        for (String page : new String[] {"formation", "behavior", "battalion", "targets"}) {
            check(V251WheelLayout.hoverCount(page) == 8, page + " hover count");
            check(V251WheelLayout.sector(page) == 45.0D, page + " sector angle");
            check(V251WheelLayout.base(page).equals("base"), page + " texture");
            check(V251WheelLayout.hover(7, page).equals("inner_7"), page + " last hover");
        }
        check(V251WheelLayout.hoverCount(null) == 8, "null page fallback");
        check(V251WheelLayout.hoverCount("Main") == 8, "case-sensitive page");
        System.out.println("v25.4 layout audit passed: " + assertions + " assertions");
    }
}
