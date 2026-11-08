package com.bannerclaim;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Compact confirmed survivors without mixing up their relative rank.
 * Never infer casualties from absent/unloaded Minecraft entities: only the
 * explicitly supplied roster and authoritative confirmed-death set count. */
final class RegimentRosterMath {
    private RegimentRosterMath(){}
    static List<UUID> compact(Collection<UUID> members,Map<UUID,Integer> oldRanks,
            Map<UUID,Integer> savedSlots,Set<UUID> confirmedDead){
        Map<UUID,Integer> encounter=new HashMap<>();
        int ordinal=0;
        for(UUID id:members)encounter.putIfAbsent(id,ordinal++);
        List<UUID> ordered=new ArrayList<>();
        for(UUID id:encounter.keySet())if(!confirmedDead.contains(id))ordered.add(id);
        ordered.sort(Comparator
            .comparingInt((UUID id)->savedSlots.getOrDefault(id,
                oldRanks.getOrDefault(id,encounter.get(id))))
            .thenComparingInt(encounter::get));
        return ordered;
    }
}
