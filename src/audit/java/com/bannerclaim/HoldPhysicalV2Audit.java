package com.bannerclaim;
import java.nio.file.*;
import java.util.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
/** V7C.2: opt-in taller storeys and enclosed mass shell exports. */
public final class HoldPhysicalV2Audit {
    static long roofCells,shell,roof,windows;static int retries;
    static int height(int tier){if(tier<1||tier>4)throw new IllegalArgumentException("Tier 1–4");return 2*tier+2;}
    static Mesh generate(String culture,int tier,long seed,HoldCompositionV2.Type type,HoldCompositionV2.Purpose purpose,HoldCulturalArchitecture.Region region){
        IllegalStateException last=null;
        for(int i=0;i<16;i++)try{
            var spatial=HoldSpatialPlan.generate(culture,tier,seed+i*0x9e3779b97f4a7c15L,type,purpose,HoldCompositionV2.Climate.TEMPERATE,height(tier));
            var m=HoldPhysicalPlan.buildEnclosed(spatial,region,seed);
            retries+=i;return m;
        }catch(IllegalStateException e){last=e;}
        throw new IllegalStateException("No enclosed mesh for "+culture+" L"+tier+" "+type,last);
    }
    static void audit(Mesh m){HoldPhysicalAudit.audit(m);var sp=m.spatial();var l=sp.composition().circulation().layout();int rise=height(l.tier());
        HoldPhysicalAudit.require(sp.storey()==rise,"tier rise");
        for(var f:sp.flights())if(f.defensive())HoldPhysicalAudit.require(f.steps().getFirst().y()==0&&f.steps().getLast().y()==rise,"wall stair matches deck");
        for(var a:sp.anchors())if(a.role()==HoldSpatialPlan.Role.WALL||a.role()==HoldSpatialPlan.Role.TOWER)HoldPhysicalAudit.require(a.cell().y()==rise,"elevated defense anchor");
        for(var c:m.culture().roofs()){
            HoldPhysicalAudit.require(m.get(c.x(),c.y(),c.z())==ROOF,"mass roof top cell missing");roofCells++;
        }
        HoldPhysicalAudit.require(m.shellBlocks()>0&&m.roofBlocks()>0,"missing building envelope");shell+=m.shellBlocks();roof+=m.roofBlocks();windows+=m.windowBlocks();
    }
    static void export(Mesh m,Path dir,String name)throws Exception{HoldPhysicalAudit.schematic(m,dir.resolve(name+".schem"));HoldPhysicalAudit.raw(m,dir.resolve(name+"_"+m.width()+"_"+m.height()+".raw"));}
    public static void main(String[] args)throws Exception{
        if(args.length==7){String culture=args[1];int tier=Integer.parseInt(args[2]);long seed=Long.parseLong(args[3]);var type=HoldCompositionV2.Type.valueOf(args[4].toUpperCase(Locale.ROOT));var m=generate(culture,tier,seed,type,HoldCompositionV2.Purpose.valueOf(args[5].toUpperCase(Locale.ROOT)),HoldCulturalArchitecture.Region.valueOf(args[6].toUpperCase(Locale.ROOT)));audit(m);export(m,Path.of(args[0]),"L"+tier+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+Long.toUnsignedString(seed,16));return;}
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};
        for(int t=1;t<=4;t++)for(var type:HoldCompositionV2.types(t))for(int seed=0;seed<2;seed++){
            String culture=cultures[(t+type.ordinal()+seed*4)%8];var region=HoldCulturalArchitecture.Region.values()[(t+seed*3)%8];var m=generate(culture,t,31+seed*101,type,HoldCompositionV2.Purpose.values()[(seed+t)%7],region);audit(m);
            System.out.println("L"+t+" "+culture+" "+type+" deck="+m.spatial().storey()+" shell="+m.shellBlocks()+" roof="+m.roofBlocks());
            if(args.length>0&&seed==0)export(m,Path.of(args[0]),"L"+t+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+m.spatial().composition().circulation().layout().family().name().toLowerCase(Locale.ROOT));
        }
        System.out.printf("PASS %d meshes, %,d checks, %,d solids, %,d navigation centers, %d flights, %d stairs, %d gates, %d seals, %,d shell cells, %,d roof blocks, %,d roof targets, %,d window blocks, %d mesh retries%n",HoldPhysicalAudit.plans,HoldPhysicalAudit.checks,HoldPhysicalAudit.solid,HoldPhysicalAudit.centers,HoldPhysicalAudit.flights,HoldPhysicalAudit.stairs,HoldPhysicalAudit.gates,HoldPhysicalAudit.seals,shell,roof,roofCells,windows,retries);
    }
}
