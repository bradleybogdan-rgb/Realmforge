# 2026-11-29 — Distinguish V18 trunk spark from legacy ground spark

Status: Draft recovery; not merged.
Current main: 4530b803ed66440a90489b4c4fcb3fa0dbd41607
Branch: fix/dragonborn-v18-trunkspark-duplicate-2026-11-29
Source: the V18 trunk fallback portion of `DragonBreathLightningV16.java` and its preserved V18 patch archive.

## Intent / requested behavior

Resolve the duplicate nested class compilation error while preserving both the immediate V18 trunk particles and the legacy ground-residue particle/render behavior. Rename the new trunk-only particle to `TrunkSparkV18`; retain the existing legacy `TrunkSpark` class unchanged.

## Before and after

- **Before:** two nested `TrunkSpark` declarations in the same outer class; compileJava reports a duplicate class.
- **After:** the new trunk fallback calls and class use `TrunkSparkV18`; the legacy `TrunkSpark` ground class remains intact. The new V18 constructor/particle behavior is unchanged.

## Files and systems touched

- `src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonBreathLightningV16.java` — rename the trunk-only particle and two call sites.
- `tools/audit_v18_lightning_fallback.py` — audit the renamed trunk class and preservation of the legacy ground class.
- `tools/audit_v18_lightning_simulation.py` — update the isolated stub to the renamed class.
- This record.

## Save and network compatibility

Client-only particle naming. No gameplay damage, packet/protocol, entity, NBT, SavedData, registry, world-save or migration change.

## Tests and results

- **Not yet verified:** existing V18 source-contract and Java simulation will run in the hosted source-build workflow after this branch is pushed.
- Current PR #136 source-build run 46256871186 reported duplicate `TrunkSpark` and a `DragonCompanion.java:60` missing-symbol error for `DragonWarOrders`. The same-package `DragonWarOrders.java` source exists on current main; the next compile will determine whether that second error cascades from the duplicate.
- Full Gradle/NeoForge compilation, client rendering and in-world testing remain outstanding until the workflow completes.

## Artifact provenance

- Current main `DragonBreathLightningV16.java` blob: `50293e0c3ed01f9430fdb114244ea0f8f7453a73`.
- Preserved V18 patch source: `recovery/2026-11-dragonborn/by-patch/Realmforge-V18-Lightning-Patch/developer_source/DragonBreathLightningV16.java`, blob `443d14f207f8adb086485f8363b36df1dab4d578`; it contains the trunk-only spark implementation.
- Base main: `4530b803ed66440a90489b4c4fcb3fa0dbd41607`.

## Rollback / removal

Revert the three source/audit changes and this record. No save cleanup or migration.
