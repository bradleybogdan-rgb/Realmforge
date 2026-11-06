package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Village-scale flavour, sampled only on demand. No villagers are ticked, no
 * structures are searched/generated, and no unloaded chunks are requested.
 * Folklore is phrased as personal imagination, never as a false world event.
 */
final class VillageLifeLore {
    private VillageLifeLore() {}

    record Observation(String category, String theme, String actor, String other,
                       String subject, String publicText, String trustedText) {}

    private static Observation observation(String category, String theme, String actor,
                                           String subject) {
        return new Observation(category, theme, actor, "", subject, "", "");
    }

    private static String sampledBiome(ServerLevel level, int x, int z) {
        // Generator climate sampling does not load/generate chunks; used for
        // surrounding countryside even if the player has not explored it.
        var biome = level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(
            QuartPos.fromBlock(x), QuartPos.fromBlock(level.getSeaLevel()),
            QuartPos.fromBlock(z), level.getChunkSource().randomState().sampler());
        return biome.unwrapKey().map(k -> k.location().getPath()).orElse("");
    }

    /** Classify by actual registry path, including common modded biome names. */
    static String landscape(String biome) {
        String b = biome.toLowerCase(Locale.ROOT);
        if (b.contains("prairie") || b.contains("steppe") || b.contains("grassland")) return "prairie";
        if (b.contains("desert")) return "desert";
        if (b.contains("badlands") || b.contains("mesa")) return "badlands";
        if (b.contains("savanna")) return "savanna";
        if (b.contains("plains") || b.contains("meadow")) return "plains";
        if (b.contains("cherry")) return "cherry";
        if (b.contains("jungle") || b.contains("bamboo")) return "jungle";
        if (b.contains("swamp") || b.contains("mangrove") || b.contains("marsh")) return "swamp";
        if (b.contains("snow") || b.contains("frozen") || b.contains("ice_spikes") || b.contains("ice_plains")) return "snow";
        if (b.contains("taiga") || b.contains("pine") || b.contains("spruce")) return "taiga";
        if (b.contains("forest") || b.contains("wood") || b.contains("grove")) return "forest";
        if (b.contains("peak") || b.contains("mountain") || b.contains("slope") || b.contains("hill")) return "mountains";
        if (b.contains("beach") || b.contains("coast") || b.contains("shore")) return "coast";
        if (b.contains("river")) return "river";
        if (b.contains("ocean")) return "sea";
        if (b.contains("mushroom")) return "mushroom";
        if (b.contains("nether") || b.contains("basalt") || b.contains("crimson") || b.contains("warped") || b.contains("soul_sand")) return "nether";
        if (b.contains("end_") || b.equals("the_end")) return "end";
        return "countryside";
    }

    private static String countrysideName(String kind) {
        return switch (kind) {
            case "prairie" -> "prairie";
            case "desert" -> "desert";
            case "badlands" -> "red badlands";
            case "savanna" -> "savanna";
            case "plains" -> "open meadows";
            case "cherry" -> "cherry groves";
            case "jungle" -> "jungle";
            case "swamp" -> "marshlands";
            case "snow" -> "snowfields";
            case "taiga" -> "spruce woods";
            case "forest" -> "woodlands";
            case "mountains" -> "highlands";
            case "coast" -> "coast";
            case "river" -> "river country";
            case "sea" -> "seashore";
            case "mushroom" -> "mushroom fields";
            case "nether" -> "Nether wastes";
            case "end" -> "End islands";
            default -> "far countryside";
        };
    }

    /** Never invent a landmark: inspect only starts in ALREADY LOADED chunks. */
    private static Observation nearbyStructure(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        Set<String> seen = new HashSet<>();
        record Found(String type, int distance) {}
        List<Found> found = new ArrayList<>();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
            if (chunk == null) continue;
            for (var entry : chunk.getAllStarts().entrySet()) {
                StructureStart start = entry.getValue();
                if (start == null || !start.isValid()) continue;
                ResourceLocation id = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getKey(entry.getKey());
                if (id == null || !seen.add(id.toString())) continue;
                String type = structureTheme(id.getPath());
                if (type.isEmpty()) continue; // Ordinary village buildings aren't mysterious ruins.
                int distance = Math.abs(dx) + Math.abs(dz);
                found.add(new Found(type, distance));
            }
        }
        if (found.isEmpty()) return null;
        found.sort(Comparator.comparingInt(Found::distance).thenComparing(Found::type));
        String type = found.get(0).type();
        return observation("Landmarks", "landmark_" + type, "", type.replace('_', ' '));
    }

    static String structureTheme(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.contains("village")) return "";
        if (p.contains("ruined_portal")) return "ruined_portal";
        if (p.contains("desert_pyramid")) return "desert_pyramid";
        if (p.contains("jungle_temple")) return "jungle_temple";
        if (p.contains("ancient_city")) return "ancient_city";
        if (p.contains("trail_ruins")) return "trail_ruins";
        if (p.contains("shipwreck")) return "shipwreck";
        if (p.contains("mineshaft")) return "mineshaft";
        if (p.contains("pillager_outpost")) return "pillager_outpost";
        if (p.contains("woodland_mansion")) return "woodland_mansion";
        if (p.contains("stronghold")) return "stronghold";
        if (p.contains("trial_chambers")) return "trial_chambers";
        if (p.contains("igloo")) return "igloo";
        if (p.contains("swamp_hut")) return "swamp_hut";
        if (p.contains("ocean_ruin")) return "ocean_ruin";
        if (p.contains("monument")) return "ocean_monument";
        if (p.contains("bastion_remnant")) return "bastion";
        if (p.contains("fortress")) return "fortress";
        if (p.contains("end_city")) return "end_city";
        return ""; // Don't invent an interpretation for unknown modded structures.
    }

    private static Observation nearbyHolding(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        NpcKingdomManager.Territory best = null;
        String owner = "";
        double nearest = 512.0;
        for (NpcKingdomManager.Kingdom kingdom : NpcKingdomManager.state(level.getServer()).kingdoms.values()) {
            for (NpcKingdomManager.Territory holding : kingdom.territories) {
                if (!holding.claimed || !dimension.equals(holding.dimension)) continue;
                double distance = Math.hypot((double)holding.x - pos.getX(), (double)holding.z - pos.getZ());
                if (distance < nearest) { nearest = distance; best = holding; owner = kingdom.name; }
            }
        }
        return best == null ? null : observation("Landmarks", "village_holding", owner, best.name);
    }

    /** A few genuine, varied facts about the local countryside, plus everyday small talk. */
    static List<Observation> daily(ServerLevel level, BlockPos pos, long day, String key) {
        SplittableRandom random = new SplittableRandom((long)key.hashCode() * 0x9E3779B97F4A7C15L ^ day);
        String home = landscape(sampledBiome(level, pos.getX(), pos.getZ()));
        List<Observation> result = new ArrayList<>();
        result.add(observation("Local Life", "village_biome_" + home, "", countrysideName(home)));

        // Sample generator biomes, never load distant chunks or simulate travel.
        int[][] offsets = {{256,0},{-256,0},{0,256},{0,-256},{512,0},{-512,0},{0,512},{0,-512}};
        int first = random.nextInt(offsets.length);
        for (int i = 0; i < offsets.length; i++) {
            int[] o = offsets[(first + i) % offsets.length];
            String there = landscape(sampledBiome(level, pos.getX()+o[0], pos.getZ()+o[1]));
            if (!there.equals(home) && !there.equals("countryside") && !there.equals("nether") && !there.equals("end")) {
                result.add(observation("Geography", "village_nearby", "", countrysideName(there)));
                break;
            }
        }

        Observation structure = nearbyStructure(level, pos);
        Observation holding = nearbyHolding(level, pos);
        if (structure != null && (holding == null || random.nextBoolean())) result.add(structure);
        else if (holding != null) result.add(holding);

        String[] social = {"bread", "home", "market", "road", "evening", "chores", "neighbours", "travellers"};
        int a = random.nextInt(social.length);
        int b = (a + 1 + random.nextInt(social.length - 1)) % social.length;
        result.add(observation("Local Life", "village_social_" + social[a], "", ""));
        result.add(observation("Local Life", "village_social_" + social[b], "", ""));
        // Bounded observations of actual loaded blocks and registered biome
        // spawn entries. One shared cache for the village, never a villager.
        result.addAll(VillageNatureLore.daily(level,pos,day,key));
        return result;
    }

    /** Real-time weather is never cached for a full Minecraft day. */
    static Observation weather(ServerLevel level, BlockPos pos) {
        // No ordinary sky or rainfall in Nether/End dimensions.
        if (!level.dimension().location().toString().equals("minecraft:overworld")
                || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
            return null; // Never load an absent bell/meeting-point chunk.
        String theme = "village_weather_clear";
        if (level.isRaining()) {
            Biome.Precipitation precipitation = level.getBiome(pos).value().getPrecipitationAt(pos);
            theme = switch (precipitation) {
                case SNOW -> "village_weather_snow";
                case RAIN -> level.isThundering() ? "village_weather_thunder" : "village_weather_rain";
                case NONE -> "village_weather_dry";
            };
        }
        return observation("Weather", theme, "", "");
    }
}
