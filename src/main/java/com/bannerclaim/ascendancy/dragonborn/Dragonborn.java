package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ClaimEvents;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.Progress;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-owned progression. All Ledger and command actions pass through the same rules. */
public final class Dragonborn {
    static final int COMPANION_ORDER_RANGE=32;
    public static final String CLASS = "dragonborn";
    private static final Map<UUID, Activity> ACTIVE = new HashMap<>();
    private static final String DESK = "Place a lectern on chiseled stone bricks. Put a decorated pot to its east and west, and a lit campfire within four blocks.";
    private static final List<String> PROPHECY = List.of(
            "The nest lies empty, but the warmth remembers.",
            "Its first breath will come from a mouth that speaks.",
            "It will inherit the wing by measuring the fall.",
            "It will learn the weight of a body before wearing its scales.",
            "At the last hinge, two lives will share a shape.");

    static final class Activity {
        final long[] cooldown = new long[7];
        int memory = -1, memoryStep;
        long memoryEnds;
        int trialsChapter = -1, trialsMod;
        long trialsEnd;
        int rideTicks, restTicks;
        int form, gesture;
        int lift;
        boolean wingInput;
        long wingInputAt;
        long gestureEnd, glideEnd, guardEnd, gripEnd, rushEnd, chargedAt = -100;
        int glideMode;
        Vec3 rush, fold;
        long foldEnd;
        float impact;
        final java.util.Set<Integer> raked = new java.util.HashSet<>();
    }

    public record Desk(String dimension, int x, int y, int z, boolean nearby) {}
    public record View(String primary, String ascendancy, Desk desk, int chapter, int[] evidence,
                       int completed, int[] modulation, int[] refinements, int[] merit, int stage,
                       int care, boolean hasCompanion, boolean companionNearby, boolean staying, int memory, int memoryStep,
                       int trial, int trialMod, boolean transformed, List<String> prophecy,
                       boolean survivalInstalled, DragonSurvivalBridge.Profile follower) {}

    public static View view(ServerPlayer player, Progress progress) {
        DragonResearch s = DragonResearch.load(player);
        Activity a = ACTIVE.get(player.getUUID());
        DragonCompanion companion = dragon(player, s);
        Desk desk = s.desk == null ? null : new Desk(s.dimension, s.desk.getX(), s.desk.getY(), s.desk.getZ(), atDesk(player, s));
        return new View(progress.primary, progress.archetype, desk, s.chapter, s.evidence, s.completed,
                s.modulation, s.refinements, s.merit, s.stage, s.care, s.companion != null,
                companion != null && companion.distanceToSqr(player) <= 36,
                s.staying, a == null ? -1 : a.memory, a == null ? 0 : a.memoryStep, a == null ? -1 : a.trialsChapter,
                a == null ? 0 : a.trialsMod, a != null && a.form != 0,
                java.util.stream.IntStream.range(0, 5).mapToObj(i -> s.completed(i) ? PROPHECY.get(i) : "…").toList(),
                DragonSurvivalBridge.enabled(), DragonSurvivalBridge.enabled()?DragonSurvivalBridge.profile(companion,s.care):null);
    }

    public static String manage(ServerPlayer p, String op, String value, int choice) {
        Progress progress = Progress.load(p);
        if (op.equals("choose")) {
            require(progress.primary.isBlank(), "Your primary calling is already bound.");
            progress.primary = CLASS;
            progress.save(p);
            ProgressSync.send(p);
            return DESK;
        }
        require(CLASS.equals(progress.primary) && p.isAlive() && !p.isSpectator(), "Awaken as Dragonborn to use the Codex.");
        DragonResearch s = DragonResearch.load(p);
        DragonCompanion loaded=dragon(p,s);
        if (loaded!=null) s.stage=loaded.stage();
        Activity a = ACTIVE.computeIfAbsent(p.getUUID(), key -> new Activity());
        int chapter = s.chapter;
        String message = switch (op) {
            case "anchor" -> {
                BlockPos pos = aim(p);
                require(isDesk(p.serverLevel(), pos), DESK);
                s.desk = pos;
                s.dimension = dimension(p);
                a.memory = -1;
                yield "Research desk established. Sneak-right-click survey targets or use /ascendancy dragon survey.";
            }
            case "chapter" -> {
                s.chapter = DragonCodex.chapter(value);
                yield "Expedition opened: " + DragonCodex.CHAPTERS.get(s.chapter).title() + ".";
            }
            case "survey" -> survey(p, s, aim(p));
            case "memory" -> {
                chapter = DragonCodex.chapter(value);
                require(atDesk(p, s), "Stand within eight blocks of your lit research desk.");
                require(s.evidence[chapter] == 7 && !s.completed(chapter), "Collect the three field impressions for this plate first.");
                s.chapter = chapter;
                a.memory = chapter;
                a.memoryStep = 0;
                a.memoryEnds = now(p) + 20 * 180;
                cue(p, SoundEvents.AMETHYST_BLOCK_RESONATE, .7f, .7f);
                yield "Leave the Ledger. Follow the three moving impressions around the desk to reconstruct the memory.";
            }
            case "seal" -> {
                require(atDesk(p, s), "Return to the lit research desk to assemble the plate.");
                require(s.evidence[chapter] == 7 && !s.completed(chapter), "This plate needs three field impressions.");
                require(a.memory == chapter && a.memoryStep == 3 && now(p) < a.memoryEnds, "Walk the memory at the research desk first.");
                require(DragonCodex.SOLUTIONS.get(chapter).equals(value), "The pieces bind in another order. Read their inscriptions.");
                s.completed |= 1 << chapter;
                a.memory = -1;
                progress.unlocked.add(DragonCodex.CHAPTERS.get(chapter).key());
                progress.save(p);
                ProgressSync.send(p);
                cue(p, DragonSounds.PLATE, .88f, .88f + .045f * chapter);
                p.serverLevel().sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY() + 1, p.getZ(), 35, .6, .8, .6, .2);
                yield DragonCodex.CHAPTERS.get(chapter).gift() + " awakened. Equip it through the ability wheel.";
            }
            case "trial" -> {
                chapter = DragonCodex.chapter(value);
                require(atDesk(p, s) && s.completed(chapter), "Begin the field trial for a reconstructed plate at your desk.");
                require(choice >= 1 && choice <= 3 && s.modulation[chapter] != choice, "Select a different interpretation.");
                a.trialsChapter = chapter;
                a.trialsMod = choice;
                a.trialsEnd = now(p) + 20 * 600;
                a.rideTicks = a.restTicks = 0;
                yield "Trial active for ten minutes: " + DragonCodex.CHAPTERS.get(chapter).modulations().get(choice - 1).trial();
            }
            case "refine" -> {
                chapter = DragonCodex.chapter(value);
                require(atDesk(p, s) && s.modulation[chapter] > 0, "Refine a proved interpretation at the desk.");
                require(choice >= 0 && choice < 6 && s.refinement(chapter, choice) == 0 && s.merit[chapter] >= 2,
                        "This refinement requires two unspent practice marks.");
                s.refinements[chapter] |= 1 << s.refinementBit(chapter, choice);
                s.merit[chapter] -= 2;
                cue(p, SoundEvents.SMITHING_TABLE_USE, .8f, 1.35f);
                yield "Engraved " + DragonCodex.REFINEMENT_NAMES.get(chapter).get(s.modulation[chapter] - 1).get(choice) + ".";
            }
            case "egg" -> createEgg(p, s);
            case "care" -> care(p, s, dragon(p, s));
            case "customize_native","train_native" -> {
                require(editorCompanion(p,loaded),"Bring your hatched Dragon Survival companion within six blocks.");
                DragonPackets.open(p,loaded,op.equals("customize_native")?DragonPackets.Menu.CUSTOMIZE:DragonPackets.Menu.TRAIN,s.care);
                yield "Opening Dragon Survival.";
            }
            case "appearance" -> {
                require(DragonSurvivalBridge.enabled()&&loaded!=null&&loaded.distanceToSqr(p)<=36&&!loaded.survivalSpecies().isBlank(),
                        "Bring a hatched Dragon Survival companion within six blocks.");
                DragonSurvivalBridge.appearance(loaded,value);
                yield "Companion appearance saved.";
            }
            case "train" -> {
                require(DragonSurvivalBridge.enabled()&&loaded!=null&&loaded.distanceToSqr(p)<=36&&!loaded.survivalSpecies().isBlank(),
                        "Bring your Dragon Survival companion within six blocks.");
                DragonSurvivalBridge.train(loaded,s.care,value);
                yield "Companion training saved.";
            }
            case "fly","land","follow","hold","hunt" -> {
                require(loaded!=null&&loaded.stage()>0&&loaded.distanceToSqr(p)<=256*256,"A hatched companion must be in command range.");
                require(!java.util.Set.of("fly","land","hunt").contains(op)||loaded.stage()==3,"Flight and hunting require an adult dragon.");
                if(op.equals("hunt")) require(java.util.Set.of("enemies","neutral","both").contains(value),"Choose enemies, neutral or both.");
                if(op.equals("fly")||op.equals("hunt")) require(!loaded.isVehicle(),"Dismount before giving a flight order.");
                loaded.orders.command(loaded,op,loaded.blockPosition(),value);
                s.staying=!op.equals("follow");
                yield "Companion order: "+op+(op.equals("hunt")?" "+value: "")+".";
            }
            case "stay" -> call(p, s, a, true);
            case "call" -> call(p, s, a, false);
            case "bond" -> {
                require(progress.archetype.isBlank(), "Your dragon bloodline is already bound.");
                DragonCompanion companion = dragon(p, s);
                require(atDesk(p, s) && s.completed == 31 && s.stage == 3 && s.care >= 3
                                && companion != null && companion.distanceToSqr(p) <= 36,
                        "Reconstruct all five plates, complete three adult bond activities, and bring your dragon to your desk.");
                var form = DragonCodex.FORMS.get(DragonCodex.form(value));
                progress.archetype = form.key();
                progress.unlocked.add("dragon_shift");
                progress.unlocked.add("dragon_bloodline");
                progress.save(p);
                ProgressSync.send(p);
                cue(p, DragonSounds.BOND, .9f, .9f);
                yield "Your soul bond awakened " + form.name() + ". Equip Greater Shape and Bloodline Gift in the ability wheel.";
            }
            default -> throw new IllegalArgumentException("Use anchor, chapter, survey, memory, seal, trial, refine, egg, care, call, stay or bond.");
        };
        s.save(p);
        return message;
    }

    private static String survey(ServerPlayer p, DragonResearch s, BlockPos target) {
        require(s.desk != null, DESK);
        require(!s.completed(s.chapter), "That expedition is complete. Turn to another plate.");
        require(!dimension(p).equals(s.dimension) || !s.desk.closerThan(target, 24), "Record this impression at least 24 blocks from your desk.");
        ServerLevel level = p.serverLevel();
        var block = level.getBlockState(target);
        int available = switch (s.chapter) {
            case 0 -> (block.is(Blocks.BONE_BLOCK) && target.getY() < 40 ? 1 : 0)
                    | (block.is(Blocks.DECORATED_POT) ? 2 : 0)
                    | (litFire(level, target) && level.canSeeSky(target.above()) ? 4 : 0);
            case 1 -> (block.is(Blocks.LAVA) ? 1 : 0)
                    | (block.is(Blocks.BLAST_FURNACE) && block.getValue(BlockStateProperties.LIT) ? 2 : 0)
                    | (block.is(Blocks.MAGMA_BLOCK) && level.dimension() == Level.NETHER ? 4 : 0);
            case 2 -> (target.getY() >= 125 && level.canSeeSky(target.above()) ? 1 : 0)
                    | (around(level, target, 5, q -> level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)
                            && !level.getFluidState(q).isSource()) ? 2 : 0)
                    | (level.canSeeSky(p.blockPosition()) && drop(level, p.blockPosition()) ? 4 : 0);
            case 3 -> (block.is(Blocks.DEEPSLATE) && target.getY() < 0 ? 1 : 0)
                    | (block.is(Blocks.POINTED_DRIPSTONE) ? 2 : 0)
                    | (block.is(Blocks.OBSIDIAN) && nearWater(level, target) ? 4 : 0);
            default -> (block.is(BlockTags.LOGS) && around(level, target, 5, q -> level.getBlockState(q).is(BlockTags.LEAVES)) ? 1 : 0)
                    | (wall(level, target) ? 2 : 0)
                    | (block.is(Blocks.ANCIENT_DEBRIS) && level.dimension() == Level.NETHER ? 4 : 0);
        };
        int fresh = available & ~s.evidence[s.chapter];
        var plate = DragonCodex.CHAPTERS.get(s.chapter);
        require(fresh != 0, s.evidence[s.chapter] == 7 ? "Return to your desk to enter this plate’s memory."
                : plate.surveys().get(Integer.numberOfTrailingZeros(~s.evidence[s.chapter] & 7)));
        s.evidence[s.chapter] |= fresh;
        cue(p, SoundEvents.BRUSH_GENERIC, .9f, 1.15f);
        level.sendParticles(ParticleTypes.GLOW, target.getX() + .5, target.getY() + 1.05, target.getZ() + .5, 14, .4, .25, .4, .08);
        return plate.title() + " · " + Integer.bitCount(s.evidence[s.chapter]) + "/3 field impressions.";
    }

    public static boolean interactBlock(ServerPlayer p, BlockPos pos) {
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !CLASS.equals(Progress.load(p).primary)) return false;
        DragonResearch s = DragonResearch.load(p);
        try {
            String message;
            if (isDesk(p.serverLevel(), pos)) {
                if (!pos.equals(s.desk) || !dimension(p).equals(s.dimension)) message = manage(p, "anchor", "", 0);
                else if (ClaimEvents.openDragonCodex(p)) return true;
                else if (DragonCodexNetwork.send(p)) return true;
                else message = "Codex: /ascendancy tree. Use /ascendancy dragon to work at the desk.";
            } else {
                if (s.desk == null || atDesk(p, s) || s.completed(s.chapter)) return false;
                message = survey(p, s, pos);
                s.save(p);
            }
            tell(p, message);
        } catch (IllegalArgumentException denied) {
            tell(p, denied.getMessage());
        }
        return true;
    }

    private static String createEgg(ServerPlayer p, DragonResearch s) {
        require(atDesk(p, s) && s.completed(0), "Reconstruct The Empty Nest and return to your desk.");
        require(s.companion == null, "Your reconstructed dragon already exists. Return to where you left it.");
        var egg = DragonEntities.COMPANION.get().create(p.serverLevel());
        require(egg != null, "The cradle could not form.");
        egg.keeper(p.getUUID());
        BlockPos ahead = BlockPos.containing(p.position().add(p.getLookAngle().multiply(1.4, 0, 1.4)));
        boolean placed = false;
        for (BlockPos candidate : BlockPos.withinManhattan(ahead, 2, 1, 2)) {
            if (candidate.equals(p.blockPosition()) || !p.serverLevel().getBlockState(candidate.below()).isFaceSturdy(p.level(), candidate.below(), Direction.UP))
                continue;
            Vec3 opening = Vec3.atBottomCenterOf(candidate);
            egg.moveTo(opening.x, opening.y, opening.z, p.getYRot(), 0);
            if (p.serverLevel().noCollision(egg)) { placed = p.serverLevel().addFreshEntity(egg); break; }
        }
        require(placed, "Clear a patch of solid floor by the desk for the egg.");
        s.companion = egg.getUUID();
        s.companionDimension = dimension(p);
        s.stage = s.care = 0;
        s.nextCare = now(p) + 200;
        s.staying = true;
        cue(p, SoundEvents.TURTLE_EGG_CRACK, 1, .63f);
        return "The first egg is warm. Let it settle for ten seconds, then tend it with a bone beside the desk.";
    }

    static void interact(ServerPlayer p, DragonCompanion entity) {
        DragonResearch s = DragonResearch.load(p);
        if (!CLASS.equals(Progress.load(p).primary) || !entity.getUUID().equals(s.companion)) return;
        try {
            s.stage=entity.stage();
            if (s.stage < 3 || p.isShiftKeyDown() || p.getMainHandItem().is(Items.COOKED_BEEF)) tell(p, care(p, s, entity));
            else if (entity.orders.airborne) tell(p,"Order the dragon to land before mounting.");
            else {
                entity.orders.command(entity,"follow",entity.blockPosition(),"off");
                if (p.startRiding(entity)) tell(p, "Use movement keys to ride. Sneak to dismount.");
            }
            s.save(p);
        } catch (IllegalArgumentException denied) {
            tell(p, denied.getMessage());
        }
    }

    private static String care(ServerPlayer p, DragonResearch s, DragonCompanion dragon) {
        require(dragon != null && dragon.distanceToSqr(p) <= 36, "Bring your dragon within six blocks.");
        require(now(p) >= s.nextCare, "Give your dragon a moment between care activities.");
        ItemStack held = p.getMainHandItem();
        if (s.stage < 3) {
            boolean hatching=s.stage==0;
            require(s.stage != 0 || atDesk(p, s), "Keep the egg at a lit research desk until it hatches.");
            boolean survival=DragonSurvivalBridge.enabled();
            String species=survival&&s.stage==0 ? DragonSurvivalBridge.nest(dragon) : "";
            var needed = s.stage == 0 ? Items.BONE : s.stage == 1 ? Items.COD : Items.BEEF;
            require(held.is(needed), "Hold " + needed.getDescription().getString() + " in your main hand.");
            if (!p.getAbilities().instabuild) held.shrink(1);
            if (survival&&s.stage==0) DragonSurvivalBridge.initialize(dragon,species,1);
            else if (survival) DragonSurvivalBridge.advance(dragon,s.stage==1?12000:24000);
            else dragon.stage(s.stage+1);
            s.stage=dragon.stage();
            if(hatching&&s.staying)dragon.orders.command(dragon,"hold",dragon.blockPosition(),"off");
            dragon.heal(10);
            if (hatching) dragon.animateHatchling(DragonCompanion.HATCH);
            else if (!survival&&s.stage==2) dragon.animateHatchling(DragonCompanion.FEED);
            if (hatching) {
                var shell = new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.EGG));
                p.serverLevel().sendParticles(shell, dragon.getX(), dragon.getY() + .32, dragon.getZ(), 22, .28, .24, .28, .11);
            }
            s.nextCare = now(p) + 600;
            cue(p, hatching ? SoundEvents.TURTLE_EGG_HATCH : SoundEvents.SNIFFER_HAPPY, 1, .8f);
            if (survival) return species.isEmpty()?"Your companion grows with time. Feeding accelerates its current growth stage."
                    :"The nest hatched a "+species+".";
            return switch (s.stage) {
                case 1 -> "It hatched. In thirty seconds feed the hatchling raw cod.";
                case 2 -> "The fledgling is growing. In thirty seconds feed it raw beef.";
                default -> "Your dragon is ready to ride. Build the bond by resting beside a fire, surveying under open sky, and sharing food.";
            };
        }
        if (s.care == 3) {
            require(held.is(Items.COOKED_BEEF), "Share a cooked steak to feed your adult dragon.");
            if (!p.getAbilities().instabuild) held.shrink(1);
            dragon.heal(12);
            s.nextCare = now(p) + 300;
            return "Your dragon eats and recovers.";
        }
        if (s.care == 0) require(around(p.serverLevel(), p.blockPosition(), 4, q -> litFire(p.serverLevel(), q)),
                "First bond activity: rest with your adult dragon by a lit campfire.");
        else if (s.care == 1) require(p.serverLevel().canSeeSky(p.blockPosition()) && s.desk != null
                        && (!s.dimension.equals(dimension(p)) || !s.desk.closerThan(p.blockPosition(), 32)),
                "Second bond activity: take your dragon out under open sky at least 32 blocks from the desk.");
        else {
            require(held.is(Items.COOKED_BEEF), "Third bond activity: share a cooked steak.");
            if (!p.getAbilities().instabuild) held.shrink(1);
        }
        s.care = Math.min(3, s.care + 1);
        s.nextCare = now(p) + 300;
        dragon.heal(12);
        cue(p, SoundEvents.SNIFFER_HAPPY, .85f, .76f);
        return "Bond activity completed · " + s.care + "/3.";
    }

    private static String call(ServerPlayer p, DragonResearch s, Activity a, boolean stay) {
        DragonCompanion dragon = dragon(p, s);
        require(dragon != null && s.stage > 0 && dragon.distanceToSqr(p) <= Math.pow(24 + 8 * s.refinement(0, 0), 2),
                "Your dragon is outside calling range.");
        if (!stay && dragon.distanceToSqr(p) >= 25) prove(p, s, a, 0, 2);
        s.staying = stay;
        dragon.orders.command(dragon,stay?"hold":"follow",dragon.blockPosition(),"off");
        if (!stay) {
            if (s.stage == 1 && dragon.hatchlingActionAge() >= 36) dragon.animateHatchling(DragonCompanion.GREET);
            dragon.getNavigation().moveTo(p, mode(a, s, 0) == 2 ? 1.7 : 1.15);
        }
        cue(p, DragonSounds.CALL, .65f, 1.08f);
        return stay ? "Your dragon settles in place." : "Your dragon follows your call.";
    }

    public static String cast(ServerPlayer p, String key) {
        Progress progress = Progress.load(p);
        if (!CLASS.equals(progress.primary) || !progress.unlocked.contains(key) || p.isSpectator() || !p.isAlive())
            return "Reconstruct that plate in the Codex first.";
        Activity a = ACTIVE.computeIfAbsent(p.getUUID(), id -> new Activity());
        DragonResearch s = DragonResearch.load(p);
        try {
            String message = DragonPowers.cast(p, s, a, key, progress.archetype);
            s.save(p);
            return message;
        } catch (IllegalArgumentException denied) {
            return denied.getMessage();
        }
    }

    static int mode(Activity a, DragonResearch s, int chapter) {
        return a.trialsChapter == chapter ? a.trialsMod : s.modulation[chapter];
    }

    static void prove(ServerPlayer p, DragonResearch s, Activity a, int chapter, int mod) {
        if (a.trialsChapter != chapter || a.trialsMod != mod || now(p) >= a.trialsEnd) return;
        s.modulation[chapter] = mod;
        a.trialsChapter = -1;
        cue(p, SoundEvents.PLAYER_LEVELUP, .65f, .8f);
        tell(p, DragonCodex.CHAPTERS.get(chapter).modulations().get(mod - 1).name() + " proved.");
    }

    static void practice(ServerPlayer p, DragonResearch s, int chapter) {
        if (s.modulation[chapter] > 0) s.merit[chapter] = Math.min(12, s.merit[chapter] + 1);
    }

    static void riding(ServerPlayer p, DragonResearch s) {
        Activity a = ACTIVE.get(p.getUUID());
        if (a == null || mode(a, s, 0) != 1 || p.getVehicle().getDeltaMovement().horizontalDistance() < .025) return;
        if (++a.rideTicks >= 240) {
            a.rideTicks = 0;
            prove(p, s, a, 0, 1);
            practice(p, s, 0);
            s.save(p);
        }
    }

    public static void tick(ServerPlayer p) {
        Activity a = ACTIVE.get(p.getUUID());
        if (a == null) return;
        long now = now(p);
        if (a.trialsChapter >= 0 && now >= a.trialsEnd) {
            a.trialsChapter = -1;
            tell(p, "Your field trial has closed. Begin it again at the desk.");
        }
        if (a.memory >= 0 && (now >= a.memoryEnds || p.tickCount % 5 == 0)) {
            DragonResearch s = DragonResearch.load(p);
            if (now >= a.memoryEnds || !atDesk(p, s)) a.memory = -1;
            else if (a.memoryStep < 3) {
                double angle = (a.memoryStep * 120 + a.memory * 24) * Math.PI / 180;
                Vec3 point = Vec3.atBottomCenterOf(s.desk).add(Math.cos(angle) * 3, .5, Math.sin(angle) * 3);
                p.serverLevel().sendParticles(p, ParticleTypes.WAX_ON, false, point.x, point.y + .55, point.z, 10, .26, .55, .26, .04);
                if (p.position().subtract(point).horizontalDistanceSqr() <= 2.3 && Math.abs(p.getY() - point.y) <= 2) {
                    int fragment = DragonCodex.SOLUTIONS.get(a.memory).charAt(a.memoryStep++) - '0';
                    cue(p, SoundEvents.AMETHYST_BLOCK_CHIME, .75f, .8f + .19f * a.memoryStep);
                    tell(p, a.memoryStep == 3 ? "Memory restored. Open the Codex and assemble the plate."
                            : "Recovered impression: " + DragonCodex.CHAPTERS.get(a.memory).fragments().get(fragment).name());
                }
            }
        }
        if (a.trialsChapter == 0 && a.trialsMod == 3 && p.tickCount % 10 == 0) {
            DragonResearch s = DragonResearch.load(p);
            DragonCompanion dragon = dragon(p, s);
            if (dragon != null && s.staying && s.stage == 3 && dragon.distanceToSqr(p) < 25 && p.getVehicle() == null) {
                if (++a.restTicks >= 24) {
                    prove(p, s, a, 0, 3);
                    practice(p, s, 0);
                    s.save(p);
                }
            } else a.restTicks = 0;
        }
        DragonPowers.tick(p, a, now);
    }

    static void companionDied(ServerLevel level, UUID keeper, UUID dead) {
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(keeper);
        if (owner == null) DragonLosses.get(level).record(keeper, dead);
        else lose(owner, dead);
    }

    public static void login(ServerPlayer player) {
        UUID death = DragonLosses.get(player.serverLevel()).take(player.getUUID());
        if (death != null) lose(player, death);
        if (DragonResearch.load(player).modulation[0] == 1) ACTIVE.computeIfAbsent(player.getUUID(), id -> new Activity());
    }

    static void lose(ServerPlayer p, UUID dead) {
        DragonResearch s = DragonResearch.load(p);
        if (!dead.equals(s.companion)) return;
        s.companion = null;
        s.stage = s.care = 0;
        s.save(p);
        tell(p, "Your dragon has died. The Codex preserves the nest pattern.");
    }

    static DragonCompanion dragon(ServerPlayer p, DragonResearch s) {
        if (s.companion == null || !dimension(p).equals(s.companionDimension)) return null;
        return p.serverLevel().getEntity(s.companion) instanceof DragonCompanion dragon && dragon.isAlive() && dragon.belongsTo(p.getUUID()) ? dragon : null;
    }

    public static DragonCompanion loadedCompanion(ServerPlayer owner) {
        var dragon=dragon(owner,DragonResearch.load(owner));
        return dragon;
    }

    private static boolean editorCompanion(ServerPlayer player, DragonCompanion dragon) {
        return DragonSurvivalBridge.enabled() && player.isAlive() && !player.isSpectator() && dragon!=null
                && dragon.stage()>0 && dragon.distanceToSqr(player)<=36 && DragonSurvivalBridge.species(dragon)!=null;
    }

    static void saveAppearance(ServerPlayer player, DragonPackets.SaveAppearance packet) {
        var dragon=dragon(player,DragonResearch.load(player));
        if (!editorCompanion(player,dragon) || dragon.getId()!=packet.entity() || !dragon.getUUID().equals(packet.dragon())) {
            tell(player,"Bring your hatched companion within six blocks to save its appearance.");
            return;
        }
        try {
            DragonSurvivalBridge.appearance(dragon,packet.body(),packet.skin()==null?new net.minecraft.nbt.CompoundTag():packet.skin());
            tell(player,"Companion appearance saved.");
        } catch(IllegalArgumentException denied) {
            tell(player,denied.getMessage());
        }
    }

    static void trainCompanion(ServerPlayer player, DragonPackets.TrainingRank packet) {
        var research=DragonResearch.load(player);
        var dragon=dragon(player,research);
        if (!editorCompanion(player,dragon) || dragon.getId()!=packet.entity() || !dragon.getUUID().equals(packet.dragon())) {
            tell(player,"Bring your hatched companion within six blocks to train it.");
            return;
        }
        try {
            DragonSurvivalBridge.train(dragon,research.care,packet.ability(),packet.increase()?1:-1);
        } catch(IllegalArgumentException denied) {
            tell(player,denied.getMessage());
        }
        DragonPackets.open(player,dragon,DragonPackets.Menu.REFRESH_TRAINING,research.care);
    }

    static void companionOrder(ServerPlayer player, int entityId, DragonPackets.CompanionAction action) {
        if (!DragonGameplayV21.order(player, entityId, action)) {
            rf$originalCompanionOrder(player, entityId, action);
        }
    }

    private static void rf$originalCompanionOrder(ServerPlayer player, int entityId, DragonPackets.CompanionAction action) {
        var research = DragonResearch.load(player);
        var dragon = dragon(player, research);
        if (dragon == null || dragon.getId() != entityId || dragon.stage() == 0 || !player.isAlive()
                || player.isSpectator() || dragon.distanceToSqr(player) > COMPANION_ORDER_RANGE*COMPANION_ORDER_RANGE
                || !player.hasLineOfSight(dragon) || dragon.isVehicle()) return;
        if (action == DragonPackets.CompanionAction.MOUNT) {
            if (dragon.stage() == 3 && dragon.distanceToSqr(player)<=36
                    && player.getMainHandItem().isEmpty() && !player.isShiftKeyDown()) interact(player, dragon);
            return;
        }
        if (dragon.stage() < 3 && action != DragonPackets.CompanionAction.FOLLOW && action != DragonPackets.CompanionAction.STAY) return;
        research.stage=dragon.stage();
        if (action==DragonPackets.CompanionAction.FOLLOW || action==DragonPackets.CompanionAction.STAY) {
            var activity=ACTIVE.computeIfAbsent(player.getUUID(),key->new Activity());
            try {
                tell(player,call(player,research,activity,action==DragonPackets.CompanionAction.STAY));
            } catch (IllegalArgumentException denied) {
                tell(player,denied.getMessage());
                return;
            }
        } else {
            dragon.orders.command(dragon, action.command, dragon.blockPosition(), action.hunt);
            research.staying=true;
            tell(player,"Dragon order: "+action.label+".");
        }
        research.save(player);
    }

    public static boolean commandRegiment(ServerPlayer player,UUID regiment,String action,BlockPos destination) {
        var research = DragonResearch.load(player);
        if(!regiment.equals(research.companion))return false;
        var dragon=dragon(player,research);
        if(!player.isAlive()||player.isSpectator()||dragon==null||dragon.isVehicle()
                ||dragon.distanceToSqr(player)>256*256){
            tell(player,"Dismount and bring your dragon into command range.");
            return true;
        }
        int modifiers=action.indexOf('@');
        String verb=modifiers<0?action:action.substring(0,modifiers);
        var orders=dragon.orders;
        BlockPos here=dragon.blockPosition();
        if(dragon.stage()==0){
            tell(player,"The egg must hatch before it can take orders.");
            return true;
        }
        if(verb.equals("dragon_follow")){
            orders.command(dragon,"follow",here,"off");
            research.staying=false;
            research.save(player);
            tell(player,"Your dragon follows you. Regiment orders cleared.");
            return true;
        }
        if(!research.staying&&!verb.equals("hold")&&!verb.equals("behavior_hold")){
            tell(player,"Set your dragon to Stay before issuing regiment orders.");
            return true;
        }
        if((verb.equals("dragon_fly")||verb.equals("dragon_land")||verb.startsWith("dragon_hunt_"))&&dragon.stage()<3){
            tell(player,"Flight and hunting require an adult dragon.");
            return true;
        }
        if(java.util.Set.of("move","attack_move","queue","patrol_close").contains(verb)){
            var level=player.serverLevel();
            if(level.isOutsideBuildHeight(destination)||!level.hasChunkAt(destination)
                    ||!level.getWorldBorder().isWithinBounds(destination)||destination.distSqr(player.blockPosition())>256*256){
                tell(player,"Choose a loaded destination within 256 blocks.");
                return true;
            }
            if(verb.equals("queue")&&!orders.queueWaypoint(dragon,destination)
                    ||verb.equals("patrol_close")&&!orders.closeRoute(dragon,destination)){
                tell(player,"Cannot queue waypoint or close patrol loop at this position.");
                return true;
            }
            if(verb.equals("move")||verb.equals("attack_move"))orders.command(dragon,verb,destination,"off");
        } else switch(verb) {
            case "hold","behavior_hold","reform","regroup" -> {
                orders.command(dragon,"hold",here,"off");
                research.staying=true;
            }
            case "behavior_defensive","peace" -> {
                orders.hunt="off";
                dragon.setTarget(null);
            }
            case "behavior_offensive","attack" -> {
                if(orders.mode.equals("follow"))orders.command(dragon,"hold",here,"off");
                orders.hunt="enemies";
            }
            case "dragon_fly","dragon_land" -> {
                orders.command(dragon,verb.substring("dragon_".length()),here,"off");
            }
            case "dragon_hunt_enemies","dragon_hunt_neutral","dragon_hunt_both" -> {
                orders.command(dragon,"hunt",here,verb.substring("dragon_hunt_".length()));
            }
            default -> { return true; } // Troop geometry does not apply to a single dragon.
        }
        research.save(player);
        tell(player,"Dragon regiment: "+verb.replaceFirst("^dragon_","").replace('_',' ')+".");
        return true;
    }

    public static String regimentName(DragonCompanion dragon) {
        return "Dragon "+dragon.getUUID().toString().substring(0,8);
    }
    public static String regimentGrowth(DragonCompanion dragon) {
        return switch(dragon.stage()){
            case 0 -> "Dragon egg";
            case 1 -> "Hatchling dragon";
            case 2 -> "Fledgling dragon";
            default -> "Adult dragon";
        };
    }

    public static boolean regimentOrder(ServerPlayer player,com.bannerclaim.PatrolPacket order) {
        DragonCompanion dragon=loadedCompanion(player);
        if(dragon==null||!regimentName(dragon).equals(order.name().trim())) return false;
        String action=order.action();
        if(java.util.Set.of("behavior_hold","behavior_defensive","behavior_offensive").contains(action)) {
            return commandRegiment(player,dragon.getUUID(),action,dragon.blockPosition());
        } else if(java.util.Set.of("waypoint","force_march","recon","attack_move","encamp","patrol_waypoint","patrol_close").contains(action)) {
            BlockPos goal=new BlockPos(order.x(),dragon.getBlockY(),order.z());
            if(!dimension(player).equals(order.dimension())||!player.serverLevel().hasChunkAt(goal)
                    ||!player.serverLevel().getWorldBorder().isWithinBounds(goal)||goal.distSqr(player.blockPosition())>256*256) {
                tell(player,"Choose a loaded destination within 256 blocks.");
                return true;
            }
            int y=player.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,goal.getX(),goal.getZ());
            String verb=switch(action){
                case "attack_move","patrol_close" -> action;
                case "patrol_waypoint" -> "queue";
                default -> "move";
            };
            return commandRegiment(player,dragon.getUUID(),verb,goal.atY(y));
        } else {
            tell(player,"This command requires a troop formation.");
            return true;
        }
    }

    public static void copy(net.minecraft.world.entity.player.Player old, net.minecraft.world.entity.player.Player next) {
        DragonResearch.load(old).save(next);
    }

    public static void clear(ServerPlayer p) {
        Activity prior = ACTIVE.remove(p.getUUID());
        if (prior != null) {
            if (prior.form != 0) p.refreshDimensions();
            DragonPowers.visual(p, 0, 0);
        }
    }

    public static void reset(ServerPlayer p) {
        DragonCompanion dragon = dragon(p, DragonResearch.load(p));
        if (dragon != null) dragon.discard();
        new DragonResearch().save(p);
        clear(p);
    }

    public static void track(ServerPlayer observer, ServerPlayer subject) {
        Activity a = ACTIVE.get(subject.getUUID());
        if (a != null && a.form != 0)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(observer, new DragonPackets.Visual(subject.getId(), a.form, a.gesture));
    }

    public static float incoming(ServerPlayer p, Entity source, float damage) {
        Activity a = ACTIVE.get(p.getUUID());
        return a == null ? damage : DragonPowers.guard(p, a, source, damage);
    }

    public static void resize(net.neoforged.neoforge.event.entity.EntityEvent.Size event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Activity a = ACTIVE.get(player.getUUID());
        if (a != null && a.form != 0) event.setNewSize(DragonPowers.dimensions(a.form));
    }

    static void wingInput(ServerPlayer player, boolean held) {
        Activity a = ACTIVE.get(player.getUUID());
        if (a == null || a.form == 0 || player.isPassenger()) return;
        a.wingInput = held;
        a.wingInputAt = now(player);
    }

    static boolean atDesk(ServerPlayer p, DragonResearch s) {
        return s.desk != null && dimension(p).equals(s.dimension) && s.desk.closerToCenterThan(p.position(), 8)
                && isDesk(p.serverLevel(), s.desk);
    }

    private static boolean isDesk(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.LECTERN) && level.getBlockState(pos.below()).is(Blocks.CHISELED_STONE_BRICKS)
                && level.getBlockState(pos.east()).is(Blocks.DECORATED_POT) && level.getBlockState(pos.west()).is(Blocks.DECORATED_POT)
                && around(level, pos, 4, q -> litFire(level, q));
    }

    private static boolean litFire(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) && state.getValue(BlockStateProperties.LIT);
    }

    static boolean nearWater(ServerLevel level, BlockPos pos) {
        return around(level, pos, 5, q -> level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER));
    }

    static boolean around(ServerLevel level, BlockPos pos, int radius, java.util.function.Predicate<BlockPos> test) {
        for (BlockPos q : BlockPos.withinManhattan(pos, radius, radius, radius)) {
            if (q.distManhattan(pos) > radius) break;
            if (level.hasChunkAt(q) && test.test(q)) return true;
        }
        return false;
    }

    private static boolean drop(ServerLevel level, BlockPos p) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos edge = p.relative(dir);
            boolean open = true;
            for (int i = 1; i <= 12; i++) if (!level.getBlockState(edge.below(i)).isAir()) { open = false; break; }
            if (open) return true;
        }
        return false;
    }

    private static boolean wall(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos face = p.relative(d);
            if (level.getBlockState(face).isSolidRender(level, face)
                    && level.getBlockState(face.above()).isSolidRender(level, face.above())
                    && level.getBlockState(face.above(2)).isSolidRender(level, face.above(2))) return true;
        }
        return false;
    }

    static BlockPos aim(ServerPlayer p) {
        HitResult hit = p.pick(6, 0, true);
        require(hit.getType() == HitResult.Type.BLOCK, "Aim at a specimen within six blocks.");
        return ((BlockHitResult) hit).getBlockPos();
    }

    static void require(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }

    static void recordGrowth(ServerPlayer owner,DragonCompanion dragon) {
        DragonResearch state=DragonResearch.load(owner);
        if (dragon.getUUID().equals(state.companion)) { state.stage=dragon.stage(); state.save(owner); }
    }

    public static String summonCompanion(ServerPlayer player,String species,int stage,boolean tame) {
        require(DragonSurvivalBridge.enabled(),"Install Dragon Survival and GeckoLib.");
        var state=DragonResearch.load(player);
        require(!tame||state.companion==null,"You already own a dragon.");
        var companion=DragonEntities.COMPANION.get().create(player.serverLevel());
        require(companion!=null,"Could not create the companion.");
        DragonSurvivalBridge.initialize(companion,species,stage);
        var point=player.position().add(player.getLookAngle().multiply(2.5,0,2.5));
        companion.moveTo(point.x,point.y,point.z,player.getYRot(),0);
        require(player.serverLevel().noCollision(companion)&&player.serverLevel().addFreshEntity(companion),"Face a clear space.");
        if (tame) claimCompanion(player,companion,state);
        return "Spawned "+species+(tame?" as your companion.":".");
    }

    public static String tameCompanion(ServerPlayer player) {
        var state=DragonResearch.load(player);
        require(state.companion==null,"You already own a dragon.");
        var dragon=player.serverLevel().getEntitiesOfClass(DragonCompanion.class,player.getBoundingBox().inflate(6),
                d->d.getOwnerUUID()==null&&d.stage()>0&&player.hasLineOfSight(d)).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        require(dragon!=null,"There is no untamed dragon within reach.");
        claimCompanion(player,dragon,state);
        return "The dragon is now yours.";
    }

    private static void claimCompanion(ServerPlayer player,DragonCompanion dragon,DragonResearch state) {
        dragon.keeper(player.getUUID());
        state.companion=dragon.getUUID();
        state.companionDimension=dimension(player);
        state.stage=dragon.stage();
        state.care=0;
        state.staying=false;
        state.save(player);
    }
    static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
    static String dimension(ServerPlayer p) { return p.serverLevel().dimension().location().toString(); }
    static void tell(ServerPlayer p, String text) { p.displayClientMessage(Component.literal(text), true); }
    static void cue(ServerPlayer p, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        p.serverLevel().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }
    private Dragonborn() {}
}
