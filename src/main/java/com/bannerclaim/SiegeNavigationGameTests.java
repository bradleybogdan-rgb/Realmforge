package com.bannerclaim;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Isolated real-server navigation physics tests.
 * The vanilla test is a control to distinguish bad test geometry from BannerAI.
 * Neither controlled opening nor vanilla navigation is a real HYW siege attack.
 */
@GameTestHolder(BannerClaim.MODID)
@PrefixGameTestTemplate(false)
public final class SiegeNavigationGameTests {
    private SiegeNavigationGameTests() {}

    /**
     * Small-obstacle anti-stuck fixture: tree-like trunks threaten individual
     * lanes, but the regiment's single shared path still has open ground.
     * All physical bodies must walk around, climb or locally nudge through;
     * no teleportation, per-soldier A* or casualty masking is allowed.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void clean_flow_tree_nudges_rejoin_without_teleport(GameTestHelper helper){
        ServerLevel level=helper.getLevel();
        for(int x=0;x<15;x++)for(int z=0;z<24;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=5;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        // Three separate trunks in different formation lanes. Clear space
        // around both sides of every trunk remains physically traversable.
        for(BlockPos trunk:java.util.List.of(
                new BlockPos(6,1,9),new BlockPos(9,1,12),new BlockPos(7,1,15))){
            for(int y=1;y<=4;y++)
                helper.setBlock(new BlockPos(trunk.getX(),y,trunk.getZ()),Blocks.OAK_LOG);
        }
        java.util.List<Vindicator> troops=new java.util.ArrayList<>();
        for(int i=0;i<10;i++){
            BlockPos start=helper.absolutePos(new BlockPos(6+i%4,1,2+i/4));
            Vindicator mob=new Vindicator(EntityType.VINDICATOR,level);
            mob.moveTo(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob),"Failed tree-test soldier "+i);
            troops.add(mob);
        }
        Vec3 center=troops.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(.1);
        BlockPos target=helper.absolutePos(new BlockPos(7,1,21));
        Vec3 goal=Vec3.atBottomCenterOf(target);
        String key="lab:gametest:fresh-tree-rejoin:"+troops.get(0).getUUID();
        BannerAI.register(key,level,troops.stream().map(Vindicator::getUUID).toList(),
            (int)center.x,(int)center.z,center,0.0);
        BannerAI.labOrder(key,goal,true);
        helper.onEachTick(()->{
            if(helper.getTick()%160==0)
                BannerClaim.LOGGER.info("PHYSICAL_FLOW_TREE tick={} {}",
                    helper.getTick(),BannerAI.navigationDebug(key));
        });
        helper.succeedWhen(()->{
            long alive=troops.stream().filter(Vindicator::isAlive).count();
            long arrived=troops.stream().filter(Vindicator::isAlive)
                .filter(mob->mob.distanceToSqr(goal)<5.0*5.0).count();
            helper.assertTrue(alive==10 && arrived==10,
                "Tree-nudge navigation must regroup all real bodies; "
                +arrived+"/10 arrived, alive="+alive+" "
                +BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            troops.forEach(Vindicator::discard);
        });
    }

    /**
     * Right-mouse-drag contract: preserve wedge identity while dragging a
     * narrower two-column frontage and a 90-degree final facing. Uses
     * ACTUAL spawned Minecraft mobs, not geometric proxy positions.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 900)
    public static void drag_keeps_wedge_and_fills_new_facing(GameTestHelper helper){
        ServerLevel level=helper.getLevel();
        for(int x=0;x<15;x++)for(int z=0;z<24;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=4;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        java.util.List<Vindicator> units=new java.util.ArrayList<>();
        for(int i=0;i<10;i++){
            BlockPos start=helper.absolutePos(new BlockPos(6+i%3,1,2+i/3));
            Vindicator mob=new Vindicator(EntityType.VINDICATOR,level);
            mob.moveTo(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob),"Drag soldier missing "+i);
            units.add(mob);
        }
        Vec3 center=units.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(.1);
        String key="lab:gametest:drag-shape:"+units.get(0).getUUID();
        BannerAI.register(key,level,units.stream().map(Vindicator::getUUID).toList(),
            (int)center.x,(int)center.z,center,0.0);
        BannerAI.labFormation(key,"wedge");
        BlockPos landing=helper.absolutePos(new BlockPos(7,1,19));
        // Matches the real command sent by RMB drag: move@heading#columns.
        BannerAI.order(key,landing,"move@1.5708#2");
        helper.succeedWhen(()->{
            helper.assertTrue(helper.getTick()>470,"Allow soldiers to reach drag destination");
            helper.assertTrue(BannerAI.formation(key).equals("wedge"),
                "RMB drag changed selected wedge formation type");
            helper.assertTrue(BannerAI.columns(key)==2,
                "RMB drag did not retain the requested two-column frontage");
            double heading=BannerAI.heading(key);
            helper.assertTrue(Math.abs(Math.atan2(Math.sin(heading-Math.PI/2),
                Math.cos(heading-Math.PI/2)))<.08,
                "Regiment must turn toward dragged final facing, heading="+heading);
            BannerFlowLayout layout=BannerFlowLayout.build("wedge",2,10);
            long close=0,properFacing=0;
            for(int i=0;i<units.size();i++){
                Vindicator mob=units.get(i);
                helper.assertTrue(mob.isAlive(),"Drag formation member missing "+i);
                var offset=layout.at(i);
                var aim=BannerFlowLayout.atHeading(
                    landing.getX()+.5,landing.getZ()+.5,heading,
                    offset.side(),offset.depth());
                if(Math.hypot(mob.getX()-aim.x(),mob.getZ()-aim.z())<1.5)close++;
                if(Math.abs(net.minecraft.util.Mth.wrapDegrees(
                    mob.getYRot()+90.0f))<22.0f)properFacing++;
            }
            helper.assertTrue(properFacing>=9,
                "At least 9 soldiers must FACE the dragged eastward direction: "
                +properFacing+"/10");
            helper.assertTrue(close==10,
                "ALL 10 soldiers must physically occupy the dragged wedge, "
                +close+"/10 in correct formation; no partial alignment accepted"
                +" "+BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            units.forEach(Vindicator::discard);
        });
    }

    /**
     * Clean BannerFlow milestone: real 50-body superflat marching, a
     * 90-degree order and a full reversal with NO wall, pit or doorway.
     * The regiment must NOT converge onto one shared world position.
     * Use a larger 35x45 physical floor than the small built-in template.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void fresh_fifty_open_ground_turns_keep_width(GameTestHelper helper){
        ServerLevel level=helper.getLevel();
        for(int x=0;x<35;x++)for(int z=0;z<45;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=4;y++)
                helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        java.util.List<Vindicator> troops=new java.util.ArrayList<>();
        for(int i=0;i<50;i++){
            BlockPos at=helper.absolutePos(new BlockPos(8+i%10,1,4+i/10));
            Vindicator mob=new Vindicator(EntityType.VINDICATOR,level);
            mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob),
                "Unable to create real marching soldier "+i);
            troops.add(mob);
        }
        Vec3 start=troops.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(1.0/50);
        String key="lab:gametest:fresh-fifty:"+troops.get(0).getUUID();
        BannerAI.register(key,level,troops.stream().map(Vindicator::getUUID).toList(),
            (int)start.x,(int)start.z,start,0.0);
        Vec3 north=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(15,1,28)));
        Vec3 east=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(27,1,28)));
        Vec3 back=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(15,1,8)));
        BannerAI.labOrder(key,north,true);
        helper.runAtTickTime(180,()->BannerAI.labOrder(key,east,true));
        helper.runAtTickTime(360,()->BannerAI.labOrder(key,back,true));
        int[] samples={0},collapsed={0},overlapped={0};
        helper.onEachTick(()->{
            long tick=helper.getTick();
            if(tick%10!=0)return;
            // Only stable straight stretches after each corner is completed.
            boolean northLeg=tick>=75&&tick<150;
            boolean eastLeg=tick>=260&&tick<340;
            boolean returnLeg=tick>=510&&tick<690;
            if(!northLeg&&!eastLeg&&!returnLeg)return;
            double minX=Double.POSITIVE_INFINITY,maxX=Double.NEGATIVE_INFINITY;
            double minZ=Double.POSITIVE_INFINITY,maxZ=Double.NEGATIVE_INFINITY;
            java.util.List<Vec3> positions=new java.util.ArrayList<>();
            for(Vindicator mob:troops)if(mob.isAlive()){
                Vec3 pos=mob.position();positions.add(pos);
                minX=Math.min(minX,pos.x);maxX=Math.max(maxX,pos.x);
                minZ=Math.min(minZ,pos.z);maxZ=Math.max(maxZ,pos.z);
            }
            if(positions.size()!=50)return;
            samples[0]++;
            // A complete 10-column line spans >12 blocks; our conservative
            // threshold only rejects the obvious 50-body blob.
            double across=eastLeg?maxZ-minZ:maxX-minX;
            if(across<4.5)collapsed[0]++;
            int pairs=0;
            for(int i=0;i<positions.size();i++)for(int j=i+1;j<positions.size();j++)
                if(positions.get(i).distanceToSqr(positions.get(j))<.30*.30)pairs++;
            if(pairs>45)overlapped[0]++;
            if(tick%100==0)
                BannerClaim.LOGGER.info("PHYSICAL_CLEAN_BANNERFLOW tick={} width={} overlapPairs={} samples={} {}",
                    tick,across,pairs,samples[0],BannerAI.navigationDebug(key));
        });
        helper.succeedWhen(()->{
            helper.assertTrue(helper.getTick()>730,
                "Await the straight, corner and reverse marching samples");
            helper.assertTrue(troops.stream().filter(Vindicator::isAlive).count()==50,
                "All fifty physical soldiers must survive the superflat route");
            helper.assertTrue(samples[0]>=20,
                "Insufficient real open-field movement measurements "+samples[0]);
            helper.assertTrue(collapsed[0]<=2 && overlapped[0]<=2,
                "50 bodies collapsed on open ground: samples="+samples[0]
                +" collapsed="+collapsed[0]+" overlap="+overlapped[0]
                +" debug="+BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            troops.forEach(Vindicator::discard);
        });
    }

    /**
     * Physical regression for a defect hidden by wall-only testing:
     * soldiers were voluntarily switching to the SAME centerline waypoint
     * whenever they fell >5.2 blocks from an individual formation slot,
     * even when the open ground ahead was completely unobstructed.
     * This test explicitly rejects an open-field single-file/blob collapse.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void open_field_regiment_keeps_formation_width(GameTestHelper helper) {
        ServerLevel level=helper.getLevel();
        for(int x=0;x<15;x++)for(int z=0;z<24;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=4;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        java.util.List<Vindicator> soldiers=new java.util.ArrayList<>();
        for(int i=0;i<10;i++){
            BlockPos start=helper.absolutePos(new BlockPos(6+i%4,1,3+i/4));
            Vindicator mob=new Vindicator(EntityType.VINDICATOR,level);
            mob.moveTo(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob),"Open-ground soldier spawn failed "+i);
            soldiers.add(mob);
        }
        Vec3 center=soldiers.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(1.0/soldiers.size());
        Vec3 goal=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7,1,20)));
        String key="lab:gametest:open-field-flow:"+soldiers.get(0).getUUID();
        BannerAI.register(key,level,soldiers.stream().map(Vindicator::getUUID).toList(),
            (int)center.x,(int)center.z,center,0.0);
        BannerAI.labOrder(key,goal,true);
        int[] sampled={0},collapsed={0};
        helper.onEachTick(()->{
            if(helper.getTick()%5!=0)return;
            double minX=Double.POSITIVE_INFINITY,maxX=Double.NEGATIVE_INFINITY;
            double meanZ=0;int live=0;
            for(Vindicator mob:soldiers)if(mob.isAlive()){
                minX=Math.min(minX,mob.getX());maxX=Math.max(maxX,mob.getX());
                meanZ+=mob.getZ();live++;
            }
            if(live!=10)return;
            meanZ/=live;
            double startZ=helper.absolutePos(new BlockPos(7,1,3)).getZ();
            if(meanZ>startZ+6 && meanZ<startZ+14){
                sampled[0]++;
                if(maxX-minX<2.2)collapsed[0]++;
                if(helper.getTick()%50==0)
                    BannerClaim.LOGGER.info("PHYSICAL_OPEN_FORMATION tick={} width={} samples={} collapsed={} {}",
                        helper.getTick(),maxX-minX,sampled[0],collapsed[0],
                        BannerAI.navigationDebug(key));
            }
        });
        helper.succeedWhen(()->{
            long arrived=soldiers.stream().filter(Vindicator::isAlive)
                .filter(mob->mob.distanceToSqr(goal)<5.0*5.0).count();
            double minX=soldiers.stream().mapToDouble(Vindicator::getX).min().orElse(0);
            double maxX=soldiers.stream().mapToDouble(Vindicator::getX).max().orElse(0);
            helper.assertTrue(arrived==10 && sampled[0]>=4 &&
                collapsed[0]*3<sampled[0] && maxX-minX>=2.5,
                "Open-ground march must NOT collapse into a shared centerline: arrived="
                +arrived+"/10 width="+(maxX-minX)+" inMotionSamples="+sampled[0]
                +" collapsedSamples="+collapsed[0]+" diagnostics="
                +BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            soldiers.forEach(Vindicator::discard);
        });
    }

    /**
     * Physical repro for a real player report: ten members arrive at a
     * long three-high wall, navigate past it freely by whatever physical
     * route is available, and regroup at the assigned destination.
     * This is a live Minecraft block+entity test, not a route-only model.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1200)
    public static void ten_soldiers_round_solid_wall_corner(GameTestHelper helper) {
        ServerLevel level=helper.getLevel();
        for(int x=0;x<15;x++)for(int z=0;z<24;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=4;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        // One fully solid, tall, 11-block stretch. Only the left-hand end
        // offers enough space to turn; the right edge ends at the template.
        for(int x=4;x<15;x++)for(int y=1;y<=3;y++)
            helper.setBlock(new BlockPos(x,y,12),Blocks.STONE);
        BlockPos objective=helper.absolutePos(new BlockPos(9,1,20));
        Vec3 goal=Vec3.atCenterOf(objective);
        java.util.List<Vindicator> soldiers=new java.util.ArrayList<>();
        java.util.Set<java.util.UUID> crossedWall=new java.util.HashSet<>();
        for(int i=0;i<10;i++){
            BlockPos spawn=helper.absolutePos(new BlockPos(9+i%3,1,3+i/3));
            Vindicator soldier=new Vindicator(EntityType.VINDICATOR,level);
            soldier.moveTo(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,0,0);
            soldier.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(soldier),"Failed creating test troop "+i);
            soldiers.add(soldier);
        }
        Vec3 center=soldiers.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(1.0/soldiers.size());
        String key="lab:gametest:wall-corner:"+soldiers.get(0).getUUID();
        BannerAI.register(key,level,soldiers.stream().map(Vindicator::getUUID).toList(),
            (int)center.x,(int)center.z,center,0.0);
        BannerAI.labOrder(key,goal,true);
        double wallPlane=helper.absolutePos(new BlockPos(4,1,12)).getZ()+.5;
        helper.onEachTick(()->{
            if(helper.getTick()%100==0)
                BannerClaim.LOGGER.info("PHYSICAL_WALL_CORNER_PROGRESS tick={} {}",
                    helper.getTick(),BannerAI.navigationDebug(key));
            // Either valid way around the corner OR over the stonework is
            // acceptable. This test measures freedom of movement, not an
            // arbitrary ban on a legal climb.
            for(Vindicator troop:soldiers)if(troop.isAlive()
                && troop.getZ()>wallPlane+.5)
                crossedWall.add(troop.getUUID());
        });
        helper.succeedWhen(()->{
            long arrived=soldiers.stream().filter(Vindicator::isAlive)
                .filter(mob->mob.distanceToSqr(goal)<6*6).count();
            // Passing with 7/10 still leaves three real soldiers stuck.
            // Every surviving regiment member must physically arrive.
            helper.assertTrue(crossedWall.size()==soldiers.size() && arrived==soldiers.size(),
                "Corner march: "+crossedWall.size()+"/10 passed the wall (any physical route); "
                +arrived+"/10 reached the far side; troop positions="
                +soldiers.stream().map(Vindicator::position).toList()
                +" diagnostics="+BannerAI.status()+" "+BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            soldiers.forEach(Vindicator::discard);
        });
    }

    /**
     * Real Minecraft regression for an uneven, climbable fortification:
     * advance 8 troops near the wall and 4 trailing several blocks behind.
     * The center must keep moving instead of deadlocking when formation
     * ranks are split across elevations. Any physically valid route counts.
     */
    @GameTest(template = "siege_lane", timeoutTicks = 1600)
    public static void split_regiment_regroups_across_climbable_wall(GameTestHelper helper) {
        ServerLevel level=helper.getLevel();
        for(int x=0;x<15;x++)for(int z=0;z<24;z++){
            helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
            for(int y=1;y<=5;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        for(int x=4;x<15;x++)for(int y=1;y<=3;y++)
            helper.setBlock(new BlockPos(x,y,12),Blocks.STONE);
        // A stepped approach/exit makes climbing a valid alternative to
        // going around the wall's exposed end. Do not require either route.
        for(int x=7;x<=11;x++){
            helper.setBlock(new BlockPos(x,1,10),Blocks.STONE);
            for(int y=1;y<=2;y++)helper.setBlock(new BlockPos(x,y,11),Blocks.STONE);
            for(int y=1;y<=2;y++)helper.setBlock(new BlockPos(x,y,13),Blocks.STONE);
            helper.setBlock(new BlockPos(x,1,14),Blocks.STONE);
        }
        Vec3 goal=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(9,1,20)));
        java.util.List<Vindicator> soldiers=new java.util.ArrayList<>();
        java.util.Set<java.util.UUID> crossed=new java.util.HashSet<>();
        for(int i=0;i<12;i++){
            // Eight front troops begin near the wall, four are real physical
            // stragglers. No teleport, fake damage or per-soldier navigation.
            int x=8+(i%3);
            int z=i<8?7+(i/3):2+(i-8);
            BlockPos origin=helper.absolutePos(new BlockPos(x,1,z));
            Vindicator mob=new Vindicator(EntityType.VINDICATOR,level);
            mob.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob),"Failed to spawn split-regiment soldier "+i);
            soldiers.add(mob);
        }
        Vec3 center=soldiers.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO,Vec3::add).scale(1.0/soldiers.size());
        String key="lab:gametest:split-regiment:"+soldiers.get(0).getUUID();
        BannerAI.register(key,level,soldiers.stream().map(Vindicator::getUUID).toList(),
            (int)center.x,(int)center.z,center,0.0);
        BannerAI.labOrder(key,goal,true);
        double farSideZ=helper.absolutePos(new BlockPos(9,1,15)).getZ();
        helper.onEachTick(()->{
            if(helper.getTick()%150==0)
                BannerClaim.LOGGER.info("PHYSICAL_SPLIT_REGIMENT tick={} {}",
                    helper.getTick(),BannerAI.navigationDebug(key));
            for(Vindicator mob:soldiers)if(mob.isAlive() && mob.getZ()>farSideZ)
                crossed.add(mob.getUUID());
        });
        helper.succeedWhen(()->{
            long arrived=soldiers.stream().filter(Vindicator::isAlive)
                .filter(mob->mob.distanceToSqr(goal)<36).count();
            // A partially regrouped regiment is a failed navigation test.
            helper.assertTrue(crossed.size()==soldiers.size() && arrived==soldiers.size(),
                "Split climbable wall: "+crossed.size()+"/12 crossed; "
                +arrived+"/12 regrouped; positions="+soldiers.stream()
                    .map(Vindicator::position).toList()
                +" diagnostics="+BannerAI.navigationDebug(key));
            BannerAI.unregister(key);
            soldiers.forEach(Vindicator::discard);
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 500)
    public static void four_soldiers_cross_narrow_gap(GameTestHelper helper) {
        // This reproduces the same physical corridor as the single-unit trials.
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        for (int x = 0; x < 15; x++) if (x != 7 && x != 8)
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
        ServerLevel level = helper.getLevel();
        BlockPos goal = helper.absolutePos(new BlockPos(7, 1, 20));
        Vec3 target = new Vec3(goal.getX() + .5, goal.getY(), goal.getZ() + .5);
        java.util.List<Vindicator> soldiers = new java.util.ArrayList<>();
        java.util.Map<java.util.UUID, Double> previousZ = new java.util.HashMap<>();
        java.util.Set<java.util.UUID> crossed = new java.util.HashSet<>();
        for (int i = 0; i < 4; i++) {
            BlockPos origin = helper.absolutePos(new BlockPos(6 + i % 2, 1, 3 + i / 2));
            Vindicator mob = new Vindicator(EntityType.VINDICATOR, level);
            mob.moveTo(origin.getX() + .5, origin.getY(), origin.getZ() + .5, 0, 0);
            mob.setPersistenceRequired();
            helper.assertTrue(level.addFreshEntity(mob), "Could not spawn group soldier " + i);
            soldiers.add(mob);
            previousZ.put(mob.getUUID(), mob.getZ());
        }
        String key = "lab:gametest:formation:" + soldiers.get(0).getUUID();
        Vec3 center = soldiers.stream().map(Vindicator::position)
            .reduce(Vec3.ZERO, Vec3::add).scale(1.0 / soldiers.size());
        BannerAI.register(key, level, soldiers.stream().map(Vindicator::getUUID).toList(),
            (int)center.x, (int)center.z, center, 0.0);
        BannerAI.labOrder(key, target, true);
        double wallZ = helper.absolutePos(new BlockPos(7, 1, 12)).getZ() + .5;
        double wallX = helper.absolutePos(new BlockPos(7, 1, 12)).getX() + 1.0;
        helper.onEachTick(() -> {
            for (Vindicator mob : soldiers) {
                double previous = previousZ.get(mob.getUUID());
                if (previous < wallZ && mob.getZ() >= wallZ
                    && Math.abs(mob.getX() - wallX) < 2.0)
                    crossed.add(mob.getUUID());
                previousZ.put(mob.getUUID(), mob.getZ());
            }
        });
        helper.succeedWhen(() -> {
            long arrived = soldiers.stream().filter(Vindicator::isAlive)
                .filter(mob -> mob.distanceToSqr(target) <= 16.0).count();
            helper.assertTrue(crossed.size() >= 3 && arrived >= 3,
                "Formation congestion: " + crossed.size() + "/4 crossed, "
                + arrived + "/4 arrived; positions="
                + soldiers.stream().map(m -> m.position().toString()).toList());
            BannerAI.unregister(key);
            soldiers.forEach(Vindicator::discard);
        });
    }

    @GameTest(template = "siege_lane", timeoutTicks = 450)
    public static void vanilla_navigator_crosses_wall_gap(GameTestHelper helper) {
        runCorridor(helper, false, false);
    }

    @GameTest(template = "siege_lane", timeoutTicks = 450)
    public static void bannerai_infantry_crosses_wall_gap(GameTestHelper helper) {
        runCorridor(helper, false, true);
    }

    @GameTest(template = "siege_lane", timeoutTicks = 450)
    public static void bannerai_replans_after_wall_gap_opens(GameTestHelper helper) {
        runCorridor(helper, true, true);
    }

    private static void runCorridor(GameTestHelper helper, boolean delayedOpening, boolean bannerAI) {
        ServerLevel level = helper.getLevel();
        // Explicitly establish the physical platform even if a template's air
        // palette or rotation differs. A real soldier must stand on real stone.
        for (int x = 0; x < 15; x++) for (int z = 0; z < 24; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        for (int x = 0; x < 15; x++) if (x != 7 && x != 8)
            for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
        BlockPos start = helper.absolutePos(new BlockPos(7, 1, 3));
        BlockPos goal = helper.absolutePos(new BlockPos(7, 1, 20));
        BlockPos wall = helper.absolutePos(new BlockPos(7, 1, 12));
        helper.assertTrue(level.getBlockState(start.below()).is(Blocks.STONE)
            && level.getBlockState(goal.below()).is(Blocks.STONE),
            "Fixture ground is missing beneath source or destination: start="
                + level.getBlockState(start.below()) + " goal=" + level.getBlockState(goal.below()));
        helper.assertTrue(level.getBlockState(start).isAir() && level.getBlockState(goal).isAir(),
            "Fixture starting or goal headspace blocked");
        if (delayedOpening) {
            for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
        }
        Vindicator soldier = new Vindicator(EntityType.VINDICATOR, level);
        soldier.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5, 0, 0);
        soldier.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(soldier), "Failed to spawn physical Minecraft soldier");
        Vec3 target = new Vec3(goal.getX() + .5, goal.getY(), goal.getZ() + .5);
        Vec3 origin = soldier.position();
        double dx = target.x - origin.x, dz = target.z - origin.z;
        String key = "lab:gametest:" + soldier.getUUID();
        if (bannerAI) {
            BannerAI.register(key, level, List.of(soldier.getUUID()), start.getX(), start.getZ(),
                origin, Math.atan2(dx, dz));
            BannerAI.labOrder(key, target, true);
        }
        // The vanilla control deliberately does NOT use BannerAI.
        final double length = Math.hypot(dx, dz);
        final double wallAlong = ((wall.getX() + .5 - origin.x) * dx
            + (wall.getZ() + .5 - origin.z) * dz) / length;
        boolean[] crossed = {false};
        double[] previous = {-1.0};
        double[] maximumAdvance = {0.0};
        helper.onEachTick(() -> {
            if (!soldier.isAlive()) return;
            if (!bannerAI && helper.getTick() % 20 == 0 && soldier.distanceToSqr(target) > 9)
                soldier.getNavigation().moveTo(target.x, target.y, target.z, 1.05);
            double along = ((soldier.getX() - origin.x) * dx
                + (soldier.getZ() - origin.z) * dz) / length;
            maximumAdvance[0] = Math.max(maximumAdvance[0], along);
            double lateral = Math.abs((soldier.getX() - wall.getX() - .5) * dz
                - (soldier.getZ() - wall.getZ() - .5) * dx) / length;
            if (previous[0] < wallAlong && along >= wallAlong && lateral <= 2.1)
                crossed[0] = true;
            previous[0] = along;
        });
        if (delayedOpening) helper.runAtTickTime(100, () -> {
            for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.AIR);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(soldier.isAlive(), "Test soldier died in fixture");
            helper.assertTrue(crossed[0],
                "No wall-plane crossing: type=" + (bannerAI ? "BannerAI" : "vanilla") +
                " pos=" + soldier.position() + " maxForward=" + maximumAdvance[0] +
                " wallDistance=" + wallAlong + " navDone=" + soldier.getNavigation().isDone() +
                (bannerAI ? " ai=" + BannerAI.status()+" "+BannerAI.navigationDebug(key) : ""));
            helper.assertTrue(soldier.distanceToSqr(target) <= 9.0,
                "Soldier crossed but did not reach target: pos=" + soldier.position());
            if (bannerAI) BannerAI.unregister(key);
            soldier.discard();
        });
    }
}
