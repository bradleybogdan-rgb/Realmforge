package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Actual bundled NBT geometry; abstract state predicates, not a Minecraft navigation test. */
public final class HoldClearanceAudit {
    private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static final class Model implements HoldClearancePlan.Grid{
        final int w,h,d;final String[] cells;
        Model(int w,int h,int d,String[] cells){this.w=w;this.h=h;this.d=d;this.cells=cells;}
        int at(int x,int y,int z){require(x>=0&&x<w&&y>=0&&y<h&&z>=0&&z<d,"bounds");return (y*d+z)*w+x;}
        String get(int x,int y,int z){return cells[at(x,y,z)];}
        public int w(){return w;}public int h(){return h;}public int d(){return d;}
        public boolean empty(int x,int y,int z){String b=get(x,y,z);return b==null||Set.of("air","cave_air","void_air","structure_void").contains(b);}
        public boolean door(int x,int y,int z){String b=get(x,y,z);return b!=null&&b.endsWith("_door");}
        public boolean walkThrough(int x,int y,int z){
            if(empty(x,y,z)||door(x,y,z))return true;
            String b=get(x,y,z);return b.endsWith("_fence_gate")||b.endsWith("_carpet")||b.endsWith("banner")||b.endsWith("_pressure_plate");
        }
        public boolean floor(int x,int y,int z){return !walkThrough(x,y,z);}
        public void clear(int x,int y,int z){cells[at(x,y,z)]=null;}
        public void put(int x,int y,int z,HoldClearancePlan.Kind k){cells[at(x,y,z)]=k==HoldClearancePlan.Kind.AIR?null:k.name();}
        public void move(int x0,int x1,int z0,int z1,int firstY,int dx,int dz){
            String[] copy=new String[(x1-x0+1)*(z1-z0+1)*(h-firstY)];int i=0;
            for(int y=firstY;y<h;y++)for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){copy[i++]=get(x,y,z);clear(x,y,z);}
            i=0;for(int y=firstY;y<h;y++)for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
                String s=copy[i++];if(s==null||s.endsWith("air")||s.equals("structure_void"))continue;
                require(empty(x+dx,y,z+dz),"module collision");cells[at(x+dx,y,z+dz)]=s;
            }
        }
        public void moveOutpostTower(){
            String[] tower=new String[121*(h-1)];int i=0;
            for(int y=1;y<h;y++)for(int z=3;z<=13;z++)for(int x=15;x<=25;x++){
                if(z==3&&y<=10){tower[i++]=null;continue;}
                tower[i++]=get(x,y,z);clear(x,y,z);
            }
            for(int y=1;y<h;y++)for(int z=5;z<=25;z++)for(int x=4;x<=36;x++)if(x<=14||x>=26)clear(x,y,z);
            i=0;for(int y=1;y<h;y++)for(int z=3;z<=13;z++)for(int x=15;x<=25;x++){
                String s=tower[i++];if(s==null||s.endsWith("air")||s.equals("structure_void"))continue;
                require(empty(x,y,z+4),"tower collision");cells[at(x,y,z+4)]=s;
            }
        }
    }
    public static void main(String[] args)throws Exception{
        String[] names={"outpost","fort","keep","castle"};
        int samples=0;
        for(int tier=1;tier<=4;tier++){
            Map<?,?> root;
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(args[0],
                "bannerclaim_riverstone_tier"+tier+"_"+names[tier-1]+".nbt")))))){
                require(in.readUnsignedByte()==10,"root");in.readUTF();root=(Map<?,?>)HoldArchitectureAudit.tag(in,10);
            }
            int[] size=HoldArchitectureAudit.vector(root.get("size"));
            int w=size[0],h=size[1],d=size[2];String[] base=new String[w*d*h];
            List<?> palette=(List<?>)root.get("palette");String[] ids=new String[palette.size()];
            for(int i=0;i<ids.length;i++)ids[i]=((String)((Map<?,?>)palette.get(i)).get("Name")).replace("minecraft:","");
            for(Object row:(List<?>)root.get("blocks")){
                Map<?,?> b=(Map<?,?>)row;int[] p=HoldArchitectureAudit.vector(b.get("pos"));
                base[(p[1]*d+p[2])*w+p[0]]=ids[((Number)b.get("state")).intValue()];
            }
            for(int seed=0;seed<(tier==1?8:1);seed++){
                Model g=new Model(w,h,d,base.clone());
                HoldClearancePlan.rework(g,tier,seed);
                require(HoldClearancePlan.baselineClear(g,tier),"roof clearance tier "+tier);
                var paths=HoldClearancePlan.paths(g,HoldClearancePlan.ground(tier),w/2,d/2);
                require(paths.ok(),"disconnected ground tier "+tier+" "+paths);
                System.out.println("L"+tier+" seed "+seed+": "+paths);samples++;
            }
        }
        int[] proj=new int[121];proj[5*11+5]=1;proj[5*11+10]=2;
        require(!HoldClearancePlan.featureClear(List.of(new HoldArchitecturePlan.Cell(3,5,5,HoldArchitecturePlan.Kind.ROOF)),proj,11,11,false),"detached roof gap reject");
        require(HoldClearancePlan.featureClear(List.of(new HoldArchitecturePlan.Cell(1,5,5,HoldArchitecturePlan.Kind.ROOF)),proj,11,11,false),"detached roof gap accept");
        require(!HoldClearancePlan.featureClear(List.of(new HoldArchitecturePlan.Cell(8,5,5,HoldArchitecturePlan.Kind.ROOF)),proj,11,11,true),"crown cannot bridge two structures");
        System.out.println("Hold clearance audit passed: "+samples+" authored layouts and roof projection rules");
    }
}
