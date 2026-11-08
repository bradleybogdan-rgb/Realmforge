package com.bannerclaim;

/** Pure pixel-space hit-testing for Xaero regiment marker selection. */
final class RegimentMapSelectionMath {
    private RegimentMapSelectionMath(){}
    static boolean iconHit(double cursorX,double cursorY,double iconX,double iconY,double radius){
        double dx=iconX-cursorX,dy=iconY-cursorY;
        return dx*dx+dy*dy<=radius*radius;
    }
    static boolean insideBox(double ax,double ay,double bx,double by,double x,double y){
        return x>=Math.min(ax,bx)&&x<=Math.max(ax,bx)
            &&y>=Math.min(ay,by)&&y<=Math.max(ay,by);
    }
}
