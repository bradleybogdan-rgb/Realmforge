# 2026-11-30 — v25.4 target-policy fuzz audit

**Status:** Merged test-only recovery on main; hosted isolated audit passed.
**Date (UTC):** 2026-11-30
**Baseline main:** `fb22951501187a198c3ee3b557d434a12e495959`.
**Merge commit:** `3a1b9432efe9b0ef549f61b6a7024e106b9d7dda`.
**Recovery branch:** `recovery/v254-target-policy-helper-main-20261130`.
**Resulting artifact:** None.

## Intent / requested behavior

Add deterministic independent-oracle fuzz coverage for the already source-backed pure v25.4 target-policy helper and fixed audit, without activating any target policy runtime behavior.

## Before and after

Before: main has the fixed 49-assertion policy audit but no seeded fuzz coverage. After: a Java 21 fuzz audit exercises classification and policy decisions across 100,000 deterministic inputs, including modes, legacy fallbacks, neutral/hostile/peaceful categories, overrides, defensive behavior and invalid modes.

## Files and systems touched

- `src/audit/java/com/bannerclaim/RegimentTargetPolicyFuzzAudit.java`: new seeded pure-Java test.
- `.github/workflows/v254-target-policy-fuzz.yml`: isolated Java 21 compile/run job.
- This dated record.

The production helper `RegimentTargetPolicy.java` and fixed `RegimentTargetPolicyAudit.java` are unchanged in this increment and already exist on main.

## Save and network compatibility

Test-only. No runtime, save, NBT, packet, protocol, registry, entity, gameplay or migration changes.

## Tests and results

- **PASS (local OpenJDK 21.0.12.1):** exact helper, fixed audit and fuzz audit compiled with `javac --release 21`.
- **PASS:** fixed audit — **49 assertions**.
- **PASS:** seeded fuzz audit — **200,000 assertions / 100,000 cases**, seed `0x254C0FFEE1L`.
- **PASS hosted PR workflow:** run [46425249464](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46425249464).
- **PASS hosted main workflow:** run [46450340643](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46450340643).
- **Full NeoForge compile remains baseline-blocked:** main source build [46450340498](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46450340498) failed at `compileJava`. Its 44 normalized compiler diagnostics exactly match baseline [46408838881](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/46408838881); there are zero new diagnostics from this test-only change. No source-built JAR is claimed.

## Artifact provenance

The fuzz oracle cross-checks the current-main helper and its fixed audit, recovered from v25.4 target-policy source history. Helper Git blob `cc21817dff518095fe72c4e4303f61ada36bde80`; fixed audit Git blob `d3efa83ca7e3a6bcb365e52cb698eb1fd8d1f658`. Original test JAR SHA-256 `57dd2e2a1ea3c53b31f9ca330f9dff3f482b3cd7f81847620b9dbf2dbe59f82`.

## Rollback / removal

Remove the fuzz audit, its dedicated workflow and this dated record. No runtime rollback or save cleanup is required.
