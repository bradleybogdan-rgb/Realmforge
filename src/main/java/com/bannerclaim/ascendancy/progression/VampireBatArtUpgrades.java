package com.bannerclaim.ascendancy.progression;

import java.util.Set;

/**
 * Visible Bat Arts upgrade labels are selected by the one purchased
 * behavioral modifier, never by legacy save IDs. The six permanent
 * augmentation families keep their IDs, ranks and costs for old worlds.
 * This is presentation-only: live effects are implemented by each art.
 */
public final class VampireBatArtUpgrades {
    public record View(String title,String effect) {}
    public static final String SLAM="mod_bat_form__night_dive";
    public static final String SWARM="mod_bat_form__echo_locator";
    public static final String VEIL="mod_bat_form__decoy_flock";

    public static String selected(Set<String> owned) {
        if(owned.contains(SLAM))return SLAM;
        if(owned.contains(SWARM))return SWARM;
        if(owned.contains(VEIL))return VEIL;
        return "";
    }
    public static View display(String modifier,String family) {
        return switch(modifier) {
            case SLAM -> switch(family) {
                case "tempo" -> new View("Kinetic Recovery","Slam's initial recast cooldown −5% per rank.");
                case "economy" -> new View("Predator's Reserve","Slam transformation blood cost −1 per rank.");
                case "reach" -> new View("Predatory Catch","Slam's fly-through grab radius +8% per rank, without expanding its explosion.");
                case "duration" -> new View("Sustained Acceleration","Slam boost lasts +1 second per rank (3–7 seconds).");
                case "force" -> new View("Cataclysmic Impact","Slam collision knockback +5% per rank, scaled by momentum.");
                case "control" -> new View("Wing Steering","Slam gains +8% controlled turning response per rank while keeping heavy inertia.");
                default -> new View("Unknown Augment","Unrecognized Bat Arts tertiary.");
            };
            case SWARM -> switch(family) {
                case "tempo" -> new View("Brood Recovery","Swarm's initial summoning cooldown −5% per rank.");
                case "economy" -> new View("Bloodbound Brood","Initial Swarm blood cost −1 per rank.");
                case "reach" -> new View("Flock Multiplication","Summon +1 loyal flock per rank, from 1 to 5 swarms.");
                case "duration" -> new View("Relentless Bites","Swarm attack interval −1 tick per rank, from 12 to 8 ticks, for sustained harassment.");
                case "force" -> new View("Fang Pressure","Each successful flock bite deals +5% damage per rank; attacks remain weak.");
                case "control" -> new View("Swarm Uplift","Increase flock lifting and defensive wall knockback by +10% per rank.");
                default -> new View("Unknown Augment","Unrecognized Bat Arts tertiary.");
            };
            case VEIL -> switch(family) {
                case "tempo" -> new View("Storm Recovery","Veil's initial activation cooldown −5% per rank. Human/bat toggles remain free.");
                case "economy" -> new View("Storm Offering","Initial Veil blood cost −1 per rank. Human/bat toggles cost nothing.");
                case "reach" -> new View("Outer Winds","Veil's gusts strike harder toward the outer edges, +8% per rank; area stays 32×32 blocks.");
                case "duration" -> new View("Veil Longevity","Veil storm lasts +10 seconds per rank, from 30 to 70 seconds; free bat toggles continue while active.");
                case "force" -> new View("Howling Winds","Veil's 5-tick buffeting impulses are +5% stronger per rank.");
                case "control" -> new View("Lingering Disarray","Veil Blindness and Slowness II linger +5 ticks per rank after the last gust.");
                default -> new View("Unknown Augment","Unrecognized Bat Arts tertiary.");
            };
            default -> switch(family) {
                case "tempo" -> new View("Recovery","Choose Slam, Swarm or Veil to see its recast recovery upgrade.");
                case "economy" -> new View("Blood Offering","Choose a Bat Art to see its initial blood-cost upgrade.");
                case "reach" -> new View("Reach","Choose an art: Slam grab reach, Swarm flock count or Veil outer wind strength.");
                case "duration" -> new View("Duration","Choose an art: Slam boost time, Swarm attack frequency or Veil storm lifetime.");
                case "force" -> new View("Force","Choose an art: Slam collision force, Swarm bite damage or Veil gust strength.");
                case "control" -> new View("Control","Choose an art: Slam steering, Swarm lifting or Veil lingering debuffs.");
                default -> new View("Unknown Augment","Unrecognized Bat Arts tertiary.");
            };
        };
    }
    private VampireBatArtUpgrades() {}
}
