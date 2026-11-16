# 2026-11-16 — Restore v25.4 standalone regiment target-policy audit

Base: main `4e8a3c69f311a0887e7dde5fe55ba98377af48bd`.
Branch: `recovery/2026-11-16-target-policy-audit-reconciliation`.

## Provenance
The original pure Java source and audit were recovered from commit `3c57e598640f772bd850741790df4c3f0313d7aa`, blobs `cc21817dff518095fe72c4e4303f61ada36bde80` and `d3efa83ca7e3a6bcb365e52cb698eb1fd8d1f658`. Both were absent at these paths after the v25.4 baseline import. No changes were made to their authored content.

## Scope
Adds `RegimentTargetPolicy.java`, `RegimentTargetPolicyAudit.java`, and `scripts/audit-regiment-target-policy.sh`. The class is not wired into regiment combat, packets, saved data, UI, or other game runtime. No changes to network serialization, existing save formats, kingdom economy, or feudal gameplay. This is an isolated recovery of a decision contract and its audit, **not** proof that live v25.4 targeting uses the contract.

## Validation
On 2026-11-16, an independent Java 21 local reproduction of the retrieved `RegimentTargetPolicy` and `RegimentTargetPolicyAudit` logic compiled with `javac --release 21` and executed successfully, printing `v25.4 target policy audit passed: 49 assertions`. This corrects the prior 45-assertion estimate: the recovered audit source has 49 checks including loop expansions. The execution used manually reconstructed local copies of the GitHub-retrieved files (nonsemantic comments/formatting omitted), **not an automated byte-for-byte checkout**, so the exact repository script still requires direct execution. The full NeoForge 1.21.1 build is not verified; GitHub Actions run 43801354298 failed before any runner steps. To verify this branch run `bash scripts/audit-regiment-target-policy.sh` and then `./gradlew clean build` with Java 21 and dependencies. Do not merge until exact-source script execution and full source compilation are confirmed, or an explicitly documented lower-risk validation decision is made. In-world multiplayer, save/rejoin, and owner authorization are still required for any future live integration.

## Rollback
Revert the commits introducing these three files; no migration is required. Do not cherry-pick the stale PR #59 wholesale.
