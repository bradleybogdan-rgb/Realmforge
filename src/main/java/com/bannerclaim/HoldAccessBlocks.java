package com.bannerclaim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** V6 permissions and transactional block-state adapter. Never edits a live world. */
final class HoldAccessBlocks {
    private HoldAccessBlocks(){}
    private static boolean central(int tier,int x,int z){
        int[] b=switch(tier){
            case 1->new int[]{16,24,8,16};
            case 2->new int[]{49,79,17,38};
            case 3->new int[]{49,99,19,61};
            default->new int[]{57,151,29,108};
        };
        return x>=b[0]&&x<=b[1]&&z>=b[2]&&z<=b[3];
    }
    private static byte material(BlockState state){
        if(!state.getFluidState().isEmpty()||state.hasBlockEntity())return 0;
        if(HoldClearanceBlocks.empty(state))return HoldAccessRepair.AIR;
        if(!state.isSolid()||state.getBlock() instanceof StairBlock)return 0;
        String n=HoldClearanceBlocks.name(state);
        if(n.endsWith("_slab")||n.endsWith("_fence")||n.endsWith("_wall"))return 0;
        if(n.endsWith("_log")||n.endsWith("_wood")||n.endsWith("_stem"))return HoldAccessRepair.BACK;
        if(n.endsWith("_bricks")||n.endsWith("_planks")||n.equals("stone")||n.equals("cobblestone")
            ||n.equals("mossy_cobblestone")||n.equals("andesite")||n.equals("polished_andesite")
            ||n.equals("polished_diorite")||n.equals("polished_tuff")||n.equals("polished_deepslate")
            ||n.equals("cobbled_deepslate")||n.equals("polished_blackstone")||n.equals("smooth_quartz")
            ||n.equals("sandstone")||n.equals("cut_sandstone")||n.equals("smooth_sandstone"))
            return HoldAccessRepair.CUT|HoldAccessRepair.BACK;
        return 0;
    }
    private static boolean attachment(BlockState b){
        String n=HoldClearanceBlocks.name(b);
        return b.hasBlockEntity()||n.endsWith("_torch")||n.equals("torch")||n.endsWith("_lantern")||n.equals("lantern")
            ||n.endsWith("_button")||n.endsWith("_lever")||n.endsWith("_sign")||n.endsWith("_banner")
            ||n.equals("ladder")||n.endsWith("_rail")||n.equals("rail");
    }
    private static boolean nearAttachment(BlockState[] cells,int index,int x,int z,int w,int d){
        int plane=w*d;
        return attachment(cells[index+plane])||attachment(cells[index-plane])
            ||x>0&&attachment(cells[index-1])||x<w-1&&attachment(cells[index+1])
            ||z>0&&attachment(cells[index-w])||z<d-1&&attachment(cells[index+w]);
    }
    static HoldAccessRepair.Report apply(BlockState[] cells,int w,int h,int d,int cx,int cy,int cz,
            int[] flags,int tier,int rotation,BlockState stair,HoldClearancePlan.Grid view){
        int ground=HoldClearancePlan.ground(tier),plane=w*d;
        byte[] navigation=HoldNavigationBlocks.flags(cells);
        var initial=HoldNavigationPlan.scan(navigation,w,h,d,cx,cy,cz,ground,true);
        if(initial.total()==0||initial.doorsReached()==initial.doors())return new HoldAccessRepair.Report(
            initial.doorsReached(),initial.doorsReached(),initial.upperReached(),initial.upperReached(),0,0,0,java.util.List.of());
        byte[] permitted=new byte[cells.length];
        boolean[] reserved=new boolean[plane];
        for(int z=0;z<d;z++)for(int x=0;x<w;x++){
            boolean lock=x<3||z<3||x>=w-3||z>=d-3||Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2;
            for(int i=0;i+2<flags.length;i+=3)if(Math.abs(x-flags[i])<=2&&Math.abs(z-flags[i+2])<=2)lock=true;
            reserved[z*w+x]=lock;
        }
        Map<BlockState,Byte> cache=new HashMap<>();
        for(int y=ground+1;y<h-1;y++)for(int z=3;z<d-3;z++)for(int x=3;x<w-3;x++){
            int i=(y*d+z)*w+x;if(reserved[z*w+x])continue;
            int mask=cache.computeIfAbsent(cells[i],HoldAccessBlocks::material);
            // The named internal keep regions rotate with the design. Exterior tower
            // walls never receive archways or new ladder shafts.
            int inv=(4-rotation)%4;
            boolean interior=central(tier,HoldVariationPlan.x(x,z,w,inv),HoldVariationPlan.z(x,z,d,inv));
            if((mask&HoldAccessRepair.CUT)!=0){
                if(y<ground+2||nearAttachment(cells,i,x,z,w,d))mask&=~HoldAccessRepair.CUT;
                if(interior&&(mask&HoldAccessRepair.CUT)!=0)mask|=HoldAccessRepair.ARCH;
            }
            if(interior&&(mask&(HoldAccessRepair.AIR|HoldAccessRepair.CUT))!=0)mask|=HoldAccessRepair.SHAFT;
            // An added stair outside the keep may replace a supported threshold
            // but may not introduce a new block in an exterior air column.
            permitted[i]=(byte)mask;
        }
        var report=HoldAccessRepair.repair(navigation,permitted,w,h,d,cx,cy,cz,ground);
        if(report.edits().isEmpty())return report;
        BlockState[] old=new BlockState[report.edits().size()];
        // The projection guard forbids new occupied X/Z columns. Keep the V4
        // detached building gaps, roof clearance and ground graph unchanged.
        HoldClearancePlan.Grid physical=HoldClearanceBlocks.grid(w,h,d,cells);
        int[] projection=HoldClearancePlan.components(physical,ground);
        int k=0;
        for(var edit:report.edits()){
            int i=edit.index();old[k++]=cells[i];
            String n=edit.kind().name();
            Direction dir=switch(n.charAt(n.length()-1)){
                case 'N'->Direction.NORTH;case 'E'->Direction.EAST;case 'S'->Direction.SOUTH;default->Direction.WEST;
            };
            cells[i]=edit.kind()==HoldAccessRepair.Kind.CLEAR?Blocks.AIR.defaultBlockState():
                n.startsWith("LADDER")?Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,dir):
                stair.setValue(StairBlock.FACING,dir);
        }
        int[] nextProjection=HoldClearancePlan.components(physical,ground);
        boolean valid=HoldClearancePlan.paths(view,ground,cx,cz).ok();
        for(int i=0;i<plane;i++)if(projection[i]==0&&nextProjection[i]!=0){valid=false;break;}
        var actual=HoldNavigationPlan.scan(HoldNavigationBlocks.flags(cells),w,h,d,cx,cy,cz,ground,true);
        valid=valid&&actual.preserves(initial)&&actual.doorsReached()>initial.doorsReached()
            &&actual.upperReached()>=initial.upperReached();
        if(valid)return report;
        k=0;for(var edit:report.edits())cells[edit.index()]=old[k++];
        return new HoldAccessRepair.Report(initial.doorsReached(),initial.doorsReached(),
            initial.upperReached(),initial.upperReached(),0,0,0,java.util.List.of());
    }
}
