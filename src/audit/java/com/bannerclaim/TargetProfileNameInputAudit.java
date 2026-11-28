package com.bannerclaim;

/** Offline Java 21 regression for codepoint-safe profile-name editing. */
public final class TargetProfileNameInputAudit {
    private TargetProfileNameInputAudit() {}
    private static int assertions;
    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }
    private static boolean wellFormed(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (i + 1 >= s.length() || !Character.isLowSurrogate(s.charAt(i + 1))) return false;
                i++;
            } else if (Character.isLowSurrogate(c)) return false;
        }
        return true;
    }
    private static boolean noControls(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isISOControl(s.charAt(i))) return false;
        return true;
    }
    private static void fuzzInvariants() {
        TargetProfileNameInput input = new TargetProfileNameInput();
        java.util.Random random = new java.util.Random(0x52464E414D455F31L);
        for (int step = 0; step < 75_000; step++) {
            switch (random.nextInt(4)) {
                case 0 -> input.append((char) random.nextInt(0x10000));
                case 1 -> input.backspace();
                case 2 -> input.commit();
                case 3 -> {
                    StringBuilder raw = new StringBuilder();
                    int length = random.nextInt(65);
                    for (int j = 0; j < length; j++) raw.append((char) random.nextInt(0x10000));
                    input.set(raw.toString());
                }
            }
            String value = input.value();
            check(wellFormed(value), "fuzz well-formed UTF-16 at step " + step);
            check(input.codePointCount() <= TargetProfileNameInput.MAX_CODEPOINTS, "fuzz codepoint cap at step " + step);
            check(input.codePointCount() == value.codePointCount(0, value.length()), "fuzz count agreement at step " + step);
            check(noControls(value), "fuzz control sanitation at step " + step);
        }
    }
    public static void main(String[] args) {
        TargetProfileNameInput input = new TargetProfileNameInput();
        check(input.value().isEmpty(), "empty initial");
        for (char c = 0; c < 0x20; c++) check(!input.append(c), "reject ASCII control U+" + Integer.toHexString(c));
        for (char c = 0x7f; c <= 0x9f; c++) check(!input.append(c), "reject C1 control U+" + Integer.toHexString(c));
        check(input.append('A'), "ascii append");
        check(input.value().equals("A"), "ascii value");
        check(!input.append('\n'), "control reject");
        check(!input.append('\u007f'), "delete reject");
        check(!input.append('\uDC00'), "orphan low reject");
        check(input.append('\uD83D'), "high surrogate held");
        check(input.value().equals("A"), "pending high not exposed");
        check(input.append('\uDE09'), "low completes pair");
        check(input.value().equals("A\uD83D\uDE09"), "pair appended");
        check(input.codePointCount() == 2, "pair counts once");
        check(wellFormed(input.value()), "pair well formed");
        check(input.backspace(), "pair backspace");
        check(input.value().equals("A"), "pair deleted as one");
        check(input.backspace(), "ascii backspace");
        check(input.value().isEmpty(), "ascii removed");
        check(!input.backspace(), "empty backspace");

        input.set("🐉".repeat(31));
        check(input.codePointCount() == 30, "set truncates by codepoint");
        check(input.value().length() == 60, "supplementary units preserved");
        check(wellFormed(input.value()), "truncation preserves pairs");
        check(!input.append('x'), "max rejects normal char");
        check(!input.append('\uD83D'), "max rejects high surrogate");
        check(input.backspace(), "delete last supplementary codepoint");
        check(input.codePointCount() == 29, "delete decrements codepoint count");
        check(wellFormed(input.value()), "remaining string well formed");

        input.set("a".repeat(29));
        check(input.append('\uD83D'), "reserve final supplementary slot");
        check(input.append('\uDE09'), "complete final supplementary slot");
        check(input.codePointCount() == 30, "final slot count");
        check(wellFormed(input.value()), "final slot pair");
        check(!input.append('b'), "full codepoint buffer blocks");

        input.set("abc\uD83D");
        check(input.value().equals("abc"), "set drops orphan high");
        input.set("abc\uDE09");
        check(input.value().equals("abc"), "set drops orphan low");
        input.set("abc\uD83D\uDE09");
        check(input.value().equals("abc\uD83D\uDE09"), "set retains pair");
        input.set("ab");
        check(input.append('\uD83D'), "pending high accepted");
        check(input.backspace(), "pending high cancelled by backspace");
        check(input.value().equals("ab"), "pending high never persisted");
        input.set("ab");
        check(input.append('\uD83D'), "pending high accepted again");
        check(input.commit().equals("ab"), "commit discards incomplete high");
        check(wellFormed(input.value()), "commit leaves wellformed buffer");

        input.set("ab\uD83D");
        check(input.append('c'), "normal char after incomplete pair");
        check(input.value().equals("abc"), "incomplete pair discarded before normal char");
        check(wellFormed(input.value()), "normal replacement wellformed");
        input.set("A\u0000B\u001FC\u007FD\u0085E\u009FF");
        check(input.value().equals("ABCDEF"), "set sanitizes embedded ISO controls");
        check(input.codePointCount() == 6, "sanitized codepoint count");
        input.set("x".repeat(30));
        check(input.codePointCount() == 30, "exact cap");
        input.set("x".repeat(30) + "y");
        check(input.codePointCount() == 30, "oversized reset truncates");
        check(input.value().equals("x".repeat(30)), "oversized reset prefix");
        fuzzInvariants();
        System.out.println("TargetProfileNameInputAudit PASS: " + assertions + " assertions");
    }
}
