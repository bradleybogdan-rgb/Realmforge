package com.bannerclaim;

/** Pure distance-band policy. The per-renderer cap is retained for backward compatibility. */
public final class RegimentLODDistanceQuality {
    private RegimentLODDistanceQuality() {}
    public static int choose(int categoryCap,double squaredDistance,int nearLimit,int midLimit,
                             int nearSize,int midSize,int farSize){
        if(!Double.isFinite(squaredDistance) || squaredDistance<0)squaredDistance=Double.POSITIVE_INFINITY;
        int tier=squaredDistance<(double)nearLimit*nearLimit?nearSize:
            squaredDistance<(double)midLimit*midLimit?midSize:farSize;
        return Math.min(categoryCap,tier);
    }
}
