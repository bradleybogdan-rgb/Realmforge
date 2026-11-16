package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.ascendancy.progression.Progress;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bannerclaim")
@PrefixGameTestTemplate(false)
public final class DragonGameTests {
    @GameTest(template = "lycanthrope_trail_test")
    public static void expeditionNeedsEvidenceMemoryAndCorrectOrder(GameTestHelper test) {
        FakePlayer p = player(test);
        try {
            Dragonborn.manage(p, "choose", "", 0);
            reject(test, () -> Dragonborn.manage(p, "memory", "nests", 0));
            BlockPos lectern = setupDesk(test, p);
            Dragonborn.manage(p, "anchor", "", 0);
            test.assertTrue(DragonResearch.load(p).desk.equals(lectern), "A valid desk was registered through the normal action.");
            reject(test, () -> Dragonborn.manage(p, "egg", "", 0));
            reject(test, () -> Dragonborn.manage(p, "survey", "", 0));
            DragonResearch s = DragonResearch.load(p);
            s.evidence[0] = 7;
            s.save(p);
            reject(test, () -> Dragonborn.manage(p, "seal", "201", 0));
            Dragonborn.manage(p, "memory", "nests", 0);
            reject(test, () -> Dragonborn.manage(p, "seal", "201", 0));
            p.tickCount = 5;
            for (int i = 0; i < 3; i++) {
                double angle = i * Math.PI * 2 / 3;
                Vec3 echo = Vec3.atBottomCenterOf(lectern).add(Math.cos(angle) * 3, .5, Math.sin(angle) * 3);
                p.moveTo(echo.x, echo.y, echo.z);
                Dragonborn.tick(p);
            }
            reject(test, () -> Dragonborn.manage(p, "seal", "012", 0));
            Dragonborn.manage(p, "seal", "201", 0);
            test.assertTrue(Progress.load(p).unlocked.contains("dragon_nests"), "Sealing grants an actual ability.");
            reject(test, () -> Dragonborn.manage(p, "seal", "201", 0));
            FakePlayer clone = player(test);
            Dragonborn.copy(p, clone);
            test.assertTrue(DragonResearch.load(clone).completed(0), "Completed plates survive cloning.");
            test.succeed();
        } finally { Dragonborn.reset(p); }
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void companionAndSoulBondHaveOneOwner(GameTestHelper test) {
        FakePlayer p = player(test);
        try {
            Dragonborn.manage(p, "choose", "", 0);
            setupDesk(test, p);
            Dragonborn.manage(p, "anchor", "", 0);
            DragonResearch s = DragonResearch.load(p);
            s.completed = 1;
            s.save(p);
            var center = Vec3.atBottomCenterOf(s.desk);
            test.getLevel().setBlockAndUpdate(s.desk.north(3).below(), Blocks.STONE.defaultBlockState());
            p.moveTo(center.x, center.y, center.z - 2.2, 180, 0);
            Dragonborn.manage(p, "egg", "", 0);
            reject(test, () -> Dragonborn.manage(p, "egg", "", 0));
            reject(test, () -> Dragonborn.manage(p, "care", "", 0));
            reject(test, () -> Dragonborn.manage(p, "bond", "strata", 0));
            s = DragonResearch.load(p);
            DragonCompanion companion = Dragonborn.dragon(p, s);
            test.assertTrue(companion != null && companion.belongsTo(p.getUUID()), "The spawned egg is owned.");
            boolean survival=DragonSurvivalBridge.enabled();
            if (survival) {
                for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                    test.getLevel().setBlockAndUpdate(companion.blockPosition().below().relative(side),Blocks.MOSS_BLOCK.defaultBlockState());
            }
            for (var food : new net.minecraft.world.item.Item[]{Items.BONE, Items.COD, Items.BEEF}) {
                s = DragonResearch.load(p);
                s.nextCare = 0;
                s.save(p);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food));
                Dragonborn.manage(p, "care", "", 0);
                if (food == Items.BONE) test.assertValueEqual(companion.hatchlingSignal() & 7, DragonCompanion.HATCH, "Hatching cues the hatchling rig.");
                if (food == Items.COD && !survival) test.assertValueEqual(companion.hatchlingSignal() & 7, DragonCompanion.FEED, "Feeding cues the hatchling rig before the next model.");
                if (food==Items.COD&&survival) break;
            }
            if (survival) {
                test.assertValueEqual(companion.survivalSpecies(),"dragonsurvival:forest_dragon","Moss determines the species.");
                test.assertTrue(companion.survivalGrowth()>10&&companion.stage()==1,"Feeding accelerates growth within the newborn stage.");
                DragonSurvivalBridge.advance(companion,220000);
                test.assertValueEqual(companion.stage(),2,"Growth reaches the registered young stage.");
                DragonSurvivalBridge.advance(companion,440000);
                var profile=DragonSurvivalBridge.profile(companion,0);
                test.assertTrue(profile!=null&&!profile.bodies().isEmpty()&&!profile.abilities().isEmpty(),"Companion exposes registered bodies and abilities.");
                var athletics=profile.abilities().stream().filter(skill->skill.trainable()&&skill.max()>0&&skill.id().endsWith("_athletics")).findFirst().orElseThrow();
                DragonSurvivalBridge.train(companion,0,athletics.id());
                test.assertValueEqual(companion.skill(athletics.id()),1,"Training belongs to the companion.");
                var state=new by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler();
                state.setSpecies(p,DragonSurvivalBridge.species(companion),false);
                test.assertTrue(!state.isDragon(),"Dragon Survival player transformation is blocked.");
                test.assertTrue(test.getLevel().getChunkSource().getGeneratorState().possibleStructureSets().stream()
                        .noneMatch(set->set.unwrapKey().map(key->key.location().getNamespace().equals("dragonsurvival")).orElse(false)),
                        "Dragon Survival structures are absent from generation.");
            }
            test.assertValueEqual(companion.stage(), 3, "The same companion reaches adulthood.");
            s = DragonResearch.load(p);
            s.care = 3;
            s.completed = 31;
            s.save(p);
            Dragonborn.manage(p, "bond", "strata", 0);
            reject(test, () -> Dragonborn.manage(p, "bond", "aerie", 0));
            test.assertValueEqual(Progress.load(p).archetype, "dragon_strata", "The selected bloodline is exclusive.");
            Dragonborn.cast(p, "dragon_shift");
            test.assertTrue(Dragonborn.view(p, Progress.load(p)).transformed(), "The keeper transforms.");
            test.assertTrue(companion.isAlive() && companion.belongsTo(p.getUUID()), "The companion remains a separate entity.");
            Dragonborn.manage(p,"hunt","enemies",0);
            var pig=EntityType.PIG.create(test.getLevel());
            var zombie=EntityType.ZOMBIE.create(test.getLevel());
            test.assertTrue(companion.isNoGravity()&&companion.orders.airborne,"A hunt takes off.");
            test.assertTrue(!companion.orders.eligible(companion,pig,test.getLevel())
                    &&companion.orders.eligible(companion,zombie,test.getLevel()),"Enemy hunting excludes neutral animals.");
            Dragonborn.manage(p,"hunt","neutral",0);
            test.assertTrue(companion.orders.eligible(companion,pig,test.getLevel())
                    &&!companion.orders.eligible(companion,zombie,test.getLevel()),"Neutral hunting excludes hostiles.");
            companion.orders.tick(companion,test.getLevel());
            test.assertTrue(companion.getDeltaMovement().y>0,"The flight controller climbs toward its patrol altitude.");
            companion.awardCombatXp(100);
            test.assertValueEqual(companion.combatLevel(),2,"Combat XP grants a level.");
            Dragonborn.manage(p,"land","",0);
            test.assertTrue(!companion.isNoGravity()&&!companion.orders.airborne,"Land restores gravity.");
            Dragonborn.companionOrder(p,companion.getId(),DragonPackets.CompanionAction.STAY);
            test.assertValueEqual(companion.orders.mode,"hold","The companion wheel places the owned dragon on hold.");
            var destination=companion.blockPosition().south(3);
            var stranger=player(test);
            stranger.moveTo(p.getX(),p.getY(),p.getZ(),0,0);
            var move=new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"move@0.0#1",destination);
            com.bannerclaim.RegimentCommandPayload.handle(stranger,move);
            test.assertValueEqual(companion.orders.mode,"hold","An unrelated player cannot order the dragon.");
            com.bannerclaim.RegimentCommandPayload.handle(p,move);
            test.assertValueEqual(companion.orders.anchor,destination,"The dragon receives the regiment destination.");
            var next=destination.south(3);
            com.bannerclaim.RegimentCommandPayload.handle(p,new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"queue",next));
            test.assertValueEqual(companion.orders.anchor,destination,"Queue preserves the active waypoint.");
            com.bannerclaim.RegimentCommandPayload.handle(p,new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"patrol_close",companion.blockPosition()));
            var route=companion.orders.save();
            test.assertTrue(route.getBoolean("RouteLoop")&&route.getLongArray("Route").length==3,
                    "Commander persists the three-point dragon patrol.");
            com.bannerclaim.RegimentCommandPayload.handle(p,new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"dragon_fly",companion.blockPosition()));
            test.assertTrue(companion.isNoGravity()&&companion.orders.airborne,"The Commander wheel can order the dragon to fly.");
            companion.stage(1);
            test.assertTrue(Dragonborn.loadedCompanion(p)==companion,"A hatchling is available to both regiment rosters.");
            var follow=new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"dragon_follow",companion.blockPosition());
            com.bannerclaim.RegimentCommandPayload.handle(p,follow);
            com.bannerclaim.RegimentCommandPayload.handle(p,move);
            test.assertValueEqual(companion.orders.mode,"follow","Follow clears patrols and ignores new movement orders.");
            test.assertTrue(companion.orders.save().getLongArray("Route").length==0,"Follow clears queued waypoints.");
            com.bannerclaim.RegimentCommandPayload.handle(p,new com.bannerclaim.RegimentCommandPayload(companion.getUUID(),"behavior_hold",companion.blockPosition()));
            com.bannerclaim.RegimentCommandPayload.handle(p,move);
            test.assertValueEqual(companion.orders.anchor,destination,"A hatchling set to Stay can accept Commander movement.");
            var mapOrder=new com.bannerclaim.PatrolPacket("waypoint",Dragonborn.regimentName(companion),Dragonborn.dimension(p),
                    next.getX(),next.getY(),next.getZ());
            test.assertTrue(Dragonborn.regimentOrder(p,mapOrder),"Xaero recognizes the hatchling as a regiment.");
            test.assertValueEqual(companion.orders.anchor.getZ(),next.getZ(),"Xaero replaces the hatchling's Commander destination.");
            com.bannerclaim.RegimentCommandPayload.handle(p,follow);
            Dragonborn.regimentOrder(p,mapOrder);
            test.assertValueEqual(companion.orders.mode,"follow","Xaero movement cannot override Follow.");
            test.assertValueEqual(BuiltInRegistries.SOUND_EVENT.get(DragonSounds.BOND.getLocation()), DragonSounds.BOND, "Custom sound registered.");
            test.succeed();
        } finally { Dragonborn.reset(p); }
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void trainedForestDragonUsesBreathAndHunter(GameTestHelper test){
        if(!DragonSurvivalBridge.enabled()){test.succeed();return;}
        var level=test.getLevel();
        var keeper=player(test);
        var dragon=DragonEntities.COMPANION.get().create(level);
        var enemy=EntityType.HUSK.create(level);
        var ally=EntityType.WOLF.create(level);
        if(dragon==null||enemy==null||ally==null){test.fail("Could not create the combat fixture.");return;}
        DragonSurvivalBridge.initialize(dragon,"dragonsurvival:forest_dragon",3);
        dragon.keeper(keeper.getUUID());
        ally.setOwnerUUID(keeper.getUUID());
        DragonSurvivalBridge.train(dragon,3,"dragonsurvival:forest_breath");
        DragonSurvivalBridge.train(dragon,3,"dragonsurvival:spike");
        DragonSurvivalBridge.train(dragon,3,"dragonsurvival:hunter");
        DragonSurvivalBridge.train(dragon,3,"dragonsurvival:forest_spin");
        reject(test,()->DragonSurvivalBridge.train(dragon,3,"dragonsurvival:forest_spin"));
        reject(test,()->DragonSurvivalBridge.train(dragon,3,"dragonsurvival:fire_ball"));
        var origin=test.absolutePos(new BlockPos(2,7,2));
        var actors=java.util.List.of(dragon,enemy,ally);
        for(var actor:actors){
            actor.setNoGravity(true);
            actor.setNoAi(true);
        }
        dragon.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        enemy.moveTo(dragon.getX()+4,dragon.getY(),dragon.getZ());
        ally.moveTo(dragon.getX(),dragon.getY(),dragon.getZ()+2);
        for(var actor:actors)test.assertTrue(level.addFreshEntity(actor),"Combat fixture spawned.");
        test.assertTrue(com.bannerclaim.KingdomMobAllegiance.allied(level.getServer(),dragon,ally),"Companion and follower share their keeper.");
        test.assertTrue(dragon.hasLineOfSight(ally),"The allied follower is visible.");
        dragon.setTarget(enemy);
        test.runAfterDelay(95,()->{
            try{
                test.assertTrue(enemy.getHealth()<enemy.getMaxHealth(),"Trained breath damages the target.");
                test.assertTrue(ally.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED),"Hunter buffs the keeper's follower.");
                test.assertValueEqual(ally.getHealth(),ally.getMaxHealth(),"The allied follower is unharmed.");
                test.succeed();
            }finally{actors.forEach(net.minecraft.world.entity.Entity::discard);}
        });
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void basicBreathChannelsAndSpillsAlongTerrain(GameTestHelper test){
        var level=test.getLevel();
        var dragon=DragonEntities.COMPANION.get().create(level);
        var target=EntityType.HUSK.create(level);
        var splash=EntityType.HUSK.create(level);
        var behind=EntityType.HUSK.create(level);
        if(dragon==null||target==null||splash==null||behind==null){test.fail("Could not create the breath fixture.");return;}
        dragon.stage(3);
        dragon.keeper(player(test).getUUID());
        var origin=test.absolutePos(new BlockPos(1,7,1));
        for(int y=0;y<=3;y++)for(int z=-4;z<=4;z++)
            level.setBlockAndUpdate(origin.offset(7,y,z),Blocks.STONE.defaultBlockState());
        dragon.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,-90,0);
        target.moveTo(dragon.getX()+5,dragon.getY(),dragon.getZ());
        splash.moveTo(dragon.getX()+6,dragon.getY(),dragon.getZ()+3);
        behind.moveTo(dragon.getX()+8,dragon.getY(),dragon.getZ());
        var actors=java.util.List.of(dragon,target,splash,behind);
        for(var actor:actors){
            actor.setNoGravity(true);
            actor.setNoAi(true);
            level.addFreshEntity(actor);
        }
        dragon.setTarget(target);
        test.runAfterDelay(20,()->test.assertTrue(CompanionBreath.kind(dragon.combatAnimation())!=null,"The stream began."));
        test.runAfterDelay(39,()->{
            try{
                test.assertTrue(CompanionBreath.kind(dragon.combatAnimation())!=null,"Basic breath stays active across damage pulses.");
                test.assertTrue(target.getHealth()<target.getMaxHealth(),"The stream hit the target.");
                test.assertTrue(splash.getHealth()<splash.getMaxHealth(),"Terrain splash reached a target outside the cone.");
                test.assertValueEqual(behind.getHealth(),behind.getMaxHealth(),"Solid cover blocked the stream and splash.");
                test.succeed();
            }finally{actors.forEach(net.minecraft.world.entity.Entity::discard);}
        });
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void empoweredBreathAcquiresAndDamagesDistantEnemy(GameTestHelper test){
        var level=test.getLevel();
        var dragon=DragonEntities.COMPANION.get().create(level);
        var enemy=EntityType.HUSK.create(level);
        if(dragon==null||enemy==null){test.fail("Could not create the long-range breath fixture.");return;}
        dragon.stage(3);
        dragon.keeper(player(test).getUUID());
        var origin=test.absolutePos(new BlockPos(2,7,2));
        dragon.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        enemy.moveTo(dragon.getX(),dragon.getY()+36,dragon.getZ());
        for(var actor:java.util.List.of(dragon,enemy)){
            actor.setNoGravity(true);
            actor.setNoAi(true);
            test.assertTrue(level.addFreshEntity(actor),"Long-range breath fixture spawned.");
        }
        dragon.orders.mode="hold";
        dragon.orders.hunt="enemies";
        dragon.orders.anchor=dragon.blockPosition();
        test.runAfterDelay(10,()->{
            int ticks=dragon.tickCount;
            dragon.tickCount=10;
            try{
                dragon.orders.tick(dragon,level);
                test.assertTrue(dragon.getTarget()==enemy,"Hunt acquired an enemy 36 blocks away.");
            }finally{dragon.tickCount=ticks;}
        });
        test.runAfterDelay(55,()->{
            try{
                test.assertValueEqual(enemy.getHealth(),enemy.getMaxHealth()-11.25f,
                        "Three long-range breath pulses each dealt 3.75 damage.");
                test.succeed();
            }finally{
                dragon.discard();
                enemy.discard();
            }
        });
    }

    @GameTest(template = "lycanthrope_trail_test", timeoutTicks = 140)
    public static void airborneDragonClimbsAndFightsAtBreathRange(GameTestHelper test){
        var level=test.getLevel();
        var dragon=DragonEntities.COMPANION.get().create(level);
        var enemy=EntityType.HUSK.create(level);
        if(dragon==null||enemy==null){test.fail("Could not create the flight fixture.");return;}
        dragon.stage(3);
        dragon.keeper(player(test).getUUID());
        var origin=test.absolutePos(new BlockPos(2,42,2));
        dragon.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        enemy.moveTo(dragon.getX()+1.3,dragon.getY(),dragon.getZ());
        enemy.setNoAi(true);
        enemy.setNoGravity(true);
        test.assertTrue(level.addFreshEntity(dragon)&&level.addFreshEntity(enemy),"Flight fixture spawned.");
        dragon.orders.command(dragon,"hunt",dragon.blockPosition(),"enemies");
        dragon.setTarget(enemy);
        test.runAfterDelay(5,()->test.assertTrue(enemy.getHealth()<enemy.getMaxHealth(),
                "The airborne dragon bit the enemy before opening distance."));
        test.runAfterDelay(105,()->{
            try{
                double separation=dragon.position().subtract(enemy.position()).horizontalDistance();
                test.assertTrue(separation>=20&&separation<=36,"The dragon backed away into breath range: "+separation);
                test.assertTrue(dragon.getY()-enemy.getY()>=14,"The dragon climbed above its target.");
                test.assertTrue(enemy.getHealth()<enemy.getMaxHealth()-3,"The dragon dealt damage beyond its opening bite.");
                test.succeed();
            }finally{
                dragon.discard();
                enemy.discard();
            }
        });
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void dragonBreathLeavesTimedElementalHazards(GameTestHelper test){
        var level = test.getLevel();
        var dragon = DragonEntities.COMPANION.get().create(level);
        var enemy = EntityType.PIG.create(level);
        if(dragon==null||enemy==null){test.fail("Could not create the afterburn fixture.");return;}
        var floor = test.absolutePos(new BlockPos(2,7,2));
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        Vec3 feet = Vec3.atBottomCenterOf(floor.above());
        enemy.moveTo(feet.x, feet.y, feet.z);
        enemy.setNoAi(true);
        test.assertTrue(level.addFreshEntity(enemy),"The hazard target spawned.");
        var hit = CompanionBreath.trace(dragon, feet.add(0,2,0), feet.add(0,-.5,0));
        var hazards = new DragonBreathHazards();
        try {
            for (var kind : CompanionBreath.Kind.values()) {
                hazards.deposit(dragon, hit, new Vec3(0,-1,0), kind, true, enemy.getUUID(), 0);
                float health = enemy.getHealth();
                hazards.tick(dragon, level, 190);
                test.assertTrue(switch (kind) {
                    case FIRE -> enemy.isOnFire();
                    case POISON -> enemy.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
                    case STORM -> enemy.getHealth() < health && enemy.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                }, kind + " still affects an enemy shortly before expiry.");
                enemy.clearFire();
                enemy.removeAllEffects();
                enemy.invulnerableTime = 0;
                health = enemy.getHealth();
                hazards.tick(dragon, level, 200);
                test.assertTrue(!enemy.isOnFire() && enemy.getActiveEffects().isEmpty() && enemy.getHealth() == health,
                        kind + " stops affecting new entrants after ten seconds.");
            }
            test.succeed();
        } finally {
            enemy.discard();
            dragon.discard();
        }
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void trainedCaveDragonUsesFireBall(GameTestHelper test){
        assertTrainedBolt(test,"cave_dragon","fire_ball",enemy->enemy.isOnFire());
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void trainedSeaDragonUsesBallLightning(GameTestHelper test){
        assertTrainedBolt(test,"sea_dragon","ball_lightning",enemy->
                BuiltInRegistries.MOB_EFFECT.getHolder(net.minecraft.resources.ResourceLocation.parse("dragonsurvival:charged"))
                        .map(enemy::hasEffect).orElseGet(()->enemy.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)));
    }

    private static void assertTrainedBolt(GameTestHelper test,String species,String power,
            java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> impact){
        if(!DragonSurvivalBridge.enabled()){test.succeed();return;}
        var level=test.getLevel();
        var dragon=DragonEntities.COMPANION.get().create(level);
        var enemy=EntityType.HUSK.create(level);
        if(dragon==null||enemy==null){test.fail("Could not create the projectile fixture.");return;}
        DragonSurvivalBridge.initialize(dragon,"dragonsurvival:"+species,3);
        dragon.keeper(player(test).getUUID());
        DragonSurvivalBridge.train(dragon,0,"dragonsurvival:"+power);
        var origin=test.absolutePos(new BlockPos(2,7,2));
        dragon.setNoGravity(true);
        dragon.setNoAi(true);
        enemy.setNoGravity(true);
        enemy.setNoAi(true);
        dragon.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        enemy.moveTo(dragon.getX(),dragon.getY()+60,dragon.getZ());
        level.addFreshEntity(dragon);
        level.addFreshEntity(enemy);
        dragon.setTarget(enemy);
        test.runAfterDelay(85,()->{
            try{
                test.assertTrue(enemy.getHealth()<enemy.getMaxHealth()&&impact.test(enemy),"The trained projectile hit from 60 blocks away and applied its effect.");
                test.succeed();
            }finally{dragon.discard();enemy.discard();}
        });
    }

    @GameTest(template = "lycanthrope_trail_test")
    public static void hatchlingSettlesAndWakesWithMovement(GameTestHelper test) {
        var hatchling = DragonEntities.COMPANION.get().create(test.getLevel());
        if (hatchling == null) { test.fail("Hatchling could not be created."); return; }
        try {
            hatchling.stage(1);
            hatchling.setOnGround(true);
            for (int i = 0; i < 149; i++) hatchling.customServerAiStep();
            test.assertTrue(!hatchling.hatchlingResting(), "A brief stop keeps the hatchling standing.");
            hatchling.customServerAiStep();
            test.assertTrue(hatchling.hatchlingResting(), "The idle hatchling settles.");
            hatchling.setDeltaMovement(.1,0,0);
            hatchling.customServerAiStep();
            test.assertTrue(!hatchling.hatchlingResting(), "Movement wakes the hatchling.");
            hatchling.setDeltaMovement(0,0,0);
            hatchling.animateHatchling(DragonCompanion.GREET);
            for (int i = 0; i < 160; i++) hatchling.customServerAiStep();
            test.assertTrue(!hatchling.hatchlingResting(), "A current greet animation takes priority over settling.");
            test.succeed();
        } finally { hatchling.discard(); }
    }

    private static FakePlayer player(GameTestHelper test) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "DragonTest"));
    }

    private static BlockPos setupDesk(GameTestHelper test, FakePlayer p) {
        BlockPos at = test.absolutePos(new BlockPos(3, 2, 3));
        var level = test.getLevel();
        level.setBlockAndUpdate(at.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        level.setBlockAndUpdate(at, Blocks.LECTERN.defaultBlockState());
        level.setBlockAndUpdate(at.east(), Blocks.DECORATED_POT.defaultBlockState());
        level.setBlockAndUpdate(at.west(), Blocks.DECORATED_POT.defaultBlockState());
        level.setBlockAndUpdate(at.south(2), Blocks.CAMPFIRE.defaultBlockState());
        Vec3 atCenter = Vec3.atBottomCenterOf(at);
        p.moveTo(atCenter.x, atCenter.y - 1, atCenter.z - 1.6, 0, 0);
        return at;
    }

    private static void reject(GameTestHelper test, Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { return; }
        test.fail("Expected the server to reject the action.");
    }

    private DragonGameTests() {}
}
