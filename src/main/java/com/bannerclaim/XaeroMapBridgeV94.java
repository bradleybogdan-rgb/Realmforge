package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import xaero.map.WorldMapSession;
import xaero.map.gui.GuiMap;

import java.lang.reflect.Field;

/**
 * Native client-side bridge from the embedded Web Ledger to Xaero's World Map.
 * Intercepts HoldSelectionPayload (via PatrolMapClick.beginHolding) so:
 *  - "@xaero:open:..." opens Xaero's World Map directly (closing WebGUI 2)
 *  - "@xaero:locate:<x>:<z>:<label>" opens Xaero's World Map centered on (x, z)
 *  - normal "establish_hold" auto-opens Xaero's World Map and continues arming holdingPending
 */
public final class XaeroMapBridgeV94 {
    private XaeroMapBridgeV94() {}

    public static boolean interceptBeginHolding(String name, String dimension) {
        if (name != null && name.startsWith("@xaero:")) {
            String[] parts = name.split(":", 5);
            String mode = parts.length > 1 ? parts[1] : "open";
            boolean hasCoords = "locate".equals(mode) && parts.length >= 4;
            int x = 0;
            int z = 0;
            if (hasCoords) {
                try {
                    x = Integer.parseInt(parts[2]);
                    z = Integer.parseInt(parts[3]);
                } catch (NumberFormatException ignored) {
                    hasCoords = false;
                }
            }
            String label = (parts.length >= 5 && !parts[4].isBlank()) ? parts[4] : "Location";
            openWorldMap(hasCoords, x, z, label);
            return true;
        }
        // Normal establish_hold flow: open Xaero's World Map immediately, then let PatrolMapClick arm holdingPending
        openWorldMap(false, 0, 0, null);
        return false;
    }

    private static void openWorldMap(boolean hasCoords, int x, int z, String label) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;
        WorldMapSession session = WorldMapSession.getCurrentSession();
        if (session == null || !session.isUsable()) {
            mc.player.displayClientMessage(Component.literal("Xaero's World Map is not ready yet."), false);
            return;
        }
        GuiMap map = new GuiMap(null, null, session.getMapProcessor(), mc.getCameraEntity());
        mc.setScreen(map);
        if (hasCoords) {
            setField(map, "shouldResetCameraPos", Boolean.FALSE);
            setField(map, "cameraX", (double) x);
            setField(map, "cameraZ", (double) z);
            setField(map, "cameraDestination", new int[]{x, z});
            mc.player.displayClientMessage(
                    Component.literal("Centered Xaero's World Map on " + label + " (" + x + ", " + z + ")"),
                    true);
        }
    }

    private static void setField(Object target, String fieldName, Object value) {
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            try {
                Field f = cls.getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                cls = cls.getSuperclass();
            } catch (Throwable ignored) {
                return;
            }
        }
    }
}
