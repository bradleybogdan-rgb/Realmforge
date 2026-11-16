package com.bannerclaim.ascendancy.dragonborn;

import by.dragonsurvivalteam.dragonsurvival.common.capability.Capabilities;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.objects.SkinPreset;
import by.dragonsurvivalteam.dragonsurvival.config.ServerConfig;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.DragonBody;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/** Reads Dragon Survival's datapack registries while Realmforge owns the actual mob. */
public final class DragonSurvivalBridge {
    record Skill(String id,int rank,int max,boolean trainable) {}
    record Profile(String species,String age,int percent,String body,List<String> bodies,List<Skill> abilities,int points,
                   int level,int experience,boolean airborne,String hunt,String order) {}
    public static boolean enabled() { return ModList.get().isLoaded("dragonsurvival")&&ModList.get().isLoaded("geckolib"); }
    static DragonCompanion create(EntityType<DragonCompanion> type,Level level) {
        if (enabled()) return SurvivalCompanion.create(type,level);
        return new DragonCompanion(type,level);
    }

    public static void disablePlayerMode() {
        ServerConfig.transformAltar=false;
        ServerConfig.startWithDragonChoice=false;
        ServerConfig.noHumansAllowed=false;
        ServerConfig.allowDragonChoiceFromInventory=false;
    }

    public static void clearPlayerForm(ServerPlayer player) {
        var handler=player.getCapability(Capabilities.DRAGON_CAPABILITY);
        if (handler!=null&&handler.isDragon()) handler.revertToHumanForm(player,true);
    }

    static Holder.Reference<DragonSpecies> species(DragonCompanion dragon) {
        return species(dragon.level(),dragon.survivalSpecies());
    }
    static Holder.Reference<DragonSpecies> species(Level level,String id) {
        var key=ResourceLocation.tryParse(id);
        return key==null||id.isBlank()?null:level.registryAccess().registryOrThrow(DragonSpecies.REGISTRY).getHolder(key).orElse(null);
    }

    static Holder<DragonBody> body(DragonCompanion dragon) {
        var bodies=DragonBody.getBodiesForSpecies(dragon.registryAccess(),species(dragon));
        return bodies.stream().filter(b->key(b).equals(dragon.survivalBody())).findFirst()
                .orElseGet(()->bodies.stream().filter(b->!b.value().noDragonModelRendering()).findFirst().orElseThrow());
    }

    static void appearance(DragonCompanion dragon,String body) {
        appearance(dragon,body,new CompoundTag());
    }

    static void appearance(DragonCompanion dragon,String id,CompoundTag encoded) {
        var species=species(dragon);
        var body=DragonBody.getBodiesForSpecies(dragon.registryAccess(),species).stream()
                .filter(b->key(b).equals(id)&&!b.value().noDragonModelRendering()).findFirst().orElse(null);
        Dragonborn.require(body!=null,"That body is unavailable for this dragon.");
        CompoundTag skin=new CompoundTag();
        if(!encoded.isEmpty()) {
            var preset=new SkinPreset();
            try {
                preset.deserializeNBT(dragon.registryAccess(),encoded,species.key());
                Dragonborn.require(body.value().model().equals(preset.getModel()),"The skin does not match this dragon model.");
                skin=preset.serializeNBT(dragon.registryAccess());
            } catch(RuntimeException invalid) {
                throw new IllegalArgumentException("Dragon Survival could not read this skin preset.");
            }
        }
        dragon.survivalBody(id);
        dragon.survivalSkin(skin);
    }

    static List<String> speciesIds(Level level) {
        return level.registryAccess().registryOrThrow(DragonSpecies.REGISTRY).keySet().stream()
                .map(ResourceLocation::toString).sorted().toList();
    }

    static String nest(DragonCompanion egg) {
        var level=egg.level();
        var base=egg.blockPosition().below();
        var matches=speciesIds(level).stream().filter(id->Direction.Plane.HORIZONTAL.stream().allMatch(direction->{
            var block=level.getBlockState(base.relative(direction));
            return switch(id) {
                case "dragonsurvival:cave_dragon" -> block.is(Blocks.BLACKSTONE);
                case "dragonsurvival:forest_dragon" -> block.is(Blocks.MOSS_BLOCK);
                case "dragonsurvival:sea_dragon" -> block.is(Blocks.PRISMARINE);
                default -> {
                    var type=ResourceLocation.parse(id);
                    yield block.is(TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath(type.getNamespace(),"realmforge_nests/"+type.getPath())));
                }
            };
        })).toList();
        Dragonborn.require(matches.size()==1,"Build a matching nest under the egg: four moss blocks for Forest, blackstone for Cave, or prismarine for Sea. Place them north, south, east and west of the supporting block.");
        return matches.getFirst();
    }

    static void initialize(DragonCompanion dragon,String id,int stage) {
        var species=species(dragon.level(),id);
        Dragonborn.require(species!=null,"Unknown Dragon Survival species: "+id);
        var ages=ages(dragon,species);
        Dragonborn.require(!ages.isEmpty(),"This species has no growth stages.");
        var age=ages.get(Math.min(stage-1,ages.size()-1));
        dragon.survivalSpecies(id);
        dragon.survivalGrowth(age.value().growthRange().min());
        dragon.stage(stage);
    }

    static void advance(DragonCompanion dragon,int ticks) {
        var species=species(dragon);
        if (species==null) return;
        var ages=ages(dragon,species);
        if (ages.isEmpty()) return;
        double growth=dragon.survivalGrowth();
        for (int i=0;i<ages.size();i++) {
            var age=ages.get(i).value();
            if (growth<age.growthRange().max()||i==ages.size()-1) {
                double range=age.growthRange().max()-age.growthRange().min();
                double next=Math.min(ages.getLast().value().growthRange().max(),growth+ticks*range/Math.max(1,age.ticksUntilGrown()));
                if (next!=growth) dragon.survivalGrowth(next);
                for (int j=ages.size()-1;j>=0;j--) if (next>=ages.get(j).value().growthRange().min()) {
                    dragon.stage(Math.min(3,j+1));
                    break;
                }
                return;
            }
        }
    }

    static Profile profile(DragonCompanion dragon,int care) {
        if (dragon==null||species(dragon)==null) return null;
        var species=species(dragon);
        var age=DragonStage.get(species.value().getStages(dragon.registryAccess()),dragon.survivalGrowth());
        return new Profile(key(species),key(age),Math.clamp((int)Math.round(age.value().getProgress(dragon.survivalGrowth())*100),0,100),key(body(dragon)),
                DragonBody.getBodiesForSpecies(dragon.registryAccess(),species).stream().filter(b->!b.value().noDragonModelRendering())
                        .map(DragonSurvivalBridge::key).sorted().toList(),
                species.value().abilities().stream().map(ability->new Skill(key(ability),dragon.skill(key(ability)),
                        companionMax(key(ability),ability.value().getMaxLevel()),supported(key(ability)))).sorted(Comparator.comparing(Skill::id)).toList(),
                points(dragon,care),
                dragon.combatLevel(),dragon.combatXp()%100,dragon.orders.airborne,dragon.orders.hunt,dragon.orders.mode);
    }

    static void train(DragonCompanion dragon,int care,String id) {
        train(dragon,care,id,1);
    }

    static void train(DragonCompanion dragon,int care,String id,int change) {
        var ability=species(dragon).value().abilities().stream().filter(a->key(a).equals(id)).findFirst().orElse(null);
        int rank=dragon.skill(id);
        Dragonborn.require(ability!=null&&supported(id)
                &&(change==1&&rank<companionMax(id,ability.value().getMaxLevel())&&points(dragon,care)>0||change==-1&&rank>0),
                "No available rank or training point.");
        dragon.train(id,change);
    }

    static int points(DragonCompanion dragon,int care) {
        return Math.max(0,dragon.stage()-1+care+dragon.combatLevel()-1-dragon.skillSpend());
    }

    public static boolean supported(String id) {
        return id.endsWith("_athletics")||id.endsWith("_claws_and_teeth")||id.endsWith("_magic")
                ||id.equals("dragonsurvival:sturdy_skin")||DragonCompanionCombat.supported(id);
    }

    static int companionMax(String id,int nativeMax) {
        return DragonCompanionCombat.spin(id)?1:nativeMax;
    }

    private static List<Holder<DragonStage>> ages(DragonCompanion dragon,Holder<DragonSpecies> species) {
        return species.value().getStages(dragon.registryAccess()).stream()
                .sorted(Comparator.comparingDouble(age->age.value().growthRange().min())).toList();
    }

    static String key(Holder<?> holder) { return holder.unwrapKey().map(k->k.location().toString()).orElse(""); }
    private DragonSurvivalBridge() {}
}
