package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Real authored NBT, abstract occupancy: verifies planner without Minecraft runtime. */
public final class HoldCompositionAudit {
    private static void require(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    public static void main(String[] args)throws Exception{
        String[] cultures={"rohan","woodland_ranger","dwarven","elvish","orcish","undead","demon","desert_sultanate"};
        String[] names={"outpost","fort","keep","castle"};
        int samples=0;
        for(int tier=1;tier<=4;tier++){
            Map<?,?> root;
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(args[0],
                "bannerclaim_riverstone_tier"+tier+"_"+names[tier-1]+".nbt")))))){
                require(in.readUnsignedByte()==10,"root compound");in.readUTF();root=(Map<?,?>)HoldArchitectureAudit.tag(in,10);
            }
            int[] size=HoldArchitectureAudit.vector(root.get("size")),core=HoldArchitectureAudit.vector(root.get("bannerclaimCore"));
            int w=size[0],h=size[1],d=size[2],cx=core[0],cz=core[2];
            byte[] base=new byte[w*d*h];
            List<?> palette=(List<?>)root.get("palette");int[] classes=new int[palette.size()];
            for(int i=0;i<classes.length;i++)classes[i]=HoldArchitectureAudit.classify((String)((Map<?,?>)palette.get(i)).get("Name"));
            for(Object row:(List<?>)root.get("blocks")){
                Map<?,?> b=(Map<?,?>)row;int[] p=HoldArchitectureAudit.vector(b.get("pos"));base[(p[1]*d+p[2])*w+p[0]]=(byte)classes[((Number)b.get("state")).intValue()];
            }
            int[] sum=new int[3],min={99,99,99},max={0,0,0};Set<Integer> hashes=new HashSet<>();
            for(String culture:cultures)for(int seed=0;seed<8;seed++){
                byte[] a=base.clone();
                var grid=new HoldCompositionPlan.Grid(){
                    int at(int x,int y,int z){require(x>=0&&x<w&&y>=0&&y<h&&z>=0&&z<d,"bounds");return (y*d+z)*w+x;}
                    public boolean clear(int x,int y,int z){return a[at(x,y,z)]==0;}
                    public boolean solid(int x,int y,int z){byte b=a[at(x,y,z)];return b==1||b==3;}
                    public boolean masonry(int x,int y,int z){return a[at(x,y,z)]==1;}
                    public boolean reserved(int x,int z){return Math.abs(x-cx)<=2&&Math.abs(z-cz)<=2;}
                    public void move(HoldCompositionPlan.Move m,int g,int hh){
                        int width=m.x1()-m.x0()+1,depth=m.z1()-m.z0()+1;
                        byte[] save=new byte[width*depth*(hh-g-1)];int i=0;
                        for(int y=g+1;y<hh;y++)for(int z=m.z0();z<=m.z1();z++)for(int x=m.x0();x<=m.x1();x++){
                            require(!reserved(x,z),"reserved source");save[i++]=a[at(x,y,z)];a[at(x,y,z)]=0;
                        }
                        i=0;
                        for(int y=g+1;y<hh;y++)for(int z=m.z0();z<=m.z1();z++)for(int x=m.x0();x<=m.x1();x++){
                            byte b=save[i++];if(b==0)continue;int xx=x+m.dx(),zz=z+m.dz();
                            require(!reserved(xx,zz)&&clear(xx,y,zz),"move collision");a[at(xx,y,zz)]=b;
                        }
                    }
                    public void apply(List<HoldCompositionPlan.Edit> edits){
                        Set<Integer> touched=new HashSet<>();
                        for(var e:edits){var p=e.pos();int idx=at(p.x(),p.y(),p.z());
                            require(!reserved(p.x(),p.z())&&touched.add(idx),"reserved or duplicate edit");
                            if(e.kind()==HoldCompositionPlan.Kind.AIR){require(a[idx]==1,"non-masonry cut");a[idx]=0;}
                            else{require(a[idx]==0,"addition collision");a[idx]=1;}
                        }
                    }
                };
                var report=HoldCompositionPlan.generate(grid,w,h,d,tier,culture,seed);
                int[] n={report.moved(),report.wings(),report.towers()};
                for(int i=0;i<3;i++){sum[i]+=n[i];min[i]=Math.min(min[i],n[i]);max[i]=Math.max(max[i],n[i]);}
                require(report.wings()+report.towers()>0,"no attached structure");
                if(tier>1)require(report.moved()>0,"no whole module relocated");
                hashes.add(Arrays.hashCode(a));samples++;
            }
            require(hashes.size()>1,"identical composition seeds");
            System.out.printf("L%d totals=%s min=%s max=%s distinct=%d%n",tier,Arrays.toString(sum),Arrays.toString(min),Arrays.toString(max),hashes.size());
        }
        System.out.println("Hold composition audit passed: "+samples+" culture/tier/seed combinations");
    }
}
