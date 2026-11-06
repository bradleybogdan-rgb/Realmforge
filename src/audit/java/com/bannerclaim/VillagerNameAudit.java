package com.bannerclaim;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Dependency-free regression for generated conversation identities. */
public final class VillagerNameAudit {
    private static void require(boolean ok, String issue) { if (!ok) throw new AssertionError(issue); }
    public static void main(String[] args) {
        Set<String> names = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            UUID id = new UUID(0x415FD0L + i * 37L, 0xBA91EF9L ^ ((long) i * 0x9E3779B97F4A7C15L));
            String name = VillagerNameGenerator.forUuid(id);
            require(name.equals(VillagerNameGenerator.forUuid(id)), "unstable villager name");
            require(name.length() >= 4 && name.length() <= 40, "invalid name length");
            require(name.contains(" "), "missing family name");
            names.add(name);
        }
        require(names.size() > 1400, "insufficient name variety: " + names.size());
        System.out.println("Villager name audit passed: deterministic, bounded and varied (" + names.size() + "/2000 distinct)");
    }
}
