package com.bannerclaim;

import java.util.Map;

final class ConductRules {
    static <T> int removed(Map<T,Integer> before,Map<T,Integer> after){
        long total=0;for(var e:before.entrySet())total+=Math.max(0,(long)e.getValue()-after.getOrDefault(e.getKey(),0));
        return (int)Math.min(Integer.MAX_VALUE,total);
    }
    static int standing(int value){return Math.max(-100,Math.min(100,value));}
    static int whole(long tenths){return (int)Math.min(Integer.MAX_VALUE,tenths/10);}
    private ConductRules() {}
}
