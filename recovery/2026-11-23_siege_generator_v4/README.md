# Siege generator v4 — post-build regiment spawn fix (2026-11-23)

## Issue
Tester report: SIEGE battle generated a cultural hold, but neither army appeared.

In the uploaded v3 JAR, `SiegeHoldArena.prepare` built the castle before `RealmforgeSimulator.spawnOne`, while army anchors were precomputed before construction. A defender's spawn could end up obstructed by the generated structure, causing the first deployment to fail and leaving the hold behind. This is a plausible code-level cause; no in-game log was supplied to prove it was the only cause.

## Test artifact
- `realmforge-physical-siege-cultural-holds-v4-SPAWN-FIX-EXPERIMENTAL.jar`
- SHA-256 `b7b954429befb7ec80e2e15615a37caf615e9e02e8abe0c6fa0e654d2bc5a844`
- Companion source, patch script and mock test: `realmforge-siege-generator-v4-SPAWN-FIX-SOURCE.zip` (provided as conversation artifact).
- Based directly on the v3 experimental JAR. The main repo does **not** contain full current Simulator source; this record is the recovery contract, not a claim of clean source parity.

## V4 changes
1. After hold generation, choose safe, already-loaded ground for each regiment: two blocks of headroom, full upward support, and approximately level 9×9 footprint. Use original field-battle position unchanged when no test hold is active.
2. Move Army B staging toward the south gate, visible facing the hold; keep Army A inside on the north/defensive side.
3. On `startBattle` deployment failure, call original simulator fixture/army clear path before returning. If terrain cleanup fails, the user still needs a backup.
4. Keep the original NPC/player simulator spawn and BannerAI combat handling. No new AI controller, KOTH flags, or terrain-restoration journaling.

## Bytecode change inventory
- Modified `RealmforgeSimulator.class`: call spawn selector before existing `spawnOne`, call rollback in both exception handlers; make existing `clear` package-accessible for helper.
- Modified `SiegeHoldArena.class`: add active-for-player guard.
- Modified `SiegeArenaGeometry.class`: move attacking anchors nearer the gate.
- Added `SiegeBattleSpawn.class`: post-build loaded-ground search and failure cleanup.

## Validation and limits
- Mocked blocked-courtyard/loaded-chunk terrain selection passed.
- ASM BasicVerifier passed all 83 methods in four edited/new classes.
- JAR ZIP CRC passed; all unrelated entries unchanged.
- **Minecraft client/server runtime NOT tested**. All large-level footprint/load limitations and v3 incomplete rollback safety warnings still apply.
- First test: Level 1 Ashspire, two small armies, disposable flat world. Check `/realmforgesim status` for regiment counts and report exact chat error / `latest.log` if spawns fail again.

See v3 recovery record at `recovery/2026-11-23_siege_generator_v3/README.md`.
