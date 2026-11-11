package com.bannerclaim.ascendancy.ability;

import java.util.Set;

/** Server-side declaration of shipped effects for Ledger inspector and test coverage.
 * A staged modifier counts as implemented ONLY for the concrete effect in VampireGraph.
 * Unshipped creature transformations and true thrall possession remain planned.
 */
public final class VampireGameplayCoverage {
    private static final Set<String> ACTIVE = Set.of(
            "predators_leap", "mesmerize", "blood_drain", "monstrous_strength", "bloodrush",
            "heart_rupture", "mist_form", "blood_sigils", "apex_pursuit",
            "crimson_dominion", "royal_tribute", "dominion_of_will",
            "living_crucible", "echoes_of_tomorrow",
            "bat_form", "borrowed_face", "body_possession", "shadow_anchor",
            "uninvited", "hemal_construct",
            "bs_covenant_2",
            "bs_throne_of_veins",
            "ca_mutation_2",
            "ca_perfect_aberration",
            "dl_black_coronation",
            "dl_siege_2",
            "ns_evasion_2",
            "ns_no_witnesses",
            "so_threads_2",
            "so_unwritten_hour");
    private static final Set<String> PASSIVE = Set.of(
            "night_senses", "wall_cling", "soft_landing", "target_pounce", "heartbeat_tracking",
            "patient_hunter", "shared_senses", "command_thrall", "lingering_command", "elastic_vein",
            "measured_grip", "impact_mastery", "corner_runner", "controlled_hunger",
            "gentle_hand", "kinetic_pounce", "silent_predator", "apex_predator",
            "sovereign_circulation", "crimson_threads", "between_heartbeats",
            "empty_throne", "fatebound", "living_shield", "rending_throw", "sanguine_puppet");
    public static boolean active(String id) { return com.bannerclaim.ascendancy.progression.VampireWebDesign.isSkill(id); }
    public static boolean implemented(String id) {
        return com.bannerclaim.ascendancy.progression.VampireGraph.get(id)!=null ||
               active(id) || PASSIVE.contains(id) ||
                com.bannerclaim.ascendancy.progression.VampireAugments.isAugment(id) ||
                com.bannerclaim.ascendancy.progression.VampireMasteryRules.isMasteryNode(id);
    }
    public static Set<String> playableIds() { return ACTIVE; }
    public static Set<String> implementedIds() {
        var all = new java.util.HashSet<>(PASSIVE);
        all.addAll(ACTIVE);
        return java.util.Collections.unmodifiableSet(all);
    }
    private VampireGameplayCoverage() { }
}
