package com.bannerclaim;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClaimMapClientData {
    private static volatile List<ClaimMapSyncPayload.MapClaim> claims = List.of();
    private static volatile Set<String> siegeChunks = Set.of();
    private static volatile Set<String> securedSiegeChunks = Set.of();
    private ClaimMapClientData() { }
    public static List<ClaimMapSyncPayload.MapClaim> getClaims() { return claims; }
    public static void setClaims(List<ClaimMapSyncPayload.MapClaim> value) { claims = List.copyOf(value); }
    public static void setSnapshot(ClaimMapSyncPayload payload) {
        claims = List.copyOf(payload.claims());
        Set<String> active = new HashSet<>();
        Set<String> secured = new HashSet<>();
        for (ClaimMapSyncPayload.SiegeChunk chunk : payload.siegeChunks()) {
            String key = key(chunk.dimension(), chunk.chunkX(), chunk.chunkZ());
            if (chunk.secured()) secured.add(key);
            else active.add(key);
        }
        siegeChunks = Set.copyOf(active);
        securedSiegeChunks = Set.copyOf(secured);
    }
    public static boolean isSiegeChunk(String dimension, int chunkX, int chunkZ) {
        return siegeChunks.contains(key(dimension, chunkX, chunkZ));
    }
    public static boolean isSecuredSiegeChunk(String dimension, int chunkX, int chunkZ) {
        return securedSiegeChunks.contains(key(dimension, chunkX, chunkZ));
    }
    private static String key(String dimension, int chunkX, int chunkZ) { return dimension + "|" + chunkX + "|" + chunkZ; }
}
