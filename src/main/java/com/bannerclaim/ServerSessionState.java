package com.bannerclaim;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Release transient state when an integrated or dedicated server ends. */
final class ServerSessionState {
    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        clearSession(event.getServer());
    }

    /** Shared cleanup entry point; audits do not construct a live NeoForge event. */
    static void clearSession(net.minecraft.server.MinecraftServer server) {
        RegimentChunkloadTest.clearSession(server);
        ClaimEvents.clearSession();
        ClaimMapNetwork.clearSession();
        PatrolManager.clearSession();
        NpcKingdomManager.clearSession();
        BannerAI.clearSession();
        TerritoryConduct.clearSession();
        EnvironmentalResponsibility.clearSession();
        VillageMomentTracker.clearSession();
        WorldChronicle.clearSession();
        SpyManager.clearSession();
    }
}
