package com.bannerclaim;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Authoritative V8.0a cultural fixture index. Runtime assets are packaged verbatim. */
final class HoldingCatalogue {
    static final String DIRECTORY="/data/bannerclaim/hold_catalogue/";
    record Fixture(String id,String culture,int tier,String purpose,String layout,int width,int height,int depth,String digest) {}
    private static final Map<String,Fixture> BY_ID=new LinkedHashMap<>();
    private static final Map<String,List<Fixture>> GROUPS=new TreeMap<>();
    private static final Set<String> CULTURE_SET=new TreeSet<>();
    static {
        try(InputStream stream=HoldingCatalogue.class.getResourceAsStream(DIRECTORY+"catalog.csv")) {
            if(stream==null)throw new IOException("Bundled holding catalogue is missing");
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
                String header=reader.readLine();
                if(!"id,version,culture,tier,purpose,layout,width,height,length,anchor_x,anchor_y,anchor_z,occupied,volume,block_entities,palette,source_sha256,pack_sha256".equals(header))throw new IOException("Invalid catalogue header");
                String line;
                while((line=reader.readLine())!=null){
                    if(line.isBlank())continue;
                    String[] f=line.split(",",-1);
                    if(f.length!=18||!f[0].matches("[a-z0-9_-]{1,160}")||!f[2].matches("[a-z0-9_]+")||!f[17].matches("[0-9a-f]{64}"))throw new IOException("Invalid catalogue row");
                    Fixture v=new Fixture(f[0],f[2],Integer.parseInt(f[3]),f[4],f[5],Integer.parseInt(f[6]),Integer.parseInt(f[7]),Integer.parseInt(f[8]),f[17]);
                    if(v.tier()<1||v.tier()>4||!HoldingFootprintPolicy.fitsWithMargin(HoldingFootprintPolicy.structureWidth(v.tier()),v.width(),v.depth())||BY_ID.putIfAbsent(v.id(),v)!=null)throw new IOException("Invalid or duplicate fixture "+v.id());
                    CULTURE_SET.add(v.culture());GROUPS.computeIfAbsent(v.culture()+":"+v.tier(),k->new ArrayList<>()).add(v);
                }
            }
            if(BY_ID.size()!=264||CULTURE_SET.size()!=22||GROUPS.size()!=88||GROUPS.values().stream().anyMatch(v->v.size()!=3))throw new IOException("Incomplete V8.0a catalogue");
            for(List<Fixture> group:GROUPS.values())group.sort(Comparator.comparing(Fixture::id));
        }catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    static String[] cultures(){return CULTURE_SET.toArray(String[]::new);}
    static boolean isCulture(String id){return CULTURE_SET.contains(id);}
    static Fixture get(String id){return BY_ID.get(id);}
    static Collection<Fixture> fixtures(){return Collections.unmodifiableCollection(BY_ID.values());}
    static String choose(String culture,int tier,String stableKey,String previous){
        var choices=GROUPS.get(culture+":"+tier);
        if(choices==null||choices.isEmpty())return "";
        Fixture old=BY_ID.get(previous);
        if(old!=null&&old.culture().equals(culture)&&old.tier()==tier)return old.id();
        if(old!=null&&old.culture().equals(culture)){
            // Prefer the same layout family when available; the original pack stays unchanged.
            for(Fixture v:choices)if(v.layout().equals(old.layout()))return v.id();
        }
        return choices.get(Math.floorMod(stableKey.hashCode(),choices.size())).id();
    }
    static ArchitectureLabPlan read(Fixture f)throws Exception{
        try(InputStream in=HoldingCatalogue.class.getResourceAsStream(DIRECTORY+f.id()+".rfhold")){
            if(in==null)throw new IOException("Missing holding fixture "+f.id());
            ArchitectureLabPlan p=ArchitectureLabPlan.read(in);
            if(!p.packSha.equals(f.digest())||p.w!=f.width()||p.h!=f.height()||p.d!=f.depth())throw new IOException("Fixture digest or dimensions mismatch "+f.id());
            return p;
        }
    }
}