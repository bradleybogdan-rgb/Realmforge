package com.bannerclaim;

/** Physical claim dimensions, not a measure of income or population. */
public final class HoldingFootprintPolicy {
    public static final int BASE=9, MAX=20;
    public static final int LANDSCAPE_MARGIN=16;
    private HoldingFootprintPolicy() {}
    public static int maxForFort(int fortLevel){
        return switch(Math.max(0,Math.min(3,fortLevel))){case 0->BASE;case 1->12;case 2->16;default->MAX;};
    }
    /** Older saved territories keep their original architectural progression. */
    public static int visualTier(int width,boolean legacy){
        if(legacy)return width>=12?4:width>=9?3:width>=6?2:1;
        return width>=MAX?4:width>=16?3:width>=12?2:1;
    }
    /** Equivalent pre-expansion military width: no new passive power from physical scale. */
    public static int militaryRank(int width,boolean legacy){
        if(legacy)return Math.max(3,Math.min(12,width));
        if(width<=BASE)return 3;
        if(width<=12)return 3+width-BASE;
        if(width<=16)return 6+(width-12)*3/4;
        return Math.min(12,9+(width-16)*3/4);
    }
    public static int upgradeRank(int next,boolean legacy){
        if(next<4||next>MAX)throw new IllegalArgumentException("Next holding width must be 4..20");
        return Math.max(4,militaryRank(next,legacy));
    }
    public static int expansionPrice(int next,boolean legacy){
        int rank=upgradeRank(next,legacy);
        return 40+10*rank+5*rank*rank;
    }
    public static int expansionGrowth(int next,boolean legacy){
        int n=upgradeRank(next,legacy)-3;
        return 8+n*4+n*n/2;
    }
    public static boolean canExpandTo(int width,int next,int fortLevel){
        return next>width&&next>=4&&next<=maxForFort(fortLevel);
    }
    /** Test the whole bounding rectangle, not the entrance or banner anchor. */
    public static boolean fitsWithMargin(int width,int xSize,int zSize){
        return width>=BASE&&width<=MAX&&xSize>0&&zSize>0
            &&(long)xSize+2L*LANDSCAPE_MARGIN<=16L*width
            &&(long)zSize+2L*LANDSCAPE_MARGIN<=16L*width;
    }
}
