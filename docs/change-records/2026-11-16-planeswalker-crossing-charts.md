# Replace Planar Alignment with layered crossing charts

## Intent / requested behavior

Give Planeswalker a Ledger interaction distinct from the Ossuary. The player overlays three maps and chooses a crossing that affects how Rift Step works in the world.

## Before and after

The old puzzle used three linked rings and one north-facing solution. The new chart shows three schematic echoes of a crossing. The Overworld sheet shows approaches, the Nether sheet shows breaks, and the End sheet shows landings. Drag the Nether sheet to match the cairn, then drag the End sheet to match the fracture. The Ledger also supports arrow keys and directional buttons. Once both marks overlap, choose and stabilize a bank.

Near Bank takes the first safe landing beyond an open gap, which lets the player stop close to the edge. Far Bank takes the farthest safe landing within the existing range. Both sample real terrain when Rift Step is cast. The charts depict schematic terrain and work at eligible lodestones even on flat ground. Practice uses the same chart generator without spending charge or changing progression.

## Files and systems touched

`AlignmentPuzzle` generates the charts. `PlanarAlignment` validates shifts, the lodestone site, and the crossing on the server. The Ledger bridge and Planeswalker Codex display the sheets and expose practice and live play. The command path offers `align start`, `align show`, `align shift`, and `align seal near|far`. `Planeswalker` uses the stabilized bank when selecting a landing for Rift Step and when setting Slipstream's initial travel distance.

## Save and network compatibility

The optional `crossing` field defaults to Far Bank for existing saves and preserves the previous landing selection. Live sessions are still temporary and tied to their originating lodestone. One live session costs 10 Planar Charge, lasts up to 60 seconds, and starts a 60-second cooldown. A valid finish lowers instability and preserves First Alignment and Slipstream study rewards. The server rejects premature seals and stale chart revisions.

## Tests and results

Gradle assembly and configured checks passed with Java 21 and NeoForge 21.1.248. The Planeswalker audit tested 128 chart layouts. A headless Chrome smoke test exercised keyboard shifting, pointer drag, bank selection, and the practice flow with a fixture. All nine Planeswalker GameTests passed, including the two landing distances. The full 25-test suite had three known Dragonborn failures previously reproduced on the baseline. The embedded WebGUI view was not exercised in a live Minecraft client.

## Artifact provenance

The local Farstrider preview was copied from the JAR produced by the source build above. SHA-256 is `c12763b2fb31c5a914f80018bbd3cf075272bbc616fe3ae4a4e3259dec5d8536`.

## Rollback / removal

Revert this commit to restore the ring puzzle and original Rift Step landing choice. First Alignment and Slipstream progression remain readable by the prior build.
