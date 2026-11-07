# Realmforge integrated release gates — staged development, not merged

Date: 2026-11-07. This is a **development-only integration candidate**; no merge, release, deployment, or changes to stable K3 `main`.

## Integration baseline and provenance

Branch: `development/realmforge-integrated-feudal-economy-military-v1`, based on `development/realmforge-player-conquest-parity-v1` at `bea7dc1f241e7790afa5fc13d012207edb1439f5`, which descends through draft PR #19 (autonomy), draft PR #18 (vassalage), and draft PR #14 (conquest outcomes). This ensures subsequent changes are tested against the full latest gameplay branch rather than an older vassalage-only SHA.

Previously verified [real server evidence and instrumentation findings](https://github.com/bradleybogdan-rgb/Realmforge/blob/development/realmforge-vassalage-phase2-foundation/docs/testing/REALMFORGE_TARGETED_FEUDAL_ECONOMY_ARMY_TESTS_2026-11-07.md) must be incorporated into final release documentation; note that PR #18 received documentation commits *after* its dependent PRs branched.

## Started now: reciprocal defensive feudal obligation

Gameplay commit: [`b51130afb50924d46199e43ce929be63fffa9a31`](https://github.com/bradleybogdan-rgb/Realmforge/commit/b51130afb50924d46199e43ce929be63fffa9a31).

In `NpcKingdomManager.vassalProtectionCycle`, an NPC subject now responds when **an outside kingdom actually started a war against its overlord**, using the previously saved `DiplomacyManager.initiatedWar` record. Existing liege protection is also restricted to defensive wars rather than supporting every subject-initiated offensive war. The original four-strategic-cycle subject obligation cooldown is retained and shared across both directions; lawful `declareWar(..., false)` checks formal treaties and truces; no soldiers or emeralds are minted or transferred. Both directions emit distinguishable real-event telemetry, including whether a war could lawfully be joined.

[65-cycle real NeoForge reciprocal defense regression](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42406515039) on separate testing branch `testing/realmforge-integrated-feudal-defense-v1` pins the exact gameplay SHA above. It replays two independently instantiated subject/liege/victim triangles: third party attacks a subject, and another third party attacks an overlord. It requires actual joined-war events for both `VASSAL_PROTECTION_CALL` and `VASSAL_SUBJECT_DEFENSE_CALL`, a clean saved-state graph, zero feudal warnings, and the existing treasury audit. **Status: in progress when recorded, not yet counted as passing.**

### Defense audit still required before calling feature stable

- Independently demonstrate that a war **started by a liege** does not force its subject into the same offensive war.
- Verify treaty/truce refusal is respected (failed obligation is not interpreted as a successful declaration), and vassal/liege never wage an ordinary war against each other.
- Verify no repeated declarations or opportunistic four-cycle cascades; test fresh save/load and lawful independence transitions.
- Observe real company orders, casualties and battle engagement instead of claiming join-war telemetry proves soldiers arrived or fought.
- Treat NPC-only headless tests as insufficient to validate player siege/client GUI or 2D LOD.

## Remaining issues, staged for gated integration

1. **Final-capital concurrency:** The previous 120-cycle two-besieger run observed one legal submission per defeated subject but did NOT force same-tick completion by competing captors. Build a deterministic CI-only collision fixture against the real siege resolution, assert one active liege, intact original capital, no double tribute, and unchanged saved UUID graph. Avoid adding new live-game commands or minting resources to force outcomes.
2. **Sustainable economic recovery:** Eight artificial kingdoms with 32 bare holdings each hit zero treasury by cycle 42 and remained at zero through 160 cycles; in a productive 12-hold zero-cash control all eight recovered to positive balances by cycle 80. The first case is structural negative surplus, not a universal ledger bug. Audit already-existing `EconomicRecoveryPolicy` and `InfrastructureAdaptationMath` and establish a safe, non-minting response to sustained administrative deficits (e.g., realistic expense reduction or territorial consolidation). Test naturally developed kingdoms and smaller rescue fixtures before changing fiscal algorithms.
3. **Military scaling:** Matched real 60-cycle trials with 16 vs 24 initially recruited companies spent 417.26s vs 527.47s wall time; server-thread measured 113.59s vs 230.53s; virtual movement 63.48s vs 148.19s; strategic orders 26.75s vs 57.65s, assist/withdrawal 11.72s vs 28.24s. Additional recruitment differed (167 vs 237 mobilizations), so do not equate this with pure big-O company scaling. First profile/index redundant threat and assistance scans; only commit behavior-preserving, measured changes.
4. **Regression gates:** Pinned exact gameplay SHA and deterministic test setup, source build, disposable NeoForge 1.21.1 world, event-level and persisted-snapshot feudal integrity, transfer/treasury conservation, no liege war, treaty enforcement, protection defense, capitals and capture, outcome scorecards, runtime exceptions, and representative 50-150+ cycle economic and military scenarios. Also validate relevant player-facing actions on client before release candidate.

## Merge criteria

Do not merge until the whole integration branch builds, matched tests show no regressions against K3 behaviour and the existing stacked draft PRs, all test failures are explained or fixed, and source/jar identities are pinned to real builds. Any outstanding feature gaps must be consciously resolved or explicitly excluded. Prepare a reviewable integration PR and a concise change-by-change rollout summary; **do not alter `main` without a subsequent explicit final merge decision.**
