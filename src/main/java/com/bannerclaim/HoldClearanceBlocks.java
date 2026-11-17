package com.bannerclaim;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** State-preserving adapter for the V4 layout pass. Old variants never enter this code. */
final class HoldClearanceBlocks {
    private HoldClearanceBlocks(){}
    static final BlockState AIR=Blocks.AIR.defaultBlockState();
    record Prepared(BlockState[] cells,int cx,int cy,int cz) {}
    static Prepared prepare(int w,int h,int d,BlockState[] source,long seed){
        int tier=HoldClearancePlan.tier(w);
        if(tier==0||w!=d)throw new IllegalArgumentException("Unknown authored hold dimensions");
        BlockState[] cells=source.clone();
        HoldClearancePlan.Grid grid=grid(w,h,d,cells);
        HoldClearancePlan.rework(grid,tier,seed);
        int g=HoldClearancePlan.ground(tier);
        if(!HoldClearancePlan.baselineClear(grid,tier))throw new IllegalStateException("V4 authored building clearance failed");
        HoldClearancePlan.Paths paths=HoldClearancePlan.paths(grid,g,w/2,d/2);
        if(!paths.ok())throw new IllegalStateException("V4 ground circulation failed: "+paths);
        return new Prepared(cells,w/2,g+1,d/2);
    }
    static String name(BlockState b){return BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();}
    static boolean empty(BlockState b){return b.isAir()||b.is(Blocks.STRUCTURE_VOID);}
    static boolean door(BlockState b){String n=name(b);return n.endsWith("_door")&&!n.endsWith("_trapdoor");}
    static boolean passable(BlockState b){
        if(empty(b)||door(b))return true;
        String n=name(b);
        return n.endsWith("_fence_gate")||n.endsWith("_carpet")||n.endsWith("banner")||n.endsWith("_pressure_plate");
    }
    static HoldClearancePlan.Grid grid(int w,int h,int d,BlockState[] cells){
        return new HoldClearancePlan.Grid(){
            int at(int x,int y,int z){return (y*d+z)*w+x;}
            BlockState get(int x,int y,int z){return cells[at(x,y,z)];}
            public int w(){return w;}public int h(){return h;}public int d(){return d;}
            public boolean empty(int x,int y,int z){return HoldClearanceBlocks.empty(get(x,y,z));}
            public boolean walkThrough(int x,int y,int z){return passable(get(x,y,z));}
            public boolean floor(int x,int y,int z){BlockState b=get(x,y,z);return b.isSolid()&&!passable(b);}
            public boolean door(int x,int y,int z){return HoldClearanceBlocks.door(get(x,y,z));}
            public void clear(int x,int y,int z){cells[at(x,y,z)]=AIR;}
            public void put(int x,int y,int z,HoldClearancePlan.Kind k){
                cells[at(x,y,z)]=switch(k){
                    case AIR->AIR;case PAVING->Blocks.COBBLESTONE.defaultBlockState();
                    case STONE->Blocks.STONE_BRICKS.defaultBlockState();
                    case POST->Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
                    case WALL,TRIM,BENCH->Blocks.SPRUCE_PLANKS.defaultBlockState();
                    case EAST->Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST);
                    case WEST->Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.WEST);
                    case ROOF->Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    case WINDOW->Blocks.GLASS.defaultBlockState();case WORKBENCH->Blocks.CRAFTING_TABLE.defaultBlockState();
                    case BEDROLL->Blocks.HAY_BLOCK.defaultBlockState();
                };
            }
            public void move(int x0,int x1,int z0,int z1,int firstY,int dx,int dz){
                int ww=x1-x0+1,dd=z1-z0+1;
                if(x0+dx<0||x1+dx>=w||z0+dz<0||z1+dz>=d)throw new IllegalStateException("Moved building outside bounds");
                BlockState[] packed=new BlockState[ww*dd*(h-firstY)];int k=0;
                for(int y=firstY;y<h;y++)for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
                    packed[k++]=get(x,y,z);clear(x,y,z);
                }
                k=0;
                for(int y=firstY;y<h;y++)for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
                    BlockState b=packed[k++];if(HoldClearanceBlocks.empty(b))continue;
                    if(!empty(x+dx,y,z+dz))throw new IllegalStateException("Authored module collision");
                    cells[at(x+dx,y,z+dz)]=b;
                }
            }
            public void moveOutpostTower(){
                if(w!=41||d!=41||h!=24)throw new IllegalStateException("Unexpected outpost shape");
                BlockState[] tower=new BlockState[11*11*(h-1)];int k=0;
                for(int y=1;y<h;y++)for(int z=3;z<=13;z++)for(int x=15;x<=25;x++){
                    if(z==3&&y<=10){tower[k++]=AIR;continue;}
                    tower[k++]=get(x,y,z);clear(x,y,z);
                }
                // Conflicting original side houses and projecting roofs are removed as a unit.
                for(int y=1;y<h;y++)for(int z=5;z<=25;z++)for(int x=4;x<=36;x++)
                    if(x<=14||x>=26)clear(x,y,z);
                k=0;
                for(int y=1;y<h;y++)for(int z=3;z<=13;z++)for(int x=15;x<=25;x++){
                    BlockState b=tower[k++];if(HoldClearanceBlocks.empty(b))continue;
                    if(!empty(x,y,z+4))throw new IllegalStateException("Outpost tower collision");
                    cells[at(x,y,z+4)]=b;
                }
            }
        };
    }
}
