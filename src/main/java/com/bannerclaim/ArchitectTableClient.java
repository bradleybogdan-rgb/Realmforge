package com.bannerclaim;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/**
 * Client-only optional interoperability seam. The provider is independently installed;
 * no external classes, code or assets are linked at compile time or bundled.
 * Its own screen and server placement pipeline remain responsible for construction.
 */
final class ArchitectTableClient {
    private static final String PROVIDER = "rpgprefabhouses";
    private static final String HOOK = "com.rpgprefabhouses.client.ClientHooks";

    static void open(Player player) {
        if (!ModList.get().isLoaded(PROVIDER)) {
            player.displayClientMessage(Component.translatable("architect.bannerclaim.provider_missing"), true);
            return;
        }
        try {
            Class.forName(HOOK).getMethod("openCatalogue").invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            BannerClaim.LOGGER.warn("Architect table: optional designer unavailable", e);
            player.displayClientMessage(Component.translatable("architect.bannerclaim.provider_error"), true);
        }
    }

    private ArchitectTableClient() {}
}
