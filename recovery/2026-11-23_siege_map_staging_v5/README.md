# Realmforge Siege Map & Staging v5 — experimental recovery record
Date: 2026-11-23

## User build
Binary delta on `realmforge-physical-siege-cultural-holds-v4-SPAWN-FIX-EXPERIMENTAL.jar`. Output `realmforge-siege-map-and-staging-v5-EXPERIMENTAL.jar`. SHA-256: `1fe03c7e82ba7249d7bbd1bc31ffbd1263355c1ef86fdd1f91367507c3a42a7a`.

The full 18-file helper source, ASM patcher, stubs, tests, and packaging procedure were delivered to the user as `realmforge-siege-map-and-staging-v5-SOURCE.zip`. The updated binary JAR is a separate conversation artifact.

## Exact changes
1. `V24MapInput.press`: only intercept right-click in active command-mode Ctrl group orders. Native Xaero context menus are no longer canceled on ordinary right-click.
2. `ClaimEvents.sendMapSnapshot`: append server-authoritative virtual NPC siege stage flags before existing map visibility filtering. Do not load chunks or place blocks.
3. `NpcKingdomManager.mapHoldingInfo`: append flag stage and partial percent to holding map info.
4. `ClaimXaeroOverlay` and its renderer: draw an amber dashed siege ring at holding half-width + eight chunks, only when a siege chunk is visible to the player, plus current flag stage/percentage label.
5. Align seven radius checks in `NpcKingdomManager`, `ClaimEvents`, and `PatrolManager` to the same claim-half-width plus eight chunks, including virtual siege targeting and physical-group membership.
6. `NpcKingdomManager.movePatrols`: conservative NPC virtual hostile-hold movement restriction and same-destination siege approach-cohort halt. No teleport.
7. `ClaimEvents.countSiegeForces`: circular 48-block horizontal KOTH with 32-block vertical eligibility, including defenders behind walls.

## Bytecode delta
Modified six existing classes:
`V24MapInput`, `ClaimEvents`, `NpcKingdomManager`, `PatrolManager`, `ClaimXaeroOverlay`, `ClaimXaeroOverlay$OverlayRenderer`.
Added four pure/new helpers:
`SiegeVirtualMap`, `SiegeSpatialPolicy`, `SiegeMapPresentation`, `SiegeKothGeometry`.
All under `com/bannerclaim`.

## Testing
- Pure Java regression checks passed, covering virtual stage/progress visibility, 3x3/12x12 radius, claim map secrecy, approach cohort halt.
- ASM BasicVerifier passed 1,083 methods.
- ZIP archive CRC passed and all other archive entries retain original CRC.
- **Not tested in Minecraft runtime.** Install on matching NeoForge 1.21.1 client/server in a backed-up test world. Report logs if problems.

## Deliberate limitations
- Virtual siege warfare is **not** replaced with independent per-flag KOTH combat resolution. The existing single progress counter and stage route remain, now visible on the map.
- No permanent NPC battalion identity, synchronized military formation march speed, or player-virtual protected-claim navigation yet. The NPC approach guard is a small precaution.
- No terrain corridor demolition, snapshot of combat destruction, chest NBT restoration or automatic rollback. The v4 cultural generator remains experimental.
- The repository's regular source is not at parity with the user's v4+v5 uploaded binary. This is a source recovery record, **not** a clean compiled release. Do not blindly apply helper source to an older version and claim parity.

## Manual smoke test
Open Xaero and inspect a claim/regiment/battle using native right-click. Trigger a virtual NPC siege and verify a visible ring, red current chunk, orange breached chunks, and stage percent. Approach during a siege and verify physical units appear outside an intact hold; defender units within 48 blocks can contest from behind the wall. Field Battle remains unchanged. Use matching client/server JARs and keep backups.
