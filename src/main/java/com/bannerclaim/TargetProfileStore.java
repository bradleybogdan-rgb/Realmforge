package com.bannerclaim;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/** Pure Java serialization for v25.4's local, reusable creature targeting profiles.
 *  This data is client-private; applied rules are validated and saved by the server.
 */
public final class TargetProfileStore {
    private TargetProfileStore() {}
    public static final int MAX_PROFILES = 24;
    public static final int MAX_NAME_LENGTH = 30;
    public static final int MAX_RULES = 2048;
    private static final Set<String> RULES = Set.of("o", "d", "i");

    public static final class Profile {
        public String name;
        public final LinkedHashMap<String, String> overrides = new LinkedHashMap<>();
        public Profile(String name) { this.name = normalizedName(name); }
    }

    public record Snapshot(List<Profile> profiles, Map<UUID, Integer> selected, int lastIndex) {}

    public static String normalizedName(String value) {
        String name = value == null ? "" : value.trim();
        if (name.isEmpty()) return "New Target Profile";
        int count = name.codePointCount(0, name.length());
        if (count <= MAX_NAME_LENGTH) return name;
        return name.substring(0, name.offsetByCodePoints(0, MAX_NAME_LENGTH));
    }

    /** Vanilla and modded entity IDs; malformed or oversized IDs are not persisted. */
    public static boolean validEntityId(String value) {
        return value != null && value.length() <= 128
            && value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    private static int integer(String value, int fallback) {
        try { return Integer.parseInt(value); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static int clamp(int number, int low, int high) {
        return Math.max(low, Math.min(high, number));
    }

    public static Snapshot read(Properties data) {
        int count = clamp(integer(data.getProperty("count"), 0), 0, MAX_PROFILES);
        List<Profile> profiles = new ArrayList<>(count);
        List<String> keys = new ArrayList<>(data.stringPropertyNames());
        Collections.sort(keys); // Consistent import even when the Properties order changes.
        for (int i = 0; i < count; i++) {
            Profile profile = new Profile(data.getProperty("profile." + i, "Custom " + (i + 1)));
            String prefix = "rule." + i + ".";
            for (String key : keys) {
                if (!key.startsWith(prefix) || profile.overrides.size() >= MAX_RULES) continue;
                try {
                    String id = new String(Base64.getUrlDecoder().decode(key.substring(prefix.length())),
                        StandardCharsets.UTF_8);
                    String role = data.getProperty(key);
                    if (validEntityId(id) && RULES.contains(role)) profile.overrides.put(id, role);
                } catch (IllegalArgumentException ignored) { /* Corrupt legacy entry. */ }
            }
            profiles.add(profile);
        }
        int maxSelection = 3 + profiles.size();
        int lastIndex = clamp(integer(data.getProperty("lastIndex"), 0), 0, maxSelection - 1);
        Map<UUID, Integer> selected = new HashMap<>();
        for (String key : keys) {
            if (!key.startsWith("selected.")) continue;
            try {
                UUID id = UUID.fromString(key.substring("selected.".length()));
                int ix = integer(data.getProperty(key), -1);
                if (ix >= 0 && ix < maxSelection) selected.put(id, ix);
            } catch (IllegalArgumentException ignored) { /* Corrupt legacy selection. */ }
        }
        return new Snapshot(profiles, selected, lastIndex);
    }

    public static Properties write(Snapshot snapshot) {
        Properties data = new Properties();
        int count = Math.min(MAX_PROFILES, snapshot.profiles().size());
        data.setProperty("count", Integer.toString(count));
        data.setProperty("lastIndex", Integer.toString(clamp(snapshot.lastIndex(), 0, 2 + count)));
        snapshot.selected().forEach((id, index) -> {
            if (id != null && index != null && index >= 0 && index < 3 + count)
                data.setProperty("selected." + id, Integer.toString(index));
        });
        for (int i = 0; i < count; i++) {
            Profile profile = snapshot.profiles().get(i);
            data.setProperty("profile." + i, normalizedName(profile.name));
            int saved = 0;
            for (Map.Entry<String, String> entry : profile.overrides.entrySet()) {
                if (saved >= MAX_RULES) break;
                if (!validEntityId(entry.getKey()) || !RULES.contains(entry.getValue())) continue;
                String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    entry.getKey().getBytes(StandardCharsets.UTF_8));
                data.setProperty("rule." + i + "." + encoded, entry.getValue());
                saved++;
            }
        }
        return data;
    }
}
