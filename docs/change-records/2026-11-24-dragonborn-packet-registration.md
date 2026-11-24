# Dragonborn packet registration recovery — 2026-11-24

**Status:** Proposed; source-contract audit passed; NeoForge build and in-world verification pending.  
**Date (UTC):** 2026-11-24  
**Issue / PR / source commit:** Branch `recovery/dragonborn-packet-registration-2026-11-24`; based on main `ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55`.  
**Resulting artifact:** No JAR built or released.

## Intent / requested behavior

Recover the missing source registration for the already-authored Dragonborn client/server packet family so companion customization, training, orders, visual state, mounted control and player wing input can actually use their declared NeoForge payloads.

## Before and after

Before: `DragonPackets` declared six payload types and their codecs/handlers, and production call sites sent or received those types. The authoritative `BannerClaim` startup path registered `ClaimMapNetwork::register`, but `ClaimMapNetwork.register` did not call `DragonPackets.register`; the existing `UnifiedWheelNet.register` call was the only adjacent feature registration. The `DragonPackets.register` method had no call in the inspected startup path.

After: `ClaimMapNetwork.register` invokes `DragonPackets.register(registrar)` once. This activates the existing `OpenMenu`, `SaveAppearance`, `TrainingRank`, `Order`, `Visual` and `Ride` payload registrations. `Ride.jump` is the existing player-wing input signal when the player is not mounted on a `DragonCompanion`; it reaches `Dragonborn.wingInput` and is consumed by `DragonPowers.tick`. No new packet type, payload ID, codec or handler logic is introduced.

## Files and systems touched

- `src/main/java/com/bannerclaim/ClaimMapNetwork.java`: import and one registration call.
- `tools/verify_dragonborn_network_contract.py`: static audit of the single registration point, six handler declarations and existing sender/receiver call chains.
- `.github/workflows/source-build-and-traceability.yml`: run the static audit before dependency fetch/build.
- This dated change record.

The Codex itself is not changed here. The current Dragonborn Codex is served through the Ledger WebGUI path and its opener is gated to client-side singleplayer with the optional `webgui` mod; a native multiplayer Codex screen remains a separate parity item.

## Save and network compatibility

No player NBT, `DragonResearch` fields, SavedData, registries, entity IDs, worldgen or save migration changes. Existing worlds remain data-compatible.

The existing payload protocol version `12` is retained because this change does not alter any payload ID, codec or handler semantics; it wires the six already-declared payloads into the registrar. These payloads are non-optional under the current registrar defaults, so NeoForge-to-NeoForge clients and servers must use the updated mod together; a peer missing a required payload is rejected during payload negotiation. Do not mix this source revision with older client builds for multiplayer.

## Tests and results

- **PASS:** Static source-contract assertions were executed against the exact GitHub-fetched main sources before editing. They confirmed the missing registration call, the central mod-bus entrypoint, all six declared handlers, and the existing client/server Ride-to-wing and companion editor/training/order call sites.
- **ADDED:** `tools/verify_dragonborn_network_contract.py` repeats those checks against a checkout and is wired into the source-build workflow.
- **PENDING:** The Python audit has not yet run in a repository checkout in this iteration. The latest GitHub Actions source-build run `#118` and main run `#117` failed before recorded job steps; neither produced a compilation verdict. No local repository checkout is available because the container cannot resolve `github.com`.
- **PENDING:** Full Java 21 NeoForge `clean build`, dedicated-server startup, client/server payload negotiation, companion menu/order use, and player wing-input gameplay tests.

## Artifact provenance

- Base main SHA: `ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55`.
- Pre-change `ClaimMapNetwork.java` blob: `7d87c536a9c7fff77e2a4dc431fbacad25fcf49e`.
- Existing `DragonPackets.java` blob: `1b7dfb0b06fd6937004d688a8def0039e666a80f`.
- Existing `DragonVisuals.java` blob: `d8bc819d51ced001b72c8300c9c51099c7ba01c6`.
- Existing `Dragonborn.java` blob: `bc63257f7613893ba0ad836691f1e6621293babb`.
- Existing `DragonPowers.java` blob: `4c9fa93b10c960de586995351d3a3349729bc905`.
- Reference v25.4 test JAR SHA-256: `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82a`.
- No new source-built JAR or test binary produced.

## Rollback / removal

Revert this PR to remove the import/registration call, static audit, workflow step and this record. No world-save migration or cleanup is required. Reverting restores the previous unregistered Dragonborn packet state, so companion menus, orders, visuals and wing input will again be unavailable.
