package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;

/** Authored L3 curtain-walk connections. Floor at local y=42, ground y=24. */
final class HoldWallLandingPlan {
    private HoldWallLandingPlan(){}
    record Landing(int x,int y,int z,int wallX,int stairX){}
    static List<Landing> cells(int w,int d){
        if(w!=149||d!=149)return List.of();
        List<Landing> result=new ArrayList<>();
        for(int z=97;z<=100;z++){
            result.add(new Landing(13,42,z,12,14));
            result.add(new Landing(135,42,z,136,134));
        }
        return List.copyOf(result);
    }
}
