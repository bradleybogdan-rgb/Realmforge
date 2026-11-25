# 2026-11-24 — wire v25.4 target-policy and order-gate audits

**Status:** Isolated build-verification change, with the exact four Java sources already compiled and audited locally.  
**Base main:** `7de51e2e0a073f23601d73dec61147abe87dec72`

## Scope

The existing standalone verifier under `recovery/v254-target-order-gate-2026-11-24/verify.sh` compiles the target policy model/audit and the owner-order gate/audit, and executes both. This change adds equivalent pure-Java tasks to the Gradle `check` pipeline so the regression cannot be omitted by a normal verification build.

## Files

- `build.gradle`: one compile task and two JavaExec tasks, attached to `check`
- This record

## Validation

- **PASS:** Exact source/audit Git blob hashes reproduced for the four files:
  - `RegimentTargetPolicy.java`: `cc21817dff518095fe72c4e4303f61ada36bde80`
  - `RegimentTargetPolicyAudit.java`: `d3efa83ca7e3a6bcb365e52cb698eb1fd8d1f658`
  - `RegimentTargetOrderGate.java`: `4810534255e93e897bbd6ac67d60b5e27b25a627`
  - `RegimentTargetOrderGateAudit.java`: `b191e948e3fc760330fef74f7e12afb844ecefcd`
- **PASS:** The existing recovery verifier executed in a simulated repository root: policy audit 49 assertions; owner-order gate audit 45 assertions.
- **NOT VERIFIED:** Gradle task execution/full NeoForge compilation; no Gradle executable or hosted runner was available in this run. Task wiring follows existing repository JavaCompile/JavaExec patterns.

## Compatibility / rollback

No production code, packet, registry, GUI, NBT, save or gameplay callsite changes. Remove the task block and this record to roll back.
