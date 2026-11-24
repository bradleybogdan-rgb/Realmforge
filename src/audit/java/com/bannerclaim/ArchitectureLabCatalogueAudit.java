package com.bannerclaim;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** Standalone readback and coverage gate; no Minecraft runtime needed. */
public final class ArchitectureLabCatalogueAudit {
    private static final Set<String> CULTURES=Set.of("ashspire","canopyhewn","cloudstep","crescentvault","crownvault","crownward","crowstep","deephewn","earthpylon","eavecrest","granitecoil","gravevault","hearthring","ironbraced","luminarch","reedbound","ridgehall","stavecrest","sunstep","tideward","vaultspan","veilarch");
    private static final Map<Integer,Set<String>> LAYOUTS=Map.of(
        1,Set.of("axial","offset","radial"),2,Set.of("offset","radial","bailey"),
        3,Set.of("offset","radial","bailey","concentric"),4,Set.of("offset","radial","bailey","concentric"));
    private static final Set<String> PURPOSES=Set.of("ROYAL","MILITARY","TRADE","INDUSTRIAL");
    private static final String HEADER="id,version,culture,tier,purpose,layout,width,height,length,anchor_x,anchor_y,anchor_z,occupied,volume,block_entities,palette,source_sha256,pack_sha256";
    private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        if(args.length<1||args.length>3)throw new IllegalArgumentException("fixtures-dir [prior-catalog.csv] [negative-dir]");
        Path root=Path.of(args[0]);List<String> lines=Files.readAllLines(root.resolve("catalog.csv"));
        require(lines.size()==265 && lines.get(0).equals(HEADER),"Catalogue must contain exactly 264 fixtures with expected schema");
        Map<String,Set<String>> groups=new TreeMap<>();Map<String,String> hashes=new HashMap<>();Set<String> ids=new HashSet<>(),sourceHashes=new HashSet<>(),packHashes=new HashSet<>();Set<String> purposes=new HashSet<>();
        long occupied=0,volume=0,entities=0;
        for(String line:lines.subList(1,lines.size())){
            String[] a=line.split(",",-1);require(a.length==18,"Malformed catalogue row");String id=a[0],culture=a[2],purpose=a[4],family=a[5];int tier=Integer.parseInt(a[3]);
            require(id.matches("[a-z0-9_-]{1,160}")&&ids.add(id),"Invalid or duplicate ID "+id);
            require(CULTURES.contains(culture)&&LAYOUTS.containsKey(tier)&&LAYOUTS.get(tier).contains(family)&&PURPOSES.contains(purpose),"Invalid catalogue slot "+id);
            require(groups.computeIfAbsent(culture+"/"+tier,k->new HashSet<>()).add(family),"Duplicate family slot "+id);purposes.add(purpose);
            require(sourceHashes.add(a[16])&&packHashes.add(a[17]),"Duplicate fixture digest "+id);
            ArchitectureLabPlan p=ArchitectureLabPlan.read(root.resolve(id+".rfhold"));
            int[] expected={p.w,p.h,p.d,p.ax,p.ay,p.az,p.occupied,p.cells.length,p.entities.size(),p.palette.size()};
            for(int i=0;i<expected.length;i++)require(expected[i]==Integer.parseInt(a[6+i]),"Manifest mismatch "+id+" col "+(6+i));
            require(p.sourceSha.equals(a[16])&&p.packSha.equals(a[17]),"Hash mismatch "+id);hashes.put(id,p.packSha);
            for(int i=0;i<p.cells.length;i++){int x=p.x(i)+p.ax,y=p.y(i)+p.ay,z=p.z(i)+p.az;require(x>=0&&x<p.w&&y>=0&&y<p.h&&z>=0&&z<p.d&&(y*p.d+z)*p.w+x==i,"Coordinate inversion failed "+id);}
            occupied+=p.occupied;volume+=p.cells.length;entities+=p.entities.size();System.out.printf("PASS,%s,%d,%d,%d%n",id,p.occupied,p.cells.length,p.entities.size());
        }
        require(groups.size()==88&&groups.values().stream().allMatch(s->s.size()==3),"Incomplete culture/tier family coverage");
        require(purposes.equals(PURPOSES),"Missing strategic purpose");
        try(var paths=Files.list(root)){Set<String> actual=paths.filter(p->p.getFileName().toString().endsWith(".rfhold")).map(p->p.getFileName().toString().replaceFirst("\\.rfhold$","")).collect(Collectors.toSet());require(actual.equals(ids),"Unexpected/missing fixture files");}
        int preserved=0,negative=0;
        if(args.length>=2){List<String> old=Files.readAllLines(Path.of(args[1]));require(old.getFirst().equals(HEADER),"Prior header");for(String line:old.subList(1,old.size())){String[] a=line.split(",",-1);require(a.length==18&&a[17].equals(hashes.get(a[0])),"Prior pack changed/missing "+a[0]);preserved++;}require(preserved==30,"Expected 30 original fixtures");}
        if(args.length>=3){try(var paths=Files.list(Path.of(args[2]))){for(Path p:paths.filter(f->f.toString().endsWith(".rfhold")).sorted().toList()){try{ArchitectureLabPlan.read(p);throw new AssertionError("Malformed pack accepted "+p);}catch(IOException expected){negative++;System.out.printf("REJECT,%s,%s%n",p.getFileName(),expected.getMessage());}}}require(negative==11,"Expected 11 malformed fixtures");}
        System.out.printf("TOTAL,%d,%d,%d,%d,%d,%d,%d%n",ids.size(),groups.size(),occupied,volume,entities,preserved,negative);
    }
}
