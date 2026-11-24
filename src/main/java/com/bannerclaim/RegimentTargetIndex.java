package com.bannerclaim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** A transient per-server-tick index for saved player regiments.
 * Avoids walking every regiment for every prospective mob combat target.
 * Mutations within a tick may call invalidate() to refresh immediately.
 */
public final class RegimentTargetIndex<T> {
    private long cachedTick = Long.MIN_VALUE;
    private List<T> cachedList;
    private int cachedSize = -1;
    private final Map<UUID, T> byId = new HashMap<>();

    public T get(long tick, List<T> items, Function<? super T, UUID> identifier, UUID id) {
        if (cachedTick != tick || cachedList != items || cachedSize != items.size()) {
            byId.clear();
            for (T entry : items) {
                if (entry == null) continue;
                UUID key = identifier.apply(entry);
                if (key != null) byId.putIfAbsent(key, entry);
            }
            cachedTick = tick;
            cachedList = items;
            cachedSize = items.size();
        }
        return byId.get(id);
    }

    public void invalidate() {
        cachedTick = Long.MIN_VALUE;
        cachedList = null;
        cachedSize = -1;
        byId.clear();
    }
}
