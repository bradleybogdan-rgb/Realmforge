package com.bannerclaim;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Prevents enemy players from placing or breaking blocks within 8 chunks (128 blocks)
 * of any active hostile player or NPC regiment. Natural mob spawning within 8 chunks
 * of any regiment is already suppressed by RegimentSpawnSuppression.
 */
@EventBusSubscriber(modid = BannerClaim.MODID)
public final class RegimentBlockProtectionV94 {
    private static final long RADIUS_BLOCKS = 8L * 16L; // 8 chunks = 128 blocks
    private static final long RADIUS_SQ = RADIUS_BLOCKS * RADIUS_BLOCKS;
    private static final Map<UUID, Long> LAST_NOTICE = new ConcurrentHashMap<>();

    private static java.lang.reflect.Method mData, mFindClaim, mHasOngoingSiege;
    private static java.lang.reflect.Field fClaimOwner;
    private static boolean reflectInit = false;

    private RegimentBlockProtectionV94() {}

    private static boolean inOwnUnbesiegedHold(ServerPlayer player, BlockPos pos) {
        try {
            if (!reflectInit) {
                reflectInit = true;
                Class<?> ce = ClaimEvents.class;
                Class<?> cd = Class.forName("com.bannerclaim.ClaimEvents$ClaimData");
                Class<?> cl = Class.forName("com.bannerclaim.ClaimEvents$Claim");
                mData = ce.getDeclaredMethod("data", net.minecraft.server.level.ServerLevel.class);
                mData.setAccessible(true);
                mFindClaim = ce.getDeclaredMethod("findClaim", cd, net.minecraft.server.level.ServerLevel.class, BlockPos.class);
                mFindClaim.setAccessible(true);
                mHasOngoingSiege = ce.getDeclaredMethod("hasOngoingSiege", cd, cl);
                mHasOngoingSiege.setAccessible(true);
                fClaimOwner = cl.getDeclaredField("owner");
                fClaimOwner.setAccessible(true);
            }
            if (mData == null || mFindClaim == null || mHasOngoingSiege == null || fClaimOwner == null) return false;
            Object data = mData.invoke(null, player.serverLevel());
            if (data == null) return false;
            Object claim = mFindClaim.invoke(null, data, player.serverLevel(), pos);
            if (claim == null) return false;
            UUID owner = (UUID) fClaimOwner.get(claim);
            if (owner == null || !DiplomacyManager.ownsHolding(player.server, player.getUUID(), owner)) return false;
            boolean underSiege = (Boolean) mHasOngoingSiege.invoke(null, data, claim);
            return !underSiege;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean nearEnemyRegiment(ServerPlayer player, BlockPos pos) {
        if (player == null || player.isCreative() || player.isSpectator()) return false;
        if (inOwnUnbesiegedHold(player, pos)) return false;
        String dim = player.serverLevel().dimension().location().toString();
        int x = pos.getX(), z = pos.getZ();
        if (NpcKingdomManager.hostileNpcStrengthNear(player.server, player.getUUID(), dim, x, z, RADIUS_SQ) > 0) {
            return true;
        }
        String realm = DiplomacyManager.kingdomForOwner(player.server, player.getUUID());
        if (realm != null && !realm.isBlank()
                && PatrolManager.constructionRegimentsNear(player.server, dim, x, z, realm, false, RADIUS_SQ) > 0) {
            return true;
        }
        return false;
    }

    private static void notifyBlocked(ServerPlayer player, String verb) {
        long now = System.currentTimeMillis();
        Long prev = LAST_NOTICE.get(player.getUUID());
        if (prev == null || (now - prev) >= 1500L) {
            LAST_NOTICE.put(player.getUUID(), now);
            player.displayClientMessage(
                Component.literal("Cannot " + verb + " blocks within 8 chunks of an enemy regiment."), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (nearEnemyRegiment(player, event.getPos())) {
            event.setCanceled(true);
            notifyBlocked(player, "break");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (nearEnemyRegiment(player, event.getPos())) {
            event.setCanceled(true);
            notifyBlocked(player, "place");
        }
    }
}
