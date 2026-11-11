package com.bannerclaim;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Validates untrusted Web Ledger JSON against the same recipe constructors as
 * the native versioned serialization. Built-in asset IDs only. */
final class HeraldryStudioWebJson {
    private HeraldryStudioWebJson(){}
    /** Convert an authenticated Web Ledger design to the same validated recipe
     * used by the native editor and regiment renderer. Reject unregistered
     * art, oversized layers and coordinates before persisting to the world. */
    static HeraldryStudioRecipe.Recipe fromWebJson(com.google.gson.JsonObject data){
        if(data==null)throw new IllegalArgumentException("Missing heraldry recipe");
        String shape=webText(data,"shape"),fabric=webText(data,"fabric"),trim=webText(data,"trim");
        int field=webInt(data,"fieldColor"),edge=webInt(data,"trimColor");
        if(!data.has("layers")||!data.get("layers").isJsonArray())
            throw new IllegalArgumentException("Missing heraldry layers");
        com.google.gson.JsonArray source=data.getAsJsonArray("layers");
        if(source.size()>HeraldryStudioRecipe.MAX_LAYERS)throw new IllegalArgumentException("Too many heraldry layers");
        List<HeraldryStudioRecipe.Layer> layers=new ArrayList<>(source.size());
        for(var element:source){
            if(!element.isJsonObject())throw new IllegalArgumentException("Invalid heraldry layer");
            var item=element.getAsJsonObject();
            layers.add(new HeraldryStudioRecipe.Layer(webInt(item,"kind"),webText(item,"asset"),
                webInt(item,"x"),webInt(item,"y"),webInt(item,"width"),
                webInt(item,"height"),webInt(item,"angle"),webInt(item,"color"),
                webBool(item,"visible"),webBool(item,"flipX"),
                optionalText(item,"finish","embroidered"),optionalInt(item,"opacity",100)));
        }
        HeraldryStudioRecipe.Hardware hardware=HeraldryStudioRecipe.Hardware.legacy();
        if(data.has("hardware")&&!data.get("hardware").isJsonNull()){
            if(!data.get("hardware").isJsonObject())throw new IllegalArgumentException("Invalid banner hardware");
            var hw=data.getAsJsonObject("hardware");
            hardware=new HeraldryStudioRecipe.Hardware(webText(hw,"pole"),webText(hw,"finial"),webText(hw,"hanger"),
                webInt(hw,"poleColor"),webInt(hw,"finialColor"),webInt(hw,"scale"),
                optionalText(hw,"placement","center"),optionalInt(hw,"offsetX",0),optionalInt(hw,"offsetY",0),
                optionalInt(hw,"metalColor",webInt(hw,"poleColor")),optionalInt(hw,"hangerColor",webInt(hw,"poleColor")),
                optionalInt(hw,"poleWidth",100),optionalInt(hw,"poleThickness",100),
                optionalInt(hw,"poleOffsetX",0),optionalInt(hw,"poleOffsetY",0));
        }
        HeraldryStudioRecipe.Material material=HeraldryStudioRecipe.Material.legacy();
        if(data.has("material")&&!data.get("material").isJsonNull()){
            if(!data.get("material").isJsonObject())throw new IllegalArgumentException("Invalid banner material profile");
            var m=data.getAsJsonObject("material");
            material=new HeraldryStudioRecipe.Material(webText(m,"finish"),webText(m,"damage"),
                webInt(m,"opacity"),webInt(m,"wear"),webInt(m,"sheen"),
                optionalInt(m,"dirt",0),optionalInt(m,"snow",0),optionalInt(m,"wet",0));
        }
        List<HeraldryStudioRecipe.Recolor> recolors=new ArrayList<>();
        if(data.has("recolors")){
            if(!data.get("recolors").isJsonArray())throw new IllegalArgumentException("Invalid color replacement list");
            var rules=data.getAsJsonArray("recolors");
            if(rules.size()>HeraldryStudioRecipe.MAX_RECOLORS)throw new IllegalArgumentException("Too many color replacements");
            for(var element:rules){
                if(!element.isJsonObject())throw new IllegalArgumentException("Invalid color replacement");
                var r=element.getAsJsonObject();
                recolors.add(new HeraldryStudioRecipe.Recolor(
                    webInt(r,"sourceColor"),webInt(r,"targetColor"),webInt(r,"tolerance"),
                    webInt(r,"softness"),webInt(r,"preserve"),webText(r,"region"),
                    webInt(r,"x0"),webInt(r,"y0"),webInt(r,"x1"),webInt(r,"y1"),
                    webInt(r,"regionFeather")));
            }
        }
        return new HeraldryStudioRecipe.Recipe(shape,fabric,trim,field,edge,layers,hardware,material,recolors);
    }
    private static String optionalText(JsonObject data,String key,String fallback){
        return data.has(key)?webText(data,key):fallback;
    }
    private static int optionalInt(JsonObject data,String key,int fallback){
        return data.has(key)?webInt(data,key):fallback;
    }
    private static String webText(com.google.gson.JsonObject o,String key){
        if(!o.has(key)||!o.get(key).isJsonPrimitive())throw new IllegalArgumentException("Invalid "+key);
        String text=o.get(key).getAsString();
        if(text.length()>32)throw new IllegalArgumentException("Invalid "+key);
        return text;
    }
    private static int webInt(com.google.gson.JsonObject o,String key){
        if(!o.has(key)||!o.get(key).isJsonPrimitive())throw new IllegalArgumentException("Invalid "+key);
        try{return o.get(key).getAsInt();}catch(RuntimeException e){throw new IllegalArgumentException("Invalid "+key);}
    }
    private static boolean webBool(com.google.gson.JsonObject o,String key){
        if(!o.has(key)||!o.get(key).isJsonPrimitive()||!o.get(key).getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("Invalid "+key);
        return o.get(key).getAsBoolean();
    }
}
