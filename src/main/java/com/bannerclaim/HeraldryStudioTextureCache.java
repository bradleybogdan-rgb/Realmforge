package com.bannerclaim;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** One textured quad per standard. Compositing happens only when a recipe is
 * added/changed; rendering does NOT rebuild layers each frame. */
final class HeraldryStudioTextureCache {
    private HeraldryStudioTextureCache(){}
    private static final int W=HeraldryStudioRecipe.CANVAS_WIDTH,H=HeraldryStudioRecipe.CANVAS_HEIGHT;
    // The cloth remains a 256×384 authoring surface. Extra transparent space
    // in the runtime quad lets rods and finials exceed the cloth boundaries.
    private static final int PAD_X=RegimentBannerGeometry.STUDIO_PAD_X;
    private static final int PAD_TOP=RegimentBannerGeometry.STUDIO_PAD_TOP;
    private static final int PAD_BOTTOM=RegimentBannerGeometry.STUDIO_PAD_BOTTOM;
    static final int TEX_W=RegimentBannerGeometry.STUDIO_W,TEX_H=RegimentBannerGeometry.STUDIO_H;
    private static final int LIMIT=48;
    private static final Map<String,ResourceLocation> WORLD=new LinkedHashMap<>();
    private static final Map<String,NativeImage> ASSETS=new HashMap<>();
    private static ResourceLocation preview;

    static ResourceLocation banner(Minecraft mc,String key,int resolution){
        int lod=resolution<=64?64:resolution<=128?128:256;
        String cacheKey=key+"/"+lod;
        ResourceLocation cached=WORLD.get(cacheKey);if(cached!=null)return cached;
        HeraldryStudioRecipe.Recipe recipe=HeraldryStudioRecipe.decode(key);
        if(recipe==null)return ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"textures/gui/heraldry_field.png");
        ResourceLocation made=register(mc,recipe,lod);
        if(WORLD.size()>=LIMIT){
            String oldest=WORLD.keySet().iterator().next();
            mc.getTextureManager().release(WORLD.remove(oldest));
        }
        WORLD.put(cacheKey,made);
        return made;
    }
    static ResourceLocation preview(Minecraft mc,HeraldryStudioRecipe.Recipe recipe){
        if(preview!=null)mc.getTextureManager().release(preview);
        preview=register(mc,recipe,256);return preview;
    }
    static void clearPreview(){
        if(preview!=null){Minecraft.getInstance().getTextureManager().release(preview);preview=null;}
    }
    static void clear(){
        Minecraft mc=Minecraft.getInstance();clearPreview();
        for(ResourceLocation location:WORLD.values())mc.getTextureManager().release(location);
        WORLD.clear();
        for(NativeImage img:ASSETS.values())img.close();
        ASSETS.clear();
    }
    private static ResourceLocation register(Minecraft mc,HeraldryStudioRecipe.Recipe recipe,int resolution){
        NativeImage img=compose(mc,recipe);
        if(resolution<W){
            NativeImage reduced=reduce(img,resolution*TEX_W/W,resolution*TEX_H/W);
            img.close();img=reduced;
        }
        DynamicTexture texture=new DynamicTexture(img);
        ResourceLocation id=mc.getTextureManager().register("realmforge_heraldry_studio",texture);
        texture.setFilter(true,false);
        return id;
    }
    /** Premultiplied area filtering creates stable 128px and 64px LODs; it
     * avoids the distant high-frequency flicker of a detailed 256px charge. */
    private static NativeImage reduce(NativeImage source,int targetW,int targetH){
        NativeImage out=new NativeImage(targetW,targetH,true);
        int stride=source.getWidth()/targetW,strideY=source.getHeight()/targetH;
        for(int y=0;y<targetH;y++)for(int x=0;x<targetW;x++){
            long a=0,r=0,g=0,b=0;
            for(int dy=0;dy<strideY;dy++)for(int dx=0;dx<stride;dx++){
                int abgr=source.getPixelRGBA(x*stride+dx,y*strideY+dy);
                int argb=RegimentHeraldryPixels.nativeAbgr(abgr);
                int alpha=argb>>>24;a+=alpha;
                r+=((argb>>16)&255)*alpha;g+=((argb>>8)&255)*alpha;b+=(argb&255)*alpha;
            }
            int samples=stride*strideY;
            int alpha=(int)(a/samples);
            int red=a==0?0:(int)(r/a),green=a==0?0:(int)(g/a),blue=a==0?0:(int)(b/a);
            out.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(
                (alpha<<24)|(red<<16)|(green<<8)|blue));
        }
        return out;
    }
    private static NativeImage asset(Minecraft mc,String kind,String name){
        String path="textures/heraldry_studio/"+kind+"/"+name+".png";
        NativeImage found=ASSETS.get(path);if(found!=null)return found;
        try{
            var location=ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,path);
            var resource=mc.getResourceManager().getResource(location)
                .orElseThrow(()->new IOException("Asset not present: "+location));
            try(var stream=resource.open()){found=NativeImage.read(stream);}
            ASSETS.put(path,found);return found;
        }catch(IOException|RuntimeException failure){
            BannerClaim.LOGGER.warn("Heraldry layer texture unavailable: {}",path,failure);
            throw new IllegalStateException("Missing heraldry asset: "+path,failure);
        }
    }
    private static int alpha(NativeImage n,int x,int y){return n.getPixelRGBA(x,y)>>>24;}
    private static int rgb(NativeImage n,int x,int y){return RegimentHeraldryPixels.nativeAbgr(n.getPixelRGBA(x,y))&0xFFFFFF;}
    private static int shade(int color,int luminance,boolean metal){
        // Recolor the *material*, not its alpha silhouette. Embroidery keeps
        // highlight/shadow variation even with arbitrary RGB or hue selection.
        double factor=(metal?0.36:0.60)+(metal?1.10:0.70)*luminance/255.0;
        int r=(int)Math.min(255,((color>>16)&255)*factor);
        int g=(int)Math.min(255,((color>>8)&255)*factor);
        int b=(int)Math.min(255,(color&255)*factor);
        return (r<<16)|(g<<8)|b;
    }
    /** Keep engraved highlights, depth and a trace of gemstone color while
     * changing the base embroidery hue. Matching math is used in the Web Ledger. */
    private static int shadeMaterial(int tint,int rgb){
        double lum=luminance(rgb)/255.0;
        double mean=(((rgb>>16)&255)+((rgb>>8)&255)+(rgb&255))/3.0;
        double factor=0.29+1.25*lum,sparkle=Math.max(0,lum*255-185)*.18;
        int r=clamp((((tint>>16)&255)*factor)+.20*(((rgb>>16)&255)-mean)+sparkle);
        int g=clamp((((tint>>8)&255)*factor)+.20*(((rgb>>8)&255)-mean)+sparkle);
        int b=clamp(((tint&255)*factor)+.20*((rgb&255)-mean)+sparkle);
        return r<<16|g<<8|b;
    }
    private static int clamp(double n){return (int)Math.max(0,Math.min(255,n));}
    private static int hash(int x,int y){int z=x*0x45d9f3b^y*0x119de1f3^0x27439b1;
        z=(z^(z>>>16))*0x45d9f3b;return z^(z>>>15);}
    /** Deterministic baked material highlights. This does not claim physical PBR/specular shaders. */
    private static int finishColor(int rgb,int light,String finish,int sheen,int x,int y){
        double variance=Math.sin((x+y*.15)*.20)*.5+.5;
        double effect=switch(finish){
            case "metallic" -> (.76+.48*variance)*(1+.22*sheen/100.0);
            case "wooden" -> .85+.19*Math.sin(x*.08+y*.024);
            case "linen" -> .91+.12*((hash(x,y)&255)/255.0);
            case "embroidered" -> .94+.13*variance;
            case "worn" -> .70+.23*((hash(x,y)&255)/255.0);
            case "scratched" -> ((x+y*4)%37<2)?1.18:.88;
            case "tattered" -> .74+.23*variance;
            case "scorched" -> .54+.17*variance;
            case "patched" -> (x/30+y/35)%3==0?.75:.96;
            default -> .92+.12*variance;
        };
        return clamp(((rgb>>16)&255)*effect)<<16
            |clamp(((rgb>>8)&255)*effect)<<8|clamp((rgb&255)*effect);
    }
    /** 0 is visibly matte, 100 adds directional cloth highlights. */
    static int fabricSheen(int rgb,int x,int y,int sheen){
        double strength=sheen/100.0;
        double spec=Math.max(0,Math.sin(x*.027+y*.011+Math.sin(y*.013)*.8));
        double broad=.5+.5*Math.sin(x*.019+y*.006);
        double factor=1-strength*.12+strength*(.16*broad+.60*spec*spec*spec);
        return clamp((rgb>>16&255)*factor)<<16|
            clamp((rgb>>8&255)*factor)<<8|clamp((rgb&255)*factor);
    }
    private static int luminance(int rgb){return ((rgb>>16)&255)*3/10+((rgb>>8)&255)*6/10+(rgb&255)/10;}
    private static boolean inside(String shape,double x,double y){
        return RegimentBannerGeometry.inside(shape,x,y);
    }
    private static boolean drawing(String id,double u,double v){
        if(Math.abs(u)>.5||Math.abs(v)>.5)return false;
        return switch(id){
            case "rectangle" -> true;
            case "circle","roundel" -> u*u*4+v*v*4<=1;
            case "diamond" -> Math.abs(u)+Math.abs(v)<.5;
            case "triangle" -> v>=2*Math.abs(u)-.5;
            case "horizontal_stripe" -> Math.abs(v)<.13;
            case "vertical_stripe" -> Math.abs(u)<.13;
            case "diagonal_band" -> Math.abs(u-v)<.17;
            case "cross" -> Math.abs(u)<.105||Math.abs(v)<.105;
            case "chevron" -> Math.abs(v-(Math.abs(u)*.95-.23))<.09;
            case "quartered" -> (u<0&&v<0)||(u>0&&v>0);
            case "half_vertical" -> u<0;
            case "half_horizontal" -> v<0;
            case "stripe_pair" -> (Math.abs(v-.23)<.09||Math.abs(v+.23)<.09);
            case "saltire" -> Math.abs(u-v)<.10||Math.abs(u+v)<.10;
            case "canton" -> u<-.06&&v<-.06;
            case "hexagon" -> Math.abs(u)+Math.abs(v)*.65<.51;
            case "octagon" -> Math.max(Math.abs(u),Math.abs(v))+.42*Math.min(Math.abs(u),Math.abs(v))<.59;
            case "shield_plate" -> v<.25&&Math.abs(u)<.42||v>=.25&&Math.abs(u)<(.42-v*.62);
            case "heart" -> Math.pow(u*u+v*v-.10,3)-u*u*Math.pow(-v,3)<0;
            case "annulus" -> {double d=u*u+v*v;yield d>.075&&d<.24;}
            case "arch" -> Math.abs(u)<.40&&v>.05||v<=.05&&u*u+Math.pow(v-.08,2)<.16;
            case "scallop" -> Math.abs(u)<.47&&Math.abs(v)<(.33+.09*Math.cos(u*30));
            case "sun_disk" -> u*u+v*v<.18||Math.abs(Math.atan2(v,u)%(Math.PI/4))<.07;
            case "crescent" -> u*u+v*v<.24&&Math.pow(u-.17,2)+Math.pow(v+.09,2)>.19;
            case "ribbon" -> Math.abs(v)<.12&&Math.abs(u)<.5;
            case "shield_cross" -> Math.abs(u)<.13&&Math.abs(v)<.48||Math.abs(v)<.13&&Math.abs(u)<.45;
            case "star_six" -> Math.abs(u)+.4*Math.abs(v)<.40||Math.abs(v)+.4*Math.abs(u)<.40;
            case "star_eight" -> Math.abs(u)<.11||Math.abs(v)<.11||Math.abs(u-v)<.13||Math.abs(u+v)<.13;
            case "arrow" -> v<.1&&Math.abs(u)<.1||v>=.1&&Math.abs(u)<(.50-v);
            case "wedge" -> Math.abs(u)<.48&&v>Math.abs(u)-.5;
            case "bar_pair" -> Math.abs(u-.23)<.09||Math.abs(u+.23)<.09;
            default -> false;
        };
    }
    static NativeImage compose(Minecraft mc,HeraldryStudioRecipe.Recipe recipe){
        NativeImage out=new NativeImage(W,H,true);
        NativeImage cloth=asset(mc,"fabric",recipe.fabric());
        HeraldryStudioRecipe.Material surface=recipe.material();
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            double u=(x+0.5)/(double)W,v=(y+0.5)/(double)H;
            int argb=0;
            if(inside(recipe.shape(),u,v)){
                int sx=Math.min(cloth.getWidth()-1,x*cloth.getWidth()/W);
                int sy=Math.min(cloth.getHeight()-1,y*cloth.getHeight()/H);
                int luminous=luminance(rgb(cloth,sx,sy));
                int value=shade(recipe.fieldColor(),luminous,false);
                value=finishColor(value,luminous,surface.finish(),surface.sheen(),x,y);
                value=fabricSheen(value,x,y,surface.sheen());
                argb=0xFF000000|value;
            }
            out.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(argb));
        }
        for(HeraldryStudioRecipe.Layer layer:recipe.layers()){
            if(!layer.visible())continue;
            NativeImage stamp=layer.kind()==HeraldryStudioRecipe.STAMP?asset(mc,"stamps",layer.asset())
                :layer.kind()==HeraldryStudioRecipe.TRIM_STRIP?asset(mc,"trim_strips",layer.asset()):null;
            double a=Math.toRadians(layer.angle()),cos=Math.cos(a),sin=Math.sin(a);
            double w=layer.width()/1000.0,h=layer.height()/1000.0;
            double cx=layer.x()/1000.0,cy=layer.y()/1000.0;
            // Only visit the bounding rectangle of this transformed layer.
            double boxW=(Math.abs(cos)*w+Math.abs(sin)*h)/2;
            double boxH=(Math.abs(sin)*w+Math.abs(cos)*h)/2;
            int minX=Math.max(0,(int)Math.floor((cx-boxW)*W));
            int maxX=Math.min(W,(int)Math.ceil((cx+boxW)*W));
            int minY=Math.max(0,(int)Math.floor((cy-boxH)*H));
            int maxY=Math.min(H,(int)Math.ceil((cy+boxH)*H));
            for(int y=minY;y<maxY;y++)for(int x=minX;x<maxX;x++){
                double u=(x+0.5)/(double)W,v=(y+0.5)/(double)H;
                if(!inside(recipe.shape(),u,v))continue;
                double dx=u-cx,dy=v-cy;
                double lu=(dx*cos+dy*sin)/w,lv=(-dx*sin+dy*cos)/h;
                double xx=(layer.flipX()?-lu:lu)+.5,yy=lv+.5;
                if(xx<0||xx>=1||yy<0||yy>=1)continue;
                int opacity=255,lightness=170,sourceRgb=0xAAAAAA;
                if(stamp!=null){
                    int px=Math.min(stamp.getWidth()-1,(int)(xx*stamp.getWidth()));
                    int py=Math.min(stamp.getHeight()-1,(int)(yy*stamp.getHeight()));
                    opacity=alpha(stamp,px,py);if(opacity==0)continue;
                    sourceRgb=rgb(stamp,px,py);lightness=luminance(sourceRgb);
                }else if(!drawing(layer.asset(),layer.flipX()?-lu:lu,lv))continue;
                int pos=RegimentHeraldryPixels.nativeAbgr(out.getPixelRGBA(x,y));
                int paint=stamp!=null && layer.asset().startsWith("atelier_")
                    ?sourceRgb // preserve all approved red, green, blue & metal materials
                    :stamp!=null?shadeMaterial(layer.color(),sourceRgb):shade(layer.color(),lightness,false);
                paint=finishColor(paint,lightness,layer.finish(),75,x,y);
                opacity=opacity*layer.opacity()/100;
                out.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(
                    RegimentHeraldryPixels.overlay(pos,paint,opacity)));
            }
        }
        if(!recipe.trim().equals("none")){
            NativeImage trimDetail=asset(mc,"trim",recipe.trim());
            int thickness=switch(recipe.trim()){
                case "royal"->9;case "gothic"->8;case "military"->7;default->4;
            };
            for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                double u=(x+.5)/(double)W,v=(y+.5)/(double)H;
                if(!inside(recipe.shape(),u,v))continue;
                boolean border=false;
                for(int d=-thickness;d<=thickness;d+=thickness){
                    if(!inside(recipe.shape(),u+d/(double)W,v) || !inside(recipe.shape(),u,v+d/(double)H)){
                        border=true;break;
                    }
                }
                // Ornamental trim also adds small mirrored fabric details.
                int tX=Math.min(trimDetail.getWidth()-1,x*trimDetail.getWidth()/W);
                int tY=Math.min(trimDetail.getHeight()-1,y*trimDetail.getHeight()/H);
                int extra=alpha(trimDetail,tX,tY);
                int opacity=border?220:extra;
                if(opacity==0)continue;
                int pos=RegimentHeraldryPixels.nativeAbgr(out.getPixelRGBA(x,y));
                int lum=luminance(rgb(trimDetail,tX,tY));
                int paint=shade(recipe.trimColor(),border?225:lum,true);
                out.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(
                    RegimentHeraldryPixels.overlay(pos,paint,opacity)));
            }
        }
        // Real transparent holes affect the cloth AND everything sewn on it;
        // hardware remains separate and unaffected by cloth damage or fading.
        NativeImage damage=surface.damage().equals("none")?null:asset(mc,"damage",surface.damage());
        NativeImage soot=surface.damage().equals("burned")?asset(mc,"damage","burn_scorch"):null;
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            int original=RegimentHeraldryPixels.nativeAbgr(out.getPixelRGBA(x,y));
            int a=original>>>24;if(a==0)continue;
            int grain=hash(x,y),cut=0;
            int sx=damage==null?0:Math.min(damage.getWidth()-1,x*damage.getWidth()/W);
            int sy=damage==null?0:Math.min(damage.getHeight()-1,y*damage.getHeight()/H);
            if(soot!=null&&surface.wear()>0){
                int px=Math.min(soot.getWidth()-1,x*soot.getWidth()/W);
                int py=Math.min(soot.getHeight()-1,y*soot.getHeight()/H);
                int charAlpha=alpha(soot,px,py)*surface.wear()/100;
                if(charAlpha>0)original=RegimentHeraldryPixels.overlay(original,0x24130D,charAlpha);
            }
            if(damage!=null&&surface.wear()>0){
                int threshold=Math.max(10,255-(int)(surface.wear()*2.5));
                // Binary cutouts: an opened hole is fully transparent at every wear level.
                if(alpha(damage,sx,sy)>threshold)cut=255;
            }
            if(surface.finish().equals("tattered")||surface.finish().equals("scorched")){
                int scuff=(grain>>>10)&255;
                if(scuff<surface.wear()/5)cut=255;
            }
            int outAlpha=(a*(255-cut)/255)*surface.opacity()/100;
            out.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(
                (outAlpha<<24)|(original&0xFFFFFF)));
        }
        // Apply weather layers AFTER the holes, preserving all true zero-alpha
        // pixels. These are deterministic PNG masks shared with the Web Ledger.
        weather(mc,out,surface);
        // Real punched holes under the three new metal grommet sets.
        // Keep these aligned with the browser editor's hanger atlas.
        if(hasGrommetHoles(recipe.hardware().hanger())){
            for(int y=0;y<20;y++)for(int x=0;x<W;x++){
                boolean hole=false;
                for(double cx:new double[]{-2+(W+4)/6.0,W/2.0,-2+(W+4)*5.0/6.0}){
                    double dx=(x+.5-cx)/4.4,dy=(y+.5-13.0)/5.0;
                    if(dx*dx+dy*dy<1){hole=true;break;}
                }
                if(hole)out.setPixelRGBA(x,y,0);
            }
        }
        NativeImage full=new NativeImage(TEX_W,TEX_H,true);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++)
            full.setPixelRGBA(x+PAD_X,y+PAD_TOP,out.getPixelRGBA(x,y));
        out.close();
        applyHardware(mc,full,recipe.hardware());
        applyRecolors(full,recipe.recolors());
        return full;
    }
    /** Save-time color correction of the ENTIRE finished banner, including
     * hardware. Rectangles and ellipses are authored in cloth-local coords. */
    private static void applyRecolors(NativeImage full,java.util.List<HeraldryStudioRecipe.Recolor> rules){
        if(rules.isEmpty())return;
        for(int y=0;y<full.getHeight();y++)for(int x=0;x<full.getWidth();x++){
            int pixel=RegimentHeraldryPixels.nativeAbgr(full.getPixelRGBA(x,y));
            int alpha=pixel>>>24;if(alpha==0)continue;
            int rgb=pixel&0xFFFFFF;
            double rx=(x-PAD_X)*1000.0/W,ry=(y-PAD_TOP)*1000.0/H;
            for(var rule:rules){
                double region=HeraldryColorReplace.region(rx,ry,rule.region(),
                    rule.x0(),rule.y0(),rule.x1(),rule.y1(),rule.regionFeather());
                if(region<=0)continue;
                rgb=HeraldryColorReplace.applyRgb(rgb,rule.sourceColor(),rule.targetColor(),
                    rule.tolerance(),rule.softness(),rule.preserve(),region);
            }
            full.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr((alpha<<24)|rgb));
        }
    }

    private static void weather(Minecraft mc,NativeImage canvas,HeraldryStudioRecipe.Material surface){
        String[] kinds={"dirt","snow","wet"};
        int[] amounts={surface.dirt(),surface.snow(),surface.wet()};
        for(int k=0;k<kinds.length;k++){
            if(amounts[k]<=0)continue;
            NativeImage pattern=asset(mc,"effects",kinds[k]);
            double amount=amounts[k]/100.0*(k==2?.72:.92);
            for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                int old=RegimentHeraldryPixels.nativeAbgr(canvas.getPixelRGBA(x,y));
                if((old>>>24)==0)continue;
                int px=x*pattern.getWidth()/W,py=y*pattern.getHeight()/H;
                int a=(int)(alpha(pattern,px,py)*amount);
                if(a==0)continue;
                int source=rgb(pattern,px,py);
                // Wetness saturates & darkens without painting a solid layer;
                // the other overlays blend via source-atop, preserving alpha.
                int value=k==2 ? (clamp((old>>16&255)*(.97-.33*a/255.))<<16
                    |clamp((old>>8&255)*(.99-.31*a/255.))<<8
                    |clamp((old&255)*(1.01-.28*a/255.))) :
                    (RegimentHeraldryPixels.overlay(old,source,a)&0xFFFFFF);
                canvas.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr((old&0xFF000000)|value));
            }
        }
    }

    static boolean hasGrommetHoles(String hanger){
        return hanger.equals("rings")||hanger.equals("bronze_grommets")
            ||hanger.equals("silver_grommets")||hanger.equals("black_iron_grommets");
    }

    /** Hardware is painted outside the clipped cloth, but still uses a single
     * world quad: no additional translucent draw calls, and no z-fighting.
     * Finials are face-on 2D, not 3D models. */
    private static void applyHardware(Minecraft mc,NativeImage canvas,HeraldryStudioRecipe.Hardware hw){
        int rodWidth=(W+128)*hw.poleWidth()/100;
        int rodHeight=70*hw.poleThickness()/100;
        int rodLeft=PAD_X+W/2-rodWidth/2+hw.poleOffsetX();
        int rodTop=PAD_TOP-37+(70-rodHeight)/2+hw.poleOffsetY();
        if(!hw.pole().equals("none")){
            drawHardware(mc,canvas,"poles",hw.pole(),rodLeft,rodTop,rodWidth,rodHeight,hw.poleColor());
            drawHardware(mc,canvas,"braces","caps",rodLeft,rodTop,rodWidth,rodHeight,hw.metalColor());
        }
        if(!hw.hanger().equals("none")){
            drawHardware(mc,canvas,"hangers",hw.hanger(),PAD_X-2+hw.poleOffsetX(),
                PAD_TOP-13+hw.poleOffsetY(),W+4,64,hw.hangerColor());
        }
        if(!hw.finial().equals("none")){
            int size=72*hw.scale()/100;
            int center=PAD_X+W/2+hw.offsetX()+hw.poleOffsetX();
            int top=PAD_TOP-36-size/2+hw.offsetY()+hw.poleOffsetY();
            if(hw.placement().equals("center")||hw.placement().equals("both_ends"))
                drawHardware(mc,canvas,"finials",hw.finial(),center-size/2,top,size,size,hw.finialColor());
            if(hw.placement().equals("both_ends")||hw.placement().equals("left_end"))
                drawHardware(mc,canvas,"finials",hw.finial(),PAD_X-46+hw.offsetX()+hw.poleOffsetX()-size/2,top,size,size,hw.finialColor());
            if(hw.placement().equals("both_ends")||hw.placement().equals("right_end"))
                drawHardware(mc,canvas,"finials",hw.finial(),PAD_X+W+46+hw.offsetX()+hw.poleOffsetX()-size/2,top,size,size,hw.finialColor());
        }
    }
    private static void drawHardware(Minecraft mc,NativeImage canvas,String type,String name,
                                     int left,int top,int width,int height,int tint){
        NativeImage source=asset(mc,"hardware/"+type,name);
        int startX=Math.max(0,left),startY=Math.max(0,top),endX=Math.min(canvas.getWidth(),left+width),endY=Math.min(canvas.getHeight(),top+height);
        for(int y=startY;y<endY;y++)for(int x=startX;x<endX;x++){
            int sx=Math.min(source.getWidth()-1,(x-left)*source.getWidth()/width);
            int sy=Math.min(source.getHeight()-1,(y-top)*source.getHeight()/height);
            int a=alpha(source,sx,sy);if(a==0)continue;
            int pos=RegimentHeraldryPixels.nativeAbgr(canvas.getPixelRGBA(x,y));
            int value=shadeMaterial(tint,rgb(source,sx,sy));
            canvas.setPixelRGBA(x,y,RegimentHeraldryPixels.nativeAbgr(
                RegimentHeraldryPixels.overlay(pos,value,a)));
        }
    }
}
