# Dragonborn V18 instant sea-lightning trunk recovery — 2026-11-24

**Status:** Recovered production-source method proposed; exact-source contract audited; Java/NeoForge build and in-world verification pending.
**Date (UTC):** 2026-11-24
**Issue / PR / source commit:** Recovery from the archived V18 sea-lightning patch; PR pending creation.
**Resulting artifact:** None built.

## Intent / requested behavior

Restore the V18 reliability fallback that emits a full-length, immediate luminous particle trunk alongside the persistent connected lightning mesh, so sea-dragon lightning remains visible when a graphics mod does not draw the long custom ribbon.

## Before and after

Before: DragonBreathLightningV16.emit calls pulseVisibleTrunk, but the current main implementation of that method is empty. The archived V18 source supplies the missing method. After: the exact archived method is transplanted into the empty main method, emitting a bounded set of billboard fallback particles over the entire mouth-to-hit path on the same tick. The connected V19 mesh renderer, channel behavior, ground residue and sound logic remain unchanged.

## Files and systems touched

- src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonBreathLightningV16.java: restore the exact archived pulseVisibleTrunk method.
- tools/audit_v18_lightning_fallback.py: add a source-contract audit for segment bounds, endpoint inclusion, path envelope, sprite layers, existing emitter call and existing TrunkSpark lifetime/fullbright/fade.
- .github/workflows/source-build-and-traceability.yml: run the source-contract audit in CI.
- This dated record.

## Save and network compatibility

No NBT, SavedData, entity IDs, registries, payloads, network protocol or server gameplay changes. This is a client-side visual-only recovery. It adds no damage, attack, collision or world mutation path. No save or network migration.

## Tests and results

- PASS: 16/16 connected exact-source contract assertions against fetched current main and archived V18 source blobs, before creating the branch. Verified the empty main method, archived replacement, 112-step bound, minimum/spacing, endpoint-inclusive loop, sinusoidal envelope, tick phase, crosswind basis, two atlas layers, two particle-add sites, existing emitter call, existing TrunkSpark lifetime/fullbright/fade, and absence of a damage path.
- PASS: Python audit syntax and block-parser were checked against a synthetic fixture earlier in this run; this does not execute the audit against a Realmforge checkout.
- PENDING: Committed audit execution from a checkout, Java 21 NeoForge compilation, GPU/shader rendering, particle/resource registration, server/client test and in-world sea-dragon breath test. Hosted Actions jobs remain failing before steps, so they do not provide a compile verdict.

## Artifact provenance

- Base main SHA: ac93b6f1a9b41559bbb973c7c01f6b41a1c00e55.
- Current main file blob: 7cfa46a0f82ffdf2f7305ad7164a47d3482451f3.
- Archived V18 file blob: 443d14f207f8adb086485f8363b36df1dab4d578.
- Original V18 test source blob: f398c58dbb141a7e0942ddde364e4e0c3f5a8b93.
- Archived patch source: recovery/2026-11-dragonborn/by-patch/Realmforge-V18-Lightning-Patch/developer_source/DragonBreathLightningV16.java.
- No source-built JAR or runtime test result.

## Rollback / removal

Revert the production-file method transplant and remove the audit/workflow step and record. No save or network migration is required.

## Additional offline Java 21 simulation — November 24

- Added \`tools/audit_v18_lightning_simulation.py\`, which extracts the exact \`pulseVisibleTrunk\` method from the production source, compiles it with \`javac --release 21\` against small synthetic API stubs, and simulates the particle positions/counts.
- **PASS:** 1,394 assertions on the locally copied method fixture: short-strike suppression; minimum, 48-block, hard-cap and vertical-basis paths; exact endpoint inclusion; finite coordinates; lateral-jitter bound; layer/segment counts; deterministic geometry.
- The 48-block simulation emits 141 fallback particles per method invocation; the hard 112-segment cap yields 170. This is a bounded synthetic particle-count result, not a client-performance benchmark.
- The script was tested against a synthetic fixture containing the recovered method. It is now wired into the workflow for execution against the repository checkout; that checkout execution and hosted CI remain pending.
- Stubs do not verify real Minecraft particle lifecycle, graphics/resource loading, or GPU rendering.


## Archive source cross-check

- Fetched the archived patch source at \`recovery/2026-11-dragonborn/by-patch/Realmforge-V18-Lightning-Patch/developer_source/DragonBreathLightningV16.java\`, blob \`443d14f207f8adb086485f8363b36df1dab4d578\`.
- Fetched the recovered production source on the PR branch, blob \`3e25bc480303b56ac64937548488d944b8be41e0\`.
- **PASS:** Extracted \`private static void pulseVisibleTrunk\` methods compared equal byte-for-byte (1,572 characters); this confirms the method transplant matches the archived method exactly.


## Additional geometry revalidation — November 24

- Recompiled a local Java 21 synthetic harness from the recovered method text with a stub matching the current `CompanionBreath.crosswind` normalization/fallback shape.
- **PASS:** 2,197 assertions across six path cases: minimum-length, 48-block reach, hard segment cap, vertical, near-vertical and diagonal. Assertions covered segment/particle counts, endpoints, finite coordinates, bounded lateral jitter and deterministic positions.
- Updated `tools/audit_v18_lightning_simulation.py` to add the near-vertical and diagonal paths and to model the crosswind normalization/fallback more closely.
- **Limitation:** The locally executed harness used a manually copied method text and synthetic APIs; it was not executed from a Realmforge checkout. The committed script remains the checkout-based verifier. Minecraft/NeoForge compilation, actual particle lifecycle/rendering and GPU performance remain unverified.
- Branch script update commit: `7e46d611e6f388b23764f471f4fef79da868fbb3`.


## Current-main reconciliation — 2026-11-25

- Reconciled this recovery branch with current main `98e7da42db2e3927da7cddbb7df87aa57e14ffb0` in a two-parent commit; the prior recovery head `1e85d52fb18aac8c81c84f2721ee8eab20a42856` is retained as parent two.
- Exact source comparison confirmed the production file is otherwise identical to main after removing the `pulseVisibleTrunk` method. The only production replacement is the previously empty method with the archived V18 implementation.
- The main source-build workflow is preserved; this branch adds only the two audit/simulation steps. The four source/audit paths and the dated record are applied to the current main tree without replacing unrelated main changes.
- Local Java 21 synthetic simulation re-executed during reconciliation: **2,197 assertions passed**, six geometry cases. The fixture used a copied method body from the fetched branch; it is not a full-checkout or NeoForge build.
- Hosted CI remains runner-allocation blocked. Real particle lifecycle, renderer/resource loading, shader interaction, performance and in-world breath behavior remain unverified. This remains a draft.
