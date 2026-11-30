package com.bannerclaim;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Bounded, Minecraft-independent reader for the RFH1 fixture format. */
final class ArchitectureLabPlan {
    static final int MAX_VOLUME=4_000_000, MAX_FILE=16_000_000;
    final int w,h,d,ax,ay,az,occupied,claim;
    final String sourceSha, packSha;
    final List<String> palette;
    final char[] cells;
    final Map<Integer,String> entities;
    private ArchitectureLabPlan(int w,int h,int d,int ax,int ay,int az,int occupied,int claim,
            String sourceSha,String packSha,List<String> palette,char[] cells,Map<Integer,String> entities) {
        this.w=w;this.h=h;this.d=d;this.ax=ax;this.ay=ay;this.az=az;this.occupied=occupied;this.claim=claim;
        this.sourceSha=sourceSha;this.packSha=packSha;this.palette=List.copyOf(palette);this.cells=cells;
        this.entities=Map.copyOf(entities);
    }
    static ArchitectureLabPlan read(Path path) throws Exception {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX_FILE) throw new IOException("Missing/oversized fixture");
        try(InputStream f=Files.newInputStream(path)){return read(f);}
    }
    static ArchitectureLabPlan read(InputStream sourceStream) throws Exception {
        byte[] packed=sourceStream.readNBytes(MAX_FILE+1);
        if(packed.length>MAX_FILE)throw new IOException("Oversized fixture");
        String packSha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(packed));
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new ByteArrayInputStream(packed))))){
            if(in.readInt()!=0x52464831||in.readInt()!=1)throw new IOException("Unsupported fixture format");
            int w=in.readInt(),h=in.readInt(),d=in.readInt(),ax=in.readInt(),ay=in.readInt(),az=in.readInt();
            long vol=(long)w*h*d;
            if(w<1||h<1||d<1||w>512||h>512||d>512||vol>MAX_VOLUME||ax<0||ax>=w||ay<0||ay>=h||az<0||az>=d)throw new IOException("Invalid dimensions/anchor");
            int count=in.readInt(),n=in.readInt(),claim=in.readInt();
            if(count<1||count>vol||n<2||n>512||claim<0||claim>=vol)throw new IOException("Invalid counts/claim");
            String source=in.readUTF();
            if(!source.matches("[0-9a-f]{64}"))throw new IOException("Invalid source digest");
            List<String> pal=new ArrayList<>();Set<String> unique=new HashSet<>();
            for(int i=0;i<n;i++){
                String s=in.readUTF();
                if(s.length()>256||!s.matches("(minecraft|bf_blockpack):[a-z0-9_/]+(\\[[a-z0-9_=,]+\\])?")||!unique.add(s)||((i==0)!=s.equals("minecraft:air")))throw new IOException("Invalid palette");
                pal.add(s);
            }
            char[] cells=new char[(int)vol];int actual=0;
            for(int i=0;i<cells.length;i++){int code=in.readUnsignedShort();if(code>=n)throw new IOException("Palette index");cells[i]=(char)code;if(code!=0)actual++;}
            if(count!=actual||cells[claim]==0)throw new IOException("Occupancy mismatch");
            int e=in.readInt();if(e<1||e>4096||e>actual)throw new IOException("Entity count");
            Map<Integer,String> entities=new HashMap<>();
            for(int i=0;i<e;i++){
                int q=in.readInt();String id=in.readUTF();
                if(q<0||q>=cells.length||cells[q]==0||!Set.of("minecraft:banner","minecraft:bed","minecraft:barrel","minecraft:furnace","minecraft:blast_furnace","minecraft:smoker","minecraft:chest").contains(id)||entities.putIfAbsent(q,id)!=null)throw new IOException("Invalid entity entry");
            }
            if(!"minecraft:banner".equals(entities.get(claim))||in.read()!=-1)throw new IOException("Claim/trailing data");
            return new ArchitectureLabPlan(w,h,d,ax,ay,az,count,claim,source,packSha,pal,cells,entities);
        }
    }
    int x(int i){return i%w-ax;}
    int y(int i){return i/(w*d)-ay;}
    int z(int i){return i/w%d-az;}
}
