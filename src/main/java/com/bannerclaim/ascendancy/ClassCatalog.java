package com.bannerclaim.ascendancy;

import java.util.*;

public final class ClassCatalog {
    public record ClassDef(String id, String name, String theme, List<String> archetypes) {}
    public record Skill(String id, String name, String description, String requiredSkill, String archetype, int cost) {}
    private static final Map<String, ClassDef> CLASSES = new LinkedHashMap<>();
    private static final Map<String, List<Skill>> SKILLS = new LinkedHashMap<>();
    static {
        CLASSES.put("dragonborn", new ClassDef("dragonborn", "Dragonborn", "Expeditions, dragon anatomy and the soul bond",
                com.bannerclaim.ascendancy.dragonborn.DragonCodex.FORMS.stream().map(com.bannerclaim.ascendancy.dragonborn.DragonCodex.Form::name).toList()));
        register("lich", "Lich", "Phylactery, inscriptions and soulcraft", "Ossuary Marshal", "Grave Jurist", "Tombwright", "Mortuary Broker", "Hollow Pilgrim");
        register("lycanthrope", "Lycanthrope", "Moon, spoor and beast form", "Packwarden", "Dire Hunt", "Mountain Warden", "Moonshaper", "White Stalker");
        register("vampire", "Vampire", "Blood, predation and dominion", "Blood Sovereign", "Nightstalker", "Crimson Alchemist", "Dreadlord", "Sanguine Oracle");
        CLASSES.put("simbiote",new ClassDef("simbiote","Simbiote","Anatomical evolution, localized creep and parasitic existence",com.bannerclaim.ascendancy.simbiote.SimbioteDesign.PATHS.stream().map(com.bannerclaim.ascendancy.simbiote.SimbioteDesign.Path::name).toList()));
        SKILLS.put("simbiote",List.of()); // Advanced paths stay non-purchasable until implemented.
        register("paladin", "Paladin", "Oaths, protection and judgment", "Dawnbringer", "Oathkeeper", "Inquisitor", "Martyr", "Templar Marshal");
        register("necromancer", "Necromancer", "Death, souls and forbidden rites", "Lich Aspirant", "Bone Architect", "Soul Shepherd", "Plaguebearer", "Grave Monarch");
        register("arcanist", "Arcanist", "Runes, space and spellcraft", "Spellweaver", "Chronomancer", "Riftwalker", "Runebinder", "Archmagus");
        register("druid", "Druid", "Beasts, seasons and living earth", "Wildshaper", "Thornwarden", "Stormcaller", "Grovekeeper", "Fungal Sovereign");
        register("shadowblade", "Shadowblade", "Stealth, sabotage and deception", "Umbral Assassin", "Phantom", "Saboteur", "Whispermaster", "Nightblade");
        register("warlord", "Warlord", "Discipline, battle and conquest", "Juggernaut", "Blademaster", "Battle Marshal", "Berserker", "Iron Sentinel");
        register("occultist", "Occultist", "Pacts, summoning and sacrifice", "Pactbinder", "Void Herald", "Demonologist", "Fatebroker", "Abyssal Vessel");
    }
    private static void register(String id, String name, String theme, String... archetypes) {
        CLASSES.put(id, new ClassDef(id, name, theme, List.of(archetypes)));
        List<Skill> nodes = new ArrayList<>();
        nodes.add(new Skill("awakening", "Awakening", "Your first step into " + name + " power.", null, null, 1));
        nodes.add(new Skill("discipline", "Discipline", "Unlocks the discipline's first passive gift.", "awakening", null, 1));
        nodes.add(new Skill("resolve", "Resolve", "Gain a second persistent class gift.", "discipline", null, 1));
        nodes.add(new Skill("mastery", "Mastery", "Qualify for an irreversible archetype choice.", "resolve", null, 1));
        for (int i = 0; i < archetypes.length; i++) {
            String slug = slug(archetypes[i]);
            nodes.add(new Skill(slug, archetypes[i] + " Ascension", "Embrace the " + archetypes[i] + " path and its signature gift.", "mastery", slug, 2));
        }
        SKILLS.put(id, List.copyOf(nodes));
    }
    public static String slug(String s) { return s.toLowerCase(Locale.ROOT).replace(' ', '_'); }
    public static Map<String, ClassDef> classes() { return Collections.unmodifiableMap(CLASSES); }
    public static ClassDef get(String id) { return CLASSES.get(id); }
    public static List<Skill> skills(String id) { return SKILLS.getOrDefault(id, List.of()); }
    public static Skill skill(String classId, String skillId) { return skills(classId).stream().filter(s -> s.id().equals(skillId)).findFirst().orElse(null); }
    private ClassCatalog() {}
}
