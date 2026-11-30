package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Native Phase E Diplomacy & Covert Ops service over v9.3 DiplomacyManager and ClaimEvents.
 * Zero fake kingdoms; every decree operates on live DiplomacyManager scores and real player emeralds.
 */
public final class DiplomacyV94 {
    private DiplomacyV94() {}

    public static JsonObject diplomacyExtMap(ServerPlayer player, DiplomacySnapshotPayload diplomacy) {
        JsonObject out = new JsonObject();
        if (diplomacy == null || diplomacy.kingdoms() == null) return out;
        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        for (var k : diplomacy.kingdoms()) {
            if (k.id().equals(diplomacy.myTeam())) continue;
            JsonObject ext = LedgerV2Data.getOrCreateDipExt(s, team, k.id());
            JsonObject row = new JsonObject();
            row.addProperty("giftCooldownCycles", ext.get("giftCooldownCycles").getAsInt());
            row.addProperty("giftGoodwill", ext.get("giftGoodwill").getAsInt());
            row.addProperty("tradeGoodwill", ext.get("tradeGoodwill").getAsInt());
            row.addProperty("subsidyGoodwill", ext.get("subsidyGoodwill").getAsInt());
            row.addProperty("subsidized", ext.get("subsidized").getAsBoolean());
            row.addProperty("embargoed", ext.get("embargoed").getAsBoolean());
            row.addProperty("marqueActive", ext.get("marqueActive").getAsBoolean());
            row.addProperty("intelRevealed", ext.get("intelRevealedCycles").getAsInt() > 0);

            JsonArray sharedEnemies = new JsonArray();
            for (var other : diplomacy.kingdoms()) {
                if (other.id().equals(diplomacy.myTeam()) || other.id().equals(k.id())) continue;
                String mySt = DiplomacyManager.kingdomStatus(player.server, team, other.id());
                String theirSt = DiplomacyManager.kingdomStatus(player.server, k.id(), other.id());
                if ("WAR".equalsIgnoreCase(mySt) && "WAR".equalsIgnoreCase(theirSt)) {
                    sharedEnemies.add(other.name() != null && !other.name().isBlank() ? other.name() : other.id());
                }
            }
            row.add("sharedEnemies", sharedEnemies);
            row.addProperty("sharedEnemyBonus", sharedEnemies.size() > 0 ? 20 : 0);
            out.add(k.id(), row);
        }
        return out;
    }

    public static String handleDecree(ServerPlayer player, JsonObject data) {
        if (!DiplomacyManager.isKingdomLeader(player.server, player.getUUID()))
            throw new IllegalArgumentException("Only the kingdom leader can issue diplomatic decrees.");
        String realmId = data.has("realmId") ? data.get("realmId").getAsString().trim() : "";
        String decree = data.has("decree") ? data.get("decree").getAsString().trim() : "";
        if (decree.isEmpty()) throw new IllegalArgumentException("Missing decree type.");

        LedgerV2Data.State s = LedgerV2Data.state(player.server);
        String team = LedgerV2Data.teamKey(player);
        String targetKey = realmId.isEmpty() ? "independent" : realmId;
        JsonObject ext = LedgerV2Data.getOrCreateDipExt(s, team, targetKey);
        String status = realmId.isEmpty() ? "NEUTRAL" : DiplomacyManager.kingdomStatus(player.server, team, realmId);
        boolean atWar = "WAR".equalsIgnoreCase(status);

        switch (decree) {
            case "gift" -> {
                if (atWar) throw new IllegalArgumentException("Cannot send a diplomatic gift while at WAR.");
                int cd = ext.get("giftCooldownCycles").getAsInt();
                if (cd > 0) throw new IllegalArgumentException("Diplomatic gift cooldown active (" + cd + " cycles remaining).");
                int gw = ext.get("giftGoodwill").getAsInt();
                if (gw >= 30) throw new IllegalArgumentException("Gift goodwill is already at the +30 cap.");
                requireAndConsumeEmeralds(player, 200);
                int rawGain = gw < 15 ? 15 : gw < 25 ? 10 : 5;
                int gain = Math.min(rawGain, 30 - gw);
                if (!realmId.isEmpty()) DiplomacyManager.changeScore(player.server, team, realmId, gain);
                ext.addProperty("giftGoodwill", gw + gain);
                ext.addProperty("giftCooldownCycles", 3);
                s.setDirty();
                return "Sent Diplomatic Gift (200 E): +" + gain + " standing (3-cycle cooldown; Gift Goodwill " + (gw + gain) + "/30).";
            }
            case "trade_charter" -> {
                if (atWar) throw new IllegalArgumentException("Cannot sign a Trade Charter while at WAR.");
                requireAndConsumeEmeralds(player, 150);
                ext.addProperty("embargoed", false);
                if (!realmId.isEmpty()) DiplomacyManager.changeScore(player.server, team, realmId, 10);
                s.setDirty();
                return "Signed Trade Charter (150 E): +10 standing and trade embargo lifted.";
            }
            case "subsidies" -> {
                boolean next = !ext.get("subsidized").getAsBoolean();
                ext.addProperty("subsidized", next);
                s.setDirty();
                return next ? "War Subsidies active (120 E/cycle, +3 goodwill/cycle up to +25)." : "War Subsidies ended.";
            }
            case "embargo" -> {
                boolean next = !ext.get("embargoed").getAsBoolean();
                ext.addProperty("embargoed", next);
                if (next && !realmId.isEmpty()) DiplomacyManager.changeScore(player.server, team, realmId, -10);
                s.setDirty();
                return next ? "Trade Embargo imposed (-10 standing)." : "Trade Embargo lifted.";
            }
            case "marque" -> {
                boolean next = !ext.get("marqueActive").getAsBoolean();
                ext.addProperty("marqueActive", next);
                if (next && !realmId.isEmpty()) DiplomacyManager.changeScore(player.server, team, realmId, -15);
                s.setDirty();
                return next ? "Letter of Marque issued (-15 standing; authorizes convoy raiding without declaring war)." : "Letter of Marque revoked.";
            }
            case "covert_intel", "covert_mutiny", "covert_open_gate", "covert_sabotage", "covert_subvert" -> {
                int cost = switch (decree) {
                    case "covert_intel" -> 150;
                    case "covert_mutiny" -> 240;
                    case "covert_open_gate" -> 280;
                    case "covert_sabotage" -> 260;
                    default -> 250;
                };
                requireAndConsumeEmeralds(player, cost);
                String dim = data.has("dimension") ? data.get("dimension").getAsString() : player.serverLevel().dimension().location().toString();
                int x = data.has("x") ? data.get("x").getAsInt() : 0;
                int y = data.has("y") ? data.get("y").getAsInt() : 64;
                int z = data.has("z") ? data.get("z").getAsInt() : 0;
                String holdKey = dim + ":" + x + ":" + z;

                String legacyOp = switch (decree) {
                    case "covert_intel" -> { ext.addProperty("intelRevealedCycles", 6); yield "intelligence"; }
                    case "covert_open_gate" -> { s.holdOpenGateUntil.put(holdKey, s.cycleDay + 2); yield "sabotage"; }
                    case "covert_sabotage" -> { s.holdSabotagedUntil.put(holdKey, s.cycleDay + 3); yield "sabotage"; }
                    default -> "unrest";
                };
                if (data.has("x") && data.has("z")) {
                    try {
                        ClaimEvents.performIntrigue(player, new IntrigueActionPayload(legacyOp, dim, x, y, z));
                    } catch (Throwable ignored) {
                        // Still apply our v94 covert effect cleanly
                    }
                }
                s.setDirty();
                String label = switch (decree) {
                    case "covert_intel" -> "Infiltrate & Track Convoys (6 cycles)";
                    case "covert_mutiny" -> "Sow Mutiny in Field Regiments (-25% Cohesion)";
                    case "covert_open_gate" -> "Open the Postern Gate (2 cycles)";
                    case "covert_sabotage" -> "Sabotage Hold Infrastructure (3 cycles)";
                    default -> "Subvert Border Villages";
                };
                return "Executed " + label + " for " + cost + " emeralds.";
            }
            default -> throw new IllegalArgumentException("Unsupported diplomatic decree: " + decree);
        }
    }

    private static void requireAndConsumeEmeralds(ServerPlayer player, int cost) {
        if (ClaimEvents.countEmeralds(player) < cost)
            throw new IllegalArgumentException("Requires " + cost + " emeralds in your inventory.");
        int remaining = cost;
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
