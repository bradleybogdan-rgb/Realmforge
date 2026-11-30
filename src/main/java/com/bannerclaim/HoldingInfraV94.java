package com.bannerclaim;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

/**
 * Native Phase B extensions on top of v9.3 HoldingInfrastructure, ClaimEvents, and MilitaryHoldingSecurity:
 *  - Live 12-chunk blockade map per owned holding (zero fake data)
 *  - 50% emerald salvage refund on infrastructure demolition (75% with Master Masons)
 *  - Server-side 12-chunk blockade lockout on infrastructure builds/upgrades
 */
public final class HoldingInfraV94 {
    private static final Gson GSON = new Gson();

    private HoldingInfraV94() {}

    public static JsonObject blockadeMap(ServerPlayer player, JsonElement ledgerEl) {
        JsonObject map = new JsonObject();
        if (ledgerEl == null || !ledgerEl.isJsonObject()) return map;
        JsonObject obj = ledgerEl.getAsJsonObject();
        if (!obj.has("entries") || !obj.get("entries").isJsonArray()) return map;
        for (JsonElement el : obj.getAsJsonArray("entries")) {
            if (!el.isJsonObject()) continue;
            JsonObject e = el.getAsJsonObject();
            if (!e.has("mine") || !e.get("mine").getAsBoolean()) continue;
            if (e.has("poi") && e.get("poi").getAsBoolean()) continue;
            String dim = e.has("dimension") ? e.get("dimension").getAsString() : "minecraft:overworld";
            int x = e.has("x") ? e.get("x").getAsInt() : 0;
            int y = e.has("y") ? e.get("y").getAsInt() : 0;
            int z = e.has("z") ? e.get("z").getAsInt() : 0;
            String key = dim + "|" + x + "|" + y + "|" + z;
            boolean blocked = MilitaryHoldingSecurity.isBlockaded(player.server, player.getUUID(), dim, x, z);
            map.addProperty(key, blocked);
        }
        return map;
    }

    public static int computeSalvageRefund(ServerPlayer player, String dimension, int x, int y, int z, String category) {
        if (category == null || category.isBlank()) return 0;
        JsonElement ledgerEl = GSON.toJsonTree(ClaimEvents.ledgerSnapshotForWeb(player.serverLevel(), player));
        if (!ledgerEl.isJsonObject() || !ledgerEl.getAsJsonObject().has("entries")) return 0;

        int tier = 0;
        String charter = "";
        for (JsonElement el : ledgerEl.getAsJsonObject().getAsJsonArray("entries")) {
            if (!el.isJsonObject()) continue;
            JsonObject e = el.getAsJsonObject();
            String dim = e.has("dimension") ? e.get("dimension").getAsString() : "";
            int ex = e.has("x") ? e.get("x").getAsInt() : Integer.MIN_VALUE;
            int ey = e.has("y") ? e.get("y").getAsInt() : Integer.MIN_VALUE;
            int ez = e.has("z") ? e.get("z").getAsInt() : Integer.MIN_VALUE;
            if (!dim.equals(dimension) || ex != x || ey != y || ez != z) continue;
            String infra = e.has("infrastructure") && !e.get("infrastructure").isJsonNull()
                    ? e.get("infrastructure").getAsString() : "";
            for (String part : infra.split(";")) {
                if (part.isBlank()) continue;
                String[] bits = part.split(":");
                if (bits.length >= 2 && bits[0].equalsIgnoreCase(category)) {
                    try { tier = Integer.parseInt(bits[1]); } catch (NumberFormatException ignored) { tier = 0; }
                    charter = bits.length >= 3 ? bits[2] : "";
                    break;
                }
            }
            break;
        }
        if (tier <= 0) return 0;

        int invested = 0;
        JsonElement catEl = GSON.toJsonTree(HoldingInfrastructure.catalog());
        if (catEl.isJsonArray()) {
            JsonArray arr = catEl.getAsJsonArray();
            for (JsonElement ce : arr) {
                if (!ce.isJsonObject()) continue;
                JsonObject entry = ce.getAsJsonObject();
                if (!entry.has("id") || !entry.get("id").getAsString().equalsIgnoreCase(category)) continue;
                if (entry.has("baseCost") && entry.get("baseCost").isJsonObject()) {
                    JsonObject bc = entry.getAsJsonObject("baseCost");
                    if (bc.has("emeralds")) invested += bc.get("emeralds").getAsInt();
                }
                if (tier >= 2 && entry.has("branches") && entry.get("branches").isJsonArray()) {
                    for (JsonElement be : entry.getAsJsonArray("branches")) {
                        if (!be.isJsonObject()) continue;
                        JsonObject branch = be.getAsJsonObject();
                        if (!branch.has("id") || !branch.get("id").getAsString().equalsIgnoreCase(charter)) continue;
                        if (branch.has("costII") && branch.get("costII").isJsonObject()) {
                            JsonObject c2 = branch.getAsJsonObject("costII");
                            if (c2.has("emeralds")) invested += c2.get("emeralds").getAsInt();
                        }
                        if (tier >= 3 && branch.has("costIII") && branch.get("costIII").isJsonObject()) {
                            JsonObject c3 = branch.getAsJsonObject("costIII");
                            if (c3.has("emeralds")) invested += c3.get("emeralds").getAsInt();
                        }
                        break;
                    }
                }
                break;
            }
        }
        if (invested <= 0) return 0;
        DiplomacySnapshotPayload dip = DiplomacyManager.snapshotForWeb(player);
        boolean isMason = dip != null && "master_masons".equalsIgnoreCase(dip.secondary());
        return (int) Math.round(invested * (isMason ? 0.75 : 0.50));
    }

    public static String handleInfrastructure(ServerPlayer player, String dimension, int x, int y, int z,
                                              String category, String operation, String charter) {
        boolean isDemolish = "demolish".equalsIgnoreCase(operation);
        if (!isDemolish) {
            MilitaryHoldingSecurity.requireSecure(player.server, player.getUUID(), dimension, x, z);
        }
        int refund = isDemolish ? computeSalvageRefund(player, dimension, x, y, z, category) : 0;
        String result = ClaimEvents.changeInfrastructure(player, dimension, x, y, z, category, operation, charter);
        if (isDemolish && refund > 0) {
            LedgerV2Data.giveEmeralds(player, refund);
            return result + " Salvaged " + refund + " emeralds.";
        }
        return result;
    }
}
