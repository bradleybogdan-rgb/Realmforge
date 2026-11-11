package com.bannerclaim.ascendancy.client;

import com.google.gson.*;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Per-character client UI preferences. No powers or spell entitlements are stored here. */
public final class WheelProfileStore {
    private WheelProfileStore() {}
    private static Path path(UUID id) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("ascendancy")
                .resolve("wheel-"+id+".json");
    }
    public static WheelModel load(UUID id) {
        WheelModel result=new WheelModel();
        try {
            Path file=path(id);
            if(!Files.isRegularFile(file) || Files.size(file)>65536) return result;
            try(var reader=Files.newBufferedReader(file,StandardCharsets.UTF_8)) {
                JsonObject json=JsonParser.parseReader(reader).getAsJsonObject();
                for(String name:List.of(WheelModel.COMBAT,WheelModel.TRAVEL)) {
                    JsonArray slots=json.has(name) && json.get(name).isJsonArray()?json.getAsJsonArray(name):new JsonArray();
                    for(int i=0;i<Math.min(WheelModel.CAPACITY,slots.size());i++) {
                        JsonElement item=slots.get(i);
                        if(item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) result.assign(name,i,item.getAsString());
                    }
                }
                if(json.has("activeLoadout")) result.setActiveLoadout(json.get("activeLoadout").getAsString());
                if(json.has("selected")) result.select(json.get("selected").getAsString());
                if(json.has("replaceIronWheel")) result.setReplaceIronWheel(json.get("replaceIronWheel").getAsBoolean());
                if(json.has("vampireDefaultsAdded")) result.markVampireDefaultsAdded(json.get("vampireDefaultsAdded").getAsBoolean());
                // Only true for a saved profile. New characters get their class defaults once.
                if(json.has("seeded") && json.get("seeded").getAsBoolean()) result.initialize(false,List.of());
            }
        } catch(IOException | IllegalStateException | JsonParseException | UnsupportedOperationException ex) {
            // A malformed local config must never prevent the game client from loading.
        }
        return result;
    }
    public static void save(UUID id,WheelModel model) {
        try {
            Path file=path(id);Files.createDirectories(file.getParent());
            JsonObject json=new JsonObject();
            for(String name:List.of(WheelModel.COMBAT,WheelModel.TRAVEL)) {
                JsonArray slots=new JsonArray();
                for(int i=0;i<WheelModel.CAPACITY;i++) {
                    String item=model.at(name,i);if(item==null)slots.add(JsonNull.INSTANCE);else slots.add(item);
                }
                json.add(name,slots);
            }
            json.addProperty("activeLoadout",model.activeLoadout());
            json.addProperty("selected",model.selected());
            json.addProperty("seeded",model.seeded());
            json.addProperty("vampireDefaultsAdded",model.vampireDefaultsAdded());
            json.addProperty("replaceIronWheel",model.replaceIronWheel());
            Path tmp=file.resolveSibling(file.getFileName()+".tmp");
            Files.writeString(tmp,new GsonBuilder().setPrettyPrinting().create().toJson(json),StandardCharsets.UTF_8);
            try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ignored){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        } catch(IOException ex) {
            // Local settings are non-authoritative; casting remains functional without save.
        }
    }
}
