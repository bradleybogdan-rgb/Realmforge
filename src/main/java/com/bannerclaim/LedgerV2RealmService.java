package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Phases 2 & 3 backend service:
 * Kingdom single heraldry, Customize Hold blueprints, 7 branching infrastructure trees
 * with 50% emerald salvage & 12-chunk blockade lockout, Hold Watch garrison management,
 * live BuiltInRegistries.ITEM gear catalog (hyw:*, siegeweapons:*, minecraft:*, modded),
 * and Customize Regiment / Customize Garrison template CRUD.
 */
public final class LedgerV2RealmService {
    private static final Map<String, Integer> INFRA_BASE_COST = Map.of(
        "FARMS", 140,
        "MARKET", 180,
        "WORKSHOP", 190,
        "BARRACKS", 220,
        "FORT", 260,
        "ADMIN", 200,
        "INTELLIGENCE", 210
    );

    private LedgerV2RealmService() {}

    private static JsonObject ok(ServerPlayer player, String message) {
        JsonObject out = new JsonObject();
        out.addProperty("message", message);
        out.add("snapshot", LedgerV2Data.buildSnapshot(player));
        return out;
    }

    private static void requireNotBlockaded(ServerPlayer player, String holdId) {
        String[] parts = holdId.split(":");
        if (parts.length >= 3) {
            try {
                int z = Integer.parseInt(parts[parts.length - 1]);
                int x = Integer.parseInt(parts[parts.length - 2]);
                String dim = holdId.substring(0, holdId.length() - (parts[parts.length - 2].length() + parts[parts.length - 1].length() + 2));
                if (LedgerV2Data.isHoldBlockaded(player.server, player.getUUID(), dim, x, z)) {
                    throw new IllegalArgumentException("Holding is blockaded by an enemy regiment within 12 chunks.");
                }
            } catch (NumberFormatException ignored) {}
        }
    }

    public static JsonObject saveHeraldry(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        JsonObject h = new JsonObject();
        h.addProperty("pattern", str(body, "pattern", "chevron"));
        h.addProperty("primary", str(body, "primary", "#1F4E5F"));
        h.addProperty("secondary", str(body, "secondary", "#D4AF37"));
        h.addProperty("charge", str(body, "charge", "crown"));
        h.addProperty("chargeColor", str(body, "chargeColor", "#F8F1E3"));
        s.kingdomHeraldry.put(team, h);
        s.setDirty();
        LedgerV2Data.pushChronicle(player.server, "Realm", "Royal Heraldry Reforged",
            "Updated the kingdom's heraldic banner across all holdings.", player.getBlockX(), player.getBlockZ());
        return ok(player, "Kingdom heraldry saved and propagated to all holdings.");
    }

    public static JsonObject saveHoldBlueprint(ServerPlayer player, String holdId, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        s.holdBlueprints.put(holdId, LedgerV2Data.GSON.toJson(body));
        s.setDirty();
        return ok(player, "Saved custom hold blueprint for " + holdId + ".");
    }

    public static JsonObject buildInfra(ServerPlayer player, String holdId, JsonObject body) {
        requireNotBlockaded(player, holdId);
        String category = str(body, "category", "FARMS").toUpperCase();
        int cost = INFRA_BASE_COST.getOrDefault(category, 180);
        if (ClaimEvents.countEmeralds(player) < cost) {
            throw new IllegalArgumentException("Requires " + cost + " emeralds to build " + category + " foundation.");
        }
        ClaimEvents.consumeEmeralds(player, cost);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        List<JsonObject> list = s.holdInfrastructure.computeIfAbsent(holdId, k -> new ArrayList<>());
        if (list.size() >= 7) throw new IllegalArgumentException("All infrastructure slots are occupied.");
        JsonObject inf = new JsonObject();
        inf.addProperty("id", "inf_" + category.toLowerCase() + "_" + System.currentTimeMillis());
        inf.addProperty("category", category);
        inf.addProperty("name", category.charAt(0) + category.substring(1).toLowerCase() + " Foundation");
        inf.addProperty("level", 1);
        inf.addProperty("maxLevel", 5);
        inf.addProperty("effect", "Lv. 1 Foundation active");
        inf.addProperty("upgradeCost", (int) (cost * 1.4));
        inf.addProperty("investedCost", cost);
        list.add(inf);
        s.setDirty();
        return ok(player, "Constructed " + category + " Lv. 1 Foundation for " + cost + " emeralds.");
    }

    public static JsonObject chooseCharter(ServerPlayer player, String holdId, String infraId, JsonObject body) {
        requireNotBlockaded(player, holdId);
        String charterId = str(body, "charterId", "");
        if (charterId.isBlank()) throw new IllegalArgumentException("Missing charterId");
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        List<JsonObject> list = s.holdInfrastructure.getOrDefault(holdId, List.of());
        for (JsonObject inf : list) {
            if (infraId.equals(str(inf, "id", ""))) {
                int cost = inf.has("upgradeCost") ? inf.get("upgradeCost").getAsInt() : 240;
                if (ClaimEvents.countEmeralds(player) < cost) {
                    throw new IllegalArgumentException("Requires " + cost + " emeralds to enact charter.");
                }
                ClaimEvents.consumeEmeralds(player, cost);
                inf.addProperty("charterId", charterId);
                inf.addProperty("charterName", charterId.replace('_', ' '));
                inf.addProperty("level", 2);
                inf.addProperty("investedCost", (inf.has("investedCost") ? inf.get("investedCost").getAsInt() : 0) + cost);
                inf.addProperty("upgradeCost", (int) (cost * 1.35));
                s.setDirty();
                return ok(player, "Enacted permanent Lv. 2 charter: " + charterId + ".");
            }
        }
        throw new IllegalArgumentException("Infrastructure entry not found: " + infraId);
    }

    public static JsonObject upgradeInfra(ServerPlayer player, String holdId, String infraId) {
        requireNotBlockaded(player, holdId);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        for (JsonObject inf : s.holdInfrastructure.getOrDefault(holdId, List.of())) {
            if (infraId.equals(str(inf, "id", ""))) {
                int lvl = inf.has("level") ? inf.get("level").getAsInt() : 1;
                int max = inf.has("maxLevel") ? inf.get("maxLevel").getAsInt() : 5;
                if (lvl >= max) throw new IllegalArgumentException("Already at maximum level.");
                int cost = inf.has("upgradeCost") ? inf.get("upgradeCost").getAsInt() : 250;
                if (ClaimEvents.countEmeralds(player) < cost) {
                    throw new IllegalArgumentException("Requires " + cost + " emeralds to upgrade.");
                }
                ClaimEvents.consumeEmeralds(player, cost);
                inf.addProperty("level", lvl + 1);
                inf.addProperty("investedCost", (inf.has("investedCost") ? inf.get("investedCost").getAsInt() : 0) + cost);
                inf.addProperty("upgradeCost", (int) (cost * 1.35));
                s.setDirty();
                return ok(player, "Upgraded infrastructure to Lv. " + (lvl + 1) + ".");
            }
        }
        throw new IllegalArgumentException("Infrastructure entry not found: " + infraId);
    }

    public static JsonObject deconstructInfra(ServerPlayer player, String holdId, String infraId) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        List<JsonObject> list = s.holdInfrastructure.get(holdId);
        if (list == null) throw new IllegalArgumentException("No infrastructure at holding.");
        for (int i = 0; i < list.size(); i++) {
            JsonObject inf = list.get(i);
            if (infraId.equals(str(inf, "id", ""))) {
                int invested = inf.has("investedCost") ? inf.get("investedCost").getAsInt() : 150;
                int refund = (int) Math.floor(invested * 0.50);
                list.remove(i);
                LedgerV2Data.giveEmeralds(player, refund);
                s.setDirty();
                return ok(player, "Deconstructed infrastructure and salvaged " + refund + " emeralds (50%).");
            }
        }
        throw new IllegalArgumentException("Infrastructure entry not found: " + infraId);
    }

    public static JsonObject setGarrisonTemplate(ServerPlayer player, String holdId, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        s.holdGarrisonTemplate.put(holdId, str(body, "templateId", ""));
        s.setDirty();
        return ok(player, "Assigned Hold Watch garrison template.");
    }

    public static JsonObject reinforceGarrison(ServerPlayer player, String holdId) {
        requireNotBlockaded(player, holdId);
        int cost = 60;
        if (ClaimEvents.countEmeralds(player) < cost) {
            throw new IllegalArgumentException("Reinforcing +6 Hold Watch soldiers costs " + cost + " emeralds.");
        }
        ClaimEvents.consumeEmeralds(player, cost);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        s.holdBonusGarrison.put(holdId, Math.min(30, s.holdBonusGarrison.getOrDefault(holdId, 0) + 6));
        s.setDirty();
        return ok(player, "Reinforced Hold Watch (+6 soldiers) for " + cost + " emeralds.");
    }

    public static JsonObject musterFromGarrison(ServerPlayer player, String holdId) {
        requireNotBlockaded(player, holdId);
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        int bonus = s.holdBonusGarrison.getOrDefault(holdId, 0);
        if (bonus >= 6) s.holdBonusGarrison.put(holdId, bonus - 6);
        List<JsonObject> regs = s.customRegiments.computeIfAbsent(team, k -> new ArrayList<>());
        String rid = "reg_gar_" + System.currentTimeMillis();
        JsonObject r = new JsonObject();
        r.addProperty("id", rid);
        r.addProperty("name", "Watch Detachment " + (regs.size() + 1));
        r.addProperty("doctrine", "Hold Watch");
        r.addProperty("troopClass", "INFANTRY");
        r.addProperty("strength", 10);
        r.addProperty("maxStrength", 10);
        r.addProperty("cohesion", 100);
        r.addProperty("disorganizedStacks", 0);
        r.addProperty("inCombat", false);
        r.addProperty("atFriendlyHoldId", holdId);
        r.addProperty("upkeepPerCycle", 18);
        r.addProperty("stationedAt", holdId);
        JsonObject coords = new JsonObject();
        coords.addProperty("x", player.getBlockX());
        coords.addProperty("z", player.getBlockZ());
        r.add("coords", coords);
        r.addProperty("status", "garrison");
        r.addProperty("combatPower", 110);
        r.addProperty("sightChunks", 8);
        r.addProperty("veteranRank", "Regular");
        regs.add(r);
        s.regimentCohesion.put(rid, 100);
        s.setDirty();
        return ok(player, "Detached Hold Watch soldiers into a new field regiment.");
    }

    public static JsonObject gearCatalogJson() {
        JsonArray items = new JsonArray();
        int count = 0;
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            String ns = id.getNamespace();
            String path = id.getPath();
            boolean relevant = ns.equals("hyw") || ns.equals("hundred_years_war") || ns.equals("siegeweapons")
                || (ns.equals("minecraft") && (path.contains("sword") || path.contains("axe") || path.contains("bow")
                    || path.contains("crossbow") || path.contains("shield") || path.contains("helmet")
                    || path.contains("chestplate") || path.contains("saddle") || path.contains("trident") || path.contains("mace")));
            if (!relevant) continue;
            JsonObject o = new JsonObject();
            o.addProperty("id", id.toString());
            o.addProperty("name", path.replace('_', ' '));
            o.addProperty("mod", ns);
            String cat = path.contains("helmet") ? "helmet"
                : (path.contains("chestplate") || path.contains("armor")) ? "armor"
                : path.contains("shield") ? "offhand"
                : (path.contains("saddle") || path.contains("horse") || path.contains("ballista") || path.contains("catapult") || path.contains("trebuchet")) ? "mount"
                : "weapon";
            o.addProperty("category", cat);
            items.add(o);
            if (++count >= 400) break;
        }
        JsonObject out = new JsonObject();
        out.add("items", items);
        return out;
    }

    public static JsonObject saveRegimentTemplate(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.regimentTemplates.computeIfAbsent(team, k -> new ArrayList<>());
        String id = str(body, "id", "rtpl_" + System.currentTimeMillis());
        body.addProperty("id", id);
        list.removeIf(t -> id.equals(str(t, "id", "")));
        list.add(body);
        s.setDirty();
        return ok(player, "Saved regiment template '" + str(body, "name", id) + "'.");
    }

    public static JsonObject deleteRegimentTemplate(ServerPlayer player, String id) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.regimentTemplates.get(team);
        if (list != null) list.removeIf(t -> id.equals(str(t, "id", "")));
        s.setDirty();
        return ok(player, "Deleted regiment template.");
    }

    public static JsonObject saveGarrisonTemplate(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.garrisonTemplates.computeIfAbsent(team, k -> new ArrayList<>());
        String id = str(body, "id", "gtpl_" + System.currentTimeMillis());
        body.addProperty("id", id);
        list.removeIf(t -> id.equals(str(t, "id", "")));
        list.add(body);
        s.setDirty();
        return ok(player, "Saved garrison template '" + str(body, "name", id) + "'.");
    }

    public static JsonObject deleteGarrisonTemplate(ServerPlayer player, String id) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        List<JsonObject> list = s.garrisonTemplates.get(team);
        if (list != null) list.removeIf(t -> id.equals(str(t, "id", "")));
        s.setDirty();
        return ok(player, "Deleted garrison template.");
    }

    private static String str(JsonObject o, String k, String def) {
        return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : def;
    }
}
