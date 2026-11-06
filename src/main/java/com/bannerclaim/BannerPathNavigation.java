package com.bannerclaim;

import dev.bannerpath.core.Grid;
import dev.bannerpath.core.Grid.Pos;
import dev.bannerpath.core.RouteService;
import dev.bannerpath.neoforge.SnapshotBuilder;
import dev.bannerpath.neoforge.SoldierPathDriver;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Opt-in replacement navigation for company-controlled, ground-based mobs.
 * No vanilla navigation searches are performed by this class. All world reads
 * and completion applications occur on the game server thread.
 */
final class BannerPathNavigation {
    private static final RouteService ROUTES = new RouteService(2, 128);
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static long tickMarker = Long.MIN_VALUE;
    private static final class State {
        final SoldierPathDriver driver;
        BlockPos target;
        boolean pending;
        long retry;
        long serial;
        State(Mob mob) { driver = new SoldierPathDriver(mob); }
    }
    private BannerPathNavigation() {}
    static void stop(Mob mob) {
        State state=STATES.remove(mob.getUUID());
        if(state!=null) { state.serial++; state.driver.clear(); }
        mob.getMoveControl().setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),0);
    }
    static void tick(Mob mob, BlockPos goal) {
        if(!(mob.level() instanceof ServerLevel level) || !mob.isAlive())return;
        long tick=level.getGameTime();
        if(tickMarker!=tick){tickMarker=tick; ROUTES.drain(64);}
        State state=STATES.computeIfAbsent(mob.getUUID(),k->new State(mob));
        if(state.target==null || state.target.distSqr(goal)>9){
            state.serial++; state.target=goal.immutable();state.driver.clear();state.pending=false;state.retry=0;
        }
        if(state.driver.tick(1.15))return;
        if(state.pending || tick<state.retry)return;
        // Bounded 49x49 snapshot: route toward a local intermediate goal;
        // repeatedly advance the snapshot window for distant orders.
        BlockPos start=mob.blockPosition();
        double dx=goal.getX()-start.getX(),dz=goal.getZ()-start.getZ();
        double dist=Math.hypot(dx,dz), fraction=dist>20?20/dist:1;
        BlockPos intermediate=BlockPos.containing(start.getX()+dx*fraction,start.getY(),start.getZ()+dz*fraction);
        BlockPos min=start.offset(-24,-4,-24);
        Grid grid=SnapshotBuilder.capture(level,min,49,9,49);
        Pos from=nearest(grid,start,3),to=nearest(grid,intermediate,5);
        if(from==null||to==null){state.retry=tick+20;return;}
        RouteService.Key key=new RouteService.Key(level.dimension().location().toString(),
            min.toShortString(),tick/20,from,to,1,2,4500);
        state.pending=true;
        long serial=++state.serial;
        boolean accepted=ROUTES.request(key,grid,result->{
            if(STATES.get(mob.getUUID())!=state || state.serial!=serial)return;
            state.pending=false;
            if(!mob.isAlive() || mob.level()!=level)return;
            if(!result.route().points().isEmpty() && result.route().points().size()>1)
                state.driver.install(result.route());
            state.retry=level.getGameTime()+(result.route().reached()?10:20);
        });
        if(!accepted){state.pending=false;state.retry=tick+10;}
    }
    private static Pos nearest(Grid grid,BlockPos pos,int radius){
        Pos best=null;double distance=Double.MAX_VALUE;
        for(int y=-2;y<=2;y++)for(int z=-radius;z<=radius;z++)for(int x=-radius;x<=radius;x++){
            Pos candidate=new Pos(pos.getX()+x,pos.getY()+y,pos.getZ()+z);
            if(!grid.open(candidate))continue;
            double d=x*x+y*y*2+z*z;
            if(d<distance){best=candidate;distance=d;}
        }
        return best;
    }
}
