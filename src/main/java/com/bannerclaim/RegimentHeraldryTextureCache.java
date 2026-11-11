package com.bannerclaim;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Render one precomposed, tinted royal standard instead of eight nearly
 * coplanar translucent layers. Layered world quads were z-fighting at range
 * and several Iris shader packs treated their vertex tints incorrectly.
 *
 * Construct only on the client render thread; keep a bounded texture cache.
 * The same texture is usable for normal world depth rendering or the HUD
 * fallback (after the world shader) when Oculus/Iris is loaded.
 */
final class RegimentHeraldryTextureCache {
    private RegimentHeraldryTextureCache(){}
    private static final int WIDTH=64,HEIGHT=96,MAX_CACHE=64;
    private static final Map<String,ResourceLocation> CACHE=new LinkedHashMap<>();
    static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath(
        BannerClaim.MODID,"textures/gui/heraldry_glow.png");

    static ResourceLocation banner(Minecraft mc,String heraldry) {
        return banner(mc,heraldry,256);
    }
    static ResourceLocation banner(Minecraft mc,String heraldry,int resolution) {
        return banner(mc,heraldry,"INFANTRY",resolution);
    }
    static ResourceLocation banner(Minecraft mc,String heraldry,String role){
        return banner(mc,heraldry,role,256);
    }
    static ResourceLocation banner(Minecraft mc,String heraldry,String role,int resolution) {
        if(heraldry!=null&&HeraldryStudioRecipe.isStudioId(heraldry))
            return HeraldryStudioTextureCache.banner(mc,heraldry,resolution);
        Heraldry.Design design=Heraldry.design(heraldry);
        String badge=badge(role);
        String key=design.id()+"|"+badge;
        ResourceLocation known=CACHE.get(key);
        if(known!=null)return known;
        try {
            NativeImage result=new NativeImage(WIDTH,HEIGHT,true);
            NativeImage field=read(mc,"textures/gui/heraldry_field.png");
            NativeImage trim=read(mc,"textures/gui/heraldry_trim.png");
            NativeImage division="plain".equals(design.layout())?null:
                read(mc,"textures/gui/heraldry_"+design.layout()+".png");
            NativeImage crest=read(mc,"textures/entity/banner/"+design.device()+".png");
            try {
                int fieldColor=Heraldry.rgb(design.field());
                int crestColor=Heraldry.rgb(design.charge());
                int borderColor=Heraldry.rgb(design.trim());
                int accentColor="none".equals(design.trim())
                    ?crestColor:borderColor;
                for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++) {
                    int color=0;
                    color=RegimentHeraldryPixels.overlay(color,fieldColor,alpha(field,x,y));
                    if(division!=null)
                        color=RegimentHeraldryPixels.overlay(color,accentColor,alpha(division,x,y));
                    // Match the same 67.5%-width charge used by the world
                    // marker, centered 23% down the pointed standard.
                    int crestW=43,crestTop=22,crestLeft=10,crestH=44;
                    if(x>=crestLeft&&x<crestLeft+crestW
                        &&y>=crestTop&&y<crestTop+crestH) {
                        int sx=Math.min(crest.getWidth()-1,(x-crestLeft)*crest.getWidth()/crestW);
                        int sy=Math.min(crest.getHeight()-1,(y-crestTop)*crest.getHeight()/crestH);
                        color=RegimentHeraldryPixels.overlay(color,crestColor,alpha(crest,sx,sy));
                    }
                    // Role identifier baked into the lower cloth so Iris does
                    // not recolor a separate transparent banner layer.
                    if(alpha(field,x,y)>0 && x>=15&&x<49&&y>=66&&y<85){
                        color=RegimentHeraldryPixels.overlay(color,0xFF16221E,210);
                        int gx=x-20,gy=y-70;
                        if(gx>=0&&gx<24&&gy>=0&&gy<10){
                            int cell=gx/8,px=(gx%8)/2,py=gy/2;
                            if(px<3&&letterPixel(badge.charAt(cell),px,py))
                                color=RegimentHeraldryPixels.overlay(color,0xFFFFE7B4,255);
                        }
                    }
                    if(!"none".equals(design.trim()))
                        color=RegimentHeraldryPixels.overlay(color,borderColor,alpha(trim,x,y));
                    result.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(color));
                }
            }finally{
                field.close();trim.close();crest.close();
                if(division!=null)division.close();
            }
            DynamicTexture texture=new DynamicTexture(result);
            ResourceLocation created=mc.getTextureManager().register(
                "realmforge_regiment_heraldry",texture);
            // Bilinear sampling avoids near/far pixel shimmer as the
            // 64x96 crest shrinks to a handful of screen pixels.
            texture.setFilter(true,false);
            if(CACHE.size()>=MAX_CACHE){
                String eldest=CACHE.keySet().iterator().next();
                mc.getTextureManager().release(CACHE.remove(eldest));
            }
            CACHE.put(key,created);
            return created;
        }catch(IOException|RuntimeException failure){
            BannerClaim.LOGGER.warn("Could not compose royal regiment banner: {}",key,failure);
            return ResourceLocation.fromNamespaceAndPath(
                BannerClaim.MODID,"textures/gui/heraldry_field.png");
        }
    }
    private static String badge(String role){
        String value=role==null?"":role.toUpperCase(java.util.Locale.ROOT);
        return switch(value){
            case "SHIELD","HEAVY" -> "SHD";
            case "PIKE" -> "PIK";
            case "ARCHER","ARCHERS" -> "ARC";
            case "GUNNER","MATCHLOCK" -> "GUN";
            case "CAVALRY" -> "CAV";
            case "ARTILLERY" -> "ART";
            case "SPECIAL","ELITE" -> "ELI";
            default -> "INF";
        };
    }
    private static boolean letterPixel(char c,int x,int y){
        int bits=switch(c){
            case 'A' -> 0b010_101_111_101_101;
            case 'C' -> 0b011_100_100_100_011;
            case 'D' -> 0b110_101_101_101_110;
            case 'E' -> 0b111_100_110_100_111;
            case 'F' -> 0b111_100_110_100_100;
            case 'G' -> 0b011_100_101_101_011;
            case 'H' -> 0b101_101_111_101_101;
            case 'I' -> 0b111_010_010_010_111;
            case 'K' -> 0b101_101_110_101_101;
            case 'L' -> 0b100_100_100_100_111;
            case 'N' -> 0b101_111_111_111_101;
            case 'P' -> 0b110_101_110_100_100;
            case 'R' -> 0b110_101_110_101_101;
            case 'S' -> 0b011_100_010_001_110;
            case 'T' -> 0b111_010_010_010_010;
            case 'U' -> 0b101_101_101_101_111;
            case 'V' -> 0b101_101_101_101_010;
            default -> 0b111_111_111_111_111;
        };
        return (bits & (1<<(14-y*3-x)))!=0;
    }
    static void clear(){
        Minecraft mc=Minecraft.getInstance();
        for(ResourceLocation id:CACHE.values())mc.getTextureManager().release(id);
        CACHE.clear();
        HeraldryStudioTextureCache.clear();
    }
    private static NativeImage read(Minecraft mc,String path)throws IOException{
        ResourceLocation location=ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,path);
        var resource=mc.getResourceManager().getResource(location)
            .orElseThrow(()->new IOException("Missing heraldry mask "+location));
        try(var input=resource.open()){return NativeImage.read(input);}
    }
    private static int alpha(NativeImage img,int x,int y){
        return img.getPixelRGBA(x,y)>>>24;
    }

}
