package com.bannerclaim;

/** Pure Java RGB recolor math, shared by the validated banner texture renderer.
 * No new source PNGs, network textures or per-frame material uploads. */
final class HeraldryColorReplace {
    private HeraldryColorReplace(){}
    static double clamp01(double n){return Math.max(0,Math.min(1,n));}
    static int clamp255(double n){return (int)Math.max(0,Math.min(255,Math.round(n)));}
    /** RGB-distance is scaled into the intuitive 0..255 tolerance range. */
    static double similarity(int pixel,int reference,int tolerance,int softness){
        int dr=(pixel>>16&255)-(reference>>16&255);
        int dg=(pixel>>8&255)-(reference>>8&255);
        int db=(pixel&255)-(reference&255);
        double diff=Math.sqrt((dr*dr+dg*dg+db*db)/3.0);
        if(diff<=tolerance)return 1;
        return softness==0?0:clamp01(1-(diff-tolerance)/softness);
    }
    static double region(double rx,double ry,String shape,
                         int x0,int y0,int x1,int y1,int feather){
        if(shape.equals("all"))return 1;
        if(rx<x0||rx>x1||ry<y0||ry>y1)return 0;
        if(shape.equals("rectangle")){
            if(feather==0)return 1;
            double edge=Math.min(Math.min((rx-x0)*256/1000.,(x1-rx)*256/1000.),
                Math.min((ry-y0)*384/1000.,(y1-ry)*384/1000.));
            return clamp01(edge/feather);
        }
        double ux=(rx-(x0+x1)/2.0)/((x1-x0)/2.0);
        double uy=(ry-(y0+y1)/2.0)/((y1-y0)/2.0);
        double radius=Math.hypot(ux,uy);
        if(radius>=1)return 0;
        if(feather==0)return 1;
        double minorRadius=Math.min((x1-x0)*256/2000.0,(y1-y0)*384/2000.0);
        return clamp01((1-radius)*minorRadius/feather);
    }
    /** Preserve local luminance detail (metal relief, embroidery shadows).
     * The stored source color is never overwritten by successive samples. */
    static int applyRgb(int pixel,int source,int target,int tolerance,int softness,int preserve,double region){
        double weight=similarity(pixel,source,tolerance,softness)*clamp01(region);
        if(weight<=0)return pixel;
        double brightness=((pixel>>16&255)*.3+(pixel>>8&255)*.59+(pixel&255)*.11)
            -((source>>16&255)*.3+(source>>8&255)*.59+(source&255)*.11);
        double detail=brightness*preserve/100.;
        int r=clamp255((pixel>>16&255)*(1-weight)+clamp255((target>>16&255)+detail)*weight);
        int g=clamp255((pixel>>8&255)*(1-weight)+clamp255((target>>8&255)+detail)*weight);
        int b=clamp255((pixel&255)*(1-weight)+clamp255((target&255)+detail)*weight);
        return (r<<16)|(g<<8)|b;
    }
}
