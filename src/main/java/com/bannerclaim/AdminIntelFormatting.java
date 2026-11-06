package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Presentation-only ordering and styling. The server supplies all actual decisions and numbers. */
public final class AdminIntelFormatting {
    private AdminIntelFormatting() {}

    public record Insight(String group, String title, String detail, String tone,
                          boolean progress, int value, int target) {
        public double fraction() {
            return target <= 0 ? 0 : Math.max(0.0, Math.min(1.0, (double)value / target));
        }
    }

    public static Insight parse(String tab, String raw) {
        if (raw.startsWith("@PROGRESS|")) {
            String[] fields = raw.split("\\|", 5);
            if (fields.length == 5) {
                try {
                    int current = Integer.parseInt(fields[2]);
                    int target = Integer.parseInt(fields[3]);
                    if (target > 0) {
                        String title = fields[1];
                        return new Insight(group(tab, title), title.toUpperCase(Locale.ROOT), fields[4],
                            progressTone(title, current, target), true, current, target);
                    }
                } catch (NumberFormatException ignored) { }
            }
            return new Insight("OTHER", "Unavailable measurement", "The server sent an invalid progress value.",
                "warning", false, 0, 0);
        }
        int colon = raw.indexOf(':');
        String title = colon > 0 && colon < 60 ? raw.substring(0, colon).trim() : "";
        String detail = title.isEmpty() ? raw : raw.substring(colon + 1).trim();
        if (title.isEmpty()) {
            if (raw.startsWith("REINFORCING")) title = "REINFORCEMENTS";
            else if (raw.startsWith("ADVANCING")) title = "ADVANCING FORCES";
            else if (raw.startsWith("Home front")) title = "HOME FRONT";
            else if (raw.startsWith("Troop orders")) title = "TROOP ORDERS";
            else title = "INTELLIGENCE";
        }
        return new Insight(group(tab, title), title.toUpperCase(Locale.ROOT), detail,
            tone(title, detail), false, 0, 0);
    }

    public static List<Insight> parseAll(String tab, List<String> raw) {
        List<Insight> items = new ArrayList<>();
        for (String line : raw) if (line != null && !line.isBlank()) items.add(parse(tab, line));
        // Stable sort retains original server ordering among equally important items.
        items.sort(Comparator.comparingInt((Insight i) -> groupRank(tab,i.group()))
            .thenComparingInt(i -> itemRank(tab,i.title())));
        return items;
    }

    private static String progressTone(String title, int value, int target) {
        String t=title.toUpperCase(Locale.ROOT);
        if (t.contains("WAR WEARINESS")) return value >= 35 ? "danger" : value >= 15 ? "warning" : "good";
        if (t.contains("EXPANSION PRESSURE")) return value >= 40 ? "warning" : "info";
        if (t.contains("PRIORITY")) return "info";
        return value >= target ? "good" : "warning";
    }

    private static String tone(String title, String detail) {
        String t = title.toUpperCase(Locale.ROOT);
        String d = detail.toUpperCase(Locale.ROOT);
        if (t.startsWith("PERSONALITY PROFILE") || t.startsWith("AI PREFERENCE")) return "personality";
        if (t.startsWith("PRIMARY PROFILE") || t.startsWith("PRIMARY EFFECT")) return "primary";
        if (t.startsWith("SECONDARY PROFILE") || t.startsWith("SECONDARY EFFECT")) return "secondary";
        if (any(t,"BLOCK", "RISK", "ALERT", "CRISIS", "DEFICIT", "FUNDING GAP", "PAUSED")) return "danger";
        if (any(t,"REBUILD", "WAIT", "DEFERRED", "RECOVERY", "PRESSURE", "SURPLUS")) return "warning";
        if (t.equals("DIPLOMATIC STATUS")) return d.startsWith("AT WAR")?"danger":"good";
        if (t.equals("GRAND STRATEGY") && any(d,"RECOVERY", "BUILDUP", "DESPERATE DEFENSE")) return "warning";
        if (t.equals("STRATEGIC ORDER") && any(d,"REBUILD", "WITHDRAW", "MUSTER")) return "warning";
        if (t.equals("STRATEGIC ORDER") && d.startsWith("ATTACK")) return "danger";
        if (t.contains("NEXT")) return "info";
        if (any(t,"READY", "ADVANCING", "REINFORCING")) return "good";
        if (any(t,"GRAND", "STRATEGY", "OBJECTIVE", "DIRECTIVE")) return "info";
        return "neutral";
    }

    public static String group(String tab, String title) {
        String t = title.toUpperCase(Locale.ROOT);
        switch (tab) {
            case "Military":
                if (t.equals("ALERT")) return "IMMEDIATE THREATS";
                if (any(t,"GRAND STRATEGY", "STRATEGIC ORDER", "NEXT MILITARY", "ATTACK BLOCK", "REBUILD REASON", "AI PAUSED", "TARGET LOCK"))
                    return "COMMAND & INTENT";
                if (any(t,"READINESS", "AVAILABLE CAMPAIGN", "FIELD ARMY", "STAGING", "FIELD BATTLE", "POSITIONAL", "ENEMY DEFENSE", "MANEUVER", "TREASURY ATTACK"))
                    return "CAMPAIGN ASSESSMENT";
                if (any(t,"TROOP ORDERS", "MUSTER", "WITHDRAWAL", "BATTLE DETOUR", "REINFORC", "ADVANC", "REGIMENTS"))
                    return "FORCES IN MOTION";
                return "HOME FRONT";
            case "Economy":
                if (any(t,"RISK", "DEFICIT", "FUNDING GAP", "DEFERRED", "RECRUITMENT WAIT", "RECRUITMENT BLOCKED", "MOBILIZATION PAUSED"))
                    return "RISKS & BOTTLENECKS";
                if (any(t,"KINGDOM STRATEGY", "ECONOMIC DIRECTIVE", "CAMPAIGN FUNDING", "NEXT", "POSTURE"))
                    return "ECONOMIC PRIORITIES";
                if (any(t,"FIELD FORCE", "COMPAN", "RECRUIT", "GARRISON", "SAVING", "FORCE CAPACITY", "FORCE SURPLUS", "MOBILIZATION CAPACITY"))
                    return "FORCES & RECRUITMENT";
                if (any(t,"TREASURY", "CASH FLOW", "TRADE", "RESERVE"))
                    return "TREASURY & TRADE";
                return "DEVELOPMENT & EXPANSION";
            case "Politics":
                if (any(t,"LONG-TERM AMBITION", "CURRENT FOCUS", "STRATEGIC REVIEW", "PRIORITY"))
                    return "KINGDOM AMBITION & STRATEGIC PRIORITIES";
                if (any(t,"FOREIGN ASSESSMENT", "FOREIGN AFFAIRS", "FOREIGN POLICY", "ACTIVE TREATY", "INTELLIGENCE", "TRADE DISRUPTION", "TRADE TERMINATION"))
                    return "ACTIVE FOREIGN AFFAIRS & COSTS";
                if (any(t,"DIPLOMATIC STATUS", "CURRENT WAR AIM", "PEACE OUTLOOK", "TRUCE", "PEACE TREATY", "WAR WEARINESS", "RECOVERY CLOCK", "AI PAUSED"))
                    return "WAR & DIPLOMACY";
                if (any(t,"RELATION", "BORDER", "NEIGHBOUR", "OPPORTUNITY", "TERRITORIAL PRESSURE", "PRESSURE TARGET", "EXPANSION PRESSURE"))
                    return "BORDERS & OPPORTUNITIES";
                return "OTHER POLITICAL INTELLIGENCE";
            case "Identity":
                if (any(t,"STRATEGIC PREFERENCE", "DECISION WEIGHT")) return "AI STRATEGIC PRIORITY WEIGHTS";
                if (any(t,"PERSONALITY PROFILE", "AI PREFERENCE")) return "PERSONALITY & AI DECISIONS";
                if (any(t,"PRIMARY PROFILE", "PRIMARY EFFECT")) return "PRIMARY TYPE & EFFECTS";
                if (any(t,"SECONDARY PROFILE", "SECONDARY EFFECT")) return "SECONDARY TYPE & EFFECTS";
                return "OTHER IDENTITY INFORMATION";
            default: return "INTELLIGENCE";
        }
    }

    private static int groupRank(String tab, String group) {
        return switch (tab) {
            case "Military" -> switch (group) {
                case "IMMEDIATE THREATS" -> 0;
                case "COMMAND & INTENT" -> 1;
                case "CAMPAIGN ASSESSMENT" -> 2;
                case "FORCES IN MOTION" -> 3;
                default -> 4;
            };
            case "Economy" -> switch (group) {
                case "RISKS & BOTTLENECKS" -> 0;
                case "ECONOMIC PRIORITIES" -> 1;
                case "FORCES & RECRUITMENT" -> 2;
                case "DEVELOPMENT & EXPANSION" -> 3;
                default -> 4;
            };
            case "Politics" -> switch (group) {
                case "KINGDOM AMBITION & STRATEGIC PRIORITIES" -> 0;
                case "ACTIVE FOREIGN AFFAIRS & COSTS" -> 1;
                case "WAR & DIPLOMACY" -> 2;
                case "BORDERS & OPPORTUNITIES" -> 3;
                default -> 4;
            };
            case "Identity" -> switch (group) {
                case "PERSONALITY & AI DECISIONS" -> 0;
                case "AI STRATEGIC PRIORITY WEIGHTS" -> 1;
                case "PRIMARY TYPE & EFFECTS" -> 2;
                case "SECONDARY TYPE & EFFECTS" -> 3;
                default -> 4;
            };
            default -> 0;
        };
    }

    private static int itemRank(String tab, String title) {
        String t=title.toUpperCase(Locale.ROOT);
        if (tab.equals("Military")) {
            if (t.equals("ATTACK BLOCKED")) return 0;
            if (t.equals("STRATEGIC ORDER")) return 1;
            if (t.equals("NEXT MILITARY STEP")) return 2;
            if (t.equals("GRAND STRATEGY")) return 3;
            if (t.equals("AI PAUSED")) return 4;
            if (t.equals("TARGET LOCK")) return 5;
            if (t.contains("AVAILABLE CAMPAIGN")) return 0;
            if (t.contains("TOTAL FIELD ARMY")) return 1;
            if (t.contains("STAGING")) return 2;
            if (t.contains("ENEMY DEFENSE")) return 3;
        }
        if (tab.equals("Economy")) {
            if (t.equals("NEXT")) return 0;
            if (t.equals("KINGDOM STRATEGY")) return 1;
            if (t.equals("ECONOMIC DIRECTIVE")) return 2;
            if (t.equals("POSTURE")) return 3;
            if (t.equals("FORCE SURPLUS")) return 0;
            if (t.equals("GARRISON PRIORITY")) return 1;
        }
        if (tab.equals("Politics")) {
            if (t.equals("WAR WEARINESS")) return 0;
            if (t.equals("RECOVERY CLOCK")) return 1;
            if (t.equals("DIPLOMATIC STATUS")) return 2;
            if (t.equals("CURRENT WAR AIM")) return 3;
            if (t.startsWith("PEACE OUTLOOK")) return 4;
        }
        return 10;
    }

    private static boolean any(String text, String... terms) {
        for (String term : terms) if (text.contains(term)) return true;
        return false;
    }
}
