package com.bannerclaim;

import java.util.UUID;

/**
 * Stable, inexpensive personal names derived from a villager's UUID.
 * A name is also written to persistent entity data the first time the villager speaks.
 * This deliberately has no entity tick, global registry or extra saved-data file.
 */
public final class VillagerNameGenerator {
    private VillagerNameGenerator() {}

    private static final String[] FIRST = {
        "Adair", "Alden", "Alric", "Amabel", "Ansel", "Arden", "Arlen", "Aster",
        "Bela", "Beren", "Bram", "Brina", "Calder", "Celia", "Cedric", "Corin",
        "Dara", "Della", "Dorian", "Dunstan", "Edric", "Elara", "Elian", "Elowen",
        "Emrys", "Esmar", "Etta", "Farin", "Fenna", "Fiora", "Galen", "Gilda",
        "Giselle", "Godric", "Greta", "Halden", "Hanna", "Harlan", "Helga", "Hester",
        "Idris", "Ilse", "Iona", "Isen", "Jora", "Jorin", "Kael", "Kelda",
        "Larkin", "Lena", "Leora", "Liora", "Lucan", "Lysa", "Mara", "Maren",
        "Merrin", "Mira", "Mora", "Nella", "Nerin", "Nessa", "Nolan", "Orin",
        "Orren", "Osric", "Owyn", "Petra", "Perrin", "Raina", "Renna", "Rilla",
        "Roderic", "Rowan", "Sabin", "Saria", "Selda", "Selwyn", "Seren", "Soren",
        "Talia", "Tamsin", "Tarin", "Thora", "Tilda", "Tomas", "Ulric", "Una",
        "Valen", "Vera", "Vesper", "Willa", "Wren", "Yara", "Yorin", "Zella"
    };

    private static final String[] FAMILY = {
        "Ashford", "Ashmere", "Briar", "Brook", "Brookfield", "Caldwell", "Cinder", "Clay",
        "Coppice", "Crowley", "Dale", "Dunham", "Eastwood", "Fairbairn", "Fenn", "Fern",
        "Fletcher", "Foxglove", "Garth", "Glen", "Goldfinch", "Graves", "Green", "Grey",
        "Hallow", "Harrow", "Hart", "Hawthorn", "Hill", "Hollow", "Ironwood", "Kestrel",
        "Lark", "Linden", "Marsh", "Meadow", "Miller", "Moor", "Moss", "Nettle",
        "Oakley", "Pine", "Reed", "Rook", "Rowntree", "Sable", "Sedge", "Shaw",
        "Silver", "Stone", "Thatcher", "Thorn", "Vale", "Ward", "Wheatley", "Willow"
    };

    /** Deterministic even when reloading before the entity's data has been saved. */
    public static String forUuid(UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("uuid");
        long n = uuid.getMostSignificantBits() ^ Long.rotateLeft(uuid.getLeastSignificantBits(), 23);
        n ^= n >>> 33;
        n *= 0xff51afd7ed558ccdL;
        n ^= n >>> 33;
        n *= 0xc4ceb9fe1a85ec53L;
        n ^= n >>> 33;
        return FIRST[(int) Math.floorMod(n, FIRST.length)] + " "
            + FAMILY[(int) Math.floorMod(n >>> 21, FAMILY.length)];
    }
}
