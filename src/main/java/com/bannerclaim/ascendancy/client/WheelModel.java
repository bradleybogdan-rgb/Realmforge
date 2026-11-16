package com.bannerclaim.ascendancy.client;

import java.util.*;

/** UI-only loadout state: an entry never grants a spell or an Ascendancy skill. */
public final class WheelModel {
    public static final List<String> DRAGON_POWERS = List.of("dragon_nests", "dragon_breath", "dragon_wings",
            "dragon_scales", "dragon_claws", "dragon_shift", "dragon_bloodline");
    public static final List<String> LICH_POWERS=com.bannerclaim.ascendancy.lich.LichDesign.CATALOGUE.skills().stream()
            .map(com.bannerclaim.ascendancy.lich.LichDesign.Skill::key).toList();
    public static final List<String> SIMBIOTE_STARTERS=List.of("simbiote_carapace","simbiote_talons","simbiote_tendril","simbiote_creep","simbiote_retract","simbiote_recover");
    public static final List<String> SIMBIOTE_POWERS=List.of("simbiote_carapace","simbiote_talons","simbiote_tendril","simbiote_creep","simbiote_retract","simbiote_recover",
        "simbiote_fleshshift","simbiote_borrowed_skin","simbiote_infectious_touch","simbiote_lurking_limb","simbiote_slipform",
        "simbiote_bonecraft","simbiote_scentcraft","simbiote_parasitic_seed","simbiote_sinew_harpoon","simbiote_split_self",
        "simbiote_tendon_engine","simbiote_mimic_anatomy","simbiote_cellular_rewriting","simbiote_bone_bloom","simbiote_empty_husk",
        "simbiote_adaptive_organs","simbiote_false_flesh","simbiote_contagion","simbiote_creepweave","simbiote_inhabit",
        "simbiote_apex_mutation","simbiote_perfect_impostor","simbiote_host_assimilation",
        "simbiote_monstrous_emergence","simbiote_reconstitution");
    public static final int PER_PAGE = 8, PAGES = 3, CAPACITY = PER_PAGE * PAGES;
    public static final String COMBAT = "combat", TRAVEL = "travel";
    public static final List<String> VAMPIRE_POWERS = List.of(
            "feed", "hunt_mark", "blood_scent", "graveguard", "blood_drain", "heart_rupture", "predators_leap", "bloodrush", "monstrous_strength", "mesmerize", "mist_form",
            "blood_sigils", "apex_pursuit", "crimson_dominion", "dominion_of_will",
            "living_crucible", "echoes_of_tomorrow", "royal_tribute",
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
    public static final List<String> LYCANTHROPE_POWERS=List.of(
            "lycan_read_sign", "lycan_transform", "lycan_clawwork", "lycan_mark_territory", "lycan_howl", "lycan_rendezvous", "lycan_relay_run", "lycan_rear_guard", "lycan_claim_quarry", "lycan_crossing_cut", "lycan_last_stride", "lycan_foothold", "lycan_whitewater", "lycan_stone_gate", "lycan_second_skin", "lycan_limbcraft", "lycan_moon_dance", "lycan_still_watch", "lycan_drop_claw", "lycan_broken_cover");
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("feed", "Feed"), Map.entry("hunt_mark", "Hunter's Brand"),
            Map.entry("blood_scent", "Blood Scent"), Map.entry("graveguard", "Graveguard"),
            Map.entry("blood_drain", "Blood Drain"),
            Map.entry("heart_rupture", "Heart Rupture"), Map.entry("predators_leap", "Predator's Leap"),
            Map.entry("bloodrush", "Bloodrush"), Map.entry("monstrous_strength", "Monstrous Strength"),
            Map.entry("mesmerize", "Mesmerize"), Map.entry("mist_form", "Mist Form"),
            Map.entry("blood_sigils", "Blood Sigils"), Map.entry("apex_pursuit", "Apex Pursuit"),
            Map.entry("crimson_dominion", "Crimson Dominion"), Map.entry("dominion_of_will", "Dominion of Will"),
            Map.entry("living_crucible", "Living Crucible"), Map.entry("echoes_of_tomorrow", "Echoes of Tomorrow"),
            Map.entry("royal_tribute", "Royal Tribute"),
            Map.entry("bat_form", "Bat Arts"), Map.entry("borrowed_face", "Borrowed Face"),
            Map.entry("body_possession", "Body Possession"), Map.entry("shadow_anchor", "Shadow Anchor"),
            Map.entry("uninvited", "Uninvited"), Map.entry("hemal_construct", "Hemal Construct"),
            Map.entry("bs_covenant_2", "Blood Covenant"),
            Map.entry("bs_throne_of_veins", "Throne of Veins"),
            Map.entry("ca_mutation_2", "Sanguine Blades"),
            Map.entry("ca_perfect_aberration", "Perfect Aberration"),
            Map.entry("dl_black_coronation", "Black Coronation"),
            Map.entry("dl_siege_2", "Crimson Cataclysm"),
            Map.entry("ns_evasion_2", "Shadow Double"),
            Map.entry("ns_no_witnesses", "No Witnesses"),
            Map.entry("so_threads_2", "Red Thread"),
            Map.entry("so_unwritten_hour", "Unwritten Hour"));

    private final Map<String, String[]> loadouts = new LinkedHashMap<>();
    private String activeLoadout = COMBAT;
    private String selected = "";
    private boolean seeded;
    private boolean vampireDefaultsAdded;
    private boolean replaceIronWheel = true;

    public WheelModel() {
        loadouts.put(COMBAT, new String[CAPACITY]);
        loadouts.put(TRAVEL, new String[CAPACITY]);
    }
    public String activeLoadout() { return activeLoadout; }
    public void setActiveLoadout(String value) { if(loadouts.containsKey(value)) activeLoadout=value; }
    public void switchLoadout() { activeLoadout = activeLoadout.equals(COMBAT) ? TRAVEL : COMBAT; }
    public String selected() { return selected; }
    public void select(String spec) { selected = valid(spec) && !"empty".equals(spec) ? spec : ""; }
    public boolean seeded() { return seeded; }
    public boolean vampireDefaultsAdded() { return vampireDefaultsAdded; }
    public void markVampireDefaultsAdded(boolean b) { vampireDefaultsAdded=b; }
    public boolean replaceIronWheel() { return replaceIronWheel; }
    public void setReplaceIronWheel(boolean enabled) { replaceIronWheel=enabled; }
    public String at(int index) { return at(activeLoadout,index); }
    public String at(String loadout,int index) {
        if (index<0 || index>=CAPACITY || !loadouts.containsKey(loadout)) return null;
        return loadouts.get(loadout)[index];
    }
    public void assign(String loadout,int index,String spec) {
        if(index>=0 && index<CAPACITY && loadouts.containsKey(loadout) && valid(spec)) loadouts.get(loadout)[index] = spec;
    }
    public static boolean valid(String spec) {
        if(spec == null || spec.equals("empty")) return true;
        if(spec.length()>150) return false;
        if(spec.startsWith("class:")) return VAMPIRE_POWERS.contains(spec.substring(6))||LYCANTHROPE_POWERS.contains(spec.substring(6))||LICH_POWERS.contains(spec.substring(6))||DRAGON_POWERS.contains(spec.substring(6))||SIMBIOTE_POWERS.contains(spec.substring(6));
        return spec.matches("spell:[a-z0-9_.-]+:[a-z0-9_./-]+");
    }
    public static boolean isClass(String spec) { return spec!=null && spec.startsWith("class:"); }
    public static boolean isSpell(String spec) { return spec!=null && spec.startsWith("spell:"); }
    public static String title(String spec) {
        if(!isClass(spec))return spec;
        String ability=spec.substring(6);
        if (DRAGON_POWERS.contains(ability)) return switch (ability) {
            case "dragon_shift" -> "Greater Shape";
            case "dragon_bloodline" -> "Bloodline Gift";
            default -> com.bannerclaim.ascendancy.dragonborn.DragonCodex.CHAPTERS
                    .get(com.bannerclaim.ascendancy.dragonborn.DragonCodex.chapter(ability.substring(7))).gift();
        };
        if(ability.startsWith("simbiote_"))return switch(ability){
            case "simbiote_carapace"->"Reactive Carapace";
            case "simbiote_talons"->"Predatory Talons";
            case "simbiote_tendril"->"Tendon Lash";
            case "simbiote_creep"->"Sensory Creep";
            case "simbiote_retract"->"Full Retraction";
            case "simbiote_recover"->"Digestive Recovery";
            case "simbiote_fleshshift"->"Fleshshift";
            case "simbiote_borrowed_skin"->"Borrowed Skin";
            case "simbiote_infectious_touch"->"Infectious Touch";
            case "simbiote_lurking_limb"->"Lurking Limb";
            case "simbiote_slipform"->"Slipform";
            case "simbiote_bonecraft"->"Bonecraft";
            case "simbiote_scentcraft"->"Scentcraft";
            case "simbiote_parasitic_seed"->"Parasitic Seed";
            case "simbiote_sinew_harpoon"->"Sinew Harpoon";
            case "simbiote_split_self"->"Split Self";
            case "simbiote_tendon_engine"->"Tendon Engine";
            case "simbiote_mimic_anatomy"->"Mimic Anatomy";
            case "simbiote_cellular_rewriting"->"Cellular Rewriting";
            case "simbiote_bone_bloom"->"Bone Bloom";
            case "simbiote_empty_husk"->"Empty Husk";
            case "simbiote_adaptive_organs"->"Adaptive Organs";
            case "simbiote_false_flesh"->"False Flesh";
            case "simbiote_contagion"->"Contagion";
            case "simbiote_creepweave"->"Creepweave";
            case "simbiote_inhabit"->"Inhabit (Neural Link)";
            case "simbiote_apex_mutation"->"Apex Mutation";
            case "simbiote_perfect_impostor"->"Perfect Impostor";
            case "simbiote_host_assimilation"->"Host Assimilation";
            case "simbiote_monstrous_emergence"->"Monstrous Emergence";
            case "simbiote_reconstitution"->"Reconstitution";
            default->ability;
        };
        if(ability.startsWith("lich_")){
            var art=com.bannerclaim.ascendancy.lich.LichDesign.skill(ability.substring(5));
            return art==null?spec:art.title();
        }
        if(ability.startsWith("lycan_"))return java.util.Arrays.stream(ability.substring(6).split("_"))
                .map(word->Character.toUpperCase(word.charAt(0))+word.substring(1)).collect(java.util.stream.Collectors.joining(" "));
        return LABELS.getOrDefault(ability,spec);
    }
    public static boolean unlocked(String spec, String primary, Collection<String> unlocked) {
        if (!isClass(spec)) return true;
        String ability = spec.substring(6);
        if("simbiote".equals(primary))return SIMBIOTE_STARTERS.contains(ability)
            || SIMBIOTE_POWERS.contains(ability) && unlocked.contains("sim_skill_"+ability.substring("simbiote_".length()));
        if("lich".equals(primary))return LICH_POWERS.contains(ability)&&unlocked.contains(ability);
        if("dragonborn".equals(primary))return DRAGON_POWERS.contains(ability)&&unlocked.contains(ability);
        if("lycanthrope".equals(primary))return LYCANTHROPE_POWERS.contains(ability)&&unlocked.contains(ability);
        return "vampire".equals(primary) && ("feed".equals(ability) || unlocked.contains(ability));
    }
    public void initialize(boolean vampire, List<String> availableSpells) {
        if(!seeded) seeded=true;
        if(vampire && !vampireDefaultsAdded) {
            String[] combat=loadouts.get(COMBAT), travel=loadouts.get(TRAVEL);
            int index=0;
            // Seed a compact starter bar, not all 31 registered Vampire powers.
            // Filling every slot would crowd out Iron's Spells, the entire reason
            // for the unified wheel. All advanced powers remain slot-edit candidates.
            for(String id:List.of("feed","blood_drain","heart_rupture","predators_leap",
                    "bloodrush","monstrous_strength","mesmerize","mist_form")) {
                // On a late Vampire awakening preserve any custom slots or equipped spells.
                while(index<CAPACITY && combat[index]!=null)index++;
                if(index<CAPACITY)combat[index++]="class:"+id;
            }
            index=0;
            for(String id:List.of("predators_leap","feed","bloodrush","monstrous_strength","blood_drain","heart_rupture")) {
                while(index<CAPACITY && travel[index]!=null)index++;
                if(index<CAPACITY)travel[index++]="class:"+id;
            }
            vampireDefaultsAdded=true;
        }
        fillSpells(availableSpells);
        if(selected.isEmpty()) {
            for(int i=0;i<CAPACITY;i++) {
                String candidate=at(i);
                if(candidate!=null && !candidate.equals("empty") && (!isClass(candidate) || vampire)) {selected=candidate;break;}
            }
        }
    }
    public void fillSpells(List<String> spellIds) {
        for(var pair: loadouts.entrySet()) {
            var slots=pair.getValue();
            for(String id : spellIds) {
                String spec="spell:"+id;
                if(!valid(spec)) continue;
                boolean exists=false;
                for(String s : slots) if(spec.equals(s)) { exists=true; break; }
                if(exists) continue;
                for(int i=0;i<slots.length;i++) if(slots[i]==null) {slots[i]=spec;break;}
            }
        }
    }
    /** Right-click editing. 'empty' is intentional and will not auto-fill. */
    public void cycle(int slot,List<String> candidates,int direction) {
        if(slot<0||slot>=CAPACITY) return;
        List<String> values=new ArrayList<>();values.add("empty");
        for(String candidate : candidates) if(valid(candidate) && !values.contains(candidate)) values.add(candidate);
        String now=at(slot);
        int old=values.indexOf(now); if(old<0) old=0;
        int next=Math.floorMod(old + (direction<0?-1:1), values.size());
        assign(activeLoadout,slot,values.get(next));
    }
}
