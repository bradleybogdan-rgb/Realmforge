# 2026-11-25 — Reconcile v25.4 target-policy/order-gate audit wiring

**Status:** Draft, verification-only integration on current main. No production/gameplay code changed.
**Base main:** `98e7da42db2e3927da7cddbb7df87aa57e14ffb0`
**Branch:** `recovery/v254-target-order-audit-wiring-main-2026-11-25`
**Provenance:** Supersedes stale draft PR #118 (`fecce7ef8b47482e6a26193f758e2b951553448a`), whose merge base was `7de51e2e0a073f23601d73dec61147abe87dec72`. The original PR and branch are preserved for rollback/reference.

## Scope

Add two isolated pure-Java regression tasks to Gradle `check`: the v25.4 target classification/policy audit and the owner-checked target-mode/custom-rule capacity gate audit. The exact policy/gate and their audits already exist on current main; this branch adds only the task wiring and this record.

## Exact-source local validation

OpenJDK 21.0.12.1, `javac --release 21`. Four fetched Git blob identities verified before compilation:

- `RegimentTargetPolicy.java`: `cc21817dff518095fe72c4e4303f61ada36bde80`
- `RegimentTargetPolicyAudit.java`: `d3efa83ca7e3a6bcb365e52cb698eb1fd8d1f658`
- `RegimentTargetOrderGate.java`: `4810534255e93e897bbd6ac67d60b5e27b25a627`
- `RegimentTargetOrderGateAudit.java`: `b191e948e3fc760330fef74f7e12afb844ecefcd`

**PASS:** Exact four source files compiled in an isolated temporary directory.
**PASS:** Policy audit — 49 assertions.
**PASS:** Owner-order gate audit — 45 assertions.
**PASS:** Total — 94 assertions.

## Not verified / limitations

- Gradle invocation/task wiring and full Realmforge/NeoForge compilation have not run; Gradle is not available in the local test environment.
- Hosted CI is currently failing before recorded steps with `steps:null`; this is not a compilation verdict.
- No command/UI, packet, persistence, NBT, registry, save, or runtime behavior was changed.

## Rollback

Remove the two task registrations and this record from the branch. The pure policy/gate sources and existing tests remain unchanged.

## Files

- `build.gradle` — append two JavaCompile/JavaExec audit task registrations and connect to `check`.
- This record.
