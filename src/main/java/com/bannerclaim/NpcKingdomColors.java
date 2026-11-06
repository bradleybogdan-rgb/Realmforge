package com.bannerclaim;

import java.util.Locale;

/**
 * Shared NPC kingdom heraldry palette for Xaero, battle reports, admin UI,
 * companies, wool, carpets and banners. Quickstart uses eight distinct colours;
 * other player-created NPC kingdoms retain the original stable name hash.
 */
public final class NpcKingdomColors {
    private NpcKingdomColors() {}

    private static final int[] PALETTE={
        0xFF4D8CE8, // 0 blue
        0xFFE46B65, // 1 red
        0xFF56B982, // 2 green
        0xFFD8A64B, // 3 yellow
        0xFFAC7BD9, // 4 purple
        0xFF43B8BF, // 5 cyan
        0xFFE17DAD, // 6 pink
        0xFFB1BA56, // 7 lime
        0xFFDE8950, // 8 orange
        0xFF7B9DE0, // 9 light blue
        0xFFB7A17A, // 10 brown
        0xFF9F76BC  // 11 magenta
    };

    /**
     * Quickstart heraldry is deliberately assigned rather than name-hashed,
     * preventing collisions among the eight standard kingdoms. Legacy
     * Nocthravia worlds retain a distinct undead colour until replaced.
     */
    public static int paletteIndex(String name) {
        String key=name.toLowerCase(Locale.ROOT);
        return switch(key) {
            case "saharim" -> 3;       // desert: yellow
            case "greenwarden" -> 2;   // woodland: green
            case "eastfold" -> 9;      // Rohan: light blue
            case "grukmar" -> 1;       // orcs: red
            case "khazrad" -> 10;      // dwarves: brown
            case "aeloria" -> 5;       // elves: cyan
            case "mournhollow", "nocthravia" -> 4; // undead: purple
            case "ashenreach" -> 8;    // demons: orange
            default -> Math.floorMod(key.hashCode(),PALETTE.length);
        };
    }

    public static int color(String name){return PALETTE[paletteIndex(name)];}
    /**
     * Battle reports use pale parchment and a tan combat-potential bar.
     * Khazrad's standard heraldry brown is intentionally light enough to
     * remain visible on Xaero's dark map, but almost disappears on parchment.
     * Use a deep brown only in that light-background report context.
     */
    public static int parchmentColor(String name) {
        return paletteIndex(name) == 10 ? 0xFF684323 : color(name);
    }
    public static int withAlpha(int color,int alpha){return ((alpha&255)<<24)|(color&0xFFFFFF);}
}
