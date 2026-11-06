package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Splits battle-report prose into neutral text and exact faction-owned unit names.
 * No Minecraft dependency: the matching rules can be regression-tested without a client.
 */
final class BattleReportText {
    private BattleReportText() {}

    record Span(String text, String kingdom) {}
    record Matcher(List<Map.Entry<String,String>> names) {}

    static Matcher matcher(Map<String,String> unitFactions) {
        return new Matcher(unitFactions.entrySet().stream()
            .filter(e -> !e.getKey().isBlank() && !e.getValue().isBlank())
            .sorted(Comparator.<Map.Entry<String, String>>comparingInt(e -> e.getKey().length()).reversed())
            .toList());
    }

    static List<Span> spans(String line, Map<String,String> unitFactions) {
        return spans(line, matcher(unitFactions));
    }

    static List<Span> spans(String line, Matcher matcher) {
        if (line.isEmpty() || matcher.names().isEmpty()) return List.of(new Span(line, null));
        List<Span> spans = new ArrayList<>();
        int plainStart = 0, at = 0;
        while (at < line.length()) {
            Map.Entry<String, String> match = null;
            for (var entry : matcher.names()) {
                String name = entry.getKey();
                int end = at + name.length();
                if (end > line.length() || !line.startsWith(name, at)) continue;
                // Do not colour "Iron" inside "Ironwatch" or "2nd" inside "2ndCompany".
                if (at > 0 && Character.isLetterOrDigit(line.charAt(at - 1))) continue;
                if (end < line.length() && Character.isLetterOrDigit(line.charAt(end))) continue;
                match = entry;
                break;
            }
            if (match == null) { at++; continue; }
            if (at > plainStart) spans.add(new Span(line.substring(plainStart, at), null));
            spans.add(new Span(match.getKey(), match.getValue()));
            at += match.getKey().length();
            plainStart = at;
        }
        if (plainStart < line.length()) spans.add(new Span(line.substring(plainStart), null));
        if (spans.isEmpty()) spans.add(new Span(line, null));
        return spans;
    }
}
