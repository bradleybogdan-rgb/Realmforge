package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.network.ProgressSync;
import net.minecraft.client.Minecraft;
import java.util.Set;
import java.util.LinkedHashSet;

/** Read-only client snapshot, replaced only by server packets. */
public final class ClientProgress {
    private static ProgressSync snapshot;
    private static Set<String> unlockedCache=Set.of();
    private ClientProgress() {}
    public static ProgressSync snapshot() { return snapshot; }
    public static void clear() { snapshot = null; unlockedCache=Set.of(); }
    public static void receive(ProgressSync packet) {
        snapshot = packet;
        unlockedCache=Set.copyOf(packet.unlocked());
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof VampireGraphScreen screen) screen.onProgressUpdated();
        if (mc.screen instanceof DragonCodexScreen screen) screen.onProgressUpdated();
    }
    public static boolean owns(String id) { return snapshot != null && unlockedCache.contains(id); }
    public static Set<String> unlockedSet() { return unlockedCache; }
}
