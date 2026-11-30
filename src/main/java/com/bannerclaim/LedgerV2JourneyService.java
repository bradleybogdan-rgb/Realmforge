package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Phase 7 backend service + Server Cycle Ticker:
 * Faith pledges, 3-Chamber Ascendancies Mural (Skill Stone runes + Mortal/Supernatural Callings),
 * Renown titles, live NeoForge AttributeModifiers, and automatic 36,000-tick economic cycle progression.
 */
@EventBusSubscriber(modid = BannerClaim.MODID)
public final class LedgerV2JourneyService {
    private static final ResourceLocation MOD_HP = ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ascendancy_hp");
    private static final ResourceLocation MOD_ATK = ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ascendancy_atk");
    private static final ResourceLocation MOD_ARMOR = ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ascendancy_armor");

    private LedgerV2JourneyService() {}

    private static JsonObject ok(ServerPlayer player, String message) {
        JsonObject out = new JsonObject();
        out.addProperty("message", message);
        out.add("snapshot", LedgerV2Data.buildSnapshot(player));
        return out;
    }

    public static JsonObject pledgeFaith(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        JsonObject j = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        String faithId = str(body, "faithId", "solaris");
        j.addProperty("activeFaithId", faithId);
        s.setDirty();
        return ok(player, "Pledged devotion to " + faithId + ".");
    }

    public static JsonObject toggleAscendancyRune(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        JsonObject j = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        String nodeId = str(body, "nodeId", "");
        String action = str(body, "action", "unlock").toLowerCase();
        JsonArray runes = j.getAsJsonArray("unlockedRuneIds");
        int sp = j.get("skillPointsAvailable").getAsInt();

        if ("reset".equals(action)) {
            int refunded = Math.max(0, runes.size() - 1);
            JsonArray fresh = new JsonArray();
            fresh.add("core_heart");
            j.add("unlockedRuneIds", fresh);
            j.addProperty("skillPointsAvailable", sp + refunded);
        } else if ("refund".equals(action)) {
            if ("core_heart".equals(nodeId)) throw new IllegalArgumentException("Cannot refund the Heart Stone.");
            JsonArray next = new JsonArray();
            boolean removed = false;
            for (JsonElement e : runes) {
                if (nodeId.equals(e.getAsString())) { removed = true; continue; }
                next.add(e);
            }
            if (!removed) throw new IllegalArgumentException("Rune is not unlocked: " + nodeId);
            j.add("unlockedRuneIds", next);
            j.addProperty("skillPointsAvailable", sp + 1);
        } else {
            for (JsonElement e : runes) {
                if (nodeId.equals(e.getAsString())) return ok(player, "Rune already unlocked.");
            }
            if (sp <= 0) throw new IllegalArgumentException("No skill points available.");
            runes.add(nodeId);
            j.addProperty("skillPointsAvailable", sp - 1);
        }
        s.setDirty();
        applyPlayerModifiers(player);
        return ok(player, "Updated Skill Stone (" + action + ").");
    }

    public static JsonObject bindCalling(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        JsonObject j = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        if (body.has("boundMortalCallingId")) j.addProperty("boundMortalCallingId", str(body, "boundMortalCallingId", ""));
        if (body.has("boundSupernaturalCallingId")) j.addProperty("boundSupernaturalCallingId", str(body, "boundSupernaturalCallingId", ""));
        if (body.has("selectedSupernaturalMantle")) j.addProperty("selectedSupernaturalMantle", str(body, "selectedSupernaturalMantle", ""));
        s.setDirty();
        applyPlayerModifiers(player);
        return ok(player, "Calling oath updated.");
    }

    public static JsonObject equipTitle(ServerPlayer player, JsonObject body) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        JsonObject j = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        j.addProperty("activeTitle", str(body, "title", ""));
        s.setDirty();
        return ok(player, "Equipped title '" + str(body, "title", "") + "'.");
    }

    public static void applyPlayerModifiers(ServerPlayer player) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        JsonObject j = LedgerV2Data.getOrCreateJourney(s, player.getUUID());
        int runeCount = Math.max(0, j.getAsJsonArray("unlockedRuneIds").size() - 1);
        boolean hasSuper = !str(j, "boundSupernaturalCallingId", "").isBlank();

        double hpBonus = runeCount * 1.0 + (hasSuper ? 2.0 : 0.0);
        double atkBonus = runeCount * 0.25 + (hasSuper ? 0.5 : 0.0);
        double armorBonus = runeCount * 0.5;

        setAttr(player.getAttribute(Attributes.MAX_HEALTH), MOD_HP, hpBonus);
        setAttr(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_ATK, atkBonus);
        setAttr(player.getAttribute(Attributes.ARMOR), MOD_ARMOR, armorBonus);
    }

    private static void setAttr(AttributeInstance inst, ResourceLocation id, double amount) {
        if (inst == null) return;
        inst.removeModifier(id);
        if (amount > 0.0) {
            inst.addOrReplacePermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) applyPlayerModifiers(sp);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) applyPlayerModifiers(sp);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() > 0 && server.getTickCount() % 36000 == 0) {
            advanceCycle(server);
        }
    }

    /** Exact cycle-tick equations for Cohesion recovery, Gift/Subsidy/Organic decay, and Convoy progress. */
    public static void advanceCycle(MinecraftServer server) {
        LedgerV2Data.State s = LedgerV2Data.state(server);
        s.cycleDay++;

        // 1. Friendly hold cohesion recovery (+12% cohesion, -1 disorganized stack)
        for (List<JsonObject> regs : s.customRegiments.values()) {
            for (JsonObject r : regs) {
                boolean inCombat = r.has("inCombat") && r.get("inCombat").getAsBoolean();
                boolean atHold = r.has("atFriendlyHoldId") && !r.get("atFriendlyHoldId").getAsString().isBlank();
                if (!inCombat && atHold) {
                    String rid = r.get("id").getAsString();
                    int coh = Math.min(100, s.regimentCohesion.getOrDefault(rid, 100) + 12);
                    int dis = Math.max(0, s.regimentDisorganized.getOrDefault(rid, 0) - 1);
                    s.regimentCohesion.put(rid, coh);
                    s.regimentDisorganized.put(rid, dis);
                    r.addProperty("cohesion", coh);
                    r.addProperty("disorganizedStacks", dis);
                }
            }
        }

        // 2. Diplomacy organic standing & gift/subsidy decay
        for (var entry : s.diplomacyExt.entrySet()) {
            String[] pair = entry.getKey().split("\\|", 2);
            if (pair.length != 2) continue;
            String team = pair[0], realmId = pair[1];
            JsonObject ext = entry.getValue();
            String rel = DiplomacyManager.kingdomStatus(server, team, realmId);

            int cd = ext.get("giftCooldownCycles").getAsInt();
            if (cd > 0) ext.addProperty("giftCooldownCycles", cd - 1);
            int gw = ext.get("giftGoodwill").getAsInt();
            int gDecay = Math.min(gw, 3);
            if (gDecay > 0) {
                ext.addProperty("giftGoodwill", gw - gDecay);
                DiplomacyManager.changeScore(server, team, realmId, -gDecay);
            }

            boolean sub = ext.get("subsidized").getAsBoolean();
            int sgw = ext.get("subsidyGoodwill").getAsInt();
            if (sub && !"WAR".equals(rel)) {
                int gain = Math.min(25 - sgw, 3);
                if (gain > 0) {
                    ext.addProperty("subsidyGoodwill", sgw + gain);
                    DiplomacyManager.changeScore(server, team, realmId, gain);
                }
            } else if (sgw > 0) {
                int sDecay = Math.min(sgw, 2);
                ext.addProperty("subsidyGoodwill", sgw - sDecay);
                DiplomacyManager.changeScore(server, team, realmId, -sDecay);
            }

            // Passive treaty drift
            if ("ALLY".equals(rel) || "VASSAL".equals(rel)) DiplomacyManager.changeScore(server, team, realmId, 3);
            else if ("NAP".equals(rel)) DiplomacyManager.changeScore(server, team, realmId, 1);

            // Natural cooling toward 0
            int score = DiplomacyManager.score(server, team, realmId);
            if (score < 0 && !"WAR".equals(rel) && !ext.get("embargoed").getAsBoolean() && !ext.get("marqueActive").getAsBoolean()) {
                DiplomacyManager.changeScore(server, team, realmId, Math.min(2, -score));
            }

            int intel = ext.get("intelRevealedCycles").getAsInt();
            if (intel > 0) ext.addProperty("intelRevealedCycles", intel - 1);
        }

        // 3. Trade convoy progress & delivery (+3 Trade Goodwill, cap +25, market restock)
        for (var entry : s.convoys.entrySet()) {
            String team = entry.getKey();
            for (JsonObject c : entry.getValue()) {
                int pct = c.has("progressPct") ? c.get("progressPct").getAsInt() : 0;
                if (pct >= 100) continue;
                int next = Math.min(100, pct + 35);
                c.addProperty("progressPct", next);
                if (next >= 100) {
                    c.addProperty("status", "docked");
                    String destRealm = str(c, "destinationRealm", "");
                    if (!destRealm.isBlank()) {
                        JsonObject ext = LedgerV2Data.getOrCreateDipExt(s, team, destRealm);
                        int tgw = ext.get("tradeGoodwill").getAsInt();
                        int gain = Math.min(25 - tgw, 3);
                        if (gain > 0) {
                            ext.addProperty("tradeGoodwill", tgw + gain);
                            DiplomacyManager.changeScore(server, team, destRealm, gain);
                        }
                    }
                    for (JsonObject m : LedgerV2Data.getOrCreateMarket(s, team)) {
                        int st = m.get("stock").getAsInt(), mx = m.get("maxStock").getAsInt();
                        m.addProperty("stock", Math.min(mx, st + m.get("convoyRestockPerTrip").getAsInt()));
                    }
                }
            }
        }
        s.setDirty();
    }

    private static String str(JsonObject o, String k, String def) {
        return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : def;
    }
}
