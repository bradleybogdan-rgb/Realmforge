# Realmforge: five-run controlled comparison evidence gate

**Status (November 6–7, 2026):** five pinned CI *requests* located. No claim that their 360-cycle results are complete or that any candidate is superior. This is an analysis-only branch based on `testing/realmforge-seeded-comparison-v1`; it does not change production NPC policy, world saves, or the five active testing branches.

## Required real-game runs

| Artifact label | Request branch | Gameplay commit | Seed | Required cycles |
|---|---|---|---:|---:|
| `c02-583579` | `testing/realmforge-pair-c02-583579` | `e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5` | 583579 | 360 |
| `c02-713317` | `testing/realmforge-pair-c02-713317` | same Candidate 02 source | 713317 | 360 |
| `c02-713317-repeat` | `testing/realmforge-pair-c02-713317-repeat` | same Candidate 02 source | 713317 | 360 |
| `k3-583579` | `testing/realmforge-pair-k3-583579` | `b6ce325aba8cb4039ba0e3684b1fbc66627ae832` | 583579 | 360 |
| `k3-713317` | `testing/realmforge-pair-k3-713317` | same K3 source | 713317 | 360 |

The comparator is intentionally strict. A run is verified only if the **real** NeoForge runner status is `PASSED`, the pinned gameplay SHA and world seed match, the production performance report records all 360 cycles, the server shuts down cleanly, all eight kingdoms and sufficient snapshots were preserved, and the actual outcome scorecard and initial-state manifest exist. The complete 360-cycle runs are required; an early-stop or time-budget snapshot is still useful diagnostic evidence but does **not** qualify as complete.

Three comparisons are made: Candidate 02 vs K3 at each same seed and Candidate 02 vs its unchanged-code repeat at seed 713317. Same-seed comparisons are only marked *comparable* when their **eight-kingdom starting-state SHA-256 fingerprints match**. Different seeds are never compared as a controlled pair. The repeat is needed because equivalent initial worlds can diverge with runtime nondeterminism.

## Run the analysis

Download the workflow artifact ZIP for each **specific** GitHub Actions run and label it appropriately. Extraction is optional. For example, from the repository root:

```bash
python3 ci/realmforge/five_run_comparison.py \
  --run c02-583579=/path/to/c02-583579.zip \
  --run c02-713317=/path/to/c02-713317.zip \
  --run c02-713317-repeat=/path/to/c02-713317-repeat.zip \
  --run k3-583579=/path/to/k3-583579.zip \
  --run k3-713317=/path/to/k3-713317.zip \
  --out comparison-results
python3 -m unittest discover -s ci/realmforge -p 'test_five_run_comparison.py' -v
```

Both `comparison.json` and `comparison.md` are written even if evidence is missing; the command **exits nonzero** unless all five tests and all three controlled comparisons pass their evidentiary checks. Do not report missing or invalid results as completed.

This comparison counts real events, measured treasury and suspected loop events. A warning is a *triage lead*, not a gameplay regression proven by itself. Lack of war in a peaceful seed is not necessarily a bug; compare actual military and economic opportunity. Candidate superiority, player UI behavior, save/reload correctness, and a 1,000-cycle stable release are **not** established by this five-run review. Do not merge gameplay changes to `main` on these metrics alone.

## Source delta that these tests isolate

The pinned K3 gameplay commit is **seven commits ahead of Candidate 02**. GitHub's exact-commit comparison shows changes confined to `NpcKingdomManager.java`, `NpcKingdomStability.java`, and the stability audit. The targeted mechanic concerns recently captured holdings: real surviving garrison troops are protected during wartime occupation, while a three-cycle occupation window eventually gives way to ordinary economic garrison reviews. Actual local attackers or imminent threats still demand protection; financial strain can end the special rear-holding treatment sooner.

Investigate **occupation garrison target increases, eventual downsizing after the window, soldiers actually retained, budget strain, holding retention, and repeated recruit/demobilize activity** in the original snapshots. The reported scorecard values are only initial screening metrics; a matched-seed difference in wars or conquests by itself does not prove a correct occupation mechanic. This experiment does **not** justify unrelated economy, diplomacy, or siege changes.
