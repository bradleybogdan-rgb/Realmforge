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
        Heraldry.Design design=Heraldry.design(heraldry);
        String key=design.id();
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
                    color=overlay(color,fieldColor,alpha(field,x,y));
                    if(division!=null)
                        color=overlay(color,accentColor,alpha(division,x,y));
                    // Match the same 67.5%-width charge used by the world
                    // marker, centered 23% down the pointed standard.
                    int crestW=43,crestTop=22,crestLeft=10,crestH=44;
                    if(x>=crestLeft&&x<crestLeft+crestW
                        &&y>=crestTop&&y<crestTop+crestH) {
                        int sx=Math.min(crest.getWidth()-1,(x-crestLeft)*crest.getWidth()/crestW);
                        int sy=Math.min(crest.getHeight()-1,(y-crestTop)*crest.getHeight()/crestH);
                        color=overlay(color,crestColor,alpha(crest,sx,sy));
                    }
                    if(!"none".equals(design.trim()))
                        color=overlay(color,borderColor,alpha(trim,x,y));
                    result.setPixelRGBA(x,y,toABGR(color));
                }
            }finally{
                field.close();trim.close();crest.close();
                if(division!=null)division.close();
            }
            DynamicTexture texture=new DynamicTexture(result);
            ResourceLocation created=mc.getTextureManager().register(
                "realmforge_regiment_heraldry",texture);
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
    static void clear(){
        Minecraft mc=Minecraft.getInstance();
        for(ResourceLocation id:CACHE.values())mc.getTextureManager().release(id);
        CACHE.clear();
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
    private static int overlay(int base,int tint,int opacity){
        if(opacity==0)return base;
        int oldAlpha=base>>>24;
        int a=opacity+((oldAlpha*(255-opacity)+127)/255);
        if(a<=0)return 0;
        int rb=base>>16&255,gb=base>>8&255,bb=base&255;
        int rt=tint>>16&255,gt=tint>>8&255,bt=tint&255;
        int oldWeight=(oldAlpha*(255-opacity)+127)/255;
        int nr=(rt*opacity+rb*oldWeight)/a;
        int ng=(gt*opacity+gb*oldWeight)/a;
        int nb=(bt*opacity+bb*oldWeight)/a;
        return (a<<24)|(nr<<16)|(ng<<8)|nb;
    }
    private static int toABGR(int argb){
        return (argb&0xFF00FF00)|((argb&255)<<16)|((argb>>>16)&255);
    }
}
