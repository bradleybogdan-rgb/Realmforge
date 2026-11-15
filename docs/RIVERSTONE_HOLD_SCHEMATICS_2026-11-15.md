# Riverstone NPC hold schematics — levels 1–4

Integrated November 15, 2026 from the user's verified v25.4 Riverstone JAR patch into the GitHub source baseline.

## Source/version boundary

The GitHub `main` baseline was at `accb0c5` (November 12 source); the supplied v25.4 compiled JAR is newer. **This change ports the hold-template assets and the necessary loader/placement edits only.** It does not reconstruct or sync all other code changes present exclusively in the newer JAR.

The four standalone Riverstone holds replace the *desired template selection for NPC kingdoms of all eight supported cultures*. Their older culture-specific and `_keep72_` templates remain bundled, so saved structures can still be read for restoration during migration. Already-built NPC holdings may be dismantled and rebuilt by existing template-reconciliation logic when the whole footprint is loaded; **back up worlds before testing**.

## Active selection

| Tier | Template ID | X × Y × Z | Ground placement |
| --- | --- | --- | --- |
| 1 Outpost | `bannerclaim_riverstone_tier1_outpost` | 41 × 24 × 41 | Ground level |
| 2 Fort | `bannerclaim_riverstone_tier2_fort` | 129 × 56 × 129 | Ground level |
| 3 Keep | `bannerclaim_riverstone_tier3_keep` | 149 × 96 × 149 | 24 schematic layers underground; above-ground levels remain above the terrain |
| 4 Castle | `bannerclaim_riverstone_tier4_castle` | 209 × 104 × 209 | Ground level; basement-free version |

Resources live in `src/main/resources/data/bannerclaim/structure/` as compressed vanilla Minecraft structure NBT generated from the supplied WorldEdit schematics. The template loader accepts up to 6,000,000 volume cells; the Castle has 4,542,824 cells (209 × 104 × 209) and about 396,940 stored non-air blocks. Tier 3 uses a 24-block negative vertical offset for ground placement; Tier 4 uses zero.

Original WorldEdit sources: `riverstone-outpost-l1.schem`, `Riverstone_Fort_Level_2_Fixed_v7(1).schem`, `Riverstone_Keep_Level_3_Complete(1).schem`, and `Riverstone_Castle_Level_4_Surface_Only_No_Basement.schem`. The separate cellar-excavation-only patch is *not* a castle and is not used here.

## Verification

Run `python tools/audit_riverstone_holds.py` to independently validate each resource's SHA-256 checksum, GZIP integrity, dimensions, core coordinates, and number of stored block entries. The checker passed locally against the four verified NBT outputs before commit. Git blob hashes of all four resources were independently confirmed against their original bytes.

**Untested:** Compiling the updated GitHub source against NeoForge, loading it in Minecraft, territory upgrades, performance during placement, interior furniture inventories, and post-placement structural correctness.

## Known limitations and safety

- **Plot overlap:** Level 4 is 209 × 209 blocks while a 12-chunk hold plot is 192 × 192. It may spill outside the claim, flatten unrelated terrain, or conflict with neighboring settlements. Do not use on a valued save until footprint/claim policy is addressed.
- **Server cost:** Level 4 covers over 4.5 million cells; placing or snapshotting the hold may cause major server pauses and memory pressure.
- **Block entities:** The NBT contains block states and may contain block-entity metadata (275 in the Castle). The existing `NpcHoldTower` placement code does not reconstruct block-entity NBT/inventory contents or decorative entities.
- **Legacy compatibility:** Existing culture-specific resources are intentionally retained, rather than overwritten, to keep old saved template names resolvable. The special Rohan `_keep72_tier1_outpost` asset replaced by the standalone JAR patch was *not* overwritten in this source port.
- **Version mismatch:** This is a source-level integration into the older GitHub baseline, **not** a binary-equivalent rebuild of the user's v25.4 test JAR.

## Suggested manual test

1. Back up or clone a Minecraft 1.21.1 NeoForge world.
2. Run `python tools/audit_riverstone_holds.py` and `./gradlew build`.
3. Verify fresh NPC Tier 1, 2, 3, and 4 holdings using the usual admin/kingdom commands; inspect footprints, Y placement, gate access, block entities, and server tick times.
4. Upgrade and restore old holdings only in a separate test world, especially for Tier 4.
