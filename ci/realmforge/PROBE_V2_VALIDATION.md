# War-loop probe v2: proven negative/positive replays (7 Nov 2026)

This document records *diagnostic validation*, not a claim that the gameplay mod is release-ready. The probe works against the actual in-game `KingdomSimulationDebugger.EVENT_TIMELINE.jsonl`, not a simulated copy of Realmforge logic.

## Why v1 was insufficient

- v1 treated separate pair war redeclarations as a single repeat-war pattern, which caused premature early stops.
- It could treat two sides attacking/reclaiming the same holding as the same futile aggressor.
- Real `HISTORY` contains duplicated entries and recap `#NNN` history lines.
- Consequently a workflow completing with `PASSED_EARLY_STOP` only proved **a trigger fired**, not that deadlock actually existed.

## Corrected v2 gate

Only flag repeated attacks when ALL apply:
- Same bilateral opponent pair AND same aggressor.
- Same holding/objective, normalized to ignore scores and relation prose.
- An intervening actual strategic peace follows the previous attack.
- The next same-target attack happens **after** that peace.
- At least two such returns to the same aggressor/objective occur, not two unrelated events across kingdoms.
- Ignore duplicate opposing-side histories and recap text.

This is an **investigation trigger**, not conclusive proof a gameplay bug exists; a valid later successful reconquest may still be reasonable. Preserve the entire timeline and final snapshot.

## Historical artifacts replayed by the experimental monitor implementation

| Source run | Observed repeat track | v2 trigger at 2 repeats |
|---|---|---|
| [C 1000-cycle 713317 baseline](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42319769870) artifact 13553482584 | Aeloria against Khazrad over Lowlandsentinel Highwatch had 75 repeated returns in the full trace | **Yes** — known historic loop |
| [H 300-cycle target](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42326445629) artifact 13555836837, ended at cycle 70 | no same-aggressor same-objective returns | **No** — previous early stop was false positive |
| [I 240-cycle](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42329073286) artifact 13556404407 | no same-aggressor same-objective returns | **No** — changed aggressor is not identical attack |
| [Candidate 01](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42333724100) artifact 13558926375, ended at cycle 247 | one repeat, insufficient for 2-loop trigger | **No** — earlier stop was too broad |
| [J first 160-budget run](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42333869590) artifact 13559260516, ended at cycle 100 | zero repeats | **No** — earlier stop was too broad |

Replay done using JSON event records extracted from the original GitHub artifacts. GitHub may expire downloaded artifacts; the numeric IDs and source runs are retained here for provenance. No identical-seed deterministic world comparison is implied.

The lightweight Python audit [v2](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42334361974) passed, and subsequent unit-test changes to verify independent tracked pair, changed target, opposite aggressor and recap duplicates passed again at [run 42334579201](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42334579201).

## Candidate baseline gate

Do not merge into `main` until the integrated gameplay candidate passes targeted real-world probes, multi-world long-horizon runs, performance checks, and player-facing UI/discoverability checks. Neither pure probe tests nor headless servers can verify visual playability.
