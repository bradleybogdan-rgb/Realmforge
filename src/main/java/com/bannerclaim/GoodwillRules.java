package com.bannerclaim;
import java.util.*;

/** Fixed-point goodwill; hostile titles can stop gains completely without rounding fractions away. */
final class GoodwillRules {
    static final int SCALE=10000;
    record Award(int whole,int remainder) {}
    static int rate(List<DeedTitles.Title> titles){
        int bad=0,good=0;for(var title:titles)if(title.criminal())bad+=title.rank();else good+=title.rank();
        return Math.max(0,100-bad*10)*(100+good*10);
    }
    static Award award(int base,int rate,int remainder){
        long units=(long)Math.max(0,base)*Math.max(0,rate)+Math.floorMod(remainder,SCALE);
        return new Award((int)Math.min(Integer.MAX_VALUE,units/SCALE),(int)(units%SCALE));
    }
    private GoodwillRules() {}
}
