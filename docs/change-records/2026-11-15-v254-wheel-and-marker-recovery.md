# 2026-11-15 — v25.4 wheel layout and patrol-origin marker source recovery

**Status:** Implemented on recovery branch; pure-Java audit passed locally; full NeoForge CI and in-game verification pending. **Not a v25.4 release.**
**Date (UTC):** 2026-11-15
**Issue / PR / source commit:** Recovery PR created from `main` at `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`; see branch `recovery/v254-wheel-marker-source-20261115`.
**Resulting artifact:** None declared. GitHub Actions may produce an unverified source JAR; do not substitute for the v25.4 binary.

## Intent / requested behavior

Continue recovery of the latest v25.4 test JAR into actual, reversible, GitHub-authored source without clobbering older working features. Start with classes recoverable independently of missing UnifiedWheelScreen and Dragonborn runtime.

## Before and after

- Before: `main` lacked `V251WheelLayout`, `V25WheelText`, and `V254PatrolMarker` Java sources. World route previews had no distinct start ring. The archived v25.4 heading layout carried its older 142px bound in source; that was bytecode-patched to 101 in the test JAR.
- After: those three recovered helper sources are compiled under `src/main`. The text helper has the verified 101px bound. A selected regiment with a preview route and recorded origin draws the original small v25.4 origin ring using the existing line renderer. The five-main/eight-submenu layout logic is restored and audited but intentionally **not wired** to the absent `UnifiedWheelScreen` class.
- Preserved: existing `RegimentWheelScreen`, right-click path controls, formation menus, AI target policy, command actions, chunk/siege logic, and route storage; no replacement of the current command wheel.

## Files and systems touched

- `src/main/java/com/bannerclaim/V251WheelLayout.java`: five-sector main, eight-sector submenu contract; imported original v25.4 authored source, comment corrected.
- `src/main/java/com/bannerclaim/V25WheelText.java`: original authored curved/centered label rendering, with the two center-heading width constants changed 142 to 101, matching the v25.4 bytecode patch.
- `src/main/java/com/bannerclaim/V254PatrolMarker.java`: original authored patrol-origin ring and cross.
- `src/main/java/com/bannerclaim/RegimentLabClient.java`: show origin ring only for selected companies while drawing existing nonempty routes; expose line renderer at package scope to helper.
- `src/audit/java/com/bannerclaim/V251WheelLayoutAudit.java`: 23 pure-Java assertions for five-sector and eight-sector paths.
- `build.gradle`: register `auditV254WheelLayout` and include in normal `check`.
- This change record. Original patch provenance: `recovery/2026-11-v254-command-wheel/authored/` (`PatchV254.java`, `README.md`, and six original helper classes).

## Save and network compatibility

No registry, packet codec, data key, SavedData, command handler, mixin, or persistent world format changed. The client-side route renderer only reads existing `patrolStartPoints`; the helper does not mutate the data. Source-only classes unreferenced by the existing command screen do not activate new command actions. Existing player vs. NPC rules are untouched. No migration required for these changes.

## Tests and results

- Local Java 21 `javac --release 21` + `java com.bannerclaim.V251WheelLayoutAudit`: **PASS, 23 assertions**.
- Full NeoForge 1.21.1 `./gradlew --no-configuration-cache --no-daemon clean build`: not yet observed as passing at record creation. GitHub PR workflow configured to run it.
- In-game route ring, shaders, Xaero overlays, existing world save, commands, and multiplayer: **not tested**. Must verify before marking playable.
- Complete v25.4 Java source parity: **still blocked**; Dragonborn, UnifiedWheelScreen, packet server hooks, target rules and existing-method differences remain.

## Artifact provenance

Baseline commit: `6528a6880c0d217f8eb1bb592c3030abfc0fc2cf`. No source-built mod JAR has been verified for this change. Reference v25.4 binary remains external/test build SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`. The original recovered files are kept intact under `recovery/`.

## Rollback / removal

Revert the eventual merge commit / this PR, or remove the three helper source files, audit and Gradle task, undo the two `RegimentLabClient` edits, and remove this record only if deliberately superseded by a newer history entry. No saved-data migration. If later UI integrations depend on `V251WheelLayout` or `V25WheelText`, update those references first.
