package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Native Phase C military bridge over v9.3 BattalionManager & PatrolManager.
 * Strictly reflects live mustered HYW regiments and real BattalionManager slots (zero fake units).
 */
public final class MilitaryV94 {
    private static final Set<String> VALID_SPECS = Set.of(
            "Line", "Strike", "Ranger", "Scout", "Stealth", "Sentinel", "Artillery", "Raider", "Support");
    private static final Set<String> VALID_DIRECTIVES = Set.of(
            "manual", "disperse", "frontier_defense", "trade_escort", "border_offensive");

    private MilitaryV94() {}

    @SuppressWarnings("unchecked")
    private static Map<Integer, Object> playerBattalions(ServerPlayer player) {
        try {
            Method mState = BattalionManager.class.getDeclaredMethod("state", MinecraftServer.class);
            mState.setAccessible(true);
            Object st = mState.invoke(null, player.server);
            Method mOwned = BattalionManager.class.getDeclaredMethod("owned", st.getClass(), UUID.class);
            mOwned.setAccessible(true);
            Map<Integer, Object> map = (Map<Integer, Object>) mOwned.invoke(null, st, player.getUUID());
            return map != null ? map : Map.of();
        } catch (Throwable ignored) {
            return Map.of();
        }
    }

    private static List<UUID> extractMemberIds(Object bat) {
        List<UUID> ids = new ArrayList<>();
        try {
            Field fMembers = bat.getClass().getDeclaredField("members");
            fMembers.setAccessible(true);
            Object raw = fMembers.get(bat);
            if (raw instanceof List<?> list) {
                for (Object m : list) {
                    if (m == null) continue;
                    Method mId = m.getClass().getDeclaredMethod("id");
                    mId.setAccessible(true);
                    Object id = mId.invoke(m);
                    if (id instanceof UUID u) ids.add(u);
                }
            }
        } catch (Throwable ignored) {}
        return ids;
    }

    private static String extractDimension(Object bat, String fallback) {
        try {
            Field fDim = bat.getClass().getDeclaredField("dimension");
            fDim.setAccessible(true);
            Object d = fDim.get(bat);
            if (d instanceof String s && !s.isBlank()) return s;
        } catch (Throwable ignored) {}
        return fallback;
    }

    public static JsonObject militarySnapshot(ServerPlayer player, JsonArray companies) {
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);

        // 1. Enrich each real company with cohesion band & disorganized stacks
        Map<String, Integer> cohesionByName = new HashMap<>();
        Map<String, Integer> strengthByName = new HashMap<>();
        if (companies != null) {
            for (JsonElement el : companies) {
                if (!el.isJsonObject()) continue;
                JsonObject co = el.getAsJsonObject();
                String name = co.has("name") ? co.get("name").getAsString() : "";
                int disorg = co.has("disorganizedStacks") ? co.get("disorganizedStacks").getAsInt() : 0;
                int strength = co.has("strength") ? co.get("strength").getAsInt() : 10;
                int storedCoh = s.regimentCohesion.getOrDefault("live_" + name, 100);
                int coh = Math.max(0, Math.min(100, Math.min(storedCoh, 100 - disorg * 25)));
                String band = coh >= 80 ? "Steady" : coh >= 60 ? "Tested" : coh >= 30 ? "Shaken" : "Disorganized";
                co.addProperty("cohesion", coh);
                co.addProperty("cohesionBand", band);
                co.addProperty("disorganizedStacks", disorg);
                co.addProperty("siegeLocked", coh < 60);
                cohesionByName.put(name, coh);
                strengthByName.put(name, Math.max(1, strength));
            }
        }

        // 2. Read real player battalions from BattalionManager
        JsonArray batArr = new JsonArray();
        Map<Integer, Object> owned = playerBattalions(player);
        for (int slot = 1; slot <= BattalionManager.MAX_SLOTS; slot++) {
            Object bat = owned.get(slot);
            if (bat == null) continue;
            List<UUID> ids = extractMemberIds(bat);
            if (ids.isEmpty()) continue;
            List<PatrolManager.BattalionRegiment> liveMembers = PatrolManager.battalionPositions(player, ids);
            if (liveMembers.isEmpty()) continue;

            JsonArray names = new JsonArray();
            long sumX = 0, sumZ = 0;
            long cohNum = 0, cohDen = 0;
            int totalStr = 0;
            String dim = extractDimension(bat, player.serverLevel().dimension().location().toString());
            for (PatrolManager.BattalionRegiment r : liveMembers) {
                names.add(r.name());
                sumX += r.x();
                sumZ += r.z();
                if (r.dimension() != null && !r.dimension().isBlank()) dim = r.dimension();
                int st = strengthByName.getOrDefault(r.name(), 10);
                int coh = cohesionByName.getOrDefault(r.name(), 100);
                totalStr += st;
                cohNum += (long) coh * st;
                cohDen += st;
            }
            int cx = (int) Math.round((double) sumX / liveMembers.size());
            int cz = (int) Math.round((double) sumZ / liveMembers.size());
            double maxSpread = 0;
            for (PatrolManager.BattalionRegiment r : liveMembers) {
                double d = Math.hypot(r.x() - cx, r.z() - cz);
                if (d > maxSpread) maxSpread = d;
            }
            int combinedCoh = cohDen > 0 ? (int) Math.round((double) cohNum / cohDen) : 100;
            String band = combinedCoh >= 80 ? "Steady" : combinedCoh >= 60 ? "Tested" : combinedCoh >= 30 ? "Shaken" : "Disorganized";
            String specKey = team + ":slot:" + slot;
            String spec = s.kingdomDirectives.getOrDefault("spec:" + specKey, "Line");

            JsonObject bo = new JsonObject();
            bo.addProperty("slot", slot);
            bo.addProperty("dimension", dim);
            bo.add("memberNames", names);
            bo.addProperty("memberCount", liveMembers.size());
            bo.addProperty("totalStrength", totalStr);
            bo.addProperty("x", cx);
            bo.addProperty("z", cz);
            bo.addProperty("maxSpreadBlocks", (int) Math.round(maxSpread));
            bo.addProperty("hasStragglers", maxSpread > 64.0);
            bo.addProperty("combinedCohesion", combinedCoh);
            bo.addProperty("cohesionBand", band);
            bo.addProperty("siegeReady", combinedCoh >= 60);
            bo.addProperty("specialization", spec);
            batArr.add(bo);
        }

        JsonObject out = new JsonObject();
        out.add("battalions", batArr);
        out.addProperty("directive", s.kingdomDirectives.getOrDefault(team, "manual"));
        out.addProperty("maxSlots", BattalionManager.MAX_SLOTS);
        return out;
    }

    public static String handleBattalionAction(ServerPlayer player, String op, int slot, List<String> regiments, String spec) {
        if (op == null || op.isBlank()) throw new IllegalArgumentException("Missing battalion operation");
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        switch (op) {
            case "directive" -> {
                String d = (spec != null && VALID_DIRECTIVES.contains(spec)) ? spec : "manual";
                s.kingdomDirectives.put(team, d);
                s.setDirty();
                return "Kingdom military directive set to " + d.replace('_', ' ') + ".";
            }
            case "spec" -> {
                if (slot < 1 || slot > BattalionManager.MAX_SLOTS) throw new IllegalArgumentException("Invalid battalion slot");
                String sp = (spec != null && VALID_SPECS.contains(spec)) ? spec : "Line";
                s.kingdomDirectives.put("spec:" + team + ":slot:" + slot, sp);
                s.setDirty();
                return "Battalion " + slot + " specialization set to " + sp + ".";
            }
            case "set" -> {
                if (slot < 1 || slot > BattalionManager.MAX_SLOTS) throw new IllegalArgumentException("Invalid battalion slot");
                if (regiments == null || regiments.size() < 2)
                    throw new IllegalArgumentException("Select at least 2 mustered regiments to form a battalion.");
                BattalionManager.handle(player, new BattalionOrderPayload("set", slot, regiments));
                return "Formed Battalion " + slot + " with " + regiments.size() + " regiments.";
            }
            case "regroup", "form_up", "regroup_all", "form_up_all" -> {
                BattalionManager.handle(player, new BattalionOrderPayload(op, slot, List.of()));
                return "Issued " + op.replace('_', ' ') + " order to Battalion " + slot + ".";
            }
            case "disband" -> {
                try {
                    Method mState = BattalionManager.class.getDeclaredMethod("state", MinecraftServer.class);
                    mState.setAccessible(true);
                    Object st = mState.invoke(null, player.server);
                    Method mOwned = BattalionManager.class.getDeclaredMethod("owned", st.getClass(), UUID.class);
                    mOwned.setAccessible(true);
                    @SuppressWarnings("unchecked")
                    Map<Integer, Object> map = (Map<Integer, Object>) mOwned.invoke(null, st, player.getUUID());
                    if (map != null && map.remove(slot) != null) {
                        if (st instanceof net.minecraft.world.level.saveddata.SavedData sd) sd.setDirty();
                        Method mSnap = BattalionManager.class.getDeclaredMethod("snapshot", ServerPlayer.class, st.getClass());
                        mSnap.setAccessible(true);
                        mSnap.invoke(null, player, st);
                        return "Disbanded Battalion " + slot + ".";
                    }
                    throw new IllegalArgumentException("Battalion " + slot + " is already empty.");
                } catch (IllegalArgumentException ex) {
                    throw ex;
                } catch (Throwable ex) {
                    throw new IllegalArgumentException("Could not disband Battalion " + slot + ": " + ex.getMessage());
                }
            }
            default -> throw new IllegalArgumentException("Unsupported battalion operation: " + op);
        }
    }
}
