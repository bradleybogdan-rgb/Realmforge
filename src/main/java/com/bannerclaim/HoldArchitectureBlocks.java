package com.bannerclaim;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Bridges the original geometry planner to the version-pinned Minecraft block grid. */
final class HoldArchitectureBlocks {
    private HoldArchitectureBlocks() {}
    record Result(BlockState[] cells,int height,int features,HoldCompositionPlan.Report composition) {}
    private record Materials(String stone,String post,String wall,String roof,String stairs,String trim){}
    private static Materials materials(String culture){
        return switch(culture){
            case "desert_sultanate"->new Materials("sandstone","cut_sandstone","smooth_sandstone","smooth_sandstone","smooth_sandstone_stairs","chiseled_sandstone");
            case "woodland_ranger"->new Materials("mossy_stone_bricks","stripped_dark_oak_log","dark_oak_planks","spruce_planks","spruce_stairs","dark_oak_planks");
            case "dwarven"->new Materials("tuff_bricks","polished_tuff","tuff_bricks","polished_tuff","polished_tuff_stairs","chiseled_tuff_bricks");
            case "elvish"->new Materials("polished_diorite","stripped_birch_log","quartz_bricks","dark_oak_planks","dark_oak_stairs","smooth_quartz");
            case "orcish"->new Materials("deepslate_bricks","stripped_acacia_log","acacia_planks","dark_oak_planks","dark_oak_stairs","polished_deepslate");
            case "undead"->new Materials("deepslate_bricks","polished_deepslate","cracked_deepslate_bricks","deepslate_tiles","deepslate_tile_stairs","deepslate_bricks");
            case "demon"->new Materials("polished_blackstone_bricks","stripped_crimson_stem","crimson_planks","polished_blackstone_bricks","polished_blackstone_brick_stairs","gilded_blackstone");
            default->new Materials("stone_bricks","stripped_spruce_log","spruce_planks","dark_oak_planks","dark_oak_stairs","spruce_planks");
        };
    }
    private static BlockState state(String name){
        ResourceLocation key=ResourceLocation.fromNamespaceAndPath("minecraft",name);
        if(!BuiltInRegistries.BLOCK.containsKey(key))throw new IllegalStateException("Missing architecture block "+key);
        return BuiltInRegistries.BLOCK.get(key).defaultBlockState();
    }
    private static BlockState[] materialStates(String culture){
        Materials m=materials(culture);
        BlockState[] states=new BlockState[HoldArchitecturePlan.Kind.values().length];
        for(var kind:HoldArchitecturePlan.Kind.values()){
            states[kind.ordinal()]=switch(kind){
                case STONE->state(m.stone);case POST->state(m.post);case WALL->state(m.wall);
                case ROOF->state(m.roof);case TRIM, BENCH->state(m.trim);
                case NORTH->state(m.stairs).setValue(StairBlock.FACING,Direction.NORTH);
                case EAST->state(m.stairs).setValue(StairBlock.FACING,Direction.EAST);
                case SOUTH->state(m.stairs).setValue(StairBlock.FACING,Direction.SOUTH);
                case WEST->state(m.stairs).setValue(StairBlock.FACING,Direction.WEST);
                case GLASS->Blocks.GLASS.defaultBlockState();
                case WORKBENCH->Blocks.CRAFTING_TABLE.defaultBlockState();
                case HAY->Blocks.HAY_BLOCK.defaultBlockState();
                case ANVIL->Blocks.ANVIL.defaultBlockState();
            };
        }
        return states;
    }
    private static int index(int x,int y,int z,int w,int d){return (y*d+z)*w+x;}
    private static HoldCompositionPlan.Report compose(String culture,int tier,int w,int h,int d,int cx,int cz,
            int[] flags,BlockState[] cells,int rotation,Rotation turn,long seed){
        Materials m=materials(culture);
        BlockState[] states=new BlockState[HoldCompositionPlan.Kind.values().length];
        for(var kind:HoldCompositionPlan.Kind.values())states[kind.ordinal()]=switch(kind){
            case AIR->Blocks.AIR.defaultBlockState();
            case STONE->state(m.stone);case POST->state(m.post);case WALL->state(m.wall);
            case FLOOR->state(m.wall);case GLASS->Blocks.GLASS.defaultBlockState();
            case TRIM,BENCH->state(m.trim);case ROOF->state(m.roof);
            case NORTH->state(m.stairs).setValue(StairBlock.FACING,Direction.NORTH);
            case EAST->state(m.stairs).setValue(StairBlock.FACING,Direction.EAST);
            case SOUTH->state(m.stairs).setValue(StairBlock.FACING,Direction.SOUTH);
            case WEST->state(m.stairs).setValue(StairBlock.FACING,Direction.WEST);
            case LADDER_N->Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.NORTH);
            case LADDER_E->Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.EAST);
            case LADDER_S->Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.SOUTH);
            case LADDER_W->Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.WEST);
            case WORKBENCH->Blocks.CRAFTING_TABLE.defaultBlockState();case HAY->Blocks.HAY_BLOCK.defaultBlockState();
        };
        for(int i=0;i<states.length;i++)states[i]=states[i].rotate(turn);
        java.util.Map<BlockState,Boolean> cuttable=new java.util.HashMap<>();
        HoldCompositionPlan.Grid grid=new HoldCompositionPlan.Grid(){
            private int at(int x,int y,int z){
                return index(HoldVariationPlan.x(x,z,w,rotation),y,HoldVariationPlan.z(x,z,d,rotation),w,d);
            }
            public boolean clear(int x,int y,int z){
                BlockState s=cells[at(x,y,z)];return s.isAir()||s.is(Blocks.STRUCTURE_VOID);
            }
            public boolean solid(int x,int y,int z){
                BlockState s=cells[at(x,y,z)];return s.isSolid()&&!s.hasBlockEntity();
            }
            public boolean masonry(int x,int y,int z){
                BlockState s=cells[at(x,y,z)];
                return cuttable.computeIfAbsent(s,b->{
                    String n=BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
                    return b.isSolid()&&!b.hasBlockEntity()&&(n.endsWith("_bricks")||n.endsWith("_planks")||
                        n.endsWith("_log")||n.endsWith("_wood")||n.endsWith("_stem")||n.endsWith("_stone")||
                        n.contains("sandstone")||n.equals("polished_diorite")||n.equals("polished_tuff")||
                        n.equals("polished_deepslate")||n.equals("polished_blackstone")||n.equals("polished_andesite"));
                });
            }
            public boolean reserved(int x,int z){
                if(Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2)return true;
                for(int i=0;i+2<flags.length;i+=3)
                    if(Math.abs(x-flags[i])<=2&&Math.abs(z-flags[i+2])<=2)return true;
                return false;
            }
            public void move(HoldCompositionPlan.Move m,int ground,int height){
                // Stage the complete source first; translations may overlap their original plot.
                int width=m.x1()-m.x0()+1,depth=m.z1()-m.z0()+1;
                BlockState[] packed=new BlockState[width*depth*(height-ground-1)];
                int i=0;
                for(int y=ground+1;y<height;y++)for(int z=m.z0();z<=m.z1();z++)for(int x=m.x0();x<=m.x1();x++){
                    int idx=at(x,y,z);BlockState s=cells[idx];packed[i++]=s;
                    if(!s.isAir()&&!s.is(Blocks.STRUCTURE_VOID))cells[idx]=Blocks.AIR.defaultBlockState();
                }
                i=0;
                for(int y=ground+1;y<height;y++)for(int z=m.z0();z<=m.z1();z++)for(int x=m.x0();x<=m.x1();x++){
                    BlockState s=packed[i++];
                    if(!s.isAir()&&!s.is(Blocks.STRUCTURE_VOID))cells[at(x+m.dx(),y,z+m.dz())]=s;
                }
            }
            public void apply(java.util.List<HoldCompositionPlan.Edit> edits){
                for(var e:edits){var p=e.pos();cells[at(p.x(),p.y(),p.z())]=states[e.kind().ordinal()];}
            }
        };
        return HoldCompositionPlan.generate(grid,w,h,d,tier,culture,seed);
    }
    static Result apply(String name,int w,int oldHeight,int d,int cx,int cz,BlockState[] authored,
                        int[] originalFlags,HoldVariationFeatures.Result detail){
        if(!HoldVariationPlan.structural(name))return new Result(detail.cells(),oldHeight,0,new HoldCompositionPlan.Report(0,0,0));
        String id=HoldVariationPlan.base(name);
        String culture=id.substring("bannerclaim_".length(),id.indexOf("_riverstone_tier"));
        int tierStart=id.indexOf("_riverstone_tier")+"_riverstone_tier".length();
        int tier=Integer.parseInt(id.substring(tierStart,tierStart+1));
        int h=HoldArchitecturePlan.height(tier,oldHeight);
        BlockState[] cells=Arrays.copyOf(detail.cells(),w*d*h);
        Arrays.fill(cells,detail.cells().length,cells.length,Blocks.STRUCTURE_VOID.defaultBlockState());
        int rotation=detail.rotation();
        Rotation turn=switch(rotation){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};
        HoldCompositionPlan.Report composition=new HoldCompositionPlan.Report(0,0,0);
        if(HoldVariationPlan.composition(name))
            composition=compose(culture,tier,w,h,d,cx,cz,originalFlags,cells,rotation,turn,HoldVariationPlan.seed(name));
        HoldArchitecturePlan.Grid grid=new HoldArchitecturePlan.Grid(){
            private BlockState current(int x,int y,int z){
                return cells[index(HoldVariationPlan.x(x,z,w,rotation),y,HoldVariationPlan.z(x,z,d,rotation),w,d)];
            }
            private boolean protectedCell(int x,int z){
                if(Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2)return true;
                for(int i=0;i+2<originalFlags.length;i+=3)if(Math.abs(x-originalFlags[i])<=2&&Math.abs(z-originalFlags[i+2])<=2)return true;
                return false;
            }
            public boolean clear(int x,int y,int z){BlockState s=current(x,y,z);return !protectedCell(x,z)&&(s.isAir()||s.is(Blocks.STRUCTURE_VOID));}
            public boolean support(int x,int y,int z){BlockState s=current(x,y,z);return s.isSolid()&&!s.hasBlockEntity();}
            public boolean courtyard(int x,int y,int z){BlockState s=authored[index(x,y,z,w,d)];return s.is(Blocks.ANDESITE)||s.is(Blocks.COBBLESTONE);}
        };
        List<HoldArchitecturePlan.Feature> features=HoldArchitecturePlan.generate(grid,w,h,d,tier,culture,HoldVariationPlan.seed(name));
        BlockState[] states=materialStates(culture);
        int accepted=0;
        boolean clearance=HoldVariationPlan.clearance(name);
        HoldClearancePlan.Grid circulation=clearance?HoldClearanceBlocks.grid(w,h,d,cells):null;
        int ground=HoldClearancePlan.ground(tier);
        HoldClearancePlan.Grid view=clearance?unrotated(circulation,w,h,d,rotation):null;
        if(clearance&&!HoldClearancePlan.paths(view,ground,cx,cz).ok())
            throw new IllegalStateException("V4 cultural detailing disconnected an authored path");
        boolean navigation=HoldVariationPlan.navigation(name);
        byte[] navFlags=navigation?HoldNavigationBlocks.flags(cells):null;
        HoldNavigationPlan.Result route=navigation?HoldNavigationPlan.scan(navFlags,w,h,d,cx,ground+1,cz,ground,true):null;
        if(navigation&&route.total()==0)throw new IllegalStateException("V5 navigation has no supported courtyard root");
        // Validate feature projections in authored coordinates, then the actual rotated ground graph.
        for(var feature:features){
            if(clearance){
                int[] physical=HoldClearancePlan.components(circulation,ground);
                int[] authoredProjection=new int[w*d];
                for(int z=0;z<d;z++)for(int x=0;x<w;x++)
                    authoredProjection[z*w+x]=physical[HoldVariationPlan.z(x,z,d,rotation)*w+HoldVariationPlan.x(x,z,w,rotation)];
                boolean crown=feature.type().startsWith("tower")||feature.type().equals("gatehouse");
                if(!HoldClearancePlan.featureClear(feature.cells(),authoredProjection,w,d,crown))continue;
            }
            BlockState[] before=clearance?new BlockState[feature.cells().size()]:null;int k=0;
            for(var cell:feature.cells()){
                int x=HoldVariationPlan.x(cell.x(),cell.z(),w,rotation),z=HoldVariationPlan.z(cell.x(),cell.z(),d,rotation);
                int idx=index(x,cell.y(),z,w,d);
                if(clearance)before[k++]=cells[idx];
                cells[idx]=states[cell.kind().ordinal()].rotate(turn);
                if(navigation)navFlags[idx]=HoldNavigationBlocks.classify(cells[idx]);
            }
            if(clearance){
                // The gate may face any cardinal direction after rotation. Use an
                // unrotated view for the circulation test without copying the grid.
                boolean connected=HoldClearancePlan.paths(view,ground,cx,cz).ok();
                HoldNavigationPlan.Result next=null;
                if(navigation&&connected){
                    next=HoldNavigationPlan.scan(navFlags,w,h,d,cx,ground+1,cz,ground,true);
                    connected=next.total()>0&&next.preserves(route);
                    // Courtyard modules must have a reachable interior, not merely an open perimeter.
                    if(connected&&!feature.type().startsWith("tower")&&!feature.type().equals("gatehouse")){
                        int x0=w,x1=-1,z0=d,z1=-1;
                        for(var cell:feature.cells()){
                            x0=Math.min(x0,cell.x());x1=Math.max(x1,cell.x());
                            z0=Math.min(z0,cell.z());z1=Math.max(z1,cell.z());
                        }
                        connected=false;
                        for(int z=z0+2;z<=z1-2;z++)for(int x=x0+2;x<=x1-2;x++){
                            int xx=HoldVariationPlan.x(x,z,w,rotation),zz=HoldVariationPlan.z(x,z,d,rotation);
                            if(next.reached().get(index(xx,ground+1,zz,w,d)))connected=true;
                        }
                    }
                }
                if(!connected){
                    k=0;for(var cell:feature.cells()){
                        int x=HoldVariationPlan.x(cell.x(),cell.z(),w,rotation),z=HoldVariationPlan.z(cell.x(),cell.z(),d,rotation);
                        int idx=index(x,cell.y(),z,w,d);
                        cells[idx]=before[k++];
                        if(navigation)navFlags[idx]=HoldNavigationBlocks.classify(cells[idx]);
                    }
                    continue;
                }
                if(navigation)route=next;
            }
            accepted++;
        }
        if(HoldVariationPlan.accessRepair(name)){
            HoldAccessRepair.Report repair=HoldAccessBlocks.apply(cells,w,h,d,cx,ground+1,cz,detail.flags(),
                tier,rotation,state(materials(culture).stairs),view);
            BannerClaim.LOGGER.info("V6 hold access {}: doors {} -> {}, elevated {} -> {}, arches {}, stairs {}, ladders {}",
                name,repair.doorsBefore(),repair.doorsAfter(),repair.upperBefore(),repair.upperAfter(),
                repair.arches(),repair.stairs(),repair.ladders());
        }
        return new Result(cells,h,accepted,composition);
    }
    private static HoldClearancePlan.Grid unrotated(HoldClearancePlan.Grid circulation,int w,int h,int d,int rotation){
        return new HoldClearancePlan.Grid(){
                    int x(int x,int z){return HoldVariationPlan.x(x,z,w,rotation);}
                    int z(int x,int z){return HoldVariationPlan.z(x,z,d,rotation);}
                    public int w(){return w;}public int h(){return h;}public int d(){return d;}
                    public boolean empty(int x,int y,int z){return circulation.empty(x(x,z),y,z(x,z));}
                    public boolean walkThrough(int x,int y,int z){return circulation.walkThrough(x(x,z),y,z(x,z));}
                    public boolean floor(int x,int y,int z){return circulation.floor(x(x,z),y,z(x,z));}
                    public boolean door(int x,int y,int z){return circulation.door(x(x,z),y,z(x,z));}
                    public void clear(int x,int y,int z){throw new UnsupportedOperationException();}
                    public void put(int x,int y,int z,HoldClearancePlan.Kind kind){throw new UnsupportedOperationException();}
                    public void move(int x0,int x1,int z0,int z1,int firstY,int dx,int dz){throw new UnsupportedOperationException();}
                    public void moveOutpostTower(){throw new UnsupportedOperationException();}
                };
    }
}
