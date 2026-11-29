package com.bannerclaim;

/** A protected footprint is architectural width plus one chunk on each side. */
public final class HoldingFootprintPolicy {
    public static final int BASE=11, MAX=22, LANDSCAPE_MARGIN=16;
    private static final int[] STRUCTURE={9,12,16,20}, CLAIM={11,14,18,22}, LEGACY={3,6,9,12};
    private HoldingFootprintPolicy() {}
    public static int structureWidth(int tier){return STRUCTURE[Math.max(1,Math.min(4,tier))-1];}
    public static int claimWidth(int tier){return CLAIM[Math.max(1,Math.min(4,tier))-1];}
    public static int maxForFort(int fortLevel){return claimWidth(fortLevel+1);}
    public static int maxForFort(int fortLevel,boolean legacy,boolean buffered){return (buffered?CLAIM:legacy?LEGACY:STRUCTURE)[Math.max(0,Math.min(3,fortLevel))];}
    public static int visualTier(int width,boolean legacy){return visualTier(width,legacy,false);}
    public static int visualTier(int width,boolean legacy,boolean buffered){
        int[] thresholds=buffered?CLAIM:legacy?LEGACY:STRUCTURE;
        for(int i=3;i>=1;i--)if(width>=thresholds[i])return i+1;
        return 1;
    }
    /** Saved old holdings retain their actual paid military rank until their next tier upgrade. */
    public static int militaryRank(int width,boolean legacy){return militaryRank(width,legacy,false);}
    public static int militaryRank(int width,boolean legacy,boolean buffered){
        if(buffered)return 3*visualTier(width,false,true);
        if(legacy)return Math.max(3,Math.min(12,width));
        if(width<=9)return 3;
        if(width<=12)return 3+width-9;
        if(width<=16)return 6+(width-12)*3/4;
        return Math.min(12,9+(width-16)*3/4);
    }
    public static int nextClaimWidth(int width,boolean legacy,boolean buffered){
        if(width>=MAX)return 0;
        int tier=visualTier(width,legacy,buffered);
        if(tier==4)return buffered?0:MAX; // opt-in buffer migration, no new power
        return claimWidth(tier+1);
    }
    /** Existing paid increments are credited; buffer chunks are free. */
    private static int sum(int width,boolean legacy,boolean buffered,boolean growth,java.util.function.IntUnaryOperator adjust){
        int next=nextClaimWidth(width,legacy,buffered);if(next==0)return 0;
        int tier=visualTier(width,legacy,buffered), target=visualTier(next,false,true);
        if(tier==target)return 0;
        int from=buffered?structureWidth(tier):width;
        int to=legacy&&!buffered?LEGACY[target-1]:structureWidth(target);
        int result=0;
        for(int x=Math.max(3,from)+1;x<=to;x++)result+=growth?expansionGrowth(x,legacy&&!buffered):adjust.applyAsInt(expansionPrice(x,legacy&&!buffered));
        return result;
    }
    public static int tierPrice(int width,boolean legacy,boolean buffered){return sum(width,legacy,buffered,false,java.util.function.IntUnaryOperator.identity());}
    public static int tierPrice(int width,boolean legacy,boolean buffered,java.util.function.IntUnaryOperator adjust){return sum(width,legacy,buffered,false,adjust);}
    public static int tierGrowth(int width,boolean legacy,boolean buffered){return sum(width,legacy,buffered,true,java.util.function.IntUnaryOperator.identity());}
    public static boolean canUpgrade(int width,boolean legacy,boolean buffered,int fortLevel){
        int next=nextClaimWidth(width,legacy,buffered);return next>width&&next<=maxForFort(fortLevel);
    }
    public static boolean supportsExisting(int width,boolean legacy,boolean buffered,int fortLevel){return width<=maxForFort(fortLevel,legacy,buffered);}
    /** Historic incremental prices; used only to calculate remaining tier cost. */
    public static int upgradeRank(int next,boolean legacy){
        if(next<4||next>20)throw new IllegalArgumentException("Historical width must be 4..20");
        return Math.max(4,militaryRank(next,legacy,false));
    }
    public static int expansionPrice(int next,boolean legacy){int rank=upgradeRank(next,legacy);return 40+10*rank+5*rank*rank;}
    public static int expansionGrowth(int next,boolean legacy){int n=upgradeRank(next,legacy)-3;return 8+n*4+n*n/2;}
    public static boolean canExpandTo(int width,int next,int fortLevel){return next==nextClaimWidth(width,false,true)&&canUpgrade(width,false,true,fortLevel);}
    public static boolean fitsWithMargin(int width,int xSize,int zSize){
        return width>=9&&width<=MAX&&xSize>0&&zSize>0&&(long)xSize+2L*LANDSCAPE_MARGIN<=16L*width&&(long)zSize+2L*LANDSCAPE_MARGIN<=16L*width;
    }
    public static String tierName(int tier){return switch(tier){case 1->"Outpost";case 2->"Fort";case 3->"Castle";default->"Citadel";};}
}
