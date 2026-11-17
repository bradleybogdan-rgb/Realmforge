package com.bannerclaim;
import java.util.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** V7B.4: culture-specific roof and crown surface geometry, independent of biome palettes. */
final class HoldCulturalArchitecture {
    static final int VERSION=1;
    enum Roof { GABLE, STEPPED_VAULT, CURVED_GABLE, LONG_GABLE, DOME, SHED, GOTHIC, SPIRE }
    enum Crown { CONICAL, BASTION, PETAL, HELMET, DOMED, BATTERED, NEEDLE, HORNED }
    enum Arch { ROUND, ANGULAR, POINTED, BRACED, HORSESHOE, LINTEL, LANCET, RECESSED }
    enum Region { TEMPERATE, COLD, ARID, TROPICAL, VOLCANIC, COASTAL, TAIGA, WETLAND }
    record Style(Roof roof,Crown crown,HoldCompositionV2.TowerShape tower,Arch arch,int eave,int cornice,int pierSpacing,int windowHeight) {}
    record Palette(String masonry,String masonryStair,String masonrySlab,String timber,String post,String roof,String roofStair,String paving,String trim) {
        List<String> blocks(){return List.of(masonry,masonryStair,masonrySlab,timber,post,roof,roofStair,paving,trim);}
    }
    record RoofCell(int x,int y,int z,int mass) {}
    record TowerCell(int x,int y,int z,int tower) {}
    record Portal(Arch arch,List<Integer> openingHeights) { Portal{openingHeights=List.copyOf(openingHeights);} }
    record MassProfile(int id,int eaveY,int ridgeY,Roof roof,int pierSpacing,int windowHeight) {}
    record Plan(Style style,Region region,Palette palette,List<RoofCell> roofs,List<TowerCell> crowns,List<MassProfile> masses,Portal portal) {
        Plan{roofs=List.copyOf(roofs);crowns=List.copyOf(crowns);masses=List.copyOf(masses);}
    }
    static Style style(String culture){return switch(culture){
        case "dwarven" -> new Style(Roof.STEPPED_VAULT,Crown.BASTION,HoldCompositionV2.TowerShape.SQUARE,Arch.ANGULAR,2,2,5,2);
        case "elvish" -> new Style(Roof.CURVED_GABLE,Crown.PETAL,HoldCompositionV2.TowerShape.OCTAGONAL,Arch.POINTED,2,1,7,4);
        case "woodland_ranger" -> new Style(Roof.LONG_GABLE,Crown.HELMET,HoldCompositionV2.TowerShape.D_SHAPED,Arch.BRACED,1,1,4,2);
        case "desert_sultanate" -> new Style(Roof.DOME,Crown.DOMED,HoldCompositionV2.TowerShape.SQUARE,Arch.HORSESHOE,1,2,6,3);
        case "orcish" -> new Style(Roof.SHED,Crown.BATTERED,HoldCompositionV2.TowerShape.SQUARE,Arch.LINTEL,1,2,4,2);
        case "undead" -> new Style(Roof.GOTHIC,Crown.NEEDLE,HoldCompositionV2.TowerShape.ROUND,Arch.LANCET,2,1,5,4);
        case "demon" -> new Style(Roof.SPIRE,Crown.HORNED,HoldCompositionV2.TowerShape.OCTAGONAL,Arch.RECESSED,2,2,6,3);
        case "rohan" -> new Style(Roof.GABLE,Crown.CONICAL,HoldCompositionV2.TowerShape.ROUND,Arch.ROUND,1,1,5,3);
        default -> throw new IllegalArgumentException("Unknown culture "+culture);};}
    /** Biome key + base temperature; cold wins over arid/coastal naming. */
    static Region region(String biome,double temperature){
        String key=biome.toLowerCase(Locale.ROOT),id=key.substring(key.indexOf(':')+1);
        if(id.contains("frozen")||id.contains("snow")||id.contains("ice")||id.equals("grove")||id.contains("jagged_peaks")||temperature<0.15)return Region.COLD;
        if(key.startsWith("minecraft:")&&Set.of("nether_wastes","basalt_deltas","crimson_forest","warped_forest","soul_sand_valley").contains(id)||id.contains("volcanic"))return Region.VOLCANIC;
        if(id.contains("desert")||id.contains("badlands")||id.contains("savanna")||id.contains("arid"))return Region.ARID;
        if(id.contains("jungle")||id.contains("tropical"))return Region.TROPICAL;
        if(id.contains("swamp")||id.contains("marsh")||id.contains("bog"))return Region.WETLAND;
        if(id.contains("taiga"))return Region.TAIGA;
        if(id.contains("beach")||id.contains("ocean")||id.contains("coast")||id.contains("shore"))return Region.COASTAL;
        return Region.TEMPERATE;
    }
    static Palette palette(Region region,long seed){boolean alt=(seed&1L)!=0;return switch(region){
        case COLD -> alt?new Palette("deepslate_bricks","deepslate_brick_stairs","deepslate_brick_slab","spruce_planks","stripped_spruce_log","deepslate_tiles","deepslate_tile_stairs","cobbled_deepslate","polished_deepslate"):new Palette("stone_bricks","stone_brick_stairs","stone_brick_slab","spruce_planks","stripped_spruce_log","spruce_planks","spruce_stairs","cobblestone","polished_andesite");
        case ARID -> new Palette("sandstone","sandstone_stairs","sandstone_slab",alt?"acacia_planks":"jungle_planks",alt?"stripped_acacia_log":"stripped_jungle_log","smooth_sandstone","smooth_sandstone_stairs","cut_sandstone","chiseled_sandstone");
        case TROPICAL -> new Palette("mossy_stone_bricks","mossy_stone_brick_stairs","mossy_stone_brick_slab","jungle_planks","stripped_jungle_log","jungle_planks","jungle_stairs","mossy_cobblestone","polished_andesite");
        case VOLCANIC -> new Palette("polished_blackstone_bricks","polished_blackstone_brick_stairs","polished_blackstone_brick_slab","crimson_planks","stripped_crimson_stem","polished_blackstone","polished_blackstone_stairs","blackstone","gilded_blackstone");
        case COASTAL -> new Palette("stone_bricks","stone_brick_stairs","stone_brick_slab","oak_planks","stripped_oak_log","dark_oak_planks","dark_oak_stairs","cobblestone","polished_diorite");
        case TAIGA -> new Palette("cobblestone","cobblestone_stairs","cobblestone_slab","spruce_planks","stripped_spruce_log","spruce_planks","spruce_stairs","cobblestone","stone_bricks");
        case WETLAND -> new Palette("mossy_cobblestone","mossy_cobblestone_stairs","mossy_cobblestone_slab","mangrove_planks","stripped_mangrove_log","dark_oak_planks","dark_oak_stairs","mossy_cobblestone","polished_andesite");
        default -> new Palette("stone_bricks","stone_brick_stairs","stone_brick_slab",alt?"birch_planks":"oak_planks",alt?"stripped_birch_log":"stripped_oak_log","spruce_planks","spruce_stairs","cobblestone","chiseled_stone_bricks");};}
    static Portal portal(Arch a){List<Integer> h=new ArrayList<>();for(int x=-4;x<=4;x++){int q=Math.abs(x);h.add(switch(a){case ROUND->q==0?6:q<=2?5:q==3?4:0;case ANGULAR->q<=1?6:q<=2?5:q==3?4:0;case POINTED->q==0?8:q==1?7:q==2?5:q==3?3:0;case BRACED->q<=2?4:q==3?3:0;case HORSESHOE->q<=1?7:q==2?6:q==3?5:0;case LINTEL->q<=2?4:0;case LANCET->q==0?9:q==1?7:q==2?5:0;case RECESSED->q<=1?7:q==2?5:q==3?3:0;});}return new Portal(a,h);}
    private static int rise(Style s,Box b,int x,int z){int a=Math.min(x-b.x(),b.endX()-1-x),c=Math.min(z-b.z(),b.endZ()-1-z),edge=Math.min(a,c),cross=b.w()>=b.d()?c:a;double u=(2.0*(x-b.x())-(b.w()-1))/Math.max(1,b.w()-1),v=(2.0*(z-b.z())-(b.d()-1))/Math.max(1,b.d()-1);return switch(s.roof){case GABLE->cross;case LONG_GABLE->cross+cross/2;case STEPPED_VAULT->(edge/2)*2;case CURVED_GABLE->(int)Math.floor(Math.sqrt(cross)*3);case DOME->(int)Math.round(Math.sqrt(Math.max(0,1-(u*u+v*v)/2))*Math.min(b.w(),b.d())/3.0);case SHED->(b.w()>=b.d()?z-b.z():x-b.x())/3;case GOTHIC->cross*2;case SPIRE->edge*2+edge/2;};}
    private static boolean towerMask(HoldCompositionV2.TowerShape shape,int x,int z,int r){return switch(shape){case SQUARE->true;case ROUND->x*x+z*z<=r*r+1;case OCTAGONAL->Math.abs(x)+Math.abs(z)<=r+Math.max(1,r/2);case D_SHAPED->z<=0||x*x+z*z<=r*r+1;};}
    private static int towerRise(Crown crown,int dx,int dz,int r){int edge=r-Math.max(Math.abs(dx),Math.abs(dz)),dist=Math.abs(dx)+Math.abs(dz);return switch(crown){case CONICAL->edge*2;case BASTION->edge==0?2:1;case PETAL->edge*2+(dist%2==0?1:0);case HELMET->edge+1;case DOMED->(int)Math.round(Math.sqrt(Math.max(0,r*r-dx*dx-dz*dz)));case BATTERED->edge/2+(edge==0?1:0);case NEEDLE->edge*3;case HORNED->edge*2+(edge==0&&dist>=r+r/2?3:0);};}
    static Plan design(HoldSpatialPlan.Plan spatial,String culture,Region region,long seed){var c=spatial.composition();var l=c.circulation().layout();int n=l.size(),plane=n*n;Style s=style(culture);int[] owner=c.owner(),highest=new int[plane];var air=spatial.clearance();var support=spatial.support();for(int y=0;y<air.size();y++){BitSet used=(BitSet)air.get(y).clone();used.or(support.get(y));for(int i=used.nextSetBit(0);i>=0;i=used.nextSetBit(i+1))highest[i]=y;}
        int[] roof=new int[plane],roofId=new int[plane];Arrays.fill(roof,-1);List<MassProfile> profiles=new ArrayList<>();for(var m:c.masses()){
            // Same eave plane for wings, max-height union resolves overlaps without duplicate surfaces.
            int eave=m.floors()*spatial.storey()+s.eave;for(int i=0;i<plane;i++)if(owner[i]==m.id())eave=Math.max(eave,highest[i]+1+s.eave);
            List<Box> boxes=new ArrayList<>(m.wings());boxes.add(m.original());int ridge=eave;for(Box b:boxes)for(int z=b.z();z<b.endZ();z++)for(int x=b.x();x<b.endX();x++){int i=z*n+x;if(owner[i]!=m.id())continue;int y=eave+rise(s,b,x,z);if(y>roof[i]){roof[i]=y;roofId[i]=m.id();ridge=Math.max(ridge,y);}}
            for(int i=0;i<plane;i++)if(owner[i]==m.id()&&roof[i]<0){roof[i]=Math.max(highest[i]+1,spatial.storey());roofId[i]=m.id();ridge=Math.max(ridge,roof[i]);}profiles.add(new MassProfile(m.id(),eave,ridge,s.roof,s.pierSpacing,s.windowHeight));}
        List<RoofCell> cells=new ArrayList<>();for(int i=0;i<plane;i++)if(roof[i]>=0)cells.add(new RoofCell(i%n,roof[i],i/n,roofId[i]));List<TowerCell> towers=new ArrayList<>();BitSet claimed=new BitSet(plane);int r=l.tier()==1?2:4;
        for(int k=0;k<l.towers().size();k++){Point p=l.towers().get(k);int base=spatial.storey()+4+s.cornice;for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){int x=p.x()+dx,z=p.z()+dz;if(x>=0&&z>=0&&x<n&&z<n)base=Math.max(base,highest[z*n+x]+1);}for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){int x=p.x()+dx,z=p.z()+dz;if(x<0||z<0||x>=n||z>=n||!towerMask(s.tower,dx,dz,r))continue;int i=z*n+x;if(owner[i]>0||claimed.get(i))continue;claimed.set(i);towers.add(new TowerCell(x,base+towerRise(s.crown,dx,dz,r),z,k));}}
        return new Plan(s,region,palette(region,seed),cells,towers,profiles,portal(s.arch));}
}
