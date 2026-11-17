package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Standalone Java 21 test on the actual immutable authored NBT grids. No Minecraft classes. */
public final class HoldArchitectureAudit {
    private static Object tag(DataInputStream in,int type)throws IOException{
        return switch(type){
            case 1->in.readByte();case 2->in.readShort();case 3->in.readInt();case 4->in.readLong();
            case 5->in.readFloat();case 6->in.readDouble();
            case 7->{int n=in.readInt();yield in.readNBytes(n);}
            case 8->in.readUTF();
            case 9->{int t=in.readUnsignedByte(),n=in.readInt();List<Object> l=new ArrayList<>(n);for(int i=0;i<n;i++)l.add(tag(in,t));yield l;}
            case 10->{Map<String,Object> map=new HashMap<>();int t;while((t=in.readUnsignedByte())!=0)map.put(in.readUTF(),tag(in,t));yield map;}
            case 11->{int n=in.readInt();int[] a=new int[n];for(int i=0;i<n;i++)a[i]=in.readInt();yield a;}
            case 12->{int n=in.readInt();long[] a=new long[n];for(int i=0;i<n;i++)a[i]=in.readLong();yield a;}
            default->throw new IOException("unsupported tag "+type);
        };
    }
    private static int[] vector(Object o){
        if(o instanceof int[] a)return a;
        return ((List<?>)o).stream().mapToInt(x->((Number)x).intValue()).toArray();
    }
    private static int classify(String id){
        String s=id.substring(id.indexOf(':')+1);
        if(Set.of("air","cave_air","void_air","structure_void").contains(s))return 0;
        if(s.equals("andesite")||s.equals("cobblestone"))return 3;
        if(s.endsWith("_bricks")||s.endsWith("_planks")||s.endsWith("_log")||s.endsWith("_wood")||s.endsWith("_stone")
            ||Set.of("polished_andesite","stone","dirt","grass_block").contains(s))return 1;
        return 2;
    }
    private static void require(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    public static void main(String[] args)throws Exception{
        String[] cultures={"rohan","dwarven","elvish","woodland_ranger","desert_sultanate","orcish","undead","demon"};
        String[] names={"outpost","fort","keep","castle"};
        long checks=0;
        for(int tier=1;tier<=4;tier++){
            Map<?,?> root;
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(args[0],
                "bannerclaim_riverstone_tier"+tier+"_"+names[tier-1]+".nbt")))))){
                require(in.readUnsignedByte()==10,"root compound");in.readUTF();root=(Map<?,?>)tag(in,10);
            }
            int[] size=vector(root.get("size")),core=vector(root.get("bannerclaimCore"));
            int w=size[0],oldH=size[1],d=size[2],h=HoldArchitecturePlan.height(tier,oldH);
            byte[] a=new byte[w*d*oldH];
            List<?> palette=(List<?>)root.get("palette");int[] classes=new int[palette.size()];
            for(int i=0;i<classes.length;i++)classes[i]=classify((String)((Map<?,?>)palette.get(i)).get("Name"));
            for(Object row:(List<?>)root.get("blocks")){
                Map<?,?> b=(Map<?,?>)row;int[] p=vector(b.get("pos"));a[(p[1]*d+p[2])*w+p[0]]=(byte)classes[((Number)b.get("state")).intValue()];
            }
            var grid=new HoldArchitecturePlan.Grid(){
                int cell(int x,int y,int z){return y>=oldH?0:a[(y*d+z)*w+x];}
                public boolean clear(int x,int y,int z){return (Math.abs(x-core[0])>2||Math.abs(z-core[2])>2)&&cell(x,y,z)==0;}
                public boolean support(int x,int y,int z){int v=cell(x,y,z);return v==1||v==3;}
                public boolean courtyard(int x,int y,int z){return cell(x,y,z)==3;}
            };
            int min=999,max=0,towers=0,buildings=0,gates=0;
            for(String culture:cultures)for(int seed=0;seed<32;seed++){
                var features=HoldArchitecturePlan.generate(grid,w,h,d,tier,culture,seed);
                require(!features.isEmpty(),"feature starvation L"+tier);min=Math.min(min,features.size());max=Math.max(max,features.size());
                require(features.equals(HoldArchitecturePlan.generate(grid,w,h,d,tier,culture,seed)),"non-deterministic");
                Set<Long> used=new HashSet<>();
                for(var feature:features){
                    if(feature.type().startsWith("tower"))towers++;else if(feature.type().equals("gatehouse"))gates++;else buildings++;
                    for(var b:feature.cells()){
                        require(b.x()>=0&&b.y()>=0&&b.z()>=0&&b.x()<w&&b.y()<h&&b.z()<d,"out of bounds");
                        require(grid.clear(b.x(),b.y(),b.z()),"baseline conflict");
                        require(used.add(((long)b.y()*d+b.z())*w+b.x()),"duplicate cell");checks++;
                    }
                }
            }
            require(towers>0&&buildings>0,"missing feature category");
            System.out.println("L"+tier+": "+min+"-"+max+" features, towers="+towers+", courtyard="+buildings+", gatehouses="+gates);
        }
        System.out.println("Hold architecture audit passed: "+checks+" additive cells across 1024 culture/seed combinations");
    }
}
