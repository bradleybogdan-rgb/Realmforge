package com.bannerclaim;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Persistent 128px master captures, shared by tracked, remote and virtual soldiers.
 * The config cache survives launches. Copying its assets into source resources
 * (tools/package_regiment_lods.py) makes the exact same captures portable in a JAR.
 * Only code on the client/render thread may access GPU textures.
 */
final class RegimentSpriteLibrary {
    private RegimentSpriteLibrary(){}
    static final int MASTER=128;
    private static final String RESOURCE_ROOT="assets/bannerclaim/regiment_lod_library/";
    private static final Properties INDEX=new Properties();
    private static final LinkedHashMap<String,ResourceLocation> GPU=new LinkedHashMap<>(64,.75f,true);
    private static boolean initialized;
    record Sprite(ResourceLocation texture,float width,float height){}
    static Path directory(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/bannerclaim-regiment-lods");}
    private static String token(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    private static String digest(String s){
        try{
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder(32);
            for(int i=0;i<16;i++)out.append(Character.forDigit((bytes[i]>>>4)&15,16)).append(Character.forDigit(bytes[i]&15,16));
            return out.toString();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private static String hash(String key){return digest(key);}
    static void initialize(){
        if(initialized)return;initialized=true;
        try(InputStream bundled=RegimentSpriteLibrary.class.getClassLoader().getResourceAsStream(RESOURCE_ROOT+"index.properties")){
            if(bundled!=null)INDEX.load(bundled);
        }catch(Exception ex){BannerClaim.LOGGER.warn("Failed to read bundled regiment sprites",ex);}
        Path file=directory().resolve("index.properties");
        try{if(Files.isRegularFile(file))try(InputStream disk=Files.newInputStream(file)){INDEX.load(disk);}}
        catch(Exception ex){BannerClaim.LOGGER.warn("Failed to read captured regiment sprites",ex);}
    }
    private static void save(){
        try{
            Files.createDirectories(directory());
            Path tmp=directory().resolve("index.properties.tmp");
            try(OutputStream out=Files.newOutputStream(tmp)){INDEX.store(out,"Realmforge reusable regiment LOD sprites; copy with tools/package_regiment_lods.py");}
            Files.move(tmp,directory().resolve("index.properties"),StandardCopyOption.REPLACE_EXISTING);
        }catch(Exception ex){BannerClaim.LOGGER.warn("Could not persist regiment LOD sprite index",ex);}
    }
    static String aliasKey(String alias){
        initialize();if(alias==null||alias.isBlank())return "";
        String h=INDEX.getProperty("alias."+token(alias));
        return h==null?"":INDEX.getProperty("sprite."+h+".key","");
    }
    static void bindAlias(String key,String alias){
        if(key==null||key.isBlank()||alias==null||alias.isBlank())return;
        initialize();String h=hash(key);
        // Do not advertise a sprite that has not been captured yet.
        if(INDEX.getProperty("sprite."+h+".key")==null)return;
        String property="alias."+token(alias);
        if(!h.equals(INDEX.getProperty(property))){INDEX.setProperty(property,h);save();}
    }
    static void capture(String key,String alias,int angle,NativeImage image,float width,float height){
        initialize();if(angle<0||angle>=32||image==null)return;
        String h=hash(key);
        try{
            Files.createDirectories(directory());
            Path target=directory().resolve(h+"_slot_"+angle+".png");
            image.writeToFile(target);
            INDEX.setProperty("sprite."+h+".key",key);
            INDEX.setProperty("sprite."+h+".width",Float.toString(width));
            INDEX.setProperty("sprite."+h+".height",Float.toString(height));
            INDEX.setProperty("sprite."+h+".slot."+angle,"true");
            if(alias!=null&&!alias.isBlank())INDEX.setProperty("alias."+token(alias),h);
            // A legacy 4-angle image may already be resident in the GPU LRU at
            // this slot. Replace it immediately with the newly captured view.
            String prefix=h+"_"+angle+"_";
            for(var it=GPU.entrySet().iterator();it.hasNext();){
                Map.Entry<String,ResourceLocation> entry=it.next();
                if(entry.getKey().startsWith(prefix)){
                    Minecraft.getInstance().getTextureManager().release(entry.getValue());
                    it.remove();
                }
            }
            save();
        }catch(Exception ex){BannerClaim.LOGGER.warn("Could not save LOD capture: {}",key,ex);}
    }
    static int mask(String key){
        initialize();if(key==null||key.isBlank())return 0;
        String h=hash(key);int result=0;
        for(int a=0;a<32;a++)if(INDEX.containsKey("sprite."+h+".slot."+a))result|=1<<a;
        // Original 4-angle libraries were saved at [0,90,180,270] degrees.
        // Preserve them at canonical 32-angle slots [0,8,16,24].
        for(int a=0;a<4;a++)if(INDEX.containsKey("sprite."+h+"."+a))result|=1<<(a*8);
        return result;
    }
    static Sprite forAlias(String alias,int angle,int size){
        initialize();if(alias==null||alias.isBlank())return null;
        String h=INDEX.getProperty("alias."+token(alias));
        return h==null?null:fromHash(h,angle,size);
    }
    static Sprite forKey(String key,int angle,int size){
        initialize();return key==null?null:fromHash(hash(key),angle,size);
    }
    private static Sprite fromHash(String h,int angle,int size){
        if(angle<0||angle>=32)return null;
        boolean current=INDEX.containsKey("sprite."+h+".slot."+angle);
        int legacy=angle%8==0?angle/8:-1;
        if(!current && (legacy<0 || !INDEX.containsKey("sprite."+h+"."+legacy)))return null;
        if(size!=8&&size!=16&&size!=32&&size!=64&&size!=128)return null;
        String textureKey=h+"_"+angle+"_"+size;
        ResourceLocation texture=GPU.get(textureKey);
        if(texture==null){
            try(InputStream source=open(current?h+"_slot_"+angle+".png":h+"_"+legacy+".png")){
                if(source==null)return null;
                NativeImage original=NativeImage.read(source);
                NativeImage scaled=null;
                try{
                    if(original.getWidth()!=MASTER||original.getHeight()!=MASTER)return null;
                    scaled=new NativeImage(size,size,true);
                    for(int y=0;y<size;y++)for(int x=0;x<size;x++)
                        scaled.setPixelRGBA(x,y,original.getPixelRGBA(x*MASTER/size,y*MASTER/size));
                    DynamicTexture dynamic=new DynamicTexture(scaled);
                    dynamic.setFilter(false,false);
                    scaled=null;
                    texture=Minecraft.getInstance().getTextureManager().register("regiment_lod_library",dynamic);
                    GPU.put(textureKey,texture);
                    while(GPU.size()>768){
                        Map.Entry<String,ResourceLocation> oldest=GPU.entrySet().iterator().next();
                        Minecraft.getInstance().getTextureManager().release(oldest.getValue());GPU.remove(oldest.getKey());
                    }
                }finally{if(scaled!=null)scaled.close();original.close();}
            }catch(Exception ex){BannerClaim.LOGGER.debug("Cannot load captured sprite {}",textureKey,ex);return null;}
        }
        try{
            float w=Float.parseFloat(INDEX.getProperty("sprite."+h+".width","0.7"));
            float ht=Float.parseFloat(INDEX.getProperty("sprite."+h+".height","1.8"));
            return new Sprite(texture,w,ht);
        }catch(NumberFormatException ex){return new Sprite(texture,.7f,1.8f);}
    }
    private static InputStream open(String filename)throws Exception{
        Path local=directory().resolve(filename);
        if(Files.isRegularFile(local))return Files.newInputStream(local);
        return RegimentSpriteLibrary.class.getClassLoader().getResourceAsStream(RESOURCE_ROOT+filename);
    }
    static void clearGpu(){for(ResourceLocation id:GPU.values())Minecraft.getInstance().getTextureManager().release(id);GPU.clear();}
    static int storedCount(){initialize();int count=0;for(String key:INDEX.stringPropertyNames())if(key.startsWith("sprite.")&&key.endsWith(".key"))count++;return count;}
    static Path exportFolder(){
        initialize();Path root=Minecraft.getInstance().gameDirectory.toPath().resolve("bannerclaim-lod-export");
        Path assets=root.resolve(RESOURCE_ROOT);
        try{
            Files.createDirectories(assets);
            for(String name:INDEX.stringPropertyNames())if(name.startsWith("sprite.")&&name.endsWith(".key")){
                String h=name.substring("sprite.".length(),name.length()-".key".length());
                for(int a=0;a<32;a++){
                    boolean fresh=INDEX.containsKey("sprite."+h+".slot."+a);
                    boolean legacy=a<4 && INDEX.containsKey("sprite."+h+"."+a);
                    if(!fresh && !legacy)continue;
                    String file=fresh?h+"_slot_"+a+".png":h+"_"+a+".png";
                    Path local=directory().resolve(file);
                    if(Files.isRegularFile(local))Files.copy(local,assets.resolve(file),StandardCopyOption.REPLACE_EXISTING);
                    else try(InputStream bundled=open(file)){
                        if(bundled!=null)Files.copy(bundled,assets.resolve(file),StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            try(OutputStream out=Files.newOutputStream(assets.resolve("index.properties"))){INDEX.store(out,"Bundled Realmforge LOD cache");}
        }catch(Exception ex){BannerClaim.LOGGER.warn("LOD export failed",ex);}
        return root;
    }
}
