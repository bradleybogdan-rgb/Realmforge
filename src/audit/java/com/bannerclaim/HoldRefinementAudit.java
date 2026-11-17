package com.bannerclaim;
import java.nio.file.*;
import java.util.*;
import static com.bannerclaim.HoldPhysicalPlan.*;
/** V7C.3 executable audit and export. */
public final class HoldRefinementAudit {
    static long divisions,buttresses,piers,cornice,steps;static int retries,varied;
    static HoldArchitecturalRefinement.Result generate(String culture,int tier,long seed,HoldCompositionV2.Type type,HoldCompositionV2.Purpose purpose,HoldCulturalArchitecture.Region region){
        IllegalStateException last=null;for(int i=0;i<16;i++)try{var s=HoldSpatialPlan.generate(culture,tier,seed+i*0x9e3779b97f4a7c15L,type,purpose,HoldCompositionV2.Climate.TEMPERATE,HoldPhysicalV2Audit.height(tier));var m=HoldPhysicalPlan.buildRefined(s,region,seed);var r=HoldArchitecturalRefinement.refine(m);retries+=i;return r;}catch(IllegalStateException e){last=e;}
        throw new IllegalStateException("No refined mesh "+tier+" "+culture+" "+type,last);
    }
    static void audit(HoldArchitecturalRefinement.Result r){Mesh m=r.mesh();HoldPhysicalV2Audit.audit(m);int n=m.width();var p=m.spatial().composition();int[] parents=new int[m.blocks().length];HoldPhysicalAudit.require(routes(m,parents)>=0,"refined anchor connectivity");
        for(var d:r.divisions()){boolean alongX=d.first().x()!=d.second().x();var box=p.masses().get(d.mass()-1).original();int fixed=alongX?d.door().x():d.door().z(),door=alongX?d.door().z():d.door().x(),cross=alongX?box.z():box.x(),end=alongX?box.endZ():box.endX();
            for(int u=cross;u<end;u++)for(int y=1;y<=d.height();y++){boolean open=Math.abs(u-door)<=1&&y<=3;HoldPhysicalAudit.require((m.get(alongX?fixed:u,y,alongX?u:fixed)==AIR)==open,"division portal/wall integrity");}
            for(var a:List.of(d.door(),d.first(),d.second()))HoldPhysicalAudit.require(parents[a.z()*n+a.x()]>=0,"room side inaccessible");
        }
        if(p.circulation().layout().tier()>1){HoldPhysicalAudit.require(r.towerHeights()>1,"identical planned crown peaks");varied++;}
        divisions+=r.divisions().size();buttresses+=r.buttresses();piers+=r.gatePiers();cornice+=r.corniceBlocks();steps+=r.roofSteps();
    }
    static void export(HoldArchitecturalRefinement.Result r,Path out,String name)throws Exception{var m=r.mesh();HoldPhysicalV2Audit.export(m,out,name);StringBuilder s=new StringBuilder("mass,primary,secondary,door_x,door_z,side1_x,side1_z,side2_x,side2_z\n");for(var d:r.divisions())s.append(d.mass()).append(',').append(d.primary()).append(',').append(d.secondary()).append(',').append(d.door().x()).append(',').append(d.door().z()).append(',').append(d.first().x()).append(',').append(d.first().z()).append(',').append(d.second().x()).append(',').append(d.second().z()).append('\n');Files.writeString(out.resolve(name+"-rooms.csv"),s.toString());}
    public static void main(String[] args)throws Exception{
        if(args.length==7){String culture=args[1];int tier=Integer.parseInt(args[2]);long seed=Long.parseLong(args[3]);var type=HoldCompositionV2.Type.valueOf(args[4].toUpperCase(Locale.ROOT));var m=generate(culture,tier,seed,type,HoldCompositionV2.Purpose.valueOf(args[5].toUpperCase(Locale.ROOT)),HoldCulturalArchitecture.Region.valueOf(args[6].toUpperCase(Locale.ROOT)));audit(m);export(m,Path.of(args[0]),"L"+tier+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+Long.toUnsignedString(seed,16));return;}
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};
        for(int t=1;t<=4;t++)for(var type:HoldCompositionV2.types(t))for(int seed=0;seed<2;seed++){
            String culture=cultures[(t+type.ordinal()+seed*4)%8];var region=HoldCulturalArchitecture.Region.values()[(t+seed*3)%8];var r=generate(culture,t,31+seed*101,type,HoldCompositionV2.Purpose.values()[(seed+t)%7],region);audit(r);var m=r.mesh();System.out.println("L"+t+" "+culture+" "+type+" rooms="+r.divisions().size()+" buttresses="+r.buttresses()+" gate piers="+r.gatePiers()+" cornice="+r.corniceBlocks()+" crown levels="+r.towerHeights());
            if(args.length>0&&seed==0)export(r,Path.of(args[0]),"L"+t+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+m.spatial().composition().circulation().layout().family().name().toLowerCase(Locale.ROOT));
        }
        HoldPhysicalAudit.require(divisions>0&&buttresses>0&&cornice>0&&varied==26,"refinement coverage");
        System.out.printf("PASS %d meshes, %,d checks, %,d solids, %,d navigation centers, %d flights, %d stairs, %d gates, %d seals, %d divisions, %d buttresses, %d gate piers, %d cornice blocks, %d roof step edges, %d varied tower plans, %d mesh retries%n",HoldPhysicalAudit.plans,HoldPhysicalAudit.checks,HoldPhysicalAudit.solid,HoldPhysicalAudit.centers,HoldPhysicalAudit.flights,HoldPhysicalAudit.stairs,HoldPhysicalAudit.gates,HoldPhysicalAudit.seals,divisions,buttresses,piers,cornice,steps,varied,retries);
    }
}
