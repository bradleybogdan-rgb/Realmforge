package com.bannerclaim;

import java.util.HashSet;
import java.util.Set;

/**
 * Standalone deterministic stress audit: compile alongside the five dialogue
 * classes, then run `java -Xmx2g com.bannerclaim.ChronicleMillionDialogueAudit`.
 * All stories use fixed names, facts, culture, traits, detail and direction;
 * uniqueness cannot be inflated by random names or world-state inputs.
 * This is a variation stress test, NOT a count of manually authored lines or
 * a claim that every theme is eligible in the same world on the same day.
 */
public final class ChronicleMillionDialogueAudit {
    private ChronicleMillionDialogueAudit() {}
    static final String[] THEMES={"war_declared","peace_made","conquest","holding_founded","kingdom_founded","company_lost","mobilization","trade_opened","trade_ended","tribute","economic_distress","wealth_rich","wealth_steady","wealth_low","weariness_war_high","weariness_war","weariness_peace_high","weariness_peace","relations_hostile","relations_wary","relations_friendly","forces_many","forces_some","forces_few","homeland_occupied","culture_profile","ruler_profile","government_profile","secondary_profile","realm_profile","realm_border_pressure","realm_cash_balanced","realm_cash_deficit","realm_cash_surplus","realm_character","realm_court","realm_customs_attack_strong","realm_customs_attack_weak","realm_customs_fatigue_fragile","realm_customs_fatigue_steadfast","realm_customs_garrison_stout","realm_customs_garrison_weak","realm_customs_reclaim_eager","realm_customs_reclaim_reluctant","realm_customs_recruit_cheap","realm_customs_recruit_dear","realm_customs_speed_fast","realm_customs_speed_slow","realm_customs_trade_good","realm_customs_trade_poor","realm_factions","realm_forces_growing","realm_forces_shrinking","realm_garrisons_falling","realm_garrisons_rising","realm_garrisons_stout","realm_garrisons_thin","realm_growth_rising","realm_growth_stalled","realm_holding_stronghold","realm_holdings_few","realm_holdings_many","realm_income_falling","realm_income_rising","realm_military_archers","realm_military_artillery","realm_military_cavalry","realm_military_elite","realm_military_heavy","realm_military_infantry","realm_military_militia","realm_military_mixed","realm_old_claims_many","realm_posture_buildup","realm_posture_defensive","realm_posture_offensive","realm_posture_peace","realm_posture_recovery","realm_purse_growing","realm_purse_shrinking","realm_recovery_clock","realm_relations_cooling","realm_relations_warming","realm_trade_many","realm_trade_none","realm_trade_one","realm_upkeep_falling","realm_upkeep_rising","landmark_ancient_city","landmark_bastion","landmark_desert_pyramid","landmark_end_city","landmark_fortress","landmark_igloo","landmark_jungle_temple","landmark_mineshaft","landmark_ocean_monument","landmark_ocean_ruin","landmark_pillager_outpost","landmark_ruined_portal","landmark_shipwreck","landmark_stronghold","landmark_swamp_hut","landmark_trail_ruins","landmark_trial_chambers","landmark_woodland_mansion","village_biome_badlands","village_biome_cherry","village_biome_coast","village_biome_countryside","village_biome_desert","village_biome_end","village_biome_forest","village_biome_jungle","village_biome_mountains","village_biome_mushroom","village_biome_nether","village_biome_plains","village_biome_prairie","village_biome_river","village_biome_savanna","village_biome_sea","village_biome_snow","village_biome_swamp","village_biome_taiga","village_holding","village_nearby","village_social_bread","village_social_chores","village_social_evening","village_social_home","village_social_market","village_social_neighbours","village_social_road","village_social_travellers","village_weather_clear","village_weather_dry","village_weather_rain","village_weather_snow","village_weather_thunder"};
    private static final String[] EXTRA_THEMES = {"history_contested_hold","history_hard_campaign","history_old_feud","history_trade_turns","history_long_hard_times","village_sentiment_exhausted","village_sentiment_warweary","village_sentiment_recovering","village_sentiment_lean","village_sentiment_wartime","village_sentiment_content","village_sentiment_steady","village_opinion_enemy","village_opinion_hostile","village_opinion_wary","village_opinion_friend","village_opinion_warm"};
    private static final String[] NATURE_THEMES = {
        "nature_wood", "nature_fungal_wood", "nature_leaves", "nature_flower", "nature_greenery", "nature_vines",
        "nature_mushroom", "nature_crop", "nature_stone", "nature_ore",
        "nature_clay", "nature_sand", "nature_craft_wood", "nature_craft_metal",
        "nature_craft_paper", "nature_mob_wildlife", "nature_mob_danger",
        "nature_mob_water", "nature_mob_modded", "nature_mob_crimson_ghost",
        "nature_mob_loot", "nature_biome_named",
        "nature_modded_plant", "nature_modded_material"
    };
    private static final int SAMPLES = 1_500_000;
    private static final int MINIMUM_UNIQUE = 1_000_000;

    public static void main(String[] args) {
        String[] themes = new String[THEMES.length + EXTRA_THEMES.length + NATURE_THEMES.length];
        System.arraycopy(THEMES, 0, themes, 0, THEMES.length);
        System.arraycopy(EXTRA_THEMES, 0, themes, THEMES.length, EXTRA_THEMES.length);
        System.arraycopy(NATURE_THEMES, 0, themes, THEMES.length + EXTRA_THEMES.length,
            NATURE_THEMES.length);
        Set<String> unique = new HashSet<>(SAMPLES * 2);
        int minLength = Integer.MAX_VALUE, maxLength = 0;
        for (int i = 0; i < SAMPLES; i++) {
            String theme = themes[i % themes.length];
            var fact = new ChronicleDialogue.Fact(theme,
                theme.equals("nature_mob_loot") ? "skeleton" : "Grukmar",
                theme.equals("nature_mob_loot") ? "bones" : "to the east",
                theme.startsWith("nature_mob_") ? "crimson ghost"
                    : theme.startsWith("nature_craft_metal") ? "iron"
                    : theme.startsWith("nature_") ? "birch" : "Eastmarch",
                "The recorded public account.", "The recorded trusted account.",
                "orcish", "feudal_monarchy", "iron_legion", "cautious",
                0, ((long)i) * 0x9E3779B97F4A7C15L, "", false);
            String line = ChronicleDialogue.tell(fact);
            if (line.isBlank() || line.contains("{a}") || line.contains("{b}")
                    || line.contains("{h}") || line.contains("{fact}"))
                throw new AssertionError("Invalid " + theme + ": " + line);
            unique.add(line);
            minLength = Math.min(minLength, line.length());
            maxLength = Math.max(maxLength, line.length());
        }
        System.out.println("THEMES=" + themes.length + " SAMPLES=" + SAMPLES
            + " UNIQUE=" + unique.size() + " MIN_LENGTH=" + minLength
            + " MAX_LENGTH=" + maxLength);
        if (unique.size() < MINIMUM_UNIQUE)
            throw new AssertionError("Below one million unique fixed-fact renderings");
        unique.clear();
        for (int i = 0; i < 150_000; i++) {
            String theme = themes[i % themes.length];
            var fact = new ChronicleDialogue.Fact(theme,
                theme.equals("nature_mob_loot") ? "skeleton" : "Grukmar",
                theme.equals("nature_mob_loot") ? "bones" : "to the east",
                theme.startsWith("nature_mob_") ? "crimson ghost"
                    : theme.startsWith("nature_craft_metal") ? "iron"
                    : theme.startsWith("nature_") ? "birch" : "Eastmarch",
                "The recorded public account.", "The recorded trusted account.",
                "orcish", "feudal_monarchy", "iron_legion", "cautious",
                0, ((long)i) * 0x9E3779B97F4A7C15L, "", true);
            String notice = ChronicleDialogue.tell(fact);
            if (notice.isBlank() || notice.contains("{a}") || notice.contains("{fact}"))
                throw new AssertionError("Invalid notice " + theme + ": " + notice);
            unique.add(notice);
        }
        System.out.println("NOTICE_SAMPLES=150000 NOTICE_UNIQUE=" + unique.size());
        if (unique.size() < 15_000)
            throw new AssertionError("Insufficient formal notice variation");
        // Social responses are complete colloquial thoughts, not arbitrary
        // preface/body/ending combinations that inflate counts but repeat the
        // same stock closing every time. Test every familiarity tier.
        unique.clear();
        for (int i = 0; i < 200_000; i++) {
            long seed = ((long)i) * 0x9E3779B97F4A7C15L;
            int tier = i % 7;
            int allowance = tier == 6 ? 0 : tier;
            String refusal = VillageSocialRules.dismissal(
                allowance, allowance*20, tier == 6 ? -90 : 0,
                false, false, tier == 5, seed);
            if (refusal.isBlank() || refusal.contains("A little patience, please")
                    || refusal.contains("Ask your own people instead"))
                throw new AssertionError("Stock or blank social refusal: " + refusal);
            unique.add(refusal);
        }
        System.out.println("SOCIAL_SAMPLES=200000 SOCIAL_UNIQUE=" + unique.size());
        if (unique.size() < 180)
            throw new AssertionError("Too few independent, natural social lines");
        for (int socialState = 0; socialState < 7; socialState++) {
            Set<String> consecutive = new HashSet<>();
            Set<String> beginnings = new HashSet<>();
            Set<String> endings = new HashSet<>();
            long playerAndDay = 0x3F29ABCD72E10944L;
            int allowance = socialState == 6 ? 0 : socialState;
            for (long click = 1; click <= 128; click++) {
                String line = VillageSocialRules.dismissal(
                    allowance, allowance*20, socialState == 6 ? -90 : 0,
                    false, false, socialState == 5, playerAndDay ^ click);
                if (line.contains("I won't keep you long")
                        || line.contains("Ask your own people instead")
                        || line.contains("A little patience, please"))
                    throw new AssertionError("Stale refusal wording: " + line);
                consecutive.add(line);
                beginnings.add(line.substring(0, Math.min(16, line.length())));
                endings.add(line.substring(Math.max(0, line.length() - 26)));
            }
            System.out.println("REFUSAL_STATE=" + socialState
                + " CONSECUTIVE_UNIQUE=" + consecutive.size()
                + " BEGINNINGS=" + beginnings.size()
                + " ENDINGS=" + endings.size());
            if (consecutive.size() < 18 || beginnings.size() < 15 || endings.size() < 15)
                throw new AssertionError("Repetitive complete refusal lines");
        }
        if (VillageSocialRules.newsAllowance(100,false,-100,false,false) != 0
                || VillageSocialRules.newsAllowance(0,false,100,true,false) != 5
                || VillageSocialRules.newsAllowance(100,false,0,false,false) != 3)
            throw new AssertionError("Diplomacy/familiarity allowance regression");
        // The five levels are independent per-conversation probabilities,
        // not limits on the number of distinct stories previously heard.
        for(int allowance=0;allowance<=5;allowance++) {
            int shares=0;
            for(int i=0;i<100_000;i++)
                if(VillageSocialRules.shouldShare(allowance,
                    ((long)i)*0xD1B54A32D192ED03L))shares++;
            double rate=shares/100_000.0;
            System.out.println("SHARE_LEVEL="+allowance+" RATE="+rate);
            if(Math.abs(rate-allowance/5.0)>0.015)
                throw new AssertionError("Wrong conversation news chance at "+allowance+"/5: "+rate);
        }
        // Per-villager answers stay identical through repeated conversations,
        // then rotate on the next Minecraft day without saving villager state.
        java.util.UUID villager=java.util.UUID.fromString("a24b1c0e-99ad-443e-9888-c4f06e7e11a4");
        java.util.UUID visitor=java.util.UUID.fromString("e8c98e7c-0c7e-48c5-8114-74aa6c7d0042");
        String village="minecraft:overworld:17:-4";
        long first=VillageSocialRules.villagerDailySeed(villager,visitor,village,512L);
        if(first!=VillageSocialRules.villagerDailySeed(villager,visitor,village,512L)
                ||first==VillageSocialRules.villagerDailySeed(villager,visitor,village,513L))
            throw new AssertionError("Villager news assignment is not day-stable");
        for(int allowance=0;allowance<=5;allowance++)
            if(VillageSocialRules.newsSlots(allowance)!=allowance*2)
                throw new AssertionError("Incorrect daily village rumor capacity");
        System.out.println("VILLAGER_DAILY_ASSIGNMENT=STABLE RUMOR_CAPACITY=10");
        // Hostility overrides even the highest personal familiarity.
        String enemy=VillageSocialRules.dismissal(0,100,-100,false,false,false,777L);
        if(enemy.isBlank() || VillageSocialRules.shouldShare(0,777L))
            throw new AssertionError("Enemy gossip access regression");
        // Separate fixed-fact nature audit. Modded names and biome names are
        // supplied by the world sampler, never randomly invented in this test.
        Set<String> nature = new HashSet<>();
        for(int i=0;i<200_000;i++) {
            String theme=NATURE_THEMES[i % NATURE_THEMES.length];
            var fact=new ChronicleDialogue.Fact(theme,
                "skeleton", theme.equals("nature_mob_loot")?"bones":"to the east",
                theme.equals("nature_mob_crimson_ghost")?"crimson ghost":"birch",
                "", "", "", "", "", "", 0,
                ((long)i)*0xD1B54A32D192ED03L, "", false);
            String line=ChronicleDialogue.tell(fact);
            if(line.isBlank() || line.contains("{a}") || line.contains("{b}")
                    || line.contains("{h}"))
                throw new AssertionError("Invalid nature line: "+line);
            nature.add(line);
        }
        System.out.println("NATURE_SAMPLES=200000 NATURE_UNIQUE="+nature.size()
            +" NATURE_THEMES="+NATURE_THEMES.length);
        if(nature.size()<100_000)
            throw new AssertionError("Insufficient new nature variation");
        Set<String> kingdomOpinions = new HashSet<>();
        for (int i = 0; i < 5_000; i++) {
            long seed = ((long)i) * 0xD1B54A32D192ED03L;
            String own = VillageSocialRules.ownKingdomOpinion("Westmere",
                i % 6, (i / 6) % 6, seed);
            String other = VillageSocialRules.standingOpinion("Westmere", "Grukmar",
                i % 3 == 0 ? -80 : i % 3 == 1 ? 0 : 80,
                i % 6, (i / 6) % 6, seed);
            if (own.isBlank() || other.isBlank() || other.contains("{k}")
                    || other.contains("{v}"))
                throw new AssertionError("Invalid kingdom opinion");
            kingdomOpinions.add(own);
            kingdomOpinions.add(other);
        }
        System.out.println("PLAYER_KINGDOM_OPINION_UNIQUE=" + kingdomOpinions.size());
        if (kingdomOpinions.size() < 50)
            throw new AssertionError("Insufficient player-kingdom opinion variation");
    }
}
