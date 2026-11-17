package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static com.bannerclaim.HoldPhysicalPlan.*;
import static com.bannerclaim.HoldSpatialPlan.*;
import static com.bannerclaim.HoldLayoutPlan.*;

/** Executable block export and geometry checks; no Minecraft dependency. */
public final class HoldPhysicalAudit {
    static long checks,solid,nav,head;static int plans,flights,gates,seals,stairs,parapets,towerRoofs,gateRoofs,piers,stringers;static long centers;
    static void require(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
    static boolean stair(byte b){return b>=NORTH&&b<=WEST;}
    static BitSet closure(HoldPhysicalPlan.Mesh m,int gateId){int n=m.width();BitSet shut=new BitSet(n*n);var gs=m.spatial().composition().circulation().layout().gates();
        for(int k=0;k<gs.size();k++){var g=gs.get(k);if(gateId>=0&&gateId!=k)continue;Point a=g.threshold();boolean alongX=g.approach().x()!=a.x();
            for(int z=a.z()-2;z<=a.z()+2;z++)for(int x=a.x()-2;x<=a.x()+2;x++)if(x>=0&&z>=0&&x<n&&z<n&&(alongX?Math.abs(x-a.x())<=1:Math.abs(z-a.z())<=1))shut.set(z*n+x);
        }return shut;}
    static BitSet flood(HoldPhysicalPlan.Mesh m,BitSet shut,int root){int n=m.width(),plane=n*n;BitSet seen=new BitSet(plane);int[] q=new int[plane];int h=0,t=0;
        if(shut.get(root)||m.blocks()[plane+root]!=AIR||m.blocks()[2*plane+root]!=AIR)return seen;seen.set(root);q[t++]=root;
        while(h<t){int i=q[h++],x=i%n,z=i/n;for(var d:DIR){int xx=x+d[0],zz=z+d[1];if(xx<0||zz<0||xx>=n||zz>=n)continue;int j=zz*n+xx;if(!seen.get(j)&&!shut.get(j)&&m.blocks()[plane+j]==AIR&&m.blocks()[2*plane+j]==AIR){seen.set(j);q[t++]=j;}}}return seen;}
    static void audit(HoldPhysicalPlan.Mesh m){var s=m.spatial();var l=s.composition().circulation().layout();int n=m.width(),p=n*n;var supports=s.support();var air=s.clearance();
        require(m.blocks().length==p*m.height(),"volume");for(int y=0;y<supports.size();y++){
            for(int i=supports.get(y).nextSetBit(0);i>=0;i=supports.get(y).nextSetBit(i+1)){require(m.blocks()[y*p+i]!=AIR,"missing physical support");nav++;}
            for(int i=air.get(y).nextSetBit(0);i>=0;i=air.get(y).nextSetBit(i+1)){require(m.blocks()[y*p+i]==AIR||m.pierEdits().get(y*p+i),"blocked physical headroom");head++;}}
        for(var f:s.flights()){flights++;byte k=f.dx()==1?EAST:f.dx()==-1?WEST:f.dz()==1?SOUTH:NORTH;for(int j=1;j<f.steps().size();j++){var a=f.steps().get(j);var b=f.steps().get(j-1);if(a.y()==b.y())continue;for(int q=-1;q<=1;q++)require(m.get(a.x()-f.dz()*q,a.y(),a.z()+f.dx()*q)==k,"stair state/facing");}}
        var court=l.courtyard().center();int start=court.z()*n+court.x();var closed=flood(m,closure(m,-1),start);
        require(closed.get(start),"court blocked");for(int y=0;y<n;y++)require(!closed.get(y*n)&&!closed.get(y*n+n-1)&&!closed.get(y)&&!closed.get((n-1)*n+y),"outside bypass L"+l.tier()+" "+l.family());seals++;
        for(int k=0;k<l.gates().size();k++){var g=l.gates().get(k);var a=g.threshold();int dx=Integer.signum(g.approach().x()-a.x()),dz=Integer.signum(g.approach().z()-a.z());for(int j=-2;j<=2;j++)for(int t=-1;t<=1;t++){int xx=a.x()+dx*t-dz*j,zz=a.z()+dz*t+dx*j;for(int y=1;y<=3;y++)require(m.get(xx,y,zz)==AIR,"gate headroom");require(m.get(xx,s.storey(),zz)!=AIR,"gate deck");}gates++;
            if(g.inner()){var seen=flood(m,closure(m,k),g.approach().z()*n+g.approach().x());require(!seen.get(g.otherSide().z()*n+g.otherSide().x()),"physical ward bypass");seals++;}}
        var grounded=HoldPhysicalPlan.grounded(m);for(int k=0;k<m.blocks().length;k++){byte b=m.blocks()[k];if(b!=AIR){solid++;require(b>=FOUNDATION&&b<=MAX_BLOCK,"block token");require(grounded.get(k),"unattached solid block");}}int reached=HoldPhysicalPlan.routes(m);require(reached>=0,"physical route graph lost anchor");centers+=reached;piers+=m.piers();stringers+=m.stringers();plans++;towerRoofs+=m.roofedTowers();gateRoofs+=m.roofedGates();stairs+=m.stairBlocks();parapets+=m.battlementBlocks();
    }
    static void header(DataOutputStream out,int type,String name)throws IOException{out.writeByte(type);out.writeUTF(name);}
    static void number(DataOutputStream out,String name,int v)throws IOException{header(out,3,name);out.writeInt(v);}
    static void shortTag(DataOutputStream out,String name,int v)throws IOException{header(out,2,name);out.writeShort(v);}
    static void schematic(HoldPhysicalPlan.Mesh m,Path path)throws IOException{
        // Sponge schematic v2, Minecraft 1.21.1 (DataVersion 3955). Every
        // coordinate in the rectangular volume is explicit; paste with -a on a flat test site.
        Files.createDirectories(path.toAbsolutePath().getParent());
        Map<String,Integer> palette=new LinkedHashMap<>();byte max=GLASS;for(byte k:m.blocks())if(k>max)max=k;byte[] remap=new byte[max+1];for(byte k=0;k<=max;k++)remap[k]=palette.computeIfAbsent(m.state(k),s->palette.size()).byteValue();
        byte[] data=new byte[m.blocks().length];for(int i=0;i<data.length;i++)data[i]=remap[m.blocks()[i]];
        try(var out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(path))))){header(out,10,"Schematic");number(out,"Version",2);number(out,"DataVersion",3955);shortTag(out,"Width",m.width());shortTag(out,"Height",m.height());shortTag(out,"Length",m.width());header(out,11,"Offset");out.writeInt(3);out.writeInt(-m.width()/2);out.writeInt(0);out.writeInt(-m.width()/2);number(out,"PaletteMax",palette.size());header(out,10,"Palette");for(var e:palette.entrySet())number(out,e.getKey(),e.getValue());out.writeByte(0);header(out,7,"BlockData");out.writeInt(data.length);out.write(data);List<Integer> entities=new ArrayList<>();for(int i=0;i<m.blocks().length;i++)if(blockEntity(m.blocks()[i])!=null)entities.add(i);
            header(out,9,"BlockEntities");out.writeByte(10);out.writeInt(entities.size());int n=m.width();for(int i:entities){header(out,8,"Id");out.writeUTF(blockEntity(m.blocks()[i]));header(out,11,"Pos");out.writeInt(3);out.writeInt(i%n);out.writeInt(i/(n*n));out.writeInt(i/n%n);if(m.blocks()[i]<BED_FIRST||m.blocks()[i]>BED_LAST){header(out,9,"Items");out.writeByte(10);out.writeInt(0);}out.writeByte(0);}header(out,9,"Entities");out.writeByte(10);out.writeInt(0);out.writeByte(0);}
    }
    static String blockEntity(byte k){if(k>=BED_FIRST&&k<=BED_LAST)return "minecraft:bed";return switch(k){case BARREL->"minecraft:barrel";case FURNACE->"minecraft:furnace";case BLAST->"minecraft:blast_furnace";case SMOKER->"minecraft:smoker";default->null;};}
    static void raw(HoldPhysicalPlan.Mesh m,Path path)throws IOException{Files.write(path,m.blocks());}
    public static void main(String[] args)throws Exception{
        if(args.length==7){
            Path dir=Path.of(args[0]);String culture=args[1];int tier=Integer.parseInt(args[2]);long seed=Long.parseLong(args[3]);
            var type=HoldCompositionV2.Type.valueOf(args[4].toUpperCase(Locale.ROOT));var purpose=HoldCompositionV2.Purpose.valueOf(args[5].toUpperCase(Locale.ROOT));var region=HoldCulturalArchitecture.Region.valueOf(args[6].toUpperCase(Locale.ROOT));
            // Reject invalid physical arrangements and retry with a deterministic
            // new seed; never switch type, culture or shrink a required path.
            RuntimeException last=null;for(int i=0;i<12;i++){
                HoldPhysicalPlan.Mesh mesh;
                try{var sp=HoldSpatialPlan.generate(culture,tier,seed+i*0x9e3779b97f4a7c15L,type,purpose,HoldCompositionV2.Climate.TEMPERATE);mesh=HoldPhysicalPlan.build(sp,region,seed);}
                catch(IllegalStateException bad){last=bad;continue;}
                // Audit before exporting. A failed assertion must not leave a schematic.
                audit(mesh);String file="L"+tier+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+Long.toUnsignedString(seed,16)+".schem";schematic(mesh,dir.resolve(file));System.out.println("Exported "+dir.resolve(file)+"; effective layout seed="+mesh.spatial().composition().circulation().layout().seed());return;
            }throw new IllegalStateException("No physical preview found",last);
        }
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};
        for(int tier=1;tier<=4;tier++)for(var type:HoldCompositionV2.types(tier))for(int seed=0;seed<2;seed++){
            String culture=cultures[(tier+type.ordinal()+seed*4)%8];var climate=HoldCompositionV2.Climate.values()[(tier+seed)%5];var region=HoldCulturalArchitecture.Region.values()[(tier+seed*3)%8];
            var s=HoldSpatialPlan.generate(culture,tier,31+seed*101,type,HoldCompositionV2.Purpose.values()[(seed+tier)%7],climate);var m=HoldPhysicalPlan.build(s,region,s.composition().circulation().layout().seed());audit(m);
            if(args.length>0&&seed==0&&(type==HoldCompositionV2.Type.DETACHED||type==HoldCompositionV2.Type.HYBRID)){Path dir=Path.of(args[0]);String base="L"+tier+"-"+culture+"-"+type.name().toLowerCase(Locale.ROOT)+"-"+s.composition().circulation().layout().family().name().toLowerCase(Locale.ROOT);schematic(m,dir.resolve(base+".schem"));raw(m,dir.resolve(base+"_"+m.width()+"_"+m.height()+".raw"));}
        }
        System.out.printf("PASS %d block meshes, %,d assertions, %,d solid blocks, %,d supported positions, %,d air reservations, %d flights, %d stair blocks, %d gates, %d sealed-boundary checks, %d battlement blocks, %d roofed towers, %d roofed gates, %d structural piers, %d side stringers, %,d retained navigation centers%n",plans,checks,solid,nav,head,flights,stairs,gates,seals,parapets,towerRoofs,gateRoofs,piers,stringers,centers);
    }
}
