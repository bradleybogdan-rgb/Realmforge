package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 4 backend service:
 * Kingdom military directives, Regiment mustering & replenishment,
 * Proximal Battalions (max 6, 9 specializations, formation placements),
 * and Unified Cohesion (strength-weighted Combined Cohesion >= 60 siege gate).
 */
public final class LedgerV2MilitaryService {
    private LedgerV2MilitaryService() {}

    private static JsonObject ok(ServerPlayer player, String message) {
        JsonObject out = new JsonObject();
        out.addProperty("message", message);
        out.add("snapshot", LedgerV2Data.buildSnapshot(player));
        return out;
    }

    public static JsonObject setDirective(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String dir = str(body, "directive", "manual");
        s.kingdomDirectives.put(LedgerV2Data.teamKey(player), dir);
        s.setDirty();
        return ok(player, "Kingdom military directive set to " + dir + ".");
    }

    public static JsonObject musterRegiment(ServerPlayer player, JsonObject body) {
        int cost = body.has("cost") ? Math.max(50, body.get("cost").getAsInt()) : 150;
        if (ClaimEvents.countEmeralds(player) < cost) {
            throw new IllegalArgumentException("Muster requires " + cost + " emeralds.");
        }
        ClaimEvents.consumeEmeralds(player, cost);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> regs = s.customRegiments.computeIfAbsent(team, k -> new ArrayList<>());
        String rid = "reg_" + System.currentTimeMillis();
        int soldiers = body.has("soldiers") ? Math.max(1, body.get("soldiers").getAsInt()) : 10;
        JsonObject r = new JsonObject();
        r.addProperty("id", rid);
        r.addProperty("name", str(body, "name", "Regiment " + (regs.size() + 1)));
        r.addProperty("doctrine", str(body, "doctrine", "Line Infantry"));
        r.addProperty("troopClass", str(body, "troopClass", "INFANTRY"));
        r.addProperty("strength", soldiers);
        r.addProperty("maxStrength", soldiers);
        r.addProperty("cohesion", 100);
        r.addProperty("disorganizedStacks", 0);
        r.addProperty("inCombat", false);
        r.addProperty("atFriendlyHoldId", str(body, "holdId", ""));
        r.addProperty("upkeepPerCycle", Math.max(12, soldiers * 2));
        r.addProperty("stationedAt", str(body, "holdName", "Capital"));
        JsonObject coords = new JsonObject();
        coords.addProperty("x", player.getBlockX());
        coords.addProperty("z", player.getBlockZ());
        r.add("coords", coords);
        r.addProperty("status", "garrison");
        r.addProperty("combatPower", soldiers * 12);
        r.addProperty("sightChunks", 8);
        r.addProperty("veteranRank", "Regular");
        regs.add(r);
        s.regimentCohesion.put(rid, 100);
        s.regimentDisorganized.put(rid, 0);
        s.setDirty();
        return ok(player, "Mustered " + str(r, "name", rid) + " for " + cost + " emeralds.");
    }

    public static JsonObject replenishRegiment(ServerPlayer player, String regId) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        for (JsonObject r : s.customRegiments.getOrDefault(team, List.of())) {
            if (regId.equals(str(r, "id", ""))) {
                int cur = r.get("strength").getAsInt();
                int max = r.get("maxStrength").getAsInt();
                int missing = Math.max(0, max - cur);
                if (missing == 0) return ok(player, "Regiment is already at full strength.");
                int cost = missing * 10;
                if (ClaimEvents.countEmeralds(player) < cost) {
                    throw new IllegalArgumentException("Replenishing " + missing + " soldiers costs " + cost + " emeralds.");
                }
                ClaimEvents.consumeEmeralds(player, cost);
                r.addProperty("strength", max);
                s.setDirty();
                return ok(player, "Replenished " + missing + " soldiers for " + cost + " emeralds.");
            }
        }
        throw new IllegalArgumentException("Regiment not found: " + regId);
    }

    public static JsonObject createBattalion(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> bats = s.battalions.computeIfAbsent(team, k -> new ArrayList<>());
        if (bats.size() >= 6) throw new IllegalArgumentException("Maximum 6 battalions allowed.");
        JsonObject b = new JsonObject();
        int slot = bats.size() + 1;
        b.addProperty("id", str(body, "id", "bat_" + System.currentTimeMillis()));
        b.addProperty("slot", slot);
        b.addProperty("name", str(body, "name", "Battalion " + slot));
        b.addProperty("specialization", str(body, "specialization", "Line"));
        b.addProperty("autoCommand", false);
        b.add("regimentIds", new JsonArray());
        b.addProperty("formationPreset", "combined_arms");
        b.add("placements", new JsonArray());
        b.addProperty("locationLabel", "Rally Point");
        JsonObject coords = new JsonObject();
        coords.addProperty("x", player.getBlockX());
        coords.addProperty("z", player.getBlockZ());
        b.add("coords", coords);
        b.addProperty("order", "Form Up");
        bats.add(b);
        s.setDirty();
        return ok(player, "Created " + str(b, "name", "Battalion") + ".");
    }

    public static JsonObject setBattalionSpec(ServerPlayer player, String batId, JsonObject body) {
        JsonObject b = findBattalion(player, batId);
        b.addProperty("specialization", str(body, "specialization", "Line"));
        LedgerV2Data.markDirty(player.server);
        return ok(player, "Updated battalion specialization.");
    }

    public static JsonObject updateBattalionMembers(ServerPlayer player, String batId, JsonObject body) {
        JsonObject b = findBattalion(player, batId);
        JsonArray ids = (body.has("regimentIds") && body.get("regimentIds").isJsonArray())
            ? body.getAsJsonArray("regimentIds") : new JsonArray();
        b.add("regimentIds", ids);
        LedgerV2Data.markDirty(player.server);
        return ok(player, "Updated battalion roster (" + ids.size() + " regiments).");
    }

    public static JsonObject saveBattalionFormation(ServerPlayer player, String batId, JsonObject body) {
        JsonObject b = findBattalion(player, batId);
        if (body.has("formationPreset")) b.addProperty("formationPreset", body.get("formationPreset").getAsString());
        if (body.has("placements") && body.get("placements").isJsonArray()) {
            b.add("placements", body.getAsJsonArray("placements"));
        }
        LedgerV2Data.markDirty(player.server);
        return ok(player, "Saved battalion formation layout.");
    }

    public static JsonObject issueBattalionOrder(ServerPlayer player, String batId, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        String order = str(body, "order", "Hold Position");
        List<JsonObject> bats = s.battalions.computeIfAbsent(team, k -> new ArrayList<>());
        if ("Disband".equalsIgnoreCase(order)) {
            bats.removeIf(x -> batId.equals(str(x, "id", "")));
            s.setDirty();
            return ok(player, "Battalion disbanded.");
        }
        JsonObject b = findBattalion(player, batId);
        if ("Campaign".equalsIgnoreCase(order)) {
            Map<String, Integer> strMap = new HashMap<>();
            for (JsonObject r : s.customRegiments.getOrDefault(team, List.of())) {
                strMap.put(str(r, "id", ""), r.has("strength") ? r.get("strength").getAsInt() : 10);
            }
            int combined = LedgerV2Data.battalionCombinedCohesion(s, b, strMap);
            if (combined < 60) {
                throw new IllegalArgumentException("Siege/Campaign locked: Battalion Combined Cohesion is " + combined + "% (requires >= 60%). Station at a friendly hold to recover.");
            }
        }
        b.addProperty("order", order);
        s.setDirty();
        return ok(player, "Issued order '" + order + "' to " + str(b, "name", batId) + ".");
    }

    private static JsonObject findBattalion(ServerPlayer player, String batId) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        for (JsonObject b : s.battalions.getOrDefault(LedgerV2Data.teamKey(player), List.of())) {
            if (batId.equals(str(b, "id", ""))) return b;
        }
        throw new IllegalArgumentException("Battalion not found: " + batId);
    }

    private static String str(JsonObject o, String k, String def) {
        return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : def;
    }
}
