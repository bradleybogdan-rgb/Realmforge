package com.bannerclaim;

import java.io.*;
import java.security.MessageDigest;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Metadata-only catalogue and synthetic RFH1 reader audit; original pack assets are not bundled here. */
public final class HoldingCatalogueMetadataAudit {
    private static int checks;
    private static void check(boolean ok,String message){
        checks++;
        if(!ok)throw new AssertionError(message);
    }
    private static void expectFailure(byte[] packed,String message){
        try{ArchitectureLabPlan.read(new ByteArrayInputStream(packed));}
        catch(Exception expected){check(true,message);return;}
        throw new AssertionError("Expected rejection: "+message);
    }
    private static byte[] pack(int magic,int version,int w,int h,int d,int ax,int ay,int az,
            int count,int n,int claim,String source,String[] palette,int[] cells,
            int[] entityPos,String[] entityIds,boolean trailing)throws Exception{
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        try(GZIPOutputStream gzip=new GZIPOutputStream(raw);DataOutputStream out=new DataOutputStream(gzip)){
            out.writeInt(magic);out.writeInt(version);out.writeInt(w);out.writeInt(h);out.writeInt(d);
            out.writeInt(ax);out.writeInt(ay);out.writeInt(az);out.writeInt(count);out.writeInt(n);out.writeInt(claim);
            out.writeUTF(source);
            for(String p:palette)out.writeUTF(p);
            for(int cell:cells)out.writeShort(cell);
            out.writeInt(entityPos.length);
            for(int i=0;i<entityPos.length;i++){out.writeInt(entityPos[i]);out.writeUTF(entityIds[i]);}
            if(trailing)out.writeByte(0x42);
        }
        return raw.toByteArray();
    }
    private static byte[] valid()throws Exception{
        return pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},
            new String[]{"minecraft:banner"},false);
    }
    private static String sha(byte[] bytes)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    private static void parserAudit()throws Exception{
        byte[] good=valid();ArchitectureLabPlan p=ArchitectureLabPlan.read(new ByteArrayInputStream(good));
        check(p.w==1&&p.h==1&&p.d==1&&p.ax==0&&p.ay==0&&p.az==0,"valid dimensions/anchor");
        check(p.occupied==1&&p.claim==0&&p.cells.length==1&&p.cells[0]==1,"valid occupied claim cell");
        check(p.palette.equals(List.of("minecraft:air","minecraft:banner")),"valid palette");
        check("minecraft:banner".equals(p.entities.get(0)),"claim entity");
        check(p.packSha.equals(sha(good)),"compressed pack digest");
        Path temp=Files.createTempFile("rfh1-audit",".rfhold");
        try{Files.write(temp,good);ArchitectureLabPlan fromPath=ArchitectureLabPlan.read(temp);
            check(fromPath.packSha.equals(sha(good)),"path reader");
        }finally{Files.deleteIfExists(temp);}

        expectFailure(pack(0x52464830,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"bad magic");
        expectFailure(pack(0x52464831,2,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"bad version");
        expectFailure(pack(0x52464831,1,0,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"invalid dimensions");
        expectFailure(pack(0x52464831,1,512,512,512,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"volume bound");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,1,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"claim bound");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,2,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"occupancy mismatch");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"bad",
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},false),"source digest format");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{2},new int[]{0},new String[]{"minecraft:banner"},false),"palette index");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{1},new String[]{"minecraft:banner"},false),"entity coordinate");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:torch"},false),"entity whitelist");
        expectFailure(pack(0x52464831,1,1,1,1,0,0,0,1,2,0,"a".repeat(64),
            new String[]{"minecraft:air","minecraft:banner"},new int[]{1},new int[]{0},new String[]{"minecraft:banner"},true),"trailing bytes");
        expectFailure(new byte[]{1,2,3,4},"invalid gzip");
        expectFailure(new byte[ArchitectureLabPlan.MAX_FILE+1],"file bound");
    }
    private static int[] catalogueAudit(){
        Collection<HoldingCatalogue.Fixture> fixtures=HoldingCatalogue.fixtures();
        check(fixtures.size()==264,"fixture count");
        check(HoldingCatalogue.cultures().length==22,"culture count");
        check(HoldingCatalogue.isCulture("crownward"),"known culture");
        check(!HoldingCatalogue.isCulture("missing"),"unknown culture");
        check(HoldingCatalogue.get("missing")==null,"unknown fixture");
        Set<String> ids=new HashSet<>();Map<String,Integer> groups=new HashMap<>();int missing=0,verified=0;
        List<String> missingIds=new ArrayList<>();
        for(var f:fixtures){
            check(ids.add(f.id()),"unique id");
            check(HoldingCatalogue.get(f.id())==f,"catalogue get");
            groups.merge(f.culture()+":"+f.tier(),1,Integer::sum);
            boolean present;
            try(InputStream in=HoldingCatalogue.class.getResourceAsStream(HoldingCatalogue.DIRECTORY+f.id()+".rfhold")){
                present=in!=null;
            }catch(Exception e){throw new AssertionError(e);}
            if(!present){missing++;missingIds.add(f.id());}
            else{
                try{
                    ArchitectureLabPlan actual=HoldingCatalogue.read(f);
                    check(actual.packSha.equals(f.digest()),"pack digest "+f.id());
                    check(actual.w==f.width()&&actual.h==f.height()&&actual.d==f.depth(),"pack dimensions "+f.id());
                    check(actual.occupied>0&&actual.claim>=0&&actual.claim<actual.cells.length,"pack occupancy/claim "+f.id());
                    verified++;
                }catch(Exception e){throw new AssertionError("pack readback "+f.id(),e);}
            }
        }
        check(groups.size()==88,"group count");
        check(groups.values().stream().allMatch(v->v==3),"three variants/group");
        check(verified+missing==264,"pack resource accounting");
        if(!missingIds.isEmpty())System.out.println("Missing RFH1 sample: "+String.join(", ",missingIds.subList(0,Math.min(8,missingIds.size()))));
        for(String culture:HoldingCatalogue.cultures())for(int tier=1;tier<=4;tier++){
            Set<String> variations=new HashSet<>();
            for(int n=0;n<100;n++){
                String key="hold-"+n;
                String selected=HoldingCatalogue.choose(culture,tier,key,"");
                check(selected.equals(HoldingCatalogue.choose(culture,tier,key,"")),"deterministic selection");
                var f=HoldingCatalogue.get(selected);
                check(f!=null&&f.culture().equals(culture)&&f.tier()==tier,"selection group");
                variations.add(selected);
                if(tier<4){
                    var next=HoldingCatalogue.get(HoldingCatalogue.choose(culture,tier+1,key,selected));
                    check(next!=null&&next.culture().equals(culture)&&next.tier()==tier+1,"upgrade group");
                }
            }
            check(variations.size()==3,"all three variations reachable");
        }
        return new int[]{verified,missing};
    }
    public static void main(String[] args)throws Exception{
        int[] packCounts=catalogueAudit();parserAudit();
        System.out.println("PASS: "+checks+" assertions; 264 metadata fixtures, 22 cultures, 88 groups; RFH1 readback verified="+packCounts[0]+", missing="+packCounts[1]+"; synthetic parser bounds");
    }
}