package com.bannerclaim.ascendancy.progression;

import java.util.*;

/** Pure-Java deterministic mastery definitions for tests, progression and the server runtime. */
public final class VampireMasteryRules {
    private static final Set<String> MASTERY = Set.of(
        "ns_ambush_1",
        "ns_ambush_2",
        "ns_ambush_3",
        "ns_no_witnesses",
        "ns_evasion_1",
        "ns_evasion_2",
        "ns_evasion_3",
        "ns_between_shadows",
        "ns_pursuit_1",
        "ns_pursuit_2",
        "ns_pursuit_3",
        "ns_endless_hunt",
        "bs_court_1",
        "bs_court_2",
        "bs_court_3",
        "bs_throne_of_veins",
        "bs_covenant_1",
        "bs_covenant_2",
        "bs_covenant_3",
        "bs_living_covenant",
        "bs_command_1",
        "bs_command_2",
        "bs_command_3",
        "bs_crimson_legion",
        "dl_siege_1",
        "dl_siege_2",
        "dl_siege_3",
        "dl_black_coronation",
        "dl_terror_1",
        "dl_terror_2",
        "dl_terror_3",
        "dl_dread_harvest",
        "dl_bulwark_1",
        "dl_bulwark_2",
        "dl_bulwark_3",
        "dl_unbroken_throne",
        "ca_mutation_1",
        "ca_mutation_2",
        "ca_mutation_3",
        "ca_perfect_aberration",
        "ca_construct_1",
        "ca_construct_2",
        "ca_construct_3",
        "ca_heart_foundry",
        "ca_transmute_1",
        "ca_transmute_2",
        "ca_transmute_3",
        "ca_red_elixir",
        "so_omens_1",
        "so_omens_2",
        "so_omens_3",
        "so_unwritten_hour",
        "so_threads_1",
        "so_threads_2",
        "so_threads_3",
        "so_fated_snare",
        "so_reversal_1",
        "so_reversal_2",
        "so_reversal_3",
        "so_second_sight");
    private static final Set<String> CAPSTONES = Set.of(
        "ns_no_witnesses",
        "ns_between_shadows",
        "ns_endless_hunt",
        "bs_throne_of_veins",
        "bs_living_covenant",
        "bs_crimson_legion",
        "dl_black_coronation",
        "dl_dread_harvest",
        "dl_unbroken_throne",
        "ca_perfect_aberration",
        "ca_heart_foundry",
        "ca_red_elixir",
        "so_unwritten_hour",
        "so_fated_snare",
        "so_second_sight");
    public static boolean isMasteryNode(String id) { return MASTERY.contains(id); }
    public static boolean isCapstone(String id) { return CAPSTONES.contains(id); }
    public static int clamp(int n){ return Math.max(0,Math.min(100,n)); }
    public static int ranks(Set<String> unlocked,String prefix){
        int ranks=0;
        for(String id:unlocked)if(id.startsWith(prefix+"_"))ranks++;
        return ranks;
    }
    public static int tier(Set<String> unlocked,String lane){
        for(int rank=3;rank>0;rank--)if(unlocked.contains(lane+"_"+rank))return rank;
        return 0;
    }
    private VampireMasteryRules(){}
}
