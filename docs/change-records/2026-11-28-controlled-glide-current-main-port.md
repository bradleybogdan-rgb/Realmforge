# 2026-11-28 — Controlled Dragonborn glide descent, current-main port

**Status:** Draft runtime recovery; not merged. Full NeoForge compile and in-world landing/fall-damage verification remain unavailable.
**Base main:** 6ea5e07ca70f8e39ea532861b239ce0f7f493968
**Branch:** recovery/dragon-wing-runtime-controlled-descent-current-main-2026-11-28
**Provenance:** Clean port of the bounded mode-1 controlled-glide changes from preserved PR #128 head d3ea4f2cccde61521fb0c9ad34def1b492474e25. PR #128's stale branch remains preserved separately.

## Scope

- Add transient eight-tick wing-unfurl counter to `Dragonborn.Activity`.
- Wire mode-1 glide through the existing `DragonWingPhysics.advanceDeployed` helper; shift selects controlled dive.
- Reset fall distance only after the helper reports stabilization.
- Preserve the legacy mode-2 vault and mode-3 crosswind branches.
- Add a simplified landing-timing audit and source-contract audit to the current main build/traceability workflow.

## Exact-source provenance

- Main `DragonWingPhysics.java` blob: `dee8e00bb56d384d5c59d48141b0cdf371e46e31` (unchanged).
- Ported `DragonPowers.java` blob: `812909eb0da5a9700b71c5c999e2cba22c18ef99`.
- Ported `Dragonborn.java` blob: `24324cb112bfe16368d04938647549f913a2bffb`.
- Landing-sweep source recovered from PR #128: `a0474cdbc6eaf075f8a8b24692f3356a01ecfca6`.
- Current main already has the separate `DragonWingPhysicsFuzzAudit`; this port preserves that wiring and adds only the landing-sweep task.

## Validation

- **PASS:** Java 21 reconstructed helper/landing model: **1,162 assertions**. The helper source was exact-blob verified; the reconstructed audit source was not hash-verified against the recovered file, so this is independent model validation, not an exact checkout execution.
- **PASS (model finding):** 576 fall-only cases; 48 exceed a simplified 3-block accumulated-fall threshold before the modeled reset, maximum 7.79953146438457. This is not a Minecraft damage verdict.
- **PASS (model finding):** 576 activation-impulse cases (+0.16), with all 576 modeled resets before landing and zero modeled landings without reset; maximum pre-reset metric 8.763500061035158 at height 1, prior fallDistance 8, pitch -1, tick 8. This is a simplified model, not collision/fall-damage proof.
- **PASS:** Current-main source-contract mirror against exact fetched production/helper/build sources; committed Python audit self-test still needs execution from a complete checkout.
- **NOT VERIFIED:** Gradle task execution, full NeoForge compile, actual player collision/fall damage, dedicated server, multiplayer, dimension/teleport lifecycle or in-world behavior. Hosted Actions has failed before runner assignment; no compile verdict.

## Compatibility

No save/NBT, SavedData, packet/protocol, registry, progression or world migration. The new counter is transient in `Activity`.

## Rollback

Revert these two production files, the landing audit, adapted source-contract audit, build wiring, workflow step and this record. No save cleanup.


## 2026-11-28 follow-up — activation-window stress audit

- Exact source identities verified for the main helper and original landing sweep before extending the audit; helper blob `dee8e00bb56d384d5c59d48141b0cdf371e46e31`, original audit blob `a0474cdbc6eaf075f8a8b24692f3356a01ecfca6`.
- Added an adversarial mode-1 activation-window sweep: 3,192 bounded model cases covering ground/airborne launch impulse, initial fall-distance stress values, shift-dive, four pitches and horizontal/zero-look variants. The model asserts reset-before-land and modeled fall-distance ≤3 at landing.
- Exact helper plus the extended landing audit were compiled with `javac --release 21` and executed in an isolated harness: **13,934 assertions passed**. The helper and original audit were hash-verified against Git blobs before extension; the extended audit blob is verified after the GitHub write.
- **Model-only:** all 3,192 cases reset before modeled landing, none landed without reset, and maximum modeled fall-distance at landing was 0.1392220344543457. This does not prove Minecraft collision/fall damage, event ordering or player tick behavior.
- Hosted Actions, Gradle, full NeoForge compile and in-world tests remain blocked/unverified.
