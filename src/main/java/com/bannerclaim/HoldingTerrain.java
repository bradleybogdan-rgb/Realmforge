package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Transactional terrain preparation shared by all catalogue cultures.
 * Planning is read-only, bounded, and restricted to the protected claim. */
final class HoldingTerrain {
    private static final int M=HoldingTerrainMath.BLEND, DEPTH=HoldingTerrainMath.MAX_EARTHWORK;
    private static final int MAX_EDITS=750_000, FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
    private HoldingTerrain(){}
    record Shape(int w,int d,int height,int gateX,BlockState[] base,boolean[] occupied){}
    record Edit(BlockPos at,BlockState before,BlockState after){}
    record Surface(int y,BlockState state){}
    record Plan(int baseY,List<Edit> edits,int skipped,boolean roadConnected,String roadNote){}
    interface View {
        BlockState block(BlockPos p);
        int highest(int x,int z);
        boolean entity(BlockPos p);
    }
    static View live(ServerLevel l){return new View(){
        public BlockState block(BlockPos p){return l.getBlockState(p);}
        public int highest(int x,int z){return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;}
        public boolean entity(BlockPos p){return l.getBlockEntity(p)!=null;}
    };}
    /** Read-only view of earthwork after conditional restoration, for tier-upgrade preflight. */
    static View afterRestore(ServerLevel l,View underlying,CompoundTag journal){
        long[] pos=journal.getLongArray("positions");int[] a=journal.getIntArray("before"),b=journal.getIntArray("after");
        if(pos.length!=a.length||a.length!=b.length||pos.length>MAX_EDITS)throw new IllegalArgumentException("Invalid terrain journal");
        ListTag states=journal.getList("palette",Tag.TAG_COMPOUND);List<BlockState> palette=new ArrayList<>();
        for(int i=0;i<states.size();i++)palette.add(NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK),states.getCompound(i)));
        Map<Long,BlockState> restored=new HashMap<>();Map<Long,Integer> highest=new HashMap<>();
        for(int i=0;i<pos.length;i++){
            if(a[i]<0||a[i]>=palette.size()||b[i]<0||b[i]>=palette.size())throw new IllegalArgumentException("Invalid terrain journal palette");
            BlockPos p=BlockPos.of(pos[i]);
            if(!underlying.entity(p)&&underlying.block(p).equals(palette.get(b[i]))){
                restored.put(pos[i],palette.get(a[i]));
                if(!palette.get(a[i]).isAir())highest.merge(columnKey(p.getX(),p.getZ()),p.getY(),Math::max);
            }
        }
        return new View(){
            public BlockState block(BlockPos p){BlockState s=restored.get(p.asLong());return s!=null?s:underlying.block(p);}
            public int highest(int x,int z){return Math.max(underlying.highest(x,z),highest.getOrDefault(columnKey(x,z),Integer.MIN_VALUE));}
            public boolean entity(BlockPos p){return !restored.containsKey(p.asLong())&&underlying.entity(p);}
        };
    }
    private static long columnKey(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static final BlockState AIR=Blocks.AIR.defaultBlockState(), DIRT=Blocks.DIRT.defaultBlockState();

    static boolean loaded(ServerLevel level,int x,int z,int w,int d){
        int lx=x-w/2-M, lz=z-d/2-M, hx=lx+w+2*M-1,hz=lz+d+2*M-1;
        for(int cx=lx>>4;cx<=hx>>4;cx++)for(int cz=lz>>4;cz<=hz>>4;cz++)
            if(!level.hasChunk(cx,cz))return false;
        return true;
    }
    private static boolean earth(BlockState s){
        return s.is(BlockTags.DIRT)||s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.SAND)
            ||s.is(BlockTags.TERRACOTTA)||s.is(Blocks.GRAVEL)||s.is(Blocks.CLAY)||s.is(Blocks.CALCITE)
            ||s.is(Blocks.SANDSTONE)||s.is(Blocks.RED_SANDSTONE)||s.is(Blocks.MOSS_BLOCK)
            ||s.is(Blocks.DIRT_PATH)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.PACKED_MUD)||s.is(Blocks.MUD);
    }
    private static boolean vegetation(BlockState s){
        return s.isAir()||s.canBeReplaced()||s.is(BlockTags.LEAVES)||s.is(BlockTags.FLOWERS)||s.is(BlockTags.SNOW);
    }
    private static boolean safe(View v,BlockPos p,BlockState s){
        return !s.hasBlockEntity()&&!v.entity(p)&&s.getFluidState().isEmpty()
            &&(earth(s)||vegetation(s));
    }
    private static Surface surface(ServerLevel l,View v,int x,int z){
        int y=Math.min(l.getMaxBuildHeight()-1,v.highest(x,z));
        int bottom=Math.max(l.getMinBuildHeight()+1,y-128);
        for(;y>=bottom;y--){
            var s=v.block(new BlockPos(x,y,z));
            if(!s.getFluidState().isEmpty())throw new IllegalArgumentException("Water or lava at "+x+","+z);
            // Ignore canopy and trunks when measuring the soil; edits still cannot remove trunks.
            if(vegetation(s)||s.is(BlockTags.LOGS))continue;
            if(s.isSolid())return new Surface(y,s);
        }
        throw new IllegalArgumentException("No stable terrain at "+x+","+z);
    }
    private static BlockState fill(BlockState base){
        if(base.is(BlockTags.DIRT)||base.is(BlockTags.SAND)||base.is(Blocks.GRAVEL)||base.is(Blocks.PACKED_MUD))return DIRT;
        if(base.is(BlockTags.LOGS)||base.is(BlockTags.PLANKS))return Blocks.STONE.defaultBlockState();
        // Continue the exact existing non-falling, full-block masonry from the
        // audited bottom palettes (rather than a universal stone-brick skirt).
        if(base.isSolid()&&!base.hasBlockEntity())return base;
        return Blocks.STONE.defaultBlockState();
    }
    private static BlockState top(Surface s){
        if(s.state.is(BlockTags.SAND)||s.state.is(Blocks.GRAVEL))return s.state;
        if(s.state.is(Blocks.GRASS_BLOCK)||s.state.is(Blocks.PODZOL)||s.state.is(Blocks.MYCELIUM)||s.state.is(Blocks.COARSE_DIRT)||s.state.is(Blocks.ROOTED_DIRT))return s.state;
        if(s.state.is(BlockTags.TERRACOTTA)||s.state.is(Blocks.SNOW_BLOCK)||s.state.is(Blocks.SANDSTONE)||s.state.is(Blocks.RED_SANDSTONE)||s.state.is(BlockTags.BASE_STONE_OVERWORLD))return s.state;
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }
    private static BlockState subsoil(Surface s){
        if(s.state.is(BlockTags.SAND))return s.state.is(Blocks.RED_SAND)?Blocks.RED_SANDSTONE.defaultBlockState():Blocks.SANDSTONE.defaultBlockState();
        if(s.state.is(BlockTags.TERRACOTTA)||s.state.is(BlockTags.BASE_STONE_OVERWORLD)||s.state.is(Blocks.SANDSTONE)||s.state.is(Blocks.RED_SANDSTONE))return s.state;
        return DIRT;
    }
    private static void add(View v,List<Edit> edits,BlockPos p,BlockState after){
        BlockState before=v.block(p);
        if(before.equals(after))return;
        if(!safe(v,p,before))throw new IllegalArgumentException("Terrain edit blocked at "+p+" by "+before);
        edits.add(new Edit(p,before,after));
        if(edits.size()>MAX_EDITS)throw new IllegalArgumentException("Earthwork budget exceeded");
    }
    private static void column(ServerLevel l,View v,List<Edit> edits,int x,int z,Surface from,int target,boolean road,BlockState roadBlock){
        int y=from.y;
        if(Math.abs(target-y)>DEPTH||target<=l.getMinBuildHeight()||target+2>=l.getMaxBuildHeight())throw new IllegalArgumentException("Grade outside safe limits");
        if(!earth(from.state))throw new IllegalArgumentException("Preserving non-terrain surface at "+x+","+z);
        // A surface survey ignored canopy for the height measurement. Never cut soil
        // from beneath an existing trunk, which would otherwise leave a floating tree.
        if(road||target!=y){
            for(int q=y+1;q<=Math.min(l.getMaxBuildHeight()-1,y+4);q++)
                if(v.block(new BlockPos(x,q,z)).is(BlockTags.LOGS))throw new IllegalArgumentException("Preserving tree at "+x+","+z);
        }
        BlockState surface=road?roadBlock:top(from);
        if(target<y){
            // Excavate from the top down, but never delete constructions or containers.
            for(int q=y;q>target;q--)add(v,edits,new BlockPos(x,q,z),AIR);
            add(v,edits,new BlockPos(x,target,z),surface);
        }else if(target>y){
            BlockState sub=subsoil(from);
            for(int q=y+1;q<=target;q++)add(v,edits,new BlockPos(x,q,z),q==target?surface:sub);
        }else if(road)add(v,edits,new BlockPos(x,target,z),surface);
        // Keep the two-block-high entrance approach unobstructed. Do not clear trees
        // or buildings: a blocked gateway causes the plan to be refused.
        if(road||target!=y){
            for(int q=target+1;q<=target+2;q++){
                if(q<=y&&target<y)continue; // already excavated above
                BlockPos p=new BlockPos(x,q,z);BlockState s=v.block(p);
                if(!s.isAir())add(v,edits,p,AIR);
            }
        }
    }
    /** For retrofit, fixedBase is the existing saved origin; it must never move.
     * The base mask is the actual bottom slab, not unsupported roof overhangs. */
    static Plan plan(ServerLevel l,int x,int z,int claim,Shape s,Integer fixedBase,ListTag oldSupports){
        return plan(l,live(l),x,z,claim,s,fixedBase,oldSupports);
    }
    static Plan plan(ServerLevel l,View v,int x,int z,int claim,Shape s,Integer fixedBase,ListTag oldSupports){
        int w=s.w,d=s.d,lx=x-w/2,lz=z-d/2,gw=w+2*M,gd=d+2*M;
        if(s.gateX<0||s.gateX>=w||s.base.length!=w*d||s.occupied.length!=w*d)throw new IllegalArgumentException("Bad fixture terrain metadata");
        if(!HoldingTerrainMath.insideClaim(x,z,claim,lx-M,lx+w+M-1,lz-M,lz+d+M-1))throw new IllegalArgumentException("Landscaping exceeds claim");
        if(!loaded(l,x,z,w,d))throw new IllegalArgumentException("Waiting for landscape chunks");
        for(var p:l.players())if(p.getX()>=lx-M&&p.getX()<lx+w+M&&p.getZ()>=lz-M&&p.getZ()<lz+d+M)throw new IllegalArgumentException("Player inside landscaping area");
        boolean[] pad=new boolean[gw*gd];int[] heights=new int[w*d];int count=0;
        for(int a=0;a<w*d;a++){
            int dx=a%w,dz=a/w;
            if(s.base[a].isSolid())pad[(dz+M)*gw+dx+M]=true;
            if(fixedBase==null&&s.occupied[a]){
                Surface actual=surface(l,v,lx+dx,lz+dz);
                if(!earth(actual.state))throw new IllegalArgumentException("Non-terrain surface beneath new construction at "+(lx+dx)+","+(lz+dz));
                heights[count++]=actual.y;
            }
        }
        int[] dist=HoldingTerrainMath.distances(gw,gd,pad);
        int gx=lx+s.gateX,front=lz+d-1;
        Surface endpoint=null;String roadNote="";
        try{endpoint=surface(l,v,gx,front+M);}
        catch(IllegalArgumentException e){if(fixedBase==null)throw e;roadNote=e.getMessage();}
        int base=fixedBase==null?HoldingTerrainMath.chooseBase(Arrays.copyOf(heights,count),endpoint.y,s.height):fixedBase;
        if(base<=l.getMinBuildHeight()+2||base+2>=l.getMaxBuildHeight())throw new IllegalArgumentException("Invalid foundation elevation");
        // Legacy columns are not proof of bearing ground. Inspect their saved originals
        // when seeking the bottom, while retaining their physical blocks in the journal.
        Map<Long,BlockState> old=new HashMap<>();
        for(Tag t:oldSupports)if(t instanceof CompoundTag n)old.put(n.getLong("pos"),NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK),n.getCompound("old")));
        List<Edit> edits=new ArrayList<>();int skipped=0;
        for(int a=0;a<w*d;a++)if(s.base[a].isSolid()){
            int dx=a%w,dz=a/w,wx=lx+dx,wz=lz+dz;
            if(fixedBase!=null&&!v.block(new BlockPos(wx,base,wz)).isSolid())continue;
            boolean edge=false;
            for(int oz=-2;oz<=2&&!edge;oz++)for(int ox=-2;ox<=2;ox++){
                int nx=dx+ox,nz=dz+oz;
                if(nx<0||nx>=w||nz<0||nz>=d||!pad[(nz+M)*gw+nx+M]){edge=true;break;}
            }
            BlockState masonry=edge?fill(s.base[a]):DIRT;int ground=base-1;
            for(;ground>=Math.max(l.getMinBuildHeight()+1,base-DEPTH);ground--){
                BlockPos p=new BlockPos(wx,ground,wz);BlockState actual=v.block(p);
                BlockState natural=old.getOrDefault(p.asLong(),actual);
                if(!natural.getFluidState().isEmpty())throw new IllegalArgumentException("Fluid beneath foundation at "+p);
                if(natural.isSolid()&&!natural.hasBlockEntity()&&!natural.is(BlockTags.LOGS)&&!natural.is(BlockTags.LEAVES))break;
                if(!safe(v,p,natural))throw new IllegalArgumentException("Blocked foundation at "+p);
            }
            if(ground<Math.max(l.getMinBuildHeight()+1,base-DEPTH))throw new IllegalArgumentException("No bearing ground within "+DEPTH+" blocks at "+wx+","+wz);
            int depth=HoldingTerrainMath.foundationDepth(base,ground);
            for(int q=ground+1;q<=ground+depth;q++){
                BlockPos p=new BlockPos(wx,q,wz);
                if(old.containsKey(p.asLong())&&v.block(p).is(Blocks.STONE_BRICKS))continue;
                add(v,edits,p,masonry);
            }
        }
        BlockState road=Blocks.COARSE_DIRT.defaultBlockState();
        // Road is flat across five blocks, with at most one block rise per forward step.
        int end=endpoint==null?base:endpoint.y;
        int roadStart=edits.size();boolean roadConnected=false;
        if(endpoint!=null)try{
            HoldingTerrainMath.roadHeight(base,end,M);
            for(int dz=1;dz<=M;dz++)for(int dx=-HoldingTerrainMath.ROAD_HALF_WIDTH;dx<=HoldingTerrainMath.ROAD_HALF_WIDTH;dx++){
                Surface from=surface(l,v,gx+dx,front+dz);int target=HoldingTerrainMath.roadHeight(base,end,dz);
                if(dz==M&&Math.abs(from.y-target)>6)throw new IllegalArgumentException("Gate approach meets steep cross-slope");
                column(l,v,edits,gx+dx,front+dz,from,target,true,road);
            }
            roadConnected=true;
        }catch(IllegalArgumentException e){
            if(fixedBase==null)throw e;
            // Grandfather existing holds: fix their foundation even if a protected
            // obstacle or exceptional elevation makes a new approach inadmissible.
            edits.subList(roadStart,edits.size()).clear();roadNote=e.getMessage();
        }
        // Blend bare corners and exterior land; occupied upper-only columns are not
        // bulldozed or filled up through an overhanging roof. Obstructed peripheral
        // columns are left untouched, unlike mandatory foundation and road cells.
        for(int i=0;i<dist.length;i++){
            int distance=dist[i];if(distance<=0||distance>=M)continue;
            int dx=i%gw-M,dz=i/gw-M,wx=lx+dx,wz=lz+dz;
            if(dz>=d&&Math.abs(dx-s.gateX)<=HoldingTerrainMath.ROAD_HALF_WIDTH)continue;
            if(dx>=0&&dx<w&&dz>=0&&dz<d&&s.occupied[dz*w+dx])continue;
            int start=edits.size();
            try{
                Surface from=surface(l,v,wx,wz);
                int target=HoldingTerrainMath.blendHeight(base-1,from.y,distance);
                // Blend shoulders against the graded road, rather than forming a trench.
                if(roadConnected&&dz>=d&&Math.abs(dx-s.gateX)<=HoldingTerrainMath.ROAD_HALF_WIDTH+3){
                    int rd=HoldingTerrainMath.roadHeight(base,end,dz-d+1);
                    int shoulder=Math.abs(dx-s.gateX)-HoldingTerrainMath.ROAD_HALF_WIDTH;
                    target=(int)Math.round(rd+(target-rd)*shoulder/3.0);
                }
                column(l,v,edits,wx,wz,from,target,false,road);
            }catch(IllegalArgumentException e){edits.subList(start,edits.size()).clear();skipped++;}
        }
        return new Plan(base,edits,skipped,roadConnected,roadNote);
    }
    /** Preflight every edited cell again, apply, and reverse any partial write on failure. */
    static boolean apply(ServerLevel l,Plan p){
        for(Edit e:p.edits)if(!l.getBlockState(e.at).equals(e.before)||l.getBlockEntity(e.at)!=null)return false;
        int done=0;
        try{
            for(Edit e:p.edits){
                if(!l.setBlock(e.at,e.after,FLAGS)&&!l.getBlockState(e.at).equals(e.after))throw new IllegalStateException("Terrain write failed "+e.at);
                done++;
            }
            return true;
        }catch(RuntimeException e){
            for(int i=done-1;i>=0;i--){Edit a=p.edits.get(i);if(l.getBlockState(a.at).equals(a.after))l.setBlock(a.at,a.before,FLAGS);}
            System.getLogger("Realmforge.HoldingTerrain").log(System.Logger.Level.WARNING,"Holding earthwork rolled back",e);return false;
        }
    }
    static CompoundTag journal(Plan p){
        CompoundTag tag=new CompoundTag();ListTag states=new ListTag();Map<BlockState,Integer> ids=new HashMap<>();
        long[] positions=new long[p.edits.size()];int[] before=new int[positions.length],after=new int[positions.length];
        for(int i=0;i<positions.length;i++){
            Edit e=p.edits.get(i);positions[i]=e.at.asLong();
            before[i]=id(e.before,states,ids);after[i]=id(e.after,states,ids);
        }
        tag.putBoolean("roadConnected",p.roadConnected);tag.putString("roadNote",p.roadNote);
        tag.put("palette",states);tag.putLongArray("positions",positions);tag.putIntArray("before",before);tag.putIntArray("after",after);return tag;
    }
    private static int id(BlockState s,ListTag states,Map<BlockState,Integer> ids){
        Integer n=ids.get(s);if(n!=null)return n;int i=states.size();states.add(NbtUtils.writeBlockState(s));ids.put(s,i);return i;
    }
    static boolean restore(ServerLevel l,CompoundTag tag){
        long[] pos=tag.getLongArray("positions");int[] a=tag.getIntArray("before"),b=tag.getIntArray("after");
        if(pos.length!=a.length||a.length!=b.length||pos.length>MAX_EDITS)return false;
        ListTag states=tag.getList("palette",Tag.TAG_COMPOUND);List<BlockState> palette=new ArrayList<>();
        for(int i=0;i<states.size();i++)palette.add(NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK),states.getCompound(i)));
        for(int i=0;i<pos.length;i++){
            if(a[i]<0||a[i]>=palette.size()||b[i]<0||b[i]>=palette.size()||!l.hasChunkAt(BlockPos.of(pos[i])))return false;
        }
        for(int i=pos.length-1;i>=0;i--){BlockPos p=BlockPos.of(pos[i]);if(l.getBlockEntity(p)==null&&l.getBlockState(p).equals(palette.get(b[i])))l.setBlock(p,palette.get(a[i]),FLAGS);}
        return true;
    }
}
