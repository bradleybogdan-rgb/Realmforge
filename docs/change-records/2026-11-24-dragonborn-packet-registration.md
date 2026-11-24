# Dragonborn packet registration recovery — 2026-11-24

**Status:** Proposed; 28 exact-source contract assertions passed; NeoForge build and in-world verification pending.  
**Date (UTC):** 2026-11-24  
**Issue / PR / source branch:** PR #108, branch `recovery/dragonborn-packet-registration-2026-11-24`; based on main `ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55`.  
**Resulting artifact:** No JAR built or released.

## Intent / requested behavior

Recover the missing source registration for the already-authored Dragonborn client/server packet family so companion customization, training, orders, visual state, mounted control and player wing input can use their declared NeoForge payloads.

## Before and after

Before: `DragonPackets` declared six payload types and their codecs/handlers, and production call sites sent or received those types. The authoritative `BannerClaim` startup path registered `ClaimMapNetwork::register`, but `ClaimMapNetwork.register` did not call `DragonPackets.register`; the existing `UnifiedWheelNet.register` call was the only adjacent feature registration. The `DragonPackets.register` method had no call in the inspected startup path.

After: `ClaimMapNetwork.register` invokes `DragonPackets.register(registrar)` once. This activates the existing `OpenMenu`, `SaveAppearance`, `TrainingRank`, `Order`, `Visual` and `Ride` payload registrations. `Ride.jump` is the existing player-wing input signal when the player is not mounted on a `DragonCompanion`; it reaches `Dragonborn.wingInput` and is consumed by `DragonPowers.tick`. No new packet type, payload ID, codec or handler logic is introduced.

## Files and systems touched

- `src/main/java/com/bannerclaim/ClaimMapNetwork.java`: import and one registration call.
- `tools/verify_dragonborn_network_contract.py`: static audit of registration, all six handlers and unique IDs, existing sender/receiver paths, owner/range validation, bounded mount input, wing-input safety and appearance validation.
- `.github/workflows/source-build-and-traceability.yml`: run the static audit before dependency fetch/build.
- This dated change record.

The Codex itself is not changed here. The current Dragonborn Codex is served through the Ledger WebGUI path and its opener is gated to client-side singleplayer with the optional `webgui` mod; a native multiplayer Codex screen remains a separate parity item.

## Save and network compatibility

No player NBT, `DragonResearch` fields, SavedData, registries, entity IDs, worldgen or save migration changes. Existing worlds remain data-compatible.

The existing payload protocol version `12` is retained because this change does not alter any payload ID, codec or handler semantics; it wires the six already-declared payloads into the registrar. These payloads are non-optional under the current registrar defaults, so NeoForge-to-NeoForge clients and servers must use the updated mod together; a peer missing a required payload is rejected during payload negotiation. Do not mix this source revision with older client builds for multiplayer.

## Tests and results

- **PASS:** 28 exact-source contract assertions executed against GitHub-fetched branch/main source blobs. They verified one authoritative registration call, protocol version 12, all six directionally correct handlers exactly once, six distinct Dragonborn payload IDs, existing client sender paths, owner UUID and companion entity ID checks for appearance/training, owner/alive/range checks for orders, actual-rider/owner/stage-3 checks for mount movement, clamped untrusted movement axes, active-form/passenger restrictions, fresh wing-input expiry and movement-state gates, plus species/body and skin-model validation.
- **ADDED:** `tools/verify_dragonborn_network_contract.py` now encodes those invariants and is wired into the source-build workflow. Its revised source passed Python 3.13.5 syntax compilation in an isolated check; the filesystem-scanning script itself has not yet run from a repository checkout in this iteration. The 28 assertions were independently executed in the connected-tool source harness against the exact fetched files.
- **PENDING:** PR Actions run `#119` and main run `#117` failed before recorded job steps; neither produced a compilation verdict. The available container cannot resolve `github.com`, so a local repository checkout and Python-script execution were unavailable.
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


## Follow-up — bounded codec regression coverage (November 24, 2026)

- Expanded the source-contract audit to verify the 65,536-byte NBT accounter and reject non-compound reads, confirm the OpenMenu rank tag and SaveAppearance skin use the bounded compound reader, and preserve 256-character bounds on appearance-body and training-ability codec strings.
- **PASS:** 34/34 exact-source contract checks executed in the connected-source harness against fetched GitHub source (the four codec-boundary checks included). This is a source inspection harness, not a local checkout execution of the committed Python audit and not a Java/NeoForge build.
- The committed Python audit now contains these additional checks and remains wired into the PR workflow. Full checkout execution, Java 21 build and dedicated-server/client tests remain pending.
- No runtime code, payload IDs, codec wire format, protocol version, save data or registry changes were made. Rollback remains the targeted revert of PR #108.
