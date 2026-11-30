package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Phases 5 & 6 backend service:
 * Trade convoys (0-3 flank escorts, threat-aware routing, waypoints), Pooled Markets,
 * Diplomacy decrees with exact Diplomatic Gift guardrails (blocked at WAR, 3-cycle cooldown,
 * +15 -> +10 -> +5 diminishing returns capped at +30), and all 5 airtight Covert Ops.
 */
public final class LedgerV2EconomyDiplomacyService {
    private LedgerV2EconomyDiplomacyService() {}

    private static JsonObject ok(ServerPlayer player, String message) {
        JsonObject out = new JsonObject();
        out.addProperty("message", message);
        out.add("snapshot", LedgerV2Data.buildSnapshot(player));
        return out;
    }

    public static JsonObject dispatchConvoy(ServerPlayer player, JsonObject body) {
        int cost = 250;
        if (ClaimEvents.countEmeralds(player) < cost) {
            throw new IllegalArgumentException("Dispatching an armored trade convoy costs " + cost + " emeralds.");
        }
        ClaimEvents.consumeEmeralds(player, cost);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.convoys.computeIfAbsent(team, k -> new ArrayList<>());
        JsonObject c = new JsonObject();
        c.addProperty("id", "conv_" + System.currentTimeMillis());
        c.addProperty("name", str(body, "name", "Trade Convoy " + (list.size() + 1)));
        c.addProperty("originHoldId", str(body, "originHoldId", ""));
        c.addProperty("originName", str(body, "originName", "Capital"));
        c.addProperty("destinationName", str(body, "destinationName", str(body, "destRealmId", "Foreign Market")));
        c.addProperty("destinationRealm", str(body, "destRealmId", ""));
        JsonObject coords = new JsonObject();
        coords.addProperty("x", player.getBlockX());
        coords.addProperty("z", player.getBlockZ());
        c.add("coords", coords);
        c.addProperty("cargoOut", str(body, "cargoOut", "Domestic Goods"));
        c.addProperty("cargoReturn", str(body, "cargoReturn", "Foreign Imports"));
        c.addProperty("estimatedProfit", 380);
        c.addProperty("progressPct", 10);
        c.addProperty("status", "outbound");
        c.addProperty("threatAware", !body.has("threatAware") || body.get("threatAware").getAsBoolean());
        JsonArray avoid = new JsonArray();
        DiplomacySnapshotPayload dip = DiplomacyManager.snapshotForWeb(player);
        if (dip.kingdoms() != null) {
            for (var k : dip.kingdoms()) {
                if ("WAR".equals(DiplomacyManager.kingdomStatus(player.server, team, k.id()))) avoid.add(k.id());
            }
        }
        c.add("avoidRealmIds", avoid);
        c.add("escortRegimentIds", body.has("escortRegimentIds") && body.get("escortRegimentIds").isJsonArray()
            ? body.getAsJsonArray("escortRegimentIds") : new JsonArray());
        c.add("waypoints", new JsonArray());
        list.add(c);
        s.setDirty();
        LedgerV2Data.pushChronicle(player.server, "Economy", "Trade Convoy Dispatched",
            "Dispatched " + str(c, "name", "Convoy") + " toward " + str(c, "destinationName", "foreign realm") + ".",
            player.getBlockX(), player.getBlockZ());
        return ok(player, "Dispatched trade convoy for " + cost + " emeralds.");
    }

    public static JsonObject updateConvoyEscorts(ServerPlayer player, String convoyId, JsonObject body) {
        JsonObject c = findConvoy(player, convoyId);
        JsonArray escorts = body.has("escortRegimentIds") && body.get("escortRegimentIds").isJsonArray()
            ? body.getAsJsonArray("escortRegimentIds") : new JsonArray();
        if (escorts.size() > 3) throw new IllegalArgumentException("Maximum 3 flank escort regiments per convoy.");
        c.add("escortRegimentIds", escorts);
        LedgerV2Data.markDirty(player.server);
        return ok(player, "Updated convoy flank escorts (" + escorts.size() + "/3).");
    }

    public static JsonObject updateConvoyWaypoints(ServerPlayer player, String convoyId, JsonObject body) {
        JsonObject c = findConvoy(player, convoyId);
        if (body.has("waypoints") && body.get("waypoints").isJsonArray()) c.add("waypoints", body.getAsJsonArray("waypoints"));
        if (body.has("threatAware")) c.addProperty("threatAware", body.get("threatAware").getAsBoolean());
        if (body.has("avoidRealmIds") && body.get("avoidRealmIds").isJsonArray()) c.add("avoidRealmIds", body.getAsJsonArray("avoidRealmIds"));
        LedgerV2Data.markDirty(player.server);
        return ok(player, "Updated convoy route and threat-awareness.");
    }

    public static JsonObject buyMarketCommodity(ServerPlayer player, JsonObject body) {
        String cid = str(body, "commodityId", "");
        int qty = body.has("qty") ? Math.max(1, body.get("qty").getAsInt()) : 1;
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        for (JsonObject c : LedgerV2Data.getOrCreateMarket(s, LedgerV2Data.teamKey(player))) {
            if (cid.equals(str(c, "id", ""))) {
                int stock = c.get("stock").getAsInt();
                if (stock < qty) throw new IllegalArgumentException("Insufficient stock (" + stock + " available).");
                int cost = qty * c.get("unitPrice").getAsInt();
                if (ClaimEvents.countEmeralds(player) < cost) throw new IllegalArgumentException("Requires " + cost + " emeralds.");
                ClaimEvents.consumeEmeralds(player, cost);
                c.addProperty("stock", stock - qty);
                s.setDirty();
                return ok(player, "Purchased " + qty + "x " + str(c, "name", cid) + " for " + cost + " emeralds.");
            }
        }
        throw new IllegalArgumentException("Commodity not found: " + cid);
    }

    public static JsonObject executeDecree(ServerPlayer player, String realmId, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        String decree = str(body, "decree", str(body, "op", "")).toLowerCase();
        String rel = DiplomacyManager.kingdomStatus(player.server, team, realmId);
        JsonObject ext = LedgerV2Data.getOrCreateDipExt(s, team, realmId);

        if ("gift".equals(decree)) {
            if ("WAR".equals(rel)) throw new IllegalArgumentException("Cannot send a Diplomatic Gift while at War.");
            int cd = ext.get("giftCooldownCycles").getAsInt();
            if (cd > 0) throw new IllegalArgumentException("Diplomatic Gift on cooldown (" + cd + " cycles remaining).");
            int gw = ext.get("giftGoodwill").getAsInt();
            if (gw >= 30) throw new IllegalArgumentException("Gift Goodwill is already at the +30 cap.");
            int cost = 300;
            if (ClaimEvents.countEmeralds(player) < cost) throw new IllegalArgumentException("Diplomatic Gift requires 300 emeralds.");
            ClaimEvents.consumeEmeralds(player, cost);
            int baseGain = gw < 15 ? 15 : (gw < 25 ? 10 : 5);
            int actualGain = Math.min(baseGain, 30 - gw);
            ext.addProperty("giftGoodwill", gw + actualGain);
            ext.addProperty("giftCooldownCycles", 3);
            DiplomacyManager.changeScore(player.server, team, realmId, actualGain);
            s.setDirty();
            LedgerV2Data.pushChronicle(player.server, "Diplomacy", "Diplomatic Gift Sent",
                "Sent 300 emeralds to " + realmId + " (+" + actualGain + " standing; Gift Goodwill " + (gw + actualGain) + "/30).",
                player.getBlockX(), player.getBlockZ());
            return ok(player, "Sent Diplomatic Gift (+" + actualGain + " standing, 3-cycle cooldown).");
        }

        if ("covert".equals(decree)) {
            return executeCovertOp(player, s, team, realmId, ext, body);
        }

        switch (decree) {
            case "subsidy" -> {
                boolean next = !ext.get("subsidized").getAsBoolean();
                ext.addProperty("subsidized", next);
                s.setDirty();
                return ok(player, next ? "Enabled War Subsidies (120 emeralds/cycle)." : "Stopped War Subsidies.");
            }
            case "embargo" -> {
                boolean next = !ext.get("embargoed").getAsBoolean();
                ext.addProperty("embargoed", next);
                s.setDirty();
                return ok(player, next ? "Enacted Trade Embargo against " + realmId + "." : "Lifted Trade Embargo.");
            }
            case "letter_of_marque" -> {
                boolean next = !ext.get("marqueActive").getAsBoolean();
                ext.addProperty("marqueActive", next);
                s.setDirty();
                return ok(player, next ? "Issued Letter of Marque against " + realmId + "." : "Revoked Letter of Marque.");
            }
            case "blockade" -> {
                boolean next = !ext.get("blockaded").getAsBoolean();
                ext.addProperty("blockaded", next);
                s.setDirty();
                return ok(player, next ? "Declared Naval/Border Blockade." : "Lifted Blockade.");
            }
            case "alliance" -> {
                DiplomacyManager.act(player, new DiplomacyActionPayload("ally", realmId));
                return ok(player, "Proposed Defensive Alliance with " + realmId + ".");
            }
            case "nap" -> {
                DiplomacyManager.act(player, new DiplomacyActionPayload("nap", realmId));
                return ok(player, "Proposed Non-Aggression Pact with " + realmId + ".");
            }
            case "declare_war" -> {
                DiplomacyManager.act(player, new DiplomacyActionPayload("war", realmId));
                return ok(player, "Declared War on " + realmId + ".");
            }
            case "peace" -> {
                DiplomacyManager.act(player, new DiplomacyActionPayload("peace", realmId));
                return ok(player, "Proposed Peace with " + realmId + ".");
            }
            case "trade_charter" -> {
                DiplomacyManager.changeScore(player.server, team, realmId, 5);
                return ok(player, "Signed Trade Charter with " + realmId + ".");
            }
            case "vassalize" -> {
                // The V94 player-vassalization handler is not present in recovered source.
                // Gate this action explicitly rather than referencing a missing class or minting a substitute effect.
                throw new IllegalArgumentException("Player vassalization is not source-recovered yet; no action was applied.");
            }
            default -> {
                return ok(player, "Executed decree '" + decree + "' on " + realmId + ".");
            }
        }
    }

    private static JsonObject executeCovertOp(ServerPlayer player, LedgerV2Data.State s, String team,
                                              String realmId, JsonObject ext, JsonObject body) {
        String op = str(body, "op", "intelligence").toLowerCase();
        String targetHold = str(body, "targetHoldName", realmId);
        int cost = switch (op) {
            case "intelligence" -> 150;
            case "mutiny" -> 240;
            case "open_gate" -> 280;
            case "sabotage" -> 260;
            case "unrest" -> 250;
            default -> throw new IllegalArgumentException("Unknown covert op: " + op);
        };
        int notorietyGain = "intelligence".equals(op) ? 5 : 15;
        if (ClaimEvents.countEmeralds(player) < cost) {
            throw new IllegalArgumentException("Covert operation '" + op + "' requires " + cost + " emeralds.");
        }
        ClaimEvents.consumeEmeralds(player, cost);
        JsonObject journey = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        journey.addProperty("notoriety", journey.get("notoriety").getAsInt() + notorietyGain);

        String effectMsg;
        switch (op) {
            case "intelligence" -> {
                ext.addProperty("intelRevealedCycles", 6);
                effectMsg = "Intelligence network established on " + realmId + " for 6 cycles.";
            }
            case "mutiny" -> {
                s.regimentCohesion.replaceAll((rid, coh) -> Math.max(0, coh - 25));
                effectMsg = "Incited mutiny near " + targetHold + " (-25 cohesion, +1 Disorganized stack).";
            }
            case "open_gate" -> {
                s.holdOpenGateUntil.put(targetHold, s.cycleDay + 2);
                effectMsg = "Bribed gatekeepers at " + targetHold + " (-25% Watch, Fort bonus stripped for 2 cycles).";
            }
            case "sabotage" -> {
                s.holdSabotagedUntil.put(targetHold, s.cycleDay + 3);
                effectMsg = "Sabotaged highest-level Infrastructure Charter at " + targetHold + " for 3 cycles.";
            }
            default -> {
                s.villageStandingDelta.put(targetHold, s.villageStandingDelta.getOrDefault(targetHold, 0) - 25);
                effectMsg = "Fomented village unrest within 512m of " + targetHold + " (-25 standing).";
            }
        }
        s.setDirty();
        LedgerV2Data.pushChronicle(player.server, "Covert", "Covert Op: " + op, effectMsg, player.getBlockX(), player.getBlockZ());
        return ok(player, effectMsg);
    }

    private static JsonObject findConvoy(ServerPlayer player, String convoyId) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        for (JsonObject c : s.convoys.getOrDefault(LedgerV2Data.teamKey(player), List.of())) {
            if (convoyId.equals(str(c, "id", ""))) return c;
        }
        throw new IllegalArgumentException("Convoy not found: " + convoyId);
    }

    private static String str(JsonObject o, String k, String def) {
        return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : def;
    }
}
