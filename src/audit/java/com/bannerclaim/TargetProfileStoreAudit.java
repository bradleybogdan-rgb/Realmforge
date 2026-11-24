package com.bannerclaim;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

/** Offline Java 21 regression for client-side target profile compatibility. */
public final class TargetProfileStoreAudit {
    private TargetProfileStoreAudit() {}
    private static int assertions;
    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }
    private static boolean wellFormedUtf16(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) return false;
                i++;
            } else if (Character.isLowSurrogate(c)) return false;
        }
        return true;
    }
    private static TargetProfileStore.Snapshot roundTrip(TargetProfileStore.Snapshot snapshot) throws Exception {
        Properties props = TargetProfileStore.write(snapshot);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        props.store(bytes, "test");
        Properties restored = new Properties();
        restored.load(new ByteArrayInputStream(bytes.toByteArray()));
        return TargetProfileStore.read(restored);
    }
    public static void main(String[] args) throws Exception {
        check(TargetProfileStore.normalizedName("  ").equals("New Target Profile"), "blank name");
        check(TargetProfileStore.normalizedName(null).equals("New Target Profile"), "null name");
        check(TargetProfileStore.normalizedName("  Wyvern  ").equals("Wyvern"), "trim name");
        check(TargetProfileStore.normalizedName("a".repeat(40)).length() == 30, "name limit");
        String emojiName = "🐉".repeat(31);
        String emojiNormalized = TargetProfileStore.normalizedName(emojiName);
        check(emojiNormalized.codePointCount(0, emojiNormalized.length()) == 30, "codepoint name limit");
        check(wellFormedUtf16(emojiNormalized), "surrogate boundary");
        check(TargetProfileStore.validEntityId("minecraft:creeper"), "vanilla entity");
        check(TargetProfileStore.validEntityId("mod-example:boss/wyrm"), "modded path");
        check(!TargetProfileStore.validEntityId("minecraft:Capitals"), "uppercase reject");
        check(!TargetProfileStore.validEntityId("minecraft:"), "empty path reject");
        check(!TargetProfileStore.validEntityId("minecraft:creeper|o"), "command injection reject");
        check(!TargetProfileStore.validEntityId("x".repeat(129)), "oversized key reject");

        var p = new TargetProfileStore.Profile("Night Hunters");
        p.overrides.put("minecraft:creeper", "o");
        p.overrides.put("minecraft:spider", "d");
        p.overrides.put("minecraft:cow", "i");
        UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");
        var snap = new TargetProfileStore.Snapshot(new ArrayList<>(java.util.List.of(p)),
            new HashMap<>(Map.of(id, 3)), 3);
        var restored = roundTrip(snap);
        check(restored.profiles().size() == 1, "count roundtrip");
        check(restored.profiles().get(0).name.equals("Night Hunters"), "name roundtrip");
        check(restored.profiles().get(0).overrides.size() == 3, "rules roundtrip");
        check(restored.profiles().get(0).overrides.get("minecraft:creeper").equals("o"), "offense roundtrip");
        check(restored.profiles().get(0).overrides.get("minecraft:spider").equals("d"), "defense roundtrip");
        check(restored.profiles().get(0).overrides.get("minecraft:cow").equals("i"), "ignore roundtrip");
        check(restored.selected().get(id) == 3, "selection roundtrip");
        check(restored.lastIndex() == 3, "last index roundtrip");

        var unicode = new TargetProfileStore.Profile("Légion draconique 🐉");
        var u = roundTrip(new TargetProfileStore.Snapshot(java.util.List.of(unicode), Map.of(), 0));
        check(u.profiles().get(0).name.equals("Légion draconique 🐉"), "unicode properties roundtrip");

        Properties broken = new Properties();
        broken.setProperty("count", "broken");
        broken.setProperty("lastIndex", "999");
        check(TargetProfileStore.read(broken).profiles().isEmpty(), "broken count fallback");
        check(TargetProfileStore.read(broken).lastIndex() == 2, "invalid last index clamp");
        broken.setProperty("count", "-50");
        check(TargetProfileStore.read(broken).profiles().isEmpty(), "negative count clamp");
        broken.setProperty("count", "9999999");
        check(TargetProfileStore.read(broken).profiles().size() == 24, "profile count clamp");
        broken.setProperty("selected.nonsense", "3");
        broken.setProperty("selected." + id, "9999");
        check(TargetProfileStore.read(broken).selected().isEmpty(), "invalid selections dropped");

        Properties tampered = TargetProfileStore.write(snap);
        String prefix = "rule.0.";
        for (String key : tampered.stringPropertyNames()) {
            if (key.startsWith(prefix)) {
                tampered.setProperty(key, "hacker");
                break;
            }
        }
        check(TargetProfileStore.read(tampered).profiles().get(0).overrides.size() == 2, "bad role rejected");
        var oversize = new TargetProfileStore.Profile("Bulk");
        for (int i = 0; i < 2200; i++) oversize.overrides.put("mod:mob_" + i, "o");
        var saved = roundTrip(new TargetProfileStore.Snapshot(java.util.List.of(oversize), Map.of(), 0));
        check(saved.profiles().get(0).overrides.size() == 2048, "rule limit");

        var extras = new ArrayList<TargetProfileStore.Profile>();
        for (int i = 0; i < 40; i++) extras.add(new TargetProfileStore.Profile("Profile " + i));
        var limited = roundTrip(new TargetProfileStore.Snapshot(extras, Map.of(), 30));
        check(limited.profiles().size() == 24, "write profile cap");
        check(limited.lastIndex() == 26, "write selection clamp");
        System.out.println("Target profile store audit passed: " + assertions + " assertions");
    }
}
