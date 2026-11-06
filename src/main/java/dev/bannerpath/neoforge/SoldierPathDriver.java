package dev.bannerpath.neoforge;

import dev.bannerpath.core.Grid.Pos;
import dev.bannerpath.core.RouteFinder.Route;
import net.minecraft.world.entity.Mob;
import java.util.List;

/** Call from soldier movement-goal tick, not in parallel with competing vanilla movement goals. */
public final class SoldierPathDriver {
    private final Mob mob;
    private List<Pos> points=List.of();private int next=0;private int stalled=0;
    private double lastX,lastY,lastZ;
    public SoldierPathDriver(Mob mob){this.mob=mob;lastX=mob.getX();lastY=mob.getY();lastZ=mob.getZ();}
    public void install(Route route){points=route.points();next=0;stalled=0;}
    /** Return false if route exhausted or stuck; caller should schedule a repair. */
    public boolean tick(double speed){
        if(next>=points.size())return false;
        Pos p=points.get(next);
        double x=p.x()+0.5,y=p.y(),z=p.z()+0.5;
        if(mob.distanceToSqr(x,y,z)<0.55*0.55){next++;return next<points.size();}
        mob.getMoveControl().setWantedPosition(x,y,z,speed);
        if(y>mob.getY()+0.45&&mob.horizontalCollision&&mob.onGround())mob.getJumpControl().jump();
        if(++stalled>=20){
            double dist=(mob.getX()-lastX)*(mob.getX()-lastX)+(mob.getZ()-lastZ)*(mob.getZ()-lastZ)+(mob.getY()-lastY)*(mob.getY()-lastY);
            lastX=mob.getX();lastY=mob.getY();lastZ=mob.getZ();stalled=0;
            if(dist<0.18*0.18)return false;
        }
        return true;
    }
    public boolean finished(){return next>=points.size();}
    public void clear(){points=List.of();next=0;}
}
