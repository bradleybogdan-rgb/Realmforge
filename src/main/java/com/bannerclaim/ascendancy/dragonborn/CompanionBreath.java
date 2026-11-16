package com.bannerclaim.ascendancy.dragonborn;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class CompanionBreath {
    static final double REACH=16 * DragonCompanionCombat.EMPOWERMENT;
    static final double SPLASH_RADIUS=3.25;
    private static final double SPREAD=.24;

    private static final int TRAINED = 8;

    enum Kind {
        FIRE(2), POISON(5), STORM(6);

        private final int signal;

        Kind(int signal) {
            this.signal = signal;
        }

        int animation(boolean trained) {
            return trained ? signal | TRAINED : signal;
        }
    }

    private CompanionBreath(){}

    static Kind kind(int signal){
        return switch(signal & ~TRAINED){case 2 -> Kind.FIRE;case 5 -> Kind.POISON;case 6 -> Kind.STORM;default -> null;};
    }

    static boolean trained(int signal) {
        return (signal & TRAINED) != 0;
    }

    static Vec3 mouth(DragonCompanion dragon){
        Vec3 forward=Vec3.directionFromRotation(0,dragon.getYRot());
        return dragon.getEyePosition().add(forward.scale(dragon.getBbWidth()*.72));
    }

    static BlockHitResult trace(DragonCompanion dragon,Vec3 from,Vec3 to){
        return dragon.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,dragon));
    }

    static Vec3 crosswind(Vec3 aim){
        Vec3 side=aim.cross(new Vec3(0,1,0)).normalize();
        return side.lengthSqr()<.01?new Vec3(1,0,0):side;
    }

    static List<BlockHitResult> impacts(DragonCompanion dragon,Vec3 mouth,Vec3 aim){
        Vec3 side=crosswind(aim),up=side.cross(aim);
        var impacts=new ArrayList<BlockHitResult>(7);
        for(Vec3 offset:List.of(Vec3.ZERO,side.scale(SPREAD),side.scale(-SPREAD),
                up.scale(SPREAD),up.scale(-SPREAD),side.add(up).scale(-.17),side.subtract(up).scale(.17))){
            var hit=trace(dragon,mouth,mouth.add(aim.add(offset).normalize().scale(REACH)));
            if(hit.getType()==HitResult.Type.BLOCK)impacts.add(hit);
        }
        return impacts;
    }

    static Vec3 surface(BlockHitResult hit){
        var normal=hit.getDirection().getNormal();
        return hit.getLocation().add(normal.getX()*.09,normal.getY()*.09,normal.getZ()*.09);
    }

    record Spill(Vec3 position, Vec3 direction, Direction face, int step) {}

    static List<Spill> spill(DragonCompanion dragon, BlockHitResult impact, Vec3 incoming, boolean trained) {
        Direction face = impact.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 origin = surface(impact);
        Vec3 forward = incoming.subtract(normal.scale(incoming.dot(normal))).normalize();
        if (forward.lengthSqr() < .01) forward = face.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, -1, 0);
        Vec3 side = normal.cross(forward);
        boolean floor = face == Direction.UP;
        Vec3 raised = normal.scale(floor ? 1.08 : .32);
        int branches = trained ? 3 : 2;
        int length = trained ? 7 : 5;
        List<Spill> samples = new ArrayList<>((2 * branches + 1) * length);
        for (int branch = -branches; branch <= branches; branch++) {
            double angle = branch * .46;
            Vec3 direction = forward.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
            Vec3 last = origin;
            for (int step = 1; step <= length; step++) {
                Vec3 next = last.add(direction.scale(.85));
                if (trace(dragon, last, next).getType() == HitResult.Type.BLOCK
                        && (!floor || trace(dragon, last, last.add(raised)).getType() == HitResult.Type.BLOCK
                        || trace(dragon, last.add(raised), next.add(raised)).getType() == HitResult.Type.BLOCK)) break;
                BlockHitResult ground = trace(dragon, next.add(raised), next.subtract(normal.scale(1.05)));
                if (ground.getType() != HitResult.Type.BLOCK || ground.getDirection() != face) break;
                last = surface(ground);
                samples.add(new Spill(last, direction, face, step));
            }
        }
        return samples;
    }

    static boolean inCone(Vec3 offset,Vec3 aim){
        double distance=offset.length();
        return distance<=REACH&&distance>.001&&offset.dot(aim)>=distance*.952;
    }

}
