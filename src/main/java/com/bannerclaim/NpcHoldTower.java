package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.io.InputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vanilla-only NBT outpost pool. No dependency on Valarian Conquest or its entity types. */
final class NpcHoldTower {
    private NpcHoldTower() {}
    static final int REVISION=12;
    // Preserve authored directional shapes and prevent neighbor cascades/drops
    // while a complete schematic is installed or restored.
    private static final int COPY_FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    private static final String LEGACY="npc_stone_tower";
    /** The eight cultural suites are used for newly constructed NPC holdings. */
    private static final Map<String,Template> CACHE=new HashMap<>();
    // Generated grids are derived from the saved versioned ID, not stored unbounded in memory.
    private static final Map<String,Template> VARIANTS=new java.util.LinkedHashMap<>(16,0.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Template> eldest){return size()>16;}
    };

    private static final class Template {
        final int w,h,d,cx,cy,cz;
        final BlockState[] cells;
        final int[] flags;
        final List<int[]> inside=new ArrayList<>(), upper=new ArrayList<>(), accents=new ArrayList<>();
        final HoldNavigationBlocks.Summary navigation;
        Template(int w,int h,int d,int cx,int cy,int cz,BlockState[] cells,int[] flags){
            this(w,h,d,cx,cy,cz,cells,flags,false);
        }
        Template(int w,int h,int d,int cx,int cy,int cz,BlockState[] cells,int[] flags,boolean navigable){
            this.w=w;this.h=h;this.d=d;this.cx=cx;this.cy=cy;this.cz=cz;
            this.cells=cells;this.flags=flags;
            // Cache heraldic wool/carpet coordinates once instead of scanning an
            // entire castle schematic every time a loaded holding is reconciled.
            for(int y=0;y<h;y++)for(int z=0;z<d;z++)for(int x=0;x<w;x++)
                if(isAccentFabric(cell(x,y,z)))accents.add(new int[]{x,y,z});
            navigation=navigable?HoldNavigationBlocks.populateSpawns(cells,w,h,d,cx,cy,cz,inside,upper):null;
            if(!navigable)for(int y=2;y<h-1;y++)for(int z=2;z<d-2;z++)for(int x=2;x<w-2;x++){
                if(x==cx&&z==cz&&Math.abs(y-cy)<2)continue;
                BlockState foot=cell(x,y-1,z),body=cell(x,y,z),head=cell(x,y+1,z);
                if(!body.isAir()||!head.isAir()||foot.isAir()||!foot.isSolid())continue;
                int[] spawn={x,y,z};
                if(y>h/2)upper.add(spawn);else inside.add(spawn);
            }
        }
        int index(int x,int y,int z){return (y*d+z)*w+x;}
        BlockState cell(int x,int y,int z){return cells[index(x,y,z)];}
    }
    /** Vanilla structure templates store size and block positions as TAG_List<TAG_Int>,
     *  not TAG_Int_Array. Accept both encodings for compatibility with older exports. */
    private static int[] coordinates(CompoundTag tag,String key){
        if(tag.contains(key,Tag.TAG_INT_ARRAY))return tag.getIntArray(key);
        if(tag.contains(key,Tag.TAG_LIST)){
            ListTag list=tag.getList(key,Tag.TAG_INT);
            int[] values=new int[list.size()];
            for(int i=0;i<values.length;i++)values[i]=list.getInt(i);
            return values;
        }
        return new int[0];
    }
    static String desiredTemplate(NpcKingdomManager.Kingdom k,NpcKingdomManager.Territory t){
        if(!NpcKingdomManager.validCulture(k.culture))return "";
        int tier=t.sizeChunks<6?1:t.sizeChunks<9?2:t.sizeChunks<12?3:4;
        String base=HoldVariationPlan.culturalBase(k.culture,tier);
        return HoldVariationPlan.select(base,t.towerTemplate,t.dimension,t.x,t.z);
    }
    private static Template template(ServerLevel level,NpcKingdomManager.Territory t){
        String name=t.towerTemplate.isEmpty()?LEGACY:t.towerTemplate;
        if(HoldVariationPlan.procedural(name)){
            Template existing=VARIANTS.get(name);
            if(existing!=null)return existing;
            Template base=loadTemplate(level,HoldVariationPlan.resourceBase(name));
            if(base==null)return null;
            try{
                BlockState[] authored=base.cells;int cx=base.cx,cy=base.cy,cz=base.cz;
                if(HoldVariationPlan.clearance(name)){
                    HoldClearanceBlocks.Prepared prepared=HoldClearanceBlocks.prepare(base.w,base.h,base.d,authored,HoldVariationPlan.seed(name));
                    authored=prepared.cells();cx=prepared.cx();cy=prepared.cy();cz=prepared.cz();
                }
                HoldVariationFeatures.Result generated=HoldVariationFeatures.generate(name,base.w,base.h,base.d,
                    cx,cy,cz,authored,base.flags);
                HoldArchitectureBlocks.Result structural=HoldArchitectureBlocks.apply(name,base.w,base.h,base.d,cx,cz,authored,base.flags,generated);
                if(HoldVariationPlan.landings(name))
                    addWallLandings(structural.cells(),base.w,structural.height(),base.d,generated.rotation());
                Template variant=new Template(base.w,structural.height(),base.d,cx,cy,cz,structural.cells(),generated.flags(),HoldVariationPlan.navigation(name));
                if(variant.navigation!=null)BannerClaim.LOGGER.info("Hold navigation {}: {}",name,variant.navigation);
                VARIANTS.put(name,variant);
                BannerClaim.LOGGER.info("Procedural hold {}: rotation={}, crests={}, trim={}, structural features={}, composition={}",name,generated.rotation(),generated.crests(),generated.trim(),structural.features(),structural.composition());
                return variant;
            }catch(RuntimeException e){BannerClaim.LOGGER.error("Unable to reproduce procedural NPC hold {}",name,e);return null;}
        }
        return loadTemplate(level,name);
    }
    private static Template loadTemplate(ServerLevel level,String name){
        Template existing=CACHE.get(name);
        if(existing!=null)return existing;
        String path="/data/bannerclaim/structure/"+name+".nbt";
        try(InputStream stream=NpcHoldTower.class.getResourceAsStream(path)){
            if(stream==null){BannerClaim.LOGGER.error("Missing bundled NPC outpost {}",path);return null;}
            CompoundTag nbt=NbtIo.readCompressed(stream,NbtAccounter.unlimitedHeap());
            int[] size=coordinates(nbt,"size");
            if(size.length!=3||size[0]<1||size[1]<1||size[2]<1||
                (long)size[0]*size[1]*size[2]>6_000_000L)throw new IOException("Invalid outpost dimensions");
            int w=size[0],h=size[1],d=size[2];
            List<BlockState> palette=new ArrayList<>();
            ListTag states=nbt.getList("palette",Tag.TAG_COMPOUND);
            for(int i=0;i<states.size();i++){
                CompoundTag p=states.getCompound(i);
                if(!p.getString("Name").startsWith("minecraft:"))throw new IOException("Foreign block: "+p.getString("Name"));
                palette.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),p));
            }
            BlockState[] cells=new BlockState[w*h*d];
            // New layered fortresses use sparse templates. Unspecified cells are
            // STRUCTURE_VOID, meaning "leave the courtyard terrain untouched".
            // Older dense castle/tower NBTs retain their historical AIR semantics
            // for safe restoration of existing worlds.
            boolean sparse=(name.contains("_ring_tier") || name.contains("_keep72_tier"));
            Arrays.fill(cells,sparse?Blocks.STRUCTURE_VOID.defaultBlockState():Blocks.AIR.defaultBlockState());
            ListTag blocks=nbt.getList("blocks",Tag.TAG_COMPOUND);
            for(int i=0;i<blocks.size();i++){
                CompoundTag entry=blocks.getCompound(i);int[] xyz=coordinates(entry,"pos");int id=entry.getInt("state");
                if(xyz.length!=3||xyz[0]<0||xyz[0]>=w||xyz[1]<0||xyz[1]>=h||xyz[2]<0||xyz[2]>=d||id<0||id>=palette.size())
                    throw new IOException("Outpost block outside palette/footprint");
                cells[(xyz[1]*d+xyz[2])*w+xyz[0]]=palette.get(id);
            }
            int[] core=nbt.getIntArray("bannerclaimCore");
            if(core.length!=3)core=new int[]{w/2,Math.min(16,h-1),d/2}; // old tower template
            int[] flags=nbt.getIntArray("bannerclaimFlags");
            if(flags.length==0 && name.equals(LEGACY))flags=new int[]{3,16,3,9,16,3,3,16,9,9,16,9};
            if(flags.length%3!=0)throw new IOException("Invalid outpost flag coordinates");
            Template loaded=new Template(w,h,d,core[0],core[1],core[2],cells,flags);
            CACHE.put(name,loaded);return loaded;
        }catch(Exception e){BannerClaim.LOGGER.error("Unable to read NPC outpost template {}",name,e);return null;}
    }
    private static BlockPos pos(NpcKingdomManager.Territory t,Template m,int x,int y,int z){
        return new BlockPos(t.x-m.w/2+x,t.towerBaseY+y-verticalOffsetForRiverstoneHold(m.h),t.z-m.d/2+z);
    }
    private static int verticalOffsetForRiverstoneHold(int height) {
        return height == 96 ? 24 : 0;
    }

    static int[] chunkBounds(ServerLevel level,NpcKingdomManager.Territory t){
        // X/Z footprint never changes. Avoid building full variants for unloaded holds.
        String name=t.towerTemplate.isEmpty()?LEGACY:t.towerTemplate;
        Template m=loadTemplate(level,HoldVariationPlan.resourceBase(name));
        if(m==null)return new int[]{t.x>>4,t.x>>4,t.z>>4,t.z>>4};
        return new int[]{(t.x-m.w/2)>>4,(t.x-m.w/2+m.w-1)>>4,
            (t.z-m.d/2)>>4,(t.z-m.d/2+m.d-1)>>4};
    }
    /** Check the replacement's entire footprint before dismantling the previous hold. */
    static boolean footprintLoadedFor(ServerLevel level,NpcKingdomManager.Territory t,String name,String kingdom){
        NpcKingdomManager.Territory probe=new NpcKingdomManager.Territory(t.name,t.dimension,t.x,t.z);
        probe.towerTemplate=name;
        if(!footprintLoaded(level,probe))return false;
        Template m=template(level,probe);
        return m!=null&&constructionAreaClear(level,probe,m,kingdom);
    }
    /** Authored Riverstone forts exceed some legacy claim sizes. Never overwrite
     * another saved claim or cross the world border, even outside our plot. */
    private static boolean constructionAreaClear(ServerLevel level,NpcKingdomManager.Territory t,Template m,String kingdom){
        // Player construction and historical V1 placements retain their original checks.
        if(!HoldVariationPlan.riverstoneAlias(t.towerTemplate))return true;
        int x0=t.x-m.w/2,z0=t.z-m.d/2,x1=x0+m.w-1,z1=z0+m.d-1;
        if(!level.getWorldBorder().isWithinBounds(new BlockPos(x0,level.getSeaLevel(),z0))
            ||!level.getWorldBorder().isWithinBounds(new BlockPos(x1,level.getSeaLevel(),z1)))return false;
        return ClaimEvents.npcStructureFootprintClear(level,t.x,t.z,kingdom,t.name,x0,z0,x1,z1);
    }
    static boolean footprintLoaded(ServerLevel level,NpcKingdomManager.Territory t){
        int[] b=chunkBounds(level,t);
        for(int cx=b[0];cx<=b[1];cx++)for(int cz=b[2];cz<=b[3];cz++)if(!level.hasChunk(cx,cz))return false;
        return true;
    }
    static BlockPos core(ServerLevel level,NpcKingdomManager.Territory t){
        Template m=template(level,t);return m==null?new BlockPos(t.x,t.y,t.z):pos(t,m,m.cx,m.cy,m.cz);
    }
    static BlockPos findClaimBanner(ServerLevel level,NpcKingdomManager.Territory t){
        BlockPos at=core(level,t);return level.getBlockState(at).is(Blocks.WHITE_BANNER)?at:null;
    }
    static boolean ensureClaimBanner(ServerLevel level,NpcKingdomManager.Territory t){
        if(!t.towerPlaced||!footprintLoaded(level,t))return false;
        BlockPos at=core(level,t);
        if(level.getBlockState(at).is(Blocks.WHITE_BANNER))return true;
        if(!level.getBlockState(at.below()).isSolid())return false;
        return level.setBlock(at,Blocks.WHITE_BANNER.defaultBlockState(),3)
            &&level.getBlockState(at).is(Blocks.WHITE_BANNER);
    }
    private static final class Palette {
        final ListTag tags=new ListTag();final Map<BlockState,Integer> ids=new HashMap<>();
        int id(BlockState state){Integer found=ids.get(state);if(found!=null)return found;
            int result=tags.size();tags.add(NbtUtils.writeBlockState(state));ids.put(state,result);return result;}
    }
    private static List<BlockState> readPalette(ServerLevel level,ListTag palette){
        List<BlockState> result=new ArrayList<>();
        for(int i=0;i<palette.size();i++)result.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),palette.getCompound(i)));
        return result;
    }
    private static boolean attachment(BlockState state){
        String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return name.contains("banner")||name.contains("torch")||name.contains("lantern")||name.contains("ladder")
            ||name.contains("button")||name.contains("pressure_plate")||name.contains("wall_sign")
            ||name.contains("hanging_sign")||name.contains("vine")||name.contains("rail")
            ||name.contains("carpet")||name.contains("flower_pot")||name.contains("bed");
    }
    private static int landingIndex(int w,int d,int rotation,int x,int y,int z){
        return (y*d+HoldVariationPlan.z(x,z,d,rotation))*w+HoldVariationPlan.x(x,z,w,rotation);
    }
    /** Copy the adjacent cultural walkway block into the actual one-block void.
     * Leave two clear head blocks and preserve the entire existing stair flight. */
    private static void addWallLandings(BlockState[] cells,int w,int h,int d,int rotation){
        if(h!=96)return;
        for(var p:HoldWallLandingPlan.cells(w,d)){
            int at=landingIndex(w,d,rotation,p.x(),p.y(),p.z());
            int wall=landingIndex(w,d,rotation,p.wallX(),p.y(),p.z());
            int stair=landingIndex(w,d,rotation,p.stairX(),p.y(),p.z());
            if(HoldClearanceBlocks.empty(cells[at])&&cells[wall].isSolid()&&cells[stair].isSolid()
                &&HoldClearanceBlocks.empty(cells[at+w*d])&&HoldClearanceBlocks.empty(cells[at+2*w*d]))
                cells[at]=cells[wall];
        }
    }
    private static boolean sameType(BlockState current,BlockState expected){
        return current.isAir()&&expected.isAir()||current.getBlock()==expected.getBlock();
    }
    private static boolean hasContents(ServerLevel level,BlockPos at){
        var be=level.getBlockEntity(at);
        return be instanceof net.minecraft.world.Container c&&!c.isEmpty()
            ||be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern&&lectern.hasBook();
    }
    private static boolean protectedEntity(BlockState s){
        return s.hasBlockEntity()&&!(s.getBlock() instanceof BannerBlock)&&!(s.getBlock() instanceof WallBannerBlock);
    }
    /** Exact pre-attempt state, separate from the pre-construction terrain snapshot.
     * A staged build may have a scaffold and a registered banner already in the volume. */
    private record Attempt(int[] ids,Palette palette,Map<Integer,CompoundTag> entities){}
    private static Attempt captureAttempt(ServerLevel level,NpcKingdomManager.Territory t,Template m){
        int[] ids=new int[m.cells.length];java.util.Arrays.fill(ids,-1);
        Palette palette=new Palette();Map<Integer,CompoundTag> entities=new HashMap<>();
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
            int i=m.index(x,y,z);BlockPos at=pos(t,m,x,y,z);
            ids[i]=palette.id(level.getBlockState(at));
            var entity=level.getBlockEntity(at);
            if(entity!=null)entities.put(i,entity.saveWithFullMetadata(level.registryAccess()));
        }
        return new Attempt(ids,palette,entities);
    }
    private static boolean restoreAttempt(ServerLevel level,NpcKingdomManager.Territory t,Template m,Attempt a){
        List<BlockState> states=readPalette(level,a.palette.tags);
        for(int pass=0;pass<2;pass++)for(int i=0;i<a.ids.length;i++){
            if(a.ids[i]<0)continue;
            BlockState state=states.get(a.ids[i]);if((pass==0&&attachment(state))||(pass==1&&!attachment(state)))continue;
            BlockPos at=pos(t,m,i%m.w,i/(m.w*m.d),i/m.w%m.d);
            if(!level.getBlockState(at).equals(state))level.setBlock(at,state,COPY_FLAGS);
        }
        for(var e:a.entities.entrySet()){
            int i=e.getKey();var entity=level.getBlockEntity(pos(t,m,i%m.w,i/(m.w*m.d),i/m.w%m.d));
            if(entity!=null){entity.loadWithComponents(e.getValue(),level.registryAccess());entity.setChanged();}
        }
        int mismatches=0;
        for(int i=0;i<a.ids.length;i++)if(a.ids[i]>=0&&!sameType(
            level.getBlockState(pos(t,m,i%m.w,i/(m.w*m.d),i/m.w%m.d)),states.get(a.ids[i])))mismatches++;
        if(mismatches!=0)BannerClaim.LOGGER.error("NPC hold {} rollback incomplete: {} cells could not be restored",t.name,mismatches);
        return mismatches==0;
    }
    private static boolean place(ServerLevel level,NpcKingdomManager.Territory t,Template m){
        // Clear only explicitly defined schematic cells. Sparse ring templates
        // leave courtyards and natural terrain untouched (STRUCTURE_VOID).
        // Use no neighbor updates until support blocks have been installed.
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockPos at=pos(t,m,x,y,z);
            if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
            BlockState current=level.getBlockState(at),target=m.cell(x,y,z);
            // Retain identical block types, in particular existing generated furniture.
            if(!current.isAir()&&!sameType(current,target))level.setBlock(at,Blocks.AIR.defaultBlockState(),COPY_FLAGS);
        }
        for(int pass=0;pass<2;pass++)for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockState target=m.cell(x,y,z);
            if(target.isAir()||target.is(Blocks.STRUCTURE_VOID))continue;
            if((pass==0&&attachment(target))||(pass==1&&!attachment(target)))continue;
            BlockPos at=pos(t,m,x,y,z);
            if(!level.getBlockState(at).equals(target))level.setBlock(at,target,COPY_FLAGS);
        }
        // The white claim core is authoritative: ensure it survives attachment updates.
        BlockPos core=pos(t,m,m.cx,m.cy,m.cz);
        if(!level.getBlockState(core.below()).isSolid())
            level.setBlock(core.below(),Blocks.STONE_BRICKS.defaultBlockState(),COPY_FLAGS);
        if(!level.getBlockState(core).is(Blocks.WHITE_BANNER))
            level.setBlock(core,Blocks.WHITE_BANNER.defaultBlockState(),COPY_FLAGS);
        int missing=0,expected=0;BlockPos first=null;
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockState target=m.cell(x,y,z);
            if(target.is(Blocks.STRUCTURE_VOID))continue;
            BlockPos at=pos(t,m,x,y,z);
            if(at.equals(core)||at.equals(core.below())&&!target.isSolid())continue;
            expected++;
            if(!sameType(level.getBlockState(at),target)){missing++;if(first==null)first=at;}
        }
        if(missing>0)BannerClaim.LOGGER.error("NPC hold {} placement incomplete: {} of {} defined cells differ, first at {}",
            t.name,missing,expected,first);
        return missing==0&&level.getBlockState(core).is(Blocks.WHITE_BANNER);
    }
    /** Real-world representation of an *unclaimed* project. Its economy clock
     * runs independently of chunks; only already loaded footprints receive work.
     * Sparse, bottom-up masonry is staggered across 4x4 work crews so a castle
     * does not materialize as a perfectly level cross-section. No banner,
     * garrison, claim block, ticking block entity or chunk ticket is created.
     * Per-visit placement is capped to avoid large stutters. */
    static boolean constructionFootprintLoaded(ServerLevel level,NpcKingdomManager.ConstructionSite site){
        if(site.template.isBlank())return false;
        NpcKingdomManager.Territory probe=new NpcKingdomManager.Territory(site.name,site.dimension,site.x,site.z);
        probe.towerTemplate=site.template;
        return footprintLoaded(level,probe);
    }
    static boolean reconcileConstruction(ServerLevel level,NpcKingdomManager.ConstructionSite site,long now,int placementBudget){
        if(site.template.isBlank())return false;
        NpcKingdomManager.Territory probe=new NpcKingdomManager.Territory(site.name,site.dimension,site.x,site.z);
        probe.towerTemplate=site.template;
        Template m=template(level,probe);
        if(m==null || !footprintLoaded(level,probe)||!constructionAreaClear(level,probe,m,null))return false;
        int targetStage=HoldingConstructionMath.visualStage(now,site.startedAt,site.readyAt);
        if(targetStage<=site.appliedStage || targetStage<=0)return false;
        if(site.baseY==0){
            List<Integer> heights=new ArrayList<>();
            for(int x=0;x<m.w;x+=Math.max(1,m.w/4))for(int z=0;z<m.d;z+=Math.max(1,m.d/4))
                heights.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    site.x-m.w/2+x,site.z-m.d/2+z)-1);
            heights.sort(Integer::compareTo);
            site.baseY=heights.get(heights.size()/2);
        }
        int depth=verticalOffsetForRiverstoneHold(m.h);
        if(site.baseY-depth<level.getMinBuildHeight()+3 || site.baseY-depth+m.h>=level.getMaxBuildHeight()-1)return false;
        probe.towerBaseY=site.baseY;
        if(site.scanStage!=targetStage){site.scanStage=targetStage;site.scanCursor=0;}
        int writes=0;
        boolean changed=false;
        while(site.scanCursor<m.cells.length){
            int idx=site.scanCursor++;
            if(site.writtenLookup.contains(idx))continue;
            int x=idx%m.w,z=(idx/m.w)%m.d,y=idx/(m.w*m.d);
            BlockState target=m.cells[idx];
            if(target.isAir() || target.is(Blocks.STRUCTURE_VOID) || target.hasBlockEntity()
                || target.getBlock() instanceof BannerBlock || target.getBlock() instanceof WallBannerBlock)continue;
            boolean detail=attachment(target);
            if(HoldingConstructionMath.requiredProgress(x,y,z,m.h,detail)>targetStage/(double)HoldingConstructionMath.VISUAL_STAGES)continue;
            BlockPos at=pos(probe,m,x,y,z);
            BlockState previous=level.getBlockState(at);
            // Never overwrite containers, spawners or other external block entities.
            if(previous.hasBlockEntity())continue;
            // Equal existing blocks were not created by us and must not be removed.
            if(previous.equals(target))continue;
            if(!level.setBlock(at,target,2))continue;
            CompoundTag old=NbtUtils.writeBlockState(previous);
            int paletteId=-1;
            for(int i=0;i<site.originalPalette.size();i++)
                if(site.originalPalette.getCompound(i).equals(old)){paletteId=i;break;}
            if(paletteId<0){paletteId=site.originalPalette.size();site.originalPalette.add(old);}
            site.writtenIndices.add(idx);site.originalIds.add(paletteId);
            site.writtenLookup.add(idx);
            changed=true;
            if(++writes>=Math.max(1,Math.min(256,placementBudget)))break;
        }
        if(site.scanCursor>=m.cells.length){
            site.appliedStage=targetStage;
            site.scanStage=-1;
            site.scanCursor=0;
            changed=true;
        }
        return changed;
    }

    /** Restore only our actual staging edits, and only while a block still
     * matches what Realmforge placed. Player-modified cells are left alone.
     * Called even if the project was completed while its chunks were unloaded.
     */
    static boolean revertConstruction(ServerLevel level,NpcKingdomManager.ConstructionSite site,int cleanupBudget){
        if(site.writtenIndices.isEmpty())return true;
        if(site.template.isBlank())return false;
        NpcKingdomManager.Territory probe=new NpcKingdomManager.Territory(site.name,site.dimension,site.x,site.z);
        probe.towerTemplate=site.template;probe.towerBaseY=site.baseY;
        Template m=template(level,probe);
        if(m==null || !footprintLoaded(level,probe))return false;
        List<BlockState> originals=readPalette(level,site.originalPalette);
        site.cleanupDirty=false;
        int changes=0;
        for(int i=site.writtenIndices.size()-1;i>=0 && changes<Math.max(1,Math.min(512,cleanupBudget));i--){
            int idx=site.writtenIndices.get(i),pid=site.originalIds.get(i);
            if(idx>=0 && idx<m.cells.length && pid>=0 && pid<originals.size()){
                int x=idx%m.w,z=(idx/m.w)%m.d,y=idx/(m.w*m.d);
                BlockPos at=pos(probe,m,x,y,z);
                BlockState current=level.getBlockState(at);
                if(current.equals(m.cells[idx]))level.setBlock(at,originals.get(pid),2);
            }
            site.writtenIndices.remove(i);site.originalIds.remove(i);
            site.writtenLookup.remove(idx);
            site.cleanupDirty=true;
            changes++;
        }
        if(!site.writtenIndices.isEmpty())return false;
        site.originalPalette=new ListTag();
        return true;
    }

    static boolean build(ServerLevel level,NpcKingdomManager.Territory t,String kingdom){
        return build(level,t,kingdom,null);
    }
    /** Commit an already-staged holding directly to the completed schematic.
     * Stage blocks never disappear in front of the player. The final tower
     * snapshot records PRE-stage terrain, not our temporary scaffold as terrain.
     * The stage ledger is cleared only after a successful final placement. */
    static boolean build(ServerLevel level,NpcKingdomManager.Territory t,String kingdom,
                         NpcKingdomManager.ConstructionSite staged){
        return buildAt(level,t,kingdom,staged,null);
    }
    private static boolean buildAt(ServerLevel level,NpcKingdomManager.Territory t,String kingdom,
                         NpcKingdomManager.ConstructionSite staged,Integer fixedY){
        if(t.towerPlaced){if(staged!=null)discardStaging(staged);return true;}
        if(t.towerTemplate.isEmpty())return false;
        Template m=template(level,t);
        if(m==null){BannerClaim.LOGGER.warn("NPC hold {} cannot build: missing or unreadable template {}",t.name,t.towerTemplate);return false;}
        if(!footprintLoaded(level,t))return false;
        if(!constructionAreaClear(level,t,m,kingdom)){
            BannerClaim.LOGGER.warn("NPC hold {} blocked by protected land or world border",t.name);
            return false;
        }
        ArrayList<Integer> ground=new ArrayList<>();
        for(int x=0;x<m.w;x+=Math.max(1,m.w/4))for(int z=0;z<m.d;z+=Math.max(1,m.d/4)){
            int xx=t.x-m.w/2+x,zz=t.z-m.d/2+z;
            ground.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,xx,zz)-1);
        }
        ground.sort(Integer::compareTo);
        t.towerBaseY=fixedY!=null?fixedY:staged!=null&&staged.baseY!=0?staged.baseY:ground.get(ground.size()/2);
        int basementDepth=verticalOffsetForRiverstoneHold(m.h);
        if(t.towerBaseY-basementDepth<level.getMinBuildHeight()+3||t.towerBaseY-basementDepth+m.h>=level.getMaxBuildHeight()-1){
            BannerClaim.LOGGER.warn("NPC hold {} cannot build {}: height {} outside build limits",t.name,t.towerTemplate,t.towerBaseY);
            return false;
        }
        // Existing white cores and decorative banners are BLOCK ENTITIES in Minecraft.
        // The previous unconditional block-entity check rejected their entire outpost.
        // Keep protecting containers/spawners and other non-banner block entities.
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockPos at=pos(t,m,x,y,z);
            if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
            BlockState state=level.getBlockState(at);
            if(state.hasBlockEntity() && !(state.getBlock() instanceof BannerBlock)
                && !(state.getBlock() instanceof WallBannerBlock)){
                BannerClaim.LOGGER.warn("NPC outpost {} blocked by {} at {} (template {}); construction postponed",
                    t.name,state.getBlock(),at,t.towerTemplate);
                return false;
            }
        }
        int volume=m.w*m.h*m.d;int[] before=new int[volume],after=new int[volume];
        Palette oldPalette=new Palette(),newPalette=new Palette();
        java.util.Map<Integer,BlockState> stagedOriginals=new java.util.HashMap<>();
        if(staged!=null&&!staged.writtenIndices.isEmpty()){
            java.util.List<BlockState> oldStates=readPalette(level,staged.originalPalette);
            for(int i=0;i<staged.writtenIndices.size()&&i<staged.originalIds.size();i++){
                int idx=staged.writtenIndices.get(i),pid=staged.originalIds.get(i);
                if(idx>=0&&idx<volume&&pid>=0&&pid<oldStates.size())
                    stagedOriginals.put(idx,oldStates.get(pid));
            }
        }
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            int index=m.index(x,y,z);
            if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID)){
                before[index]=oldPalette.id(Blocks.AIR.defaultBlockState());continue;
            }
            BlockState old=level.getBlockState(pos(t,m,x,y,z));
            // Only replace the previous terrain for cells WE actually staged;
            // never erase a player's newer modification from the snapshot.
            if(stagedOriginals.containsKey(index)&&old.equals(m.cells[index]))
                old=stagedOriginals.get(index);
            // Do not resurrect a legacy claim banner when the outpost is deleted.
            if(old.is(Blocks.WHITE_BANNER))old=Blocks.AIR.defaultBlockState();
            before[index]=oldPalette.id(old);
        }
        Attempt attempt=captureAttempt(level,t,m);
        int previousRevision=t.towerBuildRevision;
        CompoundTag previousSnapshot=t.towerSnapshot;ListTag previousSupports=t.towerSupports;
        ListTag supports=new ListTag();
        boolean committed=false;
        try{
        if(!place(level,t,m)){
            BannerClaim.LOGGER.error("Failed to build NPC outpost {} from {} at {},{},{}: incomplete structure or missing core",
                t.name,t.towerTemplate,t.x,t.towerBaseY,t.z);
            return false;
        }
        t.towerPlaced=true;t.towerBuildRevision=REVISION;
        refreshBanners(level,t,kingdom);
        // Optional sparse supports beneath the structure's footprint, with exact restoration data.
        for(int x=0;x<m.w;x+=Math.max(1,m.w/4))for(int z=0;z<m.d;z+=Math.max(1,m.d/4)){
            if(m.cell(x,0,z).is(Blocks.STRUCTURE_VOID)||m.cell(x,0,z).isAir())continue;
            BlockPos foot=pos(t,m,x,0,z).below();
            for(int depth=0;depth<12;depth++){
                BlockPos at=foot.below(depth);if(at.getY()<=level.getMinBuildHeight()||!level.getFluidState(at).isEmpty())break;
                BlockState previous=level.getBlockState(at);
                if(!previous.isAir()&&!previous.canBeReplaced())break;
                CompoundTag entry=new CompoundTag();entry.putLong("pos",at.asLong());entry.put("old",NbtUtils.writeBlockState(previous));
                supports.add(entry);
                level.setBlock(at,Blocks.STONE_BRICKS.defaultBlockState(),COPY_FLAGS);
            }
        }
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++)
            after[m.index(x,y,z)]=newPalette.id(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID)
                ?Blocks.AIR.defaultBlockState():level.getBlockState(pos(t,m,x,y,z)));
        CompoundTag snapshot=new CompoundTag();snapshot.put("beforePalette",oldPalette.tags);
        snapshot.put("afterPalette",newPalette.tags);snapshot.putIntArray("beforeIds",before);
        snapshot.putIntArray("afterIds",after);t.towerSnapshot=snapshot;t.towerSupports=supports;
        BannerClaim.LOGGER.info("Built NPC hold {} using {} ({}x{}x{})",t.name,t.towerTemplate,m.w,m.h,m.d);
        if(staged!=null)discardStaging(staged);
        committed=true;return true;
        }catch(RuntimeException e){
            BannerClaim.LOGGER.error("NPC hold placement exception "+t.name,e);return false;
        }finally{
            if(!committed){
                t.towerPlaced=false;t.towerBuildRevision=previousRevision;t.towerSnapshot=previousSnapshot;t.towerSupports=previousSupports;
                for(Tag tag:supports)if(tag instanceof CompoundTag entry)
                    level.setBlock(BlockPos.of(entry.getLong("pos")),NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),entry.getCompound("old")),COPY_FLAGS);
                restoreAttempt(level,t,m,attempt);
            }
        }
    }
    private static void discardStaging(NpcKingdomManager.ConstructionSite staged){
        staged.writtenIndices.clear();staged.originalIds.clear();staged.writtenLookup.clear();
        staged.originalPalette=new ListTag();staged.cleanupDirty=true;
    }

    static boolean repair(ServerLevel level,NpcKingdomManager.Territory t,String kingdom){
        if(!t.towerPlaced||!footprintLoaded(level,t))return false;
        if(t.towerTemplate.isEmpty())t.towerTemplate=LEGACY;
        Template m=template(level,t);
        if(m==null)return false;
        // Earlier builds could mark the tower as placed despite having no visible
        // building. Check actual structural blocks rather than trusting saved flags.
        int sampled=0,matching=0;
        int stride=Math.max(1,m.cells.length/2048);
        for(int idx=0;idx<m.cells.length;idx+=stride){
            BlockState expected=m.cells[idx];
            if(expected.isAir()||expected.is(Blocks.STRUCTURE_VOID)||isAccentFabric(expected)||expected.getBlock() instanceof BannerBlock||expected.getBlock() instanceof WallBannerBlock)continue;
            int x=idx%m.w,z=(idx/m.w)%m.d,y=idx/(m.w*m.d);
            sampled++;
            if(sameType(level.getBlockState(pos(t,m,x,y,z)),expected))matching++;
        }
        if(sampled>=10 && matching*4<sampled){
            BannerClaim.LOGGER.warn("NPC outpost {} marked built but only {}/{} sample blocks match {}; rebuilding missing structure",
                t.name,matching,sampled,t.towerTemplate);
            // The original before-snapshot is preserved; update only the after-snapshot
            // so later hold removal still restores the terrain from before construction.
            CompoundTag snapshot=t.towerSnapshot;
            Restoration restored=restoration(level,t,m);
            if(restored==null){
                BannerClaim.LOGGER.error("NPC outpost {} has no valid terrain snapshot; cannot safely auto-rebuild",t.name);
                return false;
            }
            for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
                if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
                BlockPos at=pos(t,m,x,y,z);BlockState state=level.getBlockState(at);
                int i=m.index(x,y,z);
                BlockState expected=m.cell(x,y,z);
                if(protectedEntity(state)&&!sameType(state,expected)
                    ||!state.isAir()&&!sameType(state,expected)&&!ownedPlaced(m,x,y,z,restored.built.get(restored.after[i]),state)
                    &&!state.equals(restored.old.get(restored.before[i]))){
                    BannerClaim.LOGGER.warn("NPC outpost {} repair blocked by foreign modification {} at {}",t.name,state.getBlock(),at);
                    return false;
                }
            }
            Attempt attempt=captureAttempt(level,t,m);
            boolean placedOk=false;
            try{placedOk=place(level,t,m);}catch(RuntimeException e){BannerClaim.LOGGER.error("NPC hold repair exception "+t.name,e);}
            if(!placedOk){restoreAttempt(level,t,m,attempt);return false;}
            refreshBanners(level,t,kingdom);
            Palette afterPalette=new Palette();int[] after=new int[m.cells.length];
            for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
                int idx=m.index(x,y,z);
                after[idx]=afterPalette.id(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID)
                    ?Blocks.AIR.defaultBlockState():level.getBlockState(pos(t,m,x,y,z)));
            }
            snapshot.put("afterPalette",afterPalette.tags);
            snapshot.putIntArray("afterIds",after);
            t.towerSnapshot=snapshot;
        }
        if(HoldVariationPlan.riverstoneAlias(t.towerTemplate)&&m.w==149&&m.h==96)
            repairWallLandings(level,t,m);
        t.towerBuildRevision=REVISION;
        refreshBanners(level,t,kingdom);
        return true;
    }
    /** Safe in-place revision for existing dense L3 holds; keep original design ID
     * and add the bridge to afterIds so later demolition also restores its terrain. */
    private static void repairWallLandings(ServerLevel level,NpcKingdomManager.Territory t,Template m){
        Restoration r=restoration(level,t,m);if(r==null)return;
        int rotation=HoldVariationPlan.procedural(t.towerTemplate)
            ?HoldVariationPlan.rotation(HoldVariationPlan.seed(t.towerTemplate),m.w,m.d,m.cx,m.cz):0;
        Palette palette=new Palette();
        for(BlockState b:r.built)palette.id(b);
        // Preserve original IDs even if a historic palette had duplicate states.
        int[] after=new int[r.after.length];
        for(int i=0;i<after.length;i++)after[i]=palette.id(r.built.get(r.after[i]));
        boolean changed=false;
        for(var p:HoldWallLandingPlan.cells(m.w,m.d)){
            int x=HoldVariationPlan.x(p.x(),p.z(),m.w,rotation),z=HoldVariationPlan.z(p.x(),p.z(),m.d,rotation);
            int wx=HoldVariationPlan.x(p.wallX(),p.z(),m.w,rotation),wz=HoldVariationPlan.z(p.wallX(),p.z(),m.d,rotation);
            int sx=HoldVariationPlan.x(p.stairX(),p.z(),m.w,rotation),sz=HoldVariationPlan.z(p.stairX(),p.z(),m.d,rotation);
            BlockPos at=pos(t,m,x,p.y(),z);BlockState deck=level.getBlockState(pos(t,m,wx,p.y(),wz));
            if(m.cell(x,p.y(),z).is(Blocks.STRUCTURE_VOID)||!level.getBlockState(at).isAir()||!deck.isSolid()
                ||!level.getBlockState(pos(t,m,sx,p.y(),sz)).isSolid()
                ||!level.getBlockState(at.above()).isAir()||!level.getBlockState(at.above(2)).isAir())continue;
            if(level.setBlock(at,deck,COPY_FLAGS)){after[m.index(x,p.y(),z)]=palette.id(deck);changed=true;}
        }
        if(changed){
            t.towerSnapshot.put("afterPalette",palette.tags);t.towerSnapshot.putIntArray("afterIds",after);
            BannerClaim.LOGGER.info("NPC hold {}: repaired L3 wall walk landings",t.name);
        }
    }
    // Match the Xaero, admin and battle-report palette exactly, including
    // unique Quickstart assignments and legacy kingdom name fallbacks.
    private static int kingdomColorIndex(String kingdom){
        return NpcKingdomColors.paletteIndex(kingdom);
    }
    private static boolean isAccentFabric(BlockState state){
        String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if(!name.endsWith("_wool")&&!name.endsWith("_carpet"))return false;
        // Gray/black/white/brown are deliberately retained as neutral structural
        // fabrics in the refined castles; the saturated fabric is the heraldry.
        return !name.startsWith("white_")&&!name.startsWith("light_gray_")
            &&!name.startsWith("gray_")&&!name.startsWith("black_")
            &&!name.startsWith("brown_");
    }
    private static Block coloredFabric(String kingdom,boolean carpet){
        int color=kingdomColorIndex(kingdom);
        if(carpet)return switch(color){
            case 0->Blocks.BLUE_CARPET;case 1->Blocks.RED_CARPET;case 2->Blocks.GREEN_CARPET;
            case 3->Blocks.YELLOW_CARPET;case 4->Blocks.PURPLE_CARPET;case 5->Blocks.CYAN_CARPET;
            case 6->Blocks.PINK_CARPET;case 7->Blocks.LIME_CARPET;case 8->Blocks.ORANGE_CARPET;
            case 9->Blocks.LIGHT_BLUE_CARPET;case 10->Blocks.BROWN_CARPET;default->Blocks.MAGENTA_CARPET;};
        return switch(color){
            case 0->Blocks.BLUE_WOOL;case 1->Blocks.RED_WOOL;case 2->Blocks.GREEN_WOOL;
            case 3->Blocks.YELLOW_WOOL;case 4->Blocks.PURPLE_WOOL;case 5->Blocks.CYAN_WOOL;
            case 6->Blocks.PINK_WOOL;case 7->Blocks.LIME_WOOL;case 8->Blocks.ORANGE_WOOL;
            case 9->Blocks.LIGHT_BLUE_WOOL;case 10->Blocks.BROWN_WOOL;default->Blocks.MAGENTA_WOOL;};
    }
    private static Block coloredBanner(String kingdom,boolean wall){
        int color=kingdomColorIndex(kingdom);
        if(wall)return switch(color){
            case 0->Blocks.BLUE_WALL_BANNER;case 1->Blocks.RED_WALL_BANNER;case 2->Blocks.GREEN_WALL_BANNER;
            case 3->Blocks.YELLOW_WALL_BANNER;case 4->Blocks.PURPLE_WALL_BANNER;case 5->Blocks.CYAN_WALL_BANNER;
            case 6->Blocks.PINK_WALL_BANNER;case 7->Blocks.LIME_WALL_BANNER;case 8->Blocks.ORANGE_WALL_BANNER;
            case 9->Blocks.LIGHT_BLUE_WALL_BANNER;case 10->Blocks.BROWN_WALL_BANNER;default->Blocks.MAGENTA_WALL_BANNER;};
        return switch(color){
            case 0->Blocks.BLUE_BANNER;case 1->Blocks.RED_BANNER;case 2->Blocks.GREEN_BANNER;
            case 3->Blocks.YELLOW_BANNER;case 4->Blocks.PURPLE_BANNER;case 5->Blocks.CYAN_BANNER;
            case 6->Blocks.PINK_BANNER;case 7->Blocks.LIME_BANNER;case 8->Blocks.ORANGE_BANNER;
            case 9->Blocks.LIGHT_BLUE_BANNER;case 10->Blocks.BROWN_BANNER;default->Blocks.MAGENTA_BANNER;};
    }
    static void refreshBanners(ServerLevel level,NpcKingdomManager.Territory t,String kingdom){
        if(!t.towerPlaced||!footprintLoaded(level,t))return;
        Template m=template(level,t);if(m==null)return;
        // Only recolor accent fabrics that were part of the original schematic.
        // Do not overwrite air, doors, custom replacements or neutral masonry.
        for(int[] a:m.accents){
            BlockPos at=pos(t,m,a[0],a[1],a[2]);
            BlockState current=level.getBlockState(at);
            String blockName=net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(current.getBlock()).getPath();
            boolean carpet=blockName.endsWith("_carpet");
            if(!carpet&&!blockName.endsWith("_wool"))continue;
            BlockState target=coloredFabric(kingdom,carpet).defaultBlockState();
            if(!current.equals(target))level.setBlock(at,target,COPY_FLAGS);
        }
        for(int i=0;i+2<m.flags.length;i+=3){
            int x=m.flags[i],y=m.flags[i+1],z=m.flags[i+2];
            if(x<0||x>=m.w||y<0||y>=m.h||z<0||z>=m.d)continue;
            BlockState source=m.cell(x,y,z);boolean wall=source.getBlock() instanceof WallBannerBlock;
            BlockState target=coloredBanner(kingdom,wall).defaultBlockState();
            if(wall && source.hasProperty(WallBannerBlock.FACING))
                target=target.setValue(WallBannerBlock.FACING,source.getValue(WallBannerBlock.FACING));
            BlockPos at=pos(t,m,x,y,z);
            if(at.equals(pos(t,m,m.cx,m.cy,m.cz)))continue;
            if(target.canSurvive(level,at)&&!level.getBlockState(at).equals(target))level.setBlock(at,target,COPY_FLAGS);
        }
    }
    private static boolean flag(Template m,int x,int y,int z){
        for(int i=0;i+2<m.flags.length;i+=3)if(m.flags[i]==x&&m.flags[i+1]==y&&m.flags[i+2]==z)return true;
        return false;
    }
    private static boolean ownedPlaced(Template m,int x,int y,int z,BlockState built,BlockState current){
        // Connection/shape/open/lit changes must not strand old stairs, fences,
        // doors or furniture. Do not confuse an unrelated replacement block with ours.
        String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(current.getBlock()).getPath();
        return sameType(current,built)
            ||isAccentFabric(m.cell(x,y,z))&&(name.endsWith("_wool")||name.endsWith("_carpet"))
            ||flag(m,x,y,z)&&(current.getBlock() instanceof BannerBlock||current.getBlock() instanceof WallBannerBlock)
            ||x==m.cx&&y==m.cy&&z==m.cz&&current.is(Blocks.WHITE_BANNER);
    }
    private record Restoration(Template template,int[] before,int[] after,List<BlockState> old,List<BlockState> built){}
    private static Restoration restoration(ServerLevel level,NpcKingdomManager.Territory t,Template m){
        CompoundTag snapshot=t.towerSnapshot;
        int[] before=snapshot.getIntArray("beforeIds"),after=snapshot.getIntArray("afterIds");
        if(before.length!=m.cells.length||after.length!=m.cells.length)return null;
        List<BlockState> old=readPalette(level,snapshot.getList("beforePalette",Tag.TAG_COMPOUND));
        List<BlockState> built=readPalette(level,snapshot.getList("afterPalette",Tag.TAG_COMPOUND));
        for(int i=0;i<before.length;i++)if(before[i]<0||before[i]>=old.size()||after[i]<0||after[i]>=built.size())return null;
        return new Restoration(m,before,after,old,built);
    }
    private static boolean willRestore(Restoration r,int x,int y,int z,BlockState current){
        Template m=r.template;
        if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))return false;
        int i=m.index(x,y,z);BlockState previous=r.old.get(r.before[i]),built=r.built.get(r.after[i]);
        return !previous.equals(built)&&ownedPlaced(m,x,y,z,built,current);
    }
    private static int localX(NpcKingdomManager.Territory t,Template m,BlockPos at){return at.getX()-t.x+m.w/2;}
    private static int localY(NpcKingdomManager.Territory t,Template m,BlockPos at){return at.getY()-t.towerBaseY+verticalOffsetForRiverstoneHold(m.h);}
    private static int localZ(NpcKingdomManager.Territory t,Template m,BlockPos at){return at.getZ()-t.z+m.d/2;}
    private static boolean inside(Template m,int x,int y,int z){return x>=0&&x<m.w&&y>=0&&y<m.h&&z>=0&&z<m.d;}
    /** Keep the old hold intact unless the full replacement is feasible.
     * Journal only cells removal may change, then roll them back if build fails. */
    static boolean replace(ServerLevel level,NpcKingdomManager.Territory t,String kingdom,String desired){
        if(!t.towerPlaced||t.towerTemplate.equals(desired))return false;
        Template old=template(level,t);
        if(old==null||!footprintLoaded(level,t))return false;
        Restoration r=restoration(level,t,old);
        if(r==null){BannerClaim.LOGGER.error("NPC hold {} upgrade blocked: invalid old snapshot",t.name);return false;}
        NpcKingdomManager.Territory probe=new NpcKingdomManager.Territory(t.name,t.dimension,t.x,t.z);
        probe.towerTemplate=desired;probe.towerBaseY=t.towerBaseY;
        if(!footprintLoaded(level,probe))return false;
        Template next=template(level,probe);
        if(next==null||!constructionAreaClear(level,probe,next,kingdom))return false;
        int baseY=t.towerBaseY,depth=verticalOffsetForRiverstoneHold(next.h);
        if(baseY-depth<level.getMinBuildHeight()+3||baseY-depth+next.h>=level.getMaxBuildHeight()-1){
            BannerClaim.LOGGER.warn("NPC hold {} upgrade blocked: replacement exceeds world height at {}",t.name,baseY);
            return false;
        }
        // Evaluate the actual replacement volume and predicted post-removal state.
        // Generated old furniture may be removed, but foreign/stocked containers may not.
        for(int y=0;y<next.h;y++)for(int z=0;z<next.d;z++)for(int x=0;x<next.w;x++){
            if(next.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
            BlockPos at=pos(probe,next,x,y,z);BlockState current=level.getBlockState(at);
            if(!protectedEntity(current))continue;
            int ox=localX(t,old,at),oy=localY(t,old,at),oz=localZ(t,old,at);
            if(!inside(old,ox,oy,oz)||!willRestore(r,ox,oy,oz,current)
                ||protectedEntity(r.old.get(r.before[old.index(ox,oy,oz)]))||hasContents(level,at)){
                BannerClaim.LOGGER.warn("NPC hold {} upgrade postponed: protected or stocked block entity {} at {}",t.name,current.getBlock(),at);
                return false;
            }
        }
        BlockState[] journal=new BlockState[old.cells.length];
        Map<Integer,CompoundTag> entities=new HashMap<>();
        for(int y=0;y<old.h;y++)for(int z=0;z<old.d;z++)for(int x=0;x<old.w;x++){
            int i=old.index(x,y,z);BlockPos at=pos(t,old,x,y,z);BlockState current=level.getBlockState(at);
            boolean core=x==old.cx&&y==old.cy&&z==old.cz&&current.is(Blocks.WHITE_BANNER);
            if(!willRestore(r,x,y,z,current)&&!core)continue;
            if(hasContents(level,at)){BannerClaim.LOGGER.warn("NPC hold {} upgrade postponed: stocked furniture at {}",t.name,at);return false;}
            journal[i]=current;
            var entity=level.getBlockEntity(at);
            if(entity!=null)entities.put(i,entity.saveWithFullMetadata(level.registryAccess()));
        }
        String oldId=t.towerTemplate;int oldRev=t.towerBuildRevision;
        CompoundTag oldSnapshot=t.towerSnapshot;ListTag oldSupports=t.towerSupports;
        Map<BlockPos,BlockState> supportJournal=new HashMap<>();
        for(Tag tag:oldSupports)if(tag instanceof CompoundTag e){
            BlockPos at=BlockPos.of(e.getLong("pos"));supportJournal.put(at,level.getBlockState(at));
        }
        boolean success=false;
        try{
            if(!remove(level,t))return false;
            t.towerTemplate=desired;t.pending=true;
            success=buildAt(level,t,kingdom,null,baseY);
            return success;
        }finally{
            if(!success){
                t.towerTemplate=oldId;t.towerBaseY=baseY;t.towerBuildRevision=oldRev;
                t.towerSnapshot=oldSnapshot;t.towerSupports=oldSupports;t.towerPlaced=true;
                for(var e:supportJournal.entrySet())level.setBlock(e.getKey(),e.getValue(),COPY_FLAGS);
                for(int pass=0;pass<2;pass++)for(int i=0;i<journal.length;i++){
                    BlockState state=journal[i];if(state==null||(pass==0&&attachment(state))||(pass==1&&!attachment(state)))continue;
                    int x=i%old.w,z=i/old.w%old.d,y=i/(old.w*old.d);
                    level.setBlock(pos(t,old,x,y,z),state,COPY_FLAGS);
                }
                for(var e:entities.entrySet()){
                    int i=e.getKey();var entity=level.getBlockEntity(pos(t,old,i%old.w,i/(old.w*old.d),i/old.w%old.d));
                    if(entity!=null){entity.loadWithComponents(e.getValue(),level.registryAccess());entity.setChanged();}
                }
                int remaining=0;for(int i=0;i<journal.length;i++)if(journal[i]!=null&&!sameType(
                    level.getBlockState(pos(t,old,i%old.w,i/(old.w*old.d),i/old.w%old.d)),journal[i]))remaining++;
                if(remaining==0)BannerClaim.LOGGER.warn("NPC hold {} replacement not committed; prior hold restored",t.name);
                else{
                    t.towerBuildRevision=0;
                    BannerClaim.LOGGER.error("NPC hold {} replacement rollback incomplete ({} cells); retained original restoration data",t.name,remaining);
                }
            }
        }
    }
    private static boolean stateMatchesAfterWrite(ServerLevel level,BlockPos at,BlockState previous){
        if(!level.getBlockState(at).equals(previous))level.setBlock(at,previous,COPY_FLAGS);
        return sameType(level.getBlockState(at),previous);
    }
    static boolean remove(ServerLevel level,NpcKingdomManager.Territory t){
        if(!t.towerPlaced)return true;
        Template m=template(level,t);
        if(m==null||!footprintLoaded(level,t))return false;
        Restoration r=restoration(level,t,m);
        if(r==null){BannerClaim.LOGGER.error("NPC outpost {} has invalid restoration snapshot; preserving blocks",t.name);return false;}
        // Protect contents rather than destroying an occupied container during an upgrade.
        for(int y=m.h-1;y>=0;y--)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockPos at=pos(t,m,x,y,z);BlockState current=level.getBlockState(at);
            if(protectedEntity(current)&&willRestore(r,x,y,z,current)&&hasContents(level,at)){
                BannerClaim.LOGGER.warn("NPC hold {} removal blocked by stocked furniture at {}",t.name,at);return false;
            }
        }
        for(int y=m.h-1;y>=0;y--)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            BlockPos at=pos(t,m,x,y,z);BlockState current=level.getBlockState(at);
            if(willRestore(r,x,y,z,current)){
                BlockState previous=r.old.get(r.before[m.index(x,y,z)]);
                if(!stateMatchesAfterWrite(level,at,previous)){
                    BannerClaim.LOGGER.warn("NPC hold {} restoration blocked at {}; retaining saved snapshot",t.name,at);
                    return false;
                }
            }
        }
        BlockPos at=core(level,t);
        if(level.getBlockState(at).is(Blocks.WHITE_BANNER))level.setBlock(at,Blocks.AIR.defaultBlockState(),COPY_FLAGS);
        for(Tag tag:t.towerSupports)if(tag instanceof CompoundTag entry){
            BlockPos foot=BlockPos.of(entry.getLong("pos"));
            if(level.getBlockState(foot).is(Blocks.STONE_BRICKS))
                level.setBlock(foot,NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),entry.getCompound("old")),COPY_FLAGS);
        }
        t.towerPlaced=false;t.towerSnapshot=new CompoundTag();t.towerSupports=new ListTag();
        return true;
    }
    static String status(ServerLevel level,NpcKingdomManager.Territory t){
        Template m=template(level,t);
        if(m==null)return "template missing/unreadable (see latest.log)";
        if(!footprintLoaded(level,t))return "waiting for footprint chunks "+Arrays.toString(chunkBounds(level,t));
        if(t.towerPlaced)return "built="+t.towerTemplate+" revision="+t.towerBuildRevision
            +" core="+core(level,t)+" banner="+(findClaimBanner(level,t)!=null)
            +(m.navigation==null?"":" navigation {"+m.navigation+"}");
        int[] bounds=chunkBounds(level,t);
        int estimatedBase=t.towerBaseY;
        if(estimatedBase==0){
            estimatedBase=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,t.x,t.z)-1;
        }
        for(int y=0;y<m.h;y++)for(int z=0;z<m.d;z++)for(int x=0;x<m.w;x++){
            if(m.cell(x,y,z).is(Blocks.STRUCTURE_VOID))continue;
            BlockPos at=new BlockPos(t.x-m.w/2+x,estimatedBase+y-verticalOffsetForRiverstoneHold(m.h),t.z-m.d/2+z);
            BlockState state=level.getBlockState(at);
            if(state.hasBlockEntity() && !(state.getBlock() instanceof BannerBlock)
                && !(state.getBlock() instanceof WallBannerBlock))
                return "blocked by "+state.getBlock()+" at "+at+"; see latest.log";
        }
        return "ready to build "+(t.towerTemplate.isEmpty()?LEGACY:t.towerTemplate)
            +" ("+m.w+"x"+m.h+"x"+m.d+") chunks="+Arrays.toString(bounds)
            +"; run /npckingdom towerbuild <kingdom> <index> to retry now";
    }
    static BlockPos garrisonSpawn(ServerLevel level,NpcKingdomManager.Territory t,int slot){
        Template m=template(level,t);
        if(m==null)return new BlockPos(t.x,t.towerBaseY+3,t.z);
        List<int[]> candidates=(slot%4==0&&!m.upper.isEmpty())?m.upper:(!m.inside.isEmpty()?m.inside:m.upper);
        if(m.navigation!=null){
            // A blocked or damaged floor must not spawn an infantryman in midair.
            // Try connected elevated candidates first, then a connected lower one.
            for(List<int[]> group:java.util.List.of(candidates,m.inside)){
                int limit=Math.min(16,group.size());
                for(int j=0;j<limit;j++){
                    int[] xyz=group.get(Math.floorMod(slot*17+slot/3+j,group.size()));
                    BlockPos at=pos(t,m,xyz[0],xyz[1],xyz[2]);
                    if(level.hasChunkAt(at)&&level.getBlockState(at).isAir()&&level.getBlockState(at.above()).isAir()
                        &&level.getBlockState(at.below()).isSolid())return at;
                }
            }
            return null;
        }
        if(candidates.isEmpty())return new BlockPos(t.x,t.towerBaseY+3,t.z);
        int[] xyz=candidates.get(Math.floorMod(slot*17+slot/3,candidates.size()));
        return pos(t,m,xyz[0],xyz[1],xyz[2]);
    }
}
