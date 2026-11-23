package com.bannerclaim;

import java.util.List;
import java.util.Locale;

/**
 * Physical NPC siege rally positioning for the existing BannerAI controller.
 * The flag is a territorial objective, not a movement destination. All rally
 * points remain inside the existing 24-block horizontal KOTH half-width.
 *
 * Pure geometry: no world edits, no inventory or tile-entity modifications.
 */
public final class SiegePhysicalDoctrine {
    private SiegePhysicalDoctrine() {}

    public static int[] staging(int[] flag, int holdX, int holdZ,
                                int patrolX, int patrolZ, String patrolId,
                                List<String> roster) {
        if (flag == null || flag.length < 2) return flag;
        int fx = flag[0], fz = flag[1];
        double dx = (double) fx - holdX;
        double dz = (double) fz - holdZ;
        if (Math.abs(dx) + Math.abs(dz) < 2.0) {
            dx = (double) patrolX - fx;
            dz = (double) patrolZ - fz;
        }
        if (Math.abs(dx) + Math.abs(dz) < 1.0) { dx = -1; dz = 0; }
        double length = Math.hypot(dx, dz);
        dx /= length;
        dz /= length;

        int ranged = 0, infantry = 0, destructive = 0;
        if (roster != null) for (String entry : roster) {
            if (entry == null) continue;
            String name = entry.toLowerCase(Locale.ROOT);
            if (name.contains("cannon") || name.contains("mortar") ||
                name.contains("bombard") || name.contains("trebuchet") ||
                name.contains("catapult")) destructive++;
            else if (name.contains("archer") || name.contains("crossbow") ||
                     name.contains("bowman") || name.contains("longbow") ||
                     name.contains("ballista") || name.contains("artillery") ||
                     name.contains("mage") || name.contains("gunner")) ranged++;
            else infantry++;
        }
        int offset = destructive > 0 && destructive >= ranged && destructive >= infantry ? 22
                   : ranged > infantry ? 19 : 13;
        int variation = patrolId == null ? 0 : Math.floorMod(patrolId.hashCode(), 7) - 3;
        double lateralX = -dz, lateralZ = dx;
        int x = fx + (int) Math.round(dx * offset + lateralX * variation);
        int z = fz + (int) Math.round(dz * offset + lateralZ * variation);
        x = Math.max(fx - 23, Math.min(fx + 23, x));
        z = Math.max(fz - 23, Math.min(fz + 23, z));
        return new int[]{x, z};
    }
}
