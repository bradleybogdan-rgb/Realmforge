package com.bannerclaim;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** An operator-only scenario harness, never a distinct pathfinder or battle AI.
 * The very same BannerAI instance owns player companies, NPC companies, garrisons
 * and every soldier spawned here. The Lab owns only test fixtures and measurements.
 */
public final class RegimentLab {
    private static final String PREFIX="lab:";
    private static final int MAX_COUNT=1000;
    private static final Map<UUID,List<Group>> groups=new HashMap<>();
    private static final Map<UUID,Run> running=new HashMap<>();
    private static final Set<UUID> spawning=new HashSet<>();
    private static final class Group {
        final UUID id=UUID.randomUUID();
        final ServerLevel level;
        final boolean hostile;
        RegimentTypes.Role role=RegimentTypes.Role.INFANTRY;
        final List<UUID> soldiers=new ArrayList<>();
        Vec3 spawn;
        int reserveTicks;
        Vec3 reserveGoal;
        Group(ServerLevel level,boolean hostile,Vec3 spawn){
            this.level=level;this.hostile=hostile;this.spawn=spawn;
        }
        String key(){return PREFIX+id;}
    }
    private static final class Run {
        final List<Group> formations;
        final int duration;
        final long startNanos;
        long previousNanos;
        int ticks;
        long totalNanos,maximumNanos;
        Run(List<Group> formations,int seconds){
            this.formations=List.copyOf(formations);
            duration=seconds*20;
            previousNanos=BannerAI.labControllerNanos();
            startNanos=System.nanoTime();
        }
    }
    /** Include ephemeral Regiment Lab fixtures in the test chunkload budget. */
    static List<RegimentChunkloadTest.Candidate> chunkloadTestCandidates(){
        List<RegimentChunkloadTest.Candidate> result=new ArrayList<>();
        for(List<Group> all:groups.values())for(Group group:all)if(!group.soldiers.isEmpty()){
            String dimension=group.level.dimension().location().toString();
            double sx=0,sz=0;int count=0;
            for(UUID id:group.soldiers){
                Entity entity=group.level.getEntity(id);
                if(entity!=null&&!entity.isRemoved()){
                    sx+=entity.getX();sz+=entity.getZ();count++;
                }
            }
            if(count>0)result.add(new RegimentChunkloadTest.Candidate(group.key(),dimension,
                Mth.floor(sx/count),Mth.floor(sz/count),List.copyOf(group.soldiers)));
        }
        return result;
    }

    private static boolean authorized(ServerPlayer player,Group g){
        return player.serverLevel()==g.level;
    }
    private static List<Group> owned(ServerPlayer p){return groups.getOrDefault(p.getUUID(),List.of());}
    private static Vec3 forward(ServerPlayer p){
        Vec3 look=p.getLookAngle();double len=Math.hypot(look.x,look.z);
        return len>.001?new Vec3(look.x/len,0,look.z/len):new Vec3(0,0,1);
    }
    private static Vec3 lateral(Vec3 forward){return new Vec3(forward.z,0,-forward.x);}
    private Group spawn(ServerPlayer player,boolean hostile,int count,Vec3 where,Vec3 facing){
        if(count<1 || count>MAX_COUNT)return null;
        ServerLevel level=player.serverLevel();
        if(!level.hasChunkAt(BlockPos.containing(where)))return null;
        int y=RegimentGroundHeight.near(level,Mth.floor(where.x),Mth.floor(where.z),where.y);
        if(y==Integer.MIN_VALUE)return null;
        Vec3 origin=new Vec3(where.x,y,where.z);
        Group g=new Group(level,hostile,origin);
        int columns=RegimentFormationKernel.columns(count);
        int rows=RegimentFormationKernel.rows(count,columns);
        double fx=facing.x,fz=facing.z,lx=fz,lz=-fx;
        for(int index=0;index<count;index++){
            double side=((index%columns)-(columns-1)*.5)*1.4;
            double back=((index/columns)-(rows-1)*.5)*1.4;
            double x=origin.x+side*lx-back*fx,z=origin.z+side*lz-back*fz;
            if(!level.hasChunkAt(BlockPos.containing(x,origin.y,z)))continue;
            int ground=RegimentGroundHeight.near(level,Mth.floor(x),Mth.floor(z),origin.y);
            if(ground==Integer.MIN_VALUE)continue;
            Vindicator mob=new Vindicator(net.minecraft.world.entity.EntityType.VINDICATOR,level);
            mob.moveTo(x,ground,z,(float)-Math.toDegrees(Math.atan2(fx,fz)),0);
            mob.getPersistentData().putInt("BannerClaimPatrolSlot",index);
            mob.getPersistentData().putBoolean("bannerclaim_regiment_lab",true);
            mob.setPersistenceRequired();
            mob.setCustomName(Component.literal(hostile?"Hostile Test Regiment":"Friendly Test Regiment"));
            spawning.add(mob.getUUID());
            if(level.addFreshEntity(mob))g.soldiers.add(mob.getUUID());
            spawning.remove(mob.getUUID());
        }
        if(g.soldiers.isEmpty())return null;
        // The one and only controller; there is no laboratory locomotion loop.
        BannerAI.register(g.key(),level,g.soldiers,Mth.floor(origin.x),Mth.floor(origin.z),
            origin,Math.atan2(fx,fz));
        BannerAI.labOrder(g.key(),origin,false);
        groups.computeIfAbsent(player.getUUID(),ignored->new ArrayList<>()).add(g);
        authorizeTargets(player);
        return g;
    }
    /** Operator presets create actual player-owned, persistent kingdom regiments.
     * Old friendly/hostile Lab fixtures remain available for isolated benchmarks. */
    private int spawnTyped(ServerPlayer player,String composition){
        try{
            String message=PatrolManager.spawnAdminPreset(player,composition);
            player.sendSystemMessage(Component.literal("Regiment Lab: "+message));
            return 1;
        }catch(IllegalArgumentException error){return fail(player,error.getMessage());}
    }
    private static void authorizeTargets(ServerPlayer player){
        List<Group> all=owned(player);
        for(Group group:all){
            List<UUID> opponents=new ArrayList<>();
            for(Group other:all)if(group.hostile!=other.hostile && other.level==group.level)
                opponents.addAll(other.soldiers);
            BannerAI.setLabOpponents(group.key(),opponents);
        }
    }
    private int clear(ServerPlayer player){
        running.remove(player.getUUID());
        List<Group> removed=groups.remove(player.getUUID());
        int count=0;
        if(removed!=null)for(Group g:removed){
            BannerAI.unregister(g.key());
            for(UUID id:g.soldiers){
                Entity entity=g.level.getEntity(id);
                if(entity!=null){entity.discard();count++;}
            }
        }
        player.sendSystemMessage(Component.literal("Regiment Lab: cleared "+count+" BannerAI soldiers."));
        return 1;
    }
    private int scenario(ServerPlayer p,String type){
        clear(p);
        Vec3 fx=forward(p),side=lateral(fx);
        Vec3 base=p.position().add(fx.scale(45));
        Group friend=spawn(p,false,type.equals("uneven")?50:100,base,fx);
        if(friend==null)return fail(p,"Could not spawn friendly regiment in loaded terrain.");
        Vec3 opposing=base.add(fx.scale(24)),opposingFace=fx.scale(-1);
        if(type.equals("flank")){opposing=base.add(side.scale(24));opposingFace=side.scale(-1);}
        if(type.equals("rear")){opposing=base.add(fx.scale(-25));opposingFace=fx;}
        if(spawn(p,true,100,opposing,opposingFace)==null)return fail(p,"Could not spawn opposing regiment.");
        if(type.equals("reserves")){
            Group reserve=spawn(p,false,50,base.add(fx.scale(-24)),fx);
            if(reserve!=null){reserve.reserveTicks=200;reserve.reserveGoal=base.add(fx.scale(9));}
        }else if(type.equals("encirclement"))spawn(p,true,50,base.add(side.scale(-25)),side);
        for(Group g:owned(p))if(g!=friend && g.reserveTicks==0){
            Vec3 destination=g.hostile?friend.spawn:opposing;
            BannerAI.labOrder(g.key(),destination,true);
        }
        BannerAI.labOrder(friend.key(),opposing,true);
        p.sendSystemMessage(Component.literal("Regiment Lab "+type+": every soldier controlled by BannerAI. "+
            "Use /regimentlab terrainstatus or /regimentlab productionprofile."));
        return 1;
    }
    private static int fail(ServerPlayer p,String message){p.sendSystemMessage(Component.literal(message));return 0;}
    private int spawnOne(ServerPlayer p,boolean hostile,int count){
        Vec3 dir=forward(p);
        Group g=spawn(p,hostile,count,p.position().add(dir.scale(hostile?68:42)),hostile?dir.scale(-1):dir);
        if(g==null)return fail(p,"No loaded ground for this Regiment Lab test.");
        p.sendSystemMessage(Component.literal("Spawned "+g.soldiers.size()+" "+(hostile?"hostile":"friendly")+" BannerAI soldiers."));
        return 1;
    }
    private int startCurrent(ServerPlayer p,int count,int seconds,boolean combat){
        if(count<1||count>MAX_COUNT||seconds<1||seconds>1800)return 0;
        clear(p);
        Vec3 dir=forward(p),origin=p.position().add(dir.scale(38));
        Group friend=spawn(p,false,count,origin,dir);
        if(friend==null)return fail(p,"No loaded terrain for BannerAI benchmark.");
        if(combat && spawn(p,true,count,origin.add(dir.scale(27)),dir.scale(-1))==null){
            clear(p);return fail(p,"Could not spawn combat opponents.");
        }
        for(Group g:owned(p))BannerAI.labOrder(g.key(),
            g.hostile?origin:origin.add(dir.scale(27)),true);
        running.put(p.getUUID(),new Run(owned(p),seconds));
        p.sendSystemMessage(Component.literal("BannerAI benchmark: "+(combat?"combat":"movement")+
            ", "+owned(p).stream().mapToInt(g->g.soldiers.size()).sum()+" soldiers, "+seconds+
            " seconds. No legacy controller involved."));
        return 1;
    }
    private static int status(ServerPlayer p){
        if(owned(p).isEmpty())return fail(p,"Regiment Lab: no active BannerAI regiments.");
        for(Group group:owned(p)){
            Vec3 center=BannerAI.center(group.key());
            int live=0;for(UUID id:group.soldiers){
                Entity e=group.level.getEntity(id);
                if(e instanceof Mob mob && mob.isAlive())live++;
            }
            p.sendSystemMessage(Component.literal((group.hostile?"Hostile":"Friendly")+
                " BannerAI: "+live+"/"+group.soldiers.size()+" loaded/alive, "+
                BannerAI.columns(group.key())+" columns × "+BannerAI.rows(group.key())+
                " ranks; cohesion "+(int)BannerAI.integrity(group.key())+"%; center "+center));
        }
        return 1;
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent event){
        var root=Commands.literal("regimentlab").requires(s->s.hasPermission(2));
        for(String type:new String[]{"frontline","flank","rear","uneven","reserves","encirclement"}){
            root.then(Commands.literal("scenario").then(Commands.literal(type)
                .executes(c->scenario(c.getSource().getPlayerOrException(),type))));
            root.then(Commands.literal("productionscenario").then(Commands.literal(type)
                .executes(c->scenario(c.getSource().getPlayerOrException(),type))));
        }
        for(RegimentTypes.Role role:RegimentTypes.Role.values()){
            String type=role.name().toLowerCase(java.util.Locale.ROOT);
            root.then(Commands.literal("spawn").then(Commands.literal(type)
                .executes(c->spawnTyped(c.getSource().getPlayerOrException(),role.name()))));
        }
        for(String type:new String[]{"matchlock","rifle","crossbow","reserve"}){
            root.then(Commands.literal("spawn").then(Commands.literal(type)
                .executes(c->spawnTyped(c.getSource().getPlayerOrException(),type.toUpperCase(java.util.Locale.ROOT)))));
        }
        for(boolean hostile:new boolean[]{false,true}){
            root.then(Commands.literal("spawn").then(Commands.literal(hostile?"hostile":"friendly")
                .executes(c->spawnOne(c.getSource().getPlayerOrException(),hostile,100))
                .then(Commands.argument("count",IntegerArgumentType.integer(1,MAX_COUNT))
                    .executes(c->spawnOne(c.getSource().getPlayerOrException(),hostile,
                        IntegerArgumentType.getInteger(c,"count"))))));
        }
        for(boolean combat:new boolean[]{false,true}){
            String name=combat?"currentcombat":"current";
            root.then(Commands.literal("start").then(Commands.literal(name)
                .executes(c->startCurrent(c.getSource().getPlayerOrException(),100,60,combat))
                .then(Commands.argument("count",IntegerArgumentType.integer(1,MAX_COUNT))
                    .executes(c->startCurrent(c.getSource().getPlayerOrException(),
                        IntegerArgumentType.getInteger(c,"count"),60,combat))
                    .then(Commands.argument("seconds",IntegerArgumentType.integer(1,1800))
                        .executes(c->startCurrent(c.getSource().getPlayerOrException(),
                            IntegerArgumentType.getInteger(c,"count"),
                            IntegerArgumentType.getInteger(c,"seconds"),combat))))));
        }
        // Live controls for the running real-HYW GameTest (not synthetic Lab units).
        var siege=Commands.literal("siege");
        siege.then(Commands.literal("status").executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            p.sendSystemMessage(Component.literal(SiegeFullBattlefieldGameTests.liveStatus(p.serverLevel())));
            return 1;
        }));
        var reinforce=Commands.literal("reinforce");
        for(String side:new String[]{"attacker","defender"}){
            var sideNode=Commands.literal(side);
            for(String type:new String[]{"infantry","archers"}){
                sideNode.then(Commands.literal(type)
                    .executes(c->{
                        ServerPlayer p=c.getSource().getPlayerOrException();
                        p.sendSystemMessage(Component.literal(SiegeFullBattlefieldGameTests.reinforce(
                            p.serverLevel(),side.equals("attacker"),type,1)));
                        return 1;
                    })
                    .then(Commands.argument("companies",IntegerArgumentType.integer(1,4))
                        .executes(c->{
                            ServerPlayer p=c.getSource().getPlayerOrException();
                            p.sendSystemMessage(Component.literal(SiegeFullBattlefieldGameTests.reinforce(
                                p.serverLevel(),side.equals("attacker"),type,
                                IntegerArgumentType.getInteger(c,"companies"))));
                            return 1;
                        })));
            }
            reinforce.then(sideNode);
        }
        siege.then(reinforce);
        root.then(siege);
        root.then(Commands.literal("clear").executes(c->clear(c.getSource().getPlayerOrException())));
        root.then(Commands.literal("stop").executes(c->clear(c.getSource().getPlayerOrException())));
        root.then(Commands.literal("terrainstatus").executes(c->status(c.getSource().getPlayerOrException())));
        root.then(Commands.literal("productionprofile").executes(c->{
            c.getSource().sendSuccess(()->Component.literal("BannerAI "+BannerAI.productionCombatProfile()),false);return 1;
        }));
        event.getDispatcher().register(root);
        var bannerRoot=Commands.literal("bannerai")
            .requires(source->source.hasPermission(2))
            .then(Commands.literal("status").executes(ctx->{
                ctx.getSource().sendSuccess(()->Component.literal(BannerAI.status()),false);
                return 1;
            }));
        var perfRoot=Commands.literal("perf")
            .executes(ctx->{
                ctx.getSource().sendSuccess(()->Component.literal(BannerAI.performanceStatus()),false);
                return 1;
            });
        for(String feature:new String[]{"idle","goals","terrain","slots","nav","sync","sweep","facing","markers","virtualize","all"}){
            var featureNode=Commands.literal(feature);
            for(boolean enable:new boolean[]{true,false}){
                featureNode.then(Commands.literal(enable?"on":"off").executes(ctx->{
                    BannerAI.performanceToggle(feature,enable);
                    ctx.getSource().sendSuccess(()->Component.literal(BannerAI.performanceStatus()),true);
                    return 1;
                }));
            }
            perfRoot.then(featureNode);
        }
        var chunkTest=Commands.literal("chunkload")
            .executes(ctx->{ctx.getSource().sendSuccess(()->Component.literal(
                RegimentChunkloadTest.status()),false);return 1;})
            .then(Commands.literal("on").executes(ctx->{
                RegimentChunkloadTest.toggle(ctx.getSource().getServer(),true);
                ctx.getSource().sendSuccess(()->Component.literal(RegimentChunkloadTest.status()),true);return 1;
            }))
            .then(Commands.literal("off").executes(ctx->{
                RegimentChunkloadTest.toggle(ctx.getSource().getServer(),false);
                ctx.getSource().sendSuccess(()->Component.literal(RegimentChunkloadTest.status()),true);return 1;
            }))
            .then(Commands.literal("radius").then(Commands.argument("chunks",IntegerArgumentType.integer(0,2))
                .executes(ctx->{RegimentChunkloadTest.setRadius(ctx.getSource().getServer(),
                    IntegerArgumentType.getInteger(ctx,"chunks"));
                    ctx.getSource().sendSuccess(()->Component.literal(RegimentChunkloadTest.status()),true);return 1;})))
            .then(Commands.literal("budget").then(Commands.argument("chunks",IntegerArgumentType.integer(9,256))
                .executes(ctx->{RegimentChunkloadTest.setBudget(ctx.getSource().getServer(),
                    IntegerArgumentType.getInteger(ctx,"chunks"));
                    ctx.getSource().sendSuccess(()->Component.literal(RegimentChunkloadTest.status()),true);return 1;})))
            .then(Commands.literal("regiments").then(Commands.argument("count",IntegerArgumentType.integer(1,32))
                .executes(ctx->{RegimentChunkloadTest.setRegimentBudget(ctx.getSource().getServer(),
                    IntegerArgumentType.getInteger(ctx,"count"));
                    ctx.getSource().sendSuccess(()->Component.literal(RegimentChunkloadTest.status()),true);return 1;})));
        bannerRoot.then(chunkTest);
        bannerRoot.then(perfRoot);
        event.getDispatcher().register(bannerRoot);
    }
    /** Discard soldiers from old experimental Lab sessions after world reload.
     * A soldier from a live scenario is explicitly recognized by its UUID. */
    @SubscribeEvent public void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!(event.getEntity() instanceof Mob mob) || event.getLevel().isClientSide())return;
        if(!mob.getPersistentData().getBoolean("bannerclaim_regiment_lab"))return;
        UUID id=mob.getUUID();
        if(spawning.contains(id))return;
        for(List<Group> all:groups.values())for(Group group:all)
            if(group.level==event.getLevel() && group.soldiers.contains(id))return;
        mob.discard();
    }
    @SubscribeEvent public void onPlayerLogout(
            net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player){
            List<Group> removed=groups.remove(player.getUUID());
            running.remove(player.getUUID());
            if(removed!=null)for(Group group:removed){
                BannerAI.unregister(group.key());
                for(UUID id:group.soldiers){
                    Entity soldier=group.level.getEntity(id);
                    if(soldier!=null)soldier.discard();
                }
            }
        }
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event){
        for(var entry:groups.entrySet())for(Group group:entry.getValue()){
            if(group.reserveTicks>0 && --group.reserveTicks==0 && group.reserveGoal!=null)
                BannerAI.labOrder(group.key(),group.reserveGoal,true);
        }
        Iterator<Map.Entry<UUID,Run>> it=running.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();Run run=entry.getValue();
            long cumulative=BannerAI.labControllerNanos();
            long step=Math.max(0,cumulative-run.previousNanos);
            run.previousNanos=cumulative;
            run.totalNanos+=step;run.maximumNanos=Math.max(run.maximumNanos,step);
            if(++run.ticks<run.duration)continue;
            ServerPlayer player=event.getServer().getPlayerList().getPlayer(entry.getKey());
            if(player!=null)player.sendSystemMessage(Component.literal(String.format(Locale.ROOT,
                "BannerAI: %d ticks, mean controller %.3f ms/tick, max %.3f ms/tick (all active Lab regiments; not server MSPT).",
                run.ticks,run.totalNanos/(run.ticks*1e6),run.maximumNanos/1e6)));
            it.remove();
        }
    }
    /** Called by the commander network adapter; never performs movement itself. */
    static boolean tryCommand(ServerPlayer player,RegimentCommandPayload packet){
        for(Group group:owned(player))if(group.id.equals(packet.company())){
            if(group.hostile||!authorized(player,group))return true;
            BlockPos goal=packet.destination();String action=packet.action();
            if((action.startsWith("move")||action.startsWith("queue")) &&
                (!player.serverLevel().hasChunkAt(goal)||
                 !player.serverLevel().getWorldBorder().isWithinBounds(goal)||
                 goal.distSqr(player.blockPosition())>256*256))return true;
            BannerAI.order(group.key(),goal,action);
            return true;
        }
        return false;
    }
    static void addLabEntries(ServerPlayer player,List<RegimentSyncPayload.Entry> entries){
        for(Group group:owned(player)){
            if(!authorized(player,group) || entries.size()>=128)continue;
            Vec3 center=BannerAI.center(group.key());
            if(center==null)continue;
            int alive=0;for(UUID id:group.soldiers){
                Entity entity=group.level.getEntity(id);
                if(entity instanceof Mob mob && mob.isAlive())alive++;
            }
            if(alive==0)continue;
            String title=(group.hostile?"Hostile":"Friendly")+" BannerAI ["+
                (BannerAI.routed(group.key())?"Routed":"Ready")+" "+(int)BannerAI.integrity(group.key())+"%]";
            entries.add(new RegimentSyncPayload.Entry(group.id,title,center.x,center.y,center.z,
                alive,true,BannerAI.heading(group.key()),BannerAI.columns(group.key()),BannerAI.rows(group.key()),
                group.role.name(),BannerAI.formation(group.key())));
        }
    }
}
