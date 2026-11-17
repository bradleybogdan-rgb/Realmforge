package com.bannerclaim;

import java.util.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Maps the designed block states to navigation flags without reading or loading the world. */
final class HoldNavigationBlocks {
    private HoldNavigationBlocks(){}
    static byte classify(BlockState b){
        if(!b.getFluidState().isEmpty())return 0;
        String n=HoldClearanceBlocks.name(b);
        if(n.endsWith("_door")&&!n.endsWith("_trapdoor")||n.endsWith("_fence_gate")){
            int flags=HoldNavigationPlan.DOOR;
            if(b.hasProperty(BlockStateProperties.OPEN)&&b.getValue(BlockStateProperties.OPEN))flags|=HoldNavigationPlan.OPEN;
            if(!n.equals("iron_door"))flags|=HoldNavigationPlan.MANUAL;
            return (byte)flags;
        }
        if(b.is(Blocks.LADDER))return HoldNavigationPlan.OPEN|HoldNavigationPlan.LADDER;
        if(HoldClearanceBlocks.empty(b)||n.endsWith("_carpet")||n.endsWith("banner")||n.endsWith("_pressure_plate"))
            return HoldNavigationPlan.OPEN;
        if(b.getBlock() instanceof StairBlock||b.getBlock() instanceof SlabBlock)
            return HoldNavigationPlan.SUPPORT|HoldNavigationPlan.STEP;
        if(n.endsWith("_fence")||n.endsWith("_wall")||n.endsWith("_pane")||n.endsWith("_trapdoor")||
            n.endsWith("_bed")||n.endsWith("_sign")||n.equals("iron_bars"))return 0;
        return (byte)(b.isSolid()&&!b.hasBlockEntity()?HoldNavigationPlan.SUPPORT:0);
    }
    static byte[] flags(BlockState[] cells){
        Map<BlockState,Byte> cache=new HashMap<>();
        byte[] flags=new byte[cells.length];
        for(int i=0;i<cells.length;i++)flags[i]=cache.computeIfAbsent(cells[i],HoldNavigationBlocks::classify);
        return flags;
    }
    record Summary(int infantry,int infantryUpper,int player,int playerDoors,int doors,int playerUpper,int upper) {
        @Override public String toString(){return "infantry="+infantry+" elevated="+infantryUpper+
            " player="+player+" doorPositions="+playerDoors+"/"+doors+" elevatedPositions="+playerUpper+"/"+upper;}
    }
    static Summary populateSpawns(BlockState[] cells,int w,int h,int d,int cx,int cy,int cz,
                                  List<int[]> inside,List<int[]> upper){
        int ground=HoldClearancePlan.ground(HoldClearancePlan.tier(w)),plane=w*d;
        byte[] flags=flags(cells);
        var infantry=HoldNavigationPlan.scan(flags,w,h,d,cx,cy,cz,ground,false);
        var player=HoldNavigationPlan.scan(flags,w,h,d,cx,cy,cz,ground,true);
        // Actual spawn cells must be air with solid footing; doors and ladders
        // can connect the player graph but are never selected as spawn points.
        int lowCount=0,highCount=0;
        for(int i=infantry.reached().nextSetBit(0);i>=0;i=infantry.reached().nextSetBit(i+1)){
            int x=i%w,z=(i/w)%d,y=i/plane;
            if(x<2||x>=w-2||z<2||z>=d-2||y<ground+1||
                Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2||
                !cells[i].isAir()||!cells[i+plane].isAir()||!cells[i-plane].isSolid())continue;
            if(y>=ground+5)highCount++;else lowCount++;
        }
        // Evenly sample each connected stratum; bound per-template memory.
        int lowStride=Math.max(1,(lowCount+255)/256),highStride=Math.max(1,(highCount+127)/128);
        int l=0,u=0;
        for(int i=infantry.reached().nextSetBit(0);i>=0;i=infantry.reached().nextSetBit(i+1)){
            int x=i%w,z=(i/w)%d,y=i/plane;
            if(x<2||x>=w-2||z<2||z>=d-2||y<ground+1||
                Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2||
                !cells[i].isAir()||!cells[i+plane].isAir()||!cells[i-plane].isSolid())continue;
            if(y>=ground+5){if(u++%highStride==0)upper.add(new int[]{x,y,z});}
            else if(l++%lowStride==0)inside.add(new int[]{x,y,z});
        }
        return new Summary(infantry.total(),infantry.upperReached(),player.total(),player.doorsReached(),
            player.doors(),player.upperReached(),player.upper());
    }
}
