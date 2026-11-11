package com.bannerclaim.ascendancy.ability;

import java.util.LinkedHashMap;
import java.util.Map;

/** Authoritative catalogue for advanced Vampire active powers. Pure-Java for balance tests. */
public final class VampireAdvancedBalance {
    public record Power(String id, String archetype, int bloodCost, int cooldownTicks) { }
    private static final Map<String, Power> POWERS = new LinkedHashMap<>();
    private static void add(String id, String archetype, int cost, int cooldown) {
        if (POWERS.putIfAbsent(id, new Power(id, archetype, cost, cooldown)) != null)
            throw new IllegalStateException("Duplicate advanced power: " + id);
    }
    static {
        add("blood_sigils", "", 12, 180);
        add("bat_form", "", 14, 360);
        add("borrowed_face", "", 12, 320);
        add("body_possession", "", 20, 440);
        add("shadow_anchor", "", 8, 200);
        add("uninvited", "", 18, 400);
        add("hemal_construct", "crimson_alchemist", 22, 540);
        add("apex_pursuit", "nightstalker", 18, 280);
        add("crimson_dominion", "blood_sovereign", 24, 600);
        add("dominion_of_will", "dreadlord", 20, 500);
        add("living_crucible", "crimson_alchemist", 25, 500);
        add("echoes_of_tomorrow", "sanguine_oracle", 16, 320);
        add("ns_evasion_2", "nightstalker", 12, 240);
        add("ns_no_witnesses", "nightstalker", 25, 480);
        add("bs_covenant_2", "blood_sovereign", 10, 160);
        add("bs_throne_of_veins", "blood_sovereign", 28, 700);
        add("dl_siege_2", "dreadlord", 20, 300);
        add("dl_black_coronation", "dreadlord", 30, 820);
        add("ca_mutation_2", "crimson_alchemist", 18, 360);
        add("ca_perfect_aberration", "crimson_alchemist", 28, 850);
        add("so_threads_2", "sanguine_oracle", 14, 260);
        add("so_unwritten_hour", "sanguine_oracle", 26, 840);
        // Unlike a blood-generating spell this transfers existing reserve to a consenting ally.
        add("royal_tribute", "blood_sovereign", 0, 120);
    }
    public static Power get(String id) { return POWERS.get(id); }
    public static boolean known(String id) { return POWERS.containsKey(id) || "fatebound".equals(id); }
    public static boolean ready(long now, long last, int ticks) {
        // Dimension clocks can go backwards and old saves may have no timestamp.
        return last < 0 || now < last || now - last >= ticks;
    }
    public static int transferable(int donorBlood, int recipientBlood) {
        return Math.max(0, Math.min(18, Math.min(donorBlood - 20, VampireBalance.MAX_BLOOD - recipientBlood)));
    }
    public static boolean canAfford(int reserve, Power power) {
        return power != null && reserve >= power.bloodCost();
    }
    public static Map<String, Power> powers() { return java.util.Collections.unmodifiableMap(POWERS); }
    private VampireAdvancedBalance() { }
}
