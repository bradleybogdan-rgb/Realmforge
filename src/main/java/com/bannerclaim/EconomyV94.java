package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Native Phase D Economy service over real v9.3 holdings, discovered villages (WorldChronicle),
 * live physical coaches (ClaimMapNetwork), and player-dispatched trade convoys (zero fake data).
 */
public final class EconomyV94 {
    private static final int DISPATCH_COST = 100;

    private EconomyV94() {}

    private record HoldPos(String name, String dim, int x, int z) {}

    public static JsonObject economySnapshot(ServerPlayer player, JsonElement ledgerTree,
                                             JsonArray companies, DiplomacySnapshotPayload diplomacy) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);

        // 1. Real owned holdings & treasury emeralds
        List<HoldPos> ownedHolds = new ArrayList<>();
        int treasuryEmeralds = 0;
        if (ledgerTree != null && ledgerTree.isJsonObject() && ledgerTree.getAsJsonObject().has("entries")) {
            for (JsonElement el : ledgerTree.getAsJsonObject().getAsJsonArray("entries")) {
                if (!el.isJsonObject()) continue;
                JsonObject e = el.getAsJsonObject();
                if (!e.has("mine") || !e.get("mine").getAsBoolean()) continue;
                if (e.has("poi") && e.get("poi").getAsBoolean()) continue;
                String dim = e.has("dimension") ? e.get("dimension").getAsString() : "minecraft:overworld";
                int x = e.has("x") ? e.get("x").getAsInt() : 0;
                int z = e.has("z") ? e.get("z").getAsInt() : 0;
                String name = e.has("name") ? e.get("name").getAsString() : "Holding";
                int em = e.has("emeralds") ? Math.max(0, e.get("emeralds").getAsInt()) : 0;
                treasuryEmeralds += em;
                ownedHolds.add(new HoldPos(name, dim, x, z));
            }
        }

        // 2. Real regiment soldiers & upkeep estimate
        int regCount = 0;
        int totalSoldiers = 0;
        if (companies != null) {
            for (JsonElement el : companies) {
                if (!el.isJsonObject()) continue;
                regCount++;
                JsonObject co = el.getAsJsonObject();
                totalSoldiers += co.has("strength") ? Math.max(0, co.get("strength").getAsInt()) : 0;
            }
        }

        // 3. Real active wars for threat-aware routing
        Set<String> warRealms = new HashSet<>();
        JsonArray warRealmsArr = new JsonArray();
        if (diplomacy != null && diplomacy.kingdoms() != null) {
            for (var k : diplomacy.kingdoms()) {
                if (k.id().equals(diplomacy.myTeam())) continue;
                String st = DiplomacyManager.kingdomStatus(player.server, team, k.id());
                if ("WAR".equalsIgnoreCase(st)) {
                    warRealms.add(k.id());
                    warRealmsArr.add(k.name() != null && !k.name().isBlank() ? k.name() : k.id());
                }
            }
        }

        // 4. Real discovered villages from WorldChronicle & 512m influence check
        JsonArray villagesArr = new JsonArray();
        int boundVillageCount = 0;
        try {
            Method mState = WorldChronicle.class.getDeclaredMethod("state", MinecraftServer.class);
            mState.setAccessible(true);
            Object wcState = mState.invoke(null, player.server);
            Field fVillages = wcState.getClass().getDeclaredField("villages");
            fVillages.setAccessible(true);
            Object rawMap = fVillages.get(wcState);
            if (rawMap instanceof Map<?, ?> vMap) {
                Method mCenter = WorldChronicle.class.getDeclaredMethod("villageCenter", String.class);
                mCenter.setAccessible(true);
                Method mLabel = WorldChronicle.class.getDeclaredMethod("villageLabel", wcState.getClass(), String.class);
                mLabel.setAccessible(true);
                Method mStanding = WorldChronicle.class.getDeclaredMethod("standing", wcState.getClass(), ServerPlayer.class, String.class);
                mStanding.setAccessible(true);

                for (Object kObj : vMap.keySet()) {
                    if (!(kObj instanceof String vKey)) continue;
                    int[] xz = (int[]) mCenter.invoke(null, vKey);
                    if (xz == null || xz.length < 2) continue;
                    String vName = String.valueOf(mLabel.invoke(null, wcState, vKey));
                    String vDim = vKey.contains("|") ? vKey.substring(0, vKey.indexOf('|')) : "minecraft:overworld";
                    int localStanding = 0;
                    Object stObj = mStanding.invoke(null, wcState, player, vKey);
                    if (stObj != null) {
                        Field fLocal = stObj.getClass().getDeclaredField("localStanding");
                        fLocal.setAccessible(true);
                        localStanding = fLocal.getInt(stObj);
                    }
                    HoldPos nearest = null;
                    double bestDist = Double.MAX_VALUE;
                    for (HoldPos h : ownedHolds) {
                        if (!h.dim().equals(vDim)) continue;
                        double d = Math.hypot(h.x() - xz[0], h.z() - xz[1]);
                        if (d < bestDist) { bestDist = d; nearest = h; }
                    }
                    boolean within = nearest != null && bestDist <= 512.0;
                    if (within) boundVillageCount++;
                    JsonObject vo = new JsonObject();
                    vo.addProperty("key", vKey);
                    vo.addProperty("name", vName);
                    vo.addProperty("dimension", vDim);
                    vo.addProperty("x", xz[0]);
                    vo.addProperty("z", xz[1]);
                    vo.addProperty("localStanding", localStanding);
                    vo.addProperty("nearestHoldName", nearest != null ? nearest.name() : "None");
                    vo.addProperty("distanceBlocks", nearest != null ? (int) Math.round(bestDist) : -1);
                    vo.addProperty("withinInfluence", within);
                    villagesArr.add(vo);
                }
            }
        } catch (Throwable ignored) {
            // Cleanly returns empty array if no villages discovered yet
        }

        // 5. Player-dispatched convoys (starts empty, zero fake starter convoys)
        JsonArray convoysArr = new JsonArray();
        for (JsonObject c : s.convoys.getOrDefault(team, List.of())) {
            JsonObject copy = c.deepCopy();
            String destId = copy.has("destinationRealmId") ? copy.get("destinationRealmId").getAsString() : "";
            boolean threatAware = !copy.has("threatAware") || copy.get("threatAware").getAsBoolean();
            if (warRealms.contains(destId)) {
                copy.addProperty("threatWarning", threatAware
                        ? "Destination realm is at WAR — convoy holding/rerouting."
                        : "Destination realm is at WAR — high ambush risk!");
            }
            convoysArr.add(copy);
        }

        // 6. Physical in-world wagons currently loaded
        JsonArray worldWagons = new JsonArray();
        try {
            Method mCoach = ClaimMapNetwork.class.getDeclaredMethod("isCoach", Entity.class);
            mCoach.setAccessible(true);
            for (ServerLevel lvl : player.server.getAllLevels()) {
                String dim = lvl.dimension().location().toString();
                for (Entity ent : lvl.getAllEntities()) {
                    if (Boolean.TRUE.equals(mCoach.invoke(null, ent))) {
                        JsonObject w = new JsonObject();
                        w.addProperty("name", ent.getDisplayName().getString());
                        w.addProperty("dimension", dim);
                        w.addProperty("x", ent.getBlockX());
                        w.addProperty("z", ent.getBlockZ());
                        worldWagons.add(w);
                    }
                }
            }
        } catch (Throwable ignored) {}

        JsonObject out = new JsonObject();
        out.addProperty("ownedHoldingsCount", ownedHolds.size());
        out.addProperty("treasuryEmeralds", treasuryEmeralds);
        out.addProperty("playerEmeralds", ClaimEvents.countEmeralds(player));
        out.addProperty("regimentCount", regCount);
        out.addProperty("totalSoldiers", totalSoldiers);
        out.addProperty("regimentUpkeepEstimate", totalSoldiers * 2);
        out.add("villages", villagesArr);
        out.addProperty("boundVillageCount", boundVillageCount);
        out.add("convoys", convoysArr);
        out.add("worldWagons", worldWagons);
        out.add("warRealms", warRealmsArr);
        return out;
    }

    public static String handleEconomyAction(ServerPlayer player, JsonObject data) {
        String op = data.has("op") ? data.get("op").getAsString() : "";
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.convoys.computeIfAbsent(team, k -> new ArrayList<>());

        switch (op) {
            case "dispatch" -> {
                String originName = data.has("originName") ? data.get("originName").getAsString().trim() : "";
                String originDim = data.has("originDim") ? data.get("originDim").getAsString().trim() : "minecraft:overworld";
                int ox = data.has("originX") ? data.get("originX").getAsInt() : 0;
                int oz = data.has("originZ") ? data.get("originZ").getAsInt() : 0;
                String destId = data.has("destinationRealmId") ? data.get("destinationRealmId").getAsString().trim() : "";
                String destName = data.has("destinationName") ? data.get("destinationName").getAsString().trim() : destId;
                if (originName.isEmpty()) throw new IllegalArgumentException("Establish a holding before dispatching a trade convoy.");
                if (destId.isEmpty()) throw new IllegalArgumentException("Select a destination realm for the convoy.");
                String rel = DiplomacyManager.kingdomStatus(player.server, team, destId);
                if ("WAR".equalsIgnoreCase(rel))
                    throw new IllegalArgumentException("Cannot dispatch a trade convoy to a realm you are at WAR with.");
                if (ClaimEvents.countEmeralds(player) < DISPATCH_COST)
                    throw new IllegalArgumentException("Dispatching a trade convoy costs " + DISPATCH_COST + " emeralds.");
                consumePlayerEmeralds(player, DISPATCH_COST);

                // Validate 0-3 real escort regiments
                Set<String> realRegs = new HashSet<>();
                for (JsonElement ce : PatrolManager.webCompanies(player)) {
                    if (ce.isJsonObject() && ce.getAsJsonObject().has("name"))
                        realRegs.add(ce.getAsJsonObject().get("name").getAsString());
                }
                JsonArray escorts = new JsonArray();
                if (data.has("escorts") && data.get("escorts").isJsonArray()) {
                    for (JsonElement ee : data.getAsJsonArray("escorts")) {
                        if (escorts.size() >= 3) break;
                        String rName = ee.getAsString();
                        if (realRegs.contains(rName)) escorts.add(rName);
                    }
                }
                boolean threatAware = !data.has("threatAware") || data.get("threatAware").getAsBoolean();
                String id = "convoy_" + System.currentTimeMillis();
                JsonObject c = new JsonObject();
                c.addProperty("id", id);
                c.addProperty("name", originName + " → " + destName);
                c.addProperty("originName", originName);
                c.addProperty("dimension", originDim);
                c.addProperty("x", ox);
                c.addProperty("z", oz);
                c.addProperty("destinationRealmId", destId);
                c.addProperty("destinationName", destName);
                c.addProperty("threatAware", threatAware);
                c.add("escorts", escorts);
                c.add("waypoints", new JsonArray());
                list.add(c);
                s.setDirty();
                return "Dispatched trade convoy " + originName + " → " + destName + " (" + escorts.size() + " escorts) for " + DISPATCH_COST + " emeralds.";
            }
            case "toggle_threat_aware" -> {
                String id = data.has("id") ? data.get("id").getAsString() : "";
                for (JsonObject c : list) {
                    if (id.equals(c.get("id").getAsString())) {
                        boolean next = !(c.has("threatAware") && c.get("threatAware").getAsBoolean());
                        c.addProperty("threatAware", next);
                        s.setDirty();
                        return "Convoy threat-aware routing " + (next ? "enabled." : "disabled.");
                    }
                }
                throw new IllegalArgumentException("Convoy not found.");
            }
            case "add_waypoint" -> {
                String id = data.has("id") ? data.get("id").getAsString() : "";
                String label = data.has("label") ? data.get("label").getAsString().trim() : "Detour";
                int wx = data.has("x") ? data.get("x").getAsInt() : 0;
                int wz = data.has("z") ? data.get("z").getAsInt() : 0;
                for (JsonObject c : list) {
                    if (id.equals(c.get("id").getAsString())) {
                        JsonArray wps = c.has("waypoints") && c.get("waypoints").isJsonArray()
                                ? c.getAsJsonArray("waypoints") : new JsonArray();
                        JsonObject wp = new JsonObject();
                        wp.addProperty("id", "wp_" + System.currentTimeMillis());
                        wp.addProperty("label", label.isEmpty() ? "Detour" : label);
                        wp.addProperty("x", wx);
                        wp.addProperty("z", wz);
                        wps.add(wp);
                        c.add("waypoints", wps);
                        s.setDirty();
                        return "Added detour waypoint " + wp.get("label").getAsString() + " (" + wx + ", " + wz + ").";
                    }
                }
                throw new IllegalArgumentException("Convoy not found.");
            }
            case "recall" -> {
                String id = data.has("id") ? data.get("id").getAsString() : "";
                boolean removed = list.removeIf(c -> id.equals(c.get("id").getAsString()));
                if (!removed) throw new IllegalArgumentException("Convoy not found.");
                s.setDirty();
                return "Trade convoy recalled.";
            }
            default -> throw new IllegalArgumentException("Unsupported economy operation: " + op);
        }
    }

    private static void consumePlayerEmeralds(ServerPlayer player, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(Items.EMERALD)) {
                int take = Math.min(remaining, st.getCount());
                st.shrink(take);
                remaining -= take;
            }
        }
    }
}
