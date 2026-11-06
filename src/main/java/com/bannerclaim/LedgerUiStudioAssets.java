package com.bannerclaim;

import com.mojang.blaze3d.platform.NativeImage;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.util.Iterator;
import java.util.Set;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Secure, size-limited local PNG/JPG/BMP imports for the shared Ledger Studio. */
public final class LedgerUiStudioAssets {
    private LedgerUiStudioAssets(){}
    private record Texture(ResourceLocation location,int width,int height){}
    /** Entries include local imports and images bundled into an exported UI pack/mod. */
    public record CatalogueImage(String id,String name,int width,int height,boolean bundled){}
    /** Import high-res masters up to 8192px; GPU-ready copies are limited to 4096px. */
    private static final int MAX_SOURCE_DIMENSION=8192,MAX_GPU_DIMENSION=4096;
    private static final long MAX_SOURCE_PIXELS=36_000_000L,MAX_FILE_BYTES=64L*1024*1024;
    private static final long MAX_GPU_CACHE_BYTES=128L*1024*1024;
    private static final Map<String,Texture> CACHE=new LinkedHashMap<>(32,0.75f,true);
    private static long gpuCacheBytes;
    private static final Set<String> NINE_SLICE_IDS=Set.of(
            "ff8d647c74bc",
            "0bda4b785954",
            "3a6e150e8eb5",
            "6705cf8de4eb",
            "403b68470000",
            "e169767d1069",
            "15f9cce3e20b",
            "5e5822685bd9",
            "e3b7c1a6b70e",
            "705e4bb39142",
            "61335fda111e",
            "6e4a59c09337",
            "d4f277125d4a",
            "ccaf21b2cccc",
            "f6336a221d71",
            "1180bb3a9c15",
            "7f54f76809eb",
            "e9d463775d6f",
            "95e4d187c41b",
            "b35661fda1c7",
            "77a355ab42f8",
            "2690cdee962b",
            "c50ae9764845",
            "845c1e50c629",
            "53988df5e81f",
            "f3890a53ce9b",
            "cce746cd149e",
            "989c5c64131f",
            "d392819bb9ea",
            "be67e07af4af",
            "733938ffe71a",
            "0085669e8ac0"
        );
    public static Path folder(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("bannerclaim-ui-assets");}
    /** Saved layouts from older catalogue versions must not erase the new default skins. */
    public static boolean available(String id){
        if(id==null||!id.matches("[a-z0-9]{12}"))return false;
        if(Files.isRegularFile(folder().resolve(id+".png")))return true;
        ResourceLocation location=ResourceLocation.fromNamespaceAndPath("bannerclaim","textures/ui_studio/"+id+".png");
        return Minecraft.getInstance().getResourceManager().getResource(location).isPresent();
    }
    public static String importImage(String path) throws IOException {
        Path source=Path.of(path.trim().replace("\"", "")).toAbsolutePath().normalize();
        if(!Files.isRegularFile(source)||Files.size(source)>MAX_FILE_BYTES)
            throw new IOException("Image missing or larger than 64 MB");
        String name=source.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        if(!(name.endsWith(".png")||name.endsWith(".jpg")||name.endsWith(".jpeg")||name.endsWith(".bmp")))
            throw new IOException("Only PNG, JPG and BMP are supported");
        BufferedImage image;
        try(ImageInputStream stream=ImageIO.createImageInputStream(source.toFile())){
            if(stream==null)throw new IOException("Cannot open image");
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())throw new IOException("Unsupported image encoding");
            ImageReader reader=readers.next();
            try {
                reader.setInput(stream,false,true);
                int sw=reader.getWidth(0),sh=reader.getHeight(0);
                if(sw<1||sh<1||sw>MAX_SOURCE_DIMENSION||sh>MAX_SOURCE_DIMENSION
                        ||(long)sw*sh>MAX_SOURCE_PIXELS)
                    throw new IOException("Image exceeds 8192px per side or 36 million pixels");
                image=reader.read(0);
            } finally {reader.dispose();}
        }
        if(image==null)throw new IOException("Image decoder returned nothing");
        // A 4096px runtime texture is a substantial improvement over the old 2048px cap,
        // while avoiding huge GPU allocations from 8K source masters.
        int sw=image.getWidth(),sh=image.getHeight();
        int dw=sw,dh=sh;
        if(Math.max(sw,sh)>MAX_GPU_DIMENSION){
            double scale=MAX_GPU_DIMENSION/(double)Math.max(sw,sh);
            dw=Math.max(1,(int)Math.round(sw*scale));dh=Math.max(1,(int)Math.round(sh*scale));
        }
        BufferedImage output=new BufferedImage(dw,dh,BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=output.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(image,0,0,dw,dh,null);
        } finally {graphics.dispose();}
        String id=UUID.randomUUID().toString().replace("-","").substring(0,12);
        Files.createDirectories(folder());
        Path target=folder().resolve(id+".png");
        if(!ImageIO.write(output,"png",target.toFile()))throw new IOException("PNG conversion failed");
        // Preserve the original hi-res source for manual editing; only the GPU-ready PNG is exported.
        if(sw!=dw||sh!=dh){
            String extension=name.substring(name.lastIndexOf('.'));
            Files.copy(source,folder().resolve("original_"+id+extension));
        }
        rememberName(id,source.getFileName().toString()+" ("+dw+"x"+dh+")");
        return id;
    }
    private static Path manifest(){return folder().resolve("image-catalogue.json");}
    private static JsonObject readNames(){
        try{
            if(Files.isRegularFile(manifest()))return JsonParser.parseString(Files.readString(manifest())).getAsJsonObject();
        }catch(Exception ignored){}
        return new JsonObject();
    }
    private static void rememberName(String id,String name)throws IOException{
        JsonObject names=readNames();names.addProperty(id,name);
        Files.writeString(manifest(),new GsonBuilder().setPrettyPrinting().create().toJson(names));
    }
    private static int[] dimensions(Path image){
        try{
            BufferedImage data=ImageIO.read(image.toFile());
            if(data!=null)return new int[]{data.getWidth(),data.getHeight()};
        }catch(IOException ignored){}
        return new int[]{0,0};
    }
    /** Browse all local imports, plus textures from embedded or enabled resource packs. */
    public static List<CatalogueImage> catalogue(){
        Map<String,CatalogueImage> result=new LinkedHashMap<>();
        JsonObject names=readNames();
        try{
            ResourceLocation meta=ResourceLocation.fromNamespaceAndPath("bannerclaim","ui/image-catalogue.json");
            var bundled=Minecraft.getInstance().getResourceManager().getResource(meta);
            if(bundled.isPresent())try(InputStream stream=bundled.get().open()){
                JsonObject catalogue=JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                for(var entry:catalogue.entrySet())if(!names.has(entry.getKey()))names.add(entry.getKey(),entry.getValue().deepCopy());
            }
        }catch(Exception ignored){}
        try{
            var resources=Minecraft.getInstance().getResourceManager().listResources("textures/ui_studio",
                id->id.getNamespace().equals("bannerclaim")&&id.getPath().endsWith(".png"));
            for(ResourceLocation resource:resources.keySet()){
                String file=resource.getPath().substring(resource.getPath().lastIndexOf('/')+1);
                String id=file.substring(0,file.length()-4);
                if(id.matches("[a-z0-9]{12}")){
                    String label=names.has(id)?names.get(id).getAsString():"Bundled image "+id;
                    result.putIfAbsent(id,new CatalogueImage(id,label,0,0,true));
                }
            }
        }catch(Exception ignored){}
        if(Files.isDirectory(folder()))try(var files=Files.list(folder())){
            for(Path file:files.filter(Files::isRegularFile).toList()){
                String filename=file.getFileName().toString();
                if(!filename.matches("[a-z0-9]{12}\\.png"))continue;
                String id=filename.substring(0,12);
                int[] d=dimensions(file);
                String label=names.has(id)?names.get(id).getAsString():"Imported image "+id;
                result.put(id,new CatalogueImage(id,label,d[0],d[1],false));
            }
        }catch(IOException e){BannerClaim.LOGGER.warn("Cannot list UI Studio images",e);}
        List<CatalogueImage> images=new ArrayList<>(result.values());
        images.sort(Comparator.comparing(CatalogueImage::name,String.CASE_INSENSITIVE_ORDER));
        return images;
    }
    public static String importFont(String path) throws IOException {
        Path source=Path.of(path.trim().replace("\"","")).toAbsolutePath().normalize();
        if(!Files.isRegularFile(source)||Files.size(source)>6*1024*1024)throw new IOException("Font missing or larger than 6 MB");
        String filename=source.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        if(!filename.endsWith(".ttf")&&!filename.endsWith(".otf"))throw new IOException("Use a TTF or OTF font");
        String id=UUID.randomUUID().toString().replace("-","").substring(0,12);
        Files.createDirectories(folder());
        Files.copy(source,folder().resolve("font_"+id+(filename.endsWith(".ttf")?".ttf":".otf")));
        return "bannerclaim:ui_"+id;
    }
    public static void draw(GuiGraphics g,String id,int x,int y,int w,int h){
        drawIfPresent(g,id,x,y,w,h);
    }
    private static Texture texture(String id){
        if(id==null||!id.matches("[a-z0-9]{12}"))return null;
        Texture asset=CACHE.get(id);
        if(asset!=null)return asset;
        try{
            Path local=folder().resolve(id+".png");
            byte[] bytes;
            if(Files.isRegularFile(local)){
                if(Files.size(local)>80L*1024*1024)return null;
                bytes=Files.readAllBytes(local);
            }else{
                ResourceLocation pack=ResourceLocation.fromNamespaceAndPath("bannerclaim","textures/ui_studio/"+id+".png");
                Optional<net.minecraft.server.packs.resources.Resource> resource=Minecraft.getInstance().getResourceManager().getResource(pack);
                if(resource.isEmpty())return null;
                try(InputStream input=resource.get().open()){
                    bytes=input.readNBytes(80*1024*1024+1);
                }
            }
            if(bytes.length>80*1024*1024)return null;
            NativeImage owned=NativeImage.read(new ByteArrayInputStream(bytes));
            if(owned.getWidth()<1||owned.getHeight()<1||owned.getWidth()>MAX_GPU_DIMENSION
                    ||owned.getHeight()>MAX_GPU_DIMENSION|| (long)owned.getWidth()*owned.getHeight()>16_777_216L){
                owned.close();return null;
            }
            int iw=owned.getWidth(),ih=owned.getHeight();
            DynamicTexture dynamic=new DynamicTexture(owned);
            dynamic.setFilter(true,false); // smooth downsizing for parchment and illustrated art
            ResourceLocation location=Minecraft.getInstance().getTextureManager().register("bannerclaim_studio_"+id,dynamic);
            asset=new Texture(location,iw,ih);
            CACHE.put(id,asset);
            gpuCacheBytes+=(long)iw*ih*4;
            while(gpuCacheBytes>MAX_GPU_CACHE_BYTES&&CACHE.size()>1){
                var it=CACHE.entrySet().iterator();
                var oldest=it.next();
                if(oldest.getKey().equals(id)&&CACHE.size()>1){it.remove();CACHE.put(oldest.getKey(),oldest.getValue());continue;}
                it.remove();
                gpuCacheBytes-=(long)oldest.getValue().width()*oldest.getValue().height()*4;
                Minecraft.getInstance().getTextureManager().release(oldest.getValue().location());
            }
            return asset;
        }catch(Exception ex){BannerClaim.LOGGER.warn("Cannot load UI Studio image {}",id,ex);return null;}
    }
    /** Call after a resource-pack reload to force replacement art to be decoded again. */
    public static void clearTextureCache(){
        for(Texture t:CACHE.values())Minecraft.getInstance().getTextureManager().release(t.location());
        CACHE.clear();gpuCacheBytes=0;
    }
    /** Returns true if a catalogue image exists, so native controls can fall back to solid colors. */
    public static boolean drawIfPresent(GuiGraphics g,String id,int x,int y,int w,int h){
        return drawIfPresent(g,id,x,y,w,h,false);
    }
    /** Optional nine-slice for a user-imported button skin. */
    public static boolean drawIfPresent(GuiGraphics g,String id,int x,int y,int w,int h,boolean nineSlice){
        if(w<1||h<1)return false;
        Texture asset=texture(id);
        if(asset==null)return false;
        if(nineSlice||NINE_SLICE_IDS.contains(id)){
            drawNineSlice(g,asset,x,y,w,h);
        }else g.blit(asset.location(),x,y,w,h,0f,0f,asset.width(),asset.height(),asset.width(),asset.height());
        return true;
    }
    /** Nine-slice preserves the hand-drawn corners and trim as a button is resized. */
    private static void drawNineSlice(GuiGraphics g,Texture t,int x,int y,int w,int h){
        int sw=t.width(),sh=t.height();
        int xs=Math.min(sh/2,sw/4),ys=Math.min(sh/3,sh/2-1);
        int xd=Math.min(Math.min(w/3,Math.max(2,h/4)),Math.max(1,w/2));
        int yd=Math.min(h/3,Math.max(1,h/2));
        int[] sx={0,xs,sw-xs},sy={0,ys,sh-ys};
        int[] sW={xs,sw-2*xs,xs},sH={ys,sh-2*ys,ys};
        int[] dx={x,x+xd,x+w-xd},dy={y,y+yd,y+h-yd};
        int[] dW={xd,w-2*xd,xd},dH={yd,h-2*yd,yd};
        for(int row=0;row<3;row++)for(int col=0;col<3;col++){
            if(dW[col]<1||dH[row]<1||sW[col]<1||sH[row]<1)continue;
            g.blit(t.location(),dx[col],dy[row],dW[col],dH[row],
                (float)sx[col],(float)sy[row],sW[col],sH[row],sw,sh);
        }
    }
}
