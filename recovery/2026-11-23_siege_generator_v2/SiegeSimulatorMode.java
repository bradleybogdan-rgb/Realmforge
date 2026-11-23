package com.bannerclaim;

/** Scenario marker piggybacks on the existing distance integer in the simulator
 * packet; the stream schema and the versioned field-battle packet stay unchanged.
 * All work is local to admin-created simulator battles, never ordinary kingdoms. */
public final class SiegeSimulatorMode {
    private SiegeSimulatorMode() {}
    private static final int MARKER = 256;
    public static int encode(int requestedDistance, boolean siege) {
        if (requestedDistance < 24 || requestedDistance > 160)
            throw new IllegalArgumentException("Battle separation must be 24–160 blocks");
        return requestedDistance + (siege ? MARKER : 0);
    }
    public static boolean siege(int encoded) {
        return encoded >= MARKER + 24 && encoded <= MARKER + 160;
    }
    public static int distance(int encoded) {
        return siege(encoded) ? encoded - MARKER : encoded;
    }
    public static String modeButton(boolean siege) {
        return siege ? "Battle type: SIEGE" : "Battle type: FIELD";
    }
    public static String armyLabel(boolean siege, int army) {
        if (siege) return army == 0 ? "ARMY A  (DEFENDERS)" : "ARMY B  (ATTACKERS)";
        return army == 0 ? "ARMY A  (near)" : "ARMY B  (far)";
    }
    public static String subtitle(boolean siege) {
        return siege ? "Siege test: face outward at the gate; A inside, B outside" :
            "Select a kingdom and up to ten regiment types for each side";
    }
    public static String result(String original, boolean siege) {
        return siege ? original + " | SIEGE TEST: A defends, B attacks; use existing walls (no terrain edits or auto KOTH)." : original;
    }
    /** Two-stage siege layout, relative to an admin standing at the gate facing
     * out toward the attacker. Defenders hold behind the admin, attackers start
     * out in front. Unique, stable formation anchors for up to 10 regiments. */
    static BF9SimulatorLayout.Point battleAt(double x, double z, double dx, double dz,
            int distance, String side, int slot, boolean siege) {
        if (!siege) return BF9SimulatorLayout.battleAt(x, z, dx, dz, distance, side, slot);
        if (distance < 24 || distance > 160 || slot < 0 || slot >= 10 ||
            !("near".equals(side) || "far".equals(side)))
            throw new IllegalArgumentException("Invalid siege staging configuration");
        double len = Math.hypot(dx, dz);
        if (!Double.isFinite(len) || len < 0.001)
            throw new IllegalArgumentException("Invalid siege facing direction");
        dx /= len; dz /= len;
        int rank = slot < 4 ? 0 : slot < 7 ? 1 : 2;
        int index = slot < 4 ? slot : slot < 7 ? slot - 4 : slot - 7;
        double lateral = slot < 4 ? (index - 1.5) : (index - 1.0);
        boolean defender = "near".equals(side);
        double forward = defender ? -18 - 13.0 * rank
                : Math.max(32.0, distance * 0.50) + 13.0 * rank;
        double strafe = lateral * (defender ? 13.0 : 21.0);
        int px = (int)Math.floor(x + dx * forward + dz * strafe);
        int pz = (int)Math.floor(z + dz * forward - dx * strafe);
        return new BF9SimulatorLayout.Point(px, pz);
    }
    /** Applied to existing BannerAI physical groups. Zero new soldier AI. */
    public static void postSpawn(int encoded, int army, String kingdom, String regimentId) {
        if (!siege(encoded) || army != 0 || regimentId == null || regimentId.isBlank()) return;
        String prefix = kingdom != null && kingdom.startsWith("npc:") ? "npc:" : "player:";
        BannerAI.setBehavior(prefix + regimentId, RegimentBehavior.HOLD);
    }
}
