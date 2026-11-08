package com.bannerclaim;

/** sRGB alpha compositor for one heraldic banner texture.
 * Input color is ARGB; native Minecraft NativeImage pixels use ABGR.
 * This class is pure Java so its output can be checked without Minecraft. */
final class RegimentHeraldryPixels {
    private RegimentHeraldryPixels(){}
    static int overlay(int base,int tint,int opacity){
        if(opacity<=0)return base;
        opacity=Math.min(255,opacity);
        int oldAlpha=base>>>24;
        int alpha=opacity+((oldAlpha*(255-opacity)+127)/255);
        if(alpha<=0)return 0;
        int oldWeight=(oldAlpha*(255-opacity)+127)/255;
        int r=((tint>>16&255)*opacity+(base>>16&255)*oldWeight)/alpha;
        int g=((tint>>8&255)*opacity+(base>>8&255)*oldWeight)/alpha;
        int b=((tint&255)*opacity+(base&255)*oldWeight)/alpha;
        return (alpha<<24)|(r<<16)|(g<<8)|b;
    }
    static int nativeAbgr(int argb){
        return (argb&0xFF00FF00)|((argb&255)<<16)|((argb>>>16)&255);
    }
}
