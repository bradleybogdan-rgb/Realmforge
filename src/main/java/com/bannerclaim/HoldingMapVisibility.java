package com.bannerclaim;

import java.util.List;

/** Lightweight, dimension-aware reconnaissance geometry for holding map markers.
 * No chunks, entities or terrain ray casts are requested. */
final class HoldingMapVisibility {
    private HoldingMapVisibility() {}

    record Observer(String dimension, int x, int z, int radius) {}

    static boolean detects(List<Observer> observers, String dimension, int x, int z) {
        for (Observer observer : observers) {
            if (observer.radius() <= 0 || !dimension.equals(observer.dimension())) continue;
            long dx = (long) x - observer.x(), dz = (long) z - observer.z();
            long radius = observer.radius();
            if (dx * dx + dz * dz <= radius * radius) return true;
        }
        return false;
    }

    /** Detect a holding when a scout can see *any part* of its territory.
     * Large claims should not stay hidden until their center enters sight. */
    static boolean detectsArea(List<Observer> observers, String dimension,
            int minX, int maxX, int minZ, int maxZ) {
        for (Observer observer : observers) {
            if (observer.radius() <= 0 || !dimension.equals(observer.dimension())) continue;
            long nearX = Math.max((long) minX, Math.min((long) maxX, observer.x()));
            long nearZ = Math.max((long) minZ, Math.min((long) maxZ, observer.z()));
            long dx = nearX - observer.x(), dz = nearZ - observer.z();
            long radius = observer.radius();
            if (dx * dx + dz * dz <= radius * radius) return true;
        }
        return false;
    }

    /** NPC company map snapshots already supply observers for the current dimension. */
    static boolean detectsCurrentDimension(List<int[]> observers, int x, int z) {
        for (int[] observer : observers) {
            if (observer.length < 3 || observer[2] <= 0) continue;
            long dx = (long) x - observer[0], dz = (long) z - observer[1];
            long radius = observer[2];
            if (dx * dx + dz * dz <= radius * radius) return true;
        }
        return false;
    }
}
