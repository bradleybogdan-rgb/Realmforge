package com.bannerclaim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Lightweight regiment-level combat dependencies, independent of soldier AI.
 * An undirected link is refreshed immediately by either side targeting the other
 * (or by a valid virtual combat commitment) and expires 30 seconds after the
 * last observation. Linked components must share a physical/virtual state.
 */
final class RegimentEngagementGraph {
    static final long LINK_GRACE_TICKS = 600L;
    private final Map<String,Long> lastObserved = new HashMap<>();

    private static String pairKey(String a,String b){
        return a.compareTo(b)<=0?a+"|"+b:b+"|"+a;
    }
    void observe(String a,String b,long tick){
        if(a==null||b==null||a.equals(b))return;
        lastObserved.put(pairKey(a,b),tick);
    }
    boolean linked(String a,String b,long tick){
        Long seen=lastObserved.get(pairKey(a,b));
        return seen!=null&&tick>=seen&&tick-seen<=LINK_GRACE_TICKS;
    }
    void retain(Collection<String> valid,long tick){
        Set<String> allowed=new HashSet<>(valid);
        lastObserved.entrySet().removeIf(e->{
            int split=e.getKey().indexOf('|');
            return split<0 || !allowed.contains(e.getKey().substring(0,split))
                || !allowed.contains(e.getKey().substring(split+1))
                || tick<e.getValue() || tick-e.getValue()>LINK_GRACE_TICKS;
        });
    }
    List<Set<String>> components(Collection<String> active,long tick){
        retain(active,tick);
        Map<String,Set<String>> adjacency=new LinkedHashMap<>();
        for(String id:new TreeSet<>(active))adjacency.put(id,new LinkedHashSet<>());
        for(String pair:lastObserved.keySet()){
            int split=pair.indexOf('|');
            if(split<0)continue;
            String a=pair.substring(0,split),b=pair.substring(split+1);
            Set<String> aa=adjacency.get(a),bb=adjacency.get(b);
            if(aa!=null&&bb!=null){aa.add(b);bb.add(a);}
        }
        List<Set<String>> groups=new ArrayList<>();
        Set<String> visited=new HashSet<>();
        for(String start:adjacency.keySet())if(visited.add(start)){
            Set<String> group=new TreeSet<>();
            ArrayDeque<String> pending=new ArrayDeque<>();
            pending.add(start);
            while(!pending.isEmpty()){
                String id=pending.removeFirst();group.add(id);
                for(String other:adjacency.get(id))if(visited.add(other))pending.add(other);
            }
            groups.add(group);
        }
        return groups;
    }
    int linkCount(){return lastObserved.size();}
    void clear(){lastObserved.clear();}
}
