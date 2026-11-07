# Realmforge — K3 strategic development baseline (2026-11-07)

**Decision:** promote the pinned K3 gameplay source into `main` as the next **development baseline for feature refinement**. This is **not** a claim of full public release qualification or proof that all rare AI loops are impossible.

## Exact provenance and rollback

- Previous `main`: `16eaa11f39c536c02d7da3680b4febf2c3b222df` — preserved on [`baseline/realmforge-pre-k3-2026-11-07`](https://github.com/bradleybogdan-rgb/Realmforge/tree/baseline/realmforge-pre-k3-2026-11-07).
- Promoted, **actually tested gameplay source**: `b6ce325aba8cb4039ba0e3684b1fbc66627ae832` (K3, November 7).
- K3 directly descends from the prior `main`, **27 commits ahead** with no missing base commits.
- Comparison source Candidate 02: `e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5`. K3 is seven commits ahead of Candidate 02; its extra gameplay edits concern temporary occupation garrison protection and ending indefinite wartime rear-holding hysteresis.
- The `main` merge will incorporate documentation commits after the tested K3 SHA. **Do not conflate the new merge SHA with the original, pinned gameplay SHA.**
- Internal mod ID, Java packages, registry namespace and saved-data identifiers stay `bannerclaim` to avoid an unintended migration. Version metadata remains as committed on the **tested** K3 source: `1.6.2-stabilization.1`. The *K3 baseline* label is a development milestone, not an untested binary version bump.
- Historical scenario reports in older docs refer to prior development conditions and **must not override the real November 7 test evidence**.

## Actual NeoForge 1.21.1 / Java 21 evidence

All five workflows checked out the exact pinned gameplay commit, injected temporary **CI-only RCON testing controls** into their disposable runner working copy, built the mod and its bundled audits, started a real headless NeoForge dedicated server, and executed the actual kingdom fast-forward engine. Each run completed **360/360 economic cycles**, **64,800 virtual movement steps**, eight initialized kingdoms, sufficient per-cycle snapshots, the real engine's final `PERFORMANCE_REPORT.json`, and a clean shutdown. The exact eight-kingdom starting-state fingerprint matched for each paired seed.

| Source and seed | GitHub Actions evidence | Wars declared | Conquests | Holdings constructed | Infrastructure investments | End treasury, total |
|---|---|---:|---:|---:|---:|---:|
| Candidate 02 · 583579 | [run 42342572162](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342572162) | 30 | 49 | 13 | 65 | 2,424 |
| Candidate 02 · 713317 | [run 42342566202](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342566202) | 6 | 11 | 31 | 140 | 8,277 |
| Candidate 02 · 713317 repeat | [run 42342615356](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342615356) | 7 | 22 | 21 | 107 | 5,769 |
| **K3 · 583579** | [run 42342574573](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342574573) | 19 | 29 | 9 | 49 | 3,080 |
| **K3 · 713317** | [run 42342569159](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42342569159) | 39 | 87 | 22 | 105 | 1,894 |

See the [full verified five-run review](https://github.com/bradleybogdan-rgb/Realmforge/blob/analysis/realmforge-five-run-evidence-gate-20261106/ci/realmforge/VERIFIED_FIVE_RUN_RESULTS_2026-11-07.md) for outcome-probe metrics, limitations, and selected investigations. The separate [comparison harness and checker](https://github.com/bradleybogdan-rgb/Realmforge/tree/analysis/realmforge-five-run-evidence-gate-20261106/ci/realmforge) remain in a non-production testing branch; do not inject runner commands into the playable mod.

### What the five runs establish

1. The older **system-wide economic paralysis** was **not observed** in these five 360-cycle tests: actual construction, infrastructure investment, war, and conquest occurred in every world.
2. Meaningful differences across seeds and reruns are **desirable emergent variation**. Identical Candidate 02 source, seed, and eight-kingdom starting fingerprint led to **11 vs 22 conquests** and **31 vs 21 constructed holdings** on two independent executions. Such divergence is not, by itself, an AI defect.
3. K3's occupation-garrison hysteresis adjustment is narrow and policy-audited, but these aggregate results cannot prove it is globally superior to Candidate 02. The recorded occupation *target uplift* metric was zero in all five runs; targeted in-game occupation reviews remain worthwhile.
4. The strict outcome-probe same-target war-reentry heuristic flagged **zero suspect repeated loops** in these five runs. This **does not** rule out other failure patterns, intermittent paralysis, or long-term deadlocks.
5. Bad outcomes remain valid gameplay: kingdoms may suffer defeat, economic contraction, or genuine insolvency. Investigate **impossible orders, avoidable decision loops, broken accounting, and viable options never taken**, rather than forcing universal kingdom prosperity.

### Unfinished release qualifications

- No controlled **three independent 1,000-cycle world** release gate completed with this exact final baseline.
- No full client-side test of player interfaces, Xaero map/LOD, regiments, troop transfers, battles, sieges, save migration, hero restoration, and compatibility with old saves was established by the headless tests.
- A previous compiled `bannerclaim-1.6.0` JAR and some native troop/map panels belong to a **divergent development lineage**. K3 promotion does not claim byte-for-byte parity with that binary or restoration of every optional native UI feature.
- Retain the criteria in [`docs/REALMFORGE_RELEASE_STANDARD_2026-11-06.md`](REALMFORGE_RELEASE_STANDARD_2026-11-06.md). That document is a **future release standard**, not a checklist proven complete by this migration.

## Development policy after promotion

- Treat this baseline as the **known-good starting point** for feature refinement and targeted fixes. Keep a rollback branch and record the specific baseline source SHA in every future experiment.
- Do **not** rewrite the economy or strategic AI merely to increase conquests, territorial growth, or reduce differences between playthroughs. Kingdom personality, resource constraints, diplomacy, war events, and contingent decisions should create varied outcomes.
- New changes should be narrow, evidence-driven, and accompanied by a real in-game regression or focused audit. Fix actual deadlocks, repeated loss-making actions, gameplay inconsistencies, and broken interactions.
- Continue using isolated testing branches for simulation harnesses and compare **exact source/seed/artifact identity** before claiming improvements.
- Continue backing up Minecraft saves, and keep only one Realmforge / Banner Claims mod JAR installed.
