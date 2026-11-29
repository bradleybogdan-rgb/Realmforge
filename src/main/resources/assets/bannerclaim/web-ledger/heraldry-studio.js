'use strict';
/** Realmforge Heraldry Studio for the existing local-only Web Ledger.
 * All design edits are local until Apply; the Minecraft server validates and
 * persists the recipe. Art comes only from packaged, read-only mod resources.
 */
(function(){
const SHAPES=['pointed','swallowtail','square','double_tail','pennant','kite','gonfalon','war_standard','rounded'];
const FABRICS=['velvet','linen','brocade','weathered','silk','damask','war_canvas','rough_wool','leather','ceremonial','chainweave','tapestry'];
const TRIMS=['none','stitched','royal','gothic','military','elven','dwarven','celtic','runic','laurel','thorned','brocade','scalloped'];
const POLES=['none','oak','dark_oak','iron','bronze','gilded','silver_inlaid','elven_wood','dwarven_steel','obsidian','bone','marble','orc_iron','runed_gold'];
const FINIALS=['none','spear','orb','crown','dragon','lion','fleur_de_lis','sun','skull','griffin','phoenix','stag','wolf','ram','raven','crescent','rune_star','kraken','war_axe','thorn_crown','wyvern','dwarven_hammer'];
const HANGERS=['none','loops','rings','ribbons','chains','gold_hooks','elven_links','iron_clasps','ceremonial_knots','bronze_grommets','silver_grommets','black_iron_grommets','leather_buckles','crimson_straps','braided_rope','elven_leaf_clasps','dwarven_plate_hooks'];
const SHAPES2=['rectangle','circle','diamond','triangle','horizontal_stripe','vertical_stripe','diagonal_band','cross','chevron','quartered','half_vertical','half_horizontal','roundel','stripe_pair','saltire','canton','hexagon','octagon','shield_plate','heart','annulus','arch','scallop','sun_disk','crescent','ribbon','shield_cross','star_six','star_eight','arrow','wedge','bar_pair'];
const STAMPS=['lion','dragon','wolf','stag','falcon','crown','sword','tower','oak','sun','moon','star','raven','serpent','skull','axe','shield','fleur_de_lis','laurel','rune','knotwork','rose','flame','anchor','hammer','spear','trident','chalice','key','wing','griffin','horse','bear','phoenix','crown_spires','compass',
 'boar','demon','kraken','orc_tusks','ram','rune_star','wyvern','royal_griffin','moon_wolf','forge_ram','night_raven','sun_phoenix','dragon_keep','orc_warboar','death_axes','abyssal_compass','forest_stag',
 'accent_antler_left','accent_antler_right','accent_arrow','accent_bone','accent_chain','accent_claws','accent_dragon_wing_left','accent_dragon_wing_right','accent_falcon_wing_left','accent_falcon_wing_right','accent_fang','accent_feather_left','accent_feather_right','accent_flame','accent_horn','accent_laurel_sprig','accent_moon','accent_oak_leaf','accent_orb','accent_ring','accent_rose','accent_rune','accent_shield','accent_skull','accent_sparkle','accent_star','accent_sun','accent_talon_left','accent_talon_right','accent_thorn_branch',
 'crowned_lion','wreathed_lion','guarded_lion','crowned_griffin','wreathed_griffin','guarded_griffin','crowned_dragon','wreathed_dragon','guarded_dragon','crowned_falcon','wreathed_falcon','guarded_falcon','crowned_stag','wreathed_stag','guarded_stag','crowned_wolf','wreathed_wolf','guarded_wolf','crowned_bear','wreathed_bear','guarded_bear','crowned_boar','wreathed_boar','guarded_boar','crowned_oak','wreathed_oak','guarded_oak','crowned_sun','wreathed_sun','guarded_sun','crowned_moon','wreathed_moon','guarded_moon','crowned_crown','wreathed_crown','guarded_crown','crowned_wyvern','wreathed_wyvern','guarded_wyvern','crowned_phoenix','wreathed_phoenix','guarded_phoenix','crowned_raven','wreathed_raven','guarded_raven','crowned_tower','wreathed_tower','guarded_tower','crowned_hammer','wreathed_hammer','guarded_hammer','crowned_ram','wreathed_ram','guarded_ram','crowned_orc_tusks','wreathed_orc_tusks','guarded_orc_tusks','crowned_axe','wreathed_axe','guarded_axe','crowned_skull','wreathed_skull','guarded_skull','crowned_demon','wreathed_demon','guarded_demon','accent_antler_left_arch','accent_antler_left_pair','accent_antler_left_crest','accent_antler_left_halo','accent_antler_left_knot','accent_antler_left_leaf','accent_antler_left_bar','accent_antler_left_drop','accent_antler_left_rays','accent_antler_right_arch','accent_antler_right_pair','accent_antler_right_crest','accent_antler_right_halo','accent_antler_right_knot','accent_antler_right_leaf','accent_antler_right_bar','accent_antler_right_drop','accent_antler_right_rays','accent_arrow_arch','accent_arrow_pair','accent_arrow_crest','accent_arrow_halo','accent_arrow_knot','accent_arrow_leaf','accent_arrow_bar','accent_arrow_drop','accent_arrow_rays','accent_bone_arch','accent_bone_pair','accent_bone_crest','accent_bone_halo','accent_bone_knot','accent_bone_leaf','accent_bone_bar','accent_bone_drop','accent_bone_rays','accent_chain_arch','accent_chain_pair','accent_chain_crest','accent_chain_halo','accent_chain_knot','accent_chain_leaf','accent_chain_bar','accent_chain_drop','accent_chain_rays','accent_claws_arch','accent_claws_pair','accent_claws_crest','accent_claws_halo','accent_claws_knot','accent_claws_leaf','accent_claws_bar','accent_claws_drop','accent_claws_rays','accent_dragon_wing_left_arch','accent_dragon_wing_left_pair','accent_dragon_wing_left_crest','accent_dragon_wing_left_halo','accent_dragon_wing_left_knot','accent_dragon_wing_left_leaf','accent_dragon_wing_left_bar','accent_dragon_wing_left_drop','accent_dragon_wing_left_rays','accent_dragon_wing_right_arch','accent_dragon_wing_right_pair','accent_dragon_wing_right_crest','accent_dragon_wing_right_halo','accent_dragon_wing_right_knot','accent_dragon_wing_right_leaf','accent_dragon_wing_right_bar','accent_dragon_wing_right_drop','accent_dragon_wing_right_rays','accent_falcon_wing_left_arch','accent_falcon_wing_left_pair','accent_falcon_wing_left_crest','accent_falcon_wing_left_halo','accent_falcon_wing_left_knot','accent_falcon_wing_left_leaf','accent_falcon_wing_left_bar','accent_falcon_wing_left_drop','accent_falcon_wing_left_rays','accent_falcon_wing_right_arch','accent_falcon_wing_right_pair','accent_falcon_wing_right_crest','accent_falcon_wing_right_halo','accent_falcon_wing_right_knot','accent_falcon_wing_right_leaf','accent_falcon_wing_right_bar','accent_falcon_wing_right_drop','accent_falcon_wing_right_rays','accent_fang_arch','accent_fang_pair','accent_fang_crest','accent_fang_halo','accent_fang_knot','accent_fang_leaf','accent_fang_bar','accent_fang_drop','accent_fang_rays','accent_feather_left_arch','accent_feather_left_pair','accent_feather_left_crest','accent_feather_left_halo','accent_feather_left_knot','accent_feather_left_leaf','accent_feather_left_bar','accent_feather_left_drop','accent_feather_left_rays','accent_feather_right_arch','accent_feather_right_pair','accent_feather_right_crest','accent_feather_right_halo','accent_feather_right_knot','accent_feather_right_leaf','accent_feather_right_bar','accent_feather_right_drop','accent_feather_right_rays','accent_flame_arch','accent_flame_pair','accent_flame_crest','accent_flame_halo','accent_flame_knot','accent_flame_leaf','accent_flame_bar','accent_flame_drop','accent_flame_rays','accent_horn_arch','accent_horn_pair','accent_horn_crest','accent_horn_halo','accent_horn_knot','accent_horn_leaf','accent_horn_bar','accent_horn_drop','accent_horn_rays','accent_laurel_sprig_arch','accent_laurel_sprig_pair','accent_laurel_sprig_crest','accent_laurel_sprig_halo','accent_laurel_sprig_knot','accent_laurel_sprig_leaf','accent_laurel_sprig_bar','accent_laurel_sprig_drop','accent_laurel_sprig_rays','accent_moon_arch','accent_moon_pair','accent_moon_crest','accent_moon_halo','accent_moon_knot','accent_moon_leaf','accent_moon_bar','accent_moon_drop','accent_moon_rays','accent_oak_leaf_arch','accent_oak_leaf_pair','accent_oak_leaf_crest','accent_oak_leaf_halo','accent_oak_leaf_knot','accent_oak_leaf_leaf','accent_oak_leaf_bar','accent_oak_leaf_drop','accent_oak_leaf_rays','accent_orb_arch','accent_orb_pair','accent_orb_crest','accent_orb_halo','accent_orb_knot','accent_orb_leaf','accent_orb_bar','accent_orb_drop','accent_orb_rays','accent_ring_arch','accent_ring_pair','accent_ring_crest','accent_ring_halo','accent_ring_knot','accent_ring_leaf','accent_ring_bar','accent_ring_drop','accent_ring_rays','accent_rose_arch','accent_rose_pair','accent_rose_crest','accent_rose_halo','accent_rose_knot','accent_rose_leaf','accent_rose_bar','accent_rose_drop','accent_rose_rays','accent_rune_arch','accent_rune_pair','accent_rune_crest','accent_rune_halo','accent_rune_knot','accent_rune_leaf','accent_rune_bar','accent_rune_drop','accent_rune_rays','accent_shield_arch','accent_shield_pair','accent_shield_crest','accent_shield_halo','accent_shield_knot','accent_shield_leaf','accent_shield_bar','accent_shield_drop','accent_shield_rays','accent_skull_arch','accent_skull_pair','accent_skull_crest','accent_skull_halo','accent_skull_knot','accent_skull_leaf','accent_skull_bar','accent_skull_drop','accent_skull_rays','accent_sparkle_arch','accent_sparkle_pair','accent_sparkle_crest','accent_sparkle_halo','accent_sparkle_knot','accent_sparkle_leaf','accent_sparkle_bar','accent_sparkle_drop','accent_sparkle_rays','accent_star_arch','accent_star_pair','accent_star_crest','accent_star_halo','accent_star_knot','accent_star_leaf','accent_star_bar','accent_star_drop','accent_star_rays','accent_sun_arch','accent_sun_pair','accent_sun_crest','accent_sun_halo','accent_sun_knot','accent_sun_leaf','accent_sun_bar','accent_sun_drop','accent_sun_rays','accent_talon_left_arch','accent_talon_left_pair','accent_talon_left_crest','accent_talon_left_halo','accent_talon_left_knot','accent_talon_left_leaf','accent_talon_left_bar','accent_talon_left_drop','accent_talon_left_rays','accent_talon_right_arch','accent_talon_right_pair','accent_talon_right_crest','accent_talon_right_halo','accent_talon_right_knot','accent_talon_right_leaf','accent_talon_right_bar','accent_talon_right_drop','accent_talon_right_rays','accent_thorn_branch_arch','accent_thorn_branch_pair','accent_thorn_branch_crest','accent_thorn_branch_halo','accent_thorn_branch_knot','accent_thorn_branch_leaf','accent_thorn_branch_bar','accent_thorn_branch_drop','accent_thorn_branch_rays','atelier_moonwolf','atelier_ember_phoenix','atelier_golden_stag','atelier_deep_kraken','atelier_ivory_griffin','atelier_mountain_anvil','atelier_moonstone_serpent','atelier_sea_wyvern','atelier_sun_lion','atelier_shadow_raven','atelier_bone','atelier_dual_flame','atelier_blood_rose','atelier_raven_feather','atelier_gilded_key','atelier_silver_crescent','atelier_oak_acorns','atelier_ember_lantern','atelier_crossed_daggers','atelier_amethyst_crystal','atelier_star_unicorn','atelier_infernal_ram','atelier_mountain_forge','atelier_veil_spider','atelier_sunscale_crocodile','atelier_luna_moth','atelier_warboar','atelier_tide_hippocampus','atelier_eclipse_ouroboros','atelier_solar_king','atelier_royal_key','atelier_runed_horn','atelier_moonstone_chalice','atelier_emerald_laurel','atelier_starlight_comet','atelier_pearl_trident','atelier_sealed_scroll','atelier_amethyst_spider','atelier_quartered_shield','atelier_antler_medallion','atelier_crimson_wyrm','atelier_celestial_duality','atelier_bloodmoon_citadel','atelier_stormgate','atelier_veiled_revenant','atelier_prismatic_crown','atelier_tempest_eye','atelier_skyhold','atelier_chronos_wheel','atelier_twin_elementals','atelier_arcane_codex','atelier_spirit_censer','atelier_crimson_elixir','atelier_ritual_pennant','atelier_masquerade_mask','atelier_winged_blade','atelier_iron_bell','atelier_guild_purse','atelier_storm_runestone','atelier_nautilus_relic','accent_draped_teal_ribbon','accent_tattered_red_ribbon','accent_braided_cord','accent_hanging_tassels','accent_laurel_wreath','accent_oak_acorns','accent_ivy_sprig','accent_white_lily','accent_blood_roses','accent_thorn_vine','accent_blue_crystal_shards','accent_ruby_gem_mount','accent_eight_point_star','accent_silver_crescent','accent_golden_sun_face','accent_arcane_knot','accent_ouroboros','accent_clockwork_gears','accent_hourglass','accent_antique_key','accent_raven_quill','accent_violet_myconids','accent_shelf_fungi','accent_glowing_spores','accent_lantern_blossoms','accent_teal_mana_wisp','accent_purple_aether_wisp','accent_chain_drape','accent_gold_corner_flourish','accent_mossy_stonework','atelier_wayfinder_compass','atelier_ruby_crown','atelier_myconid_phial','atelier_horned_oath_ring','atelier_cartographers_scroll','atelier_aether_lantern','atelier_astral_elixir','atelier_ivory_skyhold','atelier_sun_spear_order','atelier_serpent_waywheel'];
const LEGACY_ACCESSORIES=['accent_antler_left','accent_antler_right','accent_arrow','accent_bone','accent_chain','accent_claws','accent_dragon_wing_left','accent_dragon_wing_right','accent_falcon_wing_left','accent_falcon_wing_right','accent_fang','accent_feather_left','accent_feather_right','accent_flame','accent_horn','accent_laurel_sprig','accent_moon','accent_oak_leaf','accent_orb','accent_ring','accent_rose','accent_rune','accent_shield','accent_skull','accent_sparkle','accent_star','accent_sun','accent_talon_left','accent_talon_right','accent_thorn_branch',
 'accent_antler_left_arch','accent_antler_left_pair','accent_antler_left_crest','accent_antler_left_halo','accent_antler_left_knot','accent_antler_left_leaf','accent_antler_left_bar','accent_antler_left_drop','accent_antler_left_rays','accent_antler_right_arch','accent_antler_right_pair','accent_antler_right_crest','accent_antler_right_halo','accent_antler_right_knot','accent_antler_right_leaf','accent_antler_right_bar','accent_antler_right_drop','accent_antler_right_rays','accent_arrow_arch','accent_arrow_pair','accent_arrow_crest','accent_arrow_halo','accent_arrow_knot','accent_arrow_leaf','accent_arrow_bar','accent_arrow_drop','accent_arrow_rays','accent_bone_arch','accent_bone_pair','accent_bone_crest','accent_bone_halo','accent_bone_knot','accent_bone_leaf','accent_bone_bar','accent_bone_drop','accent_bone_rays','accent_chain_arch','accent_chain_pair','accent_chain_crest','accent_chain_halo','accent_chain_knot','accent_chain_leaf','accent_chain_bar','accent_chain_drop','accent_chain_rays','accent_claws_arch','accent_claws_pair','accent_claws_crest','accent_claws_halo','accent_claws_knot','accent_claws_leaf','accent_claws_bar','accent_claws_drop','accent_claws_rays','accent_dragon_wing_left_arch','accent_dragon_wing_left_pair','accent_dragon_wing_left_crest','accent_dragon_wing_left_halo','accent_dragon_wing_left_knot','accent_dragon_wing_left_leaf','accent_dragon_wing_left_bar','accent_dragon_wing_left_drop','accent_dragon_wing_left_rays','accent_dragon_wing_right_arch','accent_dragon_wing_right_pair','accent_dragon_wing_right_crest','accent_dragon_wing_right_halo','accent_dragon_wing_right_knot','accent_dragon_wing_right_leaf','accent_dragon_wing_right_bar','accent_dragon_wing_right_drop','accent_dragon_wing_right_rays','accent_falcon_wing_left_arch','accent_falcon_wing_left_pair','accent_falcon_wing_left_crest','accent_falcon_wing_left_halo','accent_falcon_wing_left_knot','accent_falcon_wing_left_leaf','accent_falcon_wing_left_bar','accent_falcon_wing_left_drop','accent_falcon_wing_left_rays','accent_falcon_wing_right_arch','accent_falcon_wing_right_pair','accent_falcon_wing_right_crest','accent_falcon_wing_right_halo','accent_falcon_wing_right_knot','accent_falcon_wing_right_leaf','accent_falcon_wing_right_bar','accent_falcon_wing_right_drop','accent_falcon_wing_right_rays','accent_fang_arch','accent_fang_pair','accent_fang_crest','accent_fang_halo','accent_fang_knot','accent_fang_leaf','accent_fang_bar','accent_fang_drop','accent_fang_rays','accent_feather_left_arch','accent_feather_left_pair','accent_feather_left_crest','accent_feather_left_halo','accent_feather_left_knot','accent_feather_left_leaf','accent_feather_left_bar','accent_feather_left_drop','accent_feather_left_rays','accent_feather_right_arch','accent_feather_right_pair','accent_feather_right_crest','accent_feather_right_halo','accent_feather_right_knot','accent_feather_right_leaf','accent_feather_right_bar','accent_feather_right_drop','accent_feather_right_rays','accent_flame_arch','accent_flame_pair','accent_flame_crest','accent_flame_halo','accent_flame_knot','accent_flame_leaf','accent_flame_bar','accent_flame_drop','accent_flame_rays','accent_horn_arch','accent_horn_pair','accent_horn_crest','accent_horn_halo','accent_horn_knot','accent_horn_leaf','accent_horn_bar','accent_horn_drop','accent_horn_rays','accent_laurel_sprig_arch','accent_laurel_sprig_pair','accent_laurel_sprig_crest','accent_laurel_sprig_halo','accent_laurel_sprig_knot','accent_laurel_sprig_leaf','accent_laurel_sprig_bar','accent_laurel_sprig_drop','accent_laurel_sprig_rays','accent_moon_arch','accent_moon_pair','accent_moon_crest','accent_moon_halo','accent_moon_knot','accent_moon_leaf','accent_moon_bar','accent_moon_drop','accent_moon_rays','accent_oak_leaf_arch','accent_oak_leaf_pair','accent_oak_leaf_crest','accent_oak_leaf_halo','accent_oak_leaf_knot','accent_oak_leaf_leaf','accent_oak_leaf_bar','accent_oak_leaf_drop','accent_oak_leaf_rays','accent_orb_arch','accent_orb_pair','accent_orb_crest','accent_orb_halo','accent_orb_knot','accent_orb_leaf','accent_orb_bar','accent_orb_drop','accent_orb_rays','accent_ring_arch','accent_ring_pair','accent_ring_crest','accent_ring_halo','accent_ring_knot','accent_ring_leaf','accent_ring_bar','accent_ring_drop','accent_ring_rays','accent_rose_arch','accent_rose_pair','accent_rose_crest','accent_rose_halo','accent_rose_knot','accent_rose_leaf','accent_rose_bar','accent_rose_drop','accent_rose_rays','accent_rune_arch','accent_rune_pair','accent_rune_crest','accent_rune_halo','accent_rune_knot','accent_rune_leaf','accent_rune_bar','accent_rune_drop','accent_rune_rays','accent_shield_arch','accent_shield_pair','accent_shield_crest','accent_shield_halo','accent_shield_knot','accent_shield_leaf','accent_shield_bar','accent_shield_drop','accent_shield_rays','accent_skull_arch','accent_skull_pair','accent_skull_crest','accent_skull_halo','accent_skull_knot','accent_skull_leaf','accent_skull_bar','accent_skull_drop','accent_skull_rays','accent_sparkle_arch','accent_sparkle_pair','accent_sparkle_crest','accent_sparkle_halo','accent_sparkle_knot','accent_sparkle_leaf','accent_sparkle_bar','accent_sparkle_drop','accent_sparkle_rays','accent_star_arch','accent_star_pair','accent_star_crest','accent_star_halo','accent_star_knot','accent_star_leaf','accent_star_bar','accent_star_drop','accent_star_rays','accent_sun_arch','accent_sun_pair','accent_sun_crest','accent_sun_halo','accent_sun_knot','accent_sun_leaf','accent_sun_bar','accent_sun_drop','accent_sun_rays','accent_talon_left_arch','accent_talon_left_pair','accent_talon_left_crest','accent_talon_left_halo','accent_talon_left_knot','accent_talon_left_leaf','accent_talon_left_bar','accent_talon_left_drop','accent_talon_left_rays','accent_talon_right_arch','accent_talon_right_pair','accent_talon_right_crest','accent_talon_right_halo','accent_talon_right_knot','accent_talon_right_leaf','accent_talon_right_bar','accent_talon_right_drop','accent_talon_right_rays','accent_thorn_branch_arch','accent_thorn_branch_pair','accent_thorn_branch_crest','accent_thorn_branch_halo','accent_thorn_branch_knot','accent_thorn_branch_leaf','accent_thorn_branch_bar','accent_thorn_branch_drop','accent_thorn_branch_rays'];
const ACCESSORIES=['atelier_bone','atelier_dual_flame','atelier_blood_rose','atelier_raven_feather','atelier_gilded_key','atelier_silver_crescent','atelier_oak_acorns','atelier_ember_lantern','atelier_crossed_daggers','atelier_amethyst_crystal','atelier_royal_key','atelier_runed_horn','atelier_moonstone_chalice','atelier_emerald_laurel','atelier_starlight_comet','atelier_pearl_trident','atelier_sealed_scroll','atelier_amethyst_spider','atelier_quartered_shield','atelier_antler_medallion','atelier_arcane_codex','atelier_spirit_censer','atelier_crimson_elixir','atelier_ritual_pennant','atelier_masquerade_mask','atelier_winged_blade','atelier_iron_bell','atelier_guild_purse','atelier_storm_runestone','atelier_nautilus_relic','accent_draped_teal_ribbon','accent_tattered_red_ribbon','accent_braided_cord','accent_hanging_tassels','accent_laurel_wreath','accent_oak_acorns','accent_ivy_sprig','accent_white_lily','accent_blood_roses','accent_thorn_vine','accent_blue_crystal_shards','accent_ruby_gem_mount','accent_eight_point_star','accent_silver_crescent','accent_golden_sun_face','accent_arcane_knot','accent_ouroboros','accent_clockwork_gears','accent_hourglass','accent_antique_key','accent_raven_quill','accent_violet_myconids','accent_shelf_fungi','accent_glowing_spores','accent_lantern_blossoms','accent_teal_mana_wisp','accent_purple_aether_wisp','accent_chain_drape','accent_gold_corner_flourish','accent_mossy_stonework'];
const ACCESSORY_CATEGORIES={"Relics & craft":["atelier_bone","atelier_gilded_key","atelier_ember_lantern","atelier_crossed_daggers","atelier_royal_key","atelier_runed_horn","atelier_moonstone_chalice","atelier_sealed_scroll","atelier_quartered_shield","atelier_arcane_codex","atelier_ritual_pennant","atelier_masquerade_mask","atelier_winged_blade","atelier_iron_bell","atelier_guild_purse"],"Nature":["atelier_blood_rose","atelier_raven_feather","atelier_oak_acorns","atelier_emerald_laurel","atelier_antler_medallion"],"Arcane & celestial":["atelier_dual_flame","atelier_silver_crescent","atelier_amethyst_crystal","atelier_starlight_comet","atelier_pearl_trident","atelier_amethyst_spider","atelier_spirit_censer","atelier_crimson_elixir","atelier_storm_runestone"],"Seas & tides":["atelier_nautilus_relic"]};
function accessoryInCategory(name,category){
 return category==='All'||(ACCESSORY_CATEGORIES[category]||[]).includes(name);
}
const STRIPS=['gold_braid','silver_chain','elven_vine','dwarven_runes','royal_beads','gothic_thorns','celtic_knot','pearl_rope','iron_rivets','laurel_rail','sunburst_repeat','war_stitch'];
const FINISHES=['natural','embroidered','metallic','wooden','linen','worn','scratched','tattered','scorched','patched'];
const DAMAGES=['none','frayed','pierced','ragged','burned','shredded'];
const PLACEMENTS=['center','both_ends','left_end','right_end'];
// Quality control: this shelf may be extended only when art is hand-reviewed
// against the detailed dragon/griffin embroidery benchmark. Older saves may
// contain unapproved stamps, but new designs cannot pick them here.
const PREMIUM=new Set(['atelier_moonwolf','atelier_ember_phoenix','atelier_golden_stag','atelier_deep_kraken','atelier_ivory_griffin','atelier_mountain_anvil','atelier_moonstone_serpent','atelier_sea_wyvern','atelier_sun_lion','atelier_shadow_raven','atelier_star_unicorn','atelier_infernal_ram','atelier_mountain_forge','atelier_veil_spider','atelier_sunscale_crocodile','atelier_luna_moth','atelier_warboar','atelier_tide_hippocampus','atelier_eclipse_ouroboros','atelier_solar_king','atelier_crimson_wyrm','atelier_celestial_duality','atelier_bloodmoon_citadel','atelier_stormgate','atelier_veiled_revenant','atelier_prismatic_crown','atelier_tempest_eye','atelier_skyhold','atelier_chronos_wheel','atelier_twin_elementals','atelier_wayfinder_compass','atelier_ruby_crown','atelier_myconid_phial','atelier_horned_oath_ring','atelier_cartographers_scroll','atelier_aether_lantern','atelier_astral_elixir','atelier_ivory_skyhold','atelier_sun_spear_order','atelier_serpent_waywheel']);
const PREMIUM_CATEGORIES={"Northern / Lunar":["atelier_moonwolf","atelier_moonstone_serpent","atelier_star_unicorn","atelier_luna_moth","atelier_eclipse_ouroboros","atelier_celestial_duality"],"Fire / Sun":["atelier_ember_phoenix","atelier_sun_lion","atelier_infernal_ram","atelier_sunscale_crocodile","atelier_solar_king","atelier_crimson_wyrm"],"Forests / Fae":["atelier_golden_stag"],"Seas / Abyss":["atelier_deep_kraken","atelier_sea_wyvern","atelier_tide_hippocampus"],"Sky / Empire":["atelier_ivory_griffin","atelier_star_unicorn","atelier_skyhold"],"Forge / Dwarven":["atelier_mountain_anvil","atelier_mountain_forge"],"Dark / Shadow":["atelier_shadow_raven","atelier_veil_spider","atelier_bloodmoon_citadel","atelier_veiled_revenant"],"Wild / Bestial":["atelier_warboar"],"Arcane / Portals":["atelier_stormgate","atelier_prismatic_crown","atelier_chronos_wheel"],"Storm / Elements":["atelier_tempest_eye","atelier_twin_elementals"],"Refined Relics / Orders":["atelier_wayfinder_compass","atelier_ruby_crown","atelier_myconid_phial","atelier_horned_oath_ring","atelier_cartographers_scroll","atelier_aether_lantern","atelier_astral_elixir","atelier_ivory_skyhold","atelier_sun_spear_order","atelier_serpent_waywheel"]};
function sigilInCategory(name,category){
 return category==='All'||(PREMIUM_CATEGORIES[category]||[]).includes(name);
}
// Banner-safe defaults for accessory stickers (x/y/w/h in thousandths of 256×384 cloth).
// Sticker textures have at least 80px transparent safety margin on 512×512 PNGs.
const BANNER_STICKER_INITIAL_PLACEMENTS={
 "accent_draped_teal_ribbon":[
  180,
  145,
  320,
  205,
  0
 ],
 "accent_tattered_red_ribbon":[
  820,
  145,
  320,
  205,
  0
 ],
 "accent_braided_cord":[
  500,
  153,
  340,
  207,
  0
 ],
 "accent_hanging_tassels":[
  500,
  176,
  370,
  240,
  0
 ],
 "accent_laurel_wreath":[
  500,
  772,
  420,
  260,
  0
 ],
 "accent_oak_acorns":[
  260,
  725,
  280,
  205,
  0
 ],
 "accent_ivy_sprig":[
  170,
  505,
  230,
  300,
  0
 ],
 "accent_white_lily":[
  735,
  730,
  270,
  195,
  0
 ],
 "accent_blood_roses":[
  195,
  185,
  280,
  210,
  0
 ],
 "accent_thorn_vine":[
  840,
  510,
  245,
  330,
  0
 ],
 "accent_blue_crystal_shards":[
  270,
  725,
  260,
  190,
  0
 ],
 "accent_ruby_gem_mount":[
  500,
  176,
  210,
  144,
  0
 ],
 "accent_eight_point_star":[
  300,
  335,
  180,
  123,
  0
 ],
 "accent_silver_crescent":[
  715,
  340,
  220,
  150,
  0
 ],
 "accent_golden_sun_face":[
  500,
  190,
  240,
  160,
  0
 ],
 "accent_arcane_knot":[
  500,
  790,
  240,
  155,
  0
 ],
 "accent_ouroboros":[
  500,
  785,
  290,
  205,
  0
 ],
 "accent_clockwork_gears":[
  740,
  726,
  275,
  190,
  0
 ],
 "accent_hourglass":[
  210,
  650,
  205,
  235,
  0
 ],
 "accent_antique_key":[
  835,
  505,
  200,
  250,
  0
 ],
 "accent_raven_quill":[
  200,
  520,
  210,
  295,
  0
 ],
 "accent_violet_myconids":[
  260,
  723,
  300,
  210,
  0
 ],
 "accent_shelf_fungi":[
  835,
  555,
  235,
  280,
  0
 ],
 "accent_glowing_spores":[
  724,
  365,
  190,
  135,
  0
 ],
 "accent_lantern_blossoms":[
  740,
  724,
  265,
  200,
  0
 ],
 "accent_teal_mana_wisp":[
  265,
  405,
  220,
  165,
  0
 ],
 "accent_purple_aether_wisp":[
  730,
  420,
  220,
  175,
  0
 ],
 "accent_chain_drape":[
  500,
  164,
  405,
  245,
  0
 ],
 "accent_gold_corner_flourish":[
  150,
  165,
  255,
  237,
  0
 ],
 "accent_mossy_stonework":[
  735,
  727,
  295,
  205,
  0
 ]
};
Object.assign(ACCESSORY_CATEGORIES,{
 "Ribbons & cords": [
  "accent_draped_teal_ribbon",
  "accent_tattered_red_ribbon",
  "accent_braided_cord",
  "accent_hanging_tassels",
  "accent_raven_quill",
  "accent_chain_drape"
 ],
 "Nature & growth": [
  "accent_laurel_wreath",
  "accent_oak_acorns",
  "accent_ivy_sprig",
  "accent_white_lily",
  "accent_blood_roses"
 ],
 "Corners & framing": [
  "accent_thorn_vine",
  "accent_gold_corner_flourish",
  "accent_mossy_stonework"
 ],
 "Gems & celestial": [
  "accent_blue_crystal_shards",
  "accent_ruby_gem_mount",
  "accent_eight_point_star",
  "accent_silver_crescent",
  "accent_golden_sun_face"
 ],
 "Arcane & relics": [
  "accent_arcane_knot",
  "accent_ouroboros",
  "accent_clockwork_gears",
  "accent_hourglass",
  "accent_antique_key"
 ],
 "Fungi & magic": [
  "accent_violet_myconids",
  "accent_shelf_fungi",
  "accent_glowing_spores",
  "accent_lantern_blossoms",
  "accent_teal_mana_wisp",
  "accent_purple_aether_wisp"
 ],
 "Fit: corners": [
  "accent_draped_teal_ribbon",
  "accent_tattered_red_ribbon",
  "accent_oak_acorns",
  "accent_white_lily",
  "accent_blood_roses",
  "accent_blue_crystal_shards",
  "accent_clockwork_gears",
  "accent_violet_myconids",
  "accent_lantern_blossoms",
  "accent_gold_corner_flourish",
  "accent_mossy_stonework"
 ],
 "Fit: sides": [
  "accent_ivy_sprig",
  "accent_thorn_vine",
  "accent_antique_key",
  "accent_raven_quill",
  "accent_shelf_fungi"
 ],
 "Fit: top/bottom": [
  "accent_braided_cord",
  "accent_hanging_tassels",
  "accent_laurel_wreath",
  "accent_ruby_gem_mount",
  "accent_golden_sun_face",
  "accent_arcane_knot",
  "accent_ouroboros",
  "accent_chain_drape"
 ],
 "Fit: open spaces": [
  "accent_eight_point_star",
  "accent_silver_crescent",
  "accent_hourglass",
  "accent_glowing_spores",
  "accent_teal_mana_wisp",
  "accent_purple_aether_wisp"
 ]
});
const MAX_LAYERS=24, W=256,H=384,SW=560,SH=720, BX=152,BY=156;
const pretty=s=>String(s).replaceAll('_',' ').replace(/\b\w/g,c=>c.toUpperCase());
const n=(v,lo,hi)=>Math.max(lo,Math.min(hi,Number.isFinite(+v)?Math.round(+v):lo));
const clone=o=>JSON.parse(JSON.stringify(o));
const rgb=n=>('#'+((n>>>0)&0xFFFFFF).toString(16).padStart(6,'0'));
const parseColor=v=>parseInt(String(v).replace('#',''),16)&0xFFFFFF;
const el=(tag,cls='',txt)=>{const e=document.createElement(tag);e.className=cls;if(txt!==undefined)e.textContent=String(txt);return e;};
const append=(root,...items)=>{items.forEach(item=>{if(item)root.append(item)});return root;};
const url=(kind,name)=>'/heraldry-assets/'+kind+'/'+name+'.png';
const defaultHardware=()=>({pole:'gilded',finial:'lion',hanger:'loops',poleColor:0xD0AC68,finialColor:0xF3C766,metalColor:0xE6CB8F,hangerColor:0xCEB16D,scale:100,placement:'center',offsetX:0,offsetY:0,poleWidth:100,poleThickness:100,poleOffsetX:0,poleOffsetY:0});
const defaultMaterial=()=>({finish:'natural',damage:'none',opacity:100,wear:0,sheen:25,dirt:0,snow:0,wet:0});
const newRecipe=()=>({shape:'pointed',fabric:'velvet',trim:'royal',fieldColor:0x8D1931,trimColor:0xE0B965,
 layers:[{kind:0,asset:'atelier_moonwolf',x:500,y:480,width:680,height:620,angle:0,color:0xECC86A,visible:true,flipX:false,finish:'embroidered',opacity:100}],hardware:defaultHardware(),material:defaultMaterial(),recolors:[]});
const presets=[
 {name:'Northern Moonwolf',base:0x19385D,ink:0xD6E6F6,stamp:'atelier_moonwolf',shape:'pointed',finial:'wolf',pole:'silver_inlaid'},
 {name:'Ember Phoenix Order',base:0x601C1C,ink:0xF8BE56,stamp:'atelier_ember_phoenix',shape:'swallowtail',finial:'phoenix',pole:'gilded'},
 {name:'Emerald Stag Court',base:0x134C3A,ink:0xD6C587,stamp:'atelier_golden_stag',shape:'kite',finial:'stag',pole:'elven_wood'},
 {name:'Kraken Depths',base:0x123747,ink:0x87B8B9,stamp:'atelier_deep_kraken',shape:'pennant',finial:'kraken',pole:'obsidian'},
 {name:'Ivory Griffin Empire',base:0x4B2C5F,ink:0xF1D8A5,stamp:'atelier_ivory_griffin',shape:'gonfalon',finial:'griffin',pole:'gilded'},
 {name:'Mountain Anvil League',base:0x32383E,ink:0xCC8E48,stamp:'atelier_mountain_anvil',shape:'war_standard',finial:'dwarven_hammer',pole:'dwarven_steel'},
 {name:'Moonstone Serpent Cabal',base:0x3E2867,ink:0xAB96DD,stamp:'atelier_moonstone_serpent',shape:'swallowtail',finial:'rune_star',pole:'silver_inlaid'},
 {name:'Wyvern Tide Fleet',base:0x114A57,ink:0x74CECF,stamp:'atelier_sea_wyvern',shape:'pennant',finial:'wyvern',pole:'bronze'},
 {name:'Solar Lion Dominion',base:0x8D2B28,ink:0xEFC78A,stamp:'atelier_sun_lion',shape:'pointed',finial:'lion',pole:'gilded'},
 {name:'Shadow Raven Conclave',base:0x282C3B,ink:0x94C7BB,stamp:'atelier_shadow_raven',shape:'rounded',finial:'raven',pole:'obsidian'}
];
function preset(p){let r=newRecipe();r.fieldColor=p.base;r.trimColor=p.ink;r.shape=p.shape;
 r.layers[0].asset=p.stamp;r.layers[0].color=p.ink;r.hardware.finial=p.finial;r.hardware.pole=p.pole;
 return r;}
function sanitize(raw){
 // Works for Gson's record JSON as well as the Studio's own import/export.
 if(!raw||typeof raw!=='object'||!SHAPES.includes(raw.shape)||!FABRICS.includes(raw.fabric)||!TRIMS.includes(raw.trim))return newRecipe();
 const v=clone(raw);const oldHardware=v.hardware||{};v.hardware={...defaultHardware(),...oldHardware};if(!Object.hasOwn(oldHardware,'metalColor'))v.hardware.metalColor=v.hardware.poleColor;if(!Object.hasOwn(oldHardware,'hangerColor'))v.hardware.hangerColor=v.hardware.poleColor;v.hardware.poleWidth=n(v.hardware.poleWidth,65,115);v.hardware.poleThickness=n(v.hardware.poleThickness,50,160);v.hardware.poleOffsetX=n(v.hardware.poleOffsetX,-20,20);v.hardware.poleOffsetY=n(v.hardware.poleOffsetY,-20,20);v.material={...defaultMaterial(),...(v.material||{})};
 v.recolors=Array.isArray(v.recolors)?v.recolors.slice(0,8).map(r=>({
  sourceColor:n(r.sourceColor,0,0xFFFFFF),targetColor:n(r.targetColor,0,0xFFFFFF),
  tolerance:n(r.tolerance,0,255),softness:n(r.softness,0,255),preserve:n(r.preserve,0,100),
  region:['all','rectangle','ellipse'].includes(r.region)?r.region:'all',
  x0:n(r.x0,-500,1500),y0:n(r.y0,-500,1500),
  x1:n(r.x1,-500,1500),y1:n(r.y1,-500,1500),regionFeather:n(r.regionFeather,0,80)
 })).filter(r=>r.x1>r.x0&&r.y1>r.y0):[];
 v.layers=Array.isArray(v.layers)?v.layers.slice(0,MAX_LAYERS):[];
 for(const l of v.layers){l.visible=l.visible!==false;l.flipX=l.flipX===true;l.finish=FINISHES.includes(l.finish)?l.finish:'embroidered';l.opacity=n(l.opacity??100,10,100);}
 return v;
}
function button(label,fn,cls=''){const b=el('button','hs-button '+cls,label);b.type='button';b.onclick=fn;return b;}
function part(title,description=''){const e=el('section','hs-block');append(e,el('h3','',title));if(description)e.append(el('p','hs-hint',description));return e;}
function colorControl(name,color,change){const row=el('label','hs-color-field');append(row,el('span','',name));
 const wrap=el('div','hs-color-row'),input=el('input','hs-color-picker'),hex=el('input','hs-hex');
 input.type='color';input.value=rgb(color);input.setAttribute('aria-label',name);hex.type='text';hex.maxLength=7;hex.value=rgb(color);hex.setAttribute('aria-label',name+' hex');
 input.oninput=()=>{hex.value=input.value;change(parseColor(input.value),false);};input.onchange=()=>change(parseColor(input.value),true);
 hex.onchange=()=>{if(/^#[0-9a-f]{6}$/i.test(hex.value)){input.value=hex.value;change(parseColor(hex.value),true);}else hex.value=input.value;};
 const sample=button('✣',()=>activeStudio?.beginEyedropper(change),'hs-eyedrop');sample.title='Pick any screen pixel when supported, otherwise sample from the banner canvas';sample.setAttribute('aria-label','Eyedropper for '+name);append(wrap,input,hex,sample);row.append(wrap);return row;}
function choices(name,values,selected,change){const e=el('label','hs-field');append(e,el('span','',name));const s=el('select');
 values.forEach(v=>{const o=el('option','',pretty(v));o.value=v;s.append(o)});s.value=selected;s.onchange=()=>change(s.value);e.append(s);return e;}
function slider(name,value,min,max,step,update){const e=el('label','hs-range');const heading=el('div','hs-range-head');const out=el('output','',String(value));append(heading,el('span','',name),out);
 const input=el('input');input.type='range';input.min=min;input.max=max;input.step=step;input.value=value;
 input.oninput=()=>{out.textContent=input.value;update(+input.value,false);};input.onchange=()=>update(+input.value,true);
 e.append(heading,input);return e;}
function shapePath(ctx,shape){ctx.beginPath();ctx.moveTo(0,0);ctx.lineTo(W,0);
 switch(shape){case 'pointed':ctx.lineTo(W,H*.79);ctx.lineTo(W/2,H);ctx.lineTo(0,H*.79);break;
 case 'swallowtail':ctx.lineTo(W,H);ctx.lineTo(W/2,H*.79);ctx.lineTo(0,H);break;
 case 'double_tail':for(let k=30;k>=0;k--){const x=W*k/30;const v=.79+.21*Math.max(0,Math.abs(Math.sin((x/W)*Math.PI*2)));ctx.lineTo(x,H*v);}break;
 case 'kite':ctx.lineTo(W,H*.66);ctx.lineTo(W/2,H);ctx.lineTo(0,H*.66);break;
 case 'gonfalon':ctx.lineTo(W,H);ctx.lineTo(W*.83,H*.83);ctx.lineTo(W*.67,H);ctx.lineTo(W*.5,H*.83);ctx.lineTo(W*.33,H);ctx.lineTo(W*.17,H*.83);ctx.lineTo(0,H);break;
 case 'war_standard':ctx.lineTo(W,H*.78);ctx.lineTo(W*.8,H);ctx.lineTo(W*.5,H*.8);ctx.lineTo(W*.2,H);ctx.lineTo(0,H*.78);break;
 case 'rounded':ctx.lineTo(W,H*.83);ctx.quadraticCurveTo(W,H,W/2,H);ctx.quadraticCurveTo(0,H,0,H*.83);break;
 case 'pennant':ctx.lineTo(W*.56,H);ctx.lineTo(W*.44,H);break;
 default:ctx.lineTo(W,H);ctx.lineTo(0,H);}
 ctx.closePath();}
function drawingShape(ctx,id){ctx.beginPath();switch(id){
 case 'circle':case 'roundel':ctx.ellipse(0,0,.5,.5,0,0,Math.PI*2);break;
 case 'diamond':ctx.moveTo(0,-.5);ctx.lineTo(.5,0);ctx.lineTo(0,.5);ctx.lineTo(-.5,0);break;
 case 'triangle':ctx.moveTo(0,-.5);ctx.lineTo(.5,.5);ctx.lineTo(-.5,.5);break;
 case 'horizontal_stripe':ctx.rect(-.5,-.13,1,.26);break;
 case 'vertical_stripe':ctx.rect(-.13,-.5,.26,1);break;
 case 'diagonal_band':ctx.moveTo(-.5,-.5);ctx.lineTo(-.33,-.5);ctx.lineTo(.5,.33);ctx.lineTo(.5,.5);ctx.lineTo(.33,.5);ctx.lineTo(-.5,-.33);break;
 case 'cross':ctx.rect(-.105,-.5,.21,1);ctx.rect(-.5,-.105,1,.21);break;
 case 'chevron':ctx.moveTo(-.5,.18);ctx.lineTo(0,-.29);ctx.lineTo(.5,.18);ctx.lineTo(.5,.36);ctx.lineTo(0,-.11);ctx.lineTo(-.5,.36);break;
 case 'quartered':ctx.rect(-.5,-.5,.5,.5);ctx.rect(0,0,.5,.5);break;
 case 'half_vertical':ctx.rect(-.5,-.5,.5,1);break;
 case 'half_horizontal':ctx.rect(-.5,-.5,1,.5);break;
 case 'stripe_pair':ctx.rect(-.5,-.32,1,.18);ctx.rect(-.5,.14,1,.18);break;
 case 'saltire':ctx.moveTo(-.5,-.5);ctx.lineTo(-.38,-.5);ctx.lineTo(.5,.38);ctx.lineTo(.5,.5);ctx.lineTo(.38,.5);ctx.lineTo(-.5,-.38);ctx.closePath();ctx.moveTo(.5,-.5);ctx.lineTo(.38,-.5);ctx.lineTo(-.5,.38);ctx.lineTo(-.5,.5);ctx.lineTo(-.38,.5);ctx.lineTo(.5,-.38);break;
 case 'canton':ctx.rect(-.5,-.5,.44,.44);break;
 case 'hexagon':for(let k=0;k<6;k++){let a=(k+.5)*Math.PI/3;ctx.lineTo(Math.cos(a)*.5,Math.sin(a)*.5);}break;
 case 'octagon':for(let k=0;k<8;k++){let a=(k+.5)*Math.PI/4;ctx.lineTo(Math.cos(a)*.5,Math.sin(a)*.5);}break;
 case 'shield_plate':ctx.moveTo(-.42,-.48);ctx.lineTo(.42,-.48);ctx.lineTo(.42,.15);ctx.lineTo(0,.5);ctx.lineTo(-.42,.15);break;
 case 'heart':ctx.moveTo(0,.45);ctx.bezierCurveTo(-.4,.2,-.68,-.25,-.26,-.45);ctx.bezierCurveTo(-.04,-.52,0,-.25,0,-.25);ctx.bezierCurveTo(0,-.25,.04,-.52,.26,-.45);ctx.bezierCurveTo(.68,-.25,.4,.2,0,.45);break;
 case 'annulus':ctx.arc(0,0,.5,0,Math.PI*2);ctx.moveTo(.32,0);ctx.arc(0,0,.32,0,Math.PI*2,true);break;
 case 'arch':ctx.moveTo(-.45,.5);ctx.lineTo(-.45,0);ctx.arc(0,0,.45,Math.PI,0);ctx.lineTo(.45,.5);break;
 case 'scallop':for(let k=0;k<13;k++){let a=k*Math.PI*2/13;ctx.lineTo(Math.cos(a)*(k%2?.4:.5),Math.sin(a)*(k%2?.4:.5));}break;
 case 'sun_disk':for(let k=0;k<16;k++){let a=k*Math.PI/8,r=k%2?.31:.5;ctx.lineTo(Math.cos(a)*r,Math.sin(a)*r);}break;
 case 'crescent':ctx.arc(0,0,.48,.25,Math.PI*1.75);ctx.arc(.16,-.1,.37,Math.PI*1.3,Math.PI*.5,true);break;
 case 'ribbon':ctx.rect(-.5,-.13,1,.26);break;
 case 'shield_cross':ctx.rect(-.13,-.45,.26,.9);ctx.rect(-.45,-.13,.9,.26);break;
 case 'star_six':case 'star_eight':{const count=id==='star_six'?12:16;for(let k=0;k<count;k++){let a=k*Math.PI*2/count,r=k%2?.2:.5;ctx.lineTo(Math.cos(a)*r,Math.sin(a)*r);}break;}
 case 'arrow':ctx.moveTo(0,-.5);ctx.lineTo(.48,.05);ctx.lineTo(.14,.05);ctx.lineTo(.14,.5);ctx.lineTo(-.14,.5);ctx.lineTo(-.14,.05);ctx.lineTo(-.48,.05);break;
 case 'wedge':ctx.moveTo(0,-.5);ctx.lineTo(.5,.5);ctx.lineTo(-.5,.5);break;
 case 'bar_pair':ctx.rect(-.33,-.5,.18,1);ctx.rect(.15,-.5,.18,1);break;
 default:ctx.rect(-.5,-.5,1,1);}
 ctx.fill('evenodd');}
/** Nondestructive pixel recoloring; same matching and edge falloff as Java.
 * Operates on RGBA after all imagery and hardware are composed. */
function replacementWeight(r,x,y){
 if(r.region==='all')return 1;
 const rx=(x-BX)*1000/W,ry=(y-BY)*1000/H;
 if(rx<r.x0||rx>r.x1||ry<r.y0||ry>r.y1)return 0;
 if(r.region==='rectangle'){
  if(!r.regionFeather)return 1;
  const edge=Math.min((rx-r.x0)*W/1000,(r.x1-rx)*W/1000,
    (ry-r.y0)*H/1000,(r.y1-ry)*H/1000);
  return Math.max(0,Math.min(1,edge/r.regionFeather));
 }
 const ux=(rx-(r.x0+r.x1)/2)/((r.x1-r.x0)/2),
       uy=(ry-(r.y0+r.y1)/2)/((r.y1-r.y0)/2),radius=Math.hypot(ux,uy);
 if(radius>=1)return 0;
 if(!r.regionFeather)return 1;
 const minor=Math.min((r.x1-r.x0)*W/2000,(r.y1-r.y0)*H/2000);
 return Math.max(0,Math.min(1,(1-radius)*minor/r.regionFeather));
}
function recolorRgb(pixel,r,region){
 if(region<=0)return pixel;
 const src=r.sourceColor,to=r.targetColor;
 const pr=pixel>>16&255,pg=pixel>>8&255,pb=pixel&255;
 const diff=Math.hypot(pr-(src>>16&255),pg-(src>>8&255),pb-(src&255))/Math.sqrt(3);
 const match=diff<=r.tolerance?1:r.softness>0?Math.max(0,1-(diff-r.tolerance)/r.softness):0;
 const weight=Math.max(0,Math.min(1,match*region));if(!weight)return pixel;
 const luminance=(pr*.3+pg*.59+pb*.11)-((src>>16&255)*.3+(src>>8&255)*.59+(src&255)*.11);
 const detail=luminance*r.preserve/100;
 const clamp=v=>Math.max(0,Math.min(255,Math.round(v)));
 const rr=clamp(pr*(1-weight)+clamp((to>>16&255)+detail)*weight);
 const gg=clamp(pg*(1-weight)+clamp((to>>8&255)+detail)*weight);
 const bb=clamp(pb*(1-weight)+clamp((to&255)+detail)*weight);
 return (rr<<16)|(gg<<8)|bb;
}
function recolorPixels(imageData,canvasWidth,canvasHeight,rules){
 if(!rules.length)return imageData;
 const bytes=imageData.data;
 for(let y=0;y<canvasHeight;y++)for(let x=0;x<canvasWidth;x++){
  const i=(y*canvasWidth+x)*4;if(bytes[i+3]===0)continue;
  let pixel=(bytes[i]<<16)|(bytes[i+1]<<8)|bytes[i+2];
  for(const rule of rules){
   const weight=replacementWeight(rule,x,y);
   if(weight)pixel=recolorRgb(pixel,rule,weight);
  }
  bytes[i]=pixel>>16&255;bytes[i+1]=pixel>>8&255;bytes[i+2]=pixel&255;
 }
 return imageData;
}

class Studio {
 constructor(options){this.options=options;this.recipe=sanitize(options.recipe);this.selected=this.recipe.layers.length-1;this.selectedIndices=new Set(this.selected>=0?[this.selected]:[]);this.shelf='stamps';this.recolorIndex=0;this.recolorMode=null;
 this.zoom=100;this.panX=0;this.panY=0;this.premiumLimit=48;this.accessoryLimit=48;this.eyePick=null;this.layerClipboard=null;this.accessoryCategory='All';this.accessoryQuery='';this.grid=true;this.snap=true;this.stampCategory='All';this.stampQuery='';this.history=[];this.future=[];this.images=new Map();this.tints=new Map();this.dirty=false;this.notice='Choose a layer or an asset to begin.';this.canvas=null;this.drag=null;this.editStart=null;try{this.savedPresets=JSON.parse(localStorage.getItem('realmforge-heraldry-presets-v3')||'[]');}catch(_){this.savedPresets=[];}}
 mount(){this.root=el('div','hs-studio');this.root.tabIndex=0;this.root.addEventListener('keydown',e=>this.onKeyDown(e));this.render();return this.root;}
 asset(kind,name){if(name==='none')return null;const path=url(kind,name);let entry=this.images.get(path);
 if(!entry){const image=new Image();entry={img:image,ready:false};this.images.set(path,entry);
 image.onload=()=>{entry.ready=true;this.tints.clear();this.paint();};image.onerror=()=>{entry.failed=true;this.paint();};image.src=path;}
 return entry.ready?entry.img:null;}
 tinted(kind,name,color,metal=true,finish='natural',sheen=25){
 if(kind==='stamps'&&name.startsWith('atelier_')){
  const k='original/'+name;if(this.tints.has(k))return this.tints.get(k);
  const image=this.asset(kind,name);if(!image)return null;
  const raw=document.createElement('canvas');raw.width=image.naturalWidth||image.width;raw.height=image.naturalHeight||image.height;
  raw.getContext('2d').drawImage(image,0,0);this.tints.set(k,raw);return raw;
 }
 const k=kind+'/'+name+'/'+color+'/'+metal+'/'+finish+'/'+sheen; if(this.tints.has(k))return this.tints.get(k);
 const img=this.asset(kind,name);if(!img)return null;
 const c=document.createElement('canvas');c.width=img.naturalWidth||img.width;c.height=img.naturalHeight||img.height;
 const x=c.getContext('2d');x.drawImage(img,0,0);const data=x.getImageData(0,0,c.width,c.height);const a=data.data;
 for(let i=0;i<a.length;i+=4){if(a[i+3]===0)continue;const lum=(a[i]*.3+a[i+1]*.6+a[i+2]*.1)/255;
 const srcR=a[i],srcG=a[i+1],srcB=a[i+2];
 const factor=(metal?.29:.60)+(metal?1.25:.70)*lum;
 const mean=(srcR+srcG+srcB)/3, sparkle=Math.max(0,lum*255-185)*.18;
 a[i]=Math.max(0,Math.min(255,((color>>16)&255)*factor+(metal?.20:0)*(srcR-mean)+sparkle));
 a[i+1]=Math.max(0,Math.min(255,((color>>8)&255)*factor+(metal?.20:0)*(srcG-mean)+sparkle));
 a[i+2]=Math.max(0,Math.min(255,(color&255)*factor+(metal?.20:0)*(srcB-mean)+sparkle));}
 if(finish!=='natural'||sheen!==25||kind==='fabric'){for(let i=0;i<a.length;i+=4){if(a[i+3]===0)continue;const px=(i/4)%c.width,py=Math.floor((i/4)/c.width);
 const wave=.5+.5*Math.sin((px+py*.15)*.2);const noise=((px*31+py*17+px*py*3)%255)/255;
 const f=finish==='metallic'?( .76+.48*wave)*(1+.22*sheen/100):finish==='wooden'?.85+.19*Math.sin(px*.08+py*.024):
 finish==='linen'?.91+.12*noise:finish==='embroidered'?.94+.13*wave:finish==='worn'?.70+.23*noise:
 finish==='scratched'?((px+py*4)%37<2?1.18:.88):finish==='tattered'?.74+.23*wave:
 finish==='scorched'?.54+.17*wave:finish==='patched'?((Math.floor(px/30)+Math.floor(py/35))%3===0?.75:.96):.92+.12*wave;
 const spec=kind==='fabric'?Math.max(0,Math.sin(px*.027+py*.011+Math.sin(py*.013)*.8)):0;
 const broad=kind==='fabric'?(.5+.5*Math.sin(px*.019+py*.006)):0;
 const s=kind==='fabric'?sheen/100:0;
 const shine=kind==='fabric'?(1-s*.12+s*(.16*broad+.60*spec*spec*spec)):1;
 for(let j=0;j<3;j++)a[i+j]=Math.min(255,Math.max(0,a[i+j]*f*shine));}}
 x.putImageData(data,0,0);this.tints.set(k,c);return c;}
 beginEyedropper(change){
  this.eyePick=null;
  if(typeof window.EyeDropper==='function' && window.isSecureContext){
   try{const picker=new window.EyeDropper();picker.open().then(result=>{
    if(result?.sRGBHex){change(parseColor(result.sRGBHex),true);this.notice='Color sampled from screen: '+result.sRGBHex;this.paintNotice();}
   }).catch(error=>{if(error?.name!=='AbortError'){this.notice='Screen sampling unavailable; click a color on the banner instead.';this.eyePick={change};this.paintNotice();}});
   this.notice='Select any color on the screen. Press Esc to cancel.';this.paintNotice();return;
   }catch(_){/* Embedded browser does not allow the screen picker. */}
  }
  this.eyePick={change};this.notice='Screen-wide eyedropper is unavailable here. Click a color on the banner canvas; Esc cancels.';this.paintNotice();
  if(this.canvas)this.canvas.style.cursor='crosshair';
 }
 setRecolorBoundsFromLayer(index){
   const l=this.selectedLayer();if(!l)return;
   const a=l.angle*Math.PI/180,c=Math.abs(Math.cos(a)),si=Math.abs(Math.sin(a));
   const halfX=(c*l.width+si*l.height)/2,halfY=(si*l.width+c*l.height)/2;
   this.mutate(recipe=>{
     const r=recipe.recolors[index];r.x0=n(l.x-halfX,-500,1499);r.x1=n(l.x+halfX,r.x0+1,1500);
     r.y0=n(l.y-halfY,-500,1499);r.y1=n(l.y+halfY,r.y0+1,1500);
   });
 }
 copySelected(){const l=this.selectedLayer();if(!l)return false;this.layerClipboard=clone(l);studioClipboard=clone(l);this.notice='Copied '+pretty(l.asset)+' layer. Ctrl+V pastes it.';this.paintNotice();return true;}
 pasteSelected(){const original=this.layerClipboard||studioClipboard;
  if(!original){this.notice='Select and copy a layer first.';this.paintNotice();return false;}
  if(this.recipe.layers.length>=MAX_LAYERS){this.notice='The 24-layer limit has been reached.';this.paintNotice();return false;}
  const l=clone(original);l.x=n(l.x+45,-500,1500);l.y=n(l.y+45,-500,1500);
  this.mutate(r=>r.layers.push(l));this.setSingleSelection(this.recipe.layers.length-1);this.notice='Pasted '+pretty(l.asset)+' as an editable layer.';this.render();return true;
 }
 onKeyDown(e){if(this.overlay||e.defaultPrevented||e.altKey)return;
  const target=e.target;
  if(target?.closest?.('input, textarea, select, [contenteditable="true"]')||target?.isContentEditable)return;
  const mod=e.ctrlKey||e.metaKey,key=String(e.key).toLowerCase();
  if(mod&&key==='z'){e.preventDefault();if(e.shiftKey)this.redo();else this.undo();return;}
  if(mod&&key==='y'){e.preventDefault();this.redo();return;}
  if(mod&&key==='c'&&this.selectedLayer()){e.preventDefault();this.copySelected();return;}
  if(mod&&key==='v'){e.preventDefault();this.pasteSelected();return;}
  if(mod&&key==='a'){e.preventDefault();this.selectedIndices=new Set(this.recipe.layers.map((_,i)=>i));this.selected=this.recipe.layers.length-1;this.render();return;}
  if(!mod&&!e.shiftKey&&(key==='delete'||key==='backspace')&&this.selectedIndices.size){e.preventDefault();if(!e.repeat)this.remove();return;}
  if(key==='escape'&&(this.eyePick||this.recolorMode)){this.eyePick=null;this.recolorMode=null;this.drag=null;this.notice='Color selection canceled.';this.render();}
 }
 updateCanvasTransform(){if(this.canvas){this.canvas.style.transform='translate('+this.panX+'px,'+this.panY+'px) scale('+(this.zoom/100)+')';}}
 zoomAt(delta){this.zoom=n(this.zoom+delta,45,280);this.updateCanvasTransform();const label=this.root.querySelector('.hs-zoom-value');if(label)label.textContent=this.zoom+'%';}
 cutout(name,wear){const k='cutout/'+name+'/'+wear;if(this.tints.has(k))return this.tints.get(k);
  const src=this.asset('damage',name);if(!src)return null;
  const c=document.createElement('canvas');c.width=src.naturalWidth||src.width;c.height=src.naturalHeight||src.height;
  const x=c.getContext('2d');x.drawImage(src,0,0);const pixels=x.getImageData(0,0,c.width,c.height);
  const threshold=Math.max(10,255-wear*2.5);
  for(let i=0;i<pixels.data.length;i+=4){pixels.data[i]=255;pixels.data[i+1]=255;pixels.data[i+2]=255;
   pixels.data[i+3]=pixels.data[i+3]>threshold?255:0;}
  x.putImageData(pixels,0,0);this.tints.set(k,c);return c;}
 changeTracked(apply,done){if(!this.editStart)this.editStart=clone(this.recipe);apply(this.recipe);if(done){this.saveHistory(this.editStart);this.editStart=null;this.render();}else{this.dirty=true;this.paint();}}
 saveHistory(old){if(JSON.stringify(old)===JSON.stringify(this.recipe))return;this.history.push(old);if(this.history.length>60)this.history.shift();this.future=[];this.dirty=true;}
 mutate(fn,rebuild=true){const old=clone(this.recipe);fn(this.recipe);this.saveHistory(old);if(rebuild)this.render();else this.paint();}
 undo(){if(!this.history.length)return;this.future.push(clone(this.recipe));this.recipe=this.history.pop();this.setSingleSelection(Math.min(this.selected,this.recipe.layers.length-1));this.dirty=true;this.render();}
 redo(){if(!this.future.length)return;this.history.push(clone(this.recipe));this.recipe=this.future.pop();this.setSingleSelection(Math.min(this.selected,this.recipe.layers.length-1));this.dirty=true;this.render();}
 addLayer(kind,asset){if(this.recipe.layers.length>=MAX_LAYERS){this.notice='Maximum of 24 editable artwork layers.';this.render();return;}
 const before=clone(this.recipe); const initial=kind===0?BANNER_STICKER_INITIAL_PLACEMENTS[asset]:null;
 this.recipe.layers.push({kind,asset,
  x:initial?initial[0]:500,y:initial?initial[1]:480,
  width:initial?initial[2]:(kind===0?(ACCESSORIES.includes(asset)?390:640):1000),
  height:initial?initial[3]:(kind===0?(ACCESSORIES.includes(asset)?350:570):kind===2?170:1000),
  angle:initial?initial[4]:0,color:0xF0D085,visible:true,flipX:false,finish:'embroidered',opacity:100});
 this.saveHistory(before);this.setSingleSelection(this.recipe.layers.length-1);this.render();}
 // Multi-selection belongs to the editor, not the saved recipe or server.
 setSingleSelection(i){this.selected=Number.isInteger(i)&&i>=0&&i<this.recipe.layers.length?i:-1;
  this.selectedIndices=new Set(this.selected>=0?[this.selected]:[]);}
 toggleSelection(i){if(this.selectedIndices.has(i))this.selectedIndices.delete(i);
  else this.selectedIndices.add(i);
  this.selected=this.selectedIndices.has(i)?i:(Array.from(this.selectedIndices).at(-1)??-1);}
 reconcileSelection(){this.selectedIndices=new Set([...this.selectedIndices].filter(i=>i>=0&&i<this.recipe.layers.length));
  if(this.selectedIndices.size&&!this.selectedIndices.has(this.selected))this.selected=Array.from(this.selectedIndices).at(-1);
  if(!this.selectedIndices.size)this.selected=-1;}
 isCatalogShelf(){return ['stamps','accessories','fields','trims'].includes(this.shelf);}
 selectedLayer(){return this.recipe.layers[this.selected]||null;}
 layerChange(fn,refresh=true){if(this.selectedLayer())this.mutate(r=>fn(r.layers[this.selected]),refresh);}
 upDown(delta){const i=this.selected,j=i+delta;if(i<0||j<0||j>=this.recipe.layers.length)return;
 if(this.selectedIndices.size>1){this.notice='Reorder one layer at a time. Ctrl+click to narrow your selection.';this.paintNotice();return;}
 this.mutate(r=>{const a=r.layers.splice(i,1)[0];r.layers.splice(j,0,a);});this.setSingleSelection(j);this.render();}
 duplicate(){const indices=[...this.selectedIndices].sort((a,b)=>a-b);
  if(!indices.length)return;
  if(this.recipe.layers.length+indices.length>MAX_LAYERS){this.notice='Not enough room to duplicate all selected layers (24 maximum).';this.paintNotice();return;}
  const copies=indices.map(i=>({...clone(this.recipe.layers[i]),x:n(this.recipe.layers[i].x+50,-500,1500),y:n(this.recipe.layers[i].y+50,-500,1500)}));
  const first=this.recipe.layers.length;
  this.mutate(r=>r.layers.push(...copies));this.selectedIndices=new Set(copies.map((_,i)=>first+i));this.selected=first+copies.length-1;this.render();}
 remove(){const indices=[...this.selectedIndices].sort((a,b)=>b-a);if(!indices.length)return;
  const next=Math.min(...indices);
  this.mutate(r=>indices.forEach(i=>r.layers.splice(i,1)));
  this.setSingleSelection(Math.min(next,this.recipe.layers.length-1));this.render();}
 persistPresets(){try{localStorage.setItem('realmforge-heraldry-presets-v3',JSON.stringify(this.savedPresets));return true;}catch(_){this.notice='Browser storage unavailable. Export the design JSON to keep it.';this.paintNotice();return false;}}
 savePreset(){const input=el('input','hs-import-box');input.type='text';input.maxLength=32;input.placeholder='Name this royal design';
 const save=button('Save local preset',()=>{const name=input.value.trim().slice(0,32);if(!name)return;
 this.savedPresets=this.savedPresets.filter(p=>p.name!==name);this.savedPresets.unshift({name,recipe:clone(this.recipe)});this.savedPresets=this.savedPresets.slice(0,12);
 this.persistPresets();this.overlay.remove();this.overlay=null;this.render();},'gold');
 this.showDialog('Save local design',input,'Saved in this embedded browser only. Export JSON for a portable backup.',save);}
 export(){const json=JSON.stringify({format:'realmforge-heraldry-v3',recipe:this.recipe},null,2);
 const area=el('textarea','hs-import-box');area.value=json;this.showDialog('Export design',area,'Copy the JSON to share or archive your design.');}
 import(){const area=el('textarea','hs-import-box');area.placeholder='Paste a Realmforge Heraldry JSON preset here.';
 const apply=button('Import design',()=>{try{const data=JSON.parse(area.value);const imported=data.recipe||data;
 if(!imported||!SHAPES.includes(imported.shape)||!Array.isArray(imported.layers)||imported.layers.length>MAX_LAYERS)throw Error('Invalid design');
 if(imported.layers.some(l=>!Number.isInteger(l.kind)||!(l.kind===0?STAMPS:l.kind===1?SHAPES2:l.kind===2?STRIPS:[]).includes(l.asset)))throw Error('Unknown asset');
 const old=clone(this.recipe);this.recipe=sanitize(imported);this.saveHistory(old);this.setSingleSelection(this.recipe.layers.length-1);this.overlay.remove();this.render();
 }catch(e){this.noteEl.textContent='Import failed: '+e.message;}},'gold');this.showDialog('Import design',area,'Importing only changes your local draft; Apply is required to change your kingdom.',apply);}
 showDialog(title,area,caption,control){if(this.overlay)this.overlay.remove();const shade=el('div','hs-dialog-shade'),box=el('div','hs-dialog');
 box.setAttribute('role','dialog');box.setAttribute('aria-modal','true');append(box,el('h3','',title),el('p','',caption),area);
 if(control)box.append(control);box.append(button('Close',()=>{shade.remove();this.overlay=null;},'secondary'));
 shade.onclick=e=>{if(e.target===shade){shade.remove();this.overlay=null;}};shade.append(box);document.body.append(shade);this.overlay=shade;area.focus();area.select?.();}
 async apply(){if(!this.options.leader)return;
 if(this.recipe.layers.some(l=>l.kind===0&&!PREMIUM.has(l.asset)&&!ACCESSORIES.includes(l.asset))){this.notice='Replace legacy silhouette layers with approved premium artwork before applying.';this.paintNotice();return;}const b=this.applyButton;b.disabled=true;this.notice='Saving heraldry to your kingdom…';this.paintNotice();
 try{const canonical=await this.options.save(this.recipe);if(canonical)this.recipe=sanitize(canonical);this.dirty=false;this.notice='Applied! Your kingdom now uses this layered standard.';this.history=[];this.future=[];}
 catch(e){this.notice='Could not save: '+e.message;}finally{b.disabled=false;this.paintNotice();}}
 render(){this.reconcileSelection();const root=this.root;const hadFocus=root.contains(document.activeElement);root.replaceChildren();
 const header=el('div','hs-toolbar');const brand=el('div','hs-studio-name');append(brand,el('span','hs-kicker','ROYAL WORKSHOP  /  HERALDRY'),el('h2','',this.options.kingdom));
 const tools=el('div','hs-tools');append(tools,button('↶ Undo',()=>this.undo()),button('↷ Redo',()=>this.redo()),button('Copy',()=>this.copySelected()),button('Paste',()=>this.pasteSelected()),button('New',()=>this.mutate(r=>Object.assign(r,newRecipe()))),button('Import',()=>this.import()),button('Export',()=>this.export()));
 this.applyButton=button(this.options.leader?'◆ Apply to Kingdom':'View-only • Leader required',()=>this.apply(),'hs-primary');this.applyButton.disabled=!this.options.leader;
 append(tools,this.applyButton);append(header,brand,tools);root.append(header);
 const body=el('div','hs-columns');const left=el('aside','hs-left'),mid=el('section','hs-main'),right=el('aside','hs-right');
 this.galleryHost=el('section','hs-gallery-panel');this.galleryHost.hidden=!this.isCatalogShelf();
 this.renderShelf(left);this.renderCanvas(mid);this.renderProperties(right);
 append(body,left,mid,right,this.galleryHost);root.append(body);
 const foot=el('div','hs-foot');this.noteEl=el('span','hs-note',this.notice);append(foot,this.noteEl,el('span','hs-foot-status',this.recipe.layers.length+'/'+MAX_LAYERS+' layers · '+this.selectedIndices.size+' selected · 256×384 native · '+(this.dirty?'Unsaved changes':'Ready')));root.append(foot);
 this.paint();if(hadFocus&&!this.overlay)root.focus({preventScroll:true});}
 paintNotice(){if(this.noteEl)this.noteEl.textContent=this.notice;}
 renderShelf(left){const head=el('div','hs-shelf-heading');append(head,el('span','hs-kicker','LIBRARY'),el('strong','',pretty(this.shelf)));left.append(head);
 const nav=el('div','hs-category-list');[['base','Banner & fabrics'],['materials','Surface & wear'],['colors','Color replacer'],['stamps','Sigils & creatures'],['accessories','Stickers & accessories'],['fields','Shapes & fields'],['trims','Trim & dividers'],['hardware','Hardware & toppers'],['presets','Royal presets']].forEach(([id,name])=>{
 const b=button(name,()=>{this.shelf=id;this.render();},id===this.shelf?'hs-selected':'');nav.append(b);});left.append(nav);
 const shelf=el('div','hs-shelf-body');left.append(shelf);
 if(this.isCatalogShelf())shelf.append(el('p','hs-hint','The artwork catalogue now spans the wide panel below the banner. Use Ctrl+click on layers to select several.'));
 if(this.shelf==='base'){
  const base=part('Banner foundations','Choose the cloth silhouette and its embroidered finish.');
  base.append(choices('Banner shape',SHAPES,this.recipe.shape,v=>this.mutate(r=>r.shape=v)),choices('Fabric material',FABRICS,this.recipe.fabric,v=>this.mutate(r=>r.fabric=v)),
    choices('Trim embroidery',TRIMS,this.recipe.trim,v=>this.mutate(r=>r.trim=v)),colorControl('Fabric color',this.recipe.fieldColor,(v,done)=>{this.changeTracked(r=>r.fieldColor=v,done);}),
    colorControl('Trim color',this.recipe.trimColor,(v,done)=>{this.changeTracked(r=>r.trimColor=v,done);}));shelf.append(base);
 } else if(this.shelf==='materials'){
  const m=this.recipe.material;const q=part('Surface material laboratory','Responsive matte-to-satin sheen, separately adjustable dirt, snow and rain-darkening, plus fully transparent holes. The image is regenerated only when the recipe changes.');
  q.append(choices('Material treatment',FINISHES,m.finish,v=>this.mutate(r=>r.material.finish=v)),
    choices('Tear and cutout mask',DAMAGES,m.damage,v=>this.mutate(r=>r.material.damage=v)),
    slider('Fabric opacity %',m.opacity,10,100,5,(v,done)=>this.changeTracked(r=>r.material.opacity=v,done)),
    slider('Wear / hole intensity %',m.wear,0,100,5,(v,done)=>this.changeTracked(r=>r.material.wear=v,done)),
    slider('Baked sheen %',m.sheen,0,100,5,(v,done)=>this.changeTracked(r=>r.material.sheen=v,done)),
    slider('Dirt / mud %',m.dirt,0,100,5,(v,done)=>this.changeTracked(r=>r.material.dirt=v,done)),
    slider('Snow / frost %',m.snow,0,100,5,(v,done)=>this.changeTracked(r=>r.material.snow=v,done)),
    slider('Wet / rain saturation %',m.wet,0,100,5,(v,done)=>this.changeTracked(r=>r.material.wet=v,done)));
  q.append(el('p','hs-review','Dirt settles along the lower edges, snow collects on upper folds, and rain darkens cloth with streaked highlights. Holes remain fully transparent; sheen is baked (not PBR).'));shelf.append(q);
 } else if(this.shelf==='colors'){
  const p=part('Color replacer','Pick a color directly from the finished banner, including colored sigils, cloth, metal and finials. Replace just that color while retaining engraved light and shadow.');
  const group=this.recipe.recolors;
  p.append(button('＋ Add color replacement',()=>{
    if(this.recipe.recolors.length>=8){this.notice='Maximum 8 saved color replacements.';this.paintNotice();return;}
    this.recolorIndex=this.recipe.recolors.length;
    this.mutate(r=>r.recolors.push({sourceColor:0xFFFFFF,targetColor:0xC84146,tolerance:30,softness:32,preserve:100,
       region:'all',x0:0,y0:0,x1:1000,y1:1000,regionFeather:0}));
  },'hs-primary'));
  if(group.length){
    const tabs=el('div','hs-recolor-rules');
    group.forEach((r,i)=>tabs.append(button('Rule '+(i+1),()=>{this.recolorIndex=i;this.render();},
      'hs-stamp-chip'+(i===this.recolorIndex?' selected':''))));p.append(tabs);
    this.recolorIndex=Math.min(this.recolorIndex,group.length-1);
    const i=this.recolorIndex,r=group[i];
    p.append(button(this.recolorMode==='sample'?'Click artwork to sample…':'✣ Pick SOURCE on banner',()=>{
      this.recolorMode='sample';this.notice='Click any visible pixel on the banner or sigil. Escape cancels.';this.paintNotice();
      this.canvas.style.cursor='crosshair';
    },'hs-fit'),
      colorControl('Source color',r.sourceColor,(v,done)=>this.changeTracked(a=>a.recolors[i].sourceColor=v,done)),
      colorControl('Replace with',r.targetColor,(v,done)=>this.changeTracked(a=>a.recolors[i].targetColor=v,done)),
      slider('Color match tolerance',r.tolerance,0,255,1,(v,done)=>this.changeTracked(a=>a.recolors[i].tolerance=v,done)),
      slider('Color selection feathering',r.softness,0,255,1,(v,done)=>this.changeTracked(a=>a.recolors[i].softness=v,done)),
      slider('Preserve original shading %',r.preserve,0,100,5,(v,done)=>this.changeTracked(a=>a.recolors[i].preserve=v,done)),
      choices('Limit to region',['all','rectangle','ellipse'],r.region,v=>this.mutate(a=>a.recolors[i].region=v)));
    if(r.region!=='all'){
      p.append(button(this.recolorMode==='region'?'Drag new region on banner…':'▱ Draw region on banner',()=>{
        this.recolorMode='region';this.notice='Drag across the banner to define the '+r.region+' mask.';this.paintNotice();
      },'hs-fit'),
      slider('Region boundary feather (px)',r.regionFeather,0,80,1,
        (v,done)=>this.changeTracked(a=>a.recolors[i].regionFeather=v,done)));
      p.append(button('Use selected layer bounds',()=>this.setRecolorBoundsFromLayer(i)));
    }
    p.append(button('Remove this replacement',()=>{
      this.mutate(a=>a.recolors.splice(i,1));this.recolorIndex=Math.max(0,i-1);
    },'secondary'));
  }else p.append(el('p','hs-hint','Add a rule, sample the source color, set the replacement, then optionally draw a rectangle or ellipse over only the area to change.'));
  p.append(el('p','hs-review','Softness blends colors close to your sample; region edge feathering independently softens the spatial mask. Rules are applied to the final banner and saved into the game recipe.'));
  shelf.append(p);
 } else if(this.shelf==='stamps'){
  const p=part('Premium fantasy heraldry',PREMIUM.size+' completely new, individually curated fantasy faction sigils. Full-color originals stay full-color.');
  const search=el('input','hs-stamp-search');search.type='search';search.placeholder='Search crests, creatures and sigils…';search.value=this.stampQuery;search.setAttribute('aria-label','Find heraldic stamp');
  const groups=el('div','hs-stamp-categories');
  ['All',...Object.keys(PREMIUM_CATEGORIES)].forEach(category=>{const b=button(category,()=>{this.stampCategory=category;this.render();},'hs-stamp-chip'+(this.stampCategory===category?' selected':''));groups.append(b);});
  const grid=el('div','hs-asset-grid hs-premium-grid'),paging=el('div','hs-gallery-paging');
  const show=()=>{grid.replaceChildren();paging.replaceChildren();const set=this.stampCategory==='All'?PREMIUM_CATEGORIES:null;
    const available=STAMPS.filter(name=>PREMIUM.has(name)&&sigilInCategory(name,this.stampCategory)&&name.replaceAll('_',' ').includes(this.stampQuery.toLowerCase().trim()));
    for(const name of available.slice(0,this.premiumLimit)){const b=button('',()=>this.addLayer(0,name),'hs-asset');const img=el('img');img.src=url('stamps',name);img.alt='';img.loading='lazy';append(b,img,el('span','',pretty(name)));grid.append(b);}
    if(!available.length)grid.append(el('p','hs-hint','No approved sigils match that search.'));
    paging.append(el('span','hs-asset-count',Math.min(available.length,this.premiumLimit)+' / '+available.length+' sigils shown'));
    if(this.premiumLimit<available.length)paging.append(button('Show more sigils',()=>{this.premiumLimit+=48;show();}));};
  search.oninput=()=>{this.stampQuery=search.value;this.premiumLimit=48;show();};show();
  p.append(search,groups,grid,paging);p.append(el('p','hs-review','Batches 1–2: 20 approved original faction sigils. New batches can be added without changing historical save indexes.'));
  this.galleryHost.append(p);
 }else if(this.shelf==='accessories'){
  const p=part('Accessory stickers',ACCESSORIES.length+' independently editable ornaments, with improved petals, wings and metalwork.');
  const search=el('input','hs-stamp-search');search.type='search';search.placeholder='Search accessories…';search.value=this.accessoryQuery;search.setAttribute('aria-label','Find accessory');
  const groups=el('div','hs-stamp-categories');['All',...Object.keys(ACCESSORY_CATEGORIES)].forEach(category=>groups.append(button(category,()=>{this.accessoryCategory=category;this.render();},'hs-stamp-chip'+(this.accessoryCategory===category?' selected':''))));
  const grid=el('div','hs-asset-grid'),paging=el('div','hs-gallery-paging');const show=()=>{grid.replaceChildren();paging.replaceChildren();const found=ACCESSORIES.filter(name=>
    accessoryInCategory(name,this.accessoryCategory)&&name.replaceAll('_',' ').includes(this.accessoryQuery.trim().toLowerCase()));
    for(const name of found.slice(0,this.accessoryLimit)){const b=button('',()=>this.addLayer(0,name),'hs-asset');const img=el('img');img.src=url('stamps',name);img.alt='';img.loading='lazy';append(b,img,el('span','',pretty(name.replace('accent_',''))));grid.append(b);}
    if(!found.length)grid.append(el('p','hs-hint','No matching accessories.'));
    paging.append(el('span','hs-asset-count',Math.min(found.length,this.accessoryLimit)+' / '+found.length+' accessories shown'));
    if(this.accessoryLimit<found.length)paging.append(button('Show more stickers',()=>{this.accessoryLimit+=48;show();}));};
  search.oninput=()=>{this.accessoryQuery=search.value;this.accessoryLimit=48;show();};show();p.append(search,groups,grid,paging);this.galleryHost.append(p);
 }else if(this.shelf==='fields'){
  const p=part('Geometric constructions','Vector shapes stay sharp at every scale. Add as many overlapping layers as you need.');const grid=el('div','hs-field-grid');
  SHAPES2.forEach(shape=>grid.append(button(pretty(shape),()=>this.addLayer(1,shape),'hs-shape-tile')));p.append(grid);this.galleryHost.append(p);
 }else if(this.shelf==='trims'){
  const q=part('Ornamental borders','Select a whole-banner trim or add independently editable metallic/embroidered trim strips.');
  q.append(choices('Trim style',TRIMS,this.recipe.trim,v=>this.mutate(r=>r.trim=v)),
    colorControl('Trim finish',this.recipe.trimColor,(v,done)=>this.changeTracked(r=>r.trimColor=v,done)));
  const grid=el('div','hs-asset-grid');for(const t of STRIPS){const b=button('',()=>this.addLayer(2,t),'hs-asset');const img=el('img');img.src=url('trim_strips',t);img.alt='';append(b,img,el('span','',pretty(t)));grid.append(b);}
  q.append(grid);this.galleryHost.append(q);
 }else if(this.shelf==='hardware'){
  const h=this.recipe.hardware;const p=part('Standard hardware','The pole and finial occupy their own top-edge zone, outside the cloth clipping mask.');
  p.append(choices('Pole / rod',POLES,h.pole,v=>this.mutate(r=>r.hardware.pole=v)),choices('Decorative finial',FINIALS,h.finial,v=>this.mutate(r=>r.hardware.finial=v)),
    choices('Hanging fittings',HANGERS,h.hanger,v=>this.mutate(r=>r.hardware.hanger=v)),
    colorControl('Rod / pole color',h.poleColor,(v,done)=>{this.changeTracked(r=>r.hardware.poleColor=v,done);}),
    colorControl('Metal braces / fittings',h.metalColor??h.poleColor,(v,done)=>this.changeTracked(r=>r.hardware.metalColor=v,done)),
    colorControl('Hanging fittings',h.hangerColor??h.poleColor,(v,done)=>this.changeTracked(r=>r.hardware.hangerColor=v,done)),
    colorControl('Finial finish',h.finialColor,(v,done)=>{this.changeTracked(r=>r.hardware.finialColor=v,done);}),
     slider('Pole length %',h.poleWidth,65,115,1,(v,done)=>this.changeTracked(r=>r.hardware.poleWidth=v,done)),
     slider('Pole thickness %',h.poleThickness,50,160,5,(v,done)=>this.changeTracked(r=>r.hardware.poleThickness=v,done)),
     slider('Pole left / right (px)',h.poleOffsetX,-20,20,1,(v,done)=>this.changeTracked(r=>r.hardware.poleOffsetX=v,done)),
     slider('Pole up / down (px)',h.poleOffsetY,-20,20,1,(v,done)=>this.changeTracked(r=>r.hardware.poleOffsetY=v,done)),
     button('Reset pole size / position',()=>this.mutate(r=>Object.assign(r.hardware,
       {poleWidth:100,poleThickness:100,poleOffsetX:0,poleOffsetY:0}))),
     slider('Finial scale %',h.scale,60,160,5,(v,done)=>{this.changeTracked(r=>r.hardware.scale=v,done);}),
    choices('Finial anchor point',PLACEMENTS,h.placement,v=>this.mutate(r=>r.hardware.placement=v)),
    slider('Finial horizontal offset',h.offsetX,-70,70,5,(v,done)=>this.changeTracked(r=>r.hardware.offsetX=v,done)),
    slider('Finial vertical offset',h.offsetY,-70,70,5,(v,done)=>this.changeTracked(r=>r.hardware.offsetY=v,done)));shelf.append(p);
 }else{
  const p=part('Royal starter designs','Selecting a preset replaces the current draft. Undo restores your previous arrangement.');p.append(button('Save current as local preset',()=>this.savePreset(),'hs-primary'));presets.forEach(pr=>{
   const b=button(pr.name,()=>{const next=preset(pr);this.mutate(r=>Object.assign(r,next));this.setSingleSelection(0);this.render();},'hs-preset-row');p.append(b);});if(this.savedPresets.length){p.append(el('h3','', 'My saved designs'));this.savedPresets.forEach(item=>{
   const row=el('div','hs-action-row');append(row,button(item.name,()=>{this.mutate(r=>Object.assign(r,clone(item.recipe)));this.setSingleSelection(this.recipe.layers.length-1);this.render();}),button('×',()=>{this.savedPresets=this.savedPresets.filter(p=>p.name!==item.name);this.persistPresets();this.render();}));p.append(row);});}shelf.append(p);
 }}
 renderCanvas(mid){const top=el('div','hs-canvas-top');append(top,el('div','', 'LIVE COMPOSITION'),el('div','hs-preview-meta','256 × 384 • live high-resolution layer preview'));
 mid.append(top);const scene=el('div','hs-scene');this.scene=scene;this.canvas=el('canvas','hs-canvas');this.canvas.width=SW;this.canvas.height=SH;
 this.canvas.tabIndex=0;this.canvas.style.width='520px';this.canvas.style.height='auto';this.canvas.style.transformOrigin='center center';this.updateCanvasTransform();scene.append(this.canvas);mid.append(scene);
 const controls=el('div','hs-canvas-controls');append(controls,button('−',()=>this.zoomAt(-15)),el('span','hs-zoom-value',this.zoom+'%'),button('+',()=>this.zoomAt(15)),
 button(this.grid?'Grid on':'Grid off',()=>{this.grid=!this.grid;this.paint();}),button(this.snap?'Snap on':'Snap off',()=>{this.snap=!this.snap;this.render();}),button('Center design',()=>{this.layerChange(l=>{l.x=500;l.y=500;});}));mid.append(controls);
 const notes=el('div','hs-preview-notes');append(notes,el('div','', '✦  Real packaged embroidery assets'),el('div','', '✦  Ctrl+click layers to multi-select • drag to move together'),el('div','', '✦  Damage cuts real alpha holes • hardware is independent'));mid.append(notes);
 scene.addEventListener('wheel',e=>{e.preventDefault();this.zoomAt(e.deltaY<0?10:-10);},{passive:false});
 this.canvas.addEventListener('pointerdown',e=>this.pointerDown(e));this.canvas.addEventListener('pointermove',e=>this.pointerMove(e));this.canvas.addEventListener('pointerup',e=>this.pointerUp(e));this.canvas.addEventListener('pointercancel',e=>this.pointerUp(e));
 scene.addEventListener('pointerdown',e=>{if(e.target!==scene||e.button!==0)return;this.startPan(e);});
 scene.addEventListener('pointermove',e=>this.pointerMove(e));scene.addEventListener('pointerup',e=>this.pointerUp(e));}
 renderProperties(right){const stack=el('div','hs-properties');append(stack,el('span','hs-kicker','INSPECTOR'),el('h3','',this.selectedIndices.size>1?this.selectedIndices.size+' layers selected':this.selectedLayer()?pretty(this.selectedLayer().asset):'Select a layer'));
 if(this.selectedIndices.size>1)stack.append(el('p','hs-hint','Drag any selected layer to move the group. Transform sliders edit the primary layer only. Duplicate and Delete act on the whole selection.'));
 const l=this.selectedLayer();if(l){const p=part('Transform');
 p.append(colorControl('Emblem / shape color',l.color,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].color=v,done);}),
 slider('Horizontal %',l.x/10,-50,150,1,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].x=v*10,done);}),
 slider('Vertical %',l.y/10,-50,150,1,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].y=v*10,done);}),
 slider('Width %',l.width/10,1,220,1,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].width=v*10,done);}),
 slider('Height %',l.height/10,1,220,1,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].height=v*10,done);}),
 slider('Rotation °',l.angle,-180,180,5,(v,done)=>{this.changeTracked(r=>r.layers[this.selected].angle=v,done);}),
 choices('Layer material',FINISHES,l.finish,v=>this.layerChange(t=>t.finish=v)),
 slider('Layer opacity %',l.opacity,10,100,5,(v,done)=>this.changeTracked(r=>r.layers[this.selected].opacity=v,done)));
 if(l.kind===0){p.append(button('Fit full sigil inside fabric',()=>this.layerChange(t=>{
   t.x=500;t.y=470;t.width=700;t.height=640;
 }), 'hs-fit'));}
 const toggles=el('div','hs-action-row');append(toggles,button(l.visible?'◉ Visible':'○ Hidden',()=>this.layerChange(t=>t.visible=!t.visible)),button(l.flipX?'⇆ Flipped':'⇄ Mirror',()=>this.layerChange(t=>t.flipX=!t.flipX)));
 p.append(toggles);const align=el('div','hs-action-row');append(align,button('Left',()=>this.layerChange(t=>t.x=250)),button('Center',()=>this.layerChange(t=>t.x=500)),button('Right',()=>this.layerChange(t=>t.x=750)),button('Top',()=>this.layerChange(t=>t.y=250)),button('Middle',()=>this.layerChange(t=>t.y=500)));p.append(align);stack.append(p);
 }else stack.append(el('p','hs-hint','Select a stamp or geometric shape to edit its position, color, scale, orientation and visibility.'));
 const panel=part('Artwork layers','Ctrl+click names to select multiple layers. Front-most is at the top.');
 const actions=el('div','hs-action-row');append(actions,button('↑',()=>this.upDown(1)),button('↓',()=>this.upDown(-1)),button('Duplicate',()=>this.duplicate()),button('Delete',()=>this.remove()));panel.append(actions);
 const list=el('div','hs-layer-stack');this.recipe.layers.map((layer,i)=>({layer,i})).reverse().forEach(({layer,i})=>{
 const b=button('',e=>{if(e.ctrlKey||e.metaKey)this.toggleSelection(i);else this.setSingleSelection(i);this.render();},
  'hs-layer '+(this.selectedIndices.has(i)?'hs-active ':'')+(i===this.selected?'hs-primary-layer':''));
 b.setAttribute('aria-pressed',this.selectedIndices.has(i)?'true':'false');
 append(b,el('span','hs-eye',layer.visible?'◉':'○'),el('span','',pretty(layer.asset)),el('small','',layer.kind===0?(ACCESSORIES.includes(layer.asset)?'ACCESSORY':'SIGIL'):layer.kind===2?'TRIM':'SHAPE'));
 if(layer.kind===0&&!PREMIUM.has(layer.asset)&&!ACCESSORIES.includes(layer.asset))b.title='Legacy asset — awaiting premium artwork';list.append(b);
 });panel.append(list);stack.append(panel);
 if(this.recipe.layers.some(l=>l.kind===0&&!PREMIUM.has(l.asset)&&!ACCESSORIES.includes(l.asset)))stack.append(el('p','hs-review','⚠ This saved design contains earlier artwork that has not yet passed the quality review. It is preserved for compatibility.'));
 right.append(stack);}
 pointerPos(e){const rect=this.canvas.getBoundingClientRect();return {x:(e.clientX-rect.left)*SW/rect.width,y:(e.clientY-rect.top)*SH/rect.height};}
 updateRecolorRect(index,a,b){
  const normX=x=>n((x-BX)*1000/W,-500,1500);
  const normY=y=>n((y-BY)*1000/H,-500,1500);
  const r=this.recipe.recolors[index];if(!r)return;
  r.x0=Math.min(1499,Math.min(normX(a.x),normX(b.x)));r.x1=Math.max(r.x0+1,Math.max(normX(a.x),normX(b.x)));
  r.y0=Math.min(1499,Math.min(normY(a.y),normY(b.y)));r.y1=Math.max(r.y0+1,Math.max(normY(a.y),normY(b.y)));
  r.x1=Math.min(1500,r.x1);r.y1=Math.min(1500,r.y1);
 }

 startPan(e){this.drag={kind:'pan',initialPanX:this.panX,initialPanY:this.panY,clientX:e.clientX,clientY:e.clientY};this.setSingleSelection(-1);this.paint();try{e.currentTarget.setPointerCapture(e.pointerId);}catch(_){}}
 pointerDown(e){if(e.button!==0)return;this.canvas.focus({preventScroll:true});const p=this.pointerPos(e);
  if(this.recolorMode==='sample'){
    const posX=Math.floor(p.x),posY=Math.floor(p.y);
    if(posX>=0&&posX<SW&&posY>=0&&posY<SH&&this.artworkPixels){
      const i=(posY*SW+posX)*4,bytes=this.artworkPixels.data;
      if(bytes[i+3]>=70){
        const color=(bytes[i]<<16)|(bytes[i+1]<<8)|bytes[i+2],index=this.recolorIndex;
        this.recolorMode=null;this.mutate(r=>r.recolors[index].sourceColor=color);
        this.notice='Sampled '+rgb(color)+' from the painted banner.';this.paintNotice();return;
      }
    }
    this.notice='That pixel is transparent. Click visible cloth, a sigil or hardware.';this.paintNotice();return;
  }
  if(this.recolorMode==='region'){
    const index=this.recolorIndex;
    if(this.recipe.recolors[index]){
      this.drag={kind:'recolor-region',initial:clone(this.recipe),start:p,index};
      this.canvas.setPointerCapture(e.pointerId);return;
    }
  }

  if(this.eyePick){const picker=this.eyePick;this.eyePick=null;try{const ctx=this.canvas.getContext('2d');const color=ctx.getImageData(Math.floor(p.x),Math.floor(p.y),1,1).data;
   if(color[3]){picker.change((color[0]<<16)|(color[1]<<8)|color[2],true);this.notice='Matched '+rgb((color[0]<<16)|(color[1]<<8)|color[2])+' from the banner.';}else this.notice='No color under the eyedropper.';
   this.paintNotice();}catch(_){this.notice='Could not sample that pixel.';this.paintNotice();}return;}

 const l=this.selectedLayer();if(l&&this.selectedIndices.size===1){const x=BX+(l.x-l.width/2)*W/1000,y=BY+(l.y-l.height/2)*H/1000;
 const rx=BX+(l.x+l.width/2)*W/1000,ry=BY+(l.y+l.height/2)*H/1000;
 if(Math.abs(p.x-rx)<17&&Math.abs(p.y-ry)<17){this.drag={kind:'size',initial:clone(this.recipe),start:p,layer:clone(l)};this.canvas.setPointerCapture(e.pointerId);return;}}
 for(let i=this.recipe.layers.length-1;i>=0;i--){const a=this.recipe.layers[i];if(!a.visible)continue;
 const cx=BX+a.x*W/1000,cy=BY+a.y*H/1000,w=a.width*W/1000,h=a.height*H/1000;
 const theta=a.angle*Math.PI/180,dx=p.x-cx,dy=p.y-cy;
 const lx=(dx*Math.cos(theta)+dy*Math.sin(theta)),ly=(-dx*Math.sin(theta)+dy*Math.cos(theta));
 if(Math.abs(lx)>w/2||Math.abs(ly)>h/2)continue;
 if(a.kind===0||a.kind===2){
   const src=this.tinted(a.kind===0?'stamps':'trim_strips',a.asset,a.color,true,a.finish,75);
   if(src){const xx=(a.flipX?-lx:lx)/w+.5,yy=ly/h+.5;
    const ix=Math.max(0,Math.min(src.width-1,Math.floor(xx*src.width))),iy=Math.max(0,Math.min(src.height-1,Math.floor(yy*src.height)));
    if(src.getContext('2d').getImageData(ix,iy,1,1).data[3]<20)continue;}
 }
 if(e.ctrlKey||e.metaKey){this.toggleSelection(i);this.render();return;}
 if(!this.selectedIndices.has(i))this.setSingleSelection(i);
 this.drag={kind:'move',initial:clone(this.recipe),start:p,indices:[...this.selectedIndices]};
 this.canvas.setPointerCapture(e.pointerId);this.paint();return;}
 if(e.ctrlKey||e.metaKey)return;
 this.startPan(e);}
 pointerMove(e){if(!this.drag)return;const d=this.drag;
 if(d.kind==='recolor-region'){
  const p=this.pointerPos(e);this.updateRecolorRect(d.index,d.start,p);this.dirty=true;this.paint();return;
 }
 if(d.kind==='pan'){this.panX=d.initialPanX+(e.clientX-d.clientX);this.panY=d.initialPanY+(e.clientY-d.clientY);this.updateCanvasTransform();return;}const p=this.pointerPos(e),l=this.selectedLayer();if(!l)return;
 const dx=p.x-d.start.x,dy=p.y-d.start.y;
 if(d.kind==='move'){
  let ux=dx/W*1000,uy=dy/H*1000;
  if(this.snap){ux=Math.round(ux/25)*25;uy=Math.round(uy/25)*25;}
  for(const i of d.indices){const original=d.initial.layers[i],layer=this.recipe.layers[i];
   if(!layer||!original)continue;
   layer.x=n(original.x+ux,-500,1500);layer.y=n(original.y+uy,-500,1500);
  }
 }else{l.width=n(d.layer.width+dx/W*2000,10,2200);l.height=n(d.layer.height+dy/H*2000,10,2200);}
 this.dirty=true;this.paint();}
 pointerUp(e){if(!this.drag)return;try{this.canvas.releasePointerCapture(e.pointerId);}catch(_){}
 if(this.drag.kind==='recolor-region'){
  this.updateRecolorRect(this.drag.index,this.drag.start,this.pointerPos(e));
  this.saveHistory(this.drag.initial);this.drag=null;this.recolorMode=null;
  this.render();return;
 }

 if(this.drag.kind==='pan'){this.drag=null;return;}this.saveHistory(this.drag.initial);this.drag=null;this.render();}
 paint(){if(this._paintRaf)return;this._paintRaf=requestAnimationFrame(()=>{this._paintRaf=0;this.paintNow();});}
paintNow(){if(!this.canvas)return;const ctx=this.canvas.getContext('2d');if(!ctx)return;ctx.clearRect(0,0,SW,SH);
 const bg=ctx.createLinearGradient(0,0,0,SH);bg.addColorStop(0,'#111c22');bg.addColorStop(1,'#1d292c');ctx.fillStyle=bg;ctx.fillRect(0,0,SW,SH);
 if(this.grid){ctx.strokeStyle='#b6b7aa13';ctx.lineWidth=1;for(let x=0;x<SW;x+=24){ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,SH);ctx.stroke();}for(let y=0;y<SH;y+=24){ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(SW,y);ctx.stroke();}}
 // Offscreen cloth buffer isolates real alpha holes from the ledger background.
 const clothCanvas=document.createElement('canvas');clothCanvas.width=W;clothCanvas.height=H;const art=clothCanvas.getContext('2d');
 art.save();shapePath(art,this.recipe.shape);art.clip();
 const fabric=this.tinted('fabric',this.recipe.fabric,this.recipe.fieldColor,false,this.recipe.material.finish,this.recipe.material.sheen);
 if(fabric)art.drawImage(fabric,0,0,W,H);else{art.fillStyle=rgb(this.recipe.fieldColor);art.fillRect(0,0,W,H);}
 for(const layer of this.recipe.layers){if(!layer.visible)continue;
 art.save();art.translate(layer.x*W/1000,layer.y*H/1000);art.rotate(layer.angle*Math.PI/180);art.scale(layer.flipX?-1:1,1);art.globalAlpha=layer.opacity/100;
 if(layer.kind===0||layer.kind===2){const stamp=this.tinted(layer.kind===0?'stamps':'trim_strips',layer.asset,layer.color,true,layer.finish,75);
 if(stamp){art.shadowBlur=3;art.shadowColor='#090e16aa';art.drawImage(stamp,-layer.width*W/2000,-layer.height*H/2000,layer.width*W/1000,layer.height*H/1000);}}
 else{art.scale(layer.width*W/1000,layer.height*H/1000);art.fillStyle=rgb(layer.color);drawingShape(art,layer.asset);}
 art.restore();}
 if(this.recipe.trim!=='none'){
  art.save();shapePath(art,this.recipe.shape);art.strokeStyle=rgb(this.recipe.trimColor);art.lineWidth=this.recipe.trim==='royal'?13:8;art.stroke();
  const trim=this.tinted('trim',this.recipe.trim,this.recipe.trimColor,true,'metallic',80);
  if(trim){art.globalAlpha=.85;art.drawImage(trim,0,0,W,H);}art.restore();}
 art.restore();
 if(this.recipe.material.damage!=='none'&&this.recipe.material.wear>0){
  if(this.recipe.material.damage==='burned'){
   const soot=this.asset('damage','burn_scorch');if(soot){art.save();art.globalCompositeOperation='source-atop';
    art.globalAlpha=this.recipe.material.wear/100;art.drawImage(soot,0,0,W,H);art.restore();}}
  const cut=this.cutout(this.recipe.material.damage,this.recipe.material.wear);
  if(cut){art.save();art.globalCompositeOperation='destination-out';art.drawImage(cut,0,0,W,H);art.restore();}}
 // A punched metal eyelet must reveal real transparency through the cloth,
 // not a painted black circle. Its center matches the three hanger mounts.
 // The native Minecraft compositor applies the identical geometry.
 if(['rings','bronze_grommets','silver_grommets','black_iron_grommets'].includes(this.recipe.hardware.hanger)){
  art.save();art.globalCompositeOperation='destination-out';art.fillStyle='#000';
  for(const x of [-2+(W+4)/6,W/2,-2+(W+4)*5/6]){
   art.beginPath();art.ellipse(x,13,4.4,5.0,0,0,Math.PI*2);art.fill();
  }
  art.restore();
 }
 // Baked weathering remains inside cloth alpha; does not paint over holes.
 const m=this.recipe.material;
 for(const [kind,amount] of [['dirt',m.dirt],['snow',m.snow],['wet',m.wet]]){
  if(amount>0){const pattern=this.asset('effects',kind);
    if(pattern){art.save();art.globalCompositeOperation=kind==='wet'?'multiply':'source-atop';
      art.globalAlpha=amount/100*(kind==='wet'?.72:.92);
      art.drawImage(pattern,0,0,W,H);art.restore();}
  }
 }
 const picture=document.createElement('canvas');picture.width=SW;picture.height=SH;
 const draw=picture.getContext('2d');
 draw.save();draw.shadowColor='#000c';draw.shadowBlur=23;draw.shadowOffsetY=12;
 draw.globalAlpha=this.recipe.material.opacity/100;draw.drawImage(clothCanvas,BX,BY);draw.restore();
 // Hardware overlays are independent of fabric shape, opacity and damage.
 const h=this.recipe.hardware;
 const poleX=h.poleOffsetX||0,poleY=h.poleOffsetY||0;
 const rodWidth=(W+128)*(h.poleWidth||100)/100;
 const rodHeight=70*(h.poleThickness||100)/100;
 const rodLeft=BX+W/2-rodWidth/2+poleX;
 const rodTop=BY-37+(70-rodHeight)/2+poleY;
 if(h.pole!=='none'){const rod=this.tinted('hardware/poles',h.pole,h.poleColor);
  if(rod)draw.drawImage(rod,rodLeft,rodTop,rodWidth,rodHeight);
  const braces=this.tinted('hardware/braces','caps',h.metalColor??h.poleColor);
  if(braces)draw.drawImage(braces,rodLeft,rodTop,rodWidth,rodHeight);}
 if(h.hanger!=='none'){const rings=this.tinted('hardware/hangers',h.hanger,h.hangerColor??h.poleColor);
  if(rings)draw.drawImage(rings,BX-2+poleX,BY-13+poleY,W+4,64);}
 if(h.finial!=='none'){const fin=this.tinted('hardware/finials',h.finial,h.finialColor);
  if(fin){const size=72*h.scale/100,top=BY-36-size/2+h.offsetY+poleY;
   const anchor=x=>draw.drawImage(fin,x-size/2+h.offsetX+poleX,top,size,size);
   if(h.placement==='center'||h.placement==='both_ends')anchor(BX+W/2);
   if(h.placement==='both_ends'||h.placement==='left_end')anchor(BX-46);
   if(h.placement==='both_ends'||h.placement==='right_end')anchor(BX+W+46);}}
 // The editor and Minecraft apply the SAME rule ordering to final art.
 if(this.recipe.recolors.length){const pixels=draw.getImageData(0,0,SW,SH);
   recolorPixels(pixels,SW,SH,this.recipe.recolors);draw.putImageData(pixels,0,0);}
 this.artworkPixels=draw.getImageData(0,0,SW,SH);
 ctx.drawImage(picture,0,0);
 if(this.shelf==='colors'&&this.recipe.recolors.length){
   const r=this.recipe.recolors[Math.min(this.recolorIndex,this.recipe.recolors.length-1)];
   if(r.region!=='all'){
     const left=BX+r.x0*W/1000,right=BX+r.x1*W/1000,top=BY+r.y0*H/1000,bottom=BY+r.y1*H/1000;
     ctx.save();ctx.lineWidth=2;ctx.strokeStyle='#e7d28d';ctx.setLineDash([7,5]);
     if(r.region==='ellipse'){ctx.beginPath();ctx.ellipse((left+right)/2,(top+bottom)/2,Math.max(1,(right-left)/2),Math.max(1,(bottom-top)/2),0,0,Math.PI*2);ctx.stroke();}
     else ctx.strokeRect(left,top,right-left,bottom-top);
     ctx.restore();
   }
 }
 for(const i of this.selectedIndices){const active=this.recipe.layers[i];if(!active)continue;
  const cx=BX+active.x*W/1000,cy=BY+active.y*H/1000;
  ctx.save();ctx.translate(cx,cy);ctx.rotate(active.angle*Math.PI/180);
  const w=active.width*W/1000,h=active.height*H/1000;
  ctx.strokeStyle=i===this.selected?'#d5edff':'#e4bd77';ctx.lineWidth=2;
  ctx.setLineDash([7,5]);ctx.strokeRect(-w/2,-h/2,w,h);ctx.setLineDash([]);
  if(i===this.selected&&this.selectedIndices.size===1){
   ctx.fillStyle='#d4f1ff';for(const [x,y] of [[-w/2,-h/2],[w/2,-h/2],[-w/2,h/2],[w/2,h/2]])ctx.fillRect(x-5,y-5,10,10);
  }
  ctx.restore();
 }
 }
}
let studioClipboard=null;let activeStudio=null;
window.RealmforgeHeraldryStudio={mount:options=>{
 if(activeStudio&&activeStudio.dirty&&activeStudio.options.kingdom===options.kingdom){activeStudio.options=options;return activeStudio.root;}
 activeStudio=new Studio(options);return activeStudio.mount();
},qualityApproved:[...PREMIUM],colorMath:{recolorRgb,replacementWeight,recolorPixels}};
})();
