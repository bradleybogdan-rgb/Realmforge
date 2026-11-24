package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Dependency-free large-regiment lookup and tick-invalidation regression. */
public final class RegimentTargetIndexAudit {
    private static int checks;
    private static void check(boolean good, String what) {
        checks++;
        if (!good) throw new AssertionError(what);
    }
    private record Item(UUID id, int marker) {}
    private static UUID id(int number) { return new UUID(10L, number); }
    public static void main(String[] args) {
        var lookup = new RegimentTargetIndex<Item>();
        var roster = new ArrayList<Item>();
        for (int i = 0; i < 1000; i++) roster.add(new Item(id(i), i));
        AtomicInteger extractions = new AtomicInteger();
        Function<Item,UUID> identifier = item -> {
            extractions.incrementAndGet();
            return item.id();
        };
        check(lookup.get(20L, roster, identifier, id(500)).marker() == 500, "first lookup");
        check(extractions.get() == 1000, "index built once");
        for (int i = 0; i < 1000; i++)
            check(lookup.get(20L, roster, identifier, id(i)).marker() == i, "same tick lookup " + i);
        check(extractions.get() == 1000, "no per-candidate full scans");
        check(lookup.get(20L, roster, identifier, id(2000)) == null, "unknown id");
        check(lookup.get(20L, roster, identifier, null) == null, "null id");
        check(lookup.get(21L, roster, identifier, id(999)).marker() == 999, "next tick lookup");
        check(extractions.get() == 2000, "one fresh scan next tick");
        roster.add(new Item(id(1000), 1000));
        check(lookup.get(21L, roster, identifier, id(1000)).marker() == 1000, "size change reindexed");
        check(extractions.get() == 3001, "size changed and rebuilt");
        roster.remove(1000);
        check(lookup.get(21L, roster, identifier, id(1000)) == null, "removed entry invalidated");
        check(extractions.get() == 4001, "rebuild after removal");
        roster.set(400, new Item(id(4000), 4000));
        lookup.invalidate();
        check(lookup.get(21L, roster, identifier, id(400)) == null, "old id invalidated same tick");
        check(lookup.get(21L, roster, identifier, id(4000)).marker() == 4000, "new id same tick");
        check(extractions.get() == 5001, "explicit same-tick invalidation builds once");
        var duplicate = List.of(new Item(id(10), 1), new Item(id(10), 2));
        check(lookup.get(25L, duplicate, Item::id, id(10)).marker() == 1, "duplicate id first wins");
        check(lookup.get(26L, List.of(), Item::id, id(10)) == null, "empty roster");
        check(lookup.get(26L, List.of(new Item(null, 7)), Item::id, id(10)) == null, "skip null UUID");
        var withNull = new ArrayList<Item>();
        withNull.add(null);
        withNull.add(new Item(id(10), 7));
        check(lookup.get(26L, withNull, Item::id, id(10)).marker() == 7, "skip null entry");
        var replacement = List.of(new Item(id(10), 10));
        check(lookup.get(26L, replacement, Item::id, id(10)).marker() == 10, "same-tick list identity reindex");
        System.out.println("Regiment target lookup index audit passed: " + checks + " assertions");
    }
}
