# Start the Planeswalker Farstrider vertical slice

- **Date:** November 15, 2026
- **Base:** Realmforge `main` at `4e8a3c69f311a0887e7dde5fe55ba98377af48bd`
- **Target:** Java 21, Minecraft 1.21.1, NeoForge 21.1.248

## Intent / requested behavior

Begin adding Planeswalker to Realmforge using the supplied [master specification](../design/planeswalker-master-spec.md) and progression catalog. Begin with a bounded Farstrider slice and validate it using the existing source project and player progression, claim, and ability-wheel systems.

## Before and after

The existing Calling system already authorizes casts on the server and shares the wheel with Iron's Spells. A draft Farstrider trial now uses that path for the **base Rift Step** and exposes the Charge and Instability loop through the action bar. The trial is explicitly enabled for a fresh character on a test server by an operator. A nearby wilderness lodestone provides a functional, server-validated Alignment puzzle that spends Charge and can reduce Instability.

The imported catalog carries the authored 5/25/75/450 definitions. Playable scope in this branch is the Farstrider trial, base Rift Step, and the lodestone Alignment trial.

## Files and systems touched

| System | Source and responsibility |
| --- | --- |
| Catalog | `data/bannerclaim/planeswalker/progression.json` from the implementation pack. `PlaneswalkerCatalog` validates branch sizes, ownership, IDs, descriptions, costs and prerequisites. |
| Player saves | `Progress` owns the additive `ascendancy_data.planeswalker` compound. `PlanarState` stores the version, meters and deadlines. |
| Cast and wheel | `AscendancyCommands` dispatches `planeswalker_rift_step`; `WheelModel` and `UnifiedWheelClient` offer that entry to the trial character. |
| World validation | `Planeswalker` resolves the cast from server-side player aim, samples the player's collision volume along a short same-level path, and requires safe footing. `ClaimEvents` supplies its claim, influence and siege-chunk checks. |
| Alignment | `PlanarAlignment` owns live puzzle sessions. `AlignmentPuzzle` defines three coupled rings. Starting consumes Charge and persists the retry deadline. Completion changes Instability. |
| Feedback and cleanup | `Ascendancy` updates the action bar and clears active Alignment on logout, dimension change, and respawn. Base Rift Step plays entry and exit particles and a sound. |
| Ledger | The existing Web Ledger and its routes were inspected. Ledger integration is pending and the current wheel uses the existing progression sync rather than a new packet shape. |

## Save and network compatibility

Existing characters load empty Planeswalker state. The existing clone handler copies the persistent state, including cooldowns, through `Progress`. Alignment sessions are temporary and server-owned. A canceled session retains the Charge spent at start and persisted cooldown. Rift Step sends cast intent through the current command and wheel path. The server determines the destination. The trial only allows the caster to travel within the same dimension and through loaded wilderness. Failure to find a landing spends no Charge and sets a five-tick retry delay.

## Tests and results

- Verified GitHub `main` at the listed base. Baseline Gradle assembly and configured audits passed using existing NeoForge development artifacts.
- Gradle assembly and all configured `check` audits passed. The foundation audit verifies exact catalog counts, parent links, malformed catalog rejection, resource and rupture boundaries, and solvability of all 64 Alignment states.
- Three Planeswalker GameTests passed on an isolated NeoForge dedicated test server. They exercised an eligible cast, cooldown replay rejection, an obstructed cast with no Charge loss, and lodestone Alignment start, rotation, replay and site-loss rejection.
- The full branch GameTest suite reported 16 passes and three failures in existing Dragonborn tests. The unchanged base reproduced all three and also failed a fourth Dragonborn test. The three shared failures were `empoweredbreathacquiresanddamagesdistantenemy`, `companionandsoulbondhaveoneowner`, and `dragonbreathleavestimedelementalhazards`. Both runs used the cached Minecraft asset index after the downloader hit a certificate error.
- Manual client, reconnect, old-world, multiplayer claims, and siege verification remain open.

### Try the draft on a test world

1. Use a fresh character with operator permissions. Run `/ascendancy planeswalker trial`.
2. Equip **Rift Step** in the unified wheel or use `/ascendancy cast planeswalker_rift_step` in open wilderness. Try again in front of a wall and immediately after a successful step.
3. Place a lodestone in wilderness and look at it from close range. Run `/ascendancy planeswalker align start`.
4. Turn the inner, middle or outer ring with `/ascendancy planeswalker align turn <0..2>`. Each turn advances the next ring twice. Align all three north and run `/ascendancy planeswalker align seal`.

## Artifact provenance

The design catalog was copied from `Realmforge_Planeswalker_Codex_Implementation_Pack.zip` and has SHA-256 `239b66f9cda15f3db8657af7aff9744cbd7428e137fcd3f372065bfb902f13ba`. The branch build uses the repository wrapper configuration with Java 21 and local NeoForge 21.1.248 development artifacts. The local preview JAR SHA-256 is `b31328a98483a9f24e5bd68d68a697dcaa0d757e4da5fdfbd4b07e5503411911`.

## Rollback / removal

Revert this milestone's commit to remove the trial, assets and handlers. Trial characters should remain in disposable test worlds. Restoring older source removes the trial cast and display, and the older source will omit the Planeswalker compound the next time it writes the player progression.

## Next bounded milestone

Implement the first complete Rift Step modifier path, **Slipstream**, and its six functional tertiaries. Extend the safe casting path to support bounded movement and server-resolved projectile interactions, then prove each effect in a focused GameTest. Phase 1 also still needs Needlepoint and Pursuit, the normal discovery and specialization flow, a custom Planar Anchor, and Ledger/HUD integration. Later phases cover Waygates, Atlas, The Between, Reality Scars, minigames and the remaining signature skills.
