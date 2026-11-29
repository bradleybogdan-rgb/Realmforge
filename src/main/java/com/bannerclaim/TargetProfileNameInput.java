package com.bannerclaim;

/** Pure Java codepoint-safe editing buffer for local target-profile names. */
public final class TargetProfileNameInput {
    public static final int MAX_CODEPOINTS = 30;
    private final StringBuilder text = new StringBuilder();
    private char pendingHighSurrogate;

    public void set(String initial) {
        pendingHighSurrogate = 0;
        text.setLength(0);
        String clean = wellFormed(initial == null ? "" : initial);
        int count = clean.codePointCount(0, clean.length());
        text.append(count <= MAX_CODEPOINTS ? clean : clean.substring(0, clean.offsetByCodePoints(0, MAX_CODEPOINTS)));
    }

    public String value() { return text.toString(); }
    public int codePointCount() { return text.codePointCount(0, text.length()); }

    public boolean append(char ch) {
        if (Character.isISOControl(ch)) return false;
        if (pendingHighSurrogate != 0) {
            if (Character.isLowSurrogate(ch)) {
                text.append(pendingHighSurrogate).append(ch);
                pendingHighSurrogate = 0;
                return true;
            }
            pendingHighSurrogate = 0;
        }
        if (Character.isHighSurrogate(ch)) {
            if (codePointCount() >= MAX_CODEPOINTS) return false;
            pendingHighSurrogate = ch;
            return true;
        }
        if (Character.isLowSurrogate(ch) || codePointCount() >= MAX_CODEPOINTS) return false;
        text.append(ch);
        return true;
    }

    /** Cancels an incomplete pair before editing or leaving the name field. */
    public String commit() {
        pendingHighSurrogate = 0;
        return text.toString();
    }

    public boolean backspace() {
        if (pendingHighSurrogate != 0) {
            pendingHighSurrogate = 0;
            return true;
        }
        if (text.length() == 0) return false;
        int start = text.offsetByCodePoints(text.length(), -1);
        text.delete(start, text.length());
        return true;
    }

    private static String wellFormed(String input) {
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (i + 1 < input.length() && Character.isLowSurrogate(input.charAt(i + 1))) {
                    out.append(c).append(input.charAt(++i));
                }
            } else if (!Character.isLowSurrogate(c) && !Character.isISOControl(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }
}
