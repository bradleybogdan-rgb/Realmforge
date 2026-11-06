package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finds the walkable floor close to an existing regiment/soldier elevation.
 *
 * A heightmap is the TOPMOST blocking surface, not necessarily the surface a
 * soldier occupies. Snow on leaves, roofs, bridges and rock overhangs can be
 * many blocks above an army marching underneath them. Treating that surface as
 * the regiment's ground caused a phantom obstruction beneath its floating
 * banner, and made the ground selection outline appear in the treetops.
 *
 * Fast path: one heightmap lookup on normal exposed terrain. Only when the
 * top surface disagrees with the current feet height do we inspect a small
 * vertical window. No path searches, new chunks or world-height scans.
 */
final class RegimentGroundHeight {
    private RegimentGroundHeight() {}

    static int near(Level level,int x,int z,double feetY){
        if(!Double.isFinite(feetY) || !level.hasChunk(x>>4,z>>4))return Integer.MIN_VALUE;
        int top=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        // On ordinary exposed ground, the heightmap already identifies the
        // correct surface. Avoid extra block-state reads for every soldier.
        if(Math.abs(top-feetY)<.75 && headroom(level,x,top,z))return top;
        // Formation locomotion crosses rivers on the water surface. A fluid
        // column has no solid standable floor at the soldiers' current Y, so
        // the previous lookup returned MIN_VALUE and blocked every bank exit.
        int nearbyWater=waterSurface(level,x,z,feetY);
        if(nearbyWater!=Integer.MIN_VALUE)return nearbyWater;
        int reference=Mth.floor(feetY+.5);
        int low=Math.max(level.getMinBuildHeight()+1,reference-5);
        int high=Math.min(level.getMaxBuildHeight()-2,reference+3);
        // Try the current walking level first, then nearby rises and drops.
        // This is deliberately NOT a search for the highest block in the column.
        for(int distance=0;distance<=5;distance++){
            int up=reference+distance,down=reference-distance;
            if(up<=high && standable(level,x,up,z))return up;
            if(distance!=0 && down>=low && standable(level,x,down,z))return down;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean standable(Level level,int x,int feetY,int z){
        BlockPos support=new BlockPos(x,feetY-1,z);
        BlockState floor=level.getBlockState(support);
        VoxelShape shape=floor.getCollisionShape(level,support);
        // Reject air, very thin snow as a support block, and fences whose
        // collision box projects well above the candidate feet elevation.
        if(shape.isEmpty() || shape.max(Direction.Axis.Y)<.48
            || shape.max(Direction.Axis.Y)>1.05)return false;
        BlockPos feet=support.above(),head=feet.above();
        if(!level.getFluidState(feet).isEmpty() || !level.getFluidState(head).isEmpty())return false;
        // A shallow snow layer at feet level is fine; a wall or roof is not.
        VoxelShape feetShape=level.getBlockState(feet).getCollisionShape(level,feet);
        if(!feetShape.isEmpty() && feetShape.max(Direction.Axis.Y)>.35)return false;
        return level.getBlockState(head).getCollisionShape(level,head).isEmpty()
            && headroom(level,x,feetY,z);
    }
    /** Reject canopies/low branches in the soldier's actual head clearance.
     * Route, center, and slot movement all use this one height sampler. */
    private static boolean headroom(Level level,int x,int feetY,int z){
        BlockPos upper=new BlockPos(x,feetY+2,z);
        VoxelShape shape=level.getBlockState(upper).getCollisionShape(level,upper);
        return shape.isEmpty() || shape.min(Direction.Axis.Y)>=.75;
    }
    /** Surface Y near an already swimming soldier; never mistake the riverbed
     * for the walkable surface and never load a new chunk. */
    private static int waterSurface(Level level,int x,int z,double reference){
        int center=Mth.floor(reference);
        for(int y=center+3;y>=center-5;y--){
            BlockPos pos=new BlockPos(x,y,z);
            if(level.getFluidState(pos).is(FluidTags.WATER)
                && !level.getFluidState(pos.above()).is(FluidTags.WATER)
                && level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()
                && headroom(level,x,y+1,z)){
                // Never choose river water several blocks below someone
                // marching on a bridge or solid bank.
                boolean submerged=level.getFluidState(new BlockPos(x,center,z)).is(FluidTags.WATER);
                if(Math.abs(y+1-reference)<=(submerged?3.5:1.45))return y+1;
            }
        }
        return Integer.MIN_VALUE;
    }

}
