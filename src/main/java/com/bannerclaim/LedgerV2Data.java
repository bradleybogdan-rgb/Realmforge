package com.bannerclaim;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative SavedData for the Realmforge Ledger v2 (Phases 1-7):
 * Kingdom heraldry & directives, Hold blueprints & branching infrastructure,
 * Regiment/Garrison templates, Battalions & cohesion, Trade convoys & Pooled Markets,
 * Organic diplomacy/covert state, and Player Ascendancy/Faith/Renown journeys.
 * Stored as a single JSON payload inside CompoundTag for 100% backwards compatibility.
 */
public final class LedgerV2Data {
    private static final String DATA_NAME = "bannerclaim_ledger_v2";
    static final Gson GSON = new Gson();
    private static final SavedData.Factory<State> FACTORY = new SavedData.Factory<>(State::new, State::load, null);

    private LedgerV2Data() {}

    public static final class State extends SavedData {
        public int cycleDay = 1;
        public final Map<String, JsonObject> kingdomHeraldry = new LinkedHashMap<>();
        public final Map<String, String> kingdomDirectives = new LinkedHashMap<>();
        public final Map<String, String> holdBlueprints = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> holdInfrastructure = new LinkedHashMap<>();
        public final Map<String, String> holdGarrisonTemplate = new LinkedHashMap<>();
        public final Map<String, Integer> holdBonusGarrison = new LinkedHashMap<>();
        public final Map<String, Integer> holdSabotagedUntil = new LinkedHashMap<>();
        public final Map<String, Integer> holdOpenGateUntil = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> regimentTemplates = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> garrisonTemplates = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> battalions = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> customRegiments = new LinkedHashMap<>();
        public final Map<String, Integer> regimentCohesion = new LinkedHashMap<>();
        public final Map<String, Integer> regimentDisorganized = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> convoys = new LinkedHashMap<>();
        public final Map<String, List<JsonObject>> marketStock = new LinkedHashMap<>();
        public final Map<String, Integer> villageStandingDelta = new LinkedHashMap<>();
        public final Map<String, JsonObject> diplomacyExt = new LinkedHashMap<>();
        public final Map<String, JsonObject> playerJourneys = new LinkedHashMap<>();
        public final List<JsonObject> chronicle = new ArrayList<>();

        public State() {}

        static State load(CompoundTag tag, HolderLookup.Provider registries) {
            State s = new State();
            if (!tag.contains("ledgerV2Json")) return s;
            try {
                JsonObject root = JsonParser.parseString(tag.getString("ledgerV2Json")).getAsJsonObject();
                if (root.has("cycleDay")) s.cycleDay = Math.max(1, root.get("cycleDay").getAsInt());
                readObjMap(root, "kingdomHeraldry", s.kingdomHeraldry);
                readStrMap(root, "kingdomDirectives", s.kingdomDirectives);
                readStrMap(root, "holdBlueprints", s.holdBlueprints);
                readListMap(root, "holdInfrastructure", s.holdInfrastructure);
                readStrMap(root, "holdGarrisonTemplate", s.holdGarrisonTemplate);
                readIntMap(root, "holdBonusGarrison", s.holdBonusGarrison);
                readIntMap(root, "holdSabotagedUntil", s.holdSabotagedUntil);
                readIntMap(root, "holdOpenGateUntil", s.holdOpenGateUntil);
                readListMap(root, "regimentTemplates", s.regimentTemplates);
                readListMap(root, "garrisonTemplates", s.garrisonTemplates);
                readListMap(root, "battalions", s.battalions);
                readListMap(root, "customRegiments", s.customRegiments);
                readIntMap(root, "regimentCohesion", s.regimentCohesion);
                readIntMap(root, "regimentDisorganized", s.regimentDisorganized);
                readListMap(root, "convoys", s.convoys);
                readListMap(root, "marketStock", s.marketStock);
                readIntMap(root, "villageStandingDelta", s.villageStandingDelta);
                readObjMap(root, "diplomacyExt", s.diplomacyExt);
                readObjMap(root, "playerJourneys", s.playerJourneys);
                if (root.has("chronicle") && root.get("chronicle").isJsonArray()) {
                    for (JsonElement e : root.getAsJsonArray("chronicle")) {
                        if (e.isJsonObject()) s.chronicle.add(e.getAsJsonObject());
                    }
                }
            } catch (Exception ex) {
                BannerClaim.LOGGER.warn("LedgerV2Data load fallback: {}", ex.getMessage());
            }
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            JsonObject root = new JsonObject();
            root.addProperty("cycleDay", cycleDay);
            root.add("kingdomHeraldry", writeObjMap(kingdomHeraldry));
            root.add("kingdomDirectives", writeStrMap(kingdomDirectives));
            root.add("holdBlueprints", writeStrMap(holdBlueprints));
            root.add("holdInfrastructure", writeListMap(holdInfrastructure));
            root.add("holdGarrisonTemplate", writeStrMap(holdGarrisonTemplate));
            root.add("holdBonusGarrison", writeIntMap(holdBonusGarrison));
            root.add("holdSabotagedUntil", writeIntMap(holdSabotagedUntil));
            root.add("holdOpenGateUntil", writeIntMap(holdOpenGateUntil));
            root.add("regimentTemplates", writeListMap(regimentTemplates));
            root.add("garrisonTemplates", writeListMap(garrisonTemplates));
            root.add("battalions", writeListMap(battalions));
            root.add("customRegiments", writeListMap(customRegiments));
            root.add("regimentCohesion", writeIntMap(regimentCohesion));
            root.add("regimentDisorganized", writeIntMap(regimentDisorganized));
            root.add("convoys", writeListMap(convoys));
            root.add("marketStock", writeListMap(marketStock));
            root.add("villageStandingDelta", writeIntMap(villageStandingDelta));
            root.add("diplomacyExt", writeObjMap(diplomacyExt));
            root.add("playerJourneys", writeObjMap(playerJourneys));
            JsonArray chr = new JsonArray();
            for (JsonObject c : chronicle) chr.add(c);
            root.add("chronicle", chr);
            tag.putString("ledgerV2Json", GSON.toJson(root));
            return tag;
        }

        private static void readObjMap(JsonObject root, String key, Map<String, JsonObject> out) {
            if (!root.has(key) || !root.get(key).isJsonObject()) return;
            for (var e : root.getAsJsonObject(key).entrySet()) {
                if (e.getValue().isJsonObject()) out.put(e.getKey(), e.getValue().getAsJsonObject());
            }
        }
        private static void readStrMap(JsonObject root, String key, Map<String, String> out) {
            if (!root.has(key) || !root.get(key).isJsonObject()) return;
            for (var e : root.getAsJsonObject(key).entrySet()) {
                if (e.getValue().isJsonPrimitive()) out.put(e.getKey(), e.getValue().getAsString());
            }
        }
        private static void readIntMap(JsonObject root, String key, Map<String, Integer> out) {
            if (!root.has(key) || !root.get(key).isJsonObject()) return;
            for (var e : root.getAsJsonObject(key).entrySet()) {
                if (e.getValue().isJsonPrimitive()) out.put(e.getKey(), e.getValue().getAsInt());
            }
        }
        private static void readListMap(JsonObject root, String key, Map<String, List<JsonObject>> out) {
            if (!root.has(key) || !root.get(key).isJsonObject()) return;
            for (var e : root.getAsJsonObject(key).entrySet()) {
                if (!e.getValue().isJsonArray()) continue;
                List<JsonObject> list = new ArrayList<>();
                for (JsonElement item : e.getValue().getAsJsonArray()) {
                    if (item.isJsonObject()) list.add(item.getAsJsonObject());
                }
                out.put(e.getKey(), list);
            }
        }
        private static JsonObject writeObjMap(Map<String, JsonObject> m) {
            JsonObject o = new JsonObject(); m.forEach(o::add); return o;
        }
        private static JsonObject writeStrMap(Map<String, String> m) {
            JsonObject o = new JsonObject(); m.forEach(o::addProperty); return o;
        }
        private static JsonObject writeIntMap(Map<String, Integer> m) {
            JsonObject o = new JsonObject(); m.forEach(o::addProperty); return o;
        }
        private static JsonObject writeListMap(Map<String, List<JsonObject>> m) {
            JsonObject o = new JsonObject();
            m.forEach((k, v) -> { JsonArray a = new JsonArray(); for (JsonObject x : v) a.add(x); o.add(k, a); });
            return o;
        }
    }

    public static State state(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static void markDirty(MinecraftServer server) {
        state(server).setDirty();
    }

    public static String teamKey(ServerPlayer player) {
        String team = DiplomacyManager.kingdomForOwner(player.server, player.getUUID());
        return (team == null || team.isBlank()) ? ("solo_" + player.getUUID()) : team;
    }

    public static boolean isHoldBlockaded(MinecraftServer server, UUID owner, String dim, int x, int z) {
        try {
            return MilitaryHoldingSecurity.isBlockaded(server, owner, dim, x, z);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int battalionCombinedCohesion(State s, JsonObject battalion, Map<String, Integer> strengthByRegiment) {
        if (!battalion.has("regimentIds") || !battalion.get("regimentIds").isJsonArray()) return 100;
        long num = 0, den = 0;
        for (JsonElement e : battalion.getAsJsonArray("regimentIds")) {
            String rid = e.getAsString();
            int coh = s.regimentCohesion.getOrDefault(rid, 100);
            int str = Math.max(1, strengthByRegiment.getOrDefault(rid, 10));
            num += (long) coh * str;
            den += str;
        }
        return den <= 0 ? 100 : (int) Math.round((double) num / den);
    }

    public static boolean canBattalionSiege(State s, JsonObject battalion, Map<String, Integer> strengthByRegiment) {
        return battalionCombinedCohesion(s, battalion, strengthByRegiment) >= 60;
    }

    public static void pushChronicle(MinecraftServer server, String category, String title, String detail, int x, int z) {
        State s = state(server);
        JsonObject entry = new JsonObject();
        entry.addProperty("id", "chr_" + System.currentTimeMillis() + "_" + (s.chronicle.size() + 1));
        entry.addProperty("day", s.cycleDay);
        entry.addProperty("category", category);
        entry.addProperty("title", title);
        entry.addProperty("detail", detail);
        JsonArray tags = new JsonArray();
        String tagLabel = (category != null && !category.isBlank())
                ? Character.toUpperCase(category.charAt(0)) + category.substring(1)
                : "Realm";
        tags.add(tagLabel);
        entry.add("tags", tags);
        JsonObject loc = new JsonObject();
        loc.addProperty("label", title != null ? title : "Realm");
        loc.addProperty("x", x);
        loc.addProperty("z", z);
        entry.add("location", loc);
        s.chronicle.add(0, entry);
        while (s.chronicle.size() > 120) s.chronicle.remove(s.chronicle.size() - 1);
        s.setDirty();
    }

    public static void giveEmeralds(ServerPlayer player, int amount) {
        int remaining = Math.max(0, amount);
        while (remaining > 0) {
            int stackSize = Math.min(64, remaining);
            ItemStack stack = new ItemStack(Items.EMERALD, stackSize);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
            remaining -= stackSize;
        }
    }

    public static JsonObject defaultHeraldry() {
        JsonObject h = new JsonObject();
        h.addProperty("pattern", "chevron");
        h.addProperty("primary", "#1F4E5F");
        h.addProperty("secondary", "#D4AF37");
        h.addProperty("charge", "crown");
        h.addProperty("chargeColor", "#F8F1E3");
        return h;
    }

    public static JsonObject getOrCreateJourney(State s, UUID playerId) {
        return s.playerJourneys.computeIfAbsent(playerId.toString(), k -> {
            JsonObject j = new JsonObject();
            j.addProperty("skillPointsAvailable", 6);
            JsonArray runes = new JsonArray();
            runes.add("core_heart");
            j.add("unlockedRuneIds", runes);
            j.addProperty("boundMortalCallingId", "vanguard");
            j.addProperty("boundSupernaturalCallingId", "");
            j.addProperty("selectedSupernaturalMantle", "");
            j.addProperty("activeFaithId", "solaris");
            j.addProperty("faithPiety", 25);
            j.addProperty("regionalRenown", 120);
            j.addProperty("notoriety", 0);
            j.addProperty("activeTitle", "Warden of the Frontier");
            return j;
        });
    }

    public static JsonObject getOrCreateDipExt(State s, String team, String realmId) {
        return s.diplomacyExt.computeIfAbsent(team + "|" + realmId, k -> {
            JsonObject d = new JsonObject();
            d.addProperty("giftCooldownCycles", 0);
            d.addProperty("giftGoodwill", 0);
            d.addProperty("tradeGoodwill", 0);
            d.addProperty("subsidyGoodwill", 0);
            d.addProperty("subsidized", false);
            d.addProperty("embargoed", false);
            d.addProperty("marqueActive", false);
            d.addProperty("blockaded", false);
            d.addProperty("intelRevealedCycles", 0);
            d.addProperty("aiPersonality", "feudal_suzerain");
            return d;
        });
    }

    public static List<JsonObject> getOrCreateMarket(State s, String team) {
        return s.marketStock.computeIfAbsent(team, k -> {
            List<JsonObject> list = new ArrayList<>();
            list.add(mkCommodity("grain", "Heartland Grain", "grain", "Grain", 60, 120, 4, 12, 20));
            list.add(mkCommodity("timber", "Seasoned Timber", "timber", "Timber", 50, 120, 5, 10, 18));
            list.add(mkCommodity("stone", "Cut Ashlar Stone", "stone", "Stone", 45, 100, 6, 8, 16));
            list.add(mkCommodity("iron", "Forged Iron Ingots", "iron", "Iron", 30, 80, 12, 6, 14));
            list.add(mkCommodity("textiles", "Dyed Wool & Linen", "textiles", "Textiles", 25, 80, 10, 5, 12));
            list.add(mkCommodity("luxury", "Spices & Fine Wine", "luxury", "Luxury", 15, 60, 22, 3, 10));
            return list;
        });
    }

    private static JsonObject mkCommodity(String id, String name, String spec, String specLabel,
                                          int stock, int maxStock, int price, int dom, int conv) {
        JsonObject c = new JsonObject();
        c.addProperty("id", id);
        c.addProperty("name", name);
        c.addProperty("specialty", spec);
        c.addProperty("specialtyLabel", specLabel);
        c.addProperty("stock", stock);
        c.addProperty("maxStock", maxStock);
        c.addProperty("unitPrice", price);
        c.addProperty("domesticRestockPerCycle", dom);
        c.addProperty("convoyRestockPerTrip", conv);
        c.addProperty("supplyOriginSummary", "Domestic 512m Village Ring & Trade Convoys");
        return c;
    }

    /** Assemble the canonical LedgerSnapshot JSON matching src/types/ledger.ts from live server state. */
    public static JsonObject buildSnapshot(ServerPlayer player) {
        State s = state(player.server);
        String team = teamKey(player);
        DiplomacySnapshotPayload dip = DiplomacyManager.snapshotForWeb(player);
        String culture = LedgerV94Ext.playerCulture(player);
        String rgb = LedgerV94Ext.playerRgbColor(player);
        int playerEmeralds = ClaimEvents.countEmeralds(player);

        JsonObject snap = new JsonObject();
        snap.addProperty("day", s.cycleDay);
        snap.addProperty("playerName", player.getName().getString());
        snap.addProperty("isLeader", dip.leader());
        snap.addProperty("hasKingdom", dip.myTeam() != null && !dip.myTeam().isBlank());
        snap.addProperty("foundingCost", PlayerHoldingConstruction.foundingCost(player));
        snap.addProperty("playerEmeralds", playerEmeralds);

        // 1. Kingdom (clean-slate when no kingdom founded yet!)
        boolean hasKing = dip.myTeam() != null && !dip.myTeam().isBlank();
        JsonObject kingdom = new JsonObject();
        kingdom.addProperty("id", hasKing ? team : "");
        kingdom.addProperty("name", hasKing && dip.displayName() != null && !dip.displayName().isBlank() ? dip.displayName() : "No Kingdom Founded");
        String normCulture = hasKing && culture != null && !culture.isBlank() ? culture : "";
        kingdom.addProperty("culture", normCulture);
        kingdom.addProperty("cultureName", !normCulture.isEmpty() ? Character.toUpperCase(normCulture.charAt(0)) + normCulture.substring(1) : "None");
        String normColor = hasKing && rgb != null && rgb.startsWith("#") && rgb.length() == 7 ? rgb : "#8E9EAD";
        kingdom.addProperty("color", normColor);
        kingdom.addProperty("rgbColor", normColor);
        kingdom.addProperty("treasury", playerEmeralds);
        kingdom.addProperty("directive", s.kingdomDirectives.getOrDefault(team, "manual"));
        kingdom.addProperty("majorTraditionId", hasKing && dip.primary() != null ? dip.primary() : "");
        kingdom.addProperty("minorTraditionId", hasKing && dip.secondary() != null ? dip.secondary() : "");
        kingdom.addProperty("charterSupportCount", 0);
        kingdom.addProperty("charterRequired", 3);
        kingdom.add("heraldry", s.kingdomHeraldry.computeIfAbsent(team, k -> defaultHeraldry()));
        snap.add("kingdom", kingdom);

        // 2. Members
        JsonArray members = new JsonArray();
        if (dip.members() != null) {
            for (var m : dip.members()) {
                JsonObject mo = new JsonObject();
                mo.addProperty("id", m);
                mo.addProperty("name", m);
                mo.addProperty("role", m.equalsIgnoreCase(player.getName().getString()) && dip.leader() ? "Sovereign" : "Vassal Lord");
                mo.addProperty("online", true);
                members.add(mo);
            }
        }
        snap.add("members", members);

        // 3. Holdings (live from ClaimEvents + PlayerHoldingConstruction + LedgerV2Data)
        JsonArray holdings = new JsonArray();
        JsonElement ledgerEl = GSON.toJsonTree(ClaimEvents.ledgerSnapshotForWeb(player.serverLevel(), player));
        int holdIdx = 0;
        if (ledgerEl.isJsonObject() && ledgerEl.getAsJsonObject().has("entries")) {
            for (JsonElement e : ledgerEl.getAsJsonObject().getAsJsonArray("entries")) {
                if (!e.isJsonObject()) continue;
                JsonObject he = e.getAsJsonObject();
                if (!he.has("mine") || !he.get("mine").getAsBoolean()) continue;
                String dim = he.has("dimension") ? he.get("dimension").getAsString() : "minecraft:overworld";
                int hx = he.has("x") ? he.get("x").getAsInt() : 0;
                int hz = he.has("z") ? he.get("z").getAsInt() : 0;
                String hname = he.has("name") ? he.get("name").getAsString() : ("Hold " + (holdIdx + 1));
                String hid = dim + ":" + hx + ":" + hz;
                JsonObject rec = new JsonObject();
                rec.addProperty("id", hid);
                rec.addProperty("name", hname);
                rec.addProperty("isCapital", holdIdx == 0);
                int size = he.has("sizeChunks") ? he.get("sizeChunks").getAsInt() : 11;
                int tier = size >= 22 ? 4 : size >= 18 ? 3 : size >= 14 ? 2 : 1;
                rec.addProperty("tier", tier);
                rec.addProperty("culture", culture);
                JsonObject coords = new JsonObject();
                coords.addProperty("x", hx);
                coords.addProperty("z", hz);
                rec.add("coords", coords);
                rec.addProperty("biomeLabel", dim.replace("minecraft:", ""));
                rec.addProperty("grossIncome", he.has("emeralds") ? Math.max(40, he.get("emeralds").getAsInt()) : 85);
                rec.addProperty("upkeep", 25);
                int baseGar = PlayerHoldingConstruction.stationedStrength(player.server, dim, hx, hz);
                int bonusGar = s.holdBonusGarrison.getOrDefault(hid, 0);
                rec.addProperty("garrisonStrength", baseGar + bonusGar);
                rec.addProperty("garrisonCap", 30);
                if (s.holdGarrisonTemplate.containsKey(hid)) rec.addProperty("garrisonTemplateId", s.holdGarrisonTemplate.get(hid));
                rec.addProperty("development", he.has("growth") ? he.get("growth").getAsInt() : 10);
                rec.addProperty("blockaded", isHoldBlockaded(player.server, player.getUUID(), dim, hx, hz));
                rec.addProperty("hasCustomBlueprint", s.holdBlueprints.containsKey(hid));
                JsonArray infraArr = new JsonArray();
                for (JsonObject inf : s.holdInfrastructure.getOrDefault(hid, List.of())) infraArr.add(inf);
                rec.add("infrastructure", infraArr);
                holdings.add(rec);
                holdIdx++;
            }
        }
        // Also include active under-construction player holdings
        JsonArray consArr = PlayerHoldingConstruction.forWeb(player);
        for (JsonElement ce : consArr) {
            if (!ce.isJsonObject()) continue;
            JsonObject cp = ce.getAsJsonObject();
            if (cp.has("completed") && cp.get("completed").getAsBoolean()) continue;
            String dim = cp.get("dimension").getAsString();
            int hx = cp.get("x").getAsInt(), hz = cp.get("z").getAsInt();
            String hid = dim + ":" + hx + ":" + hz;
            JsonObject rec = new JsonObject();
            rec.addProperty("id", hid);
            rec.addProperty("name", cp.get("name").getAsString());
            rec.addProperty("isCapital", false);
            rec.addProperty("tier", 1);
            rec.addProperty("culture", culture);
            JsonObject coords = new JsonObject(); coords.addProperty("x", hx); coords.addProperty("z", hz);
            rec.add("coords", coords);
            rec.addProperty("biomeLabel", dim.replace("minecraft:", ""));
            rec.addProperty("grossIncome", 0);
            rec.addProperty("upkeep", 10);
            rec.addProperty("garrisonStrength", cp.has("garrisonStrength") ? cp.get("garrisonStrength").getAsInt() : 10);
            rec.addProperty("garrisonCap", cp.has("garrisonCapacity") ? cp.get("garrisonCapacity").getAsInt() : 10);
            rec.addProperty("development", 1);
            rec.addProperty("blockaded", cp.has("blockaded") && cp.get("blockaded").getAsBoolean());
            rec.addProperty("hasCustomBlueprint", s.holdBlueprints.containsKey(hid));
            JsonObject uc = new JsonObject();
            uc.addProperty("project", "Founding Outpost");
            uc.addProperty("progressPct", cp.has("progress") ? cp.get("progress").getAsInt() : 0);
            uc.addProperty("cyclesLeft", Math.max(1, (100 - (cp.has("progress") ? cp.get("progress").getAsInt() : 0)) / 34));
            rec.add("underConstruction", uc);
            rec.add("infrastructure", new JsonArray());
            holdings.add(rec);
        }
        snap.add("holdings", holdings);

        // 4. Real Discovered Villages (WorldChronicle via EconomyV94 — empty if none discovered)
        JsonArray liveCompanies = PatrolManager.webCompanies(player);
        JsonObject milV94 = MilitaryV94.militarySnapshot(player, liveCompanies);
        JsonObject ecoV94 = EconomyV94.economySnapshot(player, ledgerEl, liveCompanies, dip);
        JsonObject dipV94 = DiplomacyV94.diplomacyExtMap(player, dip);

        JsonArray villagesArr = new JsonArray();
        if (ecoV94.has("villages") && ecoV94.get("villages").isJsonArray()) {
            for (JsonElement ve : ecoV94.getAsJsonArray("villages")) {
                if (!ve.isJsonObject()) continue;
                JsonObject v = ve.getAsJsonObject();
                JsonObject vo = new JsonObject();
                vo.addProperty("id", v.get("key").getAsString());
                vo.addProperty("name", v.get("name").getAsString());
                JsonObject vc = new JsonObject();
                vc.addProperty("x", v.get("x").getAsInt());
                vc.addProperty("z", v.get("z").getAsInt());
                vo.add("coords", vc);
                vo.addProperty("biomeName", v.get("dimension").getAsString().replace("minecraft:", ""));
                vo.addProperty("specialty", "grain");
                vo.addProperty("specialtyLabel", "Regional Goods");
                int stand = v.get("localStanding").getAsInt();
                boolean within = v.get("withinInfluence").getAsBoolean();
                vo.addProperty("localStanding", stand);
                vo.addProperty("influencePct", within ? 100 : 0);
                vo.addProperty("distanceFromNearestHold", Math.max(0, v.get("distanceBlocks").getAsInt()));
                vo.addProperty("nearestHoldName", v.get("nearestHoldName").getAsString());
                vo.addProperty("status", within ? "within_influence" : "independent");
                vo.addProperty("supportsCharter", within);
                villagesArr.add(vo);
            }
        }
        snap.add("villages", villagesArr);

        // 5. Dynamic Pooled Markets (ONLY from bound 512m villages and connected active trade convoys; starts at 0 stock until caravans arrive)
        JsonArray marketArr = new JsonArray();
        Map<String, Integer> deliveredStock = new HashMap<>();
        for (JsonObject saved : s.marketStock.getOrDefault(team, List.of())) {
            if (saved.has("id") && saved.has("stock")) {
                deliveredStock.put(saved.get("id").getAsString(), Math.max(0, saved.get("stock").getAsInt()));
            }
        }
        if (ecoV94.has("villages") && ecoV94.get("villages").isJsonArray()) {
            for (JsonElement ve : ecoV94.getAsJsonArray("villages")) {
                if (!ve.isJsonObject()) continue;
                JsonObject v = ve.getAsJsonObject();
                if (!v.has("withinInfluence") || !v.get("withinInfluence").getAsBoolean()) continue;
                String vKey = v.get("key").getAsString();
                String vName = v.get("name").getAsString();
                String cid = "vil_" + Math.abs(vKey.hashCode());
                int curStock = deliveredStock.getOrDefault(cid, 0);
                JsonObject c = mkCommodity(cid, vName + " Produce", "grain", "Village Supply",
                        curStock, 120, 5, 10, 0);
                c.addProperty("supplyOriginSummary", "Bound village within 512m (" + vName + ") — restocks on caravan arrival");
                marketArr.add(c);
            }
        }
        if (ecoV94.has("convoys") && ecoV94.get("convoys").isJsonArray()) {
            for (JsonElement ce : ecoV94.getAsJsonArray("convoys")) {
                if (!ce.isJsonObject()) continue;
                JsonObject conv = ce.getAsJsonObject();
                String destName = conv.has("destinationName") ? conv.get("destinationName").getAsString() : "Foreign Realm";
                String cid = "conv_" + conv.get("id").getAsString();
                int curStock = deliveredStock.getOrDefault(cid, 0);
                JsonObject c = mkCommodity(cid, destName + " Imports", "luxury", "Trade Convoy",
                        curStock, 100, 12, 0, 18);
                c.addProperty("supplyOriginSummary", "Connected trade route to " + destName + " — fills when caravan arrives");
                marketArr.add(c);
            }
        }
        snap.add("marketStock", marketArr);

        JsonArray convoyArr = new JsonArray();
        if (ecoV94.has("convoys") && ecoV94.get("convoys").isJsonArray()) {
            for (JsonElement ce : ecoV94.getAsJsonArray("convoys")) {
                if (!ce.isJsonObject()) continue;
                JsonObject c = ce.getAsJsonObject();
                JsonObject co = new JsonObject();
                co.addProperty("id", c.get("id").getAsString());
                co.addProperty("name", c.get("name").getAsString());
                co.addProperty("originHoldId", c.get("originName").getAsString());
                co.addProperty("originName", c.get("originName").getAsString());
                co.addProperty("destinationName", c.get("destinationName").getAsString());
                co.addProperty("destinationRealm", c.get("destinationName").getAsString());
                JsonObject cc = new JsonObject();
                cc.addProperty("x", c.get("x").getAsInt());
                cc.addProperty("z", c.get("z").getAsInt());
                co.add("coords", cc);
                co.addProperty("cargoOut", "Trade Goods");
                co.addProperty("cargoReturn", "Emeralds");
                co.addProperty("estimatedProfit", 150);
                co.addProperty("progressPct", 0);
                co.addProperty("status", c.has("threatWarning") ? "rerouting" : "outbound");
                co.addProperty("threatAware", !c.has("threatAware") || c.get("threatAware").getAsBoolean());
                co.add("avoidRealmIds", new JsonArray());
                if (c.has("threatWarning")) co.addProperty("threatWarning", c.get("threatWarning").getAsString());
                co.add("escortRegimentIds", c.has("escorts") ? c.get("escorts") : new JsonArray());
                co.add("waypoints", c.has("waypoints") ? c.get("waypoints") : new JsonArray());
                convoyArr.add(co);
            }
        }
        snap.add("convoys", convoyArr);

        // 6. Regiments (ONLY live PatrolManager HYW companies — zero fake custom regiments)
        JsonArray regiments = new JsonArray();
        for (JsonElement ce : liveCompanies) {
            if (!ce.isJsonObject()) continue;
            JsonObject co = ce.getAsJsonObject();
            String rname = co.has("name") ? co.get("name").getAsString() : "Regiment";
            JsonObject r = new JsonObject();
            r.addProperty("id", rname);
            r.addProperty("name", rname);
            r.addProperty("doctrine", co.has("doctrine") ? co.get("doctrine").getAsString() : "Line Infantry");
            r.addProperty("troopClass", "INFANTRY");
            int str = co.has("strength") ? co.get("strength").getAsInt() : 0;
            r.addProperty("strength", str);
            r.addProperty("maxStrength", Math.max(str, 10));
            r.addProperty("cohesion", co.has("cohesion") ? co.get("cohesion").getAsInt() : 100);
            r.addProperty("disorganizedStacks", co.has("disorganizedStacks") ? co.get("disorganizedStacks").getAsInt() : 0);
            r.addProperty("inCombat", co.has("inCombat") && co.get("inCombat").getAsBoolean());
            r.addProperty("upkeepPerCycle", str * 2);
            r.addProperty("stationedAt", co.has("stationedAt") && !co.get("stationedAt").isJsonNull() ? co.get("stationedAt").getAsString() : "Field");
            JsonObject coords = new JsonObject();
            coords.addProperty("x", co.has("x") ? co.get("x").getAsInt() : player.getBlockX());
            coords.addProperty("z", co.has("z") ? co.get("z").getAsInt() : player.getBlockZ());
            r.add("coords", coords);
            r.addProperty("status", co.has("marching") && co.get("marching").getAsBoolean() ? "campaign" : "patrol");
            r.addProperty("combatPower", str * 12);
            r.addProperty("sightChunks", co.has("effectiveSightChunks") ? (int) Math.round(co.get("effectiveSightChunks").getAsDouble()) : 8);
            r.addProperty("veteranRank", co.has("veteranRank") ? co.get("veteranRank").getAsString() : "Recruit");
            regiments.add(r);
        }
        snap.add("regiments", regiments);

        // 7. Battalions (ONLY real BattalionManager slots via MilitaryV94 — empty if none formed)
        JsonArray batArr = new JsonArray();
        if (milV94.has("battalions") && milV94.get("battalions").isJsonArray()) {
            for (JsonElement be : milV94.getAsJsonArray("battalions")) {
                if (!be.isJsonObject()) continue;
                JsonObject b = be.getAsJsonObject();
                int slot = b.get("slot").getAsInt();
                JsonObject bo = new JsonObject();
                bo.addProperty("id", "bat_" + slot);
                bo.addProperty("slot", slot);
                bo.addProperty("name", "Battalion " + slot);
                bo.addProperty("specialization", b.get("specialization").getAsString());
                bo.addProperty("autoCommand", false);
                bo.add("regimentIds", b.getAsJsonArray("memberNames"));
                bo.addProperty("formationPreset", "combined_arms");
                bo.add("placements", new JsonArray());
                bo.addProperty("locationLabel", b.get("dimension").getAsString().replace("minecraft:", ""));
                JsonObject bc = new JsonObject();
                bc.addProperty("x", b.get("x").getAsInt());
                bc.addProperty("z", b.get("z").getAsInt());
                bo.add("coords", bc);
                bo.addProperty("order", "Form Up");
                batArr.add(bo);
            }
        }
        snap.add("battalions", batArr);

        // Real saved HYW regiment & garrison doctrines from DiplomacyManager.companyPlansForWeb(player)
        JsonArray regTplArr = new JsonArray();
        JsonArray garTplArr = new JsonArray();
        JsonElement plansEl = GSON.toJsonTree(DiplomacyManager.companyPlansForWeb(player));
        if (plansEl.isJsonObject()) {
            for (var entry : plansEl.getAsJsonObject().entrySet()) {
                String planName = entry.getKey();
                if (!entry.getValue().isJsonArray()) continue;
                JsonArray arr = entry.getValue().getAsJsonArray();
                JsonArray slotNames = new JsonArray();
                int filled = 0;
                for (JsonElement se : arr) {
                    String itemId = se.isJsonPrimitive() ? se.getAsString()
                            : (se.isJsonObject() && se.getAsJsonObject().has("item") ? se.getAsJsonObject().get("item").getAsString() : "");
                    if (itemId != null && !itemId.isBlank()) {
                        filled++;
                        slotNames.add(itemId);
                    }
                }
                if (filled <= 0) continue;
                JsonObject tpl = new JsonObject();
                tpl.addProperty("id", planName);
                tpl.addProperty("name", planName);
                tpl.addProperty("troopClass", "INFANTRY");
                tpl.addProperty("soldiers", filled);
                tpl.addProperty("cost", filled * 50);
                tpl.addProperty("upkeep", filled * 2);
                tpl.addProperty("combatPower", filled * 12);
                tpl.addProperty("summary", "Saved HYW doctrine (" + filled + " soldiers)");
                tpl.add("slots", slotNames);
                regTplArr.add(tpl);

                JsonObject gTpl = new JsonObject();
                gTpl.addProperty("id", planName);
                gTpl.addProperty("name", planName);
                gTpl.addProperty("summary", "HYW Garrison Doctrine (" + filled + " units)");
                gTpl.addProperty("siegeDefenseBonus", Math.min(40, filled * 2));
                gTpl.addProperty("reinforceCostPer6", 150);
                gTpl.addProperty("upkeepPer10", 20);
                gTpl.add("unitSlots", new JsonArray());
                garTplArr.add(gTpl);
            }
        }
        snap.add("regimentTemplates", regTplArr);
        snap.add("garrisonTemplates", garTplArr);

        // 8. Foreign Realms (ONLY real DiplomacySnapshotPayload kingdoms + real discovered foreign holdings)
        String[] realmPalette = {"#9F3B3B", "#3B7A6F", "#5C7FA3", "#917CC4", "#C4964C", "#6E9F58"};
        String[] personalities = {"mercantile_hegemon", "iron_raider", "fortress_isolationist", "shadow_schemer", "feudal_suzerain"};
        String[] patterns = {"per_pale", "chevron", "per_fess", "cross", "quartered"};
        String[] charges = {"crown", "oak", "anchor", "tower", "sword", "sun", "crescent", "axe"};
        JsonArray realms = new JsonArray();
        if (dip.kingdoms() != null) {
            for (var k : dip.kingdoms()) {
                if (k.id().equals(dip.myTeam())) continue;
                int hcode = Math.abs(k.id().hashCode());
                String rName = k.name() != null && !k.name().isBlank() ? k.name() : k.id();
                String rColor = realmPalette[hcode % realmPalette.length];
                JsonObject ro = new JsonObject();
                ro.addProperty("id", k.id());
                ro.addProperty("name", rName);
                ro.addProperty("color", rColor);
                JsonObject rh = new JsonObject();
                rh.addProperty("pattern", patterns[hcode % patterns.length]);
                rh.addProperty("primary", rColor);
                rh.addProperty("secondary", "#263547");
                rh.addProperty("charge", charges[hcode % charges.length]);
                rh.addProperty("chargeColor", "#E8C268");
                ro.add("heraldry", rh);
                ro.addProperty("culture", "Crownward");
                String st = DiplomacyManager.kingdomStatus(player.server, team, k.id());
                int sc = DiplomacyManager.score(player.server, team, k.id());
                ro.addProperty("relation", st != null ? st : "NEUTRAL");
                ro.addProperty("score", sc);
                JsonObject dext = dipV94.has(k.id()) ? dipV94.getAsJsonObject(k.id()) : new JsonObject();
                ro.addProperty("personalityId", personalities[hcode % personalities.length]);
                ro.addProperty("majorTraditionId", "");
                ro.addProperty("minorTraditionId", "");
                ro.addProperty("troops", 0);
                JsonArray fTerrs = new JsonArray();
                if (ledgerEl.isJsonObject() && ledgerEl.getAsJsonObject().has("entries")) {
                    for (JsonElement fe : ledgerEl.getAsJsonObject().getAsJsonArray("entries")) {
                        if (!fe.isJsonObject()) continue;
                        JsonObject fo = fe.getAsJsonObject();
                        if (fo.has("mine") && fo.get("mine").getAsBoolean()) continue;
                        String ok = fo.has("ownerKingdom") ? fo.get("ownerKingdom").getAsString() : "";
                        if (!k.id().equals(ok)) continue;
                        JsonObject to = new JsonObject();
                        to.addProperty("id", fo.get("dimension").getAsString() + ":" + fo.get("x").getAsInt() + ":" + fo.get("z").getAsInt());
                        to.addProperty("name", fo.has("name") ? fo.get("name").getAsString() : "Holding");
                        to.addProperty("tier", 1);
                        to.addProperty("coords", fo.get("x").getAsInt() + ", " + fo.get("z").getAsInt());
                        to.addProperty("garrison", 0);
                        fTerrs.add(to);
                    }
                }
                ro.addProperty("holdingsCount", fTerrs.size());
                ro.addProperty("treasury", 0);
                ro.addProperty("netIncome", 0);
                ro.addProperty("warFatigue", 0);
                ro.addProperty("capitalName", fTerrs.size() > 0 ? fTerrs.get(0).getAsJsonObject().get("name").getAsString() : "Unknown");
                ro.addProperty("giftCooldownCycles", dext.has("giftCooldownCycles") ? dext.get("giftCooldownCycles").getAsInt() : 0);
                ro.addProperty("giftGoodwill", dext.has("giftGoodwill") ? dext.get("giftGoodwill").getAsInt() : 0);
                ro.addProperty("tradeGoodwill", dext.has("tradeGoodwill") ? dext.get("tradeGoodwill").getAsInt() : 0);
                ro.addProperty("subsidyGoodwill", dext.has("subsidyGoodwill") ? dext.get("subsidyGoodwill").getAsInt() : 0);
                ro.addProperty("subsidized", dext.has("subsidized") && dext.get("subsidized").getAsBoolean());
                ro.addProperty("embargoed", dext.has("embargoed") && dext.get("embargoed").getAsBoolean());
                ro.addProperty("marqueActive", dext.has("marqueActive") && dext.get("marqueActive").getAsBoolean());
                ro.addProperty("blockaded", false);
                ro.addProperty("intelRevealed", dext.has("intelRevealed") && dext.get("intelRevealed").getAsBoolean());
                ro.add("atWarWith", new JsonArray());
                ro.add("allies", new JsonArray());
                ro.add("standings", new JsonArray());
                ro.add("territories", fTerrs);
                realms.add(ro);
            }
        }
        snap.add("realms", realms);

        // 9. Personal Journey & Chronicle (100% real WorldChronicle data — 0 renown/notoriety/entries on fresh start!)
        JsonElement chronEl = GSON.toJsonTree(WorldChronicle.journalSnapshotForWeb(player));
        int realRenown = 0;
        int realNotoriety = 0;
        JsonArray realRegions = new JsonArray();
        JsonArray realChronicle = new JsonArray();
        if (chronEl.isJsonObject()) {
            JsonObject co = chronEl.getAsJsonObject();
            if (co.has("totalRenown")) realRenown = co.get("totalRenown").getAsInt();
            if (co.has("totalNotoriety")) realNotoriety = co.get("totalNotoriety").getAsInt();
            if (co.has("renownRegions") && co.get("renownRegions").isJsonArray()) {
                int ridx = 0;
                for (JsonElement re : co.getAsJsonArray("renownRegions")) {
                    if (!re.isJsonObject()) continue;
                    JsonObject r = re.getAsJsonObject();
                    JsonObject rr = new JsonObject();
                    rr.addProperty("id", "reg_" + (ridx++));
                    rr.addProperty("region", r.has("kingdom") ? r.get("kingdom").getAsString() : "Region");
                    rr.addProperty("realmName", r.has("kingdom") ? r.get("kingdom").getAsString() : "Region");
                    rr.addProperty("renown", r.has("score") ? r.get("score").getAsInt() : 0);
                    rr.addProperty("notoriety", r.has("notoriety") ? r.get("notoriety").getAsInt() : 0);
                    rr.addProperty("tier", r.has("tier") ? r.get("tier").getAsString() : "Unknown");
                    rr.addProperty("title", r.has("title") ? r.get("title").getAsString() : "Wanderer");
                    rr.addProperty("perception", r.has("tier") ? r.get("tier").getAsString() : "Unknown");
                    rr.addProperty("mapX", 50);
                    rr.addProperty("mapY", 50);
                    JsonObject wc = new JsonObject(); wc.addProperty("x", 0); wc.addProperty("z", 0);
                    rr.add("worldCoords", wc);
                    rr.add("notableDeeds", new JsonArray());
                    realRegions.add(rr);
                }
            }
            if (co.has("entries") && co.get("entries").isJsonArray()) {
                int cidx = 0;
                for (JsonElement ce : co.getAsJsonArray("entries")) {
                    if (!ce.isJsonObject()) continue;
                    JsonObject c = ce.getAsJsonObject();
                    JsonObject outC = new JsonObject();
                    outC.addProperty("id", "wc_" + (cidx++));
                    outC.addProperty("day", c.has("day") ? c.get("day").getAsInt() : 1);
                    String cat = c.has("category") ? c.get("category").getAsString().toLowerCase() : "realm";
                    if (!Set.of("war", "trade", "diplomacy", "realm", "personal").contains(cat)) cat = "realm";
                    outC.addProperty("category", cat);
                    outC.addProperty("title", c.has("title") ? c.get("title").getAsString() : "Record");
                    outC.addProperty("detail", c.has("detail") ? c.get("detail").getAsString() : "");
                    JsonArray tags = new JsonArray();
                    tags.add(c.has("category") ? c.get("category").getAsString() : "Record");
                    outC.add("tags", tags);
                    realChronicle.add(outC);
                }
            }
        }
        JsonObject profile = new JsonObject();
        profile.addProperty("name", player.getName().getString());
        profile.addProperty("activeFaithId", "");
        profile.addProperty("faithPiety", 0);
        profile.addProperty("renown", realRenown);
        profile.addProperty("fame", realRenown);
        profile.addProperty("notoriety", realNotoriety);
        profile.addProperty("activeTitle", "");
        profile.add("regionalRenown", realRegions);
        profile.add("deedTitles", new JsonArray());
        snap.add("personalProfile", profile);
        snap.add("chronicle", realChronicle);

        return snap;
    }
}
