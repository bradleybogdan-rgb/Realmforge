# Realmforge v7 — Xaero World Map command parity (experimental)
Date: November 23, 2026

## Build provenance

This patch applies to the **user-uploaded experimental v6 binary**, not the older normal GitHub source tree.

- Baseline JAR: `realmforge-v6-ledger-kingdom-identities-EXPERIMENTAL.jar`
- Baseline SHA-256: `9919c30d59dd90f8beb0a249f21a6027a796063cd99bfa4b8fa1482446671e95`
- Output JAR: `realmforge-v7-xaero-command-parity-EXPERIMENTAL.jar`
- Output SHA-256: `ad45930661c1aa21de43b29ff05965168411930f1a0de586c6936e5fda37a78a`
- Complete reconstruction bundle attached in conversation: `realmforge-v7-xaero-command-parity-SOURCE-AND-PATCH.zip` (includes helper Java sources, ASM injectors, modified binary classes, test stubs, test sources, build script, manifest and validation output)
- **No clean Gradle release or in-game Minecraft runtime test is claimed.** Preserve this record until source parity with the actual uploaded version is recovered.

## Implemented

- Xaero native Realmforge inspection menus now receive both press **and release** events. Previously, the MapRegimentCommands release handler canceled the right release whenever regiments were selected, preventing menus (Inspect Claim/Battle Report/Info) from opening properly.
- Xaero's generic empty-map right-click menu is suppressed. Native Realmforge overlay context actions remain available. Left-clicking outside an open inline command menu closes it.
- Left-click selection, Ctrl-additive selection, drag selection, and blank-map deselection use original Realmforge rendered marker rectangles.
- Single and double RMB reuse the existing saved patrol waypoint / attack-move routes (285 ms double-click threshold). Ctrl+RMB queues waypoints and Ctrl+RMB near regiment origin closes a patrol loop. World-map route line/dot overlay uses Xaero's renderer projection and has a hard 1,500-fill/frame draw budget.
- RMB on another regiment with a selection sends a single **map_target** intent. Server validates diplomacy and resolves attack for hostile targets, escort for owned/allied targets; neutral orders are rejected. No trust in NPC marker color. The server periodically refreshes target-linked movement and saves the relations in PatrolManager SavedData. Existing BannerAI remains the only physical movement controller.
- Restores complete MapRegimentOrdersScreen root, including formation, behavior and battalion pages: previous V24MapMenu filtering truncated its list.
- Target-linked orders are removed when a direct waypoint/movement command supersedes them. Rejected initial movement requests do not persist phantom links. Session-only queued mouse state resets on map-command toggle/disconnect.

## Binary changes

Existing entries modified, **5**:
1. `com/bannerclaim/MapRegimentCommands.class`
2. `com/bannerclaim/ClaimXaeroOverlay$OverlayRenderer.class`
3. `com/bannerclaim/PatrolManager.class`
4. `com/bannerclaim/PatrolManager$State.class`
5. `com/bannerclaim/V24MapMenu.class`

New class entries, **5**:
1. `com/bannerclaim/MapInputV7.class`
2. `com/bannerclaim/MapRouteV7.class`
3. `com/bannerclaim/MapTargetOrdersV7.class`
4. `com/bannerclaim/MapTargetOrdersV7$Link.class`
5. `com/bannerclaim/MapTargetOrdersV7$Position.class`

All **2,861 other baseline archive entries remain byte-identical** when decompressed, including pre-existing v6 ledger HTML/JS/CSS, siege handling, the cultural hold generator, and unique NPC heraldry functionality. JAR CRC integrity passed. A second independent rebuild had identical decompressed entries across the full JAR.

## Validation (not equivalent to actual Minecraft gameplay)

- **22** isolated map event assertions passed (own selection, Ctrl-additive, menu release, popup control, target intents, waypoint and loop closure).
- **13** isolated server order assertions passed (attack pursuit, dynamic follow, save/reload, manual override, allied escort, rejection, initial route failure).
- Real helper route paint path exercised with mock GuiGraphics; 1,500-fill/frame cap confirmed under 16x32 waypoint load.
- JVM ASM BasicVerifier analyzed **377 methods** in 10 patched/added class entries (including nested helper classes).
- Rebuilt JAR passes ZIP CRC integrity; no added duplicate mod installation or extraneous resource edits.

## Testing and known limitations

In a backed-up test world install v7 instead of v6 on both client and server, then test Inspect Claim, regiment Info, Battle Report, selection, drag, single/double right click, Ctrl waypoint route + origin closure, and enemy attack / friendly escort as targets move. Retest after server restart. Inspect `latest.log` for `[Realmforge map v7]` and `[Realmforge map target]`.

The map route drawing uses the existing client-side `PatrolMapClick.travelRoutes` presentation cache and does **not** yet resynchronize full saved polylines after a reconnect. The persistent server movement route itself is unaffected.

This version is a **binary patch release, not a source-parity Minecraft build**. In-game UI and physical AI testing are still needed. Do not describe the feature as runtime-proven.
