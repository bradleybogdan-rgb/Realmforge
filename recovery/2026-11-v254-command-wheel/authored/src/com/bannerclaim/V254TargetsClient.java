package com.bannerclaim;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client configuration, separate from server-enforced unit orders. */
public final class V254TargetsClient {
  private V254TargetsClient(){}
  public static final class Profile {
    public String name;
    public final LinkedHashMap<String,String> overrides=new LinkedHashMap<>();
    public Profile(String name){this.name=name;}
  }
  private static final ArrayList<Profile> CUSTOM=new ArrayList<>();
  private static final HashMap<UUID,Integer> SELECTED=new HashMap<>();
  private static boolean loaded;
  private static int lastIndex;
  private static final String[] MODES={"Hostile","Neutral","Hostile + Neutral"};
  private static File file(){return new File(new File(Minecraft.getInstance().gameDirectory,"config"),"realmforge_target_profiles.properties");}
  public static List<Profile> profiles(){load();return CUSTOM;}
  public static void load(){
    if(loaded)return;loaded=true;
    try{
      File f=file();if(!f.isFile())return;
      Properties p=new Properties();try(InputStream in=new FileInputStream(f)){p.load(in);}
      int count=Math.min(24,Math.max(0,Integer.parseInt(p.getProperty("count","0"))));
      for(int i=0;i<count;i++){
        String name=p.getProperty("profile."+i,"Custom "+(i+1)).trim();
        Profile profile=new Profile(name.isEmpty()?"Custom "+(i+1):name.substring(0,Math.min(name.length(),30)));
        String prefix="rule."+i+".";
        for(String key:p.stringPropertyNames())if(key.startsWith(prefix)){
          try{
            String id=new String(Base64.getUrlDecoder().decode(key.substring(prefix.length())),StandardCharsets.UTF_8);
            String rule=p.getProperty(key);
            if(ResourceLocation.tryParse(id)!=null && Set.of("o","d","i").contains(rule))profile.overrides.put(id,rule);
          }catch(IllegalArgumentException ignored){}
        }
        CUSTOM.add(profile);
      }
      lastIndex=Math.min(2+CUSTOM.size(),Math.max(0,Integer.parseInt(p.getProperty("lastIndex","0"))));
      for(String prop:p.stringPropertyNames())if(prop.startsWith("selected.")){
        try{
          UUID id=UUID.fromString(prop.substring("selected.".length()));
          int ix=Integer.parseInt(p.getProperty(prop));
          if(ix>=0 && ix<3+CUSTOM.size())SELECTED.put(id,ix);
        }catch(IllegalArgumentException ignored){}
      }
    }catch(Exception ignored){}
  }
  public static void save(){
    load();Properties p=new Properties();p.setProperty("count",Integer.toString(CUSTOM.size()));
    p.setProperty("lastIndex",Integer.toString(lastIndex));
    for(var entry:SELECTED.entrySet())p.setProperty("selected."+entry.getKey(),Integer.toString(entry.getValue()));
    for(int i=0;i<CUSTOM.size();i++){
      Profile profile=CUSTOM.get(i);p.setProperty("profile."+i,profile.name);
      for(var rule:profile.overrides.entrySet()){
        String enc=Base64.getUrlEncoder().withoutPadding().encodeToString(rule.getKey().getBytes(StandardCharsets.UTF_8));
        p.setProperty("rule."+i+"."+enc,rule.getValue());
      }
    }
    try{File f=file();File dir=f.getParentFile();if(!dir.exists())dir.mkdirs();try(OutputStream out=new FileOutputStream(f)){p.store(out,"Realmforge target profiles");}}catch(IOException ignored){}
  }
  public static List<String> mobTypes(String category){
    ArrayList<String> list=new ArrayList<>();
    for(EntityType<?> type:BuiltInRegistries.ENTITY_TYPE){
      if(type.getCategory()==MobCategory.MISC)continue;
      String id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
      if(V254TargetRules.classify(id,type.getCategory()).equals(category))list.add(id);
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
  public static void addNameToWheel(List<UnifiedWheelScreen.Entry> entries,Entity target,String page){
    if(!"main".equals(page) || entries.size()!=5)return;
    entries.set(4,new UnifiedWheelScreen.Entry("Targets: "+name(target),"v254_targets"));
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
    PacketDistributor.sendToServer(new RegimentCommandPayload(id,command,BlockPos.ZERO),new CustomPacketPayload[0]);
  }
  public static Profile create(String name,Profile source){
    load();if(CUSTOM.size()>=24)return null;
    Profile p=new Profile(name);
    if(source!=null)p.overrides.putAll(source.overrides);
    CUSTOM.add(p);save();return p;
  }
  public static void delete(Profile profile){load();CUSTOM.remove(profile);SELECTED.clear();lastIndex=0;save();}
}
