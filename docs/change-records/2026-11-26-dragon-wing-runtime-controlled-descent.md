# 2026-11-26 — Controlled glide descent wired to the DragonWingPhysics helper

**Status:** Draft behavior integration; exact-source contract reviewed before commit. Full NeoForge compilation and in-world testing remain unverified.  
**Base main:** `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`.  
**Scope:** Mode-1 controlled glide only; mode-2 vault and mode-3 crosswind legacy paths are retained.

## Source provenance

- `Dragonborn.java` original main blob: `bc63257f7613893ba0ad836691f1e6621293babb`; adds only an ephemeral `glideOpenTicks` counter to Activity.
- `DragonPowers.java` original main blob: `4c9fa93b10c960de586995351d3a3349729bc905`; mode-1 glide now calls the existing `DragonWingPhysics.advanceDeployed` and only resets `fallDistance` after the helper reports stabilized descent.
- `DragonWingPhysics.java` original main blob: `dee8e00bb56d384d5c59d48141b0cdf371e46e31`; unchanged.
- `Progress.java` original main blob: `2ab6fc7ae243d5a4cc8727a435b1e9e31b981f6f`; unchanged.
- Source-build workflow original blob: `3df47f37931b91bb56bad7672699387c36f84aa2`.

## Change

- Reset the ephemeral counter when the glide ability starts or its shift-cancel condition ends it.
- Unfurl the controlled glide across eight ticks, bounded at eight.
- Use the existing pure helper for mode 1; shift changes the helper from glide to controlled dive.
- Keep mode 2 (vault) and mode 3 (crosswind) on their existing branch, avoiding unrelated changes.
- Do not reset fall distance until the helper's controlled-descent result is stabilized.
- No persistent field, NBT, SavedData, packet, registry, protocol or progression changes.

## Validation and limits

- **PASS:** 14 exact-source pre-write predicates against fetched main content; verified replacement anchors were unique.
- **PASS:** Existing exact-source `DragonWingPhysics` audit reported 950 assertions in the prior recovery iteration; this run did not recompile the full helper/audit checkout.
- **Added:** Python source-contract audit with 14 predicates and synthetic self-test, wired before Gradle build.
- **NOT VERIFIED:** Python audit executed against a complete local checkout, Gradle task, Java/NeoForge compile, runtime behavior, dedicated server, real player descent/fall-damage, dimension-change, or multiplayer tests.
- CI remains blocked before runner steps (`steps:null`); this is not a compile verdict.

## Rollback

Revert the two production source changes, remove the source-contract audit and workflow step, and delete this record. No save cleanup or migration.


## November 27, 2026 — exact helper validation and landing-model baseline

- Reconciled the preserved PR #128 head `55afc415a689611969fcb7b245526151780c2bc6` onto current main `10cf79c135fd0994fdfa96ae10bffc5ee82ff38c` using a two-parent commit; parent 2 retains the previous branch head.
- Exact helper `DragonWingPhysics.java` was independently reconstructed, SHA-1 verified as Git blob `dee8e00bb56d384d5c59d48141b0cdf371e46e31`, compiled with `javac --release 21`, and exercised in an extended deterministic harness: **600,303 assertions passed**.
- The exact branch Python source-contract audit was SHA-1 verified (`816a4ddff964feeaab1b8b6e7bf3f2b9d1af1494`) and its synthetic self-test passed **14/14 predicates**. This self-test does not run against a full checkout.
- Added a standalone Java landing-timing model audit, compiled with the exact helper source: **580 assertions** across 576 modeled cases. The model reports **48** cases with more than three modeled blocks of fall before the helper reset, with a maximum modeled value of **7.79953146438457** at height 8 and initial vertical velocity -1.4.
- This is a simplified model (helper-returned velocity, fixed gravity only when the runtime gate skips the helper); it is **not** Minecraft collision, gravity, fall-damage or in-world validation. The 48 cases are a risk finding, not proof of actual damage or a safety verdict.
- Added the model audit to the existing isolated Dragonborn audit compile/run wiring. Compatibility remains unchanged: transient runtime state only, no NBT/save, packet, protocol, registry or progression change.
- **NOT VERIFIED:** Gradle wiring/full NeoForge build, in-world landing/fall-damage, dedicated server, multiplayer or dimension/teleport lifecycle. The hosted runner blocker remains pre-step.


## November 27, 2026 — activation-impulse sweep added

- The earlier 576-case fall-only sweep remains as a deliberately no-activation baseline (48 modeled cases exceed three accumulated blocks before reset); it is not a Minecraft damage verdict.
- Added a second 576-case sweep using the active mode-1 airborne launch impulse (+0.16), the eight-tick counter precharge, fixed -0.08 gravity only while the helper gate is skipped, and preexisting fallDistance values 0–8. The helper is the exact source under audit; the sweep is a simplified vertical model, not collision/fall-damage/world testing.
- Exact helper + updated audit compiled with OpenJDK 21 (javac --release 21) and executed locally: **1,161 assertions**. The activation-impulse sweep reported 576/576 modeled resets before landing and 0 modeled landings without reset; maximum pre-reset metric **8.763500061035158** at starting height 1, preexisting fallDistance 8, pitch -1, tick 8, with **0.31649993896484374** modeled height remaining and velocity **-0.18590638732910159**. These results are model observations, not safety proof.
- Added three source-contract predicates tying the simulation assumptions to the exact runtime activation impulse, counter precharge ordering and descent threshold; total contract is 17 predicates. The workflow already invokes this audit and the landing-sweep Java task is already wired to check.
- **Not verified:** Gradle/full NeoForge build, real collision/fall-damage, dedicated server, multiplayer or in-world testing. Hosted runner provisioning remains blocked before steps. No production gameplay code changed in this iteration.
- Compatibility and rollback: audit/docs only; no save, packet, registry, NBT or gameplay change. Revert this audit/record update; no cleanup or migration.
