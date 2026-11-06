package com.bannerclaim;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Client-local display preferences. Never touches the server or a world save. */
public final class LedgerUiPreferences {
    private LedgerUiPreferences() {}
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static JsonObject data;
    private static Path path(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("bannerclaim-ui-layout.json");}
    public static synchronized JsonObject root(){
        if(data==null){
            try {data=JsonParser.parseString(Files.readString(path(),StandardCharsets.UTF_8)).getAsJsonObject();}
            catch(Exception ignored){
                // Default layouts ship inside the mod JAR or an enabled UI resource pack.
                data=new JsonObject();
                try{
                    net.minecraft.resources.ResourceLocation id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("bannerclaim","ui/default-layout.json");
                    var resource=Minecraft.getInstance().getResourceManager().getResource(id);
                    if(resource.isPresent())try(var stream=resource.get().open();var reader=new java.io.InputStreamReader(stream,StandardCharsets.UTF_8)){
                        data=JsonParser.parseReader(reader).getAsJsonObject();
                    }
                }catch(Exception ex){BannerClaim.LOGGER.debug("No shared UI default resource available",ex);}
            }
        }
        return data;
    }
    public static synchronized int get(String key,int defaultValue){
        try{return root().has(key)?root().get(key).getAsInt():defaultValue;}
        catch(Exception ignored){return defaultValue;}
    }
    public static synchronized boolean enabled(String key,boolean fallback){
        try{
            if(!root().has(key))return fallback;
            JsonElement value=root().get(key);
            if(value.isJsonPrimitive()&&value.getAsJsonPrimitive().isNumber())return value.getAsInt()!=0;
            return value.getAsBoolean();
        }catch(Exception ignored){return fallback;}
    }
    public static synchronized void set(String key,int value){root().addProperty(key,value);save();}
    public static synchronized void set(String key,boolean value){root().addProperty(key,value);save();}
    public static synchronized JsonObject layout(String scope){
        JsonObject r=root();
        if(!r.has("elements")||!r.get("elements").isJsonObject())r.add("elements",new JsonObject());
        JsonObject all=r.getAsJsonObject("elements");
        if(!all.has(scope)||!all.get(scope).isJsonObject())all.add(scope,new JsonObject());
        return all.getAsJsonObject(scope);
    }
    public static synchronized void replaceLayout(String scope,JsonObject snapshot){
        JsonObject r=root();
        if(!r.has("elements")||!r.get("elements").isJsonObject())r.add("elements",new JsonObject());
        r.getAsJsonObject("elements").add(scope,snapshot.deepCopy());save();
    }
    public static synchronized void clearAllLayouts(){
        root().add("elements",new JsonObject());save();
    }
    public static synchronized void clearLayout(String scope){
        JsonObject r=root();if(r.has("elements")&&r.get("elements").isJsonObject())r.getAsJsonObject("elements").remove(scope);save();
    }
    public static synchronized void save(){
        try {
            Path p=path();Files.createDirectories(p.getParent());
            Path tmp=p.resolveSibling(p.getFileName().toString()+".tmp");
            Files.writeString(tmp,JSON.toJson(root()),StandardCharsets.UTF_8);
            try{Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(Exception ignored){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}
        } catch(Exception error){BannerClaim.LOGGER.warn("Could not save Realmforge client UI preferences",error);}
    }
}
