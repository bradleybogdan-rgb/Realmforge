package dev.bannerpath.neoforge;

import dev.bannerpath.core.Grid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Server-thread-only sampling. Air with solid walkable support and head clearance. */
public final class SnapshotBuilder {
    private SnapshotBuilder(){}
    public static Grid capture(ServerLevel level, BlockPos min,int sx,int sy,int sz){
        byte[] cells=new byte[Math.multiplyExact(Math.multiplyExact(sx,sy),sz)];
        BlockPos.MutableBlockPos p=new BlockPos.MutableBlockPos();
        for(int y=0;y<sy;y++)for(int z=0;z<sz;z++)for(int x=0;x<sx;x++){
            int wx=min.getX()+x,wy=min.getY()+y,wz=min.getZ()+z;
            // Never synchronously load distant chunks for navigation.
            if(!level.hasChunk(wx>>4,wz>>4))continue;
            p.set(wx,wy,wz);
            if(wy<=level.getMinBuildHeight()||wy+1>=level.getMaxBuildHeight())continue;
            BlockState feet=level.getBlockState(p);
            FluidState fluid=level.getFluidState(p);
            if(!feet.getCollisionShape(level,p).isEmpty()||!fluid.isEmpty())continue;
            p.move(0,1,0);BlockState head=level.getBlockState(p);
            if(!head.getCollisionShape(level,p).isEmpty())continue;
            p.move(0,-2,0);BlockState ground=level.getBlockState(p);
            if(ground.getCollisionShape(level,p).isEmpty())continue;
            cells[(y*sz+z)*sx+x]=1;
        }
        return new Grid(min.getX(),min.getY(),min.getZ(),sx,sy,sz,cells);
    }
}
