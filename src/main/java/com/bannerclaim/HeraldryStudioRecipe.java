package com.bannerclaim;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Versioned, server-validated banner recipe. Coordinates and sizes are in
 * thousandths of canvas width/height; colors are 24-bit sRGB. All asset names
 * resolve from a fixed built-in registry: no user-supplied resource paths.
 *
 * The encoded recipe is a stable, compact identifier, so existing diplomacy,
 * regiment network snapshots and world persistence share a single source of
 * truth. No PNG is sent to or stored on the server.
 */
final class HeraldryStudioRecipe {
    static final String PREFIX="studio1:", PREFIX_V2="studio2:", PREFIX_V3="studio3:", PREFIX_V4="studio4:", PREFIX_V5="studio5:", PREFIX_V6="studio6:", PREFIX_V7="studio7:";
    static boolean isStudioId(String id){return id!=null&&(id.startsWith(PREFIX)||id.startsWith(PREFIX_V2)||id.startsWith(PREFIX_V3)||id.startsWith(PREFIX_V4)||id.startsWith(PREFIX_V5)||id.startsWith(PREFIX_V6)||id.startsWith(PREFIX_V7));}
    static final int MAX_LAYERS=24, MAX_RECOLORS=8, MAX_ENCODED=4096;
    static final int CANVAS_WIDTH=256, CANVAS_HEIGHT=384;
    static final String[] SHAPES={"pointed","swallowtail","square","double_tail","pennant","kite","gonfalon","war_standard","rounded"};
    static final String[] FABRICS={"velvet","linen","brocade","weathered","silk","damask","war_canvas","rough_wool","leather","ceremonial","chainweave","tapestry"};
    static final String[] TRIMS={"none","stitched","royal","gothic","military","elven","dwarven","celtic","runic","laurel","thorned","brocade","scalloped"};
    static final String[] DRAWINGS={"rectangle","circle","diamond","triangle","horizontal_stripe",
        "vertical_stripe","diagonal_band","cross","chevron","quartered","half_vertical","half_horizontal",
        "roundel","stripe_pair","saltire","canton","hexagon","octagon","shield_plate","heart","annulus","arch","scallop","sun_disk","crescent","ribbon","shield_cross","star_six","star_eight","arrow","wedge","bar_pair"};
    static final String[] STRIPS={"gold_braid","silver_chain","elven_vine","dwarven_runes","royal_beads","gothic_thorns","celtic_knot","pearl_rope","iron_rivets","laurel_rail","sunburst_repeat","war_stitch"};
    static final String[] FINISHES={"natural","embroidered","metallic","wooden","linen","worn","scratched","tattered","scorched","patched"};
    static final String[] DAMAGE={"none","frayed","pierced","ragged","burned","shredded"};
    static final String[] PLACEMENTS={"center","both_ends","left_end","right_end"};
    static final String[] RECOLOR_REGIONS={"all","rectangle","ellipse"};
    static final String[] STAMPS={"lion","dragon","wolf","stag","falcon","crown","sword","tower",
        "oak","sun","moon","star","raven","serpent","skull","axe","shield","fleur_de_lis",
        "laurel","rune","knotwork","rose","flame","anchor","hammer","spear","trident",
        "chalice","key","wing","griffin","horse","bear","phoenix","crown_spires","compass",
        "boar","demon","kraken","orc_tusks","ram","rune_star","wyvern","royal_griffin","moon_wolf","forge_ram","night_raven","sun_phoenix","dragon_keep","orc_warboar","death_axes","abyssal_compass","forest_stag",
        "accent_antler_left","accent_antler_right","accent_arrow","accent_bone","accent_chain","accent_claws","accent_dragon_wing_left","accent_dragon_wing_right","accent_falcon_wing_left","accent_falcon_wing_right","accent_fang","accent_feather_left","accent_feather_right","accent_flame","accent_horn","accent_laurel_sprig","accent_moon","accent_oak_leaf","accent_orb","accent_ring","accent_rose","accent_rune","accent_shield","accent_skull","accent_sparkle","accent_star","accent_sun","accent_talon_left","accent_talon_right","accent_thorn_branch",
        "crowned_lion","wreathed_lion","guarded_lion","crowned_griffin","wreathed_griffin","guarded_griffin","crowned_dragon","wreathed_dragon","guarded_dragon","crowned_falcon","wreathed_falcon","guarded_falcon","crowned_stag","wreathed_stag","guarded_stag","crowned_wolf","wreathed_wolf","guarded_wolf","crowned_bear","wreathed_bear","guarded_bear","crowned_boar","wreathed_boar","guarded_boar","crowned_oak","wreathed_oak","guarded_oak","crowned_sun","wreathed_sun","guarded_sun","crowned_moon","wreathed_moon","guarded_moon","crowned_crown","wreathed_crown","guarded_crown","crowned_wyvern","wreathed_wyvern","guarded_wyvern","crowned_phoenix","wreathed_phoenix","guarded_phoenix","crowned_raven","wreathed_raven","guarded_raven","crowned_tower","wreathed_tower","guarded_tower","crowned_hammer","wreathed_hammer","guarded_hammer","crowned_ram","wreathed_ram","guarded_ram","crowned_orc_tusks","wreathed_orc_tusks","guarded_orc_tusks","crowned_axe","wreathed_axe","guarded_axe","crowned_skull","wreathed_skull","guarded_skull","crowned_demon","wreathed_demon","guarded_demon","accent_antler_left_arch","accent_antler_left_pair","accent_antler_left_crest","accent_antler_left_halo","accent_antler_left_knot","accent_antler_left_leaf","accent_antler_left_bar","accent_antler_left_drop","accent_antler_left_rays","accent_antler_right_arch","accent_antler_right_pair","accent_antler_right_crest","accent_antler_right_halo","accent_antler_right_knot","accent_antler_right_leaf","accent_antler_right_bar","accent_antler_right_drop","accent_antler_right_rays","accent_arrow_arch","accent_arrow_pair","accent_arrow_crest","accent_arrow_halo","accent_arrow_knot","accent_arrow_leaf","accent_arrow_bar","accent_arrow_drop","accent_arrow_rays","accent_bone_arch","accent_bone_pair","accent_bone_crest","accent_bone_halo","accent_bone_knot","accent_bone_leaf","accent_bone_bar","accent_bone_drop","accent_bone_rays","accent_chain_arch","accent_chain_pair","accent_chain_crest","accent_chain_halo","accent_chain_knot","accent_chain_leaf","accent_chain_bar","accent_chain_drop","accent_chain_rays","accent_claws_arch","accent_claws_pair","accent_claws_crest","accent_claws_halo","accent_claws_knot","accent_claws_leaf","accent_claws_bar","accent_claws_drop","accent_claws_rays","accent_dragon_wing_left_arch","accent_dragon_wing_left_pair","accent_dragon_wing_left_crest","accent_dragon_wing_left_halo","accent_dragon_wing_left_knot","accent_dragon_wing_left_leaf","accent_dragon_wing_left_bar","accent_dragon_wing_left_drop","accent_dragon_wing_left_rays","accent_dragon_wing_right_arch","accent_dragon_wing_right_pair","accent_dragon_wing_right_crest","accent_dragon_wing_right_halo","accent_dragon_wing_right_knot","accent_dragon_wing_right_leaf","accent_dragon_wing_right_bar","accent_dragon_wing_right_drop","accent_dragon_wing_right_rays","accent_falcon_wing_left_arch","accent_falcon_wing_left_pair","accent_falcon_wing_left_crest","accent_falcon_wing_left_halo","accent_falcon_wing_left_knot","accent_falcon_wing_left_leaf","accent_falcon_wing_left_bar","accent_falcon_wing_left_drop","accent_falcon_wing_left_rays","accent_falcon_wing_right_arch","accent_falcon_wing_right_pair","accent_falcon_wing_right_crest","accent_falcon_wing_right_halo","accent_falcon_wing_right_knot","accent_falcon_wing_right_leaf","accent_falcon_wing_right_bar","accent_falcon_wing_right_drop","accent_falcon_wing_right_rays","accent_fang_arch","accent_fang_pair","accent_fang_crest","accent_fang_halo","accent_fang_knot","accent_fang_leaf","accent_fang_bar","accent_fang_drop","accent_fang_rays","accent_feather_left_arch","accent_feather_left_pair","accent_feather_left_crest","accent_feather_left_halo","accent_feather_left_knot","accent_feather_left_leaf","accent_feather_left_bar","accent_feather_left_drop","accent_feather_left_rays","accent_feather_right_arch","accent_feather_right_pair","accent_feather_right_crest","accent_feather_right_halo","accent_feather_right_knot","accent_feather_right_leaf","accent_feather_right_bar","accent_feather_right_drop","accent_feather_right_rays","accent_flame_arch","accent_flame_pair","accent_flame_crest","accent_flame_halo","accent_flame_knot","accent_flame_leaf","accent_flame_bar","accent_flame_drop","accent_flame_rays","accent_horn_arch","accent_horn_pair","accent_horn_crest","accent_horn_halo","accent_horn_knot","accent_horn_leaf","accent_horn_bar","accent_horn_drop","accent_horn_rays","accent_laurel_sprig_arch","accent_laurel_sprig_pair","accent_laurel_sprig_crest","accent_laurel_sprig_halo","accent_laurel_sprig_knot","accent_laurel_sprig_leaf","accent_laurel_sprig_bar","accent_laurel_sprig_drop","accent_laurel_sprig_rays","accent_moon_arch","accent_moon_pair","accent_moon_crest","accent_moon_halo","accent_moon_knot","accent_moon_leaf","accent_moon_bar","accent_moon_drop","accent_moon_rays","accent_oak_leaf_arch","accent_oak_leaf_pair","accent_oak_leaf_crest","accent_oak_leaf_halo","accent_oak_leaf_knot","accent_oak_leaf_leaf","accent_oak_leaf_bar","accent_oak_leaf_drop","accent_oak_leaf_rays","accent_orb_arch","accent_orb_pair","accent_orb_crest","accent_orb_halo","accent_orb_knot","accent_orb_leaf","accent_orb_bar","accent_orb_drop","accent_orb_rays","accent_ring_arch","accent_ring_pair","accent_ring_crest","accent_ring_halo","accent_ring_knot","accent_ring_leaf","accent_ring_bar","accent_ring_drop","accent_ring_rays","accent_rose_arch","accent_rose_pair","accent_rose_crest","accent_rose_halo","accent_rose_knot","accent_rose_leaf","accent_rose_bar","accent_rose_drop","accent_rose_rays","accent_rune_arch","accent_rune_pair","accent_rune_crest","accent_rune_halo","accent_rune_knot","accent_rune_leaf","accent_rune_bar","accent_rune_drop","accent_rune_rays","accent_shield_arch","accent_shield_pair","accent_shield_crest","accent_shield_halo","accent_shield_knot","accent_shield_leaf","accent_shield_bar","accent_shield_drop","accent_shield_rays","accent_skull_arch","accent_skull_pair","accent_skull_crest","accent_skull_halo","accent_skull_knot","accent_skull_leaf","accent_skull_bar","accent_skull_drop","accent_skull_rays","accent_sparkle_arch","accent_sparkle_pair","accent_sparkle_crest","accent_sparkle_halo","accent_sparkle_knot","accent_sparkle_leaf","accent_sparkle_bar","accent_sparkle_drop","accent_sparkle_rays","accent_star_arch","accent_star_pair","accent_star_crest","accent_star_halo","accent_star_knot","accent_star_leaf","accent_star_bar","accent_star_drop","accent_star_rays","accent_sun_arch","accent_sun_pair","accent_sun_crest","accent_sun_halo","accent_sun_knot","accent_sun_leaf","accent_sun_bar","accent_sun_drop","accent_sun_rays","accent_talon_left_arch","accent_talon_left_pair","accent_talon_left_crest","accent_talon_left_halo","accent_talon_left_knot","accent_talon_left_leaf","accent_talon_left_bar","accent_talon_left_drop","accent_talon_left_rays","accent_talon_right_arch","accent_talon_right_pair","accent_talon_right_crest","accent_talon_right_halo","accent_talon_right_knot","accent_talon_right_leaf","accent_talon_right_bar","accent_talon_right_drop","accent_talon_right_rays","accent_thorn_branch_arch","accent_thorn_branch_pair","accent_thorn_branch_crest","accent_thorn_branch_halo","accent_thorn_branch_knot","accent_thorn_branch_leaf","accent_thorn_branch_bar","accent_thorn_branch_drop","accent_thorn_branch_rays","atelier_moonwolf","atelier_ember_phoenix","atelier_golden_stag","atelier_deep_kraken","atelier_ivory_griffin","atelier_mountain_anvil","atelier_moonstone_serpent","atelier_sea_wyvern","atelier_sun_lion","atelier_shadow_raven","atelier_bone","atelier_dual_flame","atelier_blood_rose","atelier_raven_feather","atelier_gilded_key","atelier_silver_crescent","atelier_oak_acorns","atelier_ember_lantern","atelier_crossed_daggers","atelier_amethyst_crystal","atelier_star_unicorn","atelier_infernal_ram","atelier_mountain_forge","atelier_veil_spider","atelier_sunscale_crocodile","atelier_luna_moth","atelier_warboar","atelier_tide_hippocampus","atelier_eclipse_ouroboros","atelier_solar_king","atelier_royal_key","atelier_runed_horn","atelier_moonstone_chalice","atelier_emerald_laurel","atelier_starlight_comet","atelier_pearl_trident","atelier_sealed_scroll","atelier_amethyst_spider","atelier_quartered_shield","atelier_antler_medallion","atelier_crimson_wyrm","atelier_celestial_duality","atelier_bloodmoon_citadel","atelier_stormgate","atelier_veiled_revenant","atelier_prismatic_crown","atelier_tempest_eye","atelier_skyhold","atelier_chronos_wheel","atelier_twin_elementals","atelier_arcane_codex","atelier_spirit_censer","atelier_crimson_elixir","atelier_ritual_pennant","atelier_masquerade_mask","atelier_winged_blade","atelier_iron_bell","atelier_guild_purse","atelier_storm_runestone","atelier_nautilus_relic","accent_draped_teal_ribbon","accent_tattered_red_ribbon","accent_braided_cord","accent_hanging_tassels","accent_laurel_wreath","accent_oak_acorns","accent_ivy_sprig","accent_white_lily","accent_blood_roses","accent_thorn_vine","accent_blue_crystal_shards","accent_ruby_gem_mount","accent_eight_point_star","accent_silver_crescent","accent_golden_sun_face","accent_arcane_knot","accent_ouroboros","accent_clockwork_gears","accent_hourglass","accent_antique_key","accent_raven_quill","accent_violet_myconids","accent_shelf_fungi","accent_glowing_spores","accent_lantern_blossoms","accent_teal_mana_wisp","accent_purple_aether_wisp","accent_chain_drape","accent_gold_corner_flourish","accent_mossy_stonework","atelier_wayfinder_compass","atelier_ruby_crown","atelier_myconid_phial","atelier_horned_oath_ring","atelier_cartographers_scroll","atelier_aether_lantern","atelier_astral_elixir","atelier_ivory_skyhold","atelier_sun_spear_order","atelier_serpent_waywheel"};
    static final String[] APPROVED_STAMPS={"atelier_moonwolf","atelier_ember_phoenix","atelier_golden_stag","atelier_deep_kraken","atelier_ivory_griffin","atelier_mountain_anvil","atelier_moonstone_serpent","atelier_sea_wyvern","atelier_sun_lion","atelier_shadow_raven","atelier_star_unicorn","atelier_infernal_ram","atelier_mountain_forge","atelier_veil_spider","atelier_sunscale_crocodile","atelier_luna_moth","atelier_warboar","atelier_tide_hippocampus","atelier_eclipse_ouroboros","atelier_solar_king","atelier_crimson_wyrm","atelier_celestial_duality","atelier_bloodmoon_citadel","atelier_stormgate","atelier_veiled_revenant","atelier_prismatic_crown","atelier_tempest_eye","atelier_skyhold","atelier_chronos_wheel","atelier_twin_elementals","atelier_wayfinder_compass","atelier_ruby_crown","atelier_myconid_phial","atelier_horned_oath_ring","atelier_cartographers_scroll","atelier_aether_lantern","atelier_astral_elixir","atelier_ivory_skyhold","atelier_sun_spear_order","atelier_serpent_waywheel"};
    /** Small additive accents share the same encoded stamp layer kind. Appended
     * after all legacy IDs so existing serialized heraldry remains stable. */
    static final String[] ACCESSORIES={"accent_antler_left","accent_antler_right","accent_arrow","accent_bone","accent_chain","accent_claws","accent_dragon_wing_left","accent_dragon_wing_right","accent_falcon_wing_left","accent_falcon_wing_right","accent_fang","accent_feather_left","accent_feather_right","accent_flame","accent_horn","accent_laurel_sprig","accent_moon","accent_oak_leaf","accent_orb","accent_ring","accent_rose","accent_rune","accent_shield","accent_skull","accent_sparkle","accent_star","accent_sun","accent_talon_left","accent_talon_right","accent_thorn_branch",
        "accent_antler_left_arch","accent_antler_left_pair","accent_antler_left_crest","accent_antler_left_halo","accent_antler_left_knot","accent_antler_left_leaf","accent_antler_left_bar","accent_antler_left_drop","accent_antler_left_rays","accent_antler_right_arch","accent_antler_right_pair","accent_antler_right_crest","accent_antler_right_halo","accent_antler_right_knot","accent_antler_right_leaf","accent_antler_right_bar","accent_antler_right_drop","accent_antler_right_rays","accent_arrow_arch","accent_arrow_pair","accent_arrow_crest","accent_arrow_halo","accent_arrow_knot","accent_arrow_leaf","accent_arrow_bar","accent_arrow_drop","accent_arrow_rays","accent_bone_arch","accent_bone_pair","accent_bone_crest","accent_bone_halo","accent_bone_knot","accent_bone_leaf","accent_bone_bar","accent_bone_drop","accent_bone_rays","accent_chain_arch","accent_chain_pair","accent_chain_crest","accent_chain_halo","accent_chain_knot","accent_chain_leaf","accent_chain_bar","accent_chain_drop","accent_chain_rays","accent_claws_arch","accent_claws_pair","accent_claws_crest","accent_claws_halo","accent_claws_knot","accent_claws_leaf","accent_claws_bar","accent_claws_drop","accent_claws_rays","accent_dragon_wing_left_arch","accent_dragon_wing_left_pair","accent_dragon_wing_left_crest","accent_dragon_wing_left_halo","accent_dragon_wing_left_knot","accent_dragon_wing_left_leaf","accent_dragon_wing_left_bar","accent_dragon_wing_left_drop","accent_dragon_wing_left_rays","accent_dragon_wing_right_arch","accent_dragon_wing_right_pair","accent_dragon_wing_right_crest","accent_dragon_wing_right_halo","accent_dragon_wing_right_knot","accent_dragon_wing_right_leaf","accent_dragon_wing_right_bar","accent_dragon_wing_right_drop","accent_dragon_wing_right_rays","accent_falcon_wing_left_arch","accent_falcon_wing_left_pair","accent_falcon_wing_left_crest","accent_falcon_wing_left_halo","accent_falcon_wing_left_knot","accent_falcon_wing_left_leaf","accent_falcon_wing_left_bar","accent_falcon_wing_left_drop","accent_falcon_wing_left_rays","accent_falcon_wing_right_arch","accent_falcon_wing_right_pair","accent_falcon_wing_right_crest","accent_falcon_wing_right_halo","accent_falcon_wing_right_knot","accent_falcon_wing_right_leaf","accent_falcon_wing_right_bar","accent_falcon_wing_right_drop","accent_falcon_wing_right_rays","accent_fang_arch","accent_fang_pair","accent_fang_crest","accent_fang_halo","accent_fang_knot","accent_fang_leaf","accent_fang_bar","accent_fang_drop","accent_fang_rays","accent_feather_left_arch","accent_feather_left_pair","accent_feather_left_crest","accent_feather_left_halo","accent_feather_left_knot","accent_feather_left_leaf","accent_feather_left_bar","accent_feather_left_drop","accent_feather_left_rays","accent_feather_right_arch","accent_feather_right_pair","accent_feather_right_crest","accent_feather_right_halo","accent_feather_right_knot","accent_feather_right_leaf","accent_feather_right_bar","accent_feather_right_drop","accent_feather_right_rays","accent_flame_arch","accent_flame_pair","accent_flame_crest","accent_flame_halo","accent_flame_knot","accent_flame_leaf","accent_flame_bar","accent_flame_drop","accent_flame_rays","accent_horn_arch","accent_horn_pair","accent_horn_crest","accent_horn_halo","accent_horn_knot","accent_horn_leaf","accent_horn_bar","accent_horn_drop","accent_horn_rays","accent_laurel_sprig_arch","accent_laurel_sprig_pair","accent_laurel_sprig_crest","accent_laurel_sprig_halo","accent_laurel_sprig_knot","accent_laurel_sprig_leaf","accent_laurel_sprig_bar","accent_laurel_sprig_drop","accent_laurel_sprig_rays","accent_moon_arch","accent_moon_pair","accent_moon_crest","accent_moon_halo","accent_moon_knot","accent_moon_leaf","accent_moon_bar","accent_moon_drop","accent_moon_rays","accent_oak_leaf_arch","accent_oak_leaf_pair","accent_oak_leaf_crest","accent_oak_leaf_halo","accent_oak_leaf_knot","accent_oak_leaf_leaf","accent_oak_leaf_bar","accent_oak_leaf_drop","accent_oak_leaf_rays","accent_orb_arch","accent_orb_pair","accent_orb_crest","accent_orb_halo","accent_orb_knot","accent_orb_leaf","accent_orb_bar","accent_orb_drop","accent_orb_rays","accent_ring_arch","accent_ring_pair","accent_ring_crest","accent_ring_halo","accent_ring_knot","accent_ring_leaf","accent_ring_bar","accent_ring_drop","accent_ring_rays","accent_rose_arch","accent_rose_pair","accent_rose_crest","accent_rose_halo","accent_rose_knot","accent_rose_leaf","accent_rose_bar","accent_rose_drop","accent_rose_rays","accent_rune_arch","accent_rune_pair","accent_rune_crest","accent_rune_halo","accent_rune_knot","accent_rune_leaf","accent_rune_bar","accent_rune_drop","accent_rune_rays","accent_shield_arch","accent_shield_pair","accent_shield_crest","accent_shield_halo","accent_shield_knot","accent_shield_leaf","accent_shield_bar","accent_shield_drop","accent_shield_rays","accent_skull_arch","accent_skull_pair","accent_skull_crest","accent_skull_halo","accent_skull_knot","accent_skull_leaf","accent_skull_bar","accent_skull_drop","accent_skull_rays","accent_sparkle_arch","accent_sparkle_pair","accent_sparkle_crest","accent_sparkle_halo","accent_sparkle_knot","accent_sparkle_leaf","accent_sparkle_bar","accent_sparkle_drop","accent_sparkle_rays","accent_star_arch","accent_star_pair","accent_star_crest","accent_star_halo","accent_star_knot","accent_star_leaf","accent_star_bar","accent_star_drop","accent_star_rays","accent_sun_arch","accent_sun_pair","accent_sun_crest","accent_sun_halo","accent_sun_knot","accent_sun_leaf","accent_sun_bar","accent_sun_drop","accent_sun_rays","accent_talon_left_arch","accent_talon_left_pair","accent_talon_left_crest","accent_talon_left_halo","accent_talon_left_knot","accent_talon_left_leaf","accent_talon_left_bar","accent_talon_left_drop","accent_talon_left_rays","accent_talon_right_arch","accent_talon_right_pair","accent_talon_right_crest","accent_talon_right_halo","accent_talon_right_knot","accent_talon_right_leaf","accent_talon_right_bar","accent_talon_right_drop","accent_talon_right_rays","accent_thorn_branch_arch","accent_thorn_branch_pair","accent_thorn_branch_crest","accent_thorn_branch_halo","accent_thorn_branch_knot","accent_thorn_branch_leaf","accent_thorn_branch_bar","accent_thorn_branch_drop","accent_thorn_branch_rays"};
    static final String[] APPROVED_ACCESSORIES={"atelier_bone","atelier_dual_flame","atelier_blood_rose","atelier_raven_feather","atelier_gilded_key","atelier_silver_crescent","atelier_oak_acorns","atelier_ember_lantern","atelier_crossed_daggers","atelier_amethyst_crystal","atelier_royal_key","atelier_runed_horn","atelier_moonstone_chalice","atelier_emerald_laurel","atelier_starlight_comet","atelier_pearl_trident","atelier_sealed_scroll","atelier_amethyst_spider","atelier_quartered_shield","atelier_antler_medallion","atelier_arcane_codex","atelier_spirit_censer","atelier_crimson_elixir","atelier_ritual_pennant","atelier_masquerade_mask","atelier_winged_blade","atelier_iron_bell","atelier_guild_purse","atelier_storm_runestone","atelier_nautilus_relic","accent_draped_teal_ribbon","accent_tattered_red_ribbon","accent_braided_cord","accent_hanging_tassels","accent_laurel_wreath","accent_oak_acorns","accent_ivy_sprig","accent_white_lily","accent_blood_roses","accent_thorn_vine","accent_blue_crystal_shards","accent_ruby_gem_mount","accent_eight_point_star","accent_silver_crescent","accent_golden_sun_face","accent_arcane_knot","accent_ouroboros","accent_clockwork_gears","accent_hourglass","accent_antique_key","accent_raven_quill","accent_violet_myconids","accent_shelf_fungi","accent_glowing_spores","accent_lantern_blossoms","accent_teal_mana_wisp","accent_purple_aether_wisp","accent_chain_drape","accent_gold_corner_flourish","accent_mossy_stonework"};
    /** Default placements on the 256×384 cloth, expressed in thousandths.
     * Keeping accessories away from center makes them useful next to a large sigil.
     * A layer remains fully moveable, resizable, mirrorable and rotatable afterwards.
     * Historical asset IDs and saved recipes remain unchanged. */
    static int[] accessoryInitialPlacement(String name){
        return switch(name){
            case "accent_draped_teal_ribbon" -> new int[]{180,145,320,205,0};
            case "accent_tattered_red_ribbon" -> new int[]{820,145,320,205,0};
            case "accent_braided_cord" -> new int[]{500,153,340,207,0};
            case "accent_hanging_tassels" -> new int[]{500,176,370,240,0};
            case "accent_laurel_wreath" -> new int[]{500,772,420,260,0};
            case "accent_oak_acorns" -> new int[]{260,725,280,205,0};
            case "accent_ivy_sprig" -> new int[]{170,505,230,300,0};
            case "accent_white_lily" -> new int[]{735,730,270,195,0};
            case "accent_blood_roses" -> new int[]{195,185,280,210,0};
            case "accent_thorn_vine" -> new int[]{840,510,245,330,0};
            case "accent_blue_crystal_shards" -> new int[]{270,725,260,190,0};
            case "accent_ruby_gem_mount" -> new int[]{500,176,210,144,0};
            case "accent_eight_point_star" -> new int[]{300,335,180,123,0};
            case "accent_silver_crescent" -> new int[]{715,340,220,150,0};
            case "accent_golden_sun_face" -> new int[]{500,190,240,160,0};
            case "accent_arcane_knot" -> new int[]{500,790,240,155,0};
            case "accent_ouroboros" -> new int[]{500,785,290,205,0};
            case "accent_clockwork_gears" -> new int[]{740,726,275,190,0};
            case "accent_hourglass" -> new int[]{210,650,205,235,0};
            case "accent_antique_key" -> new int[]{835,505,200,250,0};
            case "accent_raven_quill" -> new int[]{200,520,210,295,0};
            case "accent_violet_myconids" -> new int[]{260,723,300,210,0};
            case "accent_shelf_fungi" -> new int[]{835,555,235,280,0};
            case "accent_glowing_spores" -> new int[]{724,365,190,135,0};
            case "accent_lantern_blossoms" -> new int[]{740,724,265,200,0};
            case "accent_teal_mana_wisp" -> new int[]{265,405,220,165,0};
            case "accent_purple_aether_wisp" -> new int[]{730,420,220,175,0};
            case "accent_chain_drape" -> new int[]{500,164,405,245,0};
            case "accent_gold_corner_flourish" -> new int[]{150,165,255,237,0};
            case "accent_mossy_stonework" -> new int[]{735,727,295,205,0};
            default -> new int[]{500,480,390,350,0};
        };
    }
    // Legacy stamps remain valid ONLY in already-authored designs. The editor
    // exposes the 20 approved new pieces as its current library.
    static boolean approvedLayer(Layer layer){return layer.kind()!=STAMP||contains(APPROVED_STAMPS,layer.asset())||contains(APPROVED_ACCESSORIES,layer.asset());}
    static boolean approvedDesign(Recipe recipe){return recipe.layers().stream().allMatch(HeraldryStudioRecipe::approvedLayer);}
    static final String[] POLES={"none","oak","dark_oak","iron","bronze","gilded","silver_inlaid","elven_wood","dwarven_steel","obsidian","bone","marble","orc_iron","runed_gold"};
    static final String[] FINIALS={"none","spear","orb","crown","dragon","lion","fleur_de_lis","sun","skull","griffin","phoenix","stag","wolf","ram","raven","crescent","rune_star","kraken","war_axe","thorn_crown","wyvern","dwarven_hammer"};
    static final String[] HANGERS={"none","loops","rings","ribbons","chains","gold_hooks","elven_links","iron_clasps","ceremonial_knots","bronze_grommets","silver_grommets","black_iron_grommets","leather_buckles","crimson_straps","braided_rope","elven_leaf_clasps","dwarven_plate_hooks"};
    static final int STAMP=0, DRAWING=1, TRIM_STRIP=2;
    /** Hardware is a separate design component, never consuming a symbol layer. */
    /** Finials attach at the bar's top edge, never inside the cloth mask. */
    /** The rod, metal braces, suspension fittings, and finial each have
     * independent pigment colors. Older recipes default to matching pole/braces
     * colors; only new designs with a separated finish require studio4. */
    record Hardware(String pole,String finial,String hanger,int poleColor,int finialColor,int scale,
                    String placement,int offsetX,int offsetY,int metalColor,int hangerColor,
                    int poleWidth,int poleThickness,int poleOffsetX,int poleOffsetY){
        Hardware(String pole,String finial,String hanger,int poleColor,int finialColor,int scale){
            this(pole,finial,hanger,poleColor,finialColor,scale,"center",0,0,poleColor,poleColor,100,100,0,0);
        }
        Hardware(String pole,String finial,String hanger,int poleColor,int finialColor,int scale,String placement,int offsetX,int offsetY){
            this(pole,finial,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,poleColor,poleColor,100,100,0,0);
        }
        // Legacy 11-field constructor remains source- and save-compatible.
        Hardware(String pole,String finial,String hanger,int poleColor,int finialColor,
                 int scale,String placement,int offsetX,int offsetY,int metalColor,int hangerColor){
            this(pole,finial,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,
                metalColor,hangerColor,100,100,0,0);
        }
        Hardware {
            if(!contains(POLES,pole)||!contains(FINIALS,finial)||!contains(HANGERS,hanger)
                ||!contains(PLACEMENTS,placement)||poleColor<0||poleColor>0xFFFFFF
                ||finialColor<0||finialColor>0xFFFFFF||scale<60||scale>160
                ||metalColor<0||metalColor>0xFFFFFF||hangerColor<0||hangerColor>0xFFFFFF
                ||offsetX< -70||offsetX>70||offsetY< -70||offsetY>70
                ||poleWidth<65||poleWidth>115||poleThickness<50||poleThickness>160
                ||poleOffsetX< -20||poleOffsetX>20||poleOffsetY< -20||poleOffsetY>20)
                throw new IllegalArgumentException("Invalid banner hardware");
        }
        static Hardware legacy(){return new Hardware("none","none","none",0xA16C3D,0xD7B75A,100);}
        Hardware withPole(String value){return copy(value,finial,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withFinial(String value){return copy(pole,value,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withHanger(String value){return copy(pole,finial,value,poleColor,finialColor,scale,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withPoleColor(int value){return copy(pole,finial,hanger,value,finialColor,scale,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withFinialColor(int value){return copy(pole,finial,hanger,poleColor,value,scale,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withMetalColor(int value){return copy(pole,finial,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,value,hangerColor);}
        Hardware withHangerColor(int value){return copy(pole,finial,hanger,poleColor,finialColor,scale,placement,offsetX,offsetY,metalColor,value);}
        Hardware withScale(int value){return copy(pole,finial,hanger,poleColor,finialColor,value,placement,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withPlacement(String value){return copy(pole,finial,hanger,poleColor,finialColor,scale,value,offsetX,offsetY,metalColor,hangerColor);}
        Hardware withOffset(int x,int y){return copy(pole,finial,hanger,poleColor,finialColor,scale,placement,x,y,metalColor,hangerColor);}
        Hardware withPoleTransform(int width,int thickness,int x,int y){
            return new Hardware(pole,finial,hanger,poleColor,finialColor,scale,
                placement,offsetX,offsetY,metalColor,hangerColor,width,thickness,x,y);
        }
        private Hardware copy(String p,String f,String h,int pc,int fc,int sc,String placement,
                              int x,int y,int metal,int hanger){
            return new Hardware(p,f,h,pc,fc,sc,placement,x,y,metal,hanger,
                poleWidth,poleThickness,poleOffsetX,poleOffsetY);
        }
        boolean hasPoleTransform(){return poleWidth!=100||poleThickness!=100||poleOffsetX!=0||poleOffsetY!=0;}
        boolean hasExtendedPlacement(){return !placement.equals("center")||offsetX!=0||offsetY!=0;}
        boolean hasSeparateColors(){return metalColor!=poleColor||hangerColor!=poleColor;}
    }
    record Layer(int kind,String asset,int x,int y,int width,int height,int angle,int color,
                 boolean visible,boolean flipX,String finish,int opacity){
        Layer(int kind,String asset,int x,int y,int width,int height,int angle,int color,boolean visible,boolean flipX){
            this(kind,asset,x,y,width,height,angle,color,visible,flipX,"embroidered",100);
        }
        Layer {
            if(kind!=STAMP&&kind!=DRAWING&&kind!=TRIM_STRIP)throw new IllegalArgumentException("Unknown layer kind");
            if(!contains(kind==STAMP?STAMPS:kind==DRAWING?DRAWINGS:STRIPS,asset))throw new IllegalArgumentException("Unknown layer asset");
            if(!contains(FINISHES,finish)||opacity<10||opacity>100
                ||x< -500||x>1500||y< -500||y>1500||width<10||width>2200||height<10||height>2200
                ||angle< -180||angle>180||color<0||color>0xFFFFFF)throw new IllegalArgumentException("Invalid transform/color/material");
        }
        Layer withPosition(int nx,int ny){return new Layer(kind,asset,nx,ny,width,height,angle,color,visible,flipX,finish,opacity);}
        Layer withSize(int w,int h){return new Layer(kind,asset,x,y,w,h,angle,color,visible,flipX,finish,opacity);}
        Layer withAngle(int value){return new Layer(kind,asset,x,y,width,height,value,color,visible,flipX,finish,opacity);}
        Layer withColor(int value){return new Layer(kind,asset,x,y,width,height,angle,value,visible,flipX,finish,opacity);}
        Layer withVisibility(boolean value){return new Layer(kind,asset,x,y,width,height,angle,color,value,flipX,finish,opacity);}
        Layer withFlipX(boolean value){return new Layer(kind,asset,x,y,width,height,angle,color,visible,value,finish,opacity);}
        Layer withFinish(String value){return new Layer(kind,asset,x,y,width,height,angle,color,visible,flipX,value,opacity);}
        Layer withOpacity(int value){return new Layer(kind,asset,x,y,width,height,angle,color,visible,flipX,finish,value);}
        boolean enhanced(){return kind==TRIM_STRIP||!finish.equals("embroidered")||opacity!=100;}
    }
    /** Surface finish and damage are independent; only the damage mask cuts real holes. */
    record Material(String finish,String damage,int opacity,int wear,int sheen,
                    int dirt,int snow,int wet){
        Material(String finish,String damage,int opacity,int wear,int sheen){
            this(finish,damage,opacity,wear,sheen,0,0,0);
        }
        boolean hasWeathering(){return dirt!=0||snow!=0||wet!=0;}
        Material {
            if(!contains(FINISHES,finish)||!contains(DAMAGE,damage)||opacity<10||opacity>100
                ||wear<0||wear>100||sheen<0||sheen>100
                ||dirt<0||dirt>100||snow<0||snow>100||wet<0||wet>100)
                throw new IllegalArgumentException("Invalid fabric material profile");
        }
        static Material legacy(){return new Material("natural","none",100,0,25);}
    }
    /** Non-destructive color correction. The source is sampled from the visible
     * composited banner and processed AFTER cloth and hardware in the renderer.
     * RGB match softness and spatial edge feather are independent. */
    record Recolor(int sourceColor,int targetColor,int tolerance,int softness,int preserve,
                   String region,int x0,int y0,int x1,int y1,int regionFeather){
        Recolor {
            if(sourceColor<0||sourceColor>0xFFFFFF||targetColor<0||targetColor>0xFFFFFF
                ||tolerance<0||tolerance>255||softness<0||softness>255
                ||preserve<0||preserve>100||regionFeather<0||regionFeather>80
                ||!contains(RECOLOR_REGIONS,region)||x0< -500||y0< -500
                ||x1>1500||y1>1500||x0>1500||y0>1500||x1< -500||y1< -500
                ||x1<=x0||y1<=y0)throw new IllegalArgumentException("Invalid color replacement");
        }
    }
    record Recipe(String shape,String fabric,String trim,int fieldColor,int trimColor,
                  List<Layer> layers,Hardware hardware,Material material,List<Recolor> recolors){
        Recipe(String shape,String fabric,String trim,int fieldColor,int trimColor,List<Layer> layers){
            this(shape,fabric,trim,fieldColor,trimColor,layers,Hardware.legacy(),Material.legacy(),List.of());
        }
        Recipe(String shape,String fabric,String trim,int fieldColor,int trimColor,List<Layer> layers,Hardware hardware){
            this(shape,fabric,trim,fieldColor,trimColor,layers,hardware,Material.legacy(),List.of());
        }
        Recipe(String shape,String fabric,String trim,int fieldColor,int trimColor,List<Layer> layers,Hardware hardware,Material material){
            this(shape,fabric,trim,fieldColor,trimColor,layers,hardware,material,List.of());
        }
        Recipe {
            if(!contains(SHAPES,shape)||!contains(FABRICS,fabric)||!contains(TRIMS,trim)
                ||fieldColor<0||fieldColor>0xFFFFFF||trimColor<0||trimColor>0xFFFFFF
                ||layers==null||layers.size()>MAX_LAYERS||hardware==null||material==null
                ||recolors==null||recolors.size()>MAX_RECOLORS||recolors.stream().anyMatch(java.util.Objects::isNull))
                throw new IllegalArgumentException("Invalid banner design");
            layers=List.copyOf(layers);recolors=List.copyOf(recolors);
        }
        Recipe withLayers(List<Layer> value){return new Recipe(shape,fabric,trim,fieldColor,trimColor,value,hardware,material,recolors);}
        Recipe withBase(String s,String f,String t,int base,int border){return new Recipe(s,f,t,base,border,layers,hardware,material,recolors);}
        Recipe withHardware(Hardware value){return new Recipe(shape,fabric,trim,fieldColor,trimColor,layers,value,material,recolors);}
        Recipe withMaterial(Material value){return new Recipe(shape,fabric,trim,fieldColor,trimColor,layers,hardware,value,recolors);}
        Recipe withRecolors(List<Recolor> value){return new Recipe(shape,fabric,trim,fieldColor,trimColor,layers,hardware,material,value);}
    }
    private HeraldryStudioRecipe(){}
    static boolean contains(String[] values,String value){for(String v:values)if(v.equals(value))return true;return false;}
    private static int wideIdx(String[] options,String value){
        for(int i=0;i<options.length;i++)if(options[i].equals(value))return i;
        throw new IllegalArgumentException("Unregistered asset: "+value);
    }
    private static byte idx(String[] options,String value){
        for(int i=0;i<options.length;i++)if(options[i].equals(value))return (byte)i;
        throw new IllegalArgumentException("Unregistered asset: "+value);
    }
    private static String value(String[] options,int index){
        if(index<0||index>=options.length)throw new IllegalArgumentException("Invalid option index");
        return options[index];
    }
    private static void color(DataOutputStream out,int c)throws IOException{
        out.writeByte(c>>16);out.writeByte(c>>8);out.writeByte(c);
    }
    private static int color(DataInputStream in)throws IOException{
        return (in.readUnsignedByte()<<16)|(in.readUnsignedByte()<<8)|in.readUnsignedByte();
    }
    static String encode(Recipe recipe){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
            // studio5 uses unsigned 16-bit stamp indexes for 100 main crests
            // plus 300 ornamental stickers. All earlier IDs keep stable slots.
            boolean v7=recipe.hardware().hasPoleTransform();
            boolean v6=v7||!recipe.recolors().isEmpty();
            boolean v5=v6||recipe.material().hasWeathering()
                ||recipe.layers().stream().anyMatch(l->l.kind()==STAMP
                    &&wideIdx(STAMPS,l.asset())>=83);
            boolean v4=v5||recipe.hardware().hasSeparateColors();
            boolean v3=v4||!recipe.material().equals(Material.legacy())||recipe.hardware().hasExtendedPlacement()
                ||recipe.layers().stream().anyMatch(Layer::enhanced);
            boolean v2=v3||!recipe.hardware().equals(Hardware.legacy());
            out.writeByte(v7?7:v6?6:v5?5:v4?4:v3?3:v2?2:1);out.writeByte(idx(SHAPES,recipe.shape()));out.writeByte(idx(FABRICS,recipe.fabric()));
            out.writeByte(idx(TRIMS,recipe.trim()));color(out,recipe.fieldColor());color(out,recipe.trimColor());
            out.writeByte(recipe.layers().size());
            for(Layer layer:recipe.layers()){
                out.writeByte(layer.kind());
                int artIndex=wideIdx(layer.kind()==STAMP?STAMPS:layer.kind()==DRAWING?DRAWINGS:STRIPS,layer.asset());
                if(v5)out.writeShort(artIndex);else out.writeByte(artIndex);
                out.writeShort(layer.x());out.writeShort(layer.y());out.writeShort(layer.width());out.writeShort(layer.height());
                out.writeShort(layer.angle());color(out,layer.color());out.writeBoolean(layer.visible());out.writeBoolean(layer.flipX());
                if(v3){out.writeByte(idx(FINISHES,layer.finish()));out.writeByte(layer.opacity());}
            }
            if(v2){
                Hardware hw=recipe.hardware();
                out.writeByte(idx(POLES,hw.pole()));out.writeByte(idx(FINIALS,hw.finial()));
                out.writeByte(idx(HANGERS,hw.hanger()));color(out,hw.poleColor());
                color(out,hw.finialColor());out.writeByte(hw.scale());
            }
            if(v3){
                Hardware hw=recipe.hardware();Material material=recipe.material();
                out.writeByte(idx(PLACEMENTS,hw.placement()));out.writeByte(hw.offsetX()+70);out.writeByte(hw.offsetY()+70);
                out.writeByte(idx(FINISHES,material.finish()));out.writeByte(idx(DAMAGE,material.damage()));
                out.writeByte(material.opacity());out.writeByte(material.wear());out.writeByte(material.sheen());
            }
            if(v4){Hardware hw=recipe.hardware();color(out,hw.metalColor());color(out,hw.hangerColor());}
            if(v5){Material m=recipe.material();out.writeByte(m.dirt());out.writeByte(m.snow());out.writeByte(m.wet());}
            if(v6){
                out.writeByte(recipe.recolors().size());
                for(Recolor r:recipe.recolors()){
                    color(out,r.sourceColor());color(out,r.targetColor());
                    out.writeByte(r.tolerance());out.writeByte(r.softness());out.writeByte(r.preserve());
                    out.writeByte(idx(RECOLOR_REGIONS,r.region()));
                    out.writeShort(r.x0());out.writeShort(r.y0());
                    out.writeShort(r.x1());out.writeShort(r.y1());out.writeByte(r.regionFeather());
                }
            }
            if(v7){Hardware hw=recipe.hardware();
                out.writeByte(hw.poleWidth());out.writeByte(hw.poleThickness());
                out.writeByte(hw.poleOffsetX()+20);out.writeByte(hw.poleOffsetY()+20);
            }
            String code=(v7?PREFIX_V7:v6?PREFIX_V6:v5?PREFIX_V5:v4?PREFIX_V4:v3?PREFIX_V3:v2?PREFIX_V2:PREFIX)+Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
            if(code.length()>MAX_ENCODED)throw new IllegalArgumentException("Design too large");
            return code;
        }catch(IOException impossible){throw new IllegalStateException(impossible);}
    }
    static Recipe decode(String id){
        if(!isStudioId(id)||id.length()>MAX_ENCODED)return null;
        try{
            boolean v7=id.startsWith(PREFIX_V7);
            boolean v6=v7||id.startsWith(PREFIX_V6);
            boolean v5=v6||id.startsWith(PREFIX_V5);
            boolean v4=v5||id.startsWith(PREFIX_V4),v3=v4||id.startsWith(PREFIX_V3),v2=v3||id.startsWith(PREFIX_V2);
            String prefix=v7?PREFIX_V7:v6?PREFIX_V6:v5?PREFIX_V5:v4?PREFIX_V4:v3?PREFIX_V3:v2?PREFIX_V2:PREFIX;
            byte[] bytes=Base64.getUrlDecoder().decode(id.substring(prefix.length()));
            if(bytes.length<11||bytes.length>2000)return null;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
            if(in.readUnsignedByte()!=(v7?7:v6?6:v5?5:v4?4:v3?3:v2?2:1))return null;
            String shape=value(SHAPES,in.readUnsignedByte()),fabric=value(FABRICS,in.readUnsignedByte());
            String trim=value(TRIMS,in.readUnsignedByte());int field=color(in),edge=color(in);
            int count=in.readUnsignedByte();if(count>MAX_LAYERS)return null;
            List<Layer> layers=new ArrayList<>(count);
            for(int i=0;i<count;i++){
                int kind=in.readUnsignedByte();if(kind!=STAMP&&kind!=DRAWING&&!(v3&&kind==TRIM_STRIP))return null;
                String asset=value(kind==STAMP?STAMPS:kind==DRAWING?DRAWINGS:STRIPS,v5?in.readUnsignedShort():in.readUnsignedByte());
                int x=in.readShort(),y=in.readShort(),width=in.readUnsignedShort(),height=in.readUnsignedShort();
                int angle=in.readShort(),tint=color(in);boolean visible=in.readBoolean(),flipped=in.readBoolean();
                String finish=v3?value(FINISHES,in.readUnsignedByte()):"embroidered";
                int opacity=v3?in.readUnsignedByte():100;
                layers.add(new Layer(kind,asset,x,y,width,height,angle,tint,visible,flipped,finish,opacity));
            }
            Hardware hardware=Hardware.legacy();
            if(v2){
                hardware=new Hardware(value(POLES,in.readUnsignedByte()),value(FINIALS,in.readUnsignedByte()),
                    value(HANGERS,in.readUnsignedByte()),color(in),color(in),in.readUnsignedByte());
            }
            Material material=Material.legacy();
            if(v3){
                hardware=new Hardware(hardware.pole(),hardware.finial(),hardware.hanger(),hardware.poleColor(),
                    hardware.finialColor(),hardware.scale(),value(PLACEMENTS,in.readUnsignedByte()),
                    in.readUnsignedByte()-70,in.readUnsignedByte()-70);
                material=new Material(value(FINISHES,in.readUnsignedByte()),value(DAMAGE,in.readUnsignedByte()),
                    in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte());
            }
            if(v4){
                hardware=new Hardware(hardware.pole(),hardware.finial(),hardware.hanger(),hardware.poleColor(),
                    hardware.finialColor(),hardware.scale(),hardware.placement(),hardware.offsetX(),hardware.offsetY(),
                    color(in),color(in));
            }
            if(v5)material=new Material(material.finish(),material.damage(),material.opacity(),
                material.wear(),material.sheen(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte());
            List<Recolor> recolors=new ArrayList<>();
            if(v6){
                int n=in.readUnsignedByte();if((n==0&&!v7)||n>MAX_RECOLORS)return null;
                for(int i=0;i<n;i++){
                    int source=color(in),target=color(in),tolerance=in.readUnsignedByte(),softness=in.readUnsignedByte();
                    int preserve=in.readUnsignedByte();String region=value(RECOLOR_REGIONS,in.readUnsignedByte());
                    int x0=in.readShort(),y0=in.readShort(),x1=in.readShort(),y1=in.readShort();
                    int feather=in.readUnsignedByte();
                    recolors.add(new Recolor(source,target,tolerance,softness,preserve,region,x0,y0,x1,y1,feather));
                }
            }
            if(v7){
                hardware=hardware.withPoleTransform(in.readUnsignedByte(),in.readUnsignedByte(),
                    in.readUnsignedByte()-20,in.readUnsignedByte()-20);
            }
            if(in.available()!=0)return null;
            Recipe recipe=new Recipe(shape,fabric,trim,field,edge,layers,hardware,material,recolors);
            return encode(recipe).equals(id)?recipe:null;
        }catch(IllegalArgumentException|IOException invalid){return null;}
    }
    static Recipe fromHeraldry(String id){
        Recipe loaded=decode(id);if(loaded!=null)return loaded;
        Heraldry.Design old=Heraldry.design(id);
        List<Layer> layers=new ArrayList<>();
        if(!old.layout().equals("plain")){
            String layout=switch(old.layout()){
                case "split"->"half_vertical";case "diagonal"->"diagonal_band";
                default->old.layout();
            };
            if(contains(DRAWINGS,layout))layers.add(new Layer(DRAWING,layout,500,500,1000,1000,0,
                Heraldry.rgb("none".equals(old.trim())?old.charge():old.trim()),true,false));
        }
        layers.add(new Layer(STAMP,old.device(),500,460,690,520,0,Heraldry.rgb(old.charge()),true,false));
        return new Recipe("pointed","velvet",old.trim().equals("none")?"none":"stitched",
            Heraldry.rgb(old.field()),Heraldry.rgb(old.trim()),layers);
    }

    static Recipe starter(){
        return new Recipe("pointed","velvet","royal",0x8D1931,0xE0B965,
            List.of(new Layer(STAMP,"atelier_moonwolf",500,480,680,620,0,0xECC86A,true,false)),
            new Hardware("gilded","lion","loops",0xD0AC68,0xF3C766,100));
    }
}
