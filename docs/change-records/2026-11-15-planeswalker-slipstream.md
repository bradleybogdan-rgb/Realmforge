# Farstrider Slipstream and six tertiaries

- **Date:** November 15, 2026
- **Branch:** `feature/planeswalker-foundation` ([draft PR #61](https://github.com/bradleybogdan-rgb/Realmforge/pull/61))
- **Target:** Minecraft 1.21.1, NeoForge 21.1.248, Java 21

## Intent / requested behavior

Continue converting the Planeswalker Atlas catalog into gameplay. Implement Rift Step's Slipstream branch and all six of its authored tertiaries, with real unlocks and loadout controls in the Ledger.

## Before and after

Rift Step previously offered its initial wilderness blink. The Farstrider can now complete a **Gap Study** by using that blink across at least one block of unsupported space to a safe landing. Look at a nearby wilderness lodestone before opening the Ledger. Select **Farstrider → Rift Step → Slipstream** to learn and equip it. Later live Alignments earn one Slipstream study point. Spend them on the six tertiaries at the same type of site. Returning to base Rift Step preserves earned nodes.

## Files and systems touched

- `Planeswalker.java` resolves the initial path, Gap Study, base cast, chained cast, resources and cooldown.
- `Slipstream.java` advances the caster in bounded server ticks, rechecks collision and protection throughout, and adds a cloud wake. Wake Draft grants a short speed current to the caster and nearby applicable players. Banked Momentum carries sprint speed out of a successful glide. Slip Turn revalidates and previews an adjusted landing while the caster steers. Air Catch clears downward speed and fall distance on a valid landing. Chain Current allows a single paid blink across open air within 30 server ticks after a glide. Wind Shear makes one slight turn per passing hostile-mob projectile, with a maximum of four per glide.
- `PlanarAlignment.java` uses the same lodestone sightline for Alignments and study actions. Successful live Alignment after mastering the gap grants one study point. `LedgerWebBridge` exposes the server result and current status. `planeswalker-codex.js` and `.css` provide the learn, equip, purchase, and learned-state controls.
- `Ascendancy` and `AscendancyCommands` clear active glide state on player lifecycle transitions and expose an equivalent command route. Use `/ascendancy planeswalker slipstream learn`, `equip`, `unequip` or `upgrade <node>` while looking at the lodestone.
- `SlipstreamGameTests.java` tests actual cast behavior, anchor unlocks, currency and replay checks, all six tertiaries, and an obstacle placed after the glide starts.

## Save and network compatibility

Gap Study and learned nodes use existing Ascendancy achievements and unlocks. The optional `study_points` value defaults to zero in prior Planeswalker saves. The equipped marker persists independently of learned nodes. Active glide and chain state are scoped to the server player and current dimension. Existing Rift Step commands and wheel bindings use the equipped branch. The Ledger sends a node ID and intent. The server checks mastery, balance, parent, ownership, and the lodestone site before saving.

The branch retains wilderness-only casting. Wake Draft applies to the solo runner and allied players in permitted wilderness. Wind Shear handles hostile-mob projectiles, excludes allied and player projectiles, and keeps the original projectile and owner. An obstructed cast retains its committed resource cost after motion starts. A rejected follow-up keeps the original cooldown and spends no extra Charge.

## Tests and results

- Gradle assembly and all configured audits completed using cached NeoForge artifacts.
- The browser exercised Learn, Equip, Learn Wake Draft, learned-state feedback, and the return to base Rift Step against a local test bridge. The Minecraft client and live embedded WebGUI still need playtesting.
- All eight Planeswalker GameTests passed on an isolated dedicated NeoForge server, including the four new Slipstream tests. The full suite passed 21 of 24 tests. The same three Dragonborn failures also reproduced on unchanged main.

## Artifact provenance

The updated local preview JAR is built from the draft branch with Java 21 and NeoForge 21.1.248. SHA-256 `4abcd302a614e65e9a0d20e8fd0141cd640c9570b8355e16b396a60026a10e27`.

## Rollback / removal

Revert the Slipstream milestone commit to restore the previous Planeswalker preview. Existing base Rift Step unlocks remain readable by that preview. Reverting removes the glide and its Ledger controls.

## Next bounded milestone

Implement Rift Step's Needlepoint and Pursuit branches and their twelve tertiaries. Later milestones cover the other signature skills, custom Planar Anchors and Waygates, The Between, Reality Scars, and the remaining minigames.
