package dev.bannerpath.core;

import java.util.*;
import java.util.function.Consumer;
/** Company-level route deduplication: one representative route per group + destination. */
public final class GroupRouteBroker {
    private final RouteService routes;
    public GroupRouteBroker(RouteService routes){this.routes=Objects.requireNonNull(routes);}
    public boolean submit(RouteService.Key key,Grid immutableSnapshot,Consumer<RouteService.Result> callback){
        // Keys omit soldier IDs deliberately. Identical representative paths share work.
        // Individual offsets, dynamic steering and collision resolution belong to movement layer.
        return routes.request(key,immutableSnapshot,callback);
    }
}
