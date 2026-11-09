package com.bannerclaim;

/** Pure pixel-space hit-testing for Xaero regiment marker selection. */
final class RegimentMapSelectionMath {
    private RegimentMapSelectionMath(){}
    static boolean labelHit(double cursorX,double cursorY,
            int left,int top,int right,int bottom,int padding){
        return cursorX>=left-padding&&cursorX<=right+padding
            &&cursorY>=top-padding&&cursorY<=bottom+padding;
    }
    /** A selection box may overlap an elongated label without covering its anchor. */
    static boolean labelOverlaps(double ax,double ay,double bx,double by,
            int left,int top,int right,int bottom){
        return right>=Math.min(ax,bx)&&left<=Math.max(ax,bx)
            &&bottom>=Math.min(ay,by)&&top<=Math.max(ay,by);
    }
    static boolean iconHit(double cursorX,double cursorY,double iconX,double iconY,double radius){
        double dx=iconX-cursorX,dy=iconY-cursorY;
        return dx*dx+dy*dy<=radius*radius;
    }
    static boolean insideBox(double ax,double ay,double bx,double by,double x,double y){
        return x>=Math.min(ax,bx)&&x<=Math.max(ax,bx)
            &&y>=Math.min(ay,by)&&y<=Math.max(ay,by);
    }
}
