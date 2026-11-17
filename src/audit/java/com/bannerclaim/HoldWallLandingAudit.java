package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Source-NBT regression: both missing landings and all four rotations. */
public final class HoldWallLandingAudit {
    private static int checks;
    private static void require(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static int at(int x,int y,int z,int w,int d){return (y*d+z)*w+x;}
    public static void main(String[] args)throws Exception{
        Map<?,?> root;
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(args[0],
                "bannerclaim_riverstone_tier3_keep.nbt")))))){
            require(in.readUnsignedByte()==10,"root compound");in.readUTF();root=(Map<?,?>)HoldArchitectureAudit.tag(in,10);
        }
        int[] size=HoldArchitectureAudit.vector(root.get("size"));int w=size[0],h=size[1],d=size[2];
        byte[] cells=new byte[w*h*d];
        List<?> palette=(List<?>)root.get("palette");int[] types=new int[palette.size()];
        for(int i=0;i<types.length;i++)types[i]=HoldArchitectureAudit.classify((String)((Map<?,?>)palette.get(i)).get("Name"));
        for(Object row:(List<?>)root.get("blocks")){
            Map<?,?> b=(Map<?,?>)row;int[] p=HoldArchitectureAudit.vector(b.get("pos"));
            cells[at(p[0],p[1],p[2],w,d)]=(byte)types[((Number)b.get("state")).intValue()];
        }
        var joins=HoldWallLandingPlan.cells(w,d);
        require(joins.size()==8,"two four-cell landings");
        require(HoldWallLandingPlan.cells(129,129).isEmpty()&&HoldWallLandingPlan.cells(209,209).isEmpty(),"other tiers unchanged");
        for(var p:joins){
            int gap=at(p.x(),p.y(),p.z(),w,d),wall=at(p.wallX(),p.y(),p.z(),w,d),stair=at(p.stairX(),p.y(),p.z(),w,d);
            require(cells[gap]==0,"gap originally empty");
            require(cells[wall]!=0&&cells[stair]!=0,"walk and stair deck supported");
            require(cells[gap+w*d]==0&&cells[gap+2*w*d]==0,"no clipping above gap");
            for(int r=0;r<4;r++){
                int xx=HoldVariationPlan.x(p.x(),p.z(),w,r),zz=HoldVariationPlan.z(p.x(),p.z(),d,r);
                int wx=HoldVariationPlan.x(p.wallX(),p.z(),w,r),wz=HoldVariationPlan.z(p.wallX(),p.z(),d,r);
                int sx=HoldVariationPlan.x(p.stairX(),p.z(),w,r),sz=HoldVariationPlan.z(p.stairX(),p.z(),d,r);
                require(Math.abs(wx-xx)+Math.abs(wz-zz)==1&&Math.abs(sx-xx)+Math.abs(sz-zz)==1,"rotation preserves connection");
            }
            cells[gap]=cells[wall];
        }
        System.out.println("Hold wall landing audit passed: "+checks+" checks on authored Tier 3 asset");
    }
}
