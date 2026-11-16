package com.bannerclaim;

import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client configuration, separate from server-enforced unit orders. */
public final class V254TargetsClient {
  private V254TargetsClient(){}
  private static final ArrayList<TargetProfileStore.Profile> CUSTOM=new ArrayList<>();
  private static final HashMap<UUID,Integer> SELECTED=new HashMap<>();
  private static boolean loaded;
  private static int lastIndex;
  private static final String[] MODES={"Hostile","Neutral","Hostile + Neutral"};
  private static File file(){return new File(new File(Minecraft.getInstance().gameDirectory,"config"),"realmforge_target_profiles.properties");}
  public static List<TargetProfileStore.Profile> profiles(){load();return CUSTOM;}
  /** Client-private profiles: only applied unit rules travel to the server. */
  public static void load(){
    if(loaded)return;
    loaded=true;
    try{
      File f=file();
      if(!f.isFile())return;
      Properties properties=new Properties();
      try(InputStream in=new FileInputStream(f)){properties.load(in);}
      TargetProfileStore.Snapshot snapshot=TargetProfileStore.read(properties);
      CUSTOM.clear();CUSTOM.addAll(snapshot.profiles());
      SELECTED.clear();SELECTED.putAll(snapshot.selected());
      lastIndex=snapshot.lastIndex();
    }catch(IOException | IllegalArgumentException error){
      BannerClaim.LOGGER.warn("Unable to read Realmforge local target profiles",error);
    }
  }
  public static void save(){
    load();
    Properties properties=TargetProfileStore.write(
        new TargetProfileStore.Snapshot(CUSTOM,SELECTED,lastIndex));
    try{
      File f=file();
      File dir=f.getParentFile();
      if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create profile directory "+dir);
      try(OutputStream out=new FileOutputStream(f)){
        properties.store(out,"Realmforge local target profiles (v25.4 compatible)");
      }
    }catch(IOException error){
      BannerClaim.LOGGER.warn("Unable to save Realmforge local target profiles",error);
    }
  }
  public static List<String> mobTypes(String category){
    ArrayList<String> list=new ArrayList<>();
    for(EntityType<?> type:BuiltInRegistries.ENTITY_TYPE){
      if(type.getCategory()==MobCategory.MISC)continue;
      String id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
      if(RegimentTargetPolicy.classify(id,type.getCategory()==MobCategory.MONSTER).equals(category))list.add(id);
    }
    Collections.sort(list);return list;
  }
  public static int index(Entity target){
    load();if(target!=null)return SELECTED.getOrDefault(target.getUUID(),lastIndex);
    List<UUID> ids=RegimentLabClient.selectedIds();
    return ids.isEmpty()?lastIndex:SELECTED.getOrDefault(ids.get(0),lastIndex);
  }
  public static String name(Entity target){
    int i=index(target);
    if(i<3)return MODES[Math.max(0,i)];
    int c=i-3;return c<CUSTOM.size()?CUSTOM.get(c).name:"Customize";
  }
  public static void next(Entity target){
    int n=index(target)+1;int options=4+CUSTOM.size();
    if(n>=options)n=0;
    if(n==3+CUSTOM.size()){
      Minecraft.getInstance().setScreen(new V254TargetsScreen(target));return;
    }
    apply(target,n);
    Minecraft.getInstance().setScreen(null);
  }
  public static void openEditor(Entity target){Minecraft.getInstance().setScreen(new V254TargetsScreen(target));}
  public static void apply(Entity target,int ix){
    load();if(ix>=3+CUSTOM.size()||ix<0)return;
    lastIndex=ix;
    List<UUID> targets=target==null?RegimentLabClient.selectedIds():List.of(target.getUUID());
    for(UUID id:targets){
      SELECTED.put(id,ix);
      String mode=ix<3?new String[]{"hostile","neutral","mixed"}[ix]:"custom";
      send(id,"tg:set:"+mode);
      if(ix>=3){
        for(var e:CUSTOM.get(ix-3).overrides.entrySet()){
          String action="tg:rule|"+e.getKey()+"|"+e.getValue();
          if(action.length()<=180)send(id,action);
        }
      }
    }
    save();
  }
  private static void send(UUID id,String command){
    PacketDistributor.sendToServer(new RegimentCommandPayload(id,command,BlockPos.ZERO));
  }
  public static TargetProfileStore.Profile create(String name,TargetProfileStore.Profile source){
    load();if(CUSTOM.size()>=24)return null;
    TargetProfileStore.Profile p=new TargetProfileStore.Profile(name);
    if(source!=null)p.overrides.putAll(source.overrides);
    CUSTOM.add(p);save();return p;
  }
  public static void delete(TargetProfileStore.Profile profile){load();CUSTOM.remove(profile);SELECTED.clear();lastIndex=0;save();}
}
