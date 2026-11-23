package com.bannerclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Experimental visual fixture used only by the battlefield simulator.
 * No NPC claim or real siege KOTH is created. Use a disposable world. */
public final class SiegeHoldArena {
    private SiegeHoldArena() {}
    private static ServerLevel activeLevel;
    private static NpcKingdomManager.Territory activeHold;
    private static final String TEST_NAME = "Realmforge Siege Simulator";

    public static void prepare(ServerPlayer player, int encoded) {
        SiegeHoldSelection.requireValid(encoded);
        if (activeHold != null) throw new IllegalArgumentException(
            "A test hold already exists. Use Clear test armies before generating another.");
        if (!SiegeHoldSelection.siege(encoded)) return;
        ServerLevel level = player.serverLevel();
        String culture = SiegeHoldSelection.culture(encoded);
        int tier = SiegeHoldSelection.tier(encoded);
        String selected = HoldingCatalogue.choose(culture,tier,player.getUUID().toString(),"");
        HoldingCatalogue.Fixture fixture = HoldingCatalogue.get(selected);
        if (fixture == null || fixture.tier() != tier || !culture.equals(fixture.culture()))
            throw new IllegalArgumentException("Culture/level fixture missing from bundled holding catalogue");
        BlockPos standing = player.blockPosition();
        int gateZ = standing.getZ() - 48;
        int centerX = standing.getX();
        int centerZ = gateZ - fixture.depth()/2;
        NpcKingdomManager.Territory hold = new NpcKingdomManager.Territory(
            TEST_NAME,level.dimension().location().toString(),centerX,centerZ);
        hold.sizeChunks = HoldingFootprintPolicy.claimWidth(tier);
        hold.bufferedFootprint = true;
        hold.towerTemplate = selected;
        hold.claimed = true;
        if (!NpcHoldTower.footprintLoaded(level,hold))
            throw new IllegalArgumentException("Selected L"+tier+" hold requires all footprint chunks loaded (large holds may need greater simulation distance).");
        if (!NpcHoldTower.build(level,hold,"Realmforge Siege Test"))
            throw new IllegalArgumentException("Could not safely place this hold. Use a large clear area with no protected containers or existing structures.");
        activeLevel = level;
        activeHold = hold;
        player.sendSystemMessage(Component.literal("Siege test: generated " + culture + " Level " + tier +
            " hold. Army A defends inside; Army B assaults from the south. Clear test armies to restore the original area."));
    }

    public static void clear(ServerPlayer player) { clearExisting(player); }

    private static boolean clearExisting(ServerPlayer player) {
        if (activeHold == null) return true;
        if (activeLevel != player.serverLevel()) {
            player.sendSystemMessage(Component.literal("Existing test hold is in another dimension; return there to clear it."));
            return false;
        }
        if (!NpcHoldTower.remove(activeLevel,activeHold)) {
            player.sendSystemMessage(Component.literal("Could not restore test hold. Empty chests and try Clear test armies again. Keep the world backup."));
            return false;
        }
        activeHold = null;
        activeLevel = null;
        player.sendSystemMessage(Component.literal("Siege test hold restored from the builder's pre-placement block snapshot."));
        return true;
    }
}
