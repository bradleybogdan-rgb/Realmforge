package com.bannerclaim;

/** Pixel-space geometry shared by the normal and Iris-safe regiment standards.
 * This class has no Minecraft dependencies so it can be regression tested with javac. */
final class RegimentBannerGeometry {
    private RegimentBannerGeometry(){}
    static final int CLOTH_W=256, CLOTH_H=384;
    static final int STUDIO_PAD_X=96, STUDIO_PAD_TOP=112, STUDIO_PAD_BOTTOM=8;
    static final int STUDIO_W=CLOTH_W+2*STUDIO_PAD_X;
    static final int STUDIO_H=CLOTH_H+STUDIO_PAD_TOP+STUDIO_PAD_BOTTOM;
    static final float HEIGHT=55.5f; // quad local units, not pixels
    static final float WORLD_SCALE=.045f;
    static final float LIFT=4f;
    static float halfWidth(boolean studio){
        // The padded studio image is NOT 2:3; the cloth within it is.
        return HEIGHT*(studio?STUDIO_W/(float)STUDIO_H:64f/96f)/2f;
    }
    static boolean inside(String shape,double x,double y){
        if(x<0||x>1||y<0||y>1)return false;
        return switch(shape){
            case "pointed" -> y<=0.79+0.21*(1-Math.abs(2*x-1));
            case "swallowtail" -> y<=0.79+0.21*Math.abs(2*x-1);
            case "double_tail" -> y<=0.79+0.21*Math.max(0,Math.abs(Math.sin(x*Math.PI*2)));
            case "pennant" -> x<=(1-0.44*y) && x>=0.44*y;
            case "kite" -> y<=.66+.34*(1-Math.abs(2*x-1));
            case "gonfalon" -> y<=.83+.17*Math.abs(Math.cos(3*Math.PI*x));
            case "war_standard" -> y<= (x<.2?.78+1.1*x:x<.5?1-.2*(x-.2)/.3:x<.8?.8+.2*(x-.5)/.3:1-.22*(x-.8)/.2);
            case "rounded" -> y<=.83+.17*Math.sqrt(Math.max(0,1-Math.pow(2*x-1,2)));
            default -> true;
        };
    }
    /** UV of the outer fabric edge at a given cloth height. Returns the
     * left/right edge in the full composited texture (not its cropped cloth).
     * Works with pointed, pennant, kite, split-tail and square masks. */
    static float[] edgeUv(boolean studio,String shape,double clothY){
        int first=-1,last=-1;
        for(int i=0;i<=512;i++){
            if(inside(shape,i/512.0,clothY)){
                if(first<0)first=i;
                last=i;
            }
        }
        if(first<0)return null;
        float left=first/512f,right=last/512f;
        if(studio)return new float[]{
            (STUDIO_PAD_X+left*CLOTH_W)/STUDIO_W,
            (STUDIO_PAD_X+right*CLOTH_W)/STUDIO_W,
            (float)((STUDIO_PAD_TOP+clothY*CLOTH_H)/STUDIO_H)};
        return new float[]{left,right,(float)clothY};
    }
}
