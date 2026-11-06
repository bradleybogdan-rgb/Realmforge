package com.bannerclaim;

import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** A distributable resource-pack export. Also usable as the resource layer in a newly compiled mod JAR. */
public final class LedgerUiStudioExport {
    private LedgerUiStudioExport(){}
    private static void entry(ZipOutputStream zip,String name,byte[] bytes)throws IOException {
        zip.putNextEntry(new ZipEntry(name));zip.write(bytes);zip.closeEntry();
    }
    public static Path export()throws IOException {
        Path dir=Minecraft.getInstance().gameDirectory.toPath().resolve("bannerclaim-ui-exports");
        Files.createDirectories(dir);
        Path dest=dir.resolve("BannerClaims-UI-Studio-1.21.1.zip");
        try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(dest))){
            entry(zip,"pack.mcmeta","{\"pack\":{\"pack_format\":34,\"description\":\"Realmforge custom Ledger UI\"}}".getBytes(StandardCharsets.UTF_8));
            String layout=new GsonBuilder().setPrettyPrinting().create().toJson(LedgerUiPreferences.root());
            entry(zip,"assets/bannerclaim/ui/default-layout.json",layout.getBytes(StandardCharsets.UTF_8));
            Path assets=LedgerUiStudioAssets.folder();
            // Include built-in collection as well as local image imports in distributable exports.
            // Merge names so imported images are discoverable when pack is installed elsewhere.
            com.google.gson.JsonObject names=new com.google.gson.JsonObject();
            try{
                var res=Minecraft.getInstance().getResourceManager().getResource(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("bannerclaim","ui/image-catalogue.json"));
                if(res.isPresent())try(var input=res.get().open()){
                    var embedded=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
                    for(var kv:embedded.entrySet())names.add(kv.getKey(),kv.getValue().deepCopy());
                }
            }catch(Exception ignored){}
            if(Files.isRegularFile(assets.resolve("image-catalogue.json")))try{
                var imports=com.google.gson.JsonParser.parseString(Files.readString(assets.resolve("image-catalogue.json"))).getAsJsonObject();
                for(var kv:imports.entrySet())names.add(kv.getKey(),kv.getValue().deepCopy());
            }catch(Exception ignored){}
            entry(zip,"assets/bannerclaim/ui/image-catalogue.json",new GsonBuilder().setPrettyPrinting().create()
                .toJson(names).getBytes(StandardCharsets.UTF_8));
            try{
                var bundled=Minecraft.getInstance().getResourceManager().listResources("textures/ui_studio",
                    id->id.getNamespace().equals("bannerclaim")&&id.getPath().matches("textures/ui_studio/[a-z0-9]{12}\\.png"));
                for(var found:bundled.entrySet()){
                    String filename=found.getKey().getPath().substring("textures/ui_studio/".length());
                    Path local=assets.resolve(filename);
                    if(Files.isRegularFile(local))continue; // local overrides are written below
                    try(var in=found.getValue().open()){
                        entry(zip,"assets/bannerclaim/textures/ui_studio/"+filename,in.readAllBytes());
                    }
                }
            }catch(Exception exception){BannerClaim.LOGGER.warn("Unable to embed built-in UI textures in exported pack",exception);}
            if(Files.isDirectory(assets))try(var stream=Files.list(assets)){
                for(Path file:stream.filter(Files::isRegularFile).toList()){
                    String name=file.getFileName().toString().toLowerCase(Locale.ROOT);
                    if(!name.matches("(?:[a-z0-9]{12}\\.png|font_[a-z0-9]{12}\\.(ttf|otf))"))continue;
                    if(Files.size(file)>(name.endsWith(".png")?80L*1024*1024:6L*1024*1024))continue;
                    if(name.endsWith(".png"))entry(zip,"assets/bannerclaim/textures/ui_studio/"+name,Files.readAllBytes(file));
                    else {
                        String id=name.substring(5,17);
                        String fontPath="assets/bannerclaim/font/"+name;
                        entry(zip,fontPath,Files.readAllBytes(file));
                        String json="{\"providers\":[{\"type\":\"ttf\",\"file\":\"bannerclaim:font/"+name+"\",\"shift\":[0,0],\"size\":11,\"oversample\":2}]}";
                        entry(zip,"assets/bannerclaim/font/ui_"+id+".json",json.getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
        }
        return dest;
    }
}
