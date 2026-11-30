package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Deterministic standalone audit for the bounded RFH1 reader; no Minecraft runtime. */
public final class ArchitectureLabPlanAudit {
    private static int checks;
    private static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    private static void expectReject(byte[] packed,String label){
        try{ArchitectureLabPlan.read(new ByteArrayInputStream(packed));}
        catch(Exception expected){check(true,label);return;}
        throw new AssertionError("Accepted invalid input: "+label);
    }
    private static byte[] pack(int magic,int version,int w,int h,int d,int ax,int ay,int az,
            int count,int n,int claim,String source,String[] palette,int[] cells,
            int[] entityPos,String[] entityIds,boolean trailing)throws Exception{
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        try(GZIPOutputStream gzip=new GZIPOutputStream(raw);DataOutputStream out=new DataOutputStream(gzip)){
            out.writeInt(magic);out.writeInt(version);out.writeInt(w);out.writeInt(h);out.writeInt(d);
            out.writeInt(ax);out.writeInt(ay);out.writeInt(az);out.writeInt(count);out.writeInt(n);out.writeInt(claim);
            out.writeUTF(source);for(String p:palette)out.writeUTF(p);
            for(int cell:cells)out.writeShort(cell);
            out.writeInt(entityPos.length);for(int i=0;i<entityPos.length;i++){out.writeInt(entityPos[i]);out.writeUTF(entityIds[i]);}
            if(trailing)out.writeByte(0x42);
        }
        return raw.toByteArray();
    }
    private static String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static void fuzzValid()throws Exception{
        Random r=new Random(0x5246483141554449L);
        for(int k=0;k<20_000;k++){
            int w=1+r.nextInt(4),h=1+r.nextInt(4),d=1+r.nextInt(4),vol=w*h*d;
            int ax=r.nextInt(w),ay=r.nextInt(h),az=r.nextInt(d),claim=r.nextInt(vol),n=2+r.nextInt(3);
            int[] cells=new int[vol];for(int i=0;i<vol;i++)cells[i]=r.nextInt(n);
            cells[claim]=1;int occupied=0;for(int c:cells)if(c!=0)occupied++;
            String[] pal={"minecraft:air","minecraft:banner","minecraft:stone","minecraft:oak_planks"};
            byte[] bytes=pack(0x52464831,1,w,h,d,ax,ay,az,occupied,n,claim,"a".repeat(64),Arrays.copyOf(pal,n),cells,
                new int[]{claim},new String[]{"minecraft:banner"},false);
            ArchitectureLabPlan p=ArchitectureLabPlan.read(new ByteArrayInputStream(bytes));
            check(p.w==w&&p.h==h&&p.d==d&&p.ax==ax&&p.ay==ay&&p.az==az,"fuzz dimensions/anchor");
            check(p.occupied==occupied&&p.claim==claim&&p.cells.length==vol&&p.cells[claim]==1,"fuzz occupancy/claim");
            check(p.packSha.equals(sha(bytes))&&p.sourceSha.equals("a".repeat(64)),"fuzz hashes");
            for(int i=0;i<vol;i++)check(p.x(i)==i%w-ax&&p.y(i)==i/(w*d)-ay&&p.z(i)==i/w%d-az,"fuzz index mapping");
        }
    }
    private static void boundaries()throws Exception{
        byte[] good=pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false);
        ArchitectureLabPlan p=ArchitectureLabPlan.read(new ByteArrayInputStream(good));
        check(p.w==1&&p.h==1&&p.d==1&&p.cells[0]==1&&p.entities.get(0).equals("minecraft:banner"),"minimal valid pack");
        check(p.packSha.equals(sha(good)),"minimal compressed digest");
        Path temp=Files.createTempFile("rfh1-audit",".rfhold");
        Path link=temp.resolveSibling(temp.getFileName()+"-link");
        try{
            Files.write(temp,good);check(ArchitectureLabPlan.read(temp).packSha.equals(sha(good)),"path reader");
            try{Files.createSymbolicLink(link,temp);expectPathReject(link,"symlink path refusal");}
            catch(UnsupportedOperationException|IOException|SecurityException ignored){check(true,"symlink unavailable");}
        }finally{Files.deleteIfExists(link);Files.deleteIfExists(temp);}
        expectReject(pack(0x52464830,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"bad magic");
        expectReject(pack(0x52464831,2,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"bad version");
        expectReject(pack(0x52464831,1,0,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"zero dimension");
        expectReject(pack(0x52464831,1,512,512,512,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[0],new int[]{0},new String[]{"minecraft:banner"},false),"volume limit");
        expectReject(pack(0x52464831,1,1,1,1,1,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"anchor out of bounds");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,0,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"zero occupancy count");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,2,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"occupancy mismatch");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"bad",new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"source digest format");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{2},new int[]{0},new String[]{"minecraft:banner"},false),"palette index");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{1},new String[]{"minecraft:banner"},false),"entity position");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:torch"},false),"entity whitelist");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0,0},new String[]{"minecraft:banner","minecraft:banner"},false),"duplicate entity position");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:chest"},false),"claim banner required");
        expectReject(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},true),"trailing byte");
        expectReject(new byte[]{1,2,3,4},"invalid gzip");
        expectReject(new byte[ArchitectureLabPlan.MAX_FILE+1],"compressed file size bound");
    }
    private static void expectPathReject(Path path,String label){try{ArchitectureLabPlan.read(path);}catch(Exception expected){check(true,label);return;}throw new AssertionError("Accepted: "+label);}
    public static void main(String[] args)throws Exception{boundaries();fuzzValid();System.out.println("PASS: RFH1 reader — "+checks+" assertions; 20,000 deterministic valid-pack cases plus boundary/negative tests");}
}
