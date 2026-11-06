package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Once-per-village-day nature sampler. Reads ONLY already-loaded chunks:
 * 48 surface columns, a handful of shallow exposed-rock samples and at most
 * five loaded biome spawn tables. No chunk loads, recipe scans, loot rolls,
 * per-villager memory, entity searches, pathfinding, or world-generation work.
 *
 * A modded creature is named only if its EntityType is genuinely registered
 * in a nearby biome's spawn table. A modded plant/material is named only when
 * its block is observed in a loaded chunk. Craft and drop commentary is limited
 * to conservative, known vanilla mappings; never guess a modded recipe/loot.
 */
final class VillageNatureLore {
    private VillageNatureLore() {}
    private static final int COLUMN_SAMPLES = 48;
    private static final int MAX_OBSERVATIONS = 8;
    private static final int[][] BIOME_OFFSETS = {{0,0},{32,0},{-32,0},{0,32},{0,-32}};
    private static final MobCategory[] CATEGORIES = {
        MobCategory.CREATURE, MobCategory.MONSTER,
        MobCategory.WATER_CREATURE, MobCategory.AMBIENT
    };

    private static VillageLifeLore.Observation observe(String category, String theme,
                                                       String actor, String other, String subject) {
        return new VillageLifeLore.Observation(category,theme,actor,other,subject,"","");
    }

    /** Registry paths are valid identifiers, so use them as safe localized fallbacks. */
    static String readable(String path) {
        String s=path.replace('_',' ').replace('/',' ');
        return s.length()>65?s.substring(0,65):s;
    }

    private static String place(int dx,int dz) {
        if (Math.abs(dx)<16 && Math.abs(dz)<16) return "near the village";
        if (Math.abs(dx)>Math.abs(dz)*2) return dx>0?"to the east":"to the west";
        if (Math.abs(dz)>Math.abs(dx)*2) return dz>0?"to the south":"to the north";
        return dz<0?(dx>0?"to the northeast":"to the northwest")
            :(dx>0?"to the southeast":"to the southwest");
    }

    static String woodSpecies(String path) {
        String p=path.startsWith("stripped_")?path.substring(9):path;
        if(p.endsWith("_log"))return readable(p.substring(0,p.length()-4));
        if(p.endsWith("_wood"))return readable(p.substring(0,p.length()-5));
        if(p.endsWith("_stem"))return readable(p.substring(0,p.length()-5));
        if(p.endsWith("_hyphae"))return readable(p.substring(0,p.length()-7));
        return "";
    }

    /** Only vanilla, reliably obtainable drops; modded drops are never guessed. */
    static String knownVanillaDrop(String entityPath) {
        return switch(entityPath) {
            case "skeleton", "stray", "wither_skeleton" -> "bones";
            case "spider", "cave_spider" -> "string";
            case "zombie", "husk", "drowned" -> "rotten flesh";
            case "creeper" -> "gunpowder";
            case "cow" -> "leather";
            case "sheep" -> "wool"; // Shearing, not a guaranteed death drop.
            case "chicken" -> "feathers";
            case "pig" -> "porkchops";
            case "rabbit" -> "rabbit hide";
            case "slime" -> "slimeballs";
            case "enderman" -> "ender pearls";
            case "blaze" -> "blaze rods";
            default -> "";
        };
    }

    /** Natural plurals for vanilla creature rumours; no guesses for mods. */
    static String vanillaPlural(String p) {
        return switch(p) {
            case "sheep", "fish", "cod", "salmon", "tropical_fish",
                 "pufferfish", "silverfish", "drowned", "bogged" -> readable(p);
            case "enderman" -> "endermen";
            case "fox" -> "foxes";
            case "wolf" -> "wolves";
            case "witch" -> "witches";
            case "blaze" -> "blazes";
            case "squid", "glow_squid" -> readable(p);
            case "stray" -> "strays";
            default -> readable(p) + (p.endsWith("s")?"es":"s");
        };
    }

    private static boolean stone(String p) {
        return switch(p) {
            case "stone", "cobblestone", "granite", "diorite", "andesite",
                 "tuff", "calcite", "basalt", "smooth_basalt", "deepslate",
                 "cobbled_deepslate", "sandstone", "red_sandstone", "blackstone",
                 "netherrack", "end_stone", "dripstone_block" -> true;
            default -> false;
        };
    }

    private static boolean crop(String p) {
        return switch(p) {
            case "wheat", "carrots", "potatoes", "beetroots", "nether_wart",
                 "cocoa", "sweet_berry_bush", "pumpkin_stem", "melon_stem",
                 "attached_pumpkin_stem", "attached_melon_stem" -> true;
            default -> p.endsWith("_crop") || p.endsWith("_crops");
        };
    }

    private static void add(Map<String,VillageLifeLore.Observation> seen,
                            String category,String theme,String actor,String other,String subject) {
        if(subject.isBlank())return;
        // One observation per topic per village/day, so a forest of 50 oak logs
        // does not drown out other plants, animals, or kingdom news.
        seen.putIfAbsent(theme,observe(category,theme,actor,other,subject));
    }

    private static boolean naturalLooking(String path, String... fragments) {
        for(String fragment:fragments)if(path.contains(fragment))return true;
        return false;
    }

    private static void recordBlock(Map<String,VillageLifeLore.Observation> seen,
                                    BlockState state, String direction, boolean exposedMaterial) {
        ResourceLocation id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(id==null || id.getPath().equals("air"))return;
        String p=id.getPath(), name=readable(p);
        if(state.is(BlockTags.LOGS)) {
            if(p.endsWith("_stem") || p.endsWith("_hyphae"))
                add(seen,"Botany","nature_fungal_wood","",direction,name);
            String wood=(p.endsWith("_stem") || p.endsWith("_hyphae"))
                ? "" : woodSpecies(p);
            if(!wood.isBlank()) {
                add(seen,"Botany","nature_wood","",direction,wood);
                // Vanilla logs are known to be craftable into planks. Modded
                // wood may have no recipe, so we do not assume it does.
                if(id.getNamespace().equals("minecraft") && p.endsWith("_log"))
                    add(seen,"Materials","nature_craft_wood","",direction,wood);
            }
        }
        if(state.is(BlockTags.LEAVES) && p.endsWith("_leaves")) {
            String species=p.substring(0,p.length()-7);
            // Vanilla tree leaves reliably identify nearby tree species;
            // unknown modded foliage is admired without assuming timber.
            if(id.getNamespace().equals("minecraft")
                    && !species.contains("azalea"))
                add(seen,"Botany","nature_wood","",direction,readable(species));
            else add(seen,"Botany","nature_leaves","",direction,name);
        }
        if(state.is(BlockTags.FLOWERS) && !p.startsWith("potted_"))
            add(seen,"Botany","nature_flower","",direction,name);
        if(p.equals("vine") || p.endsWith("_vines") || p.endsWith("_vine"))
            add(seen,"Botany","nature_vines","",direction,name);
        if(p.equals("short_grass") || p.equals("tall_grass") || p.equals("fern")
                || p.equals("large_fern") || p.endsWith("_bush") || p.endsWith("_sapling"))
            add(seen,"Botany","nature_greenery","",direction,name);
        if(p.endsWith("_mushroom") || p.equals("red_mushroom") || p.equals("brown_mushroom"))
            add(seen,"Botany","nature_mushroom","",direction,name);
        if(state.is(BlockTags.CROPS) || crop(p))
            add(seen,"Botany","nature_crop","",direction,name);
        if(stone(p) && exposedMaterial)
            add(seen,"Materials","nature_stone","",direction,name);
        if(exposedMaterial && (p.endsWith("_ore") || p.endsWith("_ores"))) {
            add(seen,"Materials","nature_ore","",direction,name);
            if(id.getNamespace().equals("minecraft")) {
                if(p.equals("iron_ore") || p.equals("deepslate_iron_ore"))
                    add(seen,"Materials","nature_craft_metal","",direction,"iron");
                if(p.equals("copper_ore") || p.equals("deepslate_copper_ore"))
                    add(seen,"Materials","nature_craft_metal","",direction,"copper");
                if(p.equals("gold_ore") || p.equals("deepslate_gold_ore"))
                    add(seen,"Materials","nature_craft_metal","",direction,"gold");
            }
        }
        if(p.equals("clay")) add(seen,"Materials","nature_clay","",direction,"clay");
        if(p.equals("sand") || p.equals("red_sand") || p.equals("gravel"))
            add(seen,"Materials","nature_sand","",direction,name);
        if(p.equals("sugar_cane"))
            add(seen,"Materials","nature_craft_paper","",direction,"sugar cane");
        // Unknown modded blocks can still inspire curiosity when they really
        // exist in loaded terrain. Never claim an unverified recipe or drop.
        if(!id.getNamespace().equals("minecraft")
                && !naturalLooking(p,"potted","_stairs","_slab","_wall","_door",
                    "_fence","_sign","_button","_chest","_table","_lantern",
                    "_glass","_bricks","_planks","_carpet")) {
            if(naturalLooking(p,"flower","fern","grass","bush","mushroom",
                    "fungus","reed","root","vine","plant","shrub","bloom",
                    "petal","coral","sapling"))
                add(seen,"Botany","nature_modded_plant","",direction,name);
            else if(exposedMaterial && naturalLooking(p,"stone","rock","crystal",
                    "shale","slate","soil","dirt","sand","clay","gravel",
                    "ore","moss","ice","snow","basalt","marble"))
                add(seen,"Materials","nature_modded_material","",direction,name);
        }
    }

    private static void sampleSurface(ServerLevel level, BlockPos village, SplittableRandom random,
                                      Map<String,VillageLifeLore.Observation> seen) {
        BlockPos.MutableBlockPos at=new BlockPos.MutableBlockPos();
        for(int i=0;i<COLUMN_SAMPLES;i++) {
            int dx=random.nextInt(-80,81), dz=random.nextInt(-80,81);
            int x=village.getX()+dx,z=village.getZ()+dz;
            LevelChunk chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk==null)continue; // Never generate/load terrain for dialogue.
            int surface=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            String direction=place(dx,dz);
            // Leaves and logs can be several blocks above the ground; flowers
            // and crops tend to be at the surface. Read a bounded column only.
            for(int below=-1;below<=10;below++) {
                int y=surface-below;
                if(y<level.getMinBuildHeight() || y>=level.getMaxBuildHeight())continue;
                BlockState state=chunk.getBlockState(at.set(x,y,z));
                ResourceLocation id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                String path=id==null?"":id.getPath();
                boolean visible=below<=1 || ((stone(path) || path.endsWith("_ore"))
                    && exposed(chunk,at,x,y,z));
                recordBlock(seen,state,direction,visible);
            }
            // A handful of subsurface probes can discover exposed ores in a
            // cut hillside or cave, but never claim that hidden ore is known.
            if(i<16)for(int depth:new int[]{12,16,24,32}) {
                int y=surface-depth;
                if(y<level.getMinBuildHeight())continue;
                BlockState state=chunk.getBlockState(at.set(x,y,z));
                ResourceLocation id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                if(id!=null && id.getPath().endsWith("_ore")
                        && exposed(chunk,at,x,y,z)) {
                    add(seen,"Materials","nature_ore","",direction,readable(id.getPath()));
                }
            }
        }
    }

    /** Check for a genuine adjacent air face in this already-loaded chunk. */
    private static boolean exposed(LevelChunk chunk, BlockPos.MutableBlockPos at,
                                   int x,int y,int z) {
        if(chunk.getBlockState(at.set(x,y+1,z)).isAir()
                || chunk.getBlockState(at.set(x,y-1,z)).isAir())return true;
        if((x&15)>0 && chunk.getBlockState(at.set(x-1,y,z)).isAir())return true;
        if((x&15)<15 && chunk.getBlockState(at.set(x+1,y,z)).isAir())return true;
        if((z&15)>0 && chunk.getBlockState(at.set(x,y,z-1)).isAir())return true;
        return (z&15)<15 && chunk.getBlockState(at.set(x,y,z+1)).isAir();
    }

    private static void sampleMobs(ServerLevel level, BlockPos village, SplittableRandom random,
                                   Map<String,VillageLifeLore.Observation> seen) {
        List<VillageLifeLore.Observation> candidates=new ArrayList<>();
        for(int[] offset:BIOME_OFFSETS) {
            int x=village.getX()+offset[0],z=village.getZ()+offset[1];
            if(level.getChunkSource().getChunkNow(x>>4,z>>4)==null)continue;
            BlockPos at=new BlockPos(x,village.getY(),z);
            Biome biome=level.getBiome(at).value();
            String where=place(offset[0],offset[1]);
            for(MobCategory category:CATEGORIES) {
                for(var spawn:biome.getMobSettings().getMobs(category).unwrap()) {
                    EntityType<?> type=spawn.type;
                    ResourceLocation id=BuiltInRegistries.ENTITY_TYPE.getKey(type);
                    if(id==null || id.getPath().equals("player"))continue;
                    String mob=readable(id.getPath());
                    String mobWhere=where;
                    String theme;
                    if(id.getPath().contains("crimson_ghost")) {
                        theme="nature_mob_crimson_ghost";
                        ResourceLocation biomeId=level.getBiome(at).unwrapKey()
                            .map(key->key.location()).orElse(null);
                        if(biomeId!=null && (biomeId.getPath().contains("swamp")
                                ||biomeId.getPath().contains("marsh")
                                ||biomeId.getPath().contains("mangrove")))
                            mobWhere="over the swamp";
                    }
                    else if(!id.getNamespace().equals("minecraft")) theme="nature_mob_modded";
                    else if(category==MobCategory.MONSTER)theme="nature_mob_danger";
                    else if(category==MobCategory.WATER_CREATURE)theme="nature_mob_water";
                    else theme="nature_mob_wildlife";
                    String named=id.getNamespace().equals("minecraft")
                        && !theme.equals("nature_mob_crimson_ghost")
                        ? vanillaPlural(id.getPath()) : mob;
                    candidates.add(observe("Wildlife",theme,"",mobWhere,named));
                    if(id.getNamespace().equals("minecraft")) {
                        String drop=knownVanillaDrop(id.getPath());
                        if(!drop.isBlank())
                            candidates.add(observe("Materials","nature_mob_loot",
                                vanillaPlural(id.getPath()),drop,""));
                    }
                }
            }
        }
        // Randomize which creatures get a story without simulating a spawn.
        // No individual entity state is read or retained.
        for(int i=candidates.size()-1;i>0;i--) {
            int j=random.nextInt(i+1);
            var temp=candidates.get(i);candidates.set(i,candidates.get(j));candidates.set(j,temp);
        }
        for(var observation:candidates)
            seen.putIfAbsent(observation.theme(),observation);
    }

    static List<VillageLifeLore.Observation> daily(ServerLevel level, BlockPos village,
                                                   long day, String villageKey) {
        if(level.getChunkSource().getChunkNow(village.getX()>>4,village.getZ()>>4)==null)
            return List.of();
        SplittableRandom random=new SplittableRandom(
            ((long)villageKey.hashCode()*0xD1B54A32D192ED03L)^day*0x9E3779B97F4A7C15L);
        Map<String,VillageLifeLore.Observation> seen=new LinkedHashMap<>();
        // Names of non-vanilla biomes are safe to tell because the biome is
        // actually loaded and registered; their flora/fauna are not guessed.
        ResourceLocation biomeId=level.getBiome(village).unwrapKey()
            .map(key->key.location()).orElse(null);
        if(biomeId!=null && !biomeId.getNamespace().equals("minecraft"))
            add(seen,"Geography","nature_biome_named","","near the village",readable(biomeId.getPath()));
        sampleSurface(level,village,random,seen);
        sampleMobs(level,village,random,seen);
        List<VillageLifeLore.Observation> observations=new ArrayList<>(seen.values());
        observations.sort(Comparator.comparingLong(o->
            Long.rotateLeft(((long)o.theme().hashCode()<<32)^o.subject().hashCode()
                ^day*0x9E3779B97F4A7C15L,19)));
        if(observations.size()>MAX_OBSERVATIONS)
            return new ArrayList<>(observations.subList(0,MAX_OBSERVATIONS));
        return observations;
    }
}
