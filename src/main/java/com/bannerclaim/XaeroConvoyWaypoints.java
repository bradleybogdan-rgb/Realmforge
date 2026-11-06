package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Opens Xaero Minimap's native waypoint editor, even if its HUD is disabled. */
public final class XaeroConvoyWaypoints {
    private XaeroConvoyWaypoints() {}

    public static void openWaypointEditor(Screen returnTo, ConvoySnapshotPayload.Wagon wagon) {
        Minecraft mc = Minecraft.getInstance();
        try {
            Class<?> sessionType = Class.forName("xaero.common.XaeroMinimapSession");
            Object session = sessionType.getMethod("getCurrentSession").invoke(null);
            if (session == null) throw new IllegalStateException("Xaero Minimap session not ready");
            Object manager = sessionType.getMethod("getWaypointsManager").invoke(session);
            Class<?> managerType = Class.forName("xaero.common.minimap.waypoints.WaypointsManager");
            Object world = managerType.getMethod("getCurrentWorld").invoke(manager);
            if (world == null) throw new IllegalStateException("No active Xaero waypoint world");

            // Choose the matching dimension, not the player's current dimension.
            ResourceLocation targetDimension = ResourceLocation.parse(wagon.dimension());
            Object container = world.getClass().getMethod("getContainer").invoke(world);
            @SuppressWarnings("unchecked")
            java.util.List<Object> worlds = (java.util.List<Object>) container.getClass().getMethod("getAllWorlds").invoke(container);
            boolean found = false;
            for (Object candidate : worlds) {
                Object dimKey = candidate.getClass().getMethod("getDimId").invoke(candidate);
                if (dimKey != null && targetDimension.equals(dimKey.getClass().getMethod("location").invoke(dimKey))) {
                    world = candidate;
                    found = true;
                    break;
                }
            }
            if (!found) throw new IllegalStateException("Xaero has no waypoint world for " + wagon.dimension());

            // Create a native Xaero waypoint directly. Opening GuiAddWaypoint on a
            // dimension with no populated dropdown entries crashes in Xaero 26.6.0.
            // This waypoint remains an ordinary user-managed Xaero waypoint.
            Class<?> worldType = Class.forName("xaero.common.minimap.waypoints.WaypointWorld");
            Object set = worldType.getMethod("getCurrentSet").invoke(world);
            if (set == null) {
                worldType.getMethod("addSet", String.class).invoke(world, "waypoints");
                worldType.getMethod("setCurrent", String.class).invoke(world, "waypoints");
                set = worldType.getMethod("getCurrentSet").invoke(world);
            }
            if (set == null) throw new IllegalStateException("Xaero waypoint set unavailable");

            Class<?> waypointType = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            String name = "Scouted Convoy";
            Object waypoint = waypointType.getConstructor(int.class, int.class, int.class,
                    String.class, String.class, int.class)
                    .newInstance(wagon.x(), wagon.y(), wagon.z(), name, "C", 6);
            set.getClass().getMethod("add", waypointType).invoke(set, waypoint);
            if (mc.player != null) mc.player.displayClientMessage(
                    Component.literal("Xaero waypoint added: " + name + " (" + wagon.x() + ", " + wagon.z() + ")"), false);
        } catch (ReflectiveOperationException | IllegalStateException | LinkageError e) {
            if (mc.player != null) mc.player.displayClientMessage(Component.literal("Cannot open Xaero waypoint editor: " + e.getMessage()), false);
        }
    }
}
